package com.example.export

import android.content.Context
import com.example.data.local.*
import com.example.domain.grading.DepEdGrading
import com.example.domain.grading.ExamScoringEngine
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Pure Kotlin/Android OpenXML (.xlsx) generator using ZipOutputStream.
 * Produces genuine multi-sheet formatted Excel workbooks with styled headers,
 * borders, auto-widths, and frozen panes — zero Apache POI Android runtime issues.
 */
object ExcelXlsxExporter {

    private data class CellValue(
        val text: String = "",
        val numeric: Double? = null,
        val styleIndex: Int = 0
    )

    private data class WorksheetSpec(
        val name: String,
        val freezeRowCount: Int,
        val colWidths: List<Double>,
        val rows: List<List<CellValue>>
    )

    fun exportClassRecordAndExamsXlsx(
        context: Context,
        schoolClass: SchoolClassEntity,
        students: List<StudentEntity>,
        activities: List<GradeActivityEntity>,
        scores: List<ActivityScoreEntity>,
        exams: List<ExamEntity>,
        scansByExam: Map<Long, List<ScanResultEntity>>,
        itemsByExam: Map<Long, List<ExamItemEntity>>,
        competencies: List<CompetencyEntity>,
        settings: AppSettings? = null
    ): File {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeClass = schoolClass.name.replace(Regex("[^A-Za-z0-9_-]"), "_").take(28)
        val outFile = File(exportDir, "ClassRecord_${safeClass}_${System.currentTimeMillis()}.xlsx")

        val sheets = mutableListOf<WorksheetSpec>()
        val quarters = activities.map { it.quarter }.distinct().sorted().ifEmpty { listOf(1) }

        // Sheet 1: Final Summary / Quarterly Class Record
        sheets.add(buildFinalSummarySheet(schoolClass, students, activities, scores, settings))

        // Per-quarter detailed DepEd e-Class Record sheets
        for (q in quarters) {
            sheets.add(buildQuarterDetailSheet(schoolClass, q, students, activities, scores, settings))
        }

        // Exam Results & Item Analysis sheets
        for (exam in exams) {
            val scans = scansByExam[exam.id].orEmpty()
            val items = itemsByExam[exam.id].orEmpty()
            sheets.add(buildExamResultsSheet(exam, scans, items, competencies))
        }

        writeWorkbook(outFile, sheets)
        return outFile
    }

    private fun buildFinalSummarySheet(
        schoolClass: SchoolClassEntity,
        students: List<StudentEntity>,
        activities: List<GradeActivityEntity>,
        scores: List<ActivityScoreEntity>,
        settings: AppSettings?
    ): WorksheetSpec {
        val finalRows = DepEdGrading.computeFinalGrades(schoolClass, students, activities, scores)
        val rows = mutableListOf<List<CellValue>>()

        val headerMeta = listOfNotNull(
            settings?.region?.takeIf { it.isNotBlank() }?.let { "Region: $it" },
            settings?.division?.takeIf { it.isNotBlank() }?.let { "Division: $it" },
            settings?.schoolName?.takeIf { it.isNotBlank() }?.let { "Paaralan: $it" },
            settings?.schoolId?.takeIf { it.isNotBlank() }?.let { "School ID: $it" },
            settings?.teacherName?.takeIf { it.isNotBlank() }?.let { "Guro: $it" }
        ).joinToString(" | ")

        rows.add(listOf(CellValue("DEPED CLASS RECORD SUMMARY - ${schoolClass.name}", styleIndex = 1)))
        if (headerMeta.isNotBlank()) {
            rows.add(listOf(CellValue(headerMeta, styleIndex = 4)))
        }
        rows.add(listOf(CellValue("Asignatura: ${schoolClass.subject} | Baitang/Pangkat: ${schoolClass.gradeLevel} - ${schoolClass.section} | S.Y. ${schoolClass.schoolYear}", styleIndex = 4)))
        rows.add(listOf(CellValue("Weights: WW ${schoolClass.wwWeight.toInt()}% | PT ${schoolClass.ptWeight.toInt()}% | QA ${schoolClass.qaWeight.toInt()}% | Transmutation: ${if (schoolClass.useTransmutation) "DepEd Official" else "Walang Transmutation"}", styleIndex = 4)))
        rows.add(
            listOf(
                CellValue("Student No.", styleIndex = 2),
                CellValue("LRN", styleIndex = 2),
                CellValue("Buong Pangalan", styleIndex = 2),
                CellValue("Kasarian", styleIndex = 2),
                CellValue("Q1", styleIndex = 2),
                CellValue("Q2", styleIndex = 2),
                CellValue("Q3", styleIndex = 2),
                CellValue("Q4", styleIndex = 2),
                CellValue("Final Grade", styleIndex = 2),
                CellValue("Katayuan / Descriptor", styleIndex = 2)
            )
        )

        for (fg in finalRows) {
            val gradeStyle = when {
                (fg.finalGrade ?: 0) >= 75 -> 5
                else -> 6
            }
            rows.add(
                listOf(
                    CellValue(fg.student.studentNumber, styleIndex = 3),
                    CellValue(fg.student.lrn, styleIndex = 3),
                    CellValue(fg.student.fullName, styleIndex = 3),
                    CellValue(fg.student.gender, styleIndex = 3),
                    qCell(fg.quarterGrades[1]?.termGrade),
                    qCell(fg.quarterGrades[2]?.termGrade),
                    qCell(fg.quarterGrades[3]?.termGrade),
                    qCell(fg.quarterGrades[4]?.termGrade),
                    fg.finalGrade?.let { CellValue(numeric = it.toDouble(), styleIndex = gradeStyle) } ?: CellValue("-", styleIndex = 3),
                    CellValue(if (fg.isProvisional) "${fg.descriptorFil} (Pansamantala)" else fg.descriptorFil, styleIndex = 3)
                )
            )
        }

        return WorksheetSpec(
            name = "Summary",
            freezeRowCount = 4,
            colWidths = listOf(14.0, 16.0, 28.0, 10.0, 9.0, 9.0, 9.0, 9.0, 13.0, 32.0),
            rows = rows
        )
    }

    private fun qCell(grade: Int?): CellValue =
        grade?.let { CellValue(numeric = it.toDouble(), styleIndex = 3) } ?: CellValue("-", styleIndex = 3)

    private fun buildQuarterDetailSheet(
        schoolClass: SchoolClassEntity,
        quarter: Int,
        students: List<StudentEntity>,
        activities: List<GradeActivityEntity>,
        scores: List<ActivityScoreEntity>,
        settings: AppSettings?
    ): WorksheetSpec {
        val qGrades = DepEdGrading.computeQuarterGrades(schoolClass, quarter, students, activities, scores)
        val rows = mutableListOf<List<CellValue>>()

        val headerMeta = listOfNotNull(
            settings?.schoolName?.takeIf { it.isNotBlank() }?.let { "Paaralan: $it" },
            settings?.schoolId?.takeIf { it.isNotBlank() }?.let { "ID: $it" },
            settings?.division?.takeIf { it.isNotBlank() }?.let { "Division: $it" },
            settings?.region?.takeIf { it.isNotBlank() }?.let { "Region: $it" },
            settings?.teacherName?.takeIf { it.isNotBlank() }?.let { "Guro: $it" }
        ).joinToString(" | ")

        rows.add(listOf(CellValue("MARKAHAN $quarter CLASS RECORD - ${schoolClass.name}", styleIndex = 1)))
        if (headerMeta.isNotBlank()) {
            rows.add(listOf(CellValue(headerMeta, styleIndex = 4)))
        }
        rows.add(listOf(CellValue("Subject: ${schoolClass.subject} | WW: ${schoolClass.wwWeight.toInt()}% | PT: ${schoolClass.ptWeight.toInt()}% | QA: ${schoolClass.qaWeight.toInt()}%", styleIndex = 4)))
        rows.add(
            listOf(
                CellValue("Student No.", styleIndex = 2),
                CellValue("Pangalan", styleIndex = 2),
                CellValue("WW Total", styleIndex = 2),
                CellValue("WW PS%", styleIndex = 2),
                CellValue("WW WS", styleIndex = 2),
                CellValue("PT Total", styleIndex = 2),
                CellValue("PT PS%", styleIndex = 2),
                CellValue("PT WS", styleIndex = 2),
                CellValue("QA Total", styleIndex = 2),
                CellValue("QA PS%", styleIndex = 2),
                CellValue("QA WS", styleIndex = 2),
                CellValue("Initial Grade", styleIndex = 2),
                CellValue("Term Grade", styleIndex = 2),
                CellValue("Descriptor", styleIndex = 2)
            )
        )

        for (qg in qGrades) {
            val gradeStyle = if (qg.termGrade >= 75) 5 else 6
            rows.add(
                listOf(
                    CellValue(qg.student.studentNumber, styleIndex = 3),
                    CellValue(qg.student.fullName, styleIndex = 3),
                    CellValue(numeric = qg.ww.totalScore, styleIndex = 3),
                    CellValue(numeric = round2(qg.ww.percentageScore), styleIndex = 3),
                    CellValue(numeric = round2(qg.ww.weightedScore), styleIndex = 3),
                    CellValue(numeric = qg.pt.totalScore, styleIndex = 3),
                    CellValue(numeric = round2(qg.pt.percentageScore), styleIndex = 3),
                    CellValue(numeric = round2(qg.pt.weightedScore), styleIndex = 3),
                    CellValue(numeric = qg.qa.totalScore, styleIndex = 3),
                    CellValue(numeric = round2(qg.qa.percentageScore), styleIndex = 3),
                    CellValue(numeric = round2(qg.qa.weightedScore), styleIndex = 3),
                    CellValue(numeric = round2(qg.initialGrade), styleIndex = 3),
                    CellValue(numeric = qg.termGrade.toDouble(), styleIndex = gradeStyle),
                    CellValue(if (qg.isProvisional) "${qg.descriptorFil} (Pansamantala)" else qg.descriptorFil, styleIndex = 3)
                )
            )
        }

        return WorksheetSpec(
            name = "Q$quarter Record",
            freezeRowCount = 3,
            colWidths = listOf(13.0, 26.0, 11.0, 10.0, 10.0, 11.0, 10.0, 10.0, 11.0, 10.0, 10.0, 13.0, 12.0, 30.0),
            rows = rows
        )
    }

    private fun buildExamResultsSheet(
        exam: ExamEntity,
        scans: List<ScanResultEntity>,
        items: List<ExamItemEntity>,
        competencies: List<CompetencyEntity>
    ): WorksheetSpec {
        val summary = ExamScoringEngine.computeExamSummary(exam, items, scans, competencies)
        val rows = mutableListOf<List<CellValue>>()

        rows.add(listOf(CellValue("EXAM RESULTS: ${exam.title}", styleIndex = 1)))
        rows.add(listOf(CellValue("Na-scan: ${summary.scannedCount} | Pasado: ${summary.passedCount} | Average: ${round2(summary.averagePercent)}%", styleIndex = 4)))
        rows.add(
            listOf(
                CellValue("Student No.", styleIndex = 2),
                CellValue("Pangalan", styleIndex = 2),
                CellValue("Score", styleIndex = 2),
                CellValue("HPS", styleIndex = 2),
                CellValue("Percentage", styleIndex = 2),
                CellValue("Status", styleIndex = 2)
            )
        )
        for (scan in scans) {
            rows.add(
                listOf(
                    CellValue(scan.studentNumberSnapshot, styleIndex = 3),
                    CellValue(scan.studentNameSnapshot, styleIndex = 3),
                    CellValue(numeric = scan.totalScore, styleIndex = 3),
                    CellValue(numeric = scan.highestPossibleScore, styleIndex = 3),
                    CellValue(numeric = round2(scan.percentage), styleIndex = 3),
                    CellValue(if (scan.passed) "PASADO" else "HINDI NAKAPASA", styleIndex = if (scan.passed) 5 else 6)
                )
            )
        }

        rows.add(emptyList())
        rows.add(listOf(CellValue("ITEM ANALYSIS", styleIndex = 1)))
        rows.add(
            listOf(
                CellValue("Item #", styleIndex = 2),
                CellValue("Key", styleIndex = 2),
                CellValue("Competency", styleIndex = 2),
                CellValue("Tama", styleIndex = 2),
                CellValue("Difficulty %", styleIndex = 2),
                CellValue("Pinakamaraming Mali", styleIndex = 2)
            )
        )
        for (row in summary.itemAnalysis) {
            rows.add(
                listOf(
                    CellValue(numeric = row.itemNumber.toDouble(), styleIndex = 3),
                    CellValue(row.correctAnswer, styleIndex = 3),
                    CellValue(row.competencyCode ?: "-", styleIndex = 3),
                    CellValue(numeric = row.correctCount.toDouble(), styleIndex = 3),
                    CellValue(numeric = round2(row.difficultyIndex), styleIndex = 3),
                    CellValue(row.mostCommonWrongAnswer ?: "-", styleIndex = 3)
                )
            )
        }

        val cleanTab = exam.title.replace(Regex("[\\\\/?*\\[\\]:]"), "").take(25).ifBlank { "Exam ${exam.id}" }
        return WorksheetSpec(
            name = cleanTab,
            freezeRowCount = 3,
            colWidths = listOf(14.0, 26.0, 12.0, 12.0, 13.0, 20.0),
            rows = rows
        )
    }

    private fun round2(v: Double): Double = Math.round(v * 100.0) / 100.0

    private fun writeWorkbook(outFile: File, sheets: List<WorksheetSpec>) {
        // Ensure unique Excel tab names <= 31 chars
        val usedNames = mutableSetOf<String>()
        val sanitizedSheets = sheets.mapIndexed { index, spec ->
            var base = spec.name.take(28).ifBlank { "Sheet${index + 1}" }
            var candidate = base
            var suffix = 2
            while (!usedNames.add(candidate)) {
                candidate = "${base.take(26)}_$suffix"
                suffix++
            }
            spec.copy(name = candidate)
        }

        ZipOutputStream(FileOutputStream(outFile)).use { zip ->
            zip.putEntryText("[Content_Types].xml", contentTypesXml(sanitizedSheets.size))
            zip.putEntryText("_rels/.rels", rootRelsXml())
            zip.putEntryText("xl/workbook.xml", workbookXml(sanitizedSheets))
            zip.putEntryText("xl/_rels/workbook.xml.rels", workbookRelsXml(sanitizedSheets.size))
            zip.putEntryText("xl/styles.xml", stylesXml())
            sanitizedSheets.forEachIndexed { idx, spec ->
                zip.putEntryText("xl/worksheets/sheet${idx + 1}.xml", sheetXml(spec))
            }
        }
    }

    private fun ZipOutputStream.putEntryText(name: String, content: String) {
        putNextEntry(ZipEntry(name))
        write(content.toByteArray(Charsets.UTF_8))
        closeEntry()
    }

    private fun contentTypesXml(sheetCount: Int): String {
        val overrides = (1..sheetCount).joinToString("\n") { i ->
            """<Override PartName="/xl/worksheets/sheet$i.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>"""
        }
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
  $overrides
</Types>"""
    }

    private fun rootRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

    private fun workbookXml(sheets: List<WorksheetSpec>): String {
        val sheetNodes = sheets.mapIndexed { idx, s ->
            """<sheet name="${escapeXml(s.name)}" sheetId="${idx + 1}" r:id="rId${idx + 1}"/>"""
        }.joinToString("\n    ")
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"
          xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    $sheetNodes
  </sheets>
</workbook>"""
    }

    private fun workbookRelsXml(sheetCount: Int): String {
        val rels = (1..sheetCount).joinToString("\n  ") { i ->
            """<Relationship Id="rId$i" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet$i.xml"/>"""
        }
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  $rels
  <Relationship Id="rId${sheetCount + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""
    }

    // Styles:
    // 0: default
    // 1: title bold green
    // 2: header fill deep chalkboard green (#145348) + white bold text + border
    // 3: body cell with thin border
    // 4: subtitle italic muted
    // 5: passed green fill (#DCFCE7) bold + border
    // 6: failed red fill (#FEE2E2) bold + border
    private fun stylesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="6">
    <font><sz val="11"/><name val="Calibri"/></font>
    <font><b/><sz val="13"/><color rgb="FF145348"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
    <font><i/><sz val="10"/><color rgb="FF566360"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FF15803D"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FFC83E37"/><name val="Calibri"/></font>
  </fonts>
  <fills count="5">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF145348"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFDCFCE7"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFFEE2E2"/></patternFill></fill>
  </fills>
  <borders count="2">
    <border><left/><right/><top/><bottom/><diagonal/></border>
    <border>
      <left style="thin"><color rgb="FFDAD4C8"/></left>
      <right style="thin"><color rgb="FFDAD4C8"/></right>
      <top style="thin"><color rgb="FFDAD4C8"/></top>
      <bottom style="thin"><color rgb="FFDAD4C8"/></bottom>
      <diagonal/>
    </border>
  </borders>
  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
  <cellXfs count="7">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/>
    <xf numFmtId="0" fontId="2" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
    <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1"/>
    <xf numFmtId="0" fontId="3" fillId="0" borderId="0" xfId="0" applyFont="1"/>
    <xf numFmtId="0" fontId="4" fillId="3" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1"/>
    <xf numFmtId="0" fontId="5" fillId="4" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1"/>
  </cellXfs>
</styleSheet>"""

    private fun sheetXml(spec: WorksheetSpec): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        if (spec.freezeRowCount > 0) {
            val topCell = "A${spec.freezeRowCount + 1}"
            sb.append("""<sheetViews><sheetView workbookViewId="0"><pane ySplit="${spec.freezeRowCount}" topLeftCell="$topCell" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>""")
        }
        if (spec.colWidths.isNotEmpty()) {
            sb.append("<cols>")
            spec.colWidths.forEachIndexed { idx, w ->
                val c = idx + 1
                sb.append("""<col min="$c" max="$c" width="$w" customWidth="1"/>""")
            }
            sb.append("</cols>")
        }
        sb.append("<sheetData>")
        spec.rows.forEachIndexed { rIdx, row ->
            val rNum = rIdx + 1
            sb.append("""<row r="$rNum">""")
            row.forEachIndexed { cIdx, cell ->
                val colRef = colLetter(cIdx) + rNum
                if (cell.numeric != null) {
                    sb.append("""<c r="$colRef" s="${cell.styleIndex}"><v>${cell.numeric}</v></c>""")
                } else {
                    sb.append("""<c r="$colRef" t="inlineStr" s="${cell.styleIndex}"><is><t>${escapeXml(cell.text)}</t></is></c>""")
                }
            }
            sb.append("</row>")
        }
        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    private fun colLetter(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.insert(0, ('A' + (n % 26)))
            n = (n / 26) - 1
        }
        return sb.toString()
    }

    private fun escapeXml(s: String): String =
        s.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
}
