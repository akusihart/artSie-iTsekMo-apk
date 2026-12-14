package com.example.omr

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.local.ExamEntity
import com.example.data.local.ExamItemEntity
import com.example.data.local.SchoolClassEntity
import com.example.data.local.StudentEntity
import java.io.File
import java.io.FileOutputStream

object OmrSheetPdfGenerator {

    fun generateExamSheetsPdf(
        context: Context,
        schoolClass: SchoolClassEntity,
        exam: ExamEntity,
        items: List<ExamItemEntity>,
        students: List<StudentEntity>,
        namedSheets: Boolean,
        blankCopies: Int = 1,
        includeCutLineForShortQuiz: Boolean = true
    ): File {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeTitle = exam.title.replace(Regex("[^A-Za-z0-9_-]"), "_").take(32)
        val outFile = File(exportDir, "OMR_${safeTitle}_${System.currentTimeMillis()}.pdf")

        val pdf = PdfDocument()
        val totalPagesPerStudent = OmrSheetSpec.pageCountFor(exam.itemCount)
        val sortedItems = items.sortedBy { it.itemNumber }

        val targets: List<StudentEntity?> = if (namedSheets && students.isNotEmpty()) {
            students
        } else {
            List(blankCopies.coerceAtLeast(1)) { null }
        }

        var pdfPageNumber = 1
        for (student in targets) {
            for (sheetPage in 1..totalPagesPerStudent) {
                val pageInfo = PdfDocument.PageInfo.Builder(
                    OmrSheetSpec.A4_WIDTH_PT.toInt(),
                    OmrSheetSpec.A4_HEIGHT_PT.toInt(),
                    pdfPageNumber++
                ).create()
                val page = pdf.startPage(pageInfo)
                drawSheetPage(
                    canvas = page.canvas,
                    schoolClass = schoolClass,
                    exam = exam,
                    items = sortedItems,
                    student = student,
                    sheetPage = sheetPage,
                    totalSheetPages = totalPagesPerStudent,
                    includeCutLineForShortQuiz = includeCutLineForShortQuiz
                )
                pdf.finishPage(page)
            }
        }

        FileOutputStream(outFile).use { fos ->
            pdf.writeTo(fos)
        }
        pdf.close()
        return outFile
    }

    private fun drawSheetPage(
        canvas: Canvas,
        schoolClass: SchoolClassEntity,
        exam: ExamEntity,
        items: List<ExamItemEntity>,
        student: StudentEntity?,
        sheetPage: Int,
        totalSheetPages: Int,
        includeCutLineForShortQuiz: Boolean
    ) {
        canvas.drawColor(Color.WHITE)

        val blackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            style = Paint.Style.FILL
        }
        val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 1.1f
        }
        val faintLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(210, 210, 210)
            style = Paint.Style.STROKE
            strokeWidth = 0.6f
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 13f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val boldBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bubbleLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(60, 60, 60)
            textSize = 7.4f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        // 1. Draw 4 Corner Bullseye Alignment Markers
        val corners = listOf(
            OmrSheetSpec.FRAME_LEFT to OmrSheetSpec.FRAME_TOP,
            OmrSheetSpec.FRAME_RIGHT to OmrSheetSpec.FRAME_TOP,
            OmrSheetSpec.FRAME_LEFT to OmrSheetSpec.FRAME_BOTTOM,
            OmrSheetSpec.FRAME_RIGHT to OmrSheetSpec.FRAME_BOTTOM
        )
        for ((cx, cy) in corners) {
            canvas.drawRect(cx - 12f, cy - 12f, cx + 12f, cy + 12f, blackPaint)
            canvas.drawRect(cx - 7f, cy - 7f, cx + 7f, cy + 7f, whitePaint)
            canvas.drawRect(cx - 3.5f, cy - 3.5f, cx + 3.5f, cy + 3.5f, blackPaint)
        }

        fun toPtX(u: Float) = OmrSheetSpec.FRAME_LEFT + u * OmrSheetSpec.FRAME_WIDTH
        fun toPtY(v: Float) = OmrSheetSpec.FRAME_TOP + v * OmrSheetSpec.FRAME_HEIGHT

        // 2. Header box (between top markers, leaving quiet zone around corners)
        val headerLeft = toPtX(0.06f)
        val headerRight = toPtX(0.94f)
        val headerTop = toPtY(0.005f)
        canvas.drawText("${exam.title} (Pahina $sheetPage/$totalSheetPages)", headerLeft, headerTop + 14f, titlePaint)
        canvas.drawText(
            "${schoolClass.name} • ${schoolClass.subject} • Markahan ${exam.quarter}",
            headerLeft,
            headerTop + 28f,
            bodyPaint
        )

        if (student != null) {
            canvas.drawText(
                "Mag-aaral: ${student.fullName}   |   Student No.: ${student.studentNumber}" +
                    if (student.lrn.isNotBlank()) "   |   LRN: ${student.lrn}" else "",
                headerLeft,
                headerTop + 43f,
                boldBodyPaint
            )
        } else {
            canvas.drawText(
                "Pangalan: _____________________________________   Student No.: ______________",
                headerLeft,
                headerTop + 43f,
                boldBodyPaint
            )
        }

        val hasTf = items.any { it.questionType == "TF" } || exam.optionType == "MIXED_TF"
        val instruction = if (hasTf) {
            "Gamitin ang lapis. Itiman nang buo ang bilog. / Use a pencil. Shade one bubble fully. (Tama=A, Mali=B)"
        } else {
            "Gamitin ang lapis. Itiman nang buo ang bilog. / Use a pencil. Shade one bubble fully."
        }
        canvas.drawText(instruction, headerLeft, headerTop + 57f, bodyPaint)
        canvas.drawLine(headerLeft, headerTop + 65f, headerRight, headerTop + 65f, strokePaint)

        // 3. Calibration & Binary Metadata Strip
        val studentCode = OmrSheetSpec.studentCodeFor(student?.id)
        val bits = OmrSheetSpec.encodeStripBits(exam.id, studentCode, sheetPage)
        val cellW = (OmrSheetSpec.BARCODE_END_U - OmrSheetSpec.BARCODE_START_U) * OmrSheetSpec.FRAME_WIDTH / OmrSheetSpec.BARCODE_CELL_COUNT
        val cellH = 11f
        val stripCy = toPtY(OmrSheetSpec.BARCODE_CENTER_V)

        for (i in bits.indices) {
            val cx = toPtX(OmrSheetSpec.barcodeCellU(i))
            val left = cx - cellW * 0.42f
            val right = cx + cellW * 0.42f
            val top = stripCy - cellH / 2f
            val bottom = stripCy + cellH / 2f
            if (bits[i]) {
                canvas.drawRect(left, top, right, bottom, blackPaint)
            } else {
                canvas.drawRect(left, top, right, bottom, faintLinePaint)
            }
        }

        // Column headers for A B C D (E)
        val colHeaders = when (exam.optionType) {
            "MC_5" -> OmrSheetSpec.OPTION_LETTERS_5
            else -> OmrSheetSpec.OPTION_LETTERS_4
        }
        val headerV = OmrSheetSpec.GRID_TOP_V - 0.024f
        for (col in 0 until OmrSheetSpec.COLUMNS_PER_PAGE) {
            val baseU = if (col == 0) OmrSheetSpec.COL0_FIRST_OPTION_U else OmrSheetSpec.COL1_FIRST_OPTION_U
            val lblU = if (col == 0) OmrSheetSpec.COL0_LABEL_U else OmrSheetSpec.COL1_LABEL_U
            canvas.drawText("No.", toPtX(lblU), toPtY(headerV), boldBodyPaint)
            colHeaders.forEachIndexed { idx, letter ->
                val cx = toPtX(baseU + idx * OmrSheetSpec.OPTION_PITCH_U)
                canvas.drawText(letter, cx, toPtY(headerV), bubbleLabelPaint)
            }
        }

        // 4. Draw Bubble Grid for items on this page
        val startIdx = (sheetPage - 1) * OmrSheetSpec.ITEMS_PER_PAGE
        val endIdx = (startIdx + OmrSheetSpec.ITEMS_PER_PAGE).coerceAtMost(exam.itemCount)

        for (globalIdx in startIdx until endIdx) {
            val idxOnPage = globalIdx - startIdx
            val itemNum = globalIdx + 1
            val itemMeta = items.getOrNull(globalIdx)
            val isTfItem = itemMeta?.questionType == "TF"

            val (lblU, lblV) = OmrSheetSpec.labelPosition(idxOnPage)
            val lx = toPtX(lblU)
            val ly = toPtY(lblV)
            canvas.drawText("$itemNum.", lx, ly + 3.2f, boldBodyPaint)

            // Subtle row separator every 5 items
            if (itemNum % 5 == 0) {
                val rowLineY = ly + 11f
                val lineLeft = lx - 4f
                val lineRight = toPtX(if (idxOnPage < 25) 0.46f else 0.94f)
                canvas.drawLine(lineLeft, rowLineY, lineRight, rowLineY, faintLinePaint)
            }

            val options = when {
                isTfItem -> OmrSheetSpec.OPTION_LETTERS_TF
                exam.optionType == "MC_5" -> OmrSheetSpec.OPTION_LETTERS_5
                else -> OmrSheetSpec.OPTION_LETTERS_4
            }

            options.forEachIndexed { optIdx, letter ->
                val (bu, bv) = OmrSheetSpec.itemPosition(idxOnPage, optIdx)
                val cx = toPtX(bu)
                val cy = toPtY(bv)
                canvas.drawCircle(cx, cy, OmrSheetSpec.BUBBLE_RADIUS_PT, strokePaint)
                val label = if (isTfItem) {
                    if (letter == "A") "T" else "M"
                } else letter
                canvas.drawText(label, cx, cy + 2.6f, bubbleLabelPaint)
            }
        }

        // Optional dashed cut line below item 25 when quiz <= 25 items on 1 page
        if (includeCutLineForShortQuiz && totalSheetPages == 1 && exam.itemCount <= 25) {
            val cutY = toPtY(0.955f)
            val cutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.GRAY
                style = Paint.Style.STROKE
                strokeWidth = 0.9f
                pathEffect = DashPathEffect(floatArrayOf(8f, 6f), 0f)
            }
            canvas.drawLine(headerLeft, cutY, headerRight, cutY, cutPaint)
            canvas.drawText("✂ Gupitin dito kung kinakailangan / Cut line", headerLeft, cutY - 5f, bodyPaint)
        }
    }
}
