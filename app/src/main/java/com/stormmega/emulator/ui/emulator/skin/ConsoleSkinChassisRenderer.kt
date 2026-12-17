package com.stormmega.emulator.ui.emulator.skin

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke

/**
 * Text-free 3D Sega hardware shell renderer (specular chassis, translucent PCB traces,
 * Sega 16-bit radial rings, Master System geometric grid, Game Gear speaker vents,
 * Sega CD optical bay LEDs, 32X twin fins, Pico colorful dots, and arcade trim).
 */
internal fun DrawScope.drawMegaChassisShell(
    palette: MegaSkinPalette,
    screenRect: Rect,
    w: Float,
    h: Float,
    isPortrait: Boolean,
    dimFactor: Float,
) {
    fun Color.dim(alphaMul: Float = 1f): Color = copy(alpha = (alpha * alphaMul * dimFactor).coerceIn(0f, 1f))

    // 1. Primary 3D molded shell base gradient
    drawRect(
        brush = Brush.verticalGradient(
            listOf(palette.bodyTop.dim(), palette.bodyBottom.dim()),
            startY = 0f,
            endY = h,
        ),
    )

    // 2. Specular studio rim & top sheen
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = if (palette.metallic) 0.24f else 0.12f).dim(),
                Color.Transparent,
                Color.Black.copy(alpha = 0.22f).dim(),
            ),
            start = Offset(0f, 0f),
            end = Offset(w, h),
        ),
    )

    // 3. Translucent shell internal PCB traces & IC chips
    if (palette.translucent) {
        drawTranslucentPcbLayer(palette, w, h, dimFactor)
    }

    // 4. Form-factor specific hardware sculptural geometry (zero text or brand logos)
    when (palette.form) {
        HardwareShellForm.GENESIS_M1, HardwareShellForm.MEGA_DRIVE -> {
            drawGenesisModel1Rings(palette, screenRect, w, h, isPortrait, dimFactor)
        }
        HardwareShellForm.GENESIS_M2 -> {
            drawGenesisModel2Bevels(palette, screenRect, w, h, dimFactor)
        }
        HardwareShellForm.SEGA_CD -> {
            drawSegaCdOpticalAccents(palette, screenRect, w, h, isPortrait, dimFactor)
        }
        HardwareShellForm.SEGA_32X -> {
            drawSega32xCoolingVents(palette, screenRect, w, h, isPortrait, dimFactor)
        }
        HardwareShellForm.MASTER_SYSTEM, HardwareShellForm.MARK_III -> {
            drawMasterSystemTechGrid(palette, w, h, dimFactor)
        }
        HardwareShellForm.GAME_GEAR, HardwareShellForm.NOMAD -> {
            drawHandheldSpeakerGrilles(palette, screenRect, w, h, isPortrait, dimFactor)
        }
        HardwareShellForm.SG_1000, HardwareShellForm.SC_3000 -> {
            drawRetroComputerRibs(palette, screenRect, w, h, dimFactor)
        }
        HardwareShellForm.PICO -> {
            drawPicoPlayfulAccentDots(palette, screenRect, w, h, isPortrait, dimFactor)
        }
        HardwareShellForm.ARCADE -> {
            drawArcadeCabinetTrim(palette, screenRect, w, h, dimFactor)
        }
        HardwareShellForm.AURORA -> {
            drawAuroraStudioTrim(palette, screenRect, w, h, dimFactor)
        }
    }

    // 5. Recessed 3D display bezel frame around game viewport
    drawDisplayRecessBezel(palette, screenRect, dimFactor)

    // 6. Power / Access LED glow dot beside display frame
    val ledX = (screenRect.left - 14f).coerceAtLeast(14f)
    val ledY = (screenRect.top + 18f).coerceAtMost(h - 14f)
    drawCircle(
        brush = Brush.radialGradient(
            listOf(palette.powerLed.dim(0.85f), palette.powerLed.copy(alpha = 0f)),
            center = Offset(ledX, ledY),
            radius = 11f,
        ),
        radius = 11f,
        center = Offset(ledX, ledY),
    )
    drawCircle(color = palette.powerLed.dim(), radius = 3.2f, center = Offset(ledX, ledY))
}

private fun DrawScope.drawTranslucentPcbLayer(
    palette: MegaSkinPalette,
    w: Float,
    h: Float,
    dim: Float,
) {
    val traceColor = palette.accent.copy(alpha = 0.14f * dim)
    val chipFill = Color(0xFF0A0E16).copy(alpha = 0.28f * dim)
    val chipPin = Color(0xFFD1D5DB).copy(alpha = 0.18f * dim)
    val step = 36f
    var x = 18f
    while (x < w) {
        drawLine(traceColor, Offset(x, 0f), Offset(x, h), strokeWidth = 1.1f)
        x += step
    }
    var y = 24f
    while (y < h) {
        drawLine(traceColor, Offset(0f, y), Offset(w, y), strokeWidth = 0.9f)
        y += step * 1.4f
    }
    // Stylized 68000 / VDP IC silhouettes
    val chipW = minOf(w, h) * 0.14f
    val chipH = chipW * 0.65f
    listOf(Offset(w * 0.08f, h * 0.20f), Offset(w * 0.84f, h * 0.76f)).forEach { pt ->
        drawRoundRect(
            color = chipFill,
            topLeft = pt,
            size = Size(chipW, chipH),
            cornerRadius = CornerRadius(4f, 4f),
        )
        drawRoundRect(
            color = chipPin,
            topLeft = pt,
            size = Size(chipW, chipH),
            cornerRadius = CornerRadius(4f, 4f),
            style = Stroke(width = 1.2f),
        )
    }
}

private fun DrawScope.drawGenesisModel1Rings(
    palette: MegaSkinPalette,
    screenRect: Rect,
    w: Float,
    h: Float,
    isPortrait: Boolean,
    dim: Float,
) {
    val ringCenter = if (isPortrait) {
        Offset(w * 0.5f, (screenRect.bottom + h) * 0.52f)
    } else {
        Offset(w * 0.5f, h * 0.5f)
    }
    val baseR = minOf(w, h) * 0.34f
    drawCircle(
        color = palette.accent.copy(alpha = 0.14f * dim),
        radius = baseR,
        center = ringCenter,
        style = Stroke(width = 2.4f),
    )
    drawCircle(
        color = palette.secondaryTrim.copy(alpha = 0.10f * dim),
        radius = baseR * 0.84f,
        center = ringCenter,
        style = Stroke(width = 1.4f),
    )
    // Iconic horizontal ribbed intake slats on top bezel edge
    val slatY = (screenRect.top * 0.36f).coerceAtLeast(8f)
    for (i in 0..4) {
        val yy = slatY + i * 5f
        drawLine(
            color = Color.Black.copy(alpha = 0.32f * dim),
            start = Offset(w * 0.12f, yy),
            end = Offset(w * 0.88f, yy),
            strokeWidth = 2f,
        )
    }
}

private fun DrawScope.drawGenesisModel2Bevels(
    palette: MegaSkinPalette,
    screenRect: Rect,
    w: Float,
    h: Float,
    dim: Float,
) {
    val accent = palette.accent.copy(alpha = 0.22f * dim)
    drawLine(accent, Offset(16f, screenRect.top - 10f), Offset(w - 16f, screenRect.top - 10f), strokeWidth = 2.5f)
    drawLine(palette.secondaryTrim.copy(alpha = 0.15f * dim), Offset(16f, screenRect.bottom + 10f), Offset(w - 16f, screenRect.bottom + 10f), strokeWidth = 1.6f)
}

private fun DrawScope.drawSegaCdOpticalAccents(
    palette: MegaSkinPalette,
    screenRect: Rect,
    w: Float,
    h: Float,
    isPortrait: Boolean,
    dim: Float,
) {
    val discCenter = if (isPortrait) Offset(w * 0.78f, (screenRect.bottom + h) * 0.55f) else Offset(w * 0.90f, h * 0.5f)
    val discR = minOf(w, h) * 0.16f
    for (mult in listOf(1.0f, 0.72f, 0.36f)) {
        drawCircle(
            color = palette.accent.copy(alpha = 0.18f * dim),
            radius = discR * mult,
            center = discCenter,
            style = Stroke(width = 1.8f),
        )
    }
    // Dual status LEDs (Access + Ready)
    val ledY = (screenRect.top + 34f).coerceAtMost(h - 14f)
    val ledX = (screenRect.left - 14f).coerceAtLeast(14f)
    drawCircle(color = palette.secondaryTrim.copy(alpha = 0.85f * dim), radius = 3f, center = Offset(ledX, ledY))
}

private fun DrawScope.drawSega32xCoolingVents(
    palette: MegaSkinPalette,
    screenRect: Rect,
    w: Float,
    h: Float,
    isPortrait: Boolean,
    dim: Float,
) {
    val finColor = palette.accent.copy(alpha = 0.24f * dim)
    val count = 6
    val leftEdge = if (isPortrait) w * 0.08f else 14f
    val rightEdge = if (isPortrait) w * 0.92f else w - 14f
    for (i in 0 until count) {
        val t = i / (count - 1).toFloat()
        val y = screenRect.top + screenRect.height * (0.18f + t * 0.64f)
        drawLine(finColor, Offset(leftEdge, y), Offset(leftEdge + 22f, y), strokeWidth = 2.4f)
        drawLine(finColor, Offset(rightEdge - 22f, y), Offset(rightEdge, y), strokeWidth = 2.4f)
    }
}

private fun DrawScope.drawMasterSystemTechGrid(
    palette: MegaSkinPalette,
    w: Float,
    h: Float,
    dim: Float,
) {
    val grid = palette.bezelOuter.copy(alpha = 0.10f * dim)
    val step = 30f
    var x = 0f
    while (x < w) {
        drawLine(grid, Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
        x += step
    }
    var y = 0f
    while (y < h) {
        drawLine(grid, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
        y += step
    }
    // Iconic diagonal crimson stripe in top-right corner
    val stripe = Path().apply {
        moveTo(w * 0.78f, 0f)
        lineTo(w * 0.88f, 0f)
        lineTo(w, h * 0.14f)
        lineTo(w, h * 0.24f)
        close()
    }
    drawPath(stripe, color = palette.accent.copy(alpha = 0.22f * dim))
}

private fun DrawScope.drawHandheldSpeakerGrilles(
    palette: MegaSkinPalette,
    screenRect: Rect,
    w: Float,
    h: Float,
    isPortrait: Boolean,
    dim: Float,
) {
    val holeColor = Color.Black.copy(alpha = 0.40f * dim)
    val cx = if (isPortrait) w * 0.84f else (screenRect.left * 0.5f).coerceAtLeast(22f)
    val cy = if (isPortrait) (screenRect.bottom + 24f).coerceAtMost(h - 24f) else h * 0.22f
    for (row in 0..2) {
        for (col in 0..4) {
            drawCircle(holeColor, radius = 2.3f, center = Offset(cx + (col - 2) * 7f, cy + (row - 1) * 7f))
        }
    }
    // Triple color stripe accent (Red / Green / Blue inspired by Game Gear hardware)
    val stripeY = (screenRect.top - 9f).coerceAtLeast(8f)
    val sw = 18f
    val sx = screenRect.right - sw * 3.5f
    listOf(Color(0xFFEF4444), Color(0xFF22C55E), Color(0xFF3B82F6)).forEachIndexed { idx, col ->
        drawLine(col.copy(alpha = 0.72f * dim), Offset(sx + idx * (sw + 4f), stripeY), Offset(sx + idx * (sw + 4f) + sw, stripeY), strokeWidth = 3f)
    }
}

private fun DrawScope.drawRetroComputerRibs(
    palette: MegaSkinPalette,
    screenRect: Rect,
    w: Float,
    h: Float,
    dim: Float,
) {
    val rib = palette.accent.copy(alpha = 0.20f * dim)
    drawRect(
        color = rib,
        topLeft = Offset(0f, (screenRect.top - 12f).coerceAtLeast(4f)),
        size = Size(w, 3f),
    )
    for (i in 0..7) {
        val x = w * (0.14f + i * 0.10f)
        drawLine(Color.Black.copy(alpha = 0.24f * dim), Offset(x, 6f), Offset(x, (screenRect.top - 16f).coerceAtLeast(12f)), strokeWidth = 2f)
    }
}

private fun DrawScope.drawPicoPlayfulAccentDots(
    palette: MegaSkinPalette,
    screenRect: Rect,
    w: Float,
    h: Float,
    isPortrait: Boolean,
    dim: Float,
) {
    val dotColors = listOf(Color(0xFFEF4444), Color(0xFFFACC15), Color(0xFF22C55E), Color(0xFF38BDF8))
    val baseY = if (isPortrait) (screenRect.top * 0.5f).coerceAtLeast(10f) else h * 0.12f
    dotColors.forEachIndexed { i, c ->
        val cx = screenRect.left + 20f + i * 18f
        drawCircle(c.copy(alpha = 0.72f * dim), radius = 4.5f, center = Offset(cx, baseY))
    }
}

private fun DrawScope.drawArcadeCabinetTrim(
    palette: MegaSkinPalette,
    screenRect: Rect,
    w: Float,
    h: Float,
    dim: Float,
) {
    val trim = palette.accent.copy(alpha = 0.30f * dim)
    val sec = palette.secondaryTrim.copy(alpha = 0.22f * dim)
    drawLine(trim, Offset(12f, 0f), Offset(12f, h), strokeWidth = 4f)
    drawLine(trim, Offset(w - 12f, 0f), Offset(w - 12f, h), strokeWidth = 4f)
    drawLine(sec, Offset(20f, 0f), Offset(20f, h), strokeWidth = 1.6f)
    drawLine(sec, Offset(w - 20f, 0f), Offset(w - 20f, h), strokeWidth = 1.6f)
}

private fun DrawScope.drawAuroraStudioTrim(
    palette: MegaSkinPalette,
    screenRect: Rect,
    w: Float,
    h: Float,
    dim: Float,
) {
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(palette.accent.copy(alpha = 0.20f * dim), Color.Transparent),
            center = Offset(screenRect.center.x, screenRect.top),
            radius = maxOf(w, h) * 0.65f,
        ),
    )
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(palette.secondaryTrim.copy(alpha = 0.16f * dim), Color.Transparent),
            center = Offset(screenRect.center.x, screenRect.bottom),
            radius = maxOf(w, h) * 0.55f,
        ),
    )
}

private fun DrawScope.drawDisplayRecessBezel(
    palette: MegaSkinPalette,
    screenRect: Rect,
    dim: Float,
) {
    val outerPad = 9f
    val outerRect = Rect(
        (screenRect.left - outerPad).coerceAtLeast(2f),
        (screenRect.top - outerPad).coerceAtLeast(2f),
        screenRect.right + outerPad,
        screenRect.bottom + outerPad,
    )
    drawRoundRect(
        color = palette.bezelInner.copy(alpha = 0.92f * dim),
        topLeft = outerRect.topLeft,
        size = outerRect.size,
        cornerRadius = CornerRadius(12f, 12f),
        style = Stroke(width = 7f),
    )
    drawRoundRect(
        color = palette.bezelOuter.copy(alpha = 0.72f * dim),
        topLeft = outerRect.topLeft,
        size = outerRect.size,
        cornerRadius = CornerRadius(12f, 12f),
        style = Stroke(width = 2.0f),
    )
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.70f * dim),
        topLeft = Offset(screenRect.left - 1.5f, screenRect.top - 1.5f),
        size = Size(screenRect.width + 3f, screenRect.height + 3f),
        cornerRadius = CornerRadius(5f, 5f),
        style = Stroke(width = 2.5f),
    )
}
