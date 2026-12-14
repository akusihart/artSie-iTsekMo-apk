package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.export.PrintAndShareHelper
import com.example.ui.components.AppIcons
import com.example.ui.theme.CustomColorSlot
import com.example.ui.theme.LocalAppPalette
import com.example.ui.theme.ThemePreset
import com.example.ui.theme.parseColorHexOrNull
import com.example.ui.theme.toHexRgb
import com.example.ui.viewmodel.AppViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsModalSheet(
    viewModel: AppViewModel,
    onDismiss: () -> Unit
) {
    val palette = LocalAppPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.bg,
        contentColor = palette.text,
        dragHandle = { BottomSheetDefaults.DragHandle(color = palette.outline) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_settings_modal_button")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Isara ang Settings")
                }
            }
            SettingsContent(
                viewModel = viewModel,
                onCloseAfterTutorialReset = onDismiss,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: AppViewModel,
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Bumalik")
                    }
                }
            )
        }
    ) { innerPadding ->
        SettingsContent(
            viewModel = viewModel,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        )
    }
}

@Composable
fun SettingsContent(
    viewModel: AppViewModel,
    modifier: Modifier = Modifier,
    onCloseAfterTutorialReset: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by viewModel.settings.collectAsState()
    val palette = LocalAppPalette.current

    var teacherName by remember(settings.teacherName) { mutableStateOf(settings.teacherName) }
    var schoolName by remember(settings.schoolName) { mutableStateOf(settings.schoolName) }
    var schoolId by remember(settings.schoolId) { mutableStateOf(settings.schoolId) }
    var division by remember(settings.division) { mutableStateOf(settings.division) }
    var region by remember(settings.region) { mutableStateOf(settings.region) }
    var passingText by remember(settings.defaultPassingPercent) {
        mutableStateOf(settings.defaultPassingPercent.toString())
    }

    val passingVal = passingText.toIntOrNull()
    val hasProfileChanges = teacherName.trim() != settings.teacherName ||
        schoolName.trim() != settings.schoolName ||
        schoolId.trim() != settings.schoolId ||
        division.trim() != settings.division ||
        region.trim() != settings.region ||
        (passingVal != null && passingVal != settings.defaultPassingPercent)
    val profileSaveEnabled = hasProfileChanges && passingVal != null && passingVal in 1..100

    var showPinDialog by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }
    var pendingBackupActionDialog by remember { mutableStateOf(false) }
    var showCoffeeQrPreview by remember { mutableStateOf(false) }
    var showCheckUpdateDialog by remember { mutableStateOf(false) }
    var showShareAppDialog by remember { mutableStateOf(false) }
    var editingColorSlot by remember { mutableStateOf<CustomColorSlot?>(null) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val jsonText = withContext(Dispatchers.IO) {
                    viewModel.repository.exportFullBackupJson(settings)
                }
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use {
                        it.write(jsonText.toByteArray(Charsets.UTF_8))
                    }
                }
                Toast.makeText(context, "Na-save na ang backup file.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val payload = withContext(Dispatchers.IO) {
                        val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
                        viewModel.repository.restoreFullBackupJson(raw)
                    }
                    if (payload.teacherName.isNotBlank() || payload.schoolName.isNotBlank() ||
                        payload.schoolId.isNotBlank() || payload.division.isNotBlank() ||
                        payload.region.isNotBlank()
                    ) {
                        viewModel.settingsStore.setTeacherAndSchoolProfile(
                            teacherName = payload.teacherName,
                            schoolName = payload.schoolName,
                            schoolId = payload.schoolId,
                            division = payload.division,
                            region = payload.region,
                            defaultPassingPercent = payload.defaultPassingPercent
                        )
                    }
                    viewModel.settingsStore.restoreCustomThemeIfPresent(
                        themePreset = payload.themePreset,
                        bgHex = payload.customBgHex,
                        cardHex = payload.customCardHex,
                        textHex = payload.customTextHex,
                        accentHex = payload.customAccentHex,
                        tealHex = payload.customTealHex
                    )
                    Toast.makeText(context, "Na-restore ang ${payload.classes.size} klase.", Toast.LENGTH_SHORT).show()
                } catch (_: Exception) {
                    Toast.makeText(context, "Hindi wastong backup file.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Guro at paaralan section (matching reference screenshot)
        item {
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.elevatedCardColors(containerColor = palette.card)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Guro at paaralan",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Lalabas ito sa Excel, DepEd e-class record, test report at report card.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted
                    )

                    val fieldShape = RoundedCornerShape(14.dp)
                    OutlinedTextField(
                        value = teacherName,
                        onValueChange = { teacherName = it },
                        label = { Text("Pangalan ng guro") },
                        singleLine = true,
                        shape = fieldShape,
                        modifier = Modifier.fillMaxWidth().testTag("settings_teacher_name_input")
                    )
                    OutlinedTextField(
                        value = schoolName,
                        onValueChange = { schoolName = it },
                        label = { Text("Paaralan") },
                        singleLine = true,
                        shape = fieldShape,
                        modifier = Modifier.fillMaxWidth().testTag("settings_school_name_input")
                    )
                    OutlinedTextField(
                        value = schoolId,
                        onValueChange = { schoolId = it },
                        label = { Text("School ID") },
                        singleLine = true,
                        shape = fieldShape,
                        modifier = Modifier.fillMaxWidth().testTag("settings_school_id_input")
                    )
                    OutlinedTextField(
                        value = division,
                        onValueChange = { division = it },
                        label = { Text("Division") },
                        singleLine = true,
                        shape = fieldShape,
                        modifier = Modifier.fillMaxWidth().testTag("settings_division_input")
                    )
                    OutlinedTextField(
                        value = region,
                        onValueChange = { region = it },
                        label = { Text("Region") },
                        singleLine = true,
                        shape = fieldShape,
                        modifier = Modifier.fillMaxWidth().testTag("settings_region_input")
                    )
                    OutlinedTextField(
                        value = passingText,
                        onValueChange = { passingText = it.filter(Char::isDigit).take(3) },
                        label = { Text("Passing score ng bagong exam") },
                        suffix = { Text("%") },
                        supportingText = { Text("Karaniwan 75%.") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = fieldShape,
                        modifier = Modifier.fillMaxWidth().testTag("settings_passing_score_input")
                    )

                    Button(
                        enabled = profileSaveEnabled,
                        shape = CircleShape,
                        onClick = {
                            scope.launch {
                                viewModel.settingsStore.setTeacherAndSchoolProfile(
                                    teacherName = teacherName,
                                    schoolName = schoolName,
                                    schoolId = schoolId,
                                    division = division,
                                    region = region,
                                    defaultPassingPercent = passingVal ?: 75
                                )
                                Toast.makeText(context, "Na-save ang detalye.", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_save_profile_button")
                    ) {
                        Text("Save", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // 2. Backup section (matching reference screenshot)
        item {
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.elevatedCardColors(containerColor = palette.card)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Backup",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Isang file ang lahat: classes, exams, keys, scores, mga larawan ng papel at test papers. I-save sa Downloads o ipadala sa sariling Messenger/Drive. Gamitin ang Restore sa bagong phone.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.text
                    )

                    Button(
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.teal,
                            contentColor = Color(0xFF042218)
                        ),
                        onClick = { pendingBackupActionDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("settings_create_backup_button")
                    ) {
                        Text("Gumawa ng backup", fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        shape = CircleShape,
                        border = BorderStroke(1.dp, palette.outline),
                        onClick = { importBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("settings_restore_backup_button")
                    ) {
                        Text(
                            "Restore mula sa backup file",
                            color = palette.text,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // 3. PRESETS & PALETTE card
        item {
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.elevatedCardColors(containerColor = palette.card)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "PRESETS & PALETTE",
                        style = MaterialTheme.typography.labelMedium,
                        letterSpacing = 1.6.sp,
                        color = palette.textMuted
                    )

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ThemePreset.entries.forEach { preset ->
                            val selected = settings.themePreset == preset.palette.key
                            Surface(
                                shape = CircleShape,
                                color = if (selected) palette.accentContainer else palette.bg,
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) palette.accent else palette.outline
                                ),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        scope.launch {
                                            if (preset == ThemePreset.CUSTOM &&
                                                settings.customBgHex.isBlank() &&
                                                settings.customCardHex.isBlank() &&
                                                settings.customTextHex.isBlank() &&
                                                settings.customAccentHex.isBlank() &&
                                                settings.customTealHex.isBlank()
                                            ) {
                                                viewModel.settingsStore.setCustomColor(
                                                    CustomColorSlot.ACCENT,
                                                    palette.accent.toHexRgb(),
                                                    palette
                                                )
                                            } else {
                                                viewModel.settingsStore.setThemePreset(preset.palette.key)
                                            }
                                        }
                                    }
                                    .testTag("theme_preset_${preset.palette.key}")
                            ) {
                                Text(
                                    text = preset.palette.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selected) palette.accent else palette.text,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = palette.outline)

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PaletteSwatch("BG", palette.bg, palette.outline, palette.textMuted) {
                            editingColorSlot = CustomColorSlot.BG
                        }
                        PaletteSwatch("Card", palette.card, palette.outline, palette.textMuted) {
                            editingColorSlot = CustomColorSlot.CARD
                        }
                        PaletteSwatch("Text", palette.text, palette.outline, palette.textMuted) {
                            editingColorSlot = CustomColorSlot.TEXT
                        }
                        PaletteSwatch("Accent", palette.accent, palette.outline, palette.textMuted) {
                            editingColorSlot = CustomColorSlot.ACCENT
                        }
                        PaletteSwatch("Teal", palette.teal, palette.outline, palette.textMuted) {
                            editingColorSlot = CustomColorSlot.TEAL
                        }
                    }

                    Text(
                        text = "I-tap ang kahit anong kulay (BG, Card, Text, Accent, Teal) para i-customize.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted
                    )
                }
            }
        }

        // 4. Language & Scanner
        item {
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.elevatedCardColors(containerColor = palette.card)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Wika at Scanner", style = MaterialTheme.typography.titleMedium)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = settings.language == "fil",
                            onClick = { scope.launch { viewModel.settingsStore.setLanguage("fil") } },
                            label = { Text("Filipino") }
                        )
                        FilterChip(
                            selected = settings.language == "en",
                            onClick = { scope.launch { viewModel.settingsStore.setLanguage("en") } },
                            label = { Text("English") }
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Auto-save pagkatapos mag-scan", modifier = Modifier.weight(1f))
                        Switch(
                            checked = settings.autoSaveScans,
                            onCheckedChange = { scope.launch { viewModel.settingsStore.setAutoSaveScans(it) } }
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Beep sound kapag naka-scan", modifier = Modifier.weight(1f))
                        Switch(
                            checked = settings.beepOnScan,
                            onCheckedChange = { scope.launch { viewModel.settingsStore.setBeepOnScan(it) } },
                            modifier = Modifier.testTag("settings_beep_switch")
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Vibrate kapag naka-scan", modifier = Modifier.weight(1f))
                        Switch(
                            checked = settings.vibrateOnScan,
                            onCheckedChange = { scope.launch { viewModel.settingsStore.setVibrateOnScan(it) } },
                            modifier = Modifier.testTag("settings_vibrate_switch")
                        )
                    }
                }
            }
        }

        // 5. Security PIN & Clear Data
        item {
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.elevatedCardColors(containerColor = palette.card)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Seguridad at Datos", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Maglagay ng PIN para hindi mabuksan ng iba (hal. estudyante) ang scores at records.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { showPinDialog = true },
                            modifier = Modifier.testTag("set_pin_button")
                        ) {
                            Icon(Icons.Default.Lock, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (settings.hasPinLock) "Palitan ang PIN" else "Maglagay ng PIN")
                        }
                        if (settings.hasPinLock) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        viewModel.settingsStore.clearPin()
                                        Toast.makeText(context, "Inalis ang PIN.", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier.testTag("remove_pin_button")
                            ) {
                                Text("Alisin ang PIN")
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = { showClearDialog = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize()
                    ) {
                        Icon(AppIcons.DeleteForever, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Burahin Lahat ng Datos")
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = palette.card)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("i-Tsek Mo v1.0.0", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Ganap na libre, walang limitasyon, at 100% offline para sa mga gurong Pilipino.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted
                    )
                    OutlinedButton(
                        shape = CircleShape,
                        border = BorderStroke(1.dp, palette.outline),
                        onClick = {
                            scope.launch {
                                viewModel.settingsStore.setHasSeenTutorial(false)
                                onCloseAfterTutorialReset?.invoke()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                            .testTag("settings_replay_tutorial_button")
                    ) {
                        Text("Tingnan Muli ang Gabay (Tutorial)", color = palette.text)
                    }
                }
            }
        }

        // Very bottom: Support QR code ("Salamat sa pag tangkilik!! ☕")
        item {
            ElevatedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_buy_coffee_card"),
                colors = CardDefaults.elevatedCardColors(containerColor = palette.card)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Salamat sa pag tangkilik!! ☕",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "i-Tsek Mo is private, lightweight and 100% ad-free. If you enjoy the app and want to buy me a coffee to support future updates, kindly scan the QR code 🙏 it is a voluntary tip via instaPay QR",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted,
                        textAlign = TextAlign.Center
                    )
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, palette.outline),
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { showCoffeeQrPreview = true }
                            .testTag("settings_coffee_qr_image")
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.qr_support_coffee),
                            contentDescription = "InstaPay QR code para sa boluntaryong tip",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .padding(10.dp)
                                .size(210.dp)
                        )
                    }
                    Text(
                        text = "Thanks Ma'am/Sir",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.accent,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "I-tap ang QR code para palakihin",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // Very bottom: Check update & Share the app buttons
        item {
            ElevatedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_update_share_card"),
                colors = CardDefaults.elevatedCardColors(containerColor = palette.card)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        shape = CircleShape,
                        onClick = { showShareAppDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("settings_share_app_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Share the app", fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        shape = CircleShape,
                        border = BorderStroke(1.dp, palette.outline),
                        onClick = { showCheckUpdateDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("settings_check_update_button")
                    ) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = null,
                            tint = palette.text,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Check update", color = palette.text, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    if (pendingBackupActionDialog) {
        AlertDialog(
            onDismissRequest = { pendingBackupActionDialog = false },
            title = { Text("Gumawa ng backup") },
            text = { Text("Saan mo gustong ilagay ang backup file?") },
            confirmButton = {
                Button(onClick = {
                    pendingBackupActionDialog = false
                    scope.launch {
                        val file = withContext(Dispatchers.IO) {
                            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
                            val f = File(dir, "iTsekMo_Backup_${System.currentTimeMillis()}.json")
                            f.writeText(viewModel.repository.exportFullBackupJson(settings), Charsets.UTF_8)
                            f
                        }
                        PrintAndShareHelper.shareFile(
                            context,
                            file,
                            "application/json",
                            "Ipadala sa Messenger / Drive"
                        )
                    }
                }) {
                    Text("Ipadala (Messenger / Drive)")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = {
                    pendingBackupActionDialog = false
                    exportBackupLauncher.launch("iTsekMo_Backup.json")
                }) {
                    Text("I-save sa Downloads")
                }
            }
        )
    }

    if (showPinDialog) {
        var newPin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("Magtakda ng PIN") },
            text = {
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) newPin = it },
                    label = { Text("4-6 digit PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
                )
            },
            confirmButton = {
                Button(
                    enabled = newPin.length >= 4,
                    onClick = {
                        scope.launch {
                            viewModel.settingsStore.setPin(newPin)
                            showPinDialog = false
                            Toast.makeText(context, "Naka-save na ang PIN.", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) { Text("I-save") }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) { Text("Kanselahin") }
            }
        )
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Burahin Lahat ng Datos?") },
            text = { Text("Permanenteng mabubura ang lahat ng klase, mag-aaral, pagsusulit, at class record.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        scope.launch {
                            viewModel.repository.clearAllData()
                            showClearDialog = false
                            Toast.makeText(context, "Nabura na ang lahat ng datos.", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) { Text("Burahin Lahat") }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("Kanselahin") }
            }
        )
    }

    if (showCoffeeQrPreview) {
        AlertDialog(
            onDismissRequest = { showCoffeeQrPreview = false },
            containerColor = palette.card,
            title = { Text("Salamat sa pag tangkilik!! ☕") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.qr_support_coffee),
                            contentDescription = "Malaking InstaPay QR code para sa boluntaryong tip",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .padding(12.dp)
                                .size(260.dp)
                        )
                    }
                    Text(
                        text = "i-Tsek Mo is private, lightweight and 100% ad-free. If you enjoy the app and want to buy me a coffee to support future updates, kindly scan the QR code 🙏 it is a voluntary tip via instaPay QR",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Thanks Ma'am/Sir",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.accent,
                        textAlign = TextAlign.Center
                    )
                }
            },
            confirmButton = {
                Button(onClick = { showCoffeeQrPreview = false }) {
                    Text("Isara")
                }
            }
        )
    }

    if (showCheckUpdateDialog) {
        val apkSizeMb = remember {
            val path = context.applicationInfo?.sourceDir
            val bytes = path?.let { File(it).length() } ?: 0L
            if (bytes > 0L) String.format(java.util.Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0)) else "—"
        }
        AlertDialog(
            onDismissRequest = { showCheckUpdateDialog = false },
            containerColor = palette.card,
            title = { Text("Check Update") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "i-Tsek Mo v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Package: ${BuildConfig.APPLICATION_ID} • Laki: $apkSizeMb",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted
                    )
                    Text(
                        text = "100% offline ang app na ito kaya hindi ito kumokonekta sa internet mag-isa. Puwede mong tingnan sa GitHub Releases kung may bagong bersyon. Mag-backup muna bago mag-update.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    showCheckUpdateDialog = false
                    if (!PrintAndShareHelper.openStoreForUpdate(context)) {
                        Toast.makeText(
                            context,
                            "Walang nakitang browser sa device.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }) {
                    Text("Tingnan ang Update")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCheckUpdateDialog = false }) {
                    Text("Isara")
                }
            }
        )
    }

    if (showShareAppDialog) {
        AlertDialog(
            onDismissRequest = { showShareAppDialog = false },
            containerColor = palette.card,
            title = { Text("Share the app") },
            text = {
                Text(
                    "Ibahagi ang i-Tsek Mo sa kapwa guro gamit ang offline APK file (Bluetooth / Quick Share / Messenger) o magpadala ng mensahe.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted
                )
            },
            confirmButton = {
                Button(onClick = {
                    showShareAppDialog = false
                    scope.launch {
                        val apkFile = withContext(Dispatchers.IO) {
                            PrintAndShareHelper.prepareShareableApk(context)
                        }
                        if (apkFile != null) {
                            PrintAndShareHelper.shareFile(
                                context,
                                apkFile,
                                "application/vnd.android.package-archive",
                                "Ipadala ang i-Tsek Mo (.apk)"
                            )
                        } else {
                            PrintAndShareHelper.shareAppText(context)
                        }
                    }
                }) {
                    Text("Ipadala ang APK")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = {
                    showShareAppDialog = false
                    PrintAndShareHelper.shareAppText(context)
                }) {
                    Text("I-share ang Mensahe")
                }
            }
        )
    }

    editingColorSlot?.let { slot ->
        val initialColor = when (slot) {
            CustomColorSlot.BG -> palette.bg
            CustomColorSlot.CARD -> palette.card
            CustomColorSlot.TEXT -> palette.text
            CustomColorSlot.ACCENT -> palette.accent
            CustomColorSlot.TEAL -> palette.teal
        }
        ColorPickerDialog(
            slot = slot,
            initialColor = initialColor,
            containerColor = palette.card,
            outlineColor = palette.outline,
            mutedTextColor = palette.textMuted,
            onDismiss = { editingColorSlot = null },
            onSave = { picked ->
                editingColorSlot = null
                scope.launch {
                    viewModel.settingsStore.setCustomColor(
                        slot = slot,
                        hex = picked.toHexRgb(),
                        fallbackPalette = palette
                    )
                }
            }
        )
    }
}

@Composable
private fun PaletteSwatch(
    label: String,
    swatchColor: Color,
    borderColor: Color,
    labelColor: Color,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp)
            .testTag("palette_swatch_${label.lowercase()}")
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = labelColor
        )
        Box(
            modifier = Modifier
                .size(width = 30.dp, height = 22.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(swatchColor)
                .border(1.dp, borderColor, RoundedCornerShape(6.dp))
        )
    }
}

@Composable
private fun ColorPickerDialog(
    slot: CustomColorSlot,
    initialColor: Color,
    containerColor: Color,
    outlineColor: Color,
    mutedTextColor: Color,
    onDismiss: () -> Unit,
    onSave: (Color) -> Unit
) {
    val initArgb = initialColor.toArgb()
    var red by remember(slot) { mutableFloatStateOf(((initArgb shr 16) and 0xFF).toFloat()) }
    var green by remember(slot) { mutableFloatStateOf(((initArgb shr 8) and 0xFF).toFloat()) }
    var blue by remember(slot) { mutableFloatStateOf((initArgb and 0xFF).toFloat()) }
    val currentColor = Color(
        red = red.toInt().coerceIn(0, 255),
        green = green.toInt().coerceIn(0, 255),
        blue = blue.toInt().coerceIn(0, 255)
    )
    var hexText by remember(slot) { mutableStateOf(currentColor.toHexRgb()) }

    val quickSwatchRows = remember {
        listOf(
            Color(0xFF090A0F), Color(0xFF131622), Color(0xFF0E131F), Color(0xFF1E131B), Color(0xFF071210), Color(0xFF211A15),
            Color(0xFFFAF8F3), Color(0xFFFFFFFF), Color(0xFFE2E8F0), Color(0xFF94A3B8), Color(0xFF334155), Color(0xFF000000),
            Color(0xFF818CF8), Color(0xFF38BDF8), Color(0xFF22D3EE), Color(0xFF2DD4BF), Color(0xFF34D399), Color(0xFF145348),
            Color(0xFFFB7185), Color(0xFFEF4444), Color(0xFFFB923C), Color(0xFFFBBF24), Color(0xFFA78BFA), Color(0xFFF472B6)
        ).chunked(6)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = containerColor,
        title = { Text("I-customize ang ${slot.label}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(currentColor)
                            .border(1.5.dp, outlineColor, RoundedCornerShape(12.dp))
                    )
                    OutlinedTextField(
                        value = hexText,
                        onValueChange = { raw ->
                            val clean = raw.uppercase().take(7)
                            hexText = clean
                            parseColorHexOrNull(clean)?.let { parsed ->
                                val argb = parsed.toArgb()
                                red = ((argb shr 16) and 0xFF).toFloat()
                                green = ((argb shr 8) and 0xFF).toFloat()
                                blue = (argb and 0xFF).toFloat()
                            }
                        },
                        label = { Text("Hex Code") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("custom_color_hex_input")
                    )
                }

                // Curated quick palette swatches (4 rows x 6)
                val currentArgb = currentColor.toArgb()
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    quickSwatchRows.forEach { rowColors ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            rowColors.forEach { swatch ->
                                val isSelected = swatch.toArgb() == currentArgb
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(34.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(swatch)
                                        .border(
                                            width = if (isSelected) 2.dp else 1.dp,
                                            color = if (isSelected) Color.White else outlineColor,
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .clickable {
                                            val argb = swatch.toArgb()
                                            red = ((argb shr 16) and 0xFF).toFloat()
                                            green = ((argb shr 8) and 0xFF).toFloat()
                                            blue = (argb and 0xFF).toFloat()
                                            hexText = swatch.toHexRgb()
                                        }
                                )
                            }
                        }
                    }
                }

                // Fine-tune RGB sliders
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("R: ${red.toInt()}", style = MaterialTheme.typography.labelSmall, color = mutedTextColor)
                    Slider(
                        value = red,
                        onValueChange = {
                            red = it
                            hexText = Color(red.toInt(), green.toInt(), blue.toInt()).toHexRgb()
                        },
                        valueRange = 0f..255f
                    )
                    Text("G: ${green.toInt()}", style = MaterialTheme.typography.labelSmall, color = mutedTextColor)
                    Slider(
                        value = green,
                        onValueChange = {
                            green = it
                            hexText = Color(red.toInt(), green.toInt(), blue.toInt()).toHexRgb()
                        },
                        valueRange = 0f..255f
                    )
                    Text("B: ${blue.toInt()}", style = MaterialTheme.typography.labelSmall, color = mutedTextColor)
                    Slider(
                        value = blue,
                        onValueChange = {
                            blue = it
                            hexText = Color(red.toInt(), green.toInt(), blue.toInt()).toHexRgb()
                        },
                        valueRange = 0f..255f
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(currentColor) },
                modifier = Modifier.testTag("save_custom_color_button")
            ) {
                Text("I-save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Kanselahin")
            }
        }
    )
}

