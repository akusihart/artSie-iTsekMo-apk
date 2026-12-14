package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.*
import com.example.domain.grading.ExamScoringEngine
import com.example.export.PrintAndShareHelper
import com.example.ui.components.AppIcons
import com.example.ui.theme.FailCoral
import com.example.ui.theme.PassEmerald
import com.example.ui.theme.WarnAmber
import com.example.ui.viewmodel.AppViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamResultsScreen(
    examId: Long,
    viewModel: AppViewModel,
    onBack: () -> Unit,
    onOpenScanner: () -> Unit
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    val exam by viewModel.repository.observeExam(examId).collectAsState(initial = null)
    val items by viewModel.repository.observeExamItems(examId).collectAsState(initial = emptyList())
    val scans by viewModel.repository.observeScansByExam(examId).collectAsState(initial = emptyList())
    val schoolClass by produceState<SchoolClassEntity?>(initialValue = null, exam?.classId) {
        value = exam?.classId?.let { viewModel.repository.getClassById(it) }
    }
    val competencies by produceState<List<CompetencyEntity>>(initialValue = emptyList(), exam?.classId) {
        value = exam?.classId?.let { viewModel.repository.getCompetencies(it) } ?: emptyList()
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedScanDetail by remember { mutableStateOf<ScanResultEntity?>(null) }

    val summary = remember(exam, items, scans, competencies) {
        exam?.let { ExamScoringEngine.computeExamSummary(it, items, scans, competencies) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(exam?.title ?: "Resulta ng Pagsusulit")
                        Text(
                            "${scans.size} Na-scan • Passing ${exam?.passingPercent?.toInt() ?: 75}%",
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
                    IconButton(onClick = onOpenScanner) {
                        Icon(AppIcons.QrCodeScanner, contentDescription = "Mag-scan pa")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Na-scan (${scans.size})") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Item Analysis") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Competencies") })
            }

            when (selectedTab) {
                0 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (summary != null && scans.isNotEmpty()) {
                            item {
                                SummaryBannerCard(summary)
                            }
                        }
                        if (scans.isEmpty()) {
                            item {
                                Card(Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("Wala pang na-scan na papel", style = MaterialTheme.typography.titleMedium)
                                        Button(onClick = onOpenScanner) {
                                            Icon(AppIcons.QrCodeScanner, null)
                                            Spacer(Modifier.width(8.dp))
                                            Text("Simulan ang Pag-scan")
                                        }
                                    }
                                }
                            }
                        } else {
                            items(scans, key = { it.id }) { scan ->
                                val statusColor = if (scan.passed) PassEmerald else FailCoral
                                ElevatedCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedScanDetail = scan }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(scan.studentNameSnapshot, style = MaterialTheme.typography.titleMedium)
                                            val dateStr = SimpleDateFormat("MMM dd, hh:mm a", Locale.getDefault())
                                                .format(Date(scan.scannedAt))
                                            Text(
                                                "No. ${scan.studentNumberSnapshot} • $dateStr",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                "${scan.totalScore} / ${scan.highestPossibleScore}",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = statusColor
                                            )
                                            Text(
                                                "${String.format(Locale.US, "%.1f", scan.percentage)}% • ${if (scan.passed) "PASADO" else "HINDI"}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = statusColor
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (summary != null) {
                            item { SummaryBannerCard(summary) }
                            items(summary.itemAnalysis, key = { it.itemNumber }) { row ->
                                ElevatedCard(Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                "Item #${row.itemNumber} (Key: ${row.correctAnswer})",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            val diffColor = when {
                                                row.difficultyIndex >= 75.0 -> PassEmerald
                                                row.difficultyIndex >= 50.0 -> WarnAmber
                                                else -> FailCoral
                                            }
                                            Text(
                                                "${row.correctCount}/${row.totalExaminees} (${String.format(Locale.US, "%.0f", row.difficultyIndex)}%)",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = diffColor
                                            )
                                        }
                                        LinearProgressIndicator(
                                            progress = { (row.difficultyIndex / 100.0).toFloat().coerceIn(0f, 1f) },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        val extra = buildString {
                                            row.competencyCode?.let { append("Competency: $it") }
                                            row.mostCommonWrongAnswer?.let {
                                                if (isNotEmpty()) append(" • ")
                                                append("Pinakamaraming mali: $it")
                                            }
                                        }
                                        if (extra.isNotBlank()) {
                                            Text(extra, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val rows = summary?.competencyMastery.orEmpty()
                        if (rows.isEmpty()) {
                            item {
                                Card(Modifier.fillMaxWidth()) {
                                    Text(
                                        "Walang naka-link na competency sa mga item ng exam na ito.",
                                        modifier = Modifier.padding(20.dp)
                                    )
                                }
                            }
                        } else {
                            items(rows, key = { it.competency.id }) { m ->
                                ElevatedCard(Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(m.competency.code, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text("${String.format(Locale.US, "%.1f", m.masteryPercent)}%", fontWeight = FontWeight.Bold)
                                        }
                                        Text(m.competency.description, style = MaterialTheme.typography.bodySmall)
                                        LinearProgressIndicator(
                                            progress = { (m.masteryPercent / 100.0).toFloat().coerceIn(0f, 1f) },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Text(
                                            "${m.masteryLabel} • Items: ${m.itemNumbers.joinToString(", ")}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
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

    // Per-student detail modal with Print / Share for parents + Delete scan
    selectedScanDetail?.let { scan ->
        val ex = exam
        if (ex != null) {
            val compMap = competencies.associateBy { it.id }
            val rawAnswers = ExamScoringEngine.parseRawAnswers(scan.rawAnswersJson)
            val calc = ExamScoringEngine.gradeStudentAnswers(ex, items, rawAnswers, compMap)

            AlertDialog(
                onDismissRequest = { selectedScanDetail = null },
                title = { Text("${scan.studentNameSnapshot} (${scan.totalScore}/${scan.highestPossibleScore})") },
                text = {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(calc.itemDetails, key = { it.itemNumber }) { d ->
                            val c = if (d.isCorrect) PassEmerald else FailCoral
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("${d.itemNumber}. Sagot: ${d.studentOptions.joinToString(",").ifBlank { "-" }} (Key: ${d.correctAnswers})")
                                Text(if (d.isCorrect) "✓ +${d.pointsEarned}" else "✗ 0", color = c, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        val pdf = PrintAndShareHelper.generateStudentReportPdf(
                            context, schoolClass, ex, scan, calc.itemDetails, settings
                        )
                        PrintAndShareHelper.shareFile(
                            context,
                            pdf,
                            "application/pdf",
                            "I-share ang Ulat para sa Magulang"
                        )
                    }) {
                        Icon(Icons.Default.Share, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Magulang PDF")
                    }
                },
                dismissButton = {
                    Row {
                        TextButton(onClick = {
                            viewModel.deleteScan(scan.id)
                            selectedScanDetail = null
                        }) {
                            Text("Burahin", color = MaterialTheme.colorScheme.error)
                        }
                        TextButton(onClick = { selectedScanDetail = null }) { Text("Isara") }
                    }
                }
            )
        }
    }
}

@Composable
private fun SummaryBannerCard(summary: com.example.domain.grading.ExamSummaryStats) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(14.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            StatColumn("Average", "${String.format(Locale.US, "%.1f", summary.averagePercent)}%")
            StatColumn("Pinakamataas", "${summary.highestScore}")
            StatColumn("Pinakamababa", "${summary.lowestScore}")
            StatColumn("Pasado", "${summary.passedCount}/${summary.scannedCount}")
        }
    }
}

@Composable
private fun StatColumn(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
