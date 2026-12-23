package com.stormmega.emulator.ui.emulator.overlay

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import ru.stormgames.mega.NativeCore
import kotlin.math.roundToInt

/**
 * 3D Sculpted / Classic Cross / Concave Disc Sega D-Pad with 4-direction spring physics,
 * recessed socket housing, 5-step extruded 3D dark skirt, and physical tilt/depression,
 * plus dedicated Pico 4-color directional arrow cluster.
 */
@Composable
fun Modern3DDpad(
    center: Offset,
    radiusPx: Float,
    pressedMask: Int,
    style: MegaButtonStyle,
    alpha: Float,
    dpadStyleKey: String = "sculpted",
    leftControlStyle: SegaLeftControlStyle = SegaLeftControlStyle.DPAD_CIRCULAR_WELL,
) {
    val density = LocalDensity.current
    val dpadSpring = remember { spring<Float>(stiffness = 780f, dampingRatio = 0.72f) }
    val upAnim by animateFloatAsState(if ((pressedMask and NativeCore.KEY_UP) != 0) 1f else 0f, dpadSpring, label = "dpadUp")
    val downAnim by animateFloatAsState(if ((pressedMask and NativeCore.KEY_DOWN) != 0) 1f else 0f, dpadSpring, label = "dpadDown")
    val leftAnim by animateFloatAsState(if ((pressedMask and NativeCore.KEY_LEFT) != 0) 1f else 0f, dpadSpring, label = "dpadLeft")
    val rightAnim by animateFloatAsState(if ((pressedMask and NativeCore.KEY_RIGHT) != 0) 1f else 0f, dpadSpring, label = "dpadRight")

    val resolvedStyle = remember(dpadStyleKey) { OverlayCustomizationKit.resolveDpadStyle(dpadStyleKey) }
    val isPico = leftControlStyle == SegaLeftControlStyle.PICO_COLOR_ARROWS
    val isCircularWell = leftControlStyle == SegaLeftControlStyle.DPAD_CIRCULAR_WELL ||
        leftControlStyle == SegaLeftControlStyle.DPAD_ROUND_HANDHELD

    val r = radiusPx * 0.98f
    val skirtDepthPx = with(density) { 5.5.dp.toPx() }.coerceAtMost(r * 0.14f)
    val armWidth = r * (if (resolvedStyle == "classic") 0.58f else 0.60f)
    val armLen = r * 1.80f
    val outerCornerR = armWidth * (if (resolvedStyle == "classic") 0.16f else 0.24f)
    val innerFilletR = armWidth * (if (resolvedStyle == "classic") 0.14f else 0.20f)
    val bevelInsetPx = with(density) { 2.6.dp.toPx() }
    val boxHalf = radiusPx * 1.18f
    val boxDp = with(density) { (boxHalf * 2f).toDp() }
    val normalStrokePx = with(density) { 1.4.dp.toPx() }
    val pressedStrokePx = with(density) { 2.3.dp.toPx() }

    val crossPathLocal = remember(boxHalf, armWidth, armLen, outerCornerR, innerFilletR) {
        buildUnifiedCrossPath(boxHalf, boxHalf, armWidth, armLen, outerCornerR, innerFilletR)
    }
    val innerCrossPathLocal = remember(boxHalf, armWidth, armLen, outerCornerR, innerFilletR, bevelInsetPx) {
        buildUnifiedCrossPath(
            cx = boxHalf,
            cy = boxHalf,
            armWidth = (armWidth - bevelInsetPx * 2f).coerceAtLeast(8f),
            armLen = (armLen - bevelInsetPx * 2f).coerceAtLeast(16f),
            outerCornerRadius = (outerCornerR - bevelInsetPx * 0.4f).coerceAtLeast(1f),
            innerFilletRadius = (innerFilletR + bevelInsetPx * 0.3f).coerceAtLeast(1f),
        )
    }

    if (!isPico) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val tiltX = rightAnim - leftAnim
            val tiltY = downAnim - upAnim
            val press = maxOf(upAnim, downAnim, leftAnim, rightAnim)
            val a = alpha.coerceIn(0.18f, 1f)

            if (isCircularWell || resolvedStyle == "disc") {
                drawCircularWellSocket(center, r, style, press, a)
            }
            if (resolvedStyle == "disc") {
                val discR = r * 0.90f
                val capAnchor = Offset(
                    center.x + tiltX * skirtDepthPx * 0.14f,
                    center.y + press * skirtDepthPx * 0.36f + tiltY * skirtDepthPx * 0.22f,
                )
                val skirtBase = Offset(
                    center.x - tiltX * skirtDepthPx * 0.24f,
                    center.y + skirtDepthPx * (1f - 0.30f * downAnim + 0.22f * upAnim),
                )
                val skirtDark = lerp(style.dpadBgBottom, Color.Black, 0.62f).copy(alpha = 0.88f * a)
                val skirtMid = lerp(style.dpadBgBottom, Color.Black, 0.38f).copy(alpha = 0.88f * a)
                drawCircle(Color.Black.copy(alpha = 0.56f * a), discR, Offset(skirtBase.x, skirtBase.y + 3f))
                for (step in 5 downTo 1) {
                    val t = step / 5f
                    val lx = skirtBase.x + (capAnchor.x - skirtBase.x) * (1f - t)
                    val ly = skirtBase.y + (capAnchor.y - skirtBase.y) * (1f - t)
                    drawCircle(lerp(skirtMid, skirtDark, t), discR, Offset(lx, ly))
                }
            } else {
                drawCrossSocketHousing(center, armWidth, armLen, outerCornerR, innerFilletR, style, press, a)
                if (resolvedStyle == "classic") {
                    val shadowPath = buildUnifiedCrossPath(
                        center.x - tiltX * 2f,
                        center.y + 3.2f * (1f - 0.4f * press) - tiltY * 1.5f,
                        armWidth, armLen, outerCornerR, innerFilletR,
                    )
                    drawPath(shadowPath, Color.Black.copy(alpha = 0.48f * a))
                } else {
                    val capAnchor = Offset(
                        center.x + tiltX * skirtDepthPx * 0.14f,
                        center.y + press * skirtDepthPx * 0.36f + tiltY * skirtDepthPx * 0.22f,
                    )
                    val skirtBase = Offset(
                        center.x - tiltX * skirtDepthPx * 0.24f,
                        center.y + skirtDepthPx * (1f - 0.30f * downAnim + 0.22f * upAnim),
                    )
                    val skirtDark = lerp(style.dpadBgBottom, Color.Black, 0.62f).copy(alpha = 0.88f * a)
                    val skirtMid = lerp(style.dpadBgBottom, Color.Black, 0.38f).copy(alpha = 0.88f * a)
                    drawPath(buildUnifiedCrossPath(skirtBase.x, skirtBase.y + 3f, armWidth, armLen, outerCornerR, innerFilletR), Color.Black.copy(alpha = 0.56f * a))
                    for (step in 5 downTo 1) {
                        val t = step / 5f
                        val lx = skirtBase.x + (capAnchor.x - skirtBase.x) * (1f - t)
                        val ly = skirtBase.y + (capAnchor.y - skirtBase.y) * (1f - t)
                        drawPath(buildUnifiedCrossPath(lx, ly, armWidth, armLen, outerCornerR, innerFilletR), lerp(skirtMid, skirtDark, t))
                    }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .offset { IntOffset((center.x - boxHalf).roundToInt(), (center.y - boxHalf).roundToInt()) }
            .size(boxDp)
            .graphicsLayer {
                if (!isPico) {
                    val tiltX = rightAnim - leftAnim
                    val tiltY = downAnim - upAnim
                    val press = maxOf(upAnim, downAnim, leftAnim, rightAnim)
                    if (resolvedStyle == "classic") {
                        val s = 1f - 0.020f * press
                        scaleX = s
                        scaleY = s
                        translationY = 2.0f * press
                    } else {
                        rotationX = -tiltY * 8.5f
                        rotationY = tiltX * 8.5f
                        cameraDistance = 28f * density.density
                        scaleX = 1f - 0.015f * press
                        scaleY = 1f - 0.015f * press
                        translationX = tiltX * skirtDepthPx * 0.14f
                        translationY = press * skirtDepthPx * 0.36f + tiltY * skirtDepthPx * 0.22f
                    }
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(boxHalf, boxHalf)
            val tiltX = rightAnim - leftAnim
            val tiltY = downAnim - upAnim
            val press = maxOf(upAnim, downAnim, leftAnim, rightAnim)
            val strokeW = normalStrokePx + (pressedStrokePx - normalStrokePx) * press
            if (isPico) {
                drawPicoFourColorArrows(c.x, c.y, r, pressedMask, alpha)
            } else {
                when (resolvedStyle) {
                    "classic" -> drawClassicCrossCap(c, crossPathLocal, armWidth, armLen, style, upAnim, downAnim, leftAnim, rightAnim, press, strokeW, alpha)
                    "disc" -> drawConcaveDiscCap(c.x, c.y, r, style, upAnim, downAnim, leftAnim, rightAnim, tiltX, tiltY, press, strokeW, alpha)
                    else -> drawSculptedCrossCap(c, crossPathLocal, innerCrossPathLocal, armWidth, armLen, style, upAnim, downAnim, leftAnim, rightAnim, tiltX, tiltY, press, strokeW, alpha)
                }
            }
        }
    }
}

/**
 * Mode 2: Invisible Floating Stick (modeled on STORM SWITCH JOYSTICK_REL_CENTER).
 * Completely invisible at rest; appears smoothly around finger touch origin while active.
 */
@Composable
fun FloatingInvisibleAnalogStick(
    origin: Offset?,
    knobOffset: Offset,
    radiusPx: Float,
    style: MegaButtonStyle,
    alpha: Float,
) {
    if (origin == null) return
    val density = LocalDensity.current
    val outerR = radiusPx * 1.15f
    val sizeDp = with(density) { (outerR * 2f).toDp() }
    val effAlpha = (alpha * 0.68f).coerceIn(0.24f, 0.74f)

    Box(
        modifier = Modifier
            .offset {
                IntOffset(
                    (origin.x - outerR).roundToInt(),
                    (origin.y - outerR).roundToInt(),
                )
            }
            .size(sizeDp),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val r = radiusPx * 0.90f
            drawCircle(
                color = style.dpadBgBottom.copy(alpha = 0.42f * effAlpha),
                radius = r,
                center = Offset(cx, cy),
            )
            drawCircle(
                color = style.glow.copy(alpha = 0.72f * effAlpha),
                radius = r,
                center = Offset(cx, cy),
                style = Stroke(width = 2.0f),
            )
            val nubCenter = Offset(cx + knobOffset.x, cy + knobOffset.y)
            val nubR = r * 0.42f
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(style.glow.copy(alpha = 0.92f * effAlpha), style.dpadBgTop.copy(alpha = 0.85f * effAlpha)),
                    center = Offset(nubCenter.x - nubR * 0.25f, nubCenter.y - nubR * 0.25f),
                    radius = nubR * 1.2f,
                ),
                radius = nubR,
                center = nubCenter,
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.78f * effAlpha),
                radius = nubR,
                center = nubCenter,
                style = Stroke(width = 1.6f),
            )
        }
    }
}
