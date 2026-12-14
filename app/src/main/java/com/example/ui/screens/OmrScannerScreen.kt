package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.ImageDecoder
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.MediaStore
import android.util.Size
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.data.local.*
import com.example.domain.grading.ExamScoringEngine
import com.example.omr.OmrProcessor
import com.example.omr.OmrScanOutput
import com.example.omr.OmrSheetSpec
import com.example.omr.Point2D
import com.example.ui.components.AppIcons
import com.example.ui.theme.FailCoral
import com.example.ui.theme.PassEmerald
import com.example.ui.theme.WarnAmber
import com.example.ui.viewmodel.AppViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.concurrent.Executors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OmrScannerScreen(
    initialExamId: Long,
    keyScanMode: Boolean,
    viewModel: AppViewModel,
    onBack: () -> Unit,
    onOpenExamResults: (Long) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val allExams by viewModel.allExams.collectAsState()
    val settings by viewModel.settings.collectAsState()

    var selectedExamId by remember { mutableLongStateOf(initialExamId) }
    LaunchedEffect(allExams) {
        if (selectedExamId == 0L && allExams.isNotEmpty()) {
            selectedExamId = allExams.first().id
        }
    }

    val currentExam = allExams.firstOrNull { it.id == selectedExamId }
    val examItems by produceState<List<ExamItemEntity>>(initialValue = emptyList(), selectedExamId) {
        value = if (selectedExamId != 0L) viewModel.repository.getExamItems(selectedExamId) else emptyList()
    }
    val students by produceState<List<StudentEntity>>(initialValue = emptyList(), currentExam?.classId) {
        value = currentExam?.classId?.let { viewModel.repository.getStudents(it) } ?: emptyList()
    }
    val competencies by produceState<Map<Long, CompetencyEntity>>(initialValue = emptyMap(), currentExam?.classId) {
        value = currentExam?.classId?.let { viewModel.repository.getCompetencies(it).associateBy { c -> c.id } } ?: emptyMap()
    }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    var torchEnabled by remember { mutableStateOf(false) }
    var detectedQuad by remember { mutableStateOf<List<Point2D>>(emptyList()) }
    var pausedForReview by remember { mutableStateOf(false) }
    var mergedPages by remember { mutableStateOf<Map<Int, List<ScannedItemAnswer>>>(emptyMap()) }
    var matchedStudent by remember { mutableStateOf<StudentEntity?>(null) }
    var wrongExamCandidate by remember { mutableStateOf<ExamEntity?>(null) }
    var duplicateScanExisting by remember { mutableStateOf<ScanResultEntity?>(null) }
    var editingItem by remember { mutableStateOf<ScannedItemAnswer?>(null) }
    var examSelectorExpanded by remember { mutableStateOf(false) }

    val totalPagesExpected = currentExam?.let { OmrSheetSpec.pageCountFor(it.itemCount) } ?: 1

    val toneGenerator = remember {
        try {
            ToneGenerator(AudioManager.STREAM_NOTIFICATION, 90)
        } catch (_: Exception) {
            null
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            try {
                toneGenerator?.release()
            } catch (_: Exception) {
            }
        }
    }

    val vibrator = remember(context) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        } catch (_: Exception) {
            null
        }
    }

    fun triggerScanFeedback() {
        if (settings.beepOnScan) {
            try {
                toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP, 150)
            } catch (_: Exception) {
            }
        }
        if (settings.vibrateOnScan) {
            try {
                if (vibrator?.hasVibrator() == true) {
                    vibrator.vibrate(
                        VibrationEffect.createOneShot(90L, VibrationEffect.DEFAULT_AMPLITUDE)
                    )
                }
            } catch (_: Exception) {
            }
        }
    }

    fun handleScanDetection(output: OmrScanOutput, exam: ExamEntity) {
        triggerScanFeedback()
        // Check if sheet belongs to a different exam
        val strip = output.decodedStrip
        if (strip != null && strip.isChecksumValid && strip.examIdLow12 != (exam.id and 0xFFFL).toInt()) {
            val other = allExams.firstOrNull { (it.id and 0xFFFL).toInt() == strip.examIdLow12 }
            if (other != null) {
                wrongExamCandidate = other
                pausedForReview = true
                return
            }
        }

        // Match student by encoded studentCode
        if (strip != null && strip.isChecksumValid && strip.studentCode > 0) {
            val found = students.firstOrNull { OmrSheetSpec.studentCodeFor(it.id) == strip.studentCode }
            if (found != null) matchedStudent = found
        }

        // Merge page answers
        val updatedPages = mergedPages.toMutableMap()
        updatedPages[output.pageNumber] = output.answers
        mergedPages = updatedPages
        pausedForReview = true

        // Check duplicate if student matched and not keyScanMode
        val stu = matchedStudent
        if (!keyScanMode && stu != null) {
            scope.launch {
                duplicateScanExisting = viewModel.repository.findExistingScan(exam.id, stu.studentNumber)
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val exam = currentExam
        if (uri != null && exam != null) {
            scope.launch {
                val output = withContext(Dispatchers.IO) {
                    val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, _, _ ->
                            decoder.isMutableRequired = false
                            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                        }
                    } else {
                        @Suppress("DEPRECATION")
                        MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                    }
                    val frame = OmrProcessor.bitmapToGrayFrame(bmp)
                    OmrProcessor.processFrame(frame, exam, examItems)
                }
                if (output != null) {
                    handleScanDetection(output, exam)
                } else {
                    Toast.makeText(
                        context,
                        "Hindi makita ang 4 na corner alignment markers sa larawan.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(if (keyScanMode) "I-scan ang Answer Key" else "OMR Camera Scanner")
                        if (currentExam != null) {
                            Text(
                                currentExam.title,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Bumalik")
                    }
                },
                actions = {
                    if (!keyScanMode && allExams.isNotEmpty()) {
                        Box {
                            TextButton(onClick = { examSelectorExpanded = true }) {
                                Text("Exam")
                                Icon(Icons.Default.ArrowDropDown, null)
                            }
                            DropdownMenu(
                                expanded = examSelectorExpanded,
                                onDismissRequest = { examSelectorExpanded = false }
                            ) {
                                allExams.forEach { ex ->
                                    DropdownMenuItem(
                                        text = { Text("${ex.title} (${ex.itemCount} items)") },
                                        onClick = {
                                            selectedExamId = ex.id
                                            mergedPages = emptyMap()
                                            matchedStudent = null
                                            pausedForReview = false
                                            examSelectorExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                    IconButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.testTag("pick_omr_image_button")
                    ) {
                        Icon(AppIcons.PhotoLibrary, contentDescription = "Piliin mula sa Gallery")
                    }
                }
            )
        }
    ) { innerPadding ->
        val exam = currentExam
        if (exam == null) {
            Box(Modifier.fillMaxSize().padding(innerPadding).padding(24.dp), contentAlignment = Alignment.Center) {
                Text(
                    "Gumawa muna ng klase at pagsusulit bago mag-scan ng papel.",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        } else if (!hasCameraPermission) {
            Box(Modifier.fillMaxSize().padding(innerPadding).padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(AppIcons.CameraAlt, null, modifier = Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
                    Text("Kailangan ang Camera para mag-scan", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Ginagamit lamang ang camera para basahin ang shaded bubbles sa papel. Walang ina-upload sa internet.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Button(
                        onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text("Payagan ang Camera")
                    }
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    ) {
                        Text("O pumili ng larawan mula sa Gallery")
                    }
                }
            }
        } else {
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
                DisposableEffect(Unit) {
                    onDispose { cameraExecutor.shutdown() }
                }

                // Live CameraX Preview + throttled ImageAnalysis using up-to-date Compose state
                var cameraControl by remember { mutableStateOf<androidx.camera.core.CameraControl?>(null) }
                LaunchedEffect(torchEnabled, cameraControl) {
                    cameraControl?.enableTorch(torchEnabled)
                }

                val latestExam by rememberUpdatedState(exam)
                val latestItems by rememberUpdatedState(examItems)
                val latestPaused by rememberUpdatedState(pausedForReview)
                val latestOnScanDetected by rememberUpdatedState<(OmrScanOutput, ExamEntity) -> Unit> { out, ex ->
                    handleScanDetection(out, ex)
                }

                AndroidView(
                    factory = { ctx ->
                        val previewView = PreviewView(ctx).apply {
                            implementationMode = PreviewView.ImplementationMode.PERFORMANCE
                        }
                        val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                        cameraProviderFuture.addListener({
                            val cameraProvider = cameraProviderFuture.get()
                            val preview = Preview.Builder().build().also {
                                it.setSurfaceProvider(previewView.surfaceProvider)
                            }
                            val resolutionSelector = ResolutionSelector.Builder()
                                .setResolutionStrategy(
                                    ResolutionStrategy(
                                        Size(960, 720),
                                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                                    )
                                )
                                .build()
                            val analysis = ImageAnalysis.Builder()
                                .setResolutionSelector(resolutionSelector)
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .build()

                            var lastAnalyzedMs = 0L
                            analysis.setAnalyzer(cameraExecutor) { imageProxy ->
                                try {
                                    if (!latestPaused) {
                                        val now = System.currentTimeMillis()
                                        if (now - lastAnalyzedMs >= 85L) {
                                            lastAnalyzedMs = now
                                            val curExam = latestExam
                                            val curItems = latestItems
                                            val frame = OmrProcessor.imageProxyToGrayFrame(imageProxy)
                                            val res = OmrProcessor.processFrame(frame, curExam, curItems)
                                            previewView.post {
                                                if (res != null) {
                                                    detectedQuad = res.detectedCornersNormalized
                                                    if (res.confidenceScore >= 0.70f && !latestPaused) {
                                                        latestOnScanDetected(res, curExam)
                                                    }
                                                } else if (detectedQuad.isNotEmpty()) {
                                                    detectedQuad = emptyList()
                                                }
                                            }
                                        }
                                    }
                                } finally {
                                    imageProxy.close()
                                }
                            }

                            try {
                                cameraProvider.unbindAll()
                                val cam = cameraProvider.bindToLifecycle(
                                    lifecycleOwner,
                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                    preview,
                                    analysis
                                )
                                cameraControl = cam.cameraControl
                            } catch (_: Exception) {
                                // Ignore if device has no back camera in emulator
                            }
                        }, ContextCompat.getMainExecutor(ctx))
                        previewView
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Isolated viewfinder Canvas so polygon updates don't recompose the whole screen
                ScannerOverlayCanvas(
                    detectedQuadProvider = { detectedQuad },
                    modifier = Modifier.fillMaxSize()
                )

                // Top status & flash bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                        .align(Alignment.TopCenter),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ScannerStatusChip(hasQuadProvider = { detectedQuad.size == 4 })
                    IconButton(
                        onClick = { torchEnabled = !torchEnabled },
                        modifier = Modifier
                            .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                    ) {
                        Icon(
                            if (torchEnabled) AppIcons.FlashOn else AppIcons.FlashOff,
                            contentDescription = "Flash",
                            tint = Color.White
                        )
                    }
                }

                // Review Overlay Sheet when pausedForReview
                if (pausedForReview && mergedPages.isNotEmpty()) {
                    val combinedAnswers = remember(mergedPages) {
                        mergedPages.values.flatten().sortedBy { it.itemNumber }
                    }
                    if (keyScanMode) {
                        KeyScanReviewCard(
                            answers = combinedAnswers,
                            onRescan = {
                                mergedPages = emptyMap()
                                pausedForReview = false
                            },
                            onConfirmKey = {
                                val map = combinedAnswers.associate { ans ->
                                    ans.itemNumber to (ans.selectedOptions.firstOrNull() ?: "A")
                                }
                                viewModel.setScannedKeyBuffer(map)
                                onBack()
                            },
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    } else {
                        val calc = remember(exam, examItems, combinedAnswers, competencies) {
                            ExamScoringEngine.gradeStudentAnswers(exam, examItems, combinedAnswers, competencies)
                        }
                        StudentScanReviewCard(
                            exam = exam,
                            students = students,
                            matchedStudent = matchedStudent,
                            onSelectStudent = { stu ->
                                matchedStudent = stu
                                scope.launch {
                                    duplicateScanExisting = viewModel.repository.findExistingScan(exam.id, stu.studentNumber)
                                }
                            },
                            pagesScanned = mergedPages.keys.sorted(),
                            totalPagesExpected = totalPagesExpected,
                            calc = calc,
                            answers = combinedAnswers,
                            duplicateExisting = duplicateScanExisting,
                            onEditAnswer = { editingItem = it },
                            onScanNextPage = {
                                pausedForReview = false
                            },
                            onRescan = {
                                mergedPages = emptyMap()
                                duplicateScanExisting = null
                                pausedForReview = false
                            },
                            onSave = { replaceOld ->
                                scope.launch {
                                    val scanEntity = ScanResultEntity(
                                        examId = exam.id,
                                        studentId = matchedStudent?.id,
                                        studentNumberSnapshot = matchedStudent?.studentNumber ?: "N/A",
                                        studentNameSnapshot = matchedStudent?.fullName ?: "Hindi Nakilala",
                                        rawAnswersJson = ExamScoringEngine.encodeRawAnswers(combinedAnswers),
                                        pagesScanned = mergedPages.keys.sorted().joinToString(","),
                                        totalScore = calc.totalScore,
                                        highestPossibleScore = calc.highestPossibleScore,
                                        percentage = calc.percentage,
                                        passed = calc.passed
                                    )
                                    viewModel.repository.saveScanResultAndSyncClassRecord(
                                        scanEntity,
                                        replaceExistingId = if (replaceOld) duplicateScanExisting?.id else null
                                    )
                                    Toast.makeText(context, "Na-save ang marka!", Toast.LENGTH_SHORT).show()
                                    mergedPages = emptyMap()
                                    matchedStudent = null
                                    duplicateScanExisting = null
                                    pausedForReview = false
                                }
                            },
                            onViewResults = { onOpenExamResults(exam.id) },
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }
            }
        }
    }

    // Wrong exam alert
    wrongExamCandidate?.let { other ->
        AlertDialog(
            onDismissRequest = {
                wrongExamCandidate = null
                pausedForReview = false
            },
            title = { Text("Ibang Pagsusulit ang Na-detect") },
            text = { Text("Ang papel na ito ay para sa '${other.title}'. Lumipat sa pagsusulit na iyon?") },
            confirmButton = {
                Button(onClick = {
                    selectedExamId = other.id
                    wrongExamCandidate = null
                    mergedPages = emptyMap()
                    pausedForReview = false
                }) { Text("Lumipat") }
            },
            dismissButton = {
                TextButton(onClick = {
                    wrongExamCandidate = null
                    pausedForReview = false
                }) { Text("Ituloy dito") }
            }
        )
    }

    // Per-item manual answer override dialog
    editingItem?.let { ans ->
        val maxOpts = if (currentExam?.optionType == "MC_5") listOf("A", "B", "C", "D", "E") else listOf("A", "B", "C", "D")
        AlertDialog(
            onDismissRequest = { editingItem = null },
            title = { Text("Baguhin ang Sagot #${ans.itemNumber}") },
            text = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    maxOpts.forEach { opt ->
                        FilterChip(
                            selected = opt in ans.selectedOptions,
                            onClick = {
                                val updated = ans.copy(selectedOptions = listOf(opt), status = "OVERRIDDEN", confidence = 1f)
                                mergedPages = mergedPages.mapValues { (_, list) ->
                                    list.map { if (it.itemNumber == ans.itemNumber) updated else it }
                                }
                                editingItem = null
                            },
                            label = { Text(opt) }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val updated = ans.copy(selectedOptions = emptyList(), status = "OVERRIDDEN")
                    mergedPages = mergedPages.mapValues { (_, list) ->
                        list.map { if (it.itemNumber == ans.itemNumber) updated else it }
                    }
                    editingItem = null
                }) { Text("I-clear") }
            },
            dismissButton = {
                TextButton(onClick = { editingItem = null }) { Text("Isara") }
            }
        )
    }
}

@Composable
private fun KeyScanReviewCard(
    answers: List<ScannedItemAnswer>,
    onRescan: () -> Unit,
    onConfirmKey: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        tonalElevation = 8.dp
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Na-scan ang Answer Key (${answers.size} items)", style = MaterialTheme.typography.titleMedium)
            Text(
                answers.take(15).joinToString("  ") { "${it.itemNumber}.${it.selectedOptions.firstOrNull() ?: "-"}" },
                style = MaterialTheme.typography.labelMedium
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onRescan, modifier = Modifier.weight(1f)) { Text("I-scan Muli") }
                Button(onClick = onConfirmKey, modifier = Modifier.weight(1f)) { Text("Gamitin ang Key") }
            }
        }
    }
}

@Composable
private fun StudentScanReviewCard(
    exam: ExamEntity,
    students: List<StudentEntity>,
    matchedStudent: StudentEntity?,
    onSelectStudent: (StudentEntity) -> Unit,
    pagesScanned: List<Int>,
    totalPagesExpected: Int,
    calc: com.example.domain.grading.ExamGradeCalculation,
    answers: List<ScannedItemAnswer>,
    duplicateExisting: ScanResultEntity?,
    onEditAnswer: (ScannedItemAnswer) -> Unit,
    onScanNextPage: () -> Unit,
    onRescan: () -> Unit,
    onSave: (replaceOld: Boolean) -> Unit,
    onViewResults: () -> Unit,
    modifier: Modifier = Modifier
) {
    var studentMenuOpen by remember { mutableStateOf(false) }
    val statusColor = if (calc.passed) PassEmerald else FailCoral
    val ambiguousCount = remember(answers) {
        answers.count { it.status == "AMBIGUOUS" || it.status == "MULTIPLE" }
    }
    val itemDetailMap = remember(calc) {
        calc.itemDetails.associateBy { it.itemNumber }
    }
    val chunkedAnswers = remember(answers) {
        answers.chunked(5)
    }

    Surface(
        modifier = modifier.fillMaxWidth().heightIn(max = 420.dp),
        shape = MaterialTheme.shapes.large,
        tonalElevation = 8.dp
    ) {
        LazyColumn(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Box {
                            OutlinedButton(onClick = { studentMenuOpen = true }) {
                                Text(matchedStudent?.let { "${it.studentNumber} - ${it.fullName}" } ?: "Piliin ang Mag-aaral")
                                Icon(Icons.Default.ArrowDropDown, null)
                            }
                            DropdownMenu(expanded = studentMenuOpen, onDismissRequest = { studentMenuOpen = false }) {
                                students.forEach { st ->
                                    DropdownMenuItem(
                                        text = { Text("${st.studentNumber} - ${st.fullName}") },
                                        onClick = {
                                            onSelectStudent(st)
                                            studentMenuOpen = false
                                        }
                                    )
                                }
                            }
                        }
                        Text(
                            "Pahina: ${pagesScanned.joinToString(",")} / $totalPagesExpected",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(color = statusColor.copy(alpha = 0.14f), shape = MaterialTheme.shapes.medium) {
                        Column(
                            horizontalAlignment = Alignment.End,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                "${calc.totalScore} / ${calc.highestPossibleScore}",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = statusColor
                            )
                            Text(
                                "${String.format(Locale.US, "%.1f", calc.percentage)}% • ${if (calc.passed) "PASADO" else "HINDI NAKAPASA"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColor
                            )
                        }
                    }
                }
            }

            if (duplicateExisting != null) {
                item {
                    Surface(color = WarnAmber.copy(alpha = 0.15f), shape = MaterialTheme.shapes.small) {
                        Text(
                            "Paalala: Na-scan na si ${duplicateExisting.studentNameSnapshot} (${duplicateExisting.totalScore} pts). Pindutin ang 'Palitan' para i-update.",
                            style = MaterialTheme.typography.bodySmall,
                            color = WarnAmber,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }

            if (ambiguousCount > 0) {
                item {
                    Text(
                        "May $ambiguousCount item na malabo o dobleng shade (tap para baguhin):",
                        style = MaterialTheme.typography.bodySmall,
                        color = WarnAmber
                    )
                }
            }

            item {
                // Compact tap-to-override grid
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Tap item para i-override:", style = MaterialTheme.typography.labelMedium)
                }
            }

            items(chunkedAnswers, key = { row -> row.first().itemNumber }) { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    row.forEach { ans ->
                        val det = itemDetailMap[ans.itemNumber]
                        val bg = when {
                            ans.status == "AMBIGUOUS" || ans.status == "MULTIPLE" -> WarnAmber.copy(alpha = 0.2f)
                            det?.isCorrect == true -> PassEmerald.copy(alpha = 0.18f)
                            else -> FailCoral.copy(alpha = 0.18f)
                        }
                        Surface(
                            color = bg,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.weight(1f).clickable { onEditAnswer(ans) }
                        ) {
                            Text(
                                "${ans.itemNumber}:${ans.selectedOptions.joinToString(",").ifBlank { "-" }}",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onRescan, modifier = Modifier.weight(1f)) {
                        Text("I-scan Muli")
                    }
                    if (pagesScanned.size < totalPagesExpected) {
                        FilledTonalButton(onClick = onScanNextPage, modifier = Modifier.weight(1f)) {
                            Text("Sunod na Pahina")
                        }
                    }
                    if (duplicateExisting != null) {
                        Button(onClick = { onSave(true) }, modifier = Modifier.weight(1f)) {
                            Text("Palitan")
                        }
                    } else {
                        Button(onClick = { onSave(false) }, modifier = Modifier.weight(1f).testTag("save_scan_button")) {
                            Text("I-save")
                        }
                    }
                }
                TextButton(onClick = onViewResults, modifier = Modifier.fillMaxWidth()) {
                    Text("Tingnan ang Lahat ng Resulta")
                }
            }
        }
    }
}

@Composable
private fun ScannerOverlayCanvas(
    detectedQuadProvider: () -> List<Point2D>,
    modifier: Modifier = Modifier
) {
    val guideStroke = remember { Stroke(width = 4f) }
    val quadStroke = remember { Stroke(width = 7f) }
    val quadPath = remember { Path() }

    Canvas(modifier = modifier) {
        val quad = detectedQuadProvider()
        val marginX = size.width * 0.08f
        val marginY = size.height * 0.12f
        val guideColor = if (quad.size == 4) PassEmerald else Color.White.copy(alpha = 0.7f)
        drawRect(
            color = guideColor,
            topLeft = Offset(marginX, marginY),
            size = androidx.compose.ui.geometry.Size(size.width - marginX * 2, size.height - marginY * 2),
            style = guideStroke
        )
        if (quad.size == 4) {
            quadPath.reset()
            quadPath.moveTo(quad[0].x * size.width, quad[0].y * size.height)
            quadPath.lineTo(quad[1].x * size.width, quad[1].y * size.height)
            quadPath.lineTo(quad[3].x * size.width, quad[3].y * size.height)
            quadPath.lineTo(quad[2].x * size.width, quad[2].y * size.height)
            quadPath.close()
            drawPath(quadPath, color = PassEmerald, style = quadStroke)
        }
    }
}

@Composable
private fun ScannerStatusChip(
    hasQuadProvider: () -> Boolean
) {
    val detected = hasQuadProvider()
    Surface(
        color = Color.Black.copy(alpha = 0.68f),
        shape = MaterialTheme.shapes.medium
    ) {
        Text(
            text = if (detected) "Nakita ang papel! Sinusuri..." else "Itutok sa 4 na sulok ng papel",
            color = Color.White,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}
