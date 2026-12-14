package com.example.export

import android.content.Context
import android.net.Uri
import android.util.Xml
import com.example.data.local.*
import com.example.domain.grading.DepEdGrading
import org.xmlpull.v1.XmlPullParser
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.util.zip.ZipInputStream

object CsvAndBackupManager {

    fun exportClassRecordCsv(
        context: Context,
        schoolClass: SchoolClassEntity,
        students: List<StudentEntity>,
        activities: List<GradeActivityEntity>,
        scores: List<ActivityScoreEntity>
    ): File {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeClass = schoolClass.name.replace(Regex("[^A-Za-z0-9_-]"), "_").take(28)
        val outFile = File(exportDir, "ClassRecord_${safeClass}_${System.currentTimeMillis()}.csv")

        val finals = DepEdGrading.computeFinalGrades(schoolClass, students, activities, scores)
        val sb = StringBuilder()
        sb.appendLine("Student No.,LRN,Buong Pangalan,Kasarian,Q1,Q2,Q3,Q4,Final Grade,Katayuan")
        for (fg in finals) {
            sb.appendLine(
                listOf(
                    csvEscape(fg.student.studentNumber),
                    csvEscape(fg.student.lrn),
                    csvEscape(fg.student.fullName),
                    csvEscape(fg.student.gender),
                    fg.quarterGrades[1]?.termGrade?.toString() ?: "",
                    fg.quarterGrades[2]?.termGrade?.toString() ?: "",
                    fg.quarterGrades[3]?.termGrade?.toString() ?: "",
                    fg.quarterGrades[4]?.termGrade?.toString() ?: "",
                    fg.finalGrade?.toString() ?: "",
                    csvEscape(if (fg.isProvisional) "${fg.descriptorFil} (Pansamantala)" else fg.descriptorFil)
                ).joinToString(",")
            )
        }
        outFile.writeText(sb.toString(), Charsets.UTF_8)
        return outFile
    }

    /**
     * Parses students from CSV, TXT, or .xlsx files picked via Android Storage Access Framework (zero permissions needed).
     */
    fun parseStudentsFromUri(context: Context, uri: Uri, classId: Long): List<StudentEntity> {
        val mime = context.contentResolver.getType(uri).orEmpty()
        val path = uri.toString().lowercase()
        return if (mime.contains("spreadsheetml") || path.endsWith(".xlsx")) {
            parseStudentsFromXlsx(context, uri, classId)
        } else {
            parseStudentsFromCsv(context, uri, classId)
        }
    }

    private fun parseStudentsFromCsv(context: Context, uri: Uri, classId: Long): List<StudentEntity> {
        val result = mutableListOf<StudentEntity>()
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BufferedReader(InputStreamReader(stream)).useLines { lines ->
                var rowIndex = 0
                for (rawLine in lines) {
                    val line = rawLine.trim()
                    if (line.isEmpty()) continue
                    val cols = splitCsvLine(line)
                    // Skip header row if detected
                    if (rowIndex == 0 && (cols.firstOrNull()?.contains("name", true) == true ||
                            cols.firstOrNull()?.contains("student", true) == true ||
                            cols.firstOrNull()?.contains("pangalan", true) == true)
                    ) {
                        rowIndex++
                        continue
                    }
                    rowIndex++
                    val student = rowToStudent(cols, classId, result.size + 1)
                    if (student != null) result.add(student)
                }
            }
        }
        return result
    }

    private fun parseStudentsFromXlsx(context: Context, uri: Uri, classId: Long): List<StudentEntity> {
        var sharedStrings = emptyList<String>()
        var sheetBytes: ByteArray? = null

        context.contentResolver.openInputStream(uri)?.use { input ->
            ZipInputStream(input).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    when {
                        entry.name == "xl/sharedStrings.xml" -> {
                            sharedStrings = parseSharedStrings(zip.readBytes())
                        }
                        entry.name == "xl/worksheets/sheet1.xml" -> {
                            sheetBytes = zip.readBytes()
                        }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        }

        val xmlBytes = sheetBytes ?: return emptyList()
        val rows = parseSheetRows(xmlBytes, sharedStrings)
        val result = mutableListOf<StudentEntity>()
        rows.forEachIndexed { idx, cols ->
            if (idx == 0 && cols.any { it.contains("name", true) || it.contains("pangalan", true) || it.contains("student", true) }) {
                return@forEachIndexed
            }
            val st = rowToStudent(cols, classId, result.size + 1)
            if (st != null) result.add(st)
        }
        return result
    }

    private fun rowToStudent(cols: List<String>, classId: Long, fallbackIndex: Int): StudentEntity? {
        if (cols.isEmpty()) return null
        val cleaned = cols.map { it.trim() }
        // Support formats:
        // [StudentNo, Name, LRN, Gender] OR [Name, StudentNo] OR [Name]
        val (num, name, lrn, gender) = when {
            cleaned.size >= 4 -> Quad(cleaned[0], cleaned[1], cleaned[2], cleaned[3])
            cleaned.size == 3 -> Quad(cleaned[0], cleaned[1], cleaned[2], "M")
            cleaned.size == 2 -> {
                if (cleaned[0].all { it.isDigit() || it == '-' }) {
                    Quad(cleaned[0], cleaned[1], "", "M")
                } else {
                    Quad("%03d".format(fallbackIndex), cleaned[0], cleaned[1], "M")
                }
            }
            else -> Quad("%03d".format(fallbackIndex), cleaned[0], "", "M")
        }
        if (name.isBlank()) return null
        val normGender = if (gender.uppercase().startsWith("F") || gender.uppercase().startsWith("B")) "F" else "M"
        return StudentEntity(
            classId = classId,
            studentNumber = num.ifBlank { "%03d".format(fallbackIndex) },
            lrn = lrn,
            fullName = name,
            gender = normGender
        )
    }

    private data class Quad(val a: String, val b: String, val c: String, val d: String)

    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val list = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setInput(bytes.inputStream(), "UTF-8")
        var inSi = false
        val current = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    if (parser.name == "si") {
                        inSi = true
                        current.clear()
                    }
                }
                XmlPullParser.TEXT -> if (inSi) current.append(parser.text)
                XmlPullParser.END_TAG -> {
                    if (parser.name == "si") {
                        list.add(current.toString())
                        inSi = false
                    }
                }
            }
            event = parser.next()
        }
        return list
    }

    private fun parseSheetRows(bytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val parser = Xml.newPullParser()
        parser.setInput(bytes.inputStream(), "UTF-8")
        var currentRow = mutableListOf<String>()
        var cellType = ""
        var inValue = false
        val cellBuf = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "row" -> currentRow = mutableListOf()
                    "c" -> {
                        cellType = parser.getAttributeValue(null, "t") ?: ""
                        cellBuf.clear()
                    }
                    "v", "t" -> {
                        inValue = true
                        cellBuf.clear()
                    }
                }
                XmlPullParser.TEXT -> if (inValue) cellBuf.append(parser.text)
                XmlPullParser.END_TAG -> when (parser.name) {
                    "v", "t" -> inValue = false
                    "c" -> {
                        val raw = cellBuf.toString()
                        val resolved = if (cellType == "s") {
                            val idx = raw.toIntOrNull()
                            if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else raw
                        } else raw
                        currentRow.add(resolved)
                    }
                    "row" -> if (currentRow.isNotEmpty()) rows.add(currentRow)
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun splitCsvLine(line: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        for (ch in line) {
            when {
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    out.add(cur.toString())
                    cur.clear()
                }
                else -> cur.append(ch)
            }
        }
        out.add(cur.toString())
        return out
    }

    private fun csvEscape(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return if (escaped.contains(',') || escaped.contains('"') || escaped.contains('\n')) {
            "\"$escaped\""
        } else escaped
    }
}
