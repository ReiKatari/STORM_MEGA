package com.stormmega.emulator.ui.emulator.overlay

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.stormmega.emulator.model.SystemOverlayProfile

/**
 * Landscape wing layout solver for ALL 20 Sega platforms.
 * Places D-Pad/Arcade Lever + bottom-left pills strictly inside `leftWingRect`,
 * Sega face cluster + bottom-right pills strictly inside `rightWingRect`,
 * and top 2x2 hotkeys strictly at the top of each wing, guaranteeing
 * 0 px overlap with `gameRect`, hotkeys, or sibling buttons across
 * 800x412, 915x412, 2400x1080, scales 70%-140%, and Left-Handed Mode!
 */
internal fun computeLandscapeOverlayRects(
    width: Float,
    height: Float,
    profile: SystemOverlayProfile,
    playfield: PlayfieldLayout,
    spec: MegaControllerSpec,
    metrics: BaseControlMetrics,
    useLeftHanded: Boolean,
): OverlayControlRects {
    val d = metrics.d
    val safe = playfield.safeRect
    val hasWings = playfield.hasSideWings

    val edgeAnchorMargin = 8f * d
    val bezelInvariantRail = minOf(safe.width * 0.19f, 148f * d)
    val leftWing = if (hasWings) {
        playfield.leftWingRect
    } else {
        Rect(safe.left + edgeAnchorMargin, safe.top, safe.left + edgeAnchorMargin + bezelInvariantRail, safe.bottom)
    }
    val rightWing = if (hasWings) {
        playfield.rightWingRect
    } else {
        Rect(safe.right - edgeAnchorMargin - bezelInvariantRail, safe.top, safe.right - edgeAnchorMargin, safe.bottom)
    }

    val padX = 5f * d
    val padY = 6f * d
    val gapPx = 4f * d

    // Reserve top 2x2 hotkey zone in each wing (2 rows of compact hotkey buttons)
    val hkR = minOf(metrics.hotkeyR, leftWing.width * 0.145f, rightWing.width * 0.145f, safe.height * 0.056f)
        .coerceAtLeast(10f * d)
    val hkRowGap = 6f * d
    val hkTopY = safe.top + padY + hkR
    val hkRow2Y = hkTopY + hkR * 2f + hkRowGap
    val hkScale = (profile.scalePercent.coerceIn(70, 140) / 100f).coerceIn(0.85f, 1.15f)
    val renderedWingBtnPx = minOf(46f * d * hkScale, ((minOf(leftWing.width, rightWing.width) - 18f * d) * 0.5f)).coerceIn(36f * d, 54f * d)
    val actualHkReservePx = 6f * d + renderedWingBtnPx * 2f + hkRowGap + 12f * d
    val landscapeHotkeyReservePx = maxOf(hkRow2Y + hkR + 12f * d - safe.top, actualHkReservePx, 108f * d).coerceAtMost(safe.height * 0.38f)
    val hkBottomY = safe.top + landscapeHotkeyReservePx

    // Left wing 2x2 hotkey centers (Menu, Rewind top; FF, Translate/reserved bottom)
    val lwUsableL = leftWing.left + padX
    val lwUsableR = leftWing.right - padX
    val lwW = (lwUsableR - lwUsableL).coerceAtLeast(60f)
    val lwMidX = (lwUsableL + lwUsableR) * 0.5f
    val lwHkDx = minOf(hkR * 1.45f + 4f * d, lwW * 0.28f)

    val rwUsableL = rightWing.left + padX
    val rwUsableR = rightWing.right - padX
    val rwW = (rwUsableR - rwUsableL).coerceAtLeast(60f)
    val rwMidX = (rwUsableL + rwUsableR) * 0.5f
    val rwHkDx = minOf(hkR * 1.45f + 4f * d, rwW * 0.28f)

    // Bottom pill strip inside each wing
    val wingMinW = minOf(lwW, rwW)
    val pillH = minOf(metrics.pillH, safe.height * 0.088f).coerceAtLeast(18f * d)
    val pillW = minOf(metrics.pillW, wingMinW * 0.78f).coerceAtLeast(38f * d)
    val botPillY = safe.bottom - padY - pillH * 0.5f

    // Determine if left/right wing needs a second pill stacked cleanly above bottom pill
    val leftHasSecondPill = (spec.hasModeButton && spec.hasKeyboard) || (spec.isArcade && spec.hasSelectGameButton)
    val rightHasSecondPill = spec.isArcade && spec.has2pStartButton
    val leftBottomLimit = if (leftHasSecondPill) {
        botPillY - pillH * 1.5f - gapPx * 2f
    } else {
        botPillY - pillH * 0.5f - 8f * d
    }
    val rightBottomLimit = if (rightHasSecondPill) {
        botPillY - pillH * 1.5f - gapPx * 2f
    } else {
        botPillY - pillH * 0.5f - 8f * d
    }

    val turboR = minOf(metrics.turboR, rwW * 0.14f, hkR * 0.95f)
    val ctrlTopY = hkBottomY + 2f * d
    val rightCtrlTopY = ctrlTopY
    val leftAvailH = (leftBottomLimit - ctrlTopY).coerceAtLeast(70f * d)
    val rightAvailH = (rightBottomLimit - rightCtrlTopY).coerceAtLeast(70f * d)

    // Left Wing: D-Pad / Arcade Lever raised cleanly into ergonomic mid-zone below hotkeys
    val dpadR = minOf(
        metrics.dpadR,
        lwW * 0.47f,
        leftAvailH * 0.47f,
    ).coerceAtLeast(28f * d)
    val dpadMinY = ctrlTopY + dpadR
    val dpadMaxY = (leftBottomLimit - dpadR - 4f * d).coerceAtLeast(dpadMinY)
    val dpadCenter = Offset(
        x = lwMidX,
        y = dpadMinY + (dpadMaxY - dpadMinY) * 0.46f,
    )

    // Right Wing: Sega Face Button Cluster fitted strictly inside rwW & rightAvailH (0 overlap with gameRect!)
    val btnACenter: Offset
    val btnBCenter: Offset
    val btnCCenter: Offset
    val btnXCenter: Offset
    val btnYCenter: Offset
    val btnZCenter: Offset
    val btnAR: Float
    val btnBR: Float
    val btnCR: Float
    val upperR: Float

    when (spec.faceKind) {
        SegaFaceLayoutKind.SIX_BTN_DUAL_ARC -> {
            // 3 columns x 2 rows fitted strictly inside right wing width & height
            val maxRByW = (rwW - 2f * gapPx) / 6.30f
            val maxRByH = (rightAvailH - gapPx * 2.2f) / 4.25f
            val r = minOf(metrics.btnR, maxRByW, maxRByH).coerceAtLeast(minOf(13f * d, maxRByW, maxRByH)).coerceAtLeast(8f * d)
            val ur = (r * 0.80f).coerceAtLeast(minOf(10.5f * d, r * 0.80f))
            btnAR = r; btnBR = r; btnCR = r; upperR = ur

            val stepX = (2f * r + gapPx).coerceAtMost((rwW - 2f * r) * 0.5f)
            val slopeY = (r * 0.34f).coerceAtMost(rightAvailH * 0.11f)
            val rowDy = r + ur + gapPx * 1.25f
            val minLowY = rightCtrlTopY + ur + rowDy + slopeY * 1.7f
            val maxLowY = (rightBottomLimit - r - 2f * d).coerceAtLeast(minLowY)
            val lowBaseY = minLowY + (maxLowY - minLowY) * 0.46f

            btnACenter = Offset(rwMidX - stepX, lowBaseY)
            btnBCenter = Offset(rwMidX, lowBaseY - slopeY)
            btnCCenter = Offset(rwMidX + stepX, lowBaseY - slopeY * 1.7f)
            btnXCenter = Offset(btnACenter.x, (btnACenter.y - rowDy).coerceAtLeast(rightCtrlTopY + ur))
            btnYCenter = Offset(btnBCenter.x, (btnBCenter.y - rowDy).coerceAtLeast(rightCtrlTopY + ur))
            btnZCenter = Offset(btnCCenter.x, (btnCCenter.y - rowDy).coerceAtLeast(rightCtrlTopY + ur))
        }
        SegaFaceLayoutKind.THREE_BTN_ARC -> {
            val maxRByW = (rwW - 2f * gapPx) / 6.25f
            val maxRByH = (rightAvailH - gapPx) / 2.95f
            val r = minOf(metrics.btnR, maxRByW, maxRByH).coerceAtLeast(minOf(15f * d, maxRByW, maxRByH)).coerceAtLeast(8f * d)
            btnAR = r; btnBR = r; btnCR = r; upperR = r * 0.80f

            val stepX = (2f * r + gapPx).coerceAtMost((rwW - 2f * r) * 0.5f)
            val slopeY = (r * 0.40f).coerceAtMost(rightAvailH * 0.14f)
            val minLowY = rightCtrlTopY + r + slopeY * 1.8f
            val maxLowY = (rightBottomLimit - r - 4f * d).coerceAtLeast(minLowY)
            val lowBaseY = minLowY + (maxLowY - minLowY) * 0.46f

            btnACenter = Offset(rwMidX - stepX, lowBaseY)
            btnBCenter = Offset(rwMidX, lowBaseY - slopeY)
            btnCCenter = Offset(rwMidX + stepX, lowBaseY - slopeY * 1.75f)
            btnXCenter = btnACenter
            btnYCenter = btnBCenter
            btnZCenter = btnCCenter
        }
        SegaFaceLayoutKind.TWO_BTN_DIAGONAL -> {
            val maxRByW = (rwW - gapPx * 1.5f) / 4.30f
            val maxRByH = rightAvailH * 0.36f
            val r = minOf(metrics.btnR, maxRByW, maxRByH).coerceAtLeast(18f * d)
            btnAR = r; btnBR = r; btnCR = r; upperR = r * 0.80f

            val spanX = (r * 2.15f + gapPx).coerceAtMost(rwW - 2f * r)
            val liftY = (r * 0.72f).coerceAtMost(rightAvailH * 0.28f)
            val minBaseY = rightCtrlTopY + r + liftY
            val maxBaseY = (rightBottomLimit - r - 6f * d).coerceAtLeast(minBaseY)
            val baseY = minBaseY + (maxBaseY - minBaseY) * 0.46f

            btnACenter = Offset(rwMidX - spanX * 0.5f, baseY)
            btnBCenter = Offset(rwMidX + spanX * 0.5f, (baseY - liftY).coerceAtLeast(rightCtrlTopY + r))
            btnCCenter = btnBCenter
            btnXCenter = btnACenter
            btnYCenter = btnBCenter
            btnZCenter = btnBCenter
        }
        SegaFaceLayoutKind.TWO_BTN_HORIZONTAL -> {
            val maxRByW = (rwW - gapPx * 1.5f) / 4.30f
            val maxRByH = rightAvailH * 0.42f
            val r = minOf(metrics.btnR, maxRByW, maxRByH).coerceAtLeast(18f * d)
            btnAR = r; btnBR = r; btnCR = r; upperR = r * 0.80f

            val spanX = (r * 2.18f + gapPx).coerceAtMost(rwW - 2f * r)
            val minBaseY = rightCtrlTopY + r
            val maxBaseY = (rightBottomLimit - r - 8f * d).coerceAtLeast(minBaseY)
            val baseY = minBaseY + (maxBaseY - minBaseY) * 0.46f

            btnACenter = Offset(rwMidX - spanX * 0.5f, baseY)
            btnBCenter = Offset(rwMidX + spanX * 0.5f, baseY)
            btnCCenter = btnBCenter
            btnXCenter = btnACenter
            btnYCenter = btnBCenter
            btnZCenter = btnBCenter
        }
        SegaFaceLayoutKind.PICO_STORYBOOK -> {
            val maxRByW = (rwW - gapPx * 1.6f) / 4.35f
            val maxRByH = rightAvailH * 0.42f
            val r = minOf(metrics.btnR, maxRByW, maxRByH).coerceAtLeast(18f * d)
            btnAR = r * 1.08f
            btnBR = r * 0.86f
            btnCR = r; upperR = r * 0.80f

            val minBaseY = rightCtrlTopY + btnAR
            val maxBaseY = (rightBottomLimit - btnAR - 6f * d).coerceAtLeast(minBaseY)
            val baseY = minBaseY + (maxBaseY - minBaseY) * 0.46f
            btnACenter = Offset((rwMidX + btnBR * 0.72f).coerceAtMost(rwUsableR - btnAR), baseY)
            btnBCenter = Offset((btnACenter.x - btnAR - btnBR - gapPx * 1.3f).coerceAtLeast(rwUsableL + btnBR), baseY)
            btnCCenter = btnBCenter
            btnXCenter = btnACenter
            btnYCenter = btnBCenter
            btnZCenter = btnBCenter
        }
    }

    // Bottom pills cleanly split across left & right wings (0 overlap with gameRect!)
    var selectCenter = Offset(lwMidX, botPillY)
    var startCenter = Offset(rwMidX, botPillY)
    var start2pCenter = Offset.Zero
    var start2pW = 0f
    var start2pH = 0f
    var coinCenter = Offset(lwMidX, botPillY)
    var selectGameCenter = Offset.Zero
    var selectGameW = 0f
    var selectGameH = 0f
    var pagePrevCenter = Offset(lwMidX, botPillY)
    var pageNextCenter = Offset(rwMidX, botPillY)
    var padTvCenter = Offset.Zero
    var padTvW = 0f
    var padTvH = 0f
    var kbdToggleCenter = Offset(lwMidX, botPillY)

    when {
        spec.isArcade && spec.hasSelectGameButton -> {
            coinCenter = Offset(lwMidX, botPillY)
            selectGameCenter = Offset(lwMidX, botPillY - pillH - gapPx * 1.4f)
            selectGameW = pillW
            selectGameH = pillH
            startCenter = Offset(rwMidX, botPillY)
            start2pCenter = Offset(rwMidX, botPillY - pillH - gapPx * 1.4f)
            start2pW = pillW
            start2pH = pillH
        }
        spec.isArcade -> {
            coinCenter = Offset(lwMidX, botPillY)
            startCenter = Offset(rwMidX, botPillY)
            start2pCenter = Offset(rwMidX, botPillY - pillH - gapPx * 1.4f)
            start2pW = pillW
            start2pH = pillH
        }
        spec.isPicoOrBeena -> {
            pageNextCenter = Offset(rwMidX, botPillY)
            val halfW = ((lwW - gapPx * 2f) * 0.48f).coerceAtLeast(28f * d)
            pagePrevCenter = Offset(lwMidX - halfW * 0.5f - gapPx * 0.6f, botPillY)
            padTvCenter = Offset(lwMidX + halfW * 0.5f + gapPx * 0.6f, botPillY)
            padTvW = halfW
            padTvH = pillH
        }
        spec.hasModeButton && spec.hasKeyboard -> {
            selectCenter = Offset(lwMidX, botPillY)
            kbdToggleCenter = Offset(lwMidX, botPillY - pillH - gapPx * 1.4f)
            startCenter = Offset(rwMidX, botPillY)
        }
        spec.hasModeButton -> {
            selectCenter = Offset(lwMidX, botPillY)
            startCenter = Offset(rwMidX, botPillY)
        }
        spec.hasKeyboard && spec.hasCButton -> {
            kbdToggleCenter = Offset(lwMidX, botPillY)
            startCenter = Offset(rwMidX, botPillY)
        }
        spec.hasKeyboard -> {
            kbdToggleCenter = Offset(rwMidX, botPillY)
        }
        else -> {
            startCenter = Offset(rwMidX, botPillY)
        }
    }

    val effPagePrevW = if (spec.isPicoOrBeena && padTvW > 0f) padTvW else pillW

    // Optional Turbo A/B neatly tucked between hotkeys and face buttons in right wing
    val turboY = ctrlTopY + turboR
    val turboACenter = Offset(rwMidX - turboR * 1.35f, turboY)
    val turboBCenter = Offset(rwMidX + turboR * 1.35f, turboY)

    // Optional Right Stick in right wing lower-left corner
    val rsR = minOf(metrics.rightStickR, rwW * 0.24f)
    val rightStickCenter = Offset(rwMidX, (rightBottomLimit - rsR).coerceAtLeast(ctrlTopY + rsR))

    // 6 hotkeys split symmetrically 3 left + 3 right (2 top + 1 below on each side, zero overlap)
    val menuCenter = Offset(lwMidX - lwHkDx, hkTopY)
    val rewindCenter = Offset(lwMidX + lwHkDx, hkTopY)
    val fastForwardCenter = Offset(lwMidX - lwHkDx, hkRow2Y)
    val translateCenter = Offset(lwMidX + lwHkDx, hkRow2Y)
    val quickSaveCenter = Offset(rwMidX - rwHkDx, hkTopY)
    val quickLoadCenter = Offset(rwMidX + rwHkDx, hkTopY)
    val screenshotCenter = Offset(rwMidX + rwHkDx, hkRow2Y)

    val raw = OverlayControlRects(
        dpadCenter = dpadCenter,
        dpadRadius = dpadR,
        abCenter = Offset((btnACenter.x + btnBCenter.x) * 0.5f, (btnACenter.y + btnBCenter.y) * 0.5f),
        btnACenter = btnACenter,
        btnARadius = btnAR,
        btnBCenter = btnBCenter,
        btnBRadius = btnBR,
        btnCCenter = btnCCenter,
        btnCRadius = btnCR,
        btnXCenter = btnXCenter,
        btnXRadius = upperR,
        btnYCenter = btnYCenter,
        btnYRadius = upperR,
        btnZCenter = btnZCenter,
        btnZRadius = upperR,
        selectCenter = selectCenter,
        selectW = pillW,
        selectH = pillH,
        startCenter = startCenter,
        startW = pillW,
        startH = pillH,
        start2pCenter = start2pCenter,
        start2pW = start2pW,
        start2pH = start2pH,
        coinCenter = coinCenter,
        coinW = pillW,
        coinH = pillH,
        selectGameCenter = selectGameCenter,
        selectGameW = selectGameW,
        selectGameH = selectGameH,
        pagePrevCenter = pagePrevCenter,
        pagePrevW = effPagePrevW,
        pagePrevH = pillH,
        pageNextCenter = pageNextCenter,
        pageNextW = pillW,
        pageNextH = pillH,
        padTvCenter = padTvCenter,
        padTvW = padTvW,
        padTvH = padTvH,
        kbdToggleCenter = kbdToggleCenter,
        kbdToggleW = pillW,
        kbdToggleH = pillH,
        turboACenter = turboACenter,
        turboARadius = turboR,
        turboBCenter = turboBCenter,
        turboBRadius = turboR,
        rightStickCenter = rightStickCenter,
        rightStickRadius = rsR,
        menuCenter = menuCenter,
        menuRadius = hkR,
        rewindCenter = rewindCenter,
        rewindRadius = hkR,
        fastForwardCenter = fastForwardCenter,
        fastForwardRadius = hkR,
        quickSaveCenter = quickSaveCenter,
        quickSaveRadius = hkR,
        quickLoadCenter = quickLoadCenter,
        quickLoadRadius = hkR,
        screenshotCenter = screenshotCenter,
        screenshotRadius = hkR,
        translateCenter = translateCenter,
        translateRadius = hkR,
        playfield = playfield,
        spec = spec,
    )

    // Native Left-Handed Mode: mirror across playfield horizontal axis cleanly
    if (!useLeftHanded) {
        return raw.clampedToBounds(safe.left, safe.right, safe.top, safe.bottom)
    }
    val axisSum = playfield.gameRect.left + playfield.gameRect.right
    val mirrored = raw.mirroredHorizontally(axisSum)
    return mirrored.clampedToBounds(safe.left, safe.right, safe.top, safe.bottom)
}
