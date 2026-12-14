package com.example.ui.screens

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.ClassWithCounts
import com.example.data.local.SchoolClassEntity
import com.example.domain.grading.DepEdPreset
import com.example.export.ExcelXlsxExporter
import com.example.export.PrintAndShareHelper
import com.example.ui.components.AppIcons
import com.example.ui.components.SpotlightTutorialOverlay
import com.example.ui.components.StudyKpiTile
import com.example.ui.components.StudySectionHeader
import com.example.ui.components.StudySubjectMonogram
import com.example.ui.components.StudyWeightSplitBar
import com.example.ui.components.TutorialCoachStep
import com.example.ui.components.studyDotGrid
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAppPalette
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
    var showExitConfirmDialog by remember { mutableStateOf(false) }
    var showTutorial by remember { mutableStateOf(false) }
    var editingClass by remember { mutableStateOf<SchoolClassEntity?>(null) }
    var deleteConfirmTarget by remember { mutableStateOf<ClassWithCounts?>(null) }

    val targetBounds = remember { mutableStateMapOf<String, Rect>() }
    var overlayOrigin by remember { mutableStateOf(Offset.Zero) }

    LaunchedEffect(settings.isLoaded, settings.hasSeenTutorial) {
        if (settings.isLoaded && !settings.hasSeenTutorial) {
            showTutorial = true
        }
    }

    BackHandler(
        enabled = !showTutorial && !showSettingsModal && !showClassDialog && deleteConfirmTarget == null && !showExitConfirmDialog
    ) {
        showExitConfirmDialog = true
    }

    val palette = LocalAppPalette.current
    val totalStudents = remember(classes) { classes.sumOf { it.studentCount } }
    val totalExams = remember(classes) { classes.sumOf { it.examCount } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { overlayOrigin = it.positionInRoot() }
    ) {
    Scaffold(
        containerColor = palette.bg,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = palette.bg.copy(alpha = 0.94f),
                    titleContentColor = palette.text
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.teal),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.app_icon_fg),
                                contentDescription = "i-Tsek Mo",
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Column {
                            Text(
                                "i-Tsek Mo",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                settings.schoolName.ifBlank { "Classroom & Study Hub" },
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    Surface(
                        shape = CircleShape,
                        color = palette.card,
                        border = BorderStroke(1.dp, palette.outline),
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .onGloballyPositioned { targetBounds["scan"] = it.boundsInRoot() }
                    ) {
                        IconButton(
                            onClick = onOpenScanner,
                            modifier = Modifier.testTag("home_scan_button")
                        ) {
                            Icon(
                                AppIcons.QrCodeScanner,
                                contentDescription = "I-scan ang Papel",
                                tint = palette.accent
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = palette.card,
                        border = BorderStroke(1.dp, palette.outline),
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .onGloballyPositioned { targetBounds["settings"] = it.boundsInRoot() }
                    ) {
                        IconButton(
                            onClick = { showSettingsModal = true },
                            modifier = Modifier.testTag("home_settings_button")
                        ) {
                            Icon(
                                Icons.Default.Settings,
                                contentDescription = "Settings",
                                tint = palette.text
                            )
                        }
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
                containerColor = palette.accent,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = CircleShape,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Bagong Klase", fontWeight = FontWeight.SemiBold) },
                modifier = Modifier
                    .onGloballyPositioned { targetBounds["fab"] = it.boundsInRoot() }
                    .testTag("add_class_fab")
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.bg)
                .studyDotGrid(palette.textMuted.copy(alpha = if (palette.isDark) 0.11f else 0.10f))
                .padding(innerPadding)
        ) {
            if (classes.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = palette.card,
                        border = BorderStroke(1.dp, palette.outline),
                        modifier = Modifier.widthIn(max = 460.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(20.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = palette.accentContainer,
                                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.35f))
                            ) {
                                Text(
                                    text = "STUDY WORKSPACE • 100% OFFLINE",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = palette.accent,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Image(
                                painter = painterResource(id = R.drawable.img_empty_classroom_1797222457116),
                                contentDescription = "Teacher desk illustration",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(176.dp)
                                    .clip(RoundedCornerShape(18.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(modifier = Modifier.height(18.dp))
                            Text(
                                "Simulan ang Iyong Classroom Hub",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                "Gumawa ng klase para makapag-print ng OMR bubble sheet, mag-check ng papel gamit ang camera, at mag-compute ng DepEd class record.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textMuted
                            )
                            Spacer(modifier = Modifier.height(18.dp))
                            Button(
                                onClick = {
                                    editingClass = null
                                    showClassDialog = true
                                },
                                shape = CircleShape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .onGloballyPositioned { targetBounds["add_class"] = it.boundsInRoot() }
                                    .testTag("empty_add_class_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Bagong Klase / Add Class", fontWeight = FontWeight.SemiBold)
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = { viewModel.seedSampleClass() },
                                shape = CircleShape,
                                border = BorderStroke(1.dp, palette.outline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .onGloballyPositioned { targetBounds["demo_class"] = it.boundsInRoot() }
                                    .testTag("seed_sample_class_button")
                            ) {
                                Icon(AppIcons.School, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Maglagay ng Halimbawang Klase (Demo)")
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Study Dashboard Hero Summary Card
                    item {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = palette.card,
                            border = BorderStroke(1.dp, palette.outline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onGloballyPositioned { targetBounds["workspace_hero"] = it.boundsInRoot() }
                        ) {
                            Column(
                                modifier = Modifier
                                    .background(
                                        Brush.linearGradient(
                                            colors = listOf(
                                                palette.card,
                                                palette.accentContainer.copy(alpha = 0.42f)
                                            )
                                        )
                                    )
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "STUDY WORKSPACE",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 10.sp,
                                            letterSpacing = 1.4.sp,
                                            color = palette.accent,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = if (settings.teacherName.isNotBlank()) {
                                                "Magandang araw, ${settings.teacherName}!"
                                            } else {
                                                "Magandang araw, Teacher!"
                                            },
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.text
                                        )
                                    }
                                    FilledTonalButton(
                                        onClick = onOpenScanner,
                                        shape = CircleShape,
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                                    ) {
                                        Icon(AppIcons.QrCodeScanner, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("I-scan", fontWeight = FontWeight.SemiBold)
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    StudyKpiTile(
                                        value = "${classes.size}",
                                        label = "Mga Klase",
                                        accentColor = palette.accent,
                                        modifier = Modifier.weight(1f)
                                    )
                                    StudyKpiTile(
                                        value = "$totalStudents",
                                        label = "Mag-aaral",
                                        accentColor = palette.teal,
                                        modifier = Modifier.weight(1f)
                                    )
                                    StudyKpiTile(
                                        value = "$totalExams",
                                        label = "Pagsusulit",
                                        accentColor = palette.text,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    item {
                        StudySectionHeader(
                            title = "Mga Klase at Subject",
                            badge = "${classes.size} Aktibo",
                            modifier = Modifier.padding(start = 2.dp, end = 2.dp, top = 4.dp)
                        )
                    }

                    items(
                        items = classes,
                        key = { it.id },
                        contentType = { "class_card" }
                    ) { item ->
                        var menuExpanded by remember { mutableStateOf(false) }

                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = palette.card,
                            border = BorderStroke(1.dp, palette.outline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .combinedClickable(
                                    onClick = { onOpenClass(item.id) },
                                    onLongClick = { menuExpanded = true }
                                )
                                .testTag("class_card_${item.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    StudySubjectMonogram(
                                        subjectOrTitle = item.subject.ifBlank { item.name },
                                        seedId = item.id
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.text,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = "${item.subject} • ${item.gradeLevel} - ${item.section}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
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

                                StudyWeightSplitBar(
                                    wwWeight = item.wwWeight,
                                    ptWeight = item.ptWeight,
                                    qaWeight = item.qaWeight
                                )

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = palette.bg,
                                        border = BorderStroke(1.dp, palette.outline)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Icon(AppIcons.People, null, Modifier.size(14.dp), tint = palette.teal)
                                            Text(
                                                "${item.studentCount}",
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = palette.text
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = palette.bg,
                                        border = BorderStroke(1.dp, palette.outline)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Icon(AppIcons.Assignment, null, Modifier.size(14.dp), tint = palette.accent)
                                            Text(
                                                "${item.examCount} Exam",
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = palette.text
                                            )
                                        }
                                    }
                                    Spacer(Modifier.weight(1f))
                                    FilledTonalButton(
                                        onClick = { onOpenClassRecord(item.id) },
                                        shape = CircleShape,
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                        modifier = if (classes.firstOrNull()?.id == item.id) {
                                            Modifier.onGloballyPositioned { targetBounds["first_record"] = it.boundsInRoot() }
                                        } else {
                                            Modifier
                                        }
                                    ) {
                                        Icon(AppIcons.TableChart, null, Modifier.size(15.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Record", fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

        if (showTutorial) {
            val tutorialSteps = remember(classes.isEmpty()) {
                if (classes.isEmpty()) {
                    listOf(
                        TutorialCoachStep(
                            targetKey = "scan",
                            title = "OMR Camera Scanner",
                            description = "I-tap ito para mag-scan ng printed OMR bubble sheet gamit ang camera—may auto-beep at vibration kapag na-check."
                        ),
                        TutorialCoachStep(
                            targetKey = "settings",
                            title = "Settings, Theme & Backup",
                            description = "Ilagay ang pangalan ng guro/paaralan, mag-Backup/Restore, mag-customize ng Theme colors, magtakda ng PIN, at mag-adjust ng tunog."
                        ),
                        TutorialCoachStep(
                            targetKey = "add_class",
                            title = "Gumawa ng Klase",
                            description = "Dito gumagawa ng klase at subject na may DepEd WW/PT/QA weights. Sa loob nito makikita ang Answer Key, OMR Print, at Scores."
                        ),
                        TutorialCoachStep(
                            targetKey = "demo_class",
                            title = "Halimbawang Klase (Demo)",
                            description = "Pindutin kung gusto mong mag-testing agad gamit ang sample class na may estudyante, exam, at class record."
                        ),
                        TutorialCoachStep(
                            targetKey = "fab",
                            title = "Mabilisang Bagong Klase",
                            description = "Shortcut para magdagdag ng klase kahit kailan. I-tap lang ang klase kapag handa nang gumawa ng exam at mag-scan!"
                        )
                    )
                } else {
                    listOf(
                        TutorialCoachStep(
                            targetKey = "scan",
                            title = "OMR Camera Scanner",
                            description = "I-tap para direktang mag-scan ng printed OMR bubble sheet gamit ang camera—awtomatiko ang checking at scoring."
                        ),
                        TutorialCoachStep(
                            targetKey = "settings",
                            title = "Settings, Theme & Backup",
                            description = "Ilagay ang detalye ng guro/paaralan, mag-Backup/Restore, i-customize ang kulay ng app, o maglagay ng PIN lock."
                        ),
                        TutorialCoachStep(
                            targetKey = "workspace_hero",
                            title = "Study Workspace Summary",
                            description = "Makikita rito ang kabuuang bilang ng iyong klase, estudyante, at mga pagsusulit."
                        ),
                        TutorialCoachStep(
                            targetKey = "first_record",
                            title = "DepEd Class Record & Exam",
                            description = "I-tap ang Record para sa automatic DepEd transmutation & Excel (.xlsx) export, o i-tap ang card para sa Exam Builder at OMR Print."
                        ),
                        TutorialCoachStep(
                            targetKey = "fab",
                            title = "Magdagdag ng Klase",
                            description = "Gamitin ang button na ito para gumawa ng panibagong klase o asignatura kahit kailan."
                        )
                    )
                }
            }
            val localizedBounds by remember(overlayOrigin) {
                derivedStateOf {
                    targetBounds.mapValues { (_, r) ->
                        r.translate(-overlayOrigin.x, -overlayOrigin.y)
                    }
                }
            }
            SpotlightTutorialOverlay(
                steps = tutorialSteps,
                targetBounds = localizedBounds,
                onFinish = {
                    showTutorial = false
                    scope.launch {
                        viewModel.settingsStore.setHasSeenTutorial(true)
                    }
                }
            )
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

    if (showExitConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showExitConfirmDialog = false },
            title = { Text("Isara ang i-Tsek Mo?") },
            text = { Text("Sigurado ka bang gusto mong lumabas ng app?") },
            confirmButton = {
                Button(
                    onClick = {
                        showExitConfirmDialog = false
                        (context as? Activity)?.finish()
                    },
                    modifier = Modifier.testTag("confirm_exit_app_button")
                ) {
                    Text("Isara")
                }
            },
            dismissButton = {
                TextButton(onClick = { showExitConfirmDialog = false }) {
                    Text("Manatili")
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
