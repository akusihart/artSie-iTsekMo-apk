package com.example.domain.grading

import com.example.data.local.ActivityScoreEntity
import com.example.data.local.GradeActivityEntity
import com.example.data.local.SchoolClassEntity
import com.example.data.local.StudentEntity
import kotlin.math.roundToInt

enum class DepEdPreset(
    val key: String,
    val labelFil: String,
    val wwWeight: Double,
    val ptWeight: Double,
    val qaWeight: Double
) {
    LANGUAGES("LANGUAGES", "Languages / AP / EsP (30-50-20)", 30.0, 50.0, 20.0),
    SCIENCE_MATH("SCIENCE_MATH", "Science / Math (40-40-20)", 40.0, 40.0, 20.0),
    MAPEH_TLE("MAPEH_TLE", "MAPEH / EPP / TLE (20-60-20)", 20.0, 60.0, 20.0),
    SHS_CORE("SHS_CORE", "SHS Core / Acad (25-50-25)", 25.0, 50.0, 25.0),
    CUSTOM("CUSTOM", "Custom Weights", 30.0, 50.0, 20.0)
}

data class ComponentSummary(
    val componentType: String, // "WW", "PT", "QA"
    val totalScore: Double,
    val highestPossibleScore: Double,
    val percentageScore: Double,
    val weightPercent: Double,
    val weightedScore: Double
)

data class QuarterStudentGrade(
    val student: StudentEntity,
    val quarter: Int,
    val ww: ComponentSummary,
    val pt: ComponentSummary,
    val qa: ComponentSummary,
    val initialGrade: Double,
    val termGrade: Int,
    val descriptorFil: String,
    val descriptorEn: String,
    val isProvisional: Boolean // "Pansamantala" if any weighted component has 0 HPS
)

data class FinalStudentGrade(
    val student: StudentEntity,
    val quarterGrades: Map<Int, QuarterStudentGrade>,
    val finalGrade: Int?,
    val descriptorFil: String,
    val isProvisional: Boolean
)

object DepEdGrading {

    private data class TransmutationBand(val minScore: Double, val maxScore: Double, val grade: Int)

    // Official DepEd Order No. 8, s. 2015 Transmutation Table
    private val transmutationTable = listOf(
        TransmutationBand(100.00, 100.00, 100),
        TransmutationBand(98.40, 99.99, 99),
        TransmutationBand(96.80, 98.39, 98),
        TransmutationBand(95.20, 96.79, 97),
        TransmutationBand(93.60, 95.19, 96),
        TransmutationBand(92.00, 93.59, 95),
        TransmutationBand(90.40, 91.99, 94),
        TransmutationBand(88.80, 90.39, 93),
        TransmutationBand(87.20, 88.79, 92),
        TransmutationBand(85.60, 87.19, 91),
        TransmutationBand(84.00, 85.59, 90),
        TransmutationBand(82.40, 83.99, 89),
        TransmutationBand(80.80, 82.39, 88),
        TransmutationBand(79.20, 80.79, 87),
        TransmutationBand(77.60, 79.19, 86),
        TransmutationBand(76.00, 77.59, 85),
        TransmutationBand(74.40, 75.99, 84),
        TransmutationBand(72.80, 74.39, 83),
        TransmutationBand(71.20, 72.79, 82),
        TransmutationBand(69.60, 71.19, 81),
        TransmutationBand(68.00, 69.59, 80),
        TransmutationBand(66.40, 67.99, 79),
        TransmutationBand(64.80, 66.39, 78),
        TransmutationBand(63.20, 64.79, 77),
        TransmutationBand(61.60, 63.19, 76),
        TransmutationBand(60.00, 61.59, 75),
        TransmutationBand(56.00, 59.99, 74),
        TransmutationBand(52.00, 55.99, 73),
        TransmutationBand(48.00, 51.99, 72),
        TransmutationBand(44.00, 47.99, 71),
        TransmutationBand(40.00, 43.99, 70),
        TransmutationBand(36.00, 39.99, 69),
        TransmutationBand(32.00, 35.99, 68),
        TransmutationBand(28.00, 31.99, 67),
        TransmutationBand(24.00, 27.99, 66),
        TransmutationBand(20.00, 23.99, 65),
        TransmutationBand(16.00, 19.99, 64),
        TransmutationBand(12.00, 15.99, 63),
        TransmutationBand(8.00, 11.99, 62),
        TransmutationBand(4.00, 7.99, 61),
        TransmutationBand(0.00, 3.99, 60)
    )

    fun transmute(initialGrade: Double): Int {
        val clamped = initialGrade.coerceIn(0.0, 100.0)
        // Round to 2 decimal places like DepEd e-Class Record before table lookup
        val rounded2 = (clamped * 100.0).roundToInt() / 100.0
        if (rounded2 >= 100.0) return 100
        for (band in transmutationTable) {
            if (rounded2 >= band.minScore && rounded2 <= band.maxScore) {
                return band.grade
            }
        }
        return 60
    }

    fun descriptorFil(grade: Int): String = when {
        grade >= 90 -> "Napakahusay (O)"
        grade >= 85 -> "Lubhang Kasiya-siya (VS)"
        grade >= 80 -> "Kasiya-siya (S)"
        grade >= 75 -> "Katamtamang Kasiya-siya (FS)"
        else -> "Hindi Nakapasa (DNME)"
    }

    fun descriptorEn(grade: Int): String = when {
        grade >= 90 -> "Outstanding"
        grade >= 85 -> "Very Satisfactory"
        grade >= 80 -> "Satisfactory"
        grade >= 75 -> "Fairly Satisfactory"
        else -> "Did Not Meet Expectations"
    }

    fun computeQuarterGrades(
        schoolClass: SchoolClassEntity,
        quarter: Int,
        students: List<StudentEntity>,
        activities: List<GradeActivityEntity>,
        scores: List<ActivityScoreEntity>
    ): List<QuarterStudentGrade> {
        val quarterActivities = activities.filter { it.quarter == quarter }
        val scoreMap = scores.associateBy { it.activityId to it.studentId }

        val wwActs = quarterActivities.filter { it.componentType == "WW" }
        val ptActs = quarterActivities.filter { it.componentType == "PT" }
        val qaActs = quarterActivities.filter { it.componentType == "QA" }

        val wwHps = wwActs.sumOf { it.maxScore }
        val ptHps = ptActs.sumOf { it.maxScore }
        val qaHps = qaActs.sumOf { it.maxScore }

        val isProvisional = (schoolClass.wwWeight > 0 && wwHps <= 0.0) ||
            (schoolClass.ptWeight > 0 && ptHps <= 0.0) ||
            (schoolClass.qaWeight > 0 && qaHps <= 0.0)

        return students.map { student ->
            // Missing scores treated as 0 (matching DepEd e-Class Record)
            val wwTotal = wwActs.sumOf { act -> scoreMap[act.id to student.id]?.score ?: 0.0 }
            val ptTotal = ptActs.sumOf { act -> scoreMap[act.id to student.id]?.score ?: 0.0 }
            val qaTotal = qaActs.sumOf { act -> scoreMap[act.id to student.id]?.score ?: 0.0 }

            val wwPs = if (wwHps > 0.0) (wwTotal / wwHps) * 100.0 else 0.0
            val ptPs = if (ptHps > 0.0) (ptTotal / ptHps) * 100.0 else 0.0
            val qaPs = if (qaHps > 0.0) (qaTotal / qaHps) * 100.0 else 0.0

            val wwWs = wwPs * (schoolClass.wwWeight / 100.0)
            val ptWs = ptPs * (schoolClass.ptWeight / 100.0)
            val qaWs = qaPs * (schoolClass.qaWeight / 100.0)

            val initialGrade = (wwWs + ptWs + qaWs).coerceIn(0.0, 100.0)
            val termGrade = if (schoolClass.useTransmutation) {
                transmute(initialGrade)
            } else {
                initialGrade.roundToInt().coerceIn(0, 100)
            }

            QuarterStudentGrade(
                student = student,
                quarter = quarter,
                ww = ComponentSummary("WW", wwTotal, wwHps, wwPs, schoolClass.wwWeight, wwWs),
                pt = ComponentSummary("PT", ptTotal, ptHps, ptPs, schoolClass.ptWeight, ptWs),
                qa = ComponentSummary("QA", qaTotal, qaHps, qaPs, schoolClass.qaWeight, qaWs),
                initialGrade = initialGrade,
                termGrade = termGrade,
                descriptorFil = descriptorFil(termGrade),
                descriptorEn = descriptorEn(termGrade),
                isProvisional = isProvisional
            )
        }
    }

    fun computeFinalGrades(
        schoolClass: SchoolClassEntity,
        students: List<StudentEntity>,
        activities: List<GradeActivityEntity>,
        scores: List<ActivityScoreEntity>
    ): List<FinalStudentGrade> {
        val activeQuarters = activities.map { it.quarter }.distinct().sorted().ifEmpty { listOf(1) }
        val perQuarter = activeQuarters.associateWith { q ->
            computeQuarterGrades(schoolClass, q, students, activities, scores).associateBy { it.student.id }
        }
        return students.map { student ->
            val qMap = activeQuarters.mapNotNull { q ->
                perQuarter[q]?.get(student.id)?.let { q to it }
            }.toMap()
            val completedGrades = qMap.values.filter { !it.isProvisional }.map { it.termGrade }
            val avg = if (completedGrades.isNotEmpty()) {
                completedGrades.average().roundToInt()
            } else if (qMap.isNotEmpty()) {
                qMap.values.map { it.termGrade }.average().roundToInt()
            } else null

            val provisional = qMap.values.any { it.isProvisional } || qMap.size < 4
            FinalStudentGrade(
                student = student,
                quarterGrades = qMap,
                finalGrade = avg,
                descriptorFil = avg?.let { descriptorFil(it) } ?: "Wala pang marka",
                isProvisional = provisional
            )
        }
    }
}
