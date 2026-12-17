package com.stormmega.emulator.ui.emulator.overlay

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormmega.emulator.ui.theme.SpaceGrotesk
import kotlin.math.roundToInt

/**
 * Tactile 3D Sega circular face button (A/B/C, metallic upper X/Y/Z, 1/2, Pico Big Red Action & PEN, Turbo TA/TB).
 */
@Composable
fun SegaFaceButton(
    center: Offset,
    radiusPx: Float,
    label: String,
    pressed: Boolean,
    topColor: Color,
    bottomColor: Color,
    glowColor: Color,
    labelColor: Color,
    alpha: Float,
    isUpperMetallic: Boolean = false,
) {
    val density = LocalDensity.current
    val outerR = radiusPx * 1.12f
    val sizeDp = with(density) { (outerR * 2f).toDp() }
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = tween(durationMillis = 70),
        label = "btn_press_scale",
    )
    val a = alpha.coerceIn(0.20f, 1f)
    val fontSizeSp = (with(density) { (radiusPx * 0.72f).toSp().value }).coerceIn(11f, 22f).sp

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .offset {
                IntOffset(
                    (center.x - outerR).roundToInt(),
                    (center.y - outerR).roundToInt(),
                )
            }
            .size(sizeDp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            },
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val r = radiusPx

            if (pressed) {
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(glowColor.copy(alpha = 0.56f * a), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = outerR,
                    ),
                    radius = outerR,
                    center = Offset(cx, cy),
                )
            }

            // Soft 3D contact shadow
            drawCircle(
                color = Color.Black.copy(alpha = 0.42f * a),
                radius = r,
                center = Offset(cx, cy + if (pressed) 1.5f else 3.5f),
            )

            // Main sculpted button dome
            drawCircle(
                brush = Brush.verticalGradient(
                    listOf(topColor.copy(alpha = 0.95f * a), bottomColor.copy(alpha = 0.95f * a)),
                    startY = cy - r,
                    endY = cy + r,
                ),
                radius = r,
                center = Offset(cx, cy),
            )

            // Subtle glossy top crescent
            drawCircle(
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = (if (isUpperMetallic) 0.30f else 0.22f) * a), Color.Transparent),
                    startY = cy - r,
                    endY = cy,
                ),
                radius = r * 0.88f,
                center = Offset(cx, cy - r * 0.04f),
            )

            // Crisp rim border
            drawCircle(
                color = (if (pressed) glowColor else Color.White.copy(alpha = if (isUpperMetallic) 0.55f else 0.38f)).copy(alpha = 0.88f * a),
                radius = r,
                center = Offset(cx, cy),
                style = Stroke(width = if (pressed) 2.4f else 1.5f),
            )
        }

        Text(
            text = label,
            color = labelColor.copy(alpha = a),
            fontFamily = SpaceGrotesk,
            fontSize = fontSizeSp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
        )
    }
}

/**
 * Authentic Sega pill button (START, MODE, PAUSE, COIN, 1P START, SELECT GAME, KEYB, PAGE-, PAGE+, PAD/TV).
 * Game Gear START renders with iconic Sega cobalt-blue glossy accent.
 */
@Composable
fun SegaPillButton(
    center: Offset,
    widthPx: Float,
    heightPx: Float,
    label: String,
    pressed: Boolean,
    style: MegaButtonStyle,
    alpha: Float,
    accentBlue: Boolean = false,
    activeHighlight: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    if (widthPx <= 4f || heightPx <= 4f) return
    val density = LocalDensity.current
    val wDp = with(density) { widthPx.toDp() }
    val hDp = with(density) { heightPx.toDp() }
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = tween(durationMillis = 70),
        label = "pill_press_scale",
    )
    val a = alpha.coerceIn(0.22f, 1f)
    val bgTop = when {
        accentBlue -> Color(0xFF2563EB)
        activeHighlight -> style.glow.copy(alpha = 0.85f)
        else -> style.pillBg
    }
    val bgBot = when {
        accentBlue -> Color(0xFF1E3A8A)
        activeHighlight -> style.glow.copy(alpha = 0.55f)
        else -> Color(0xFF0B0E16)
    }
    val borderCol = when {
        pressed || activeHighlight -> style.glow
        accentBlue -> Color(0xFF93C5FD)
        else -> style.dpadBorder
    }
    val textFactor = if (label.length >= 7) 0.34f else 0.42f
    val textSizeSp = (with(density) { (heightPx * textFactor).toSp().value }).coerceIn(7.5f, 12.5f).sp
    val shape = RoundedCornerShape(999.dp)

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .offset {
                IntOffset(
                    (center.x - widthPx * 0.5f).roundToInt(),
                    (center.y - heightPx * 0.5f).roundToInt(),
                )
            }
            .size(wDp, hDp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .let { mod ->
                if (onClick != null) {
                    mod.clip(shape).clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClick,
                    )
                } else {
                    mod
                }
            },
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val cr = CornerRadius(size.height * 0.5f, size.height * 0.5f)
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.36f * a),
                topLeft = Offset(0f, 2f),
                size = Size(size.width, size.height),
                cornerRadius = cr,
            )
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(bgTop.copy(alpha = 0.92f * a), bgBot.copy(alpha = 0.94f * a))),
                topLeft = Offset.Zero,
                size = size,
                cornerRadius = cr,
            )
            drawRoundRect(
                color = borderCol.copy(alpha = (if (pressed || activeHighlight) 0.95f else 0.58f) * a),
                topLeft = Offset.Zero,
                size = size,
                cornerRadius = cr,
                style = Stroke(width = if (pressed || activeHighlight) 2.0f else 1.2f),
            )
        }
        Text(
            text = label,
            color = (if (activeHighlight) Color(0xFF070B12) else style.labelColor).copy(alpha = a),
            fontFamily = SpaceGrotesk,
            fontSize = textSizeSp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Compact Sega Pico / Beena Page Indicator & Direct Page Selector Strip (P1..P6).
 */
@Composable
fun PicoPageSelectorPill(
    currentPage: Int,
    onSelectPage: (Int) -> Unit,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(999.dp)
    androidx.compose.foundation.layout.Row(
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(shape)
            .background(Color(0xD80B101C))
            .border(1.dp, accentColor.copy(alpha = 0.45f), shape)
            .size(width = 216.dp, height = 28.dp),
    ) {
        for (p in 0 until 6) {
            val selected = p == currentPage.coerceIn(0, 5)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .clip(shape)
                    .background(if (selected) accentColor else Color.Transparent)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { onSelectPage(p) },
            ) {
                Text(
                    text = "P${p + 1}",
                    color = if (selected) Color(0xFF070B12) else Color(0xFFE2E8F0),
                    fontFamily = SpaceGrotesk,
                    fontSize = 10.5.sp,
                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
    }
}
