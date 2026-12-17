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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Mode 1 Virtual Analog Thumbstick & Authentic 8-Way Ball-Top Sega Arcade Lever
 * (for System E, System C, System C2, Mega-Tech, Mega Play).
 */
@Composable
fun ModernAnalogStick(
    center: Offset,
    radiusPx: Float,
    knobOffset: Offset,
    active: Boolean,
    style: MegaButtonStyle,
    alpha: Float,
    stickStyleKey: String = "classic",
    isArcadeBallTop: Boolean = false,
) {
    val density = LocalDensity.current
    val canvasR = radiusPx * 1.15f
    val sizeDp = with(density) { (canvasR * 2f).toDp() }
    val animX by animateFloatAsState(
        targetValue = knobOffset.x,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 680f),
        label = "stick_x",
    )
    val animY by animateFloatAsState(
        targetValue = knobOffset.y,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 680f),
        label = "stick_y",
    )
    val a = alpha.coerceIn(0.20f, 1f)
    val useArcade = isArcadeBallTop || stickStyleKey.equals("arcade_ball", ignoreCase = true)

    Box(
        modifier = Modifier
            .offset {
                IntOffset(
                    (center.x - canvasR).roundToInt(),
                    (center.y - canvasR).roundToInt(),
                )
            }
            .size(sizeDp),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val r = radiusPx * 0.92f
            val nub = Offset(cx + animX, cy + animY)

            if (useArcade) {
                // 1. Arcade cabinet recessed gate plate + octagonal 8-way notches
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0xFF0A0C12).copy(alpha = 0.85f * a), Color(0xFF1F2430).copy(alpha = 0.68f * a)),
                        center = Offset(cx, cy),
                        radius = r,
                    ),
                    radius = r,
                    center = Offset(cx, cy),
                )
                drawCircle(
                    color = (if (active) style.glow else style.dpadBorder).copy(alpha = 0.78f * a),
                    radius = r,
                    center = Offset(cx, cy),
                    style = Stroke(width = if (active) 2.4f else 1.6f),
                )
                // 8-way directional markers around gate
                for (i in 0 until 8) {
                    val ang = i * (Math.PI / 4.0)
                    val mx = cx + (r * 0.82f) * cos(ang).toFloat()
                    val my = cy + (r * 0.82f) * sin(ang).toFloat()
                    drawCircle(
                        color = style.dpadBorder.copy(alpha = 0.42f * a),
                        radius = r * 0.045f,
                        center = Offset(mx, my),
                    )
                }

                // 2. Black matte dust washer centered in gate
                val washerR = r * 0.44f
                drawCircle(
                    color = Color(0xFF0B0D12).copy(alpha = 0.92f * a),
                    radius = washerR,
                    center = Offset(cx + animX * 0.22f, cy + animY * 0.22f),
                )
                drawCircle(
                    color = Color(0xFF334155).copy(alpha = 0.75f * a),
                    radius = washerR,
                    center = Offset(cx + animX * 0.22f, cy + animY * 0.22f),
                    style = Stroke(width = 1.4f),
                )

                // 3. Chrome steel shaft connecting washer center to tilted ball-top
                val shaftStart = Offset(cx + animX * 0.12f, cy + animY * 0.12f)
                val shaftDist = hypot(nub.x - shaftStart.x, nub.y - shaftStart.y)
                if (shaftDist > 2f) {
                    drawLine(
                        brush = Brush.linearGradient(
                            listOf(Color(0xFF94A3B8).copy(alpha = 0.92f * a), Color(0xFFF8FAFC).copy(alpha = 0.95f * a)),
                            start = shaftStart,
                            end = nub,
                        ),
                        start = shaftStart,
                        end = nub,
                        strokeWidth = r * 0.16f,
                        cap = StrokeCap.Round,
                    )
                }

                // 4. Glossy Sanwa-style red/candy Ball-Top with specular highlight
                val ballR = r * 0.44f
                val ballTopCol = Color(0xFFEF4444)
                val ballBotCol = Color(0xFF7F1D1D)
                if (active) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(style.glow.copy(alpha = 0.45f * a), Color.Transparent),
                            center = nub,
                            radius = ballR * 1.45f,
                        ),
                        radius = ballR * 1.45f,
                        center = nub,
                    )
                }
                drawCircle(
                    color = Color.Black.copy(alpha = 0.45f * a),
                    radius = ballR,
                    center = Offset(nub.x, nub.y + 4f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(
                            Color(0xFFFCA5A5).copy(alpha = 0.98f * a),
                            ballTopCol.copy(alpha = 0.96f * a),
                            ballBotCol.copy(alpha = 0.98f * a),
                        ),
                        center = Offset(nub.x - ballR * 0.30f, nub.y - ballR * 0.30f),
                        radius = ballR * 1.25f,
                    ),
                    radius = ballR,
                    center = nub,
                )
                // Glossy crescent specular glint on ball top
                drawCircle(
                    color = Color.White.copy(alpha = 0.55f * a),
                    radius = ballR * 0.22f,
                    center = Offset(nub.x - ballR * 0.32f, nub.y - ballR * 0.32f),
                )
            } else {
                // Modern 3D virtual thumbstick
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(style.dpadBgBottom.copy(alpha = 0.72f * a), style.dpadBgTop.copy(alpha = 0.42f * a)),
                        center = Offset(cx, cy),
                        radius = r,
                    ),
                    radius = r,
                    center = Offset(cx, cy),
                )
                val ringWidth = if (stickStyleKey == "neon_ring" || active) 2.4f else 1.5f
                val ringColor = if (active || stickStyleKey == "neon_ring") style.glow else style.dpadBorder
                drawCircle(
                    color = ringColor.copy(alpha = 0.80f * a),
                    radius = r,
                    center = Offset(cx, cy),
                    style = Stroke(width = ringWidth),
                )

                val capR = r * 0.46f
                if (active) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(style.glow.copy(alpha = 0.42f * a), Color.Transparent),
                            center = nub,
                            radius = capR * 1.45f,
                        ),
                        radius = capR * 1.45f,
                        center = nub,
                    )
                }
                drawCircle(
                    color = Color.Black.copy(alpha = 0.40f * a),
                    radius = capR,
                    center = Offset(nub.x, nub.y + 3.5f),
                )
                drawCircle(
                    brush = Brush.verticalGradient(
                        listOf(style.dpadBgTop.copy(alpha = 0.96f * a), style.dpadBgBottom.copy(alpha = 0.96f * a)),
                        startY = nub.y - capR,
                        endY = nub.y + capR,
                    ),
                    radius = capR,
                    center = nub,
                )
                drawCircle(
                    color = (if (active) style.glow else style.dpadBorder).copy(alpha = 0.85f * a),
                    radius = capR,
                    center = nub,
                    style = Stroke(width = 1.8f),
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.14f * a),
                    radius = capR * 0.65f,
                    center = nub,
                    style = Stroke(width = 1.2f),
                )
            }
        }
    }
}
