package com.stormmega.emulator.ui.emulator.overlay

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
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
    val padPx = with(density) { 6.dp.toPx() }
    val boxR = radiusPx + padPx
    val boxDp = with(density) { (boxR * 2f).toDp() }
    val skirtDepthPx = with(density) { 4.4.dp.toPx() }.coerceAtMost(radiusPx * 0.20f)
    val pressAnim by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = spring(stiffness = 780f, dampingRatio = 0.72f),
        label = "btn_press_$label",
    )
    val a = alpha.coerceIn(0.20f, 1f)
    val normalStrokePx = with(density) { 1.4.dp.toPx() }
    val pressedStrokePx = with(density) { 2.5.dp.toPx() }
    val skirtDark = remember(bottomColor) { lerp(bottomColor, Color.Black, 0.58f) }
    val skirtMid = remember(bottomColor) { lerp(bottomColor, Color.Black, 0.34f) }
    val fontSizeSp = (with(density) { (radiusPx * 0.72f).toSp().value }).coerceIn(11f, 22f).sp

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .offset { IntOffset((center.x - boxR).roundToInt(), (center.y - boxR).roundToInt()) }
            .size(boxDp)
            .drawBehind {
                val c = Offset(boxR, boxR)
                val capY = c.y + skirtDepthPx * 0.80f * pressAnim
                val capR = radiusPx * (1f - 0.032f * pressAnim)

                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0xCC030509).copy(alpha = 0.80f * a), Color(0x88070B12).copy(alpha = 0.55f * a), Color.Transparent),
                        Offset(c.x, c.y + skirtDepthPx * 0.45f),
                        radiusPx + padPx * 0.85f,
                    ),
                    radius = radiusPx + padPx * 0.85f,
                    center = Offset(c.x, c.y + skirtDepthPx * 0.45f),
                )
                drawCircle(
                    lerp(Color.White.copy(alpha = 0.14f), glowColor.copy(alpha = 0.55f), pressAnim).copy(alpha = 0.88f * a),
                    radiusPx + 1.8f,
                    Offset(c.x, c.y + skirtDepthPx * 0.35f),
                    style = Stroke(width = 1.6f),
                )

                if (pressAnim > 0.01f) {
                    val glowR = radiusPx * (1.16f + 0.14f * pressAnim)
                    drawCircle(
                        Brush.radialGradient(listOf(glowColor.copy(alpha = 0.46f * pressAnim * a), Color.Transparent), Offset(c.x, capY), glowR),
                        glowR,
                        Offset(c.x, capY),
                    )
                }

                val baseSkirtY = c.y + skirtDepthPx * (1f - 0.12f * pressAnim)
                drawCircle(Color.Black.copy(alpha = 0.56f * a), capR * 1.01f, Offset(c.x, baseSkirtY + 2f))
                for (step in 3 downTo 1) {
                    val t = step / 3f
                    drawCircle(lerp(skirtMid, skirtDark, t).copy(alpha = 0.94f * a), capR, Offset(c.x, capY + (baseSkirtY - capY) * t))
                }

                val capCenter = Offset(c.x, capY)
                val rimBoost = if (isUpperMetallic) 0.24f else 0.18f
                drawCircle(
                    Brush.verticalGradient(listOf(lerp(topColor, Color.White, rimBoost).copy(alpha = 0.96f * a), bottomColor.copy(alpha = 0.96f * a)), capY - capR, capY + capR),
                    capR,
                    capCenter,
                )
                val dishR = capR * 0.78f
                drawCircle(
                    Brush.verticalGradient(
                        listOf(lerp(bottomColor, Color.Black, 0.26f).copy(alpha = 0.96f * a), lerp(bottomColor, topColor, 0.68f).copy(alpha = 0.96f * a)),
                        capY - dishR,
                        capY + dishR,
                    ),
                    dishR,
                    capCenter,
                )
                drawArc(
                    color = lerp(Color.White.copy(alpha = if (isUpperMetallic) 0.36f else 0.30f), glowColor.copy(alpha = 0.78f), pressAnim).copy(alpha = 0.92f * a),
                    startAngle = 205f,
                    sweepAngle = 130f,
                    useCenter = false,
                    topLeft = Offset(c.x - capR + 2.5f, capY - capR + 2.5f),
                    size = Size((capR - 2.5f) * 2f, (capR - 2.5f) * 2f),
                    style = Stroke(width = 2.0f, cap = StrokeCap.Round),
                )
                drawCircle(
                    lerp(glowColor.copy(alpha = 0.70f), glowColor, pressAnim).copy(alpha = 0.90f * a),
                    capR - 0.8f,
                    capCenter,
                    style = Stroke(width = normalStrokePx + (pressedStrokePx - normalStrokePx) * pressAnim),
                )
                if (pressAnim > 0.01f) {
                    drawCircle(glowColor.copy(alpha = 0.42f * pressAnim * a), dishR, capCenter, style = Stroke(width = 1.6f))
                }
            },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.graphicsLayer {
                val s = 1f - 0.032f * pressAnim
                scaleX = s
                scaleY = s
                translationY = skirtDepthPx * 0.80f * pressAnim
            },
        ) {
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
    val skirtPx = with(density) { 2.8.dp.toPx() }.coerceAtMost(heightPx * 0.22f)
    val pressAnim by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = spring(stiffness = 780f, dampingRatio = 0.72f),
        label = "pill_press_$label",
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
    val skirtDark = remember(bgBot) { lerp(bgBot, Color.Black, 0.60f) }
    val skirtMid = remember(bgBot) { lerp(bgBot, Color.Black, 0.34f) }
    val corner = remember(heightPx) { CornerRadius(heightPx * 0.5f, heightPx * 0.5f) }
    val normalStroke = with(density) { 1.2.dp.toPx() }
    val pressedStroke = with(density) { 2.1.dp.toPx() }
    val textFactor = if (label.length >= 7) 0.34f else 0.42f
    val textSizeSp = (with(density) { (heightPx * textFactor).toSp().value }).coerceIn(7.5f, 12.5f).sp
    val shape = RoundedCornerShape(999.dp)

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .offset { IntOffset((center.x - widthPx * 0.5f).roundToInt(), (center.y - heightPx * 0.5f).roundToInt()) }
            .size(wDp, hDp)
            .drawBehind {
                val baseSkirtY = skirtPx * (1f - 0.14f * pressAnim)
                val capOffY = skirtPx * 0.78f * pressAnim
                drawRoundRect(Color(0xC0030509).copy(alpha = 0.78f * a), Offset(-1.5f, baseSkirtY + 1.5f), Size(widthPx + 3f, heightPx + 1.5f), corner)
                for (step in 3 downTo 1) {
                    val t = step / 3f
                    drawRoundRect(lerp(skirtMid, skirtDark, t).copy(alpha = 0.92f * a), Offset(0f, capOffY + (baseSkirtY - capOffY) * t), Size(widthPx, heightPx), corner)
                }
                if (pressAnim > 0.01f) {
                    val glowR = widthPx * 0.62f
                    drawCircle(Brush.radialGradient(listOf(style.glow.copy(alpha = 0.40f * pressAnim * a), Color.Transparent), Offset(widthPx * 0.5f, heightPx * 0.5f), glowR), glowR)
                }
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
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val s = 1f - 0.045f * pressAnim
                    scaleX = s
                    scaleY = s
                    translationY = skirtPx * 0.78f * pressAnim
                }
                .drawBehind {
                    drawRoundRect(
                        Brush.verticalGradient(
                            listOf(lerp(bgTop, Color.White, 0.16f * (1f - pressAnim * 0.6f)).copy(alpha = 0.94f * a), lerp(bgBot, style.glow.copy(alpha = 0.42f), pressAnim).copy(alpha = 0.95f * a)),
                        ),
                        cornerRadius = corner,
                    )
                    drawLine(
                        color = lerp(Color.White.copy(alpha = 0.28f), style.glow.copy(alpha = 0.72f), pressAnim).copy(alpha = 0.90f * a),
                        start = Offset(heightPx * 0.45f, 1.4f),
                        end = Offset(widthPx - heightPx * 0.45f, 1.4f),
                        strokeWidth = 1.4f,
                        cap = StrokeCap.Round,
                    )
                    drawRoundRect(
                        color = lerp(borderCol.copy(alpha = 0.80f), style.glow, pressAnim).copy(alpha = 0.92f * a),
                        cornerRadius = corner,
                        style = Stroke(width = normalStroke + (pressedStroke - normalStroke) * pressAnim),
                    )
                },
        ) {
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
    val density = LocalDensity.current
    val skirtPx = with(density) { 2.4.dp.toPx() }
    val skirtCol = remember(accentColor) { lerp(Color(0xFF0B101C), Color.Black, 0.65f) }
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .drawBehind {
                val cr = CornerRadius(size.height * 0.5f, size.height * 0.5f)
                drawRoundRect(Color(0xB8030509), Offset(-1f, skirtPx + 1.5f), Size(size.width + 2f, size.height + 1f), cr)
                drawRoundRect(skirtCol, Offset(0f, skirtPx), size, cr)
            }
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xEB151D30), Color(0xEB0B101C))))
            .border(1.1.dp, accentColor.copy(alpha = 0.55f), shape)
            .size(width = 216.dp, height = 28.dp),
    ) {
        for (p in 0 until 6) {
            val selected = p == currentPage.coerceIn(0, 5)
            val selAnim by animateFloatAsState(
                targetValue = if (selected) 1f else 0f,
                animationSpec = spring(stiffness = 780f, dampingRatio = 0.72f),
                label = "picoPage_$p",
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayer {
                        val s = 1f + 0.04f * selAnim
                        scaleX = s
                        scaleY = s
                    }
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
