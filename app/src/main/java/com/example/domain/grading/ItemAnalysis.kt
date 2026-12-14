package com.example.domain.grading

import com.example.data.local.CompetencyEntity
import com.example.data.local.ExamEntity
import com.example.data.local.ExamItemEntity
import com.example.data.local.ScanResultEntity
import com.example.data.local.ScannedItemAnswer
import kotlinx.serialization.json.Json

data class GradedItemDetail(
    val itemNumber: Int,
    val questionType: String,
    val correctAnswers: String,
    val studentOptions: List<String>,
    val isCorrect: Boolean,
    val isBonus: Boolean,
    val pointsEarned: Double,
    val maxPoints: Double,
    val status: String,
    val competencyCode: String?
)

data class ExamGradeCalculation(
    val totalScore: Double,
    val highestPossibleScore: Double,
    val percentage: Double,
    val passed: Boolean,
    val itemDetails: List<GradedItemDetail>
)

data class ItemAnalysisRow(
    val itemNumber: Int,
    val questionType: String,
    val correctAnswer: String,
    val competencyCode: String?,
    val competencyDesc: String?,
    val correctCount: Int,
    val totalExaminees: Int,
    val difficultyIndex: Double, // % who got it right
    val mostCommonWrongAnswer: String?,
    val optionDistribution: Map<String, Int>
)

data class CompetencyMasteryRow(
    val competency: CompetencyEntity,
    val itemNumbers: List<Int>,
    val masteryPercent: Double,
    val masteryLabel: String
)

data class ExamSummaryStats(
    val scannedCount: Int,
    val passedCount: Int,
    val failedCount: Int,
    val averageScore: Double,
    val averagePercent: Double,
    val highestScore: Double,
    val lowestScore: Double,
    val hps: Double,
    val itemAnalysis: List<ItemAnalysisRow>,
    val competencyMastery: List<CompetencyMasteryRow>
)

object ExamScoringEngine {

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun parseRawAnswers(rawJson: String): List<ScannedItemAnswer> {
        return try {
            if (rawJson.isBlank()) emptyList()
            else json.decodeFromString<List<ScannedItemAnswer>>(rawJson)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun encodeRawAnswers(answers: List<ScannedItemAnswer>): String {
        return json.encodeToString(answers)
    }

    /**
     * Parses teacher key strings such as:
     * - "1.A 2.B 3.A,C 4.*"
     * - "1) A  2) B  3) T"
     * - Newline-separated Excel column paste: "A\nB\nC\n*\nA,B"
     */
    fun parseAnswerKeyInput(
        rawText: String,
        itemCount: Int,
        isMixedTf: Boolean
    ): Map<Int, String> {
        val result = mutableMapOf<Int, String>()
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return result

        // First try numbered pattern like "1.A", "1) B", "1: A,C", "1 - *"
        val numberedRegex = Regex("""(\d+)\s*[.):\-]\s*([A-Ea-eTFtf*]+(?:\s*,\s*[A-Ea-eTFtf])*)""")
        val numberedMatches = numberedRegex.findAll(trimmed).toList()
        if (numberedMatches.isNotEmpty()) {
            for (match in numberedMatches) {
                val num = match.groupValues[1].toIntOrNull() ?: continue
                if (num in 1..itemCount) {
                    result[num] = normalizeKeyToken(match.groupValues[2], isMixedTf)
                }
            }
            return result
        }

        // Otherwise treat as column paste or space/comma separated tokens: "A\nB\nC" or "A B C D"
        val tokens = trimmed.split(Regex("""[\r\n\t;]+|\s+(?=[A-Ea-eTFtf*])"""))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        tokens.forEachIndexed { index, token ->
            val num = index + 1
            if (num <= itemCount) {
                result[num] = normalizeKeyToken(token, isMixedTf)
            }
        }
        return result
    }

    fun normalizeKeyToken(raw: String, allowTfMapping: Boolean): String {
        val cleaned = raw.trim().uppercase()
        if (cleaned == "*" || cleaned == "BONUS") return "*"
        val parts = cleaned.split(",").mapNotNull { part ->
            val p = part.trim()
            when {
                p == "*" -> "*"
                allowTfMapping && (p == "T" || p == "TAMA" || p == "TRUE") -> "A"
                allowTfMapping && (p == "F" || p == "MALI" || p == "FALSE") -> "B"
                p.length == 1 && p[0] in 'A'..'E' -> p
                else -> null
            }
        }.distinct()
        return if (parts.isEmpty()) "A" else parts.joinToString(",")
    }

    fun gradeStudentAnswers(
        exam: ExamEntity,
        items: List<ExamItemEntity>,
        rawAnswers: List<ScannedItemAnswer>,
        competencyMap: Map<Long, CompetencyEntity> = emptyMap()
    ): ExamGradeCalculation {
        val answerByItem = rawAnswers.associateBy { it.itemNumber }
        var totalScore = 0.0
        var hps = 0.0

        val details = items.sortedBy { it.itemNumber }.map { item ->
            hps += item.points
            val scanned = answerByItem[item.itemNumber]
            val selected = scanned?.selectedOptions?.map { it.uppercase() } ?: emptyList()
            val keySet = item.correctAnswers.split(",")
                .map { it.trim().uppercase() }
                .filter { it.isNotEmpty() }
                .toSet()

            val isBonus = "*" in keySet
            // Standard OMR grading: single shaded option must match one of the accepted keys,
            // or if multiple options shaded, only valid if not marked MULTIPLE_ERROR (unless single match).
            val isCorrect = when {
                isBonus -> true
                selected.size == 1 -> selected.first() in keySet
                else -> false
            }

            val earned = if (isCorrect) item.points else 0.0
            totalScore += earned

            val compCode = item.competencyId?.let { competencyMap[it]?.code }

            GradedItemDetail(
                itemNumber = item.itemNumber,
                questionType = item.questionType,
                correctAnswers = item.correctAnswers,
                studentOptions = selected,
                isCorrect = isCorrect,
                isBonus = isBonus,
                pointsEarned = earned,
                maxPoints = item.points,
                status = scanned?.status ?: "BLANK",
                competencyCode = compCode
            )
        }

        val percentage = if (hps > 0.0) (totalScore / hps) * 100.0 else 0.0
        val passed = percentage >= exam.passingPercent

        return ExamGradeCalculation(
            totalScore = totalScore,
            highestPossibleScore = hps,
            percentage = percentage,
            passed = passed,
            itemDetails = details
        )
    }

    fun computeExamSummary(
        exam: ExamEntity,
        items: List<ExamItemEntity>,
        scans: List<ScanResultEntity>,
        competencies: List<CompetencyEntity>
    ): ExamSummaryStats {
        val compMap = competencies.associateBy { it.id }
        val hps = items.sumOf { it.points }

        if (scans.isEmpty()) {
            return ExamSummaryStats(
                scannedCount = 0,
                passedCount = 0,
                failedCount = 0,
                averageScore = 0.0,
                averagePercent = 0.0,
                highestScore = 0.0,
                lowestScore = 0.0,
                hps = hps,
                itemAnalysis = items.sortedBy { it.itemNumber }.map { item ->
                    val comp = item.competencyId?.let { compMap[it] }
                    ItemAnalysisRow(
                        itemNumber = item.itemNumber,
                        questionType = item.questionType,
                        correctAnswer = item.correctAnswers,
                        competencyCode = comp?.code,
                        competencyDesc = comp?.description,
                        correctCount = 0,
                        totalExaminees = 0,
                        difficultyIndex = 0.0,
                        mostCommonWrongAnswer = null,
                        optionDistribution = emptyMap()
                    )
                },
                competencyMastery = emptyList()
            )
        }

        val gradedPerScan = scans.map { scan ->
            gradeStudentAnswers(exam, items, parseRawAnswers(scan.rawAnswersJson), compMap)
        }

        val passedCount = scans.count { it.passed }
        val failedCount = scans.size - passedCount
        val averageScore = scans.map { it.totalScore }.average()
        val averagePercent = scans.map { it.percentage }.average()
        val highestScore = scans.maxOf { it.totalScore }
        val lowestScore = scans.minOf { it.totalScore }

        val itemAnalysis = items.sortedBy { it.itemNumber }.map { item ->
            val comp = item.competencyId?.let { compMap[it] }
            val keySet = item.correctAnswers.split(",").map { it.trim().uppercase() }.toSet()
            var correctCount = 0
            val dist = mutableMapOf<String, Int>()
            val wrongCounts = mutableMapOf<String, Int>()

            for (calc in gradedPerScan) {
                val detail = calc.itemDetails.firstOrNull { it.itemNumber == item.itemNumber }
                if (detail != null) {
                    if (detail.isCorrect) correctCount++
                    if (detail.studentOptions.isEmpty()) {
                        dist["Blank"] = (dist["Blank"] ?: 0) + 1
                        wrongCounts["Blank"] = (wrongCounts["Blank"] ?: 0) + 1
                    } else if (detail.studentOptions.size > 1) {
                        dist["Multi"] = (dist["Multi"] ?: 0) + 1
                        wrongCounts["Multi"] = (wrongCounts["Multi"] ?: 0) + 1
                    } else {
                        val opt = detail.studentOptions.first()
                        dist[opt] = (dist[opt] ?: 0) + 1
                        if ("*" !in keySet && opt !in keySet) {
                            wrongCounts[opt] = (wrongCounts[opt] ?: 0) + 1
                        }
                    }
                }
            }

            val commonWrong = wrongCounts.maxByOrNull { it.value }?.key
            val difficulty = (correctCount.toDouble() / scans.size) * 100.0

            ItemAnalysisRow(
                itemNumber = item.itemNumber,
                questionType = item.questionType,
                correctAnswer = item.correctAnswers,
                competencyCode = comp?.code,
                competencyDesc = comp?.description,
                correctCount = correctCount,
                totalExaminees = scans.size,
                difficultyIndex = difficulty,
                mostCommonWrongAnswer = commonWrong,
                optionDistribution = dist
            )
        }

        val masteryRows = competencies.mapNotNull { comp ->
            val linkedItems = itemAnalysis.filter { it.competencyCode == comp.code }
            if (linkedItems.isEmpty()) null
            else {
                val avgMastery = linkedItems.map { it.difficultyIndex }.average()
                val label = when {
                    avgMastery >= 75.0 -> "Mastered (Nakamit)"
                    avgMastery >= 50.0 -> "Nearing Mastery (Malapit)"
                    else -> "Needs Remediation (Kailangan ng Gabay)"
                }
                CompetencyMasteryRow(
                    competency = comp,
                    itemNumbers = linkedItems.map { it.itemNumber },
                    masteryPercent = avgMastery,
                    masteryLabel = label
                )
            }
        }

        return ExamSummaryStats(
            scannedCount = scans.size,
            passedCount = passedCount,
            failedCount = failedCount,
            averageScore = averageScore,
            averagePercent = averagePercent,
            highestScore = highestScore,
            lowestScore = lowestScore,
            hps = hps,
            itemAnalysis = itemAnalysis,
            competencyMastery = masteryRows
        )
    }
}
