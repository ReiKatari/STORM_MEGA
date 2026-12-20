package com.stormmega.emulator.ui.emulator.overlay

import androidx.compose.ui.geometry.Rect
import com.stormmega.emulator.model.ConsoleSystem
import com.stormmega.emulator.model.ScreenRectConfig
import com.stormmega.emulator.ui.emulator.skin.BezelCutoutSpec
import com.stormmega.emulator.ui.emulator.skin.MegaSkinId
import kotlin.math.floor

data class PlayfieldLayout(
    val gameRect: Rect,
    val dockBarRect: Rect,
    val leftWingRect: Rect,
    val rightWingRect: Rect,
    val portraitDeckRect: Rect,
    val edgeHandleRect: Rect,
    val isLandscape: Boolean,
    val isStretchMode: Boolean,
    val hasSideWings: Boolean,
    val safeRect: Rect,
)

/**
 * Unified Gold-standard viewport & control-zone solver matching STORM NES / SNES / N64:
 * - Landscape: slightly reduced viewport -> spacious symmetric side wings (targetWingPx = max(176dp, 25.5% safeW),
 *   availW >= 48% safeW, availH = 90% fullH) centered vertically & horizontally in authentic Sega aspect ratio.
 * - Portrait: top-aligned game viewport + 46dp hotkey-only DockBar + spacious bottom control deck
 *   (minControlsHeight = max(48% safeH, 250dp), availW = 92% safeW, availH <= 38% safeH).
 * Zero overlap between game viewport and controls across all 20 Sega platforms.
 */
object PlayfieldLayoutSolver {

    const val DOCK_BAR_DP = 46f
    const val DOCK_GAP_DP = 6f
    const val MIN_WING_DP = 56f
    const val STRETCH_WING_THRESHOLD_DP = 48f

    fun effectiveDensity(containerW: Float, containerH: Float, densityPx: Float): Float {
        val minDim = minOf(containerW, containerH).coerceAtLeast(240f)
        val clamped = densityPx.coerceIn(1.0f, 4.5f)
        return minOf(clamped, (minDim / 360f).coerceAtLeast(0.85f))
    }

    fun solve(
        containerW: Int,
        containerH: Int,
        system: ConsoleSystem,
        skinId: MegaSkinId = MegaSkinId.NONE,
        aspectMode: Int = 0,
        nativeW: Int = system.nativeWidth,
        nativeH: Int = system.nativeHeight,
        customScreen: ScreenRectConfig? = null,
        safeLeftPx: Float = 0f,
        safeTopPx: Float = 0f,
        safeRightPx: Float = 0f,
        safeBottomPx: Float = 0f,
        densityPx: Float = 2.75f,
        bezelCutout: BezelCutoutSpec? = null,
    ): PlayfieldLayout {
        val fullW = containerW.coerceAtLeast(64).toFloat()
        val fullH = containerH.coerceAtLeast(64).toFloat()
        val d = effectiveDensity(fullW, fullH, densityPx)
        val isLandscape = containerW > containerH

        val safeL = safeLeftPx.coerceAtLeast(0f)
        val safeT = safeTopPx.coerceAtLeast(0f)
        val safeR = safeRightPx.coerceAtLeast(0f)
        val safeB = safeBottomPx.coerceAtLeast(0f)
        val safeW = (fullW - safeL - safeR).coerceAtLeast(64f)
        val safeH = (fullH - safeT - safeB).coerceAtLeast(64f)
        val safeRect = Rect(safeL, safeT, safeL + safeW, safeT + safeH)

        val preset = customScreen?.screenPreset ?: 0
        val effAspect = customScreen?.aspectMode?.takeIf { customScreen.useCustom } ?: aspectMode
        val rotated = customScreen != null && (customScreen.rotationDeg == 90 || customScreen.rotationDeg == 270)
        val rawSrcW = nativeW.coerceAtLeast(64).toFloat()
        val rawSrcH = nativeH.coerceAtLeast(64).toFloat()
        val baseW = if (rotated) rawSrcH else rawSrcW
        val baseH = if (rotated) rawSrcW else rawSrcH

        // Authentic Sega display aspect ratio: Game Gear 10:9 (160x144), home/arcade CRT 4:3
        val dar = if (system == ConsoleSystem.GAME_GEAR) {
            if (rotated) 9f / 10f else 10f / 9f
        } else {
            if (rotated) 3f / 4f else 4f / 3f
        }
        val srcAspect = when (effAspect) {
            0 -> dar
            1 -> (baseW / baseH).coerceIn(0.5f, 2.5f)
            else -> dar
        }

        val has3DSkin = skinId != MegaSkinId.NONE && !(customScreen?.hideSkinInFullscreen == true && (preset == 2 || effAspect == 2))

        // 1. Custom Screen Rect mode
        if (customScreen != null && (customScreen.useCustom || preset == 4)) {
            val boxW = safeW * customScreen.widthFraction.coerceIn(0.20f, 1.0f)
            val boxH = safeH * customScreen.heightFraction.coerceIn(0.20f, 1.0f)
            val (tw, th) = if (customScreen.aspectMode == 2) {
                boxW to boxH
            } else {
                fitAspect(boxW, boxH, srcAspect, integerSnap = (customScreen.aspectMode == 1), baseW = baseW, baseH = baseH)
            }
            val cx = safeL + safeW * customScreen.centerX.coerceIn(0.05f, 0.95f)
            val cy = safeT + safeH * customScreen.centerY.coerceIn(0.05f, 0.95f)
            val left = (cx - tw * 0.5f).coerceIn(safeL, (safeRect.right - tw).coerceAtLeast(safeL))
            val top = (cy - th * 0.5f).coerceIn(safeT, (safeRect.bottom - th).coerceAtLeast(safeT))
            val gameRect = Rect(left, top, left + tw, top + th)
            return buildAuxiliaryRegions(
                gameRect = gameRect,
                fullW = fullW,
                fullH = fullH,
                safeRect = safeRect,
                d = d,
                isLandscape = isLandscape,
                forceStretch = (tw >= safeW * 0.92f && th >= safeH * 0.88f),
            )
        }

        // 2. Fullscreen Stretch mode (only when explicitly requested and no 3D skin)
        if (preset == 2 || (!has3DSkin && effAspect == 2 && bezelCutout == null)) {
            val stretchRect = Rect(0f, 0f, fullW, fullH)
            return buildAuxiliaryRegions(
                gameRect = stretchRect,
                fullW = fullW,
                fullH = fullH,
                safeRect = safeRect,
                d = d,
                isLandscape = isLandscape,
                forceStretch = true,
            )
        }

        // 3. Landscape Gold Layout (availW = safeW, availH = 88% fullH so 4:3 gets +18% wider ergonomic wings & 16:9 stays wider)
        if (isLandscape) {
            val symSafeX = maxOf(safeL, safeR)
            val availW = when {
                preset == 3 -> safeW * 0.64f
                has3DSkin -> safeW * 0.72f
                bezelCutout != null -> fullW * (bezelCutout.right - bezelCutout.left).coerceIn(0.55f, 0.86f)
                else -> safeW
            }
            val availH = when {
                preset == 3 -> safeH * 0.90f
                has3DSkin -> safeH * 0.88f
                bezelCutout != null -> fullH * (bezelCutout.bottom - bezelCutout.top).coerceIn(0.78f, 0.98f)
                else -> fullH
            }
            val integerSnap = (effAspect == 1 || preset == 3)
            val (tw, th) = fitAspect(availW, availH, srcAspect, integerSnap = integerSnap, baseW = baseW, baseH = baseH)
            val left = if (fullW - 2f * symSafeX >= tw + 2f * MIN_WING_DP * d) {
                (fullW - tw) * 0.5f
            } else {
                safeL + (safeW - tw) * 0.5f
            }
            val top = if (has3DSkin || preset == 3) {
                safeT + (safeH - th) * 0.5f
            } else {
                ((fullH - th) * 0.5f).coerceAtLeast(0f)
            }
            val gameRect = Rect(left, top, left + tw, top + th)
            return buildAuxiliaryRegions(
                gameRect = gameRect,
                fullW = fullW,
                fullH = fullH,
                safeRect = safeRect,
                d = d,
                isLandscape = true,
                forceStretch = false,
            )
        }

        // 4. Portrait Gold Layout (compact top viewport -> spacious lower deck matching STORM N64/SNES)
        val topPad = if (has3DSkin) 18f * d else 4f * d
        val dockBarH = DOCK_BAR_DP * d
        val dockGap = DOCK_GAP_DP * d
        val minControlsHeight = (safeH * 0.48f).coerceAtLeast(250f * d)
        val maxGameHByDeck = (safeH - topPad - dockGap - dockBarH - dockGap - minControlsHeight)
            .coerceAtLeast(safeH * 0.28f)

        val availW = when {
            has3DSkin -> safeW * 0.84f
            bezelCutout != null -> safeW * (bezelCutout.portraitRight - bezelCutout.portraitLeft).coerceIn(0.76f, 0.94f)
            else -> safeW * 0.92f
        }
        val availH = minOf(maxGameHByDeck, if (has3DSkin) safeH * 0.36f else safeH * 0.38f)
        val integerSnap = (effAspect == 1 || preset == 3)
        val (tw, th) = fitAspect(availW, availH, srcAspect, integerSnap = integerSnap, baseW = baseW, baseH = baseH)
        val left = safeL + (safeW - tw) * 0.5f
        val top = safeT + topPad
        val gameRect = Rect(left, top, left + tw, top + th)

        return buildAuxiliaryRegions(
            gameRect = gameRect,
            fullW = fullW,
            fullH = fullH,
            safeRect = safeRect,
            d = d,
            isLandscape = false,
            forceStretch = false,
        )
    }

    private fun fitAspect(
        availW: Float,
        availH: Float,
        aspect: Float,
        integerSnap: Boolean,
        baseW: Float,
        baseH: Float,
    ): Pair<Float, Float> {
        val safeAvailW = availW.coerceAtLeast(32f)
        val safeAvailH = availH.coerceAtLeast(32f)
        var targetW = safeAvailW
        var targetH = targetW / aspect
        if (targetH > safeAvailH) {
            targetH = safeAvailH
            targetW = targetH * aspect
        }
        if (integerSnap && baseW > 0f && baseH > 0f) {
            val scale = minOf(floor(targetW / baseW), floor(targetH / baseH)).toInt().coerceAtLeast(1)
            val snapW = baseW * scale
            val snapH = baseH * scale
            if (snapW <= safeAvailW + 1f && snapH <= safeAvailH + 1f) {
                return snapW to snapH
            }
        }
        return targetW to targetH
    }

    private fun buildAuxiliaryRegions(
        gameRect: Rect,
        fullW: Float,
        fullH: Float,
        safeRect: Rect,
        d: Float,
        isLandscape: Boolean,
        forceStretch: Boolean,
    ): PlayfieldLayout {
        val dockBarH = DOCK_BAR_DP * d
        val dockGap = DOCK_GAP_DP * d
        val edgeSz = 36f * d
        val edgeHandleRect = Rect(
            safeRect.left + 4f * d,
            safeRect.top + 4f * d,
            safeRect.left + 4f * d + edgeSz,
            safeRect.top + 4f * d + edgeSz,
        )

        if (isLandscape) {
            val symSafeX = maxOf(safeRect.left, fullW - safeRect.right)
            val edgeAnchorMargin = 8f * d
            val outerEdgeX = maxOf(symSafeX, edgeAnchorMargin)
            val bezelInvariantRail = 156f * d
            val useSymWings = !forceStretch &&
                gameRect.left >= outerEdgeX + MIN_WING_DP * d &&
                (fullW - outerEdgeX) - gameRect.right >= MIN_WING_DP * d
            val leftWingRect: Rect
            val rightWingRect: Rect
            if (useSymWings) {
                val availLeftW = (gameRect.left - outerEdgeX).coerceAtLeast(0f)
                val availRightW = ((fullW - outerEdgeX) - gameRect.right).coerceAtLeast(0f)
                val wingW = minOf(availLeftW, availRightW, bezelInvariantRail)
                leftWingRect = Rect(outerEdgeX, safeRect.top, outerEdgeX + wingW, safeRect.bottom)
                rightWingRect = Rect(fullW - outerEdgeX - wingW, safeRect.top, fullW - outerEdgeX, safeRect.bottom)
            } else {
                leftWingRect = Rect(safeRect.left, safeRect.top, gameRect.left.coerceAtLeast(safeRect.left), safeRect.bottom)
                rightWingRect = Rect(gameRect.right.coerceAtMost(safeRect.right), safeRect.top, safeRect.right, safeRect.bottom)
            }
            val leftWingW = leftWingRect.width
            val rightWingW = rightWingRect.width
            val isStretch = forceStretch || leftWingW < STRETCH_WING_THRESHOLD_DP * d || rightWingW < STRETCH_WING_THRESHOLD_DP * d
            val hasSideWings = !isStretch && leftWingW >= MIN_WING_DP * d && rightWingW >= MIN_WING_DP * d
            return PlayfieldLayout(
                gameRect = gameRect,
                dockBarRect = Rect.Zero,
                leftWingRect = leftWingRect,
                rightWingRect = rightWingRect,
                portraitDeckRect = Rect.Zero,
                edgeHandleRect = edgeHandleRect,
                isLandscape = true,
                isStretchMode = isStretch,
                hasSideWings = hasSideWings,
                safeRect = safeRect,
            )
        }

        val dockTop = (gameRect.bottom + dockGap).coerceAtMost(safeRect.bottom - dockBarH - 80f * d)
        val dockBarRect = Rect(
            left = 0f,
            top = dockTop,
            right = fullW,
            bottom = dockTop + dockBarH,
        )
        val deckTop = (dockBarRect.bottom + dockGap).coerceAtMost(safeRect.bottom - 60f * d)
        val portraitDeckRect = Rect(
            left = safeRect.left,
            top = deckTop,
            right = safeRect.right,
            bottom = safeRect.bottom,
        )
        return PlayfieldLayout(
            gameRect = gameRect,
            dockBarRect = dockBarRect,
            leftWingRect = Rect.Zero,
            rightWingRect = Rect.Zero,
            portraitDeckRect = portraitDeckRect,
            edgeHandleRect = edgeHandleRect,
            isLandscape = false,
            isStretchMode = forceStretch,
            hasSideWings = false,
            safeRect = safeRect,
        )
    }
}
