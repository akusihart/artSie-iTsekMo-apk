package com.example.export

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.data.local.ExamEntity
import com.example.data.local.ScanResultEntity
import com.example.data.local.SchoolClassEntity
import com.example.domain.grading.GradedItemDetail
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PrintAndShareHelper {

    fun printPdfFile(context: Context, pdfFile: File, jobName: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(pdfFile.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(
            jobName,
            adapter,
            PrintAttributes.Builder()
                .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                .build()
        )
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    fun prepareShareableApk(context: Context): File? {
        return try {
            val sourcePath = context.applicationInfo?.sourceDir ?: return null
            val sourceFile = File(sourcePath)
            if (!sourceFile.exists() || !sourceFile.canRead()) return null
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(exportDir, "i-Tsek-Mo-v${BuildConfig.VERSION_NAME}.apk")
            sourceFile.inputStream().use { input ->
                FileOutputStream(outFile).use { output ->
                    input.copyTo(output)
                }
            }
            outFile
        } catch (_: Exception) {
            null
        }
    }

    fun shareAppText(context: Context) {
        val shareBody = buildString {
            appendLine("Subukan ang i-Tsek Mo — 100% offline OMR answer sheet scanner at DepEd Class Record app para sa mga gurong Pilipino!")
            appendLine()
            appendLine("• Libre, walang ads, at walang limitasyon")
            appendLine("• Camera OMR checking hanggang 150+ items")
            appendLine("• DepEd Class Record, transmutation, at Excel (.xlsx) export")
            appendLine()
            append("Google Play: https://play.google.com/store/apps/details?id=${context.packageName}")
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "i-Tsek Mo (v${BuildConfig.VERSION_NAME})")
            putExtra(Intent.EXTRA_TEXT, shareBody)
        }
        context.startActivity(Intent.createChooser(intent, "I-share ang i-Tsek Mo"))
    }

    fun openStoreForUpdate(context: Context): Boolean {
        val pkg = context.packageName
        val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(marketIntent)
            return true
        } catch (_: Exception) {
            // Fall back to browser link
        }
        val webIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://play.google.com/store/apps/details?id=$pkg")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(webIntent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun generateStudentReportPdf(
        context: Context,
        schoolClass: SchoolClassEntity?,
        exam: ExamEntity,
        scan: ScanResultEntity,
        details: List<GradedItemDetail>,
        settings: com.example.data.local.AppSettings? = null
    ): File {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = scan.studentNameSnapshot.replace(Regex("[^A-Za-z0-9_-]"), "_").take(24)
        val outFile = File(exportDir, "Result_${safeName}_${System.currentTimeMillis()}.pdf")

        val pdf = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = pdf.startPage(pageInfo)
        val c: Canvas = page.canvas
        c.drawColor(Color.WHITE)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(20, 83, 72)
            textSize = 16f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 10.5f
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        var y = 46f
        c.drawText("ULAT NG MARKA NG MAG-AARAL (REPORT CARD)", 42f, y, titlePaint)
        y += 20f
        val schoolLine = listOfNotNull(
            settings?.schoolName?.takeIf { it.isNotBlank() },
            settings?.schoolId?.takeIf { it.isNotBlank() }?.let { "ID: $it" },
            settings?.division?.takeIf { it.isNotBlank() },
            settings?.region?.takeIf { it.isNotBlank() }
        ).joinToString(" • ")
        if (schoolLine.isNotBlank()) {
            c.drawText(schoolLine, 42f, y, bodyPaint)
            y += 15f
        }
        settings?.teacherName?.takeIf { it.isNotBlank() }?.let {
            c.drawText("Guro: $it", 42f, y, bodyPaint)
            y += 15f
        }
        c.drawText("Klase: ${schoolClass?.name ?: "-"}  |  Asignatura: ${schoolClass?.subject ?: "-"}", 42f, y, bodyPaint)
        y += 16f
        c.drawText("Pagsusulit: ${exam.title} (Markahan ${exam.quarter})", 42f, y, bodyPaint)
        y += 16f
        c.drawText("Mag-aaral: ${scan.studentNameSnapshot}  (${scan.studentNumberSnapshot})", 42f, y, boldPaint)
        y += 18f
        val dateStr = SimpleDateFormat("MMM dd, yyyy hh:mm a", Locale.getDefault()).format(Date(scan.scannedAt))
        val statusText = if (scan.passed) "PASADO" else "HINDI NAKAPASA"
        c.drawText(
            "Iskor: ${scan.totalScore} / ${scan.highestPossibleScore} (${String.format(Locale.US, "%.1f", scan.percentage)}%)  -  $statusText",
            42f,
            y,
            boldPaint
        )
        y += 15f
        c.drawText("Petsa ng Pag-scan: $dateStr", 42f, y, bodyPaint)
        y += 24f

        // Item grid in 3 columns
        val colWidth = 170f
        val startY = y
        val rowsPerCol = 32
        details.take(96).forEachIndexed { idx, d ->
            val col = idx / rowsPerCol
            val row = idx % rowsPerCol
            val x = 42f + col * colWidth
            val rowY = startY + row * 17f
            val ans = d.studentOptions.joinToString(",").ifBlank { "-" }
            val mark = if (d.isCorrect) "✓" else "✗"
            val comp = d.competencyCode?.let { " [$it]" } ?: ""
            c.drawText("${d.itemNumber}. Sagot: $ans (Key: ${d.correctAnswers}) $mark$comp", x, rowY, bodyPaint)
        }

        pdf.finishPage(page)
        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()
        return outFile
    }
}
