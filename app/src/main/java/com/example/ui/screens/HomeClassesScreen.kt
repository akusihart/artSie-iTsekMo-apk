package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ClassWithCounts
import com.example.data.local.SchoolClassEntity
import com.example.domain.grading.DepEdPreset
import com.example.export.ExcelXlsxExporter
import com.example.export.PrintAndShareHelper
import com.example.ui.components.AppIcons
import com.example.ui.viewmodel.AppViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HomeClassesScreen(
    viewModel: AppViewModel,
    onOpenClass: (Long) -> Unit,
    onOpenClassRecord: (Long) -> Unit,
    onOpenScanner: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val classes by viewModel.classesWithCounts.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showClassDialog by remember { mutableStateOf(false) }
    var showSettingsModal by remember { mutableStateOf(false) }
    var editingClass by remember { mutableStateOf<SchoolClassEntity?>(null) }
    var deleteConfirmTarget by remember { mutableStateOf<ClassWithCounts?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Mga Klase", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "i-Tsek Mo • DepEd Class Record & OMR",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onOpenScanner,
                        modifier = Modifier.testTag("home_scan_button")
                    ) {
                        Icon(AppIcons.QrCodeScanner, contentDescription = "I-scan ang Papel")
                    }
                    IconButton(
                        onClick = { showSettingsModal = true },
                        modifier = Modifier.testTag("home_settings_button")
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    editingClass = null
                    showClassDialog = true
                },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Bagong Klase") },
                modifier = Modifier.testTag("add_class_fab")
            )
        }
    ) { innerPadding ->
        if (classes.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.widthIn(max = 460.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_empty_classroom_1797222457116),
                        contentDescription = "Teacher desk illustration",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .clip(MaterialTheme.shapes.large),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Text(
                        "Wala pang klase",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "Gumawa ng iyong unang klase para mag-print ng OMR bubble sheet, mag-scan gamit ang camera, at mag-compute ng DepEd class record.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(
                        onClick = {
                            editingClass = null
                            showClassDialog = true
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("empty_add_class_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Bagong Klase / Add Class")
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { viewModel.seedSampleClass() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("seed_sample_class_button")
                    ) {
                        Icon(AppIcons.School, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Maglagay ng Halimbawang Klase (Demo)")
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(classes, key = { it.id }) { item ->
                    var menuExpanded by remember { mutableStateOf(false) }

                    ElevatedCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                onClick = { onOpenClass(item.id) },
                                onLongClick = { menuExpanded = true }
                            )
                            .testTag("class_card_${item.id}")
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.name,
                                        style = MaterialTheme.typography.titleLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = "${item.subject} • ${item.gradeLevel} - ${item.section}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Box {
                                    IconButton(
                                        onClick = { menuExpanded = true },
                                        modifier = Modifier.testTag("class_menu_${item.id}")
                                    ) {
                                        Icon(Icons.Default.MoreVert, contentDescription = "Mga Opsyon")
                                    }
                                    DropdownMenu(
                                        expanded = menuExpanded,
                                        onDismissRequest = { menuExpanded = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("Buksan ang Class Record") },
                                            leadingIcon = { Icon(AppIcons.TableChart, null) },
                                            onClick = {
                                                menuExpanded = false
                                                onOpenClassRecord(item.id)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("I-edit ang Klase") },
                                            leadingIcon = { Icon(Icons.Default.Edit, null) },
                                            onClick = {
                                                menuExpanded = false
                                                editingClass = SchoolClassEntity(
                                                    id = item.id,
                                                    name = item.name,
                                                    subject = item.subject,
                                                    gradeLevel = item.gradeLevel,
                                                    section = item.section,
                                                    schoolYear = item.schoolYear,
                                                    gradingPreset = item.gradingPreset,
                                                    wwWeight = item.wwWeight,
                                                    ptWeight = item.ptWeight,
                                                    qaWeight = item.qaWeight,
                                                    useTransmutation = item.useTransmutation,
                                                    createdAt = item.createdAt
                                                )
                                                showClassDialog = true
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("I-export sa Excel (.xlsx)") },
                                            leadingIcon = { Icon(AppIcons.FileDownload, null) },
                                            onClick = {
                                                menuExpanded = false
                                                scope.launch {
                                                    val file = withContext(Dispatchers.IO) {
                                                        val repo = viewModel.repository
                                                        val cls = repo.getClassById(item.id) ?: return@withContext null
                                                        val students = repo.getStudents(item.id)
                                                        val acts = repo.getActivities(item.id)
                                                        val scores = repo.getScores(item.id)
                                                        val exams = repo.observeExamsByClass(item.id)
                                                        val examList = exams.firstOrNull().orEmpty()
                                                        val scansMap = examList.associate { it.id to repo.getScansByExam(it.id) }
                                                        val itemsMap = examList.associate { it.id to repo.getExamItems(it.id) }
                                                        val comps = repo.getCompetencies(item.id)
                                                        ExcelXlsxExporter.exportClassRecordAndExamsXlsx(
                                                            context, cls, students, acts, scores, examList, scansMap, itemsMap, comps, settings
                                                        )
                                                    }
                                                    if (file != null) {
                                                        PrintAndShareHelper.shareFile(
                                                            context,
                                                            file,
                                                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                                            "I-share ang Class Record (.xlsx)"
                                                        )
                                                    } else {
                                                        Toast.makeText(context, "Hindi ma-export ang klase", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            }
                                        )
                                        HorizontalDivider()
                                        DropdownMenuItem(
                                            text = { Text("Burahin", color = MaterialTheme.colorScheme.error) },
                                            leadingIcon = {
                                                Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error)
                                            },
                                            onClick = {
                                                menuExpanded = false
                                                deleteConfirmTarget = item
                                            }
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(12.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AssistChip(
                                    onClick = { onOpenClass(item.id) },
                                    label = { Text("${item.studentCount} Mag-aaral") },
                                    leadingIcon = { Icon(AppIcons.People, null, Modifier.size(16.dp)) }
                                )
                                AssistChip(
                                    onClick = { onOpenClass(item.id) },
                                    label = { Text("${item.examCount} Pagsusulit") },
                                    leadingIcon = { Icon(AppIcons.Assignment, null, Modifier.size(16.dp)) }
                                )
                                TextButton(onClick = { onOpenClassRecord(item.id) }) {
                                    Text("Class Record", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSettingsModal) {
        SettingsModalSheet(
            viewModel = viewModel,
            onDismiss = { showSettingsModal = false }
        )
    }

    if (showClassDialog) {
        ClassEditorDialog(
            initial = editingClass,
            onDismiss = { showClassDialog = false },
            onSave = { entity ->
                viewModel.saveClass(entity) {
                    showClassDialog = false
                }
            }
        )
    }

    deleteConfirmTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteConfirmTarget = null },
            title = { Text("Burahin ang Klase?") },
            text = { Text("Mabubura ang '${target.name}' kasama ang lahat ng mag-aaral, pagsusulit, at marka.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteClass(target.id)
                        deleteConfirmTarget = null
                    }
                ) {
                    Text("Burahin", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmTarget = null }) {
                    Text("Kanselahin")
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClassEditorDialog(
    initial: SchoolClassEntity?,
    onDismiss: () -> Unit,
    onSave: (SchoolClassEntity) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var subject by remember { mutableStateOf(initial?.subject ?: "") }
    var gradeLevel by remember { mutableStateOf(initial?.gradeLevel ?: "Grade 7") }
    var section by remember { mutableStateOf(initial?.section ?: "") }
    var schoolYear by remember { mutableStateOf(initial?.schoolYear ?: "2026-2027") }
    var selectedPreset by remember {
        mutableStateOf(DepEdPreset.entries.firstOrNull { it.key == initial?.gradingPreset } ?: DepEdPreset.LANGUAGES)
    }
    var ww by remember { mutableStateOf((initial?.wwWeight ?: selectedPreset.wwWeight).toInt().toString()) }
    var pt by remember { mutableStateOf((initial?.ptWeight ?: selectedPreset.ptWeight).toInt().toString()) }
    var qa by remember { mutableStateOf((initial?.qaWeight ?: selectedPreset.qaWeight).toInt().toString()) }
    var useTransmutation by remember { mutableStateOf(initial?.useTransmutation ?: true) }
    var presetMenuOpen by remember { mutableStateOf(false) }

    val wwVal = ww.toDoubleOrNull() ?: 0.0
    val ptVal = pt.toDoubleOrNull() ?: 0.0
    val qaVal = qa.toDoubleOrNull() ?: 0.0
    val weightsValid = kotlin.math.abs((wwVal + ptVal + qaVal) - 100.0) < 0.01

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Bagong Klase" else "I-edit ang Klase") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Pangalan ng Klase (hal. Grade 7 - Rizal)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("class_name_input")
                    )
                }
                item {
                    OutlinedTextField(
                        value = subject,
                        onValueChange = { subject = it },
                        label = { Text("Asignatura / Subject (hal. Mathematics 7)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("class_subject_input")
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = gradeLevel,
                            onValueChange = { gradeLevel = it },
                            label = { Text("Baitang") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = section,
                            onValueChange = { section = it },
                            label = { Text("Pangkat") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item {
                    OutlinedTextField(
                        value = schoolYear,
                        onValueChange = { schoolYear = it },
                        label = { Text("School Year") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    ExposedDropdownMenuBox(
                        expanded = presetMenuOpen,
                        onExpandedChange = { presetMenuOpen = it }
                    ) {
                        OutlinedTextField(
                            value = selectedPreset.labelFil,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("DepEd Weighting Preset") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = presetMenuOpen) },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = presetMenuOpen,
                            onDismissRequest = { presetMenuOpen = false }
                        ) {
                            DepEdPreset.entries.forEach { preset ->
                                DropdownMenuItem(
                                    text = { Text(preset.labelFil) },
                                    onClick = {
                                        selectedPreset = preset
                                        if (preset != DepEdPreset.CUSTOM) {
                                            ww = preset.wwWeight.toInt().toString()
                                            pt = preset.ptWeight.toInt().toString()
                                            qa = preset.qaWeight.toInt().toString()
                                        }
                                        presetMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = ww,
                            onValueChange = { ww = it.filter(Char::isDigit); selectedPreset = DepEdPreset.CUSTOM },
                            label = { Text("WW %") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = pt,
                            onValueChange = { pt = it.filter(Char::isDigit); selectedPreset = DepEdPreset.CUSTOM },
                            label = { Text("PT %") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = qa,
                            onValueChange = { qa = it.filter(Char::isDigit); selectedPreset = DepEdPreset.CUSTOM },
                            label = { Text("QA %") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (!weightsValid) {
                        Text(
                            "Ang kabuuang weight ay dapat 100%.",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Checkbox(checked = useTransmutation, onCheckedChange = { useTransmutation = it })
                        Text("Gamitin ang DepEd Transmutation Table", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank() && subject.isNotBlank() && weightsValid,
                onClick = {
                    onSave(
                        SchoolClassEntity(
                            id = initial?.id ?: 0L,
                            name = name.trim(),
                            subject = subject.trim(),
                            gradeLevel = gradeLevel.trim().ifBlank { "Grade 7" },
                            section = section.trim(),
                            schoolYear = schoolYear.trim().ifBlank { "2026-2027" },
                            gradingPreset = selectedPreset.key,
                            wwWeight = wwVal,
                            ptWeight = ptVal,
                            qaWeight = qaVal,
                            useTransmutation = useTransmutation,
                            createdAt = initial?.createdAt ?: System.currentTimeMillis()
                        )
                    )
                },
                modifier = Modifier.testTag("save_class_button")
            ) {
                Text("I-save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Kanselahin") }
        }
    )
}
