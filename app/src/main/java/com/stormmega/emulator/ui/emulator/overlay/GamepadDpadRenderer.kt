package com.stormmega.emulator.ui.emulator.overlay

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import ru.stormgames.mega.NativeCore
import kotlin.math.roundToInt

/**
 * 3D Sculpted / Classic Cross / Concave Disc Sega D-Pad with real-time spring 3D tilt,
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
    val diameterDp = with(density) { (radiusPx * 2.15f).toDp() }
    val tiltXTarget = when {
        (pressedMask and NativeCore.KEY_RIGHT) != 0 -> 1f
        (pressedMask and NativeCore.KEY_LEFT) != 0 -> -1f
        else -> 0f
    }
    val tiltYTarget = when {
        (pressedMask and NativeCore.KEY_DOWN) != 0 -> 1f
        (pressedMask and NativeCore.KEY_UP) != 0 -> -1f
        else -> 0f
    }
    val tiltX by animateFloatAsState(
        targetValue = tiltXTarget,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 780f),
        label = "dpad_tilt_x",
    )
    val tiltY by animateFloatAsState(
        targetValue = tiltYTarget,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 780f),
        label = "dpad_tilt_y",
    )
    val resolvedStyle = OverlayCustomizationKit.resolveDpadStyle(dpadStyleKey)
    val useTilt = resolvedStyle != "classic" && leftControlStyle != SegaLeftControlStyle.PICO_COLOR_ARROWS

    Box(
        modifier = Modifier
            .offset {
                IntOffset(
                    (center.x - radiusPx * 1.075f).roundToInt(),
                    (center.y - radiusPx * 1.075f).roundToInt(),
                )
            }
            .size(diameterDp)
            .graphicsLayer {
                if (useTilt) {
                    rotationX = -tiltY * 8.5f
                    rotationY = tiltX * 8.5f
                    cameraDistance = 14f * density.density
                }
            },
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val r = minOf(size.width, size.height) * 0.46f

            if (leftControlStyle == SegaLeftControlStyle.PICO_COLOR_ARROWS) {
                drawPicoFourColorArrows(cx, cy, r, pressedMask, alpha)
            } else {
                when (resolvedStyle) {
                    "classic" -> drawClassicCrossCap(cx, cy, r, style, pressedMask, alpha)
                    "disc" -> drawConcaveDiscCap(cx, cy, r, style, pressedMask, alpha)
                    else -> drawSculptedCrossCap(
                        cx = cx,
                        cy = cy,
                        r = r,
                        style = style,
                        pressedMask = pressedMask,
                        alpha = alpha,
                        circularWell = leftControlStyle == SegaLeftControlStyle.DPAD_CIRCULAR_WELL ||
                            leftControlStyle == SegaLeftControlStyle.DPAD_ROUND_HANDHELD,
                    )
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
