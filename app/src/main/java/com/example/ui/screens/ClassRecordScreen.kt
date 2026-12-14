package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import com.example.data.local.*
import com.example.domain.grading.DepEdGrading
import com.example.export.CsvAndBackupManager
import com.example.export.ExcelXlsxExporter
import com.example.export.PrintAndShareHelper
import com.example.ui.components.AppIcons
import com.example.ui.theme.FailCoral
import com.example.ui.theme.PassEmerald
import com.example.ui.theme.WarnAmber
import com.example.ui.viewmodel.AppViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClassRecordScreen(
    classId: Long,
    viewModel: AppViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val schoolClass by viewModel.repository.observeClassById(classId).collectAsState(initial = null)
    val settings by viewModel.settings.collectAsState()
    val students by viewModel.repository.observeStudents(classId).collectAsState(initial = emptyList())
    val activities by viewModel.repository.observeActivities(classId).collectAsState(initial = emptyList())
    val scores by viewModel.repository.observeScores(classId).collectAsState(initial = emptyList())

    // 1..4 = Quarters, 5 = Final Grade summary
    var selectedTab by remember { mutableIntStateOf(1) }
    var showAddActivityDialog by remember { mutableStateOf(false) }
    var editingScoreTarget by remember { mutableStateOf<Triple<GradeActivityEntity, StudentEntity, Double?>?>(null) }

    val cls = schoolClass

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Class Record", style = MaterialTheme.typography.titleLarge)
                        Text(
                            cls?.let { "${it.name} • WW ${it.wwWeight.toInt()}% PT ${it.ptWeight.toInt()}% QA ${it.qaWeight.toInt()}%" } ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Bumalik")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            if (cls == null) return@IconButton
                            scope.launch {
                                val file = withContext(Dispatchers.IO) {
                                    val exams = viewModel.repository.observeExamsByClass(classId).firstOrNull().orEmpty()
                                    val scansMap = exams.associate { it.id to viewModel.repository.getScansByExam(it.id) }
                                    val itemsMap = exams.associate { it.id to viewModel.repository.getExamItems(it.id) }
                                    val comps = viewModel.repository.getCompetencies(classId)
                                    ExcelXlsxExporter.exportClassRecordAndExamsXlsx(
                                        context, cls, students, activities, scores, exams, scansMap, itemsMap, comps, settings
                                    )
                                }
                                PrintAndShareHelper.shareFile(
                                    context,
                                    file,
                                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                    "I-export ang Class Record (.xlsx)"
                                )
                            }
                        },
                        modifier = Modifier.testTag("export_xlsx_button")
                    ) {
                        Icon(AppIcons.FileDownload, contentDescription = "Export Excel (.xlsx)")
                    }
                    IconButton(
                        onClick = {
                            if (cls == null) return@IconButton
                            scope.launch {
                                val file = withContext(Dispatchers.IO) {
                                    CsvAndBackupManager.exportClassRecordCsv(context, cls, students, activities, scores)
                                }
                                PrintAndShareHelper.shareFile(context, file, "text/csv", "I-export ang Class Record (.csv)")
                            }
                        }
                    ) {
                        Icon(AppIcons.Description, contentDescription = "Export CSV")
                    }
                }
            )
        },
        floatingActionButton = {
            if (selectedTab in 1..4) {
                ExtendedFloatingActionButton(
                    onClick = { showAddActivityDialog = true },
                    icon = { Icon(Icons.Default.Add, null) },
                    text = { Text("Bagong Gawain") },
                    modifier = Modifier.testTag("add_activity_fab")
                )
            }
        }
    ) { innerPadding ->
        if (cls == null) {
            Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                // Quarter + Final selector
                TabRow(selectedTabIndex = selectedTab - 1) {
                    (1..4).forEach { q ->
                        Tab(
                            selected = selectedTab == q,
                            onClick = { selectedTab = q },
                            text = { Text("Q$q") }
                        )
                    }
                    Tab(
                        selected = selectedTab == 5,
                        onClick = { selectedTab = 5 },
                        text = { Text("Final") }
                    )
                }

                // Transmutation toggle strip
                Surface(color = MaterialTheme.colorScheme.surfaceVariant) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            if (cls.useTransmutation) "DepEd Official Transmutation" else "Walang Transmutation (Direct)",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Switch(
                            checked = cls.useTransmutation,
                            onCheckedChange = { checked ->
                                viewModel.saveClass(cls.copy(useTransmutation = checked))
                            }
                        )
                    }
                }

                if (selectedTab in 1..4) {
                    val quarterActivities = remember(activities, selectedTab) {
                        activities.filter { it.quarter == selectedTab }
                    }
                    QuarterRecordContent(
                        schoolClass = cls,
                        quarter = selectedTab,
                        students = students,
                        activities = quarterActivities,
                        scores = scores,
                        onTapScore = { act, stu, cur ->
                            editingScoreTarget = Triple(act, stu, cur)
                        },
                        onDeleteActivity = { viewModel.deleteActivity(it) }
                    )
                } else {
                    FinalSummaryContent(
                        schoolClass = cls,
                        students = students,
                        activities = activities,
                        scores = scores
                    )
                }
            }
        }
    }

    if (showAddActivityDialog && selectedTab in 1..4) {
        AddGradeActivityDialog(
            classId = classId,
            quarter = selectedTab,
            onDismiss = { showAddActivityDialog = false },
            onSave = {
                viewModel.saveActivity(it)
                showAddActivityDialog = false
            }
        )
    }

    editingScoreTarget?.let { (activity, student, current) ->
        var scoreText by remember { mutableStateOf(current?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() } ?: "") }
        AlertDialog(
            onDismissRequest = { editingScoreTarget = null },
            title = { Text("${student.fullName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${activity.title} (${activity.componentType}) • HPS: ${activity.maxScore}")
                    OutlinedTextField(
                        value = scoreText,
                        onValueChange = { scoreText = it },
                        label = { Text("Iskor (iwanang blangko para 0 / missing)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val v = scoreText.trim().toDoubleOrNull()?.coerceIn(0.0, activity.maxScore)
                    if (scoreText.isNotBlank() && v == null) {
                        Toast.makeText(context, "Hindi wastong numero", Toast.LENGTH_SHORT).show()
                    } else {
                        viewModel.setActivityScore(activity.id, student.id, v)
                        editingScoreTarget = null
                    }
                }) { Text("I-save") }
            },
            dismissButton = {
                TextButton(onClick = { editingScoreTarget = null }) { Text("Kanselahin") }
            }
        )
    }
}

@Composable
private fun QuarterRecordContent(
    schoolClass: SchoolClassEntity,
    quarter: Int,
    students: List<StudentEntity>,
    activities: List<GradeActivityEntity>,
    scores: List<ActivityScoreEntity>,
    onTapScore: (GradeActivityEntity, StudentEntity, Double?) -> Unit,
    onDeleteActivity: (GradeActivityEntity) -> Unit
) {
    val grades = remember(schoolClass, quarter, students, activities, scores) {
        DepEdGrading.computeQuarterGrades(schoolClass, quarter, students, activities, scores)
    }
    val scoreMap = remember(scores) { scores.associateBy { it.activityId to it.studentId } }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (activities.isNotEmpty()) {
            item {
                Text("Mga Gawain sa Markahan $quarter", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    activities.forEach { act ->
                        InputChip(
                            selected = false,
                            onClick = {},
                            label = { Text("${act.componentType}: ${act.title} (/${act.maxScore.toInt()})") },
                            trailingIcon = {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Burahin",
                                    modifier = Modifier.size(16.dp).clickable { onDeleteActivity(act) }
                                )
                            }
                        )
                    }
                }
            }
        }

        if (students.isEmpty()) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Text(
                        "Magdagdag muna ng mag-aaral sa detalye ng klase.",
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            items(grades, key = { it.student.id }, contentType = { "student_quarter_card" }) { qg ->
                val gradeColor = if (qg.termGrade >= 75) PassEmerald else FailCoral
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${qg.student.studentNumber} • ${qg.student.fullName}", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Initial: ${String.format(Locale.US, "%.2f", qg.initialGrade)} • ${qg.descriptorFil}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${qg.termGrade}",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = gradeColor
                                )
                                if (qg.isProvisional) {
                                    Text(
                                        "Pansamantala",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = WarnAmber
                                    )
                                }
                            }
                        }

                        // Component summary pills
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            ComponentBadge("WW", qg.ww, Modifier.weight(1f))
                            ComponentBadge("PT", qg.pt, Modifier.weight(1f))
                            ComponentBadge("QA", qg.qa, Modifier.weight(1f))
                        }

                        // Editable raw scores per activity
                        if (activities.isNotEmpty()) {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                activities.forEach { act ->
                                    val sc = scoreMap[act.id to qg.student.id]?.score
                                    OutlinedButton(
                                        onClick = { onTapScore(act, qg.student, sc) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            "${act.title.take(10)}: ${sc?.let { if (it % 1.0 == 0.0) it.toInt() else it } ?: "0"}/${act.maxScore.toInt()}",
                                            style = MaterialTheme.typography.labelSmall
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
}

@Composable
private fun ComponentBadge(
    label: String,
    summary: com.example.domain.grading.ComponentSummary,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.small,
        modifier = modifier
    ) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Text(
                "$label (${summary.weightPercent.toInt()}%)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "${summary.totalScore.toInt()}/${summary.highestPossibleScore.toInt()} → ${String.format(Locale.US, "%.1f", summary.weightedScore)}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun FinalSummaryContent(
    schoolClass: SchoolClassEntity,
    students: List<StudentEntity>,
    activities: List<GradeActivityEntity>,
    scores: List<ActivityScoreEntity>
) {
    val finals = remember(schoolClass, students, activities, scores) {
        DepEdGrading.computeFinalGrades(schoolClass, students, activities, scores)
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(finals, key = { it.student.id }, contentType = { "student_final_card" }) { fg ->
            val fgNum = fg.finalGrade ?: 0
            val color = if (fgNum >= 75) PassEmerald else FailCoral
            val qSummary = remember(fg) {
                (1..4).joinToString("  ") { q ->
                    "Q$q:${fg.quarterGrades[q]?.termGrade ?: "-"}"
                }
            }
            ElevatedCard(Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(fg.student.fullName, style = MaterialTheme.typography.titleMedium)
                        Text(qSummary, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            if (fg.isProvisional) "${fg.descriptorFil} (Pansamantala)" else fg.descriptorFil,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Text(
                        fg.finalGrade?.toString() ?: "-",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = color
                    )
                }
            }
        }
    }
}

@Composable
private fun AddGradeActivityDialog(
    classId: Long,
    quarter: Int,
    onDismiss: () -> Unit,
    onSave: (GradeActivityEntity) -> Unit
) {
    var component by remember { mutableStateOf("WW") }
    var title by remember { mutableStateOf("") }
    var maxScore by remember { mutableStateOf("20") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Bagong Gawain (Markahan $quarter)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("WW", "PT", "QA").forEach { c ->
                        FilterChip(
                            selected = component == c,
                            onClick = { component = c },
                            label = { Text(c) }
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Pamagat (hal. Quiz 1 o Project)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = maxScore,
                    onValueChange = { maxScore = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Highest Possible Score (HPS)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val hps = maxScore.toDoubleOrNull() ?: 0.0
            Button(
                enabled = title.isNotBlank() && hps > 0.0,
                onClick = {
                    onSave(
                        GradeActivityEntity(
                            classId = classId,
                            quarter = quarter,
                            componentType = component,
                            title = title.trim(),
                            maxScore = hps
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
