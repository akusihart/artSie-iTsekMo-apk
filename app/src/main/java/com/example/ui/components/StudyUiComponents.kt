package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAppPalette
import com.example.ui.theme.WarnAmber
import kotlin.math.abs
import kotlin.math.roundToInt

private val WhitespaceRegex = Regex("\\s+")
private val ExtraMonogramTones = listOf(Color(0xFFFB7185), Color(0xFF38BDF8))

/**
 * Subtle study-notebook dotted grid texture painted via a single GPU-repeated ImageShader tile.
 */
@Composable
fun Modifier.studyDotGrid(
    dotColor: Color,
    step: Dp = 18.dp
): Modifier {
    val density = LocalDensity.current
    val tileBrush = remember(dotColor, step, density) {
        with(density) {
            val stepPx = step.toPx().roundToInt().coerceAtLeast(12)
            val radiusPx = 1.1.dp.toPx().coerceAtLeast(1f)
            val tile = ImageBitmap(stepPx, stepPx)
            val canvas = Canvas(tile)
            val paint = Paint().apply {
                color = dotColor
                isAntiAlias = true
            }
            val center = stepPx * 0.5f
            canvas.drawCircle(Offset(center, center), radiusPx, paint)
            ShaderBrush(
                ImageShader(
                    image = tile,
                    tileModeX = TileMode.Repeated,
                    tileModeY = TileMode.Repeated
                )
            )
        }
    }
    return drawBehind {
        drawRect(brush = tileBrush)
    }
}

@Composable
fun StudySubjectMonogram(
    subjectOrTitle: String,
    seedId: Long,
    modifier: Modifier = Modifier
) {
    val palette = LocalAppPalette.current
    val tint = remember(seedId, palette.accent, palette.teal) {
        val tones = listOf(
            palette.accent,
            palette.teal,
            WarnAmber,
            ExtraMonogramTones[0],
            ExtraMonogramTones[1]
        )
        tones[abs((seedId % tones.size).toInt())]
    }
    val monogram = remember(subjectOrTitle) {
        val words = subjectOrTitle.trim().split(WhitespaceRegex).filter { it.isNotBlank() }
        when {
            words.size >= 2 -> "${words[0].first().uppercaseChar()}${words[1].first().uppercaseChar()}"
            words.size == 1 && words[0].length >= 2 -> words[0].take(2).uppercase()
            words.size == 1 -> words[0].take(1).uppercase()
            else -> "KL"
        }
    }

    Box(
        modifier = modifier
            .size(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(tint.copy(alpha = if (palette.isDark) 0.20f else 0.14f))
            .border(1.2.dp, tint.copy(alpha = 0.50f), RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = monogram,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            color = tint
        )
    }
}

@Composable
fun StudyKpiTile(
    value: String,
    label: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalAppPalette.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = palette.bg.copy(alpha = if (palette.isDark) 0.72f else 0.85f),
        border = BorderStroke(1.dp, palette.outline)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = accentColor,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun StudyWeightSplitBar(
    wwWeight: Double,
    ptWeight: Double,
    qaWeight: Double,
    modifier: Modifier = Modifier
) {
    val palette = LocalAppPalette.current
    val total = (wwWeight + ptWeight + qaWeight).coerceAtLeast(1.0)
    val wwFrac = (wwWeight / total).toFloat().coerceAtLeast(0.05f)
    val ptFrac = (ptWeight / total).toFloat().coerceAtLeast(0.05f)
    val qaFrac = (qaWeight / total).toFloat().coerceAtLeast(0.05f)

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
                .background(palette.outline.copy(alpha = 0.4f)),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(wwFrac)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(palette.accent)
            )
            Box(
                modifier = Modifier
                    .weight(ptFrac)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(palette.teal)
            )
            Box(
                modifier = Modifier
                    .weight(qaFrac)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(WarnAmber)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "WW ${wwWeight.toInt()}% • PT ${ptWeight.toInt()}% • QA ${qaWeight.toInt()}%",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                color = palette.textMuted
            )
        }
    }
}

@Composable
fun StudySegmentedTabRow(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAppPalette.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(18.dp),
        color = palette.cardElevated,
        border = BorderStroke(1.dp, palette.outline)
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            tabs.forEachIndexed { idx, title ->
                val selected = idx == selectedIndex
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) palette.accentContainer else Color.Transparent,
                    border = if (selected) BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f)) else null,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelect(idx) }
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelLarge,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) palette.accent else palette.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StudySectionHeader(
    title: String,
    badge: String? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalAppPalette.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title.uppercase(),
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.4.sp,
            color = palette.textMuted
        )
        if (!badge.isNullOrBlank()) {
            Surface(
                shape = CircleShape,
                color = palette.accentContainer,
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.3f))
            ) {
                Text(
                    text = badge,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.accent,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
        }
    }
}
