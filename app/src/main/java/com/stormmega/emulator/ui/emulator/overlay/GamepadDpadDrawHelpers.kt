package com.stormmega.emulator.ui.emulator.overlay

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import ru.stormgames.mega.NativeCore

/**
 * Builds a single seamless unified cross Path with rounded outer arm tips and smooth
 * concave inner fillets so strokes and semi-transparent fills never draw crossed lines
 * or double-blended squares inside the center intersection.
 */
internal fun buildUnifiedCrossPath(
    cx: Float,
    cy: Float,
    armWidth: Float,
    armLen: Float,
    outerCornerRadius: Float,
    innerFilletRadius: Float,
): Path {
    val hw = armWidth * 0.5f
    val hl = armLen * 0.5f
    val maxCorner = ((hl - hw) * 0.45f).coerceAtLeast(1f)
    val rOut = outerCornerRadius.coerceIn(1f, minOf(hw * 0.85f, maxCorner).coerceAtLeast(1f))
    val rIn = innerFilletRadius.coerceIn(1f, (hl - hw - rOut).coerceAtLeast(1f))

    val x0 = cx - hl
    val x1 = cx - hw
    val x2 = cx + hw
    val x3 = cx + hl
    val y0 = cy - hl
    val y1 = cy - hw
    val y2 = cy + hw
    val y3 = cy + hl

    return Path().apply {
        moveTo(x1 + rOut, y0)
        lineTo(x2 - rOut, y0)
        quadraticTo(x2, y0, x2, y0 + rOut)
        lineTo(x2, y1 - rIn)
        quadraticTo(x2, y1, x2 + rIn, y1)
        lineTo(x3 - rOut, y1)
        quadraticTo(x3, y1, x3, y1 + rOut)
        lineTo(x3, y2 - rOut)
        quadraticTo(x3, y2, x3 - rOut, y2)
        lineTo(x2 + rIn, y2)
        quadraticTo(x2, y2, x2, y2 + rIn)
        lineTo(x2, y3 - rOut)
        quadraticTo(x2, y3, x2 - rOut, y3)
        lineTo(x1 + rOut, y3)
        quadraticTo(x1, y3, x1, y3 - rOut)
        lineTo(x1, y2 + rIn)
        quadraticTo(x1, y2, x1 - rIn, y2)
        lineTo(x0 + rOut, y2)
        quadraticTo(x0, y2, x0, y2 - rOut)
        lineTo(x0, y1 + rOut)
        quadraticTo(x0, y1, x0 + rOut, y1)
        lineTo(x1 - rIn, y1)
        quadraticTo(x1, y1, x1, y1 - rIn)
        lineTo(x1, y0 + rOut)
        quadraticTo(x1, y0, x1 + rOut, y0)
        close()
    }
}

/**
 * Low-level 3D D-Pad and Pico 4-Color Directional Pad canvas painters.
 * Supports 3 authentic D-Pad styles ("sculpted", "classic", "disc") plus Sega circular-well
 * and Pico 4-color directional arrows.
 */
internal fun DrawScope.drawSculptedCrossCap(
    cx: Float,
    cy: Float,
    r: Float,
    style: MegaButtonStyle,
    pressedMask: Int,
    alpha: Float,
    circularWell: Boolean,
) {
    val a = alpha.coerceIn(0.18f, 1f)
    val armW = r * 0.60f
    val armLen = r * 0.90f
    val armSpan = armLen * 2f
    val outerCornerR = armW * 0.24f
    val innerFilletR = armW * 0.20f

    // Optional Sega 16-bit circular recessed well behind cross
    if (circularWell) {
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0xFF0A0C12).copy(alpha = 0.65f * a), Color(0xFF1E2430).copy(alpha = 0.45f * a)),
                center = Offset(cx, cy),
                radius = r * 0.98f,
            ),
            radius = r * 0.96f,
            center = Offset(cx, cy),
        )
        drawCircle(
            color = style.dpadBorder.copy(alpha = 0.48f * a),
            radius = r * 0.96f,
            center = Offset(cx, cy),
            style = Stroke(width = 1.6f),
        )
    }

    // 5-step extruded 3D tactile skirt stack (single seamless unified cross per step)
    val skirtSteps = 5
    val skirtDepth = (r * 0.095f).coerceIn(3f, 8f)
    for (s in skirtSteps downTo 1) {
        val t = s / skirtSteps.toFloat()
        val dy = skirtDepth * t
        val skirtCol = lerp(style.dpadBgBottom, Color.Black, 0.35f + t * 0.35f).copy(alpha = 0.78f * a)
        val skirtPath = buildUnifiedCrossPath(cx, cy + dy, armW, armSpan, outerCornerR, innerFilletR)
        drawPath(path = skirtPath, color = skirtCol)
    }

    // Top satin sculpted cross surface (single seamless unified outer & inset bevel paths)
    val outerPath = buildUnifiedCrossPath(cx, cy, armW, armSpan, outerCornerR, innerFilletR)
    val inset = (r * 0.045f).coerceIn(2f, 5f)
    val innerPath = buildUnifiedCrossPath(
        cx = cx,
        cy = cy,
        armWidth = (armW - inset * 2f).coerceAtLeast(4f),
        armLen = (armSpan - inset * 2f).coerceAtLeast(8f),
        outerCornerRadius = outerCornerR * 0.85f,
        innerFilletRadius = innerFilletR * 0.95f,
    )
    val lightTop = lerp(style.dpadBgTop, Color.White, 0.14f).copy(alpha = 0.96f * a)
    val darkBot = lerp(style.dpadBgBottom, Color.Black, 0.18f).copy(alpha = 0.96f * a)
    clipPath(outerPath) {
        drawPath(
            path = outerPath,
            brush = Brush.verticalGradient(
                listOf(lightTop, style.dpadBgTop.copy(alpha = 0.96f * a), darkBot),
                startY = cy - armLen,
                endY = cy + armLen,
            ),
        )
    }
    val satinTop = lerp(style.dpadBgTop, style.dpadBgBottom, 0.22f).copy(alpha = 0.96f * a)
    val satinBot = lerp(style.dpadBgBottom, Color.Black, 0.10f).copy(alpha = 0.96f * a)
    clipPath(innerPath) {
        drawPath(
            path = innerPath,
            brush = Brush.verticalGradient(
                listOf(satinTop, satinBot),
                startY = cy - armLen * 0.9f,
                endY = cy + armLen * 0.9f,
            ),
        )
    }
    drawPath(
        path = innerPath,
        color = Color.White.copy(alpha = 0.10f * a),
        style = Stroke(width = 1.1f, join = StrokeJoin.Round),
    )

    // Crisp specular edge highlight (single seamless contour, zero inner crossing strokes)
    val isPressed = (pressedMask and (NativeCore.KEY_UP or NativeCore.KEY_DOWN or NativeCore.KEY_LEFT or NativeCore.KEY_RIGHT)) != 0
    val borderCol = (if (isPressed) lerp(style.dpadBorder, style.glow, 0.45f) else style.dpadBorder).copy(alpha = 0.78f * a)
    drawPath(
        path = outerPath,
        color = borderCol,
        style = Stroke(width = 1.6f, join = StrokeJoin.Round),
    )

    // Center thumb cradle concavity
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color.Black.copy(alpha = 0.42f * a), Color.Transparent),
            center = Offset(cx, cy),
            radius = armW * 0.36f,
        ),
        radius = armW * 0.36f,
        center = Offset(cx, cy),
    )

    // Directional active glow & micro-grooves on each arm
    drawDpadDirectionWedges(cx, cy, r, armLen, armW, style, pressedMask, a)
}

internal fun DrawScope.drawClassicCrossCap(
    cx: Float,
    cy: Float,
    r: Float,
    style: MegaButtonStyle,
    pressedMask: Int,
    alpha: Float,
) {
    val a = alpha.coerceIn(0.18f, 1f)
    val armW = r * 0.58f
    val armLen = r * 0.90f
    val armSpan = armLen * 2f
    val outerCornerR = armW * 0.16f
    val innerFilletR = armW * 0.14f

    // Soft drop shadow (single unified cross contour)
    val shadowPath = buildUnifiedCrossPath(cx, cy + 3.5f, armW, armSpan, outerCornerR, innerFilletR)
    drawPath(path = shadowPath, color = Color.Black.copy(alpha = 0.35f * a))

    // Clean flat classic Sega cross (single unified path, zero center intersection lines)
    val crossPath = buildUnifiedCrossPath(cx, cy, armW, armSpan, outerCornerR, innerFilletR)
    drawPath(
        path = crossPath,
        brush = Brush.verticalGradient(
            listOf(style.dpadBgTop.copy(alpha = 0.94f * a), style.dpadBgBottom.copy(alpha = 0.94f * a)),
            startY = cy - armLen,
            endY = cy + armLen,
        ),
    )
    drawPath(
        path = crossPath,
        color = style.dpadBorder.copy(alpha = 0.74f * a),
        style = Stroke(width = 1.5f, join = StrokeJoin.Round),
    )

    drawDpadDirectionWedges(cx, cy, r, armLen, armW, style, pressedMask, a)
}

internal fun DrawScope.drawConcaveDiscCap(
    cx: Float,
    cy: Float,
    r: Float,
    style: MegaButtonStyle,
    pressedMask: Int,
    alpha: Float,
) {
    val a = alpha.coerceIn(0.18f, 1f)
    val discR = r * 0.92f

    // Authentic Sega Mega Drive / Saturn floating concave 8-way rolling disc
    drawCircle(
        color = Color.Black.copy(alpha = 0.42f * a),
        radius = discR,
        center = Offset(cx, cy + 4f),
    )
    drawCircle(
        brush = Brush.radialGradient(
            listOf(
                lerp(style.dpadBgBottom, Color.Black, 0.30f).copy(alpha = 0.96f * a),
                style.dpadBgTop.copy(alpha = 0.96f * a),
                style.dpadBgBottom.copy(alpha = 0.94f * a),
            ),
            center = Offset(cx, cy),
            radius = discR,
        ),
        radius = discR,
        center = Offset(cx, cy),
    )
    drawCircle(
        color = style.dpadBorder.copy(alpha = 0.80f * a),
        radius = discR,
        center = Offset(cx, cy),
        style = Stroke(width = 1.8f),
    )

    // Raised tactile 8-way cross ridge across the concave dish (single unified path)
    val armW = discR * 0.42f
    val armLen = discR * 0.84f
    val ridgePath = buildUnifiedCrossPath(cx, cy, armW, armLen * 2f, armW * 0.35f, armW * 0.22f)
    val ridgeCol = lerp(style.dpadBgTop, Color.White, 0.14f).copy(alpha = 0.85f * a)
    drawPath(path = ridgePath, color = ridgeCol)
    drawPath(
        path = ridgePath,
        color = Color.White.copy(alpha = 0.14f * a),
        style = Stroke(width = 1.1f, join = StrokeJoin.Round),
    )

    // Subtle diagonal 8-way notches
    val notchCol = style.dpadBorder.copy(alpha = 0.45f * a)
    val diag = discR * 0.58f
    listOf(-1f to -1f, 1f to -1f, -1f to 1f, 1f to 1f).forEach { (sx, sy) ->
        drawCircle(notchCol, radius = discR * 0.055f, center = Offset(cx + sx * diag, cy + sy * diag))
    }

    drawDpadDirectionWedges(cx, cy, r, armLen, armW, style, pressedMask, a)
}

/**
 * Authentic Sega Pico / Beena 4-color directional arrow cluster (Blue Up, Green Down, Yellow Left, Purple Right).
 */
internal fun DrawScope.drawPicoFourColorArrows(
    cx: Float,
    cy: Float,
    r: Float,
    pressedMask: Int,
    alpha: Float,
) {
    val a = alpha.coerceIn(0.22f, 1f)
    val btnR = r * 0.36f
    val offset = r * 0.58f

    data class DirBtn(val mask: Int, val dx: Float, val dy: Float, val top: Color, val bot: Color)
    val dirs = listOf(
        DirBtn(NativeCore.KEY_UP, 0f, -offset, Color(0xFF38BDF8), Color(0xFF0284C7)),
        DirBtn(NativeCore.KEY_DOWN, 0f, offset, Color(0xFF4ADE80), Color(0xFF15803D)),
        DirBtn(NativeCore.KEY_LEFT, -offset, 0f, Color(0xFFFACC15), Color(0xFFCA8A04)),
        DirBtn(NativeCore.KEY_RIGHT, offset, 0f, Color(0xFFC084FC), Color(0xFF7E22CE)),
    )

    dirs.forEach { btn ->
        val active = (pressedMask and btn.mask) != 0
        val center = Offset(cx + btn.dx, cy + btn.dy)
        if (active) {
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(btn.top.copy(alpha = 0.58f * a), Color.Transparent),
                    center = center,
                    radius = btnR * 1.45f,
                ),
                radius = btnR * 1.45f,
                center = center,
            )
        }
        drawCircle(
            brush = Brush.verticalGradient(
                listOf(btn.top.copy(alpha = 0.96f * a), btn.bot.copy(alpha = 0.96f * a)),
                startY = center.y - btnR,
                endY = center.y + btnR,
            ),
            radius = if (active) btnR * 0.94f else btnR,
            center = center,
        )
        drawCircle(
            color = Color.White.copy(alpha = (if (active) 0.92f else 0.55f) * a),
            radius = if (active) btnR * 0.94f else btnR,
            center = center,
            style = Stroke(width = if (active) 2.4f else 1.5f),
        )
        // White directional arrow triangle inside each colored pad
        val triR = btnR * 0.42f
        val path = Path().apply {
            when (btn.mask) {
                NativeCore.KEY_UP -> {
                    moveTo(center.x, center.y - triR)
                    lineTo(center.x + triR * 0.85f, center.y + triR * 0.65f)
                    lineTo(center.x - triR * 0.85f, center.y + triR * 0.65f)
                }
                NativeCore.KEY_DOWN -> {
                    moveTo(center.x, center.y + triR)
                    lineTo(center.x + triR * 0.85f, center.y - triR * 0.65f)
                    lineTo(center.x - triR * 0.85f, center.y - triR * 0.65f)
                }
                NativeCore.KEY_LEFT -> {
                    moveTo(center.x - triR, center.y)
                    lineTo(center.x + triR * 0.65f, center.y - triR * 0.85f)
                    lineTo(center.x + triR * 0.65f, center.y + triR * 0.85f)
                }
                else -> {
                    moveTo(center.x + triR, center.y)
                    lineTo(center.x - triR * 0.65f, center.y - triR * 0.85f)
                    lineTo(center.x - triR * 0.65f, center.y + triR * 0.85f)
                }
            }
            close()
        }
        drawPath(path, Color.White.copy(alpha = 0.94f * a))
    }
}

private fun DrawScope.drawDpadDirectionWedges(
    cx: Float,
    cy: Float,
    r: Float,
    armLen: Float,
    armW: Float,
    style: MegaButtonStyle,
    pressedMask: Int,
    a: Float,
) {
    val activeGlow = style.glow
    val wedgeD = armLen * 0.68f
    val wedgeS = armW * 0.22f

    fun drawDirArrow(active: Boolean, p1: Offset, p2: Offset, p3: Offset) {
        val col = if (active) activeGlow.copy(alpha = 0.98f * a) else style.labelColor.copy(alpha = 0.36f * a)
        val path = Path().apply {
            moveTo(p1.x, p1.y); lineTo(p2.x, p2.y); lineTo(p3.x, p3.y); close()
        }
        if (active) {
            val mid = Offset((p1.x + p2.x + p3.x) / 3f, (p1.y + p2.y + p3.y) / 3f)
            drawCircle(
                brush = Brush.radialGradient(listOf(activeGlow.copy(alpha = 0.50f * a), Color.Transparent), mid, r * 0.38f),
                radius = r * 0.38f,
                center = mid,
            )
        }
        drawPath(path, col)
    }

    drawDirArrow(
        (pressedMask and NativeCore.KEY_UP) != 0,
        Offset(cx, cy - wedgeD - wedgeS * 0.65f),
        Offset(cx + wedgeS, cy - wedgeD + wedgeS * 0.55f),
        Offset(cx - wedgeS, cy - wedgeD + wedgeS * 0.55f),
    )
    drawDirArrow(
        (pressedMask and NativeCore.KEY_DOWN) != 0,
        Offset(cx, cy + wedgeD + wedgeS * 0.65f),
        Offset(cx + wedgeS, cy + wedgeD - wedgeS * 0.55f),
        Offset(cx - wedgeS, cy + wedgeD - wedgeS * 0.55f),
    )
    drawDirArrow(
        (pressedMask and NativeCore.KEY_LEFT) != 0,
        Offset(cx - wedgeD - wedgeS * 0.65f, cy),
        Offset(cx - wedgeD + wedgeS * 0.55f, cy - wedgeS),
        Offset(cx - wedgeD + wedgeS * 0.55f, cy + wedgeS),
    )
    drawDirArrow(
        (pressedMask and NativeCore.KEY_RIGHT) != 0,
        Offset(cx + wedgeD + wedgeS * 0.65f, cy),
        Offset(cx + wedgeD - wedgeS * 0.55f, cy - wedgeS),
        Offset(cx + wedgeD - wedgeS * 0.55f, cy + wedgeS),
    )

    // Subtle center pivot dot
    drawLine(
        color = style.dpadBorder.copy(alpha = 0.25f * a),
        start = Offset(cx - armW * 0.14f, cy),
        end = Offset(cx + armW * 0.14f, cy),
        strokeWidth = 1.2f,
        cap = StrokeCap.Round,
    )
}
