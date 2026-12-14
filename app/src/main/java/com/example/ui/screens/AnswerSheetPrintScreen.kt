package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.ExamEntity
import com.example.data.local.ExamItemEntity
import com.example.export.PrintAndShareHelper
import com.example.omr.OmrSheetPdfGenerator
import com.example.omr.OmrSheetSpec
import com.example.ui.components.AppIcons
import com.example.ui.viewmodel.AppViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnswerSheetPrintScreen(
    examId: Long,
    viewModel: AppViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val exam by viewModel.repository.observeExam(examId).collectAsState(initial = null)
    val items by viewModel.repository.observeExamItems(examId).collectAsState(initial = emptyList())
    val schoolClass by produceState<com.example.data.local.SchoolClassEntity?>(initialValue = null, exam?.classId) {
        exam?.classId?.let { value = viewModel.repository.getClassById(it) }
    }
    val students by produceState<List<com.example.data.local.StudentEntity>>(initialValue = emptyList(), exam?.classId) {
        exam?.classId?.let { value = viewModel.repository.getStudents(it) }
    }

    var namedSheets by remember { mutableStateOf(true) }
    var blankCopiesText by remember { mutableStateOf("5") }
    var includeCutLine by remember { mutableStateOf(true) }
    var previewPage by remember { mutableIntStateOf(1) }
    var generating by remember { mutableStateOf(false) }

    val totalPages = exam?.let { OmrSheetSpec.pageCountFor(it.itemCount) } ?: 1

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("I-print ang Answer Sheet") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Bumalik")
                    }
                }
            )
        }
    ) { innerPadding ->
        val ex = exam
        val cls = schoolClass
        if (ex == null || cls == null) {
            Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(ex.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${ex.itemCount} items • $totalPages A4 pahina bawat mag-aaral",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = namedSheets && students.isNotEmpty(),
                                onClick = { namedSheets = true },
                                enabled = students.isNotEmpty(),
                                label = { Text("May Pangalan (${students.size})") }
                            )
                            FilterChip(
                                selected = !namedSheets || students.isEmpty(),
                                onClick = { namedSheets = false },
                                label = { Text("Blankong Papel") }
                            )
                        }

                        if (!namedSheets || students.isEmpty()) {
                            OutlinedTextField(
                                value = blankCopiesText,
                                onValueChange = { blankCopiesText = it.filter(Char::isDigit).take(3) },
                                label = { Text("Bilang ng kopya") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        if (ex.itemCount <= 25) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = includeCutLine, onCheckedChange = { includeCutLine = it })
                                Text("Maglagay ng cut line sa ibaba", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }

                // Multi-page preview switcher
                if (totalPages > 1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Preview:", style = MaterialTheme.typography.labelLarge)
                        (1..totalPages).forEach { p ->
                            FilterChip(
                                selected = previewPage == p,
                                onClick = { previewPage = p },
                                label = { Text("Pahina $p") }
                            )
                        }
                    }
                }

                // Live A4 Sheet Preview Canvas
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(OmrSheetSpec.A4_WIDTH_PT / OmrSheetSpec.A4_HEIGHT_PT),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                ) {
                    OmrSheetPreviewCanvas(
                        exam = ex,
                        items = items,
                        pageNumber = previewPage,
                        studentId = if (namedSheets) students.firstOrNull()?.id else null
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        enabled = !generating,
                        onClick = {
                            generating = true
                            scope.launch {
                                val pdfFile = withContext(Dispatchers.IO) {
                                    OmrSheetPdfGenerator.generateExamSheetsPdf(
                                        context = context,
                                        schoolClass = cls,
                                        exam = ex,
                                        items = items,
                                        students = students,
                                        namedSheets = namedSheets && students.isNotEmpty(),
                                        blankCopies = blankCopiesText.toIntOrNull() ?: 1,
                                        includeCutLineForShortQuiz = includeCutLine
                                    )
                                }
                                generating = false
                                PrintAndShareHelper.printPdfFile(context, pdfFile, "OMR_${ex.title}")
                            }
                        },
                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("print_pdf_button")
                    ) {
                        Icon(AppIcons.Print, null)
                        Spacer(Modifier.width(8.dp))
                        Text("I-print (A4)")
                    }

                    OutlinedButton(
                        enabled = !generating,
                        onClick = {
                            generating = true
                            scope.launch {
                                val pdfFile = withContext(Dispatchers.IO) {
                                    OmrSheetPdfGenerator.generateExamSheetsPdf(
                                        context = context,
                                        schoolClass = cls,
                                        exam = ex,
                                        items = items,
                                        students = students,
                                        namedSheets = namedSheets && students.isNotEmpty(),
                                        blankCopies = blankCopiesText.toIntOrNull() ?: 1,
                                        includeCutLineForShortQuiz = includeCutLine
                                    )
                                }
                                generating = false
                                PrintAndShareHelper.shareFile(
                                    context,
                                    pdfFile,
                                    "application/pdf",
                                    "I-share / I-save ang OMR PDF"
                                )
                                Toast.makeText(context, "Handa na ang PDF.", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("share_pdf_button")
                    ) {
                        Icon(Icons.Default.Share, null)
                        Spacer(Modifier.width(8.dp))
                        Text("PDF / Share")
                    }
                }
            }
        }
    }
}

@Composable
private fun OmrSheetPreviewCanvas(
    exam: ExamEntity,
    items: List<ExamItemEntity>,
    pageNumber: Int,
    studentId: Long?
) {
    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        val sx = size.width / OmrSheetSpec.A4_WIDTH_PT
        val sy = size.height / OmrSheetSpec.A4_HEIGHT_PT

        fun px(ptX: Float) = ptX * sx
        fun py(ptY: Float) = ptY * sy
        fun toX(u: Float) = px(OmrSheetSpec.FRAME_LEFT + u * OmrSheetSpec.FRAME_WIDTH)
        fun toY(v: Float) = py(OmrSheetSpec.FRAME_TOP + v * OmrSheetSpec.FRAME_HEIGHT)

        // 4 corner markers
        val corners = listOf(
            OmrSheetSpec.FRAME_LEFT to OmrSheetSpec.FRAME_TOP,
            OmrSheetSpec.FRAME_RIGHT to OmrSheetSpec.FRAME_TOP,
            OmrSheetSpec.FRAME_LEFT to OmrSheetSpec.FRAME_BOTTOM,
            OmrSheetSpec.FRAME_RIGHT to OmrSheetSpec.FRAME_BOTTOM
        )
        for ((cx, cy) in corners) {
            drawRect(Color.Black, Offset(px(cx - 12f), py(cy - 12f)), Size(px(24f), py(24f)))
            drawRect(Color.White, Offset(px(cx - 7f), py(cy - 7f)), Size(px(14f), py(14f)))
            drawRect(Color.Black, Offset(px(cx - 3.5f), py(cy - 3.5f)), Size(px(7f), py(7f)))
        }

        // Header line
        drawLine(
            color = Color.Black,
            start = Offset(toX(0.06f), toY(0.095f)),
            end = Offset(toX(0.94f), toY(0.095f)),
            strokeWidth = 1.5f
        )

        // Binary strip
        val bits = OmrSheetSpec.encodeStripBits(exam.id, OmrSheetSpec.studentCodeFor(studentId), pageNumber)
        val cellW = (OmrSheetSpec.BARCODE_END_U - OmrSheetSpec.BARCODE_START_U) * size.width * 0.86f / OmrSheetSpec.BARCODE_CELL_COUNT
        val stripY = toY(OmrSheetSpec.BARCODE_CENTER_V)
        for (i in bits.indices) {
            val cx = toX(OmrSheetSpec.barcodeCellU(i))
            if (bits[i]) {
                drawRect(Color.Black, Offset(cx - cellW * 0.4f, stripY - 4f), Size(cellW * 0.8f, 8f))
            } else {
                drawRect(Color.LightGray, Offset(cx - cellW * 0.4f, stripY - 4f), Size(cellW * 0.8f, 8f), style = Stroke(1f))
            }
        }

        // Bubble grid
        val startIdx = (pageNumber - 1) * OmrSheetSpec.ITEMS_PER_PAGE
        val endIdx = (startIdx + OmrSheetSpec.ITEMS_PER_PAGE).coerceAtMost(exam.itemCount)
        val radius = OmrSheetSpec.BUBBLE_RADIUS_PT * sx
        for (globalIdx in startIdx until endIdx) {
            val idxOnPage = globalIdx - startIdx
            val isTf = items.getOrNull(globalIdx)?.questionType == "TF"
            val opts = when {
                isTf -> 2
                exam.optionType == "MC_5" -> 5
                else -> 4
            }
            for (o in 0 until opts) {
                val (bu, bv) = OmrSheetSpec.itemPosition(idxOnPage, o)
                drawCircle(
                    color = Color.Black,
                    radius = radius,
                    center = Offset(toX(bu), toY(bv)),
                    style = Stroke(width = 1.2f)
                )
            }
        }
    }
}
