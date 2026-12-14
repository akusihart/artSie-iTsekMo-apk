package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAppPalette
import kotlin.math.roundToInt

data class TutorialCoachStep(
    val targetKey: String,
    val title: String,
    val description: String
)

@Composable
fun SpotlightTutorialOverlay(
    steps: List<TutorialCoachStep>,
    targetBounds: Map<String, Rect>,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (steps.isEmpty()) return
    val palette = LocalAppPalette.current
    val density = LocalDensity.current

    var currentIndex by remember { mutableIntStateOf(0) }
    val safeIndex = currentIndex.coerceIn(0, steps.lastIndex)
    val step = steps[safeIndex]
    val targetRect = targetBounds[step.targetKey]

    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var cardSize by remember { mutableStateOf(IntSize.Zero) }

    BackHandler(enabled = true) {
        if (safeIndex > 0) {
            currentIndex = safeIndex - 1
        } else {
            onFinish()
        }
    }

    val padPx = with(density) { 6.dp.toPx() }
    val marginPx = with(density) { 14.dp.toPx() }
    val gapPx = with(density) { 10.dp.toPx() }
    val cornerRadiusPx = with(density) { 16.dp.toPx() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { containerSize = it }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    if (safeIndex < steps.lastIndex) currentIndex = safeIndex + 1 else onFinish()
                }
            )
    ) {
        // Spotlight backdrop with clear rounded cutout around the target button/card
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
        ) {
            drawRect(color = Color.Black.copy(alpha = 0.60f))
            if (targetRect != null && targetRect.width > 0f && targetRect.height > 0f) {
                val left = (targetRect.left - padPx).coerceAtLeast(0f)
                val top = (targetRect.top - padPx).coerceAtLeast(0f)
                val right = (targetRect.right + padPx).coerceAtMost(size.width)
                val bottom = (targetRect.bottom + padPx).coerceAtMost(size.height)
                val rectSize = Size(
                    width = (right - left).coerceAtLeast(1f),
                    height = (bottom - top).coerceAtLeast(1f)
                )
                drawRoundRect(
                    color = Color.Transparent,
                    topLeft = Offset(left, top),
                    size = rectSize,
                    cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
                    blendMode = BlendMode.Clear
                )
                drawRoundRect(
                    color = palette.accent,
                    topLeft = Offset(left, top),
                    size = rectSize,
                    cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }

        val topSafePx = WindowInsets.statusBars.getTop(density) + marginPx
        val bottomSafePx = WindowInsets.navigationBars.getBottom(density) + marginPx

        // Compute tiny floating popup offset right next to the highlighted element
        val popupOffset = remember(containerSize, cardSize, targetRect, topSafePx, bottomSafePx) {
            if (containerSize.width == 0 || cardSize.width == 0) {
                IntOffset(marginPx.roundToInt(), topSafePx.roundToInt())
            } else if (targetRect == null) {
                IntOffset(
                    x = ((containerSize.width - cardSize.width) / 2).coerceAtLeast(0),
                    y = ((containerSize.height - cardSize.height) / 2).coerceAtLeast(0)
                )
            } else {
                val desiredX = (targetRect.center.x - cardSize.width / 2f)
                    .coerceIn(marginPx, (containerSize.width - cardSize.width - marginPx).coerceAtLeast(marginPx))
                val spaceBelow = containerSize.height - (targetRect.bottom + padPx + gapPx) - bottomSafePx
                val spaceAbove = (targetRect.top - padPx - gapPx) - topSafePx
                val maxY = (containerSize.height - cardSize.height - bottomSafePx).coerceAtLeast(topSafePx)
                val desiredY = when {
                    spaceBelow >= cardSize.height -> targetRect.bottom + padPx + gapPx
                    spaceAbove >= cardSize.height -> targetRect.top - padPx - gapPx - cardSize.height
                    else -> ((containerSize.height - cardSize.height) / 2f)
                }.coerceIn(topSafePx, maxY)
                IntOffset(desiredX.roundToInt(), desiredY.roundToInt())
            }
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = palette.card,
            border = BorderStroke(1.2.dp, palette.accent.copy(alpha = 0.7f)),
            shadowElevation = 10.dp,
            modifier = Modifier
                .offset { popupOffset }
                .widthIn(min = 230.dp, max = 296.dp)
                .onSizeChanged { cardSize = it }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {} // absorb taps inside tooltip card
                )
                .testTag("tutorial_popup_card")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        shape = CircleShape,
                        color = palette.accentContainer,
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = "${safeIndex + 1} / ${steps.size}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.accent,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                    TextButton(
                        onClick = onFinish,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier
                            .heightIn(min = 34.dp)
                            .testTag("tutorial_skip_button")
                    ) {
                        Text(
                            text = "Skip",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textMuted
                        )
                    }
                }

                Text(
                    text = step.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.text
                )
                Text(
                    text = step.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted,
                    lineHeight = 17.sp
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        enabled = safeIndex > 0,
                        onClick = { if (safeIndex > 0) currentIndex = safeIndex - 1 },
                        shape = CircleShape,
                        border = BorderStroke(1.dp, palette.outline),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier
                            .heightIn(min = 36.dp)
                            .testTag("tutorial_back_button")
                    ) {
                        Text("Back", fontSize = 12.sp)
                    }
                    Button(
                        onClick = {
                            if (safeIndex < steps.lastIndex) {
                                currentIndex = safeIndex + 1
                            } else {
                                onFinish()
                            }
                        },
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        modifier = Modifier
                            .heightIn(min = 36.dp)
                            .testTag("tutorial_next_button")
                    ) {
                        Text(
                            text = if (safeIndex < steps.lastIndex) "Next" else "Tapos",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}
