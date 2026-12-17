package com.stormmega.emulator.ui.emulator.overlay

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp

/**
 * Pro Studio Rulers (0..100% every 5%, labeled every 10%), Snap Grid overlay,
 * Game Viewport dashed guide, Wing center lines, and color-coded Magnetic Smart Guides.
 */
@Composable
internal fun LayoutEditorRulersAndGridCanvas(
    showRulers: Boolean,
    gridMode: GridSnapMode,
    gameRect: Rect,
    safeRect: Rect,
    activeGuides: List<ActiveSnapGuide>,
    modifier: Modifier = Modifier,
) {
    val labelPaint = remember {
        Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.argb(200, 148, 163, 184)
            textSize = 22f
            textAlign = Paint.Align.LEFT
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val sw = safeRect.width.coerceAtLeast(64f)
        val sh = safeRect.height.coerceAtLeast(64f)
        val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)

        // 1. Snap Grid lines
        if (gridMode != GridSnapMode.OFF && gridMode.stepFraction > 0f) {
            val gridColor = Color(0x2400E5FF)
            var f = gridMode.stepFraction
            while (f < 0.999f) {
                val gx = safeRect.left + sw * f
                val gy = safeRect.top + sh * f
                drawLine(gridColor, Offset(gx, safeRect.top), Offset(gx, safeRect.bottom), strokeWidth = 1f)
                drawLine(gridColor, Offset(safeRect.left, gy), Offset(safeRect.right, gy), strokeWidth = 1f)
                f += gridMode.stepFraction
            }
        }

        // 2. Center crosshairs & wing midlines
        val midX = safeRect.left + sw * 0.5f
        val midY = safeRect.top + sh * 0.5f
        drawLine(Color(0x3300E5FF), Offset(midX, safeRect.top), Offset(midX, safeRect.bottom), strokeWidth = 1.2f, pathEffect = dash)
        drawLine(Color(0x2800E5FF), Offset(safeRect.left, midY), Offset(safeRect.right, midY), strokeWidth = 1.2f, pathEffect = dash)

        if (gameRect.left - safeRect.left > 48f) {
            val lMid = (safeRect.left + gameRect.left) * 0.5f
            drawLine(Color(0x2638BDF8), Offset(lMid, safeRect.top), Offset(lMid, safeRect.bottom), strokeWidth = 1f, pathEffect = dash)
        }
        if (safeRect.right - gameRect.right > 48f) {
            val rMid = (gameRect.right + safeRect.right) * 0.5f
            drawLine(Color(0x2638BDF8), Offset(rMid, safeRect.top), Offset(rMid, safeRect.bottom), strokeWidth = 1f, pathEffect = dash)
        }

        // 3. Game viewport dashed bounding frame
        drawRect(
            color = Color(0x8800E5FF),
            topLeft = gameRect.topLeft,
            size = gameRect.size,
            style = Stroke(width = 1.6.dp.toPx(), pathEffect = dash),
        )

        // 4. 18dp Top & Left percentage rulers
        if (showRulers) {
            val rulerThickness = 18.dp.toPx()
            val rulerBg = Color(0xB8080C16)
            val tickCol = Color(0x9994A3B8)
            labelPaint.textSize = 9.dp.toPx()

            drawRect(rulerBg, topLeft = Offset(safeRect.left, safeRect.top), size = androidx.compose.ui.geometry.Size(sw, rulerThickness))
            drawRect(rulerBg, topLeft = Offset(safeRect.left, safeRect.top), size = androidx.compose.ui.geometry.Size(rulerThickness, sh))

            for (pct in 0..100 step 5) {
                val frac = pct / 100f
                val major = pct % 10 == 0
                val tickLen = if (major) rulerThickness * 0.52f else rulerThickness * 0.28f

                val x = safeRect.left + sw * frac
                drawLine(tickCol, Offset(x, safeRect.top + rulerThickness - tickLen), Offset(x, safeRect.top + rulerThickness), strokeWidth = 1f)
                if (major && pct in 10..90) {
                    drawIntoCanvas { c ->
                        c.nativeCanvas.drawText("$pct", x + 2f, safeRect.top + rulerThickness * 0.62f, labelPaint)
                    }
                }

                val y = safeRect.top + sh * frac
                drawLine(tickCol, Offset(safeRect.left + rulerThickness - tickLen, y), Offset(safeRect.left + rulerThickness, y), strokeWidth = 1f)
                if (major && pct in 10..90) {
                    drawIntoCanvas { c ->
                        c.nativeCanvas.drawText("$pct", safeRect.left + 2f, y - 2f, labelPaint)
                    }
                }
            }
        }

        // 5. Color-coded active Magnetic Snap Guides
        activeGuides.forEach { g ->
            val col = when (g.kind) {
                SnapGuideKind.MIRROR_SYMMETRY -> Color(0xFFFF2E93)
                SnapGuideKind.CENTER_SYMMETRY, SnapGuideKind.EDGE_MAGNET -> Color(0xFF00E5FF)
                SnapGuideKind.WING_CENTER -> Color(0xFF38BDF8)
                SnapGuideKind.SIBLING_ALIGN -> Color(0xFFE879F9)
            }
            if (g.isVertical) {
                val gx = safeRect.left + sw * g.fraction
                drawLine(col, Offset(gx, safeRect.top), Offset(gx, safeRect.bottom), strokeWidth = 2.dp.toPx())
            } else {
                val gy = safeRect.top + sh * g.fraction
                drawLine(col, Offset(safeRect.left, gy), Offset(safeRect.right, gy), strokeWidth = 2.dp.toPx())
            }
        }
    }
}
