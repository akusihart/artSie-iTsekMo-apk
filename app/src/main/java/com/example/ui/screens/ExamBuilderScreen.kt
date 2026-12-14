package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.CompetencyEntity
import com.example.data.local.ExamEntity
import com.example.data.local.ExamItemEntity
import com.example.domain.grading.ExamScoringEngine
import com.example.ui.components.AppIcons
import com.example.ui.viewmodel.AppViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamBuilderScreen(
    classId: Long,
    examId: Long,
    viewModel: AppViewModel,
    onBack: () -> Unit,
    onScanKeySheet: (Long) -> Unit,
    onSavedAndPrint: (Long) -> Unit
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    val competencies by viewModel.repository.observeCompetencies(classId).collectAsState(initial = emptyList())
    val scannedKeyBuffer by viewModel.scannedKeyBuffer.collectAsState()

    var loaded by remember { mutableStateOf(examId == 0L) }
    var title by remember { mutableStateOf("") }
    var quarter by remember { mutableIntStateOf(1) }
    var componentType by remember { mutableStateOf("QA") }
    var itemCountText by remember { mutableStateOf("25") }
    var optionType by remember { mutableStateOf("MC_4") }
    var defaultPointsText by remember { mutableStateOf("1") }
    var passingPercentText by remember(examId) {
        mutableStateOf(settings.defaultPassingPercent.toString())
    }
    var passingPercentTouched by remember(examId) { mutableStateOf(false) }
    var itemsState by remember {
        mutableStateOf(
            List(25) { idx ->
                ExamItemEntity(examId = 0L, itemNumber = idx + 1, questionType = "MC", correctAnswers = "A", points = 1.0)
            }
        )
    }

    var showPasteDialog by remember { mutableStateOf(false) }
    var editingPointsItemIndex by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(examId, settings.defaultPassingPercent) {
        if (examId == 0L && !passingPercentTouched) {
            passingPercentText = settings.defaultPassingPercent.toString()
        }
    }

    LaunchedEffect(examId) {
        if (examId != 0L) {
            val existing = viewModel.repository.getExam(examId)
            val existingItems = viewModel.repository.getExamItems(examId)
            if (existing != null) {
                title = existing.title
                quarter = existing.quarter
                componentType = existing.componentType
                itemCountText = existing.itemCount.toString()
                optionType = existing.optionType
                defaultPointsText = existing.defaultPoints.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() }
                passingPercentText = existing.passingPercent.toInt().toString()
                itemsState = if (existingItems.isNotEmpty()) existingItems else List(existing.itemCount) { idx ->
                    ExamItemEntity(examId = examId, itemNumber = idx + 1, questionType = "MC", correctAnswers = "A", points = existing.defaultPoints)
                }
            }
            loaded = true
        }
    }

    // Apply scanned answer key if returning from CameraX Key Scan mode
    LaunchedEffect(scannedKeyBuffer) {
        val buf = scannedKeyBuffer
        if (buf != null && buf.isNotEmpty()) {
            itemsState = itemsState.map { item ->
                val detected = buf[item.itemNumber]
                if (detected != null) item.copy(correctAnswers = detected) else item
            }
            viewModel.setScannedKeyBuffer(null)
            Toast.makeText(context, "Nailagay ang na-scan na Answer Key (${buf.size} items).", Toast.LENGTH_SHORT).show()
        }
    }

    fun resizeItems(newCount: Int) {
        val clamped = newCount.coerceIn(1, 200)
        val defPts = defaultPointsText.toDoubleOrNull() ?: 1.0
        val current = itemsState
        itemsState = List(clamped) { idx ->
            current.getOrNull(idx) ?: ExamItemEntity(
                examId = examId,
                itemNumber = idx + 1,
                questionType = if (optionType == "MIXED_TF") "MC" else "MC",
                correctAnswers = "A",
                points = defPts
            )
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (examId == 0L) "Bagong Pagsusulit" else "I-edit ang Pagsusulit") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Bumalik")
                    }
                },
                actions = {
                    Button(
                        enabled = title.isNotBlank() && itemsState.isNotEmpty(),
                        onClick = {
                            val entity = ExamEntity(
                                id = examId,
                                classId = classId,
                                title = title.trim(),
                                quarter = quarter,
                                componentType = componentType,
                                itemCount = itemsState.size,
                                optionType = optionType,
                                defaultPoints = defaultPointsText.toDoubleOrNull() ?: 1.0,
                                passingPercent = passingPercentText.toDoubleOrNull() ?: 75.0
                            )
                            viewModel.saveExam(entity, itemsState) { savedId ->
                                Toast.makeText(context, "Na-save ang pagsusulit!", Toast.LENGTH_SHORT).show()
                                onSavedAndPrint(savedId)
                            }
                        },
                        modifier = Modifier.padding(end = 8.dp).testTag("save_exam_button")
                    ) {
                        Text("I-save")
                    }
                }
            )
        }
    ) { innerPadding ->
        if (!loaded) {
            Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            val onUpdateItem = remember {
                { idx: Int, updated: ExamItemEntity ->
                    itemsState = itemsState.toMutableList().also { it[idx] = updated }
                }
            }
            val onEditPointsAt = remember {
                { idx: Int -> editingPointsItemIndex = idx }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = title,
                                onValueChange = { title = it },
                                label = { Text("Pamagat ng Pagsusulit (hal. Quiz 1 o Periodical)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("exam_title_input")
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("Markahan:", style = MaterialTheme.typography.labelLarge)
                                (1..4).forEach { q ->
                                    FilterChip(
                                        selected = quarter == q,
                                        onClick = { quarter = q },
                                        label = { Text("Q$q") }
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                listOf("WW" to "WW", "PT" to "PT", "QA" to "QA", "NONE" to "Walang Link").forEach { (k, lbl) ->
                                    FilterChip(
                                        selected = componentType == k,
                                        onClick = { componentType = k },
                                        label = { Text(lbl) }
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = itemCountText,
                                    onValueChange = { v ->
                                        val digits = v.filter(Char::isDigit).take(3)
                                        itemCountText = digits
                                        digits.toIntOrNull()?.takeIf { it in 1..200 }?.let { resizeItems(it) }
                                    },
                                    label = { Text("Bilang ng items (1-200)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("exam_item_count_input")
                                )
                                OutlinedTextField(
                                    value = passingPercentText,
                                    onValueChange = {
                                        passingPercentTouched = true
                                        passingPercentText = it.filter(Char::isDigit).take(3)
                                    },
                                    label = { Text("Passing %") },
                                    singleLine = true,
                                    modifier = Modifier.weight(0.7f)
                                )
                            }

                            // Quick presets for item counts (up to 150+)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(20, 40, 50, 100, 150).forEach { preset ->
                                    AssistChip(
                                        onClick = {
                                            itemCountText = preset.toString()
                                            resizeItems(preset)
                                        },
                                        label = { Text("$preset") }
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(
                                    "MC_4" to "A–D (4)",
                                    "MC_5" to "A–E (5)",
                                    "MIXED_TF" to "May Tama/Mali"
                                ).forEach { (k, lbl) ->
                                    FilterChip(
                                        selected = optionType == k,
                                        onClick = { optionType = k },
                                        label = { Text(lbl) }
                                    )
                                }
                            }

                            if (optionType == "MIXED_TF") {
                                Text(
                                    "Paalala: Sa printed OMR sheet, ang Tama = A at ang Mali = B.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                // Answer key quick tools
                item {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = { showPasteDialog = true },
                            modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("paste_key_button")
                        ) {
                            Icon(AppIcons.ContentPaste, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("I-type / Paste Key")
                        }
                        FilledTonalButton(
                            onClick = {
                                if (examId != 0L) {
                                    onScanKeySheet(examId)
                                } else {
                                    if (title.isBlank()) title = "Bagong Pagsusulit"
                                    val tempExam = ExamEntity(
                                        classId = classId,
                                        title = title.trim(),
                                        quarter = quarter,
                                        componentType = componentType,
                                        itemCount = itemsState.size,
                                        optionType = optionType,
                                        defaultPoints = defaultPointsText.toDoubleOrNull() ?: 1.0,
                                        passingPercent = passingPercentText.toDoubleOrNull() ?: 75.0
                                    )
                                    viewModel.saveExam(tempExam, itemsState) { newId ->
                                        onScanKeySheet(newId)
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("scan_key_sheet_button")
                        ) {
                            Icon(AppIcons.QrCodeScanner, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("I-scan ang Key")
                        }
                    }
                }

                item {
                    val totalHps = remember(itemsState) { itemsState.sumOf { it.points } }
                    Text(
                        "Answer Key (${itemsState.size} items • HPS: $totalHps)",
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                itemsIndexed(
                    items = itemsState,
                    key = { _, it -> it.itemNumber },
                    contentType = { _, _ -> "answer_key_row" }
                ) { index, item ->
                    AnswerKeyRowCard(
                        index = index,
                        item = item,
                        optionType = optionType,
                        competencies = competencies,
                        onUpdateAt = onUpdateItem,
                        onEditPointsAt = onEditPointsAt
                    )
                }

                item { Spacer(Modifier.height(72.dp)) }
            }
        }
    }

    if (showPasteDialog) {
        PasteAnswerKeyDialog(
            itemCount = itemsState.size,
            isMixedTf = optionType == "MIXED_TF",
            onDismiss = { showPasteDialog = false },
            onApply = { parsedMap ->
                itemsState = itemsState.map { item ->
                    val ans = parsedMap[item.itemNumber]
                    if (ans != null) item.copy(correctAnswers = ans) else item
                }
                showPasteDialog = false
                Toast.makeText(context, "Na-update ang ${parsedMap.size} item(s).", Toast.LENGTH_SHORT).show()
            }
        )
    }

    editingPointsItemIndex?.let { idx ->
        val item = itemsState[idx]
        var ptsText by remember { mutableStateOf(item.points.toString()) }
        AlertDialog(
            onDismissRequest = { editingPointsItemIndex = null },
            title = { Text("Puntos ng Item #${item.itemNumber}") },
            text = {
                OutlinedTextField(
                    value = ptsText,
                    onValueChange = { ptsText = it },
                    label = { Text("Puntos") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    val v = ptsText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 1.0
                    itemsState = itemsState.toMutableList().also { it[idx] = item.copy(points = v) }
                    editingPointsItemIndex = null
                }) { Text("I-save") }
            },
            dismissButton = {
                TextButton(onClick = { editingPointsItemIndex = null }) { Text("Kanselahin") }
            }
        )
    }
}

@Composable
private fun AnswerKeyRowCard(
    index: Int,
    item: ExamItemEntity,
    optionType: String,
    competencies: List<CompetencyEntity>,
    onUpdateAt: (Int, ExamItemEntity) -> Unit,
    onEditPointsAt: (Int) -> Unit
) {
    val isTf = item.questionType == "TF"
    val options = remember(isTf, optionType) {
        when {
            isTf -> listOf("A", "B")
            optionType == "MC_5" -> listOf("A", "B", "C", "D", "E")
            else -> listOf("A", "B", "C", "D")
        }
    }
    val selectedSet = remember(item.correctAnswers) {
        item.correctAnswers.split(",").map { it.trim().uppercase() }.toSet()
    }
    val isBonus = "*" in selectedSet

    var compMenuOpen by remember { mutableStateOf(false) }
    val selectedComp = remember(competencies, item.competencyId) {
        competencies.firstOrNull { it.id == item.competencyId }
    }

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "${item.itemNumber}.",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.width(36.dp)
                )

                // Bubble taps
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    options.forEach { opt ->
                        val active = !isBonus && opt in selectedSet
                        val label = if (isTf) (if (opt == "A") "T" else "M") else opt
                        Surface(
                            shape = CircleShape,
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .clickable {
                                    val nextSet = if (active) {
                                        (selectedSet - opt - "*").ifEmpty { setOf(opt) }
                                    } else {
                                        // Allow multi-answer if tapping additional bubble, or replace when bonus was on
                                        if (isBonus) setOf(opt)
                                        else if (selectedSet.size == 1 && !active) setOf(opt)
                                        else selectedSet + opt
                                    }
                                    onUpdateAt(index, item.copy(correctAnswers = nextSet.sorted().joinToString(",")))
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }

                    // Bonus (*) chip
                    Surface(
                        shape = CircleShape,
                        color = if (isBonus) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .clickable {
                                val next = if (isBonus) "A" else "*"
                                onUpdateAt(index, item.copy(correctAnswers = next))
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "*",
                                color = if (isBonus) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }

                // Points pill
                TextButton(onClick = { onEditPointsAt(index) }, contentPadding = PaddingValues(horizontal = 6.dp)) {
                    Text("${item.points}pt", style = MaterialTheme.typography.labelMedium)
                }
            }

            // Secondary row: T/F toggle (if mixed) & Competency link
            if (optionType == "MIXED_TF" || competencies.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (optionType == "MIXED_TF") {
                        FilterChip(
                            selected = isTf,
                            onClick = {
                                val nextType = if (isTf) "MC" else "TF"
                                val fixedKey = if (nextType == "TF" && item.correctAnswers !in listOf("A", "B", "*")) "A" else item.correctAnswers
                                onUpdateAt(index, item.copy(questionType = nextType, correctAnswers = fixedKey))
                            },
                            label = { Text(if (isTf) "Tama/Mali" else "Multiple Choice", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                    if (competencies.isNotEmpty()) {
                        Box {
                            AssistChip(
                                onClick = { compMenuOpen = true },
                                label = { Text(selectedComp?.code ?: "Competency", style = MaterialTheme.typography.labelSmall) }
                            )
                            DropdownMenu(expanded = compMenuOpen, onDismissRequest = { compMenuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text("Walang Competency") },
                                    onClick = {
                                        onUpdateAt(index, item.copy(competencyId = null))
                                        compMenuOpen = false
                                    }
                                )
                                competencies.forEach { c ->
                                    DropdownMenuItem(
                                        text = { Text("${c.code}: ${c.description.take(40)}") },
                                        onClick = {
                                            onUpdateAt(index, item.copy(competencyId = c.id))
                                            compMenuOpen = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PasteAnswerKeyDialog(
    itemCount: Int,
    isMixedTf: Boolean,
    onDismiss: () -> Unit,
    onApply: (Map<Int, String>) -> Unit
) {
    var input by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("I-type o I-paste ang Answer Key") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Halimbawa: '1.A 2.B 3.A,C 4.*' o mag-paste ng column mula sa Excel (A, B, C bawat linya).",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    minLines = 4,
                    maxLines = 8,
                    placeholder = { Text("1.A 2.B 3.C 4.*") },
                    modifier = Modifier.fillMaxWidth().testTag("paste_key_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val map = ExamScoringEngine.parseAnswerKeyInput(input, itemCount, isMixedTf)
                    onApply(map)
                },
                modifier = Modifier.testTag("apply_pasted_key_button")
            ) {
                Text("Ilapat")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Kanselahin") }
        }
    )
}
