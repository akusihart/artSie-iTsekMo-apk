package com.example.data.local

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.AppPalette
import com.example.ui.theme.CustomColorSlot
import com.example.ui.theme.ThemePreset
import com.example.ui.theme.buildCustomPalette
import com.example.ui.theme.toHexRgb
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.security.MessageDigest

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "teacher_settings")

@Immutable
data class AppSettings(
    val language: String = "fil", // "fil" (Filipino-primary) or "en"
    val pinHash: String = "", // empty means no PIN lock
    val autoSaveScans: Boolean = false,
    val beepOnScan: Boolean = true,
    val vibrateOnScan: Boolean = true,
    val schoolName: String = "",
    val teacherName: String = "",
    val schoolId: String = "",
    val division: String = "",
    val region: String = "",
    val defaultPassingPercent: Int = 75,
    val themePreset: String = "DEEP_SPACE", // LIGHT, ROSE, SUNSET_UI, MIDNIGHT, DEEP_SPACE, AURORA, CUSTOM
    val customBgHex: String = "",
    val customCardHex: String = "",
    val customTextHex: String = "",
    val customAccentHex: String = "",
    val customTealHex: String = "",
    val hasSeenTutorial: Boolean = false,
    val isLoaded: Boolean = false
) {
    val hasPinLock: Boolean get() = pinHash.isNotBlank()

    fun resolvePalette(): AppPalette {
        return if (themePreset == ThemePreset.CUSTOM.palette.key) {
            buildCustomPalette(
                bgHex = customBgHex,
                cardHex = customCardHex,
                textHex = customTextHex,
                accentHex = customAccentHex,
                tealHex = customTealHex
            )
        } else {
            ThemePreset.fromKey(themePreset).palette
        }
    }
}

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val AUTO_SAVE_SCANS = booleanPreferencesKey("auto_save_scans")
        val BEEP_ON_SCAN = booleanPreferencesKey("beep_on_scan")
        val VIBRATE_ON_SCAN = booleanPreferencesKey("vibrate_on_scan")
        val SCHOOL_NAME = stringPreferencesKey("school_name")
        val TEACHER_NAME = stringPreferencesKey("teacher_name")
        val SCHOOL_ID = stringPreferencesKey("school_id")
        val DIVISION = stringPreferencesKey("division")
        val REGION = stringPreferencesKey("region")
        val DEFAULT_PASSING = stringPreferencesKey("default_passing_percent")
        val THEME_PRESET = stringPreferencesKey("theme_preset")
        val CUSTOM_BG = stringPreferencesKey("custom_bg_hex")
        val CUSTOM_CARD = stringPreferencesKey("custom_card_hex")
        val CUSTOM_TEXT = stringPreferencesKey("custom_text_hex")
        val CUSTOM_ACCENT = stringPreferencesKey("custom_accent_hex")
        val CUSTOM_TEAL = stringPreferencesKey("custom_teal_hex")
        val HAS_SEEN_TUTORIAL = booleanPreferencesKey("has_seen_tutorial")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            language = prefs[Keys.LANGUAGE] ?: "fil",
            pinHash = prefs[Keys.PIN_HASH] ?: "",
            autoSaveScans = prefs[Keys.AUTO_SAVE_SCANS] ?: false,
            beepOnScan = prefs[Keys.BEEP_ON_SCAN] ?: true,
            vibrateOnScan = prefs[Keys.VIBRATE_ON_SCAN] ?: true,
            schoolName = prefs[Keys.SCHOOL_NAME] ?: "",
            teacherName = prefs[Keys.TEACHER_NAME] ?: "",
            schoolId = prefs[Keys.SCHOOL_ID] ?: "",
            division = prefs[Keys.DIVISION] ?: "",
            region = prefs[Keys.REGION] ?: "",
            defaultPassingPercent = prefs[Keys.DEFAULT_PASSING]?.toIntOrNull()?.coerceIn(1, 100) ?: 75,
            themePreset = prefs[Keys.THEME_PRESET] ?: "DEEP_SPACE",
            customBgHex = prefs[Keys.CUSTOM_BG] ?: "",
            customCardHex = prefs[Keys.CUSTOM_CARD] ?: "",
            customTextHex = prefs[Keys.CUSTOM_TEXT] ?: "",
            customAccentHex = prefs[Keys.CUSTOM_ACCENT] ?: "",
            customTealHex = prefs[Keys.CUSTOM_TEAL] ?: "",
            hasSeenTutorial = prefs[Keys.HAS_SEEN_TUTORIAL] ?: false,
            isLoaded = true
        )
    }

    suspend fun setLanguage(language: String) {
        context.settingsDataStore.edit { it[Keys.LANGUAGE] = language }
    }

    suspend fun setPin(pin: String) {
        context.settingsDataStore.edit {
            it[Keys.PIN_HASH] = if (pin.isBlank()) "" else hashPin(pin)
        }
    }

    suspend fun clearPin() {
        context.settingsDataStore.edit { it[Keys.PIN_HASH] = "" }
    }

    fun verifyPin(pin: String, storedHash: String): Boolean {
        return storedHash.isBlank() || hashPin(pin) == storedHash
    }

    suspend fun setAutoSaveScans(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_SAVE_SCANS] = enabled }
    }

    suspend fun setBeepOnScan(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.BEEP_ON_SCAN] = enabled }
    }

    suspend fun setVibrateOnScan(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.VIBRATE_ON_SCAN] = enabled }
    }

    suspend fun setHasSeenTutorial(seen: Boolean) {
        context.settingsDataStore.edit { it[Keys.HAS_SEEN_TUTORIAL] = seen }
    }

    suspend fun setTeacherAndSchoolProfile(
        teacherName: String,
        schoolName: String,
        schoolId: String,
        division: String,
        region: String,
        defaultPassingPercent: Int
    ) {
        context.settingsDataStore.edit {
            it[Keys.TEACHER_NAME] = teacherName.trim()
            it[Keys.SCHOOL_NAME] = schoolName.trim()
            it[Keys.SCHOOL_ID] = schoolId.trim()
            it[Keys.DIVISION] = division.trim()
            it[Keys.REGION] = region.trim()
            it[Keys.DEFAULT_PASSING] = defaultPassingPercent.coerceIn(1, 100).toString()
        }
    }

    suspend fun setThemePreset(presetKey: String) {
        context.settingsDataStore.edit { it[Keys.THEME_PRESET] = presetKey }
    }

    /**
     * Updates a single custom color slot without resetting any other custom colors,
     * initializing blank custom slots from the currently active palette so editing
     * one color preserves the rest of the user's theme.
     */
    suspend fun setCustomColor(
        slot: CustomColorSlot,
        hex: String,
        fallbackPalette: AppPalette
    ) {
        context.settingsDataStore.edit { prefs ->
            if (prefs[Keys.CUSTOM_BG].isNullOrBlank()) prefs[Keys.CUSTOM_BG] = fallbackPalette.bg.toHexRgb()
            if (prefs[Keys.CUSTOM_CARD].isNullOrBlank()) prefs[Keys.CUSTOM_CARD] = fallbackPalette.card.toHexRgb()
            if (prefs[Keys.CUSTOM_TEXT].isNullOrBlank()) prefs[Keys.CUSTOM_TEXT] = fallbackPalette.text.toHexRgb()
            if (prefs[Keys.CUSTOM_ACCENT].isNullOrBlank()) prefs[Keys.CUSTOM_ACCENT] = fallbackPalette.accent.toHexRgb()
            if (prefs[Keys.CUSTOM_TEAL].isNullOrBlank()) prefs[Keys.CUSTOM_TEAL] = fallbackPalette.teal.toHexRgb()

            val targetKey = when (slot) {
                CustomColorSlot.BG -> Keys.CUSTOM_BG
                CustomColorSlot.CARD -> Keys.CUSTOM_CARD
                CustomColorSlot.TEXT -> Keys.CUSTOM_TEXT
                CustomColorSlot.ACCENT -> Keys.CUSTOM_ACCENT
                CustomColorSlot.TEAL -> Keys.CUSTOM_TEAL
            }
            prefs[targetKey] = hex
            prefs[Keys.THEME_PRESET] = ThemePreset.CUSTOM.palette.key
        }
    }

    suspend fun restoreCustomThemeIfPresent(
        themePreset: String?,
        bgHex: String?,
        cardHex: String?,
        textHex: String?,
        accentHex: String?,
        tealHex: String?
    ) {
        context.settingsDataStore.edit { prefs ->
            if (!bgHex.isNullOrBlank()) prefs[Keys.CUSTOM_BG] = bgHex
            if (!cardHex.isNullOrBlank()) prefs[Keys.CUSTOM_CARD] = cardHex
            if (!textHex.isNullOrBlank()) prefs[Keys.CUSTOM_TEXT] = textHex
            if (!accentHex.isNullOrBlank()) prefs[Keys.CUSTOM_ACCENT] = accentHex
            if (!tealHex.isNullOrBlank()) prefs[Keys.CUSTOM_TEAL] = tealHex
            if (!themePreset.isNullOrBlank()) prefs[Keys.THEME_PRESET] = themePreset
        }
    }

    private fun hashPin(pin: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest("teacher-app:$pin".toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
