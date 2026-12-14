package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb

@Immutable
data class AppPalette(
    val key: String,
    val label: String,
    val isDark: Boolean,
    val bg: Color,
    val card: Color,
    val cardElevated: Color,
    val text: Color,
    val textMuted: Color,
    val accent: Color,
    val accentContainer: Color,
    val teal: Color,
    val outline: Color
)

enum class CustomColorSlot(val label: String) {
    BG("BG"),
    CARD("Card"),
    TEXT("Text"),
    ACCENT("Accent"),
    TEAL("Teal")
}

enum class ThemePreset(val palette: AppPalette) {
    LIGHT(
        AppPalette(
            key = "LIGHT",
            label = "Light",
            isDark = false,
            bg = Color(0xFFFAF8F3),
            card = Color(0xFFFFFFFF),
            cardElevated = Color(0xFFF2EDE2),
            text = Color(0xFF1A2220),
            textMuted = Color(0xFF566360),
            accent = Color(0xFF145348),
            accentContainer = Color(0xFFD6EDE8),
            teal = Color(0xFF15803D),
            outline = Color(0xFFDAD4C8)
        )
    ),
    ROSE(
        AppPalette(
            key = "ROSE",
            label = "Rose",
            isDark = true,
            bg = Color(0xFF120B10),
            card = Color(0xFF1E131B),
            cardElevated = Color(0xFF2B1B26),
            text = Color(0xFFF8E8EE),
            textMuted = Color(0xFFB89BA7),
            accent = Color(0xFFFB7185),
            accentContainer = Color(0xFF4C1D2D),
            teal = Color(0xFF34D399),
            outline = Color(0xFF382431)
        )
    ),
    SUNSET_UI(
        AppPalette(
            key = "SUNSET_UI",
            label = "Sunset UI",
            isDark = true,
            bg = Color(0xFF14100D),
            card = Color(0xFF211A15),
            cardElevated = Color(0xFF2D231C),
            text = Color(0xFFFBF0E4),
            textMuted = Color(0xFFBFA999),
            accent = Color(0xFFFB923C),
            accentContainer = Color(0xFF4A2511),
            teal = Color(0xFF2DD4BF),
            outline = Color(0xFF3B2E26)
        )
    ),
    MIDNIGHT(
        AppPalette(
            key = "MIDNIGHT",
            label = "Midnight",
            isDark = true,
            bg = Color(0xFF05070B),
            card = Color(0xFF0E131F),
            cardElevated = Color(0xFF161E2E),
            text = Color(0xFFE2E8F0),
            textMuted = Color(0xFF8B99AF),
            accent = Color(0xFF38BDF8),
            accentContainer = Color(0xFF13334C),
            teal = Color(0xFF2DD4BF),
            outline = Color(0xFF212B3E)
        )
    ),
    DEEP_SPACE(
        AppPalette(
            key = "DEEP_SPACE",
            label = "Deep Space",
            isDark = true,
            bg = Color(0xFF090A0F),
            card = Color(0xFF131622),
            cardElevated = Color(0xFF1C1F2B),
            text = Color(0xFFE2E8F0),
            textMuted = Color(0xFF8E96A8),
            accent = Color(0xFF818CF8),
            accentContainer = Color(0xFF282B4A),
            teal = Color(0xFF34D399),
            outline = Color(0xFF262932)
        )
    ),
    AURORA(
        AppPalette(
            key = "AURORA",
            label = "Aurora",
            isDark = true,
            bg = Color(0xFF071210),
            card = Color(0xFF0E211D),
            cardElevated = Color(0xFF16302B),
            text = Color(0xFFE6F7F2),
            textMuted = Color(0xFF8EB8AE),
            accent = Color(0xFF2DD4BF),
            accentContainer = Color(0xFF123D37),
            teal = Color(0xFFA78BFA),
            outline = Color(0xFF21423B)
        )
    ),
    CUSTOM(
        AppPalette(
            key = "CUSTOM",
            label = "Custom",
            isDark = true,
            bg = Color(0xFF090A0F),
            card = Color(0xFF131622),
            cardElevated = Color(0xFF1C1F2B),
            text = Color(0xFFE2E8F0),
            textMuted = Color(0xFF8E96A8),
            accent = Color(0xFF818CF8),
            accentContainer = Color(0xFF282B4A),
            teal = Color(0xFF34D399),
            outline = Color(0xFF262932)
        )
    );

    companion object {
        fun fromKey(key: String?): ThemePreset =
            entries.firstOrNull { it.palette.key == key } ?: DEEP_SPACE
    }
}

fun parseColorHexOrNull(raw: String?): Color? {
    val clean = raw?.trim()?.removePrefix("#") ?: return null
    return try {
        when (clean.length) {
            6 -> Color(("FF$clean").toLong(16))
            8 -> Color(clean.toLong(16))
            else -> null
        }
    } catch (_: Exception) {
        null
    }
}

fun Color.toHexRgb(): String {
    val rgb = toArgb() and 0xFFFFFF
    return String.format("#%06X", rgb)
}

fun buildCustomPalette(
    bgHex: String?,
    cardHex: String?,
    textHex: String?,
    accentHex: String?,
    tealHex: String?
): AppPalette {
    val base = ThemePreset.DEEP_SPACE.palette
    val bg = parseColorHexOrNull(bgHex) ?: base.bg
    val card = parseColorHexOrNull(cardHex) ?: base.card
    val text = parseColorHexOrNull(textHex) ?: base.text
    val accent = parseColorHexOrNull(accentHex) ?: base.accent
    val teal = parseColorHexOrNull(tealHex) ?: base.teal
    val isDark = bg.luminance() < 0.45f
    val cardElevated = if (isDark) lerp(card, text, 0.08f) else lerp(card, bg, 0.45f)
    val textMuted = lerp(text, bg, 0.36f)
    val accentContainer = lerp(bg, accent, 0.24f)
    val outline = lerp(bg, text, 0.18f)
    return AppPalette(
        key = ThemePreset.CUSTOM.palette.key,
        label = ThemePreset.CUSTOM.palette.label,
        isDark = isDark,
        bg = bg,
        card = card,
        cardElevated = cardElevated,
        text = text,
        textMuted = textMuted,
        accent = accent,
        accentContainer = accentContainer,
        teal = teal,
        outline = outline
    )
}

val PassEmerald = Color(0xFF34D399)
val FailCoral = Color(0xFFF87171)
val WarnAmber = Color(0xFFFBBF24)
