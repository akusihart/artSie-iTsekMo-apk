package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.CompetencyEntity
import com.example.data.local.ExamEntity
import com.example.data.local.StudentEntity
import com.example.export.CsvAndBackupManager
import com.example.ui.components.AppIcons
import com.example.ui.components.StudySegmentedTabRow
import com.example.ui.components.StudySubjectMonogram
import com.example.ui.components.StudyWeightSplitBar
import com.example.ui.components.studyDotGrid
import com.example.ui.theme.LocalAppPalette
import com.example.ui.viewmodel.AppViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClassDetailScreen(
    classId: Long,
    viewModel: AppViewModel,
    onBack: () -> Unit,
    onOpenClassRecord: () -> Unit,
    onCreateExam: () -> Unit,
    onEditExam: (Long) -> Unit,
    onPrintSheets: (Long) -> Unit,
    onScanExam: (Long) -> Unit,
    onViewExamResults: (Long) -> Unit
) {
    val schoolClass by viewModel.repository.observeClassById(classId).collectAsState(initial = null)
    val students by viewModel.repository.observeStudents(classId).collectAsState(initial = emptyList())
    val exams by viewModel.repository.observeExamsByClass(classId).collectAsState(initial = emptyList())
    val competencies by viewModel.repository.observeCompetencies(classId).collectAsState(initial = emptyList())

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showStudentDialog by remember { mutableStateOf(false) }
    var editingStudent by remember { mutableStateOf<StudentEntity?>(null) }
    var showCompetencyDialog by remember { mutableStateOf(false) }
    var editingComp by remember { mutableStateOf<CompetencyEntity?>(null) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val parsed = withContext(Dispatchers.IO) {
                    CsvAndBackupManager.parseStudentsFromUri(context, uri, classId)
                }
                if (parsed.isNotEmpty()) {
                    viewModel.importStudents(classId, parsed) { count ->
                        Toast.makeText(context, "Na-import ang $count mag-aaral.", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    Toast.makeText(context, "Walang nakuhang mag-aaral sa file.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val palette = LocalAppPalette.current

    Scaffold(
        containerColor = palette.bg,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = palette.bg.copy(alpha = 0.94f),
                    titleContentColor = palette.text
                ),
                title = {
                    Column {
                        Text(schoolClass?.name ?: "Klase", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            schoolClass?.let { "${it.subject} • S.Y. ${it.schoolYear}" } ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Bumalik")
                    }
                },
                actions = {
                    FilledTonalButton(
                        onClick = onOpenClassRecord,
                        shape = CircleShape,
                        modifier = Modifier.padding(end = 8.dp).testTag("open_class_record_button")
                    ) {
                        Icon(AppIcons.TableChart, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Class Record", fontWeight = FontWeight.SemiBold)
                    }
                }
            )
        },
        floatingActionButton = {
            when (selectedTab) {
                0 -> ExtendedFloatingActionButton(
                    onClick = { editingStudent = null; showStudentDialog = true },
                    containerColor = palette.accent,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = CircleShape,
                    icon = { Icon(AppIcons.PersonAdd, null) },
                    text = { Text("Mag-aaral", fontWeight = FontWeight.SemiBold) },
                    modifier = Modifier.testTag("add_student_fab")
                )
                1 -> ExtendedFloatingActionButton(
                    onClick = onCreateExam,
                    containerColor = palette.accent,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = CircleShape,
                    icon = { Icon(Icons.Default.Add, null) },
                    text = { Text("Bagong Exam", fontWeight = FontWeight.SemiBold) },
                    modifier = Modifier.testTag("add_exam_fab")
                )
                else -> ExtendedFloatingActionButton(
                    onClick = { editingComp = null; showCompetencyDialog = true },
                    containerColor = palette.accent,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = CircleShape,
                    icon = { Icon(Icons.Default.Add, null) },
                    text = { Text("Competency", fontWeight = FontWeight.SemiBold) },
                    modifier = Modifier.testTag("add_competency_fab")
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.bg)
                .studyDotGrid(palette.textMuted.copy(alpha = if (palette.isDark) 0.10f else 0.09f))
                .padding(innerPadding)
        ) {
            schoolClass?.let { cls ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = palette.card,
                    border = BorderStroke(1.dp, palette.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StudySubjectMonogram(
                            subjectOrTitle = cls.subject.ifBlank { cls.name },
                            seedId = cls.id
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "${cls.gradeLevel} - ${cls.section}",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.text
                            )
                            StudyWeightSplitBar(
                                wwWeight = cls.wwWeight,
                                ptWeight = cls.ptWeight,
                                qaWeight = cls.qaWeight
                            )
                        }
                    }
                }
            }

            StudySegmentedTabRow(
                tabs = listOf(
                    "Mag-aaral (${students.size})",
                    "Exam (${exams.size})",
                    "MELCs (${competencies.size})"
                ),
                selectedIndex = selectedTab,
                onSelect = { selectedTab = it }
            )

            when (selectedTab) {
                0 -> StudentsTab(
                    students = students,
                    onImportClick = {
                        importLauncher.launch(
                            arrayOf(
                                "text/csv",
                                "text/comma-separated-values",
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                "text/plain"
                            )
                        )
                    },
                    onEditStudent = { editingStudent = it; showStudentDialog = true },
                    onDeleteStudent = { viewModel.deleteStudent(it.id) }
                )
                1 -> ExamsTab(
                    exams = exams,
                    onEditExam = onEditExam,
                    onPrintSheets = onPrintSheets,
                    onScanExam = onScanExam,
                    onViewResults = onViewExamResults,
                    onDeleteExam = { viewModel.deleteExam(it.id) }
                )
                else -> CompetenciesTab(
                    competencies = competencies,
                    onEdit = { editingComp = it; showCompetencyDialog = true },
                    onDelete = { viewModel.deleteCompetency(it) }
                )
            }
        }
    }

    if (showStudentDialog) {
        StudentEditorDialog(
            classId = classId,
            nextNumber = "%03d".format(students.size + 1),
            initial = editingStudent,
            onDismiss = { showStudentDialog = false },
            onSave = {
                viewModel.saveStudent(it)
                showStudentDialog = false
            }
        )
    }

    if (showCompetencyDialog) {
        CompetencyEditorDialog(
            classId = classId,
            initial = editingComp,
            onDismiss = { showCompetencyDialog = false },
            onSave = {
                viewModel.saveCompetency(it)
                showCompetencyDialog = false
            }
        )
    }
}

@Composable
private fun StudentsTab(
    students: List<StudentEntity>,
    onImportClick: () -> Unit,
    onEditStudent: (StudentEntity) -> Unit,
    onDeleteStudent: (StudentEntity) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            OutlinedButton(
                onClick = onImportClick,
                modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("import_students_button")
            ) {
                Icon(AppIcons.UploadFile, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Mag-import mula sa Excel (.xlsx) o CSV")
            }
        }
        if (students.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp)) {
                        Text("Wala pang mag-aaral sa klase.", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Pindutin ang '+ Mag-aaral' o mag-import ng listahan para makagawa ng named OMR answer sheets.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(students, key = { it.id }, contentType = { "student_card" }) { st ->
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                text = st.studentNumber,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(st.fullName, style = MaterialTheme.typography.titleMedium)
                            val sub = buildString {
                                append(if (st.gender == "F") "Babae" else "Lalaki")
                                if (st.lrn.isNotBlank()) append(" • LRN: ${st.lrn}")
                            }
                            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onEditStudent(st) }) {
                            Icon(Icons.Default.Edit, contentDescription = "I-edit")
                        }
                        IconButton(onClick = { onDeleteStudent(st) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Burahin")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExamsTab(
    exams: List<ExamEntity>,
    onEditExam: (Long) -> Unit,
    onPrintSheets: (Long) -> Unit,
    onScanExam: (Long) -> Unit,
    onViewResults: (Long) -> Unit,
    onDeleteExam: (ExamEntity) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (exams.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp)) {
                        Text("Wala pang pagsusulit", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Pindutin ang '+ Bagong Exam' para gumawa ng answer key (hanggang 150+ items) at mag-print ng OMR sheets.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(exams, key = { it.id }, contentType = { "exam_card" }) { exam ->
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(exam.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${exam.itemCount} items • Q${exam.quarter} • ${exam.componentType} • Passing ${exam.passingPercent.toInt()}%",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onDeleteExam(exam) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Burahin ang Exam")
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = { onEditExam(exam.id) },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 8.dp)
                            ) {
                                Text("Key", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { onPrintSheets(exam.id) },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 8.dp)
                            ) {
                                Text("Print", maxLines = 1)
                            }
                            Button(
                                onClick = { onScanExam(exam.id) },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 8.dp)
                            ) {
                                Text("I-scan", maxLines = 1)
                            }
                            FilledTonalButton(
                                onClick = { onViewResults(exam.id) },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 8.dp)
                            ) {
                                Text("Resulta", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompetenciesTab(
    competencies: List<CompetencyEntity>,
    onEdit: (CompetencyEntity) -> Unit,
    onDelete: (CompetencyEntity) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (competencies.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp)) {
                        Text("Wala pang Learning Competencies", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Magdagdag ng MELCs / DepEd competencies (hal. M7NS-Ia-1) at i-link sa bawat item ng exam para sa Mastery Report.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(competencies, key = { it.id }, contentType = { "competency_card" }) { comp ->
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${comp.code} (Q${comp.quarter})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(comp.description, style = MaterialTheme.typography.bodyMedium)
                        }
                        IconButton(onClick = { onEdit(comp) }) {
                            Icon(Icons.Default.Edit, contentDescription = "I-edit")
                        }
                        IconButton(onClick = { onDelete(comp) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Burahin")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudentEditorDialog(
    classId: Long,
    nextNumber: String,
    initial: StudentEntity?,
    onDismiss: () -> Unit,
    onSave: (StudentEntity) -> Unit
) {
    var studentNumber by remember { mutableStateOf(initial?.studentNumber ?: nextNumber) }
    var fullName by remember { mutableStateOf(initial?.fullName ?: "") }
    var lrn by remember { mutableStateOf(initial?.lrn ?: "") }
    var gender by remember { mutableStateOf(initial?.gender ?: "M") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Bagong Mag-aaral" else "I-edit ang Mag-aaral") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Buong Pangalan (Apelyido, Pangalan)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("student_name_input")
                )
                OutlinedTextField(
                    value = studentNumber,
                    onValueChange = { studentNumber = it },
                    label = { Text("Student No. (para sa OMR Sheet)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("student_number_input")
                )
                OutlinedTextField(
                    value = lrn,
                    onValueChange = { lrn = it },
                    label = { Text("LRN (opsyonal, 12 digits)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = gender == "M",
                        onClick = { gender = "M" },
                        label = { Text("Lalaki (M)") }
                    )
                    FilterChip(
                        selected = gender == "F",
                        onClick = { gender = "F" },
                        label = { Text("Babae (F)") }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = fullName.isNotBlank() && studentNumber.isNotBlank(),
                onClick = {
                    onSave(
                        StudentEntity(
                            id = initial?.id ?: 0L,
                            classId = classId,
                            studentNumber = studentNumber.trim(),
                            lrn = lrn.trim(),
                            fullName = fullName.trim(),
                            gender = gender,
                            createdAt = initial?.createdAt ?: System.currentTimeMillis()
                        )
                    )
                },
                modifier = Modifier.testTag("save_student_button")
            ) {
                Text("I-save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Kanselahin") }
        }
    )
}

@Composable
private fun CompetencyEditorDialog(
    classId: Long,
    initial: CompetencyEntity?,
    onDismiss: () -> Unit,
    onSave: (CompetencyEntity) -> Unit
) {
    var code by remember { mutableStateOf(initial?.code ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var quarter by remember { mutableIntStateOf(initial?.quarter ?: 1) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Bagong Competency" else "I-edit ang Competency") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = { Text("Code (hal. M7NS-Ia-1)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Paglalarawan / Description") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..4).forEach { q ->
                        FilterChip(
                            selected = quarter == q,
                            onClick = { quarter = q },
                            label = { Text("Q$q") }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = code.isNotBlank() && description.isNotBlank(),
                onClick = {
                    onSave(
                        CompetencyEntity(
                            id = initial?.id ?: 0L,
                            classId = classId,
                            code = code.trim(),
                            description = description.trim(),
                            quarter = quarter
                        )
                    )
                }
            ) { Text("I-save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Kanselahin") }
        }
    )
}
