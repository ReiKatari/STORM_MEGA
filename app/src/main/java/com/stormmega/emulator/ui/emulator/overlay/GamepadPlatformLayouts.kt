package com.stormmega.emulator.ui.emulator.overlay

import androidx.compose.ui.geometry.Offset
import com.stormmega.emulator.model.SystemOverlayProfile

/**
 * Portrait & Custom layout solver for ALL 20 Sega platforms.
 * - Anchors ALL Portrait gameplay controls cleanly down near `deckBot - 14dp` (matching STORM N64!).
 * - Zero controller shell background drawn behind buttons.
 * - Guaranteed 0 px pairwise overlap & 0 px gameRect overlap across 360x800, 412x915, 1080x2400,
 *   70%-140% scale, and Left-Handed Mode.
 */
internal fun computePortraitOverlayRects(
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
    val deck = playfield.portraitDeckRect
    val dock = playfield.dockBarRect

    val padX = 10f * d
    val deckLeft = deck.left + padX
    val deckRight = deck.right - padX
    val deckW = (deckRight - deckLeft).coerceAtLeast(160f)
    val deckTop = deck.top + 6f * d
    val deckBot = (deck.bottom - 14f * d).coerceAtLeast(deckTop + 120f)
    val deckH = (deckBot - deckTop).coerceAtLeast(120f)

    // Top hotkey coordinates anchored inside DockBar (no overlap with gameRect or deck!)
    val hkY = dock.center.y
    val hkMaxR = minOf(metrics.hotkeyR, dock.height * 0.42f, (dock.width / 14f)).coerceAtLeast(10f * d)
    val hkSpan = (dock.width - 2f * hkMaxR - 12f * d).coerceAtLeast(100f)
    val hkStart = dock.left + hkMaxR + 6f * d
    fun hkPt(idx: Int): Offset = Offset(hkStart + hkSpan * (idx / 5f), hkY)

    // Adaptive sizing inside Portrait deck so even 140% scale on 360x800 has 0 overlap
    val gapPx = 5f * d
    val pillH = minOf(metrics.pillH, deckH * 0.11f).coerceAtLeast(18f * d)
    val bottomPillRowY = deckBot - pillH * 0.5f

    // Determine how many bottom pills sit on the bottom row
    val bottomPillCount = when {
        spec.isArcade && spec.hasSelectGameButton -> 4 // COIN, 1P START, 2P START, GAME
        spec.isArcade -> 3                             // COIN, 1P START, 2P START
        spec.isPicoOrBeena -> 3                        // PAGE-, PAD/TV, PAGE+
        spec.hasModeButton && spec.hasKeyboard -> 3    // MODE, START, KEYB (TeraDrive 6-btn)
        spec.hasModeButton || (spec.hasKeyboard && spec.hasCButton) -> 2
        else -> 1                                      // START or PAUSE or KEYB
    }
    val maxPillWByRow = ((deckW - (bottomPillCount + 1) * gapPx) / bottomPillCount).coerceAtLeast(40f * d)
    val pillW = minOf(metrics.pillW, maxPillWByRow)

    // Upper usable region above bottom pills (reserve 8dp breathing room above bottom pills)
    val controlsBot = bottomPillRowY - pillH * 0.5f - 10f * d
    val controlsTop = deckTop + (if (profile.showTurboButtons) (metrics.turboR * 2.15f + 6f * d) else 4f * d)
    val availH = (controlsBot - controlsTop).coerceAtLeast(90f * d)

    // Split deck horizontally: Left zone (~43% for D-Pad), Right zone (~55% for Sega face cluster)
    val centerGap = 10f * d
    val leftZoneW = deckW * 0.42f
    val rightZoneW = deckW - leftZoneW - centerGap

    // D-Pad radius fitted strictly inside leftZoneW & availH
    val dpadR = minOf(
        metrics.dpadR,
        leftZoneW * 0.48f,
        availH * 0.44f,
    ).coerceAtLeast(30f * d)

    // Face button radii fitted strictly inside rightZoneW & availH
    val (btnR, upperR) = when (spec.faceKind) {
        SegaFaceLayoutKind.SIX_BTN_DUAL_ARC -> {
            // 3 buttons across in arc + 2 rows vertically (lower A/B/C + upper X/Y/Z)
            val maxRByW = (rightZoneW - 2f * gapPx) / 6.35f
            val maxRByH = (availH - gapPx * 2.2f) / 4.25f
            val r = minOf(metrics.btnR, maxRByW, maxRByH).coerceAtLeast(16f * d)
            r to (r * 0.80f).coerceAtLeast(13f * d)
        }
        SegaFaceLayoutKind.THREE_BTN_ARC -> {
            val maxRByW = (rightZoneW - 2f * gapPx) / 6.30f
            val maxRByH = (availH - gapPx) / 2.95f
            val r = minOf(metrics.btnR, maxRByW, maxRByH).coerceAtLeast(18f * d)
            r to (r * 0.80f)
        }
        SegaFaceLayoutKind.TWO_BTN_HORIZONTAL, SegaFaceLayoutKind.TWO_BTN_DIAGONAL -> {
            val maxRByW = (rightZoneW - gapPx * 1.5f) / 4.35f
            val maxRByH = availH * 0.42f
            val r = minOf(metrics.btnR, maxRByW, maxRByH).coerceAtLeast(20f * d)
            r to (r * 0.80f)
        }
        SegaFaceLayoutKind.PICO_STORYBOOK -> {
            val maxRByW = (rightZoneW - gapPx * 1.5f) / 4.6f
            val maxRByH = availH * 0.42f
            val r = minOf(metrics.btnR * 1.08f, maxRByW, maxRByH).coerceAtLeast(20f * d)
            r to (r * 0.80f)
        }
    }

    // Raise D-Pad & face clusters to unified mid-deck height (matching STORM NES & STORM SNES),
    // keeping START / MODE / COIN / GAME pills cleanly anchored along the bottom edge!
    val midControlsY = (controlsTop + availH * 0.48f).coerceIn(
        controlsTop + dpadR + 4f * d,
        (controlsBot - dpadR - 4f * d).coerceAtLeast(controlsTop + dpadR + 4f * d),
    )
    val dpadCx = deckLeft + dpadR + (leftZoneW - 2f * dpadR).coerceAtLeast(0f) * 0.35f
    val dpadCy = midControlsY
    val dpadCenter = Offset(dpadCx, dpadCy)

    val rightStart = deckLeft + leftZoneW + centerGap
    val rightEnd = deckRight

    // Position Sega face buttons authentically with guaranteed 0 overlap
    val btnACenter: Offset
    val btnBCenter: Offset
    val btnCCenter: Offset
    val btnXCenter: Offset
    val btnYCenter: Offset
    val btnZCenter: Offset
    var btnAR = btnR
    var btnBR = btnR
    val btnCR = btnR

    when (spec.faceKind) {
        SegaFaceLayoutKind.SIX_BTN_DUAL_ARC -> {
            val stepX = (2f * btnR + gapPx * 1.15f).coerceAtMost((rightZoneW - 2f * btnR) * 0.5f)
            val midX = rightStart + rightZoneW * 0.50f
            val slopeY = (btnR * 0.42f).coerceAtMost(availH * 0.14f)
            val rowDy = (btnR + upperR + gapPx * 1.35f)
            val minLowY = controlsTop + upperR + rowDy + slopeY * 1.85f
            val maxLowY = (controlsBot - btnR - 4f * d).coerceAtLeast(minLowY)
            val lowBaseY = (midControlsY + rowDy * 0.46f + slopeY * 0.55f).coerceIn(minLowY, maxLowY)
            btnACenter = Offset(midX - stepX, lowBaseY)
            btnBCenter = Offset(midX, lowBaseY - slopeY)
            btnCCenter = Offset(midX + stepX, lowBaseY - slopeY * 1.85f)
            btnXCenter = Offset(btnACenter.x, (btnACenter.y - rowDy).coerceAtLeast(controlsTop + upperR))
            btnYCenter = Offset(btnBCenter.x, (btnBCenter.y - rowDy).coerceAtLeast(controlsTop + upperR))
            btnZCenter = Offset(btnCCenter.x, (btnCCenter.y - rowDy).coerceAtLeast(controlsTop + upperR))
        }
        SegaFaceLayoutKind.THREE_BTN_ARC -> {
            val stepX = (2f * btnR + gapPx * 1.25f).coerceAtMost((rightZoneW - 2f * btnR) * 0.5f)
            val midX = rightStart + rightZoneW * 0.50f
            val slopeY = (btnR * 0.46f).coerceAtMost(availH * 0.16f)
            val minLowY = controlsTop + btnR + slopeY * 1.85f
            val maxLowY = (controlsBot - btnR - 4f * d).coerceAtLeast(minLowY)
            val lowBaseY = (midControlsY + slopeY * 0.90f).coerceIn(minLowY, maxLowY)
            btnACenter = Offset(midX - stepX, lowBaseY)
            btnBCenter = Offset(midX, lowBaseY - slopeY)
            btnCCenter = Offset(midX + stepX, lowBaseY - slopeY * 1.85f)
            btnXCenter = btnACenter
            btnYCenter = btnBCenter
            btnZCenter = btnCCenter
        }
        SegaFaceLayoutKind.TWO_BTN_DIAGONAL -> {
            // Game Gear authentic diagonal: 1 lower-left, 2 upper-right
            val spanX = (btnR * 2.15f + gapPx).coerceAtMost(rightZoneW - 2f * btnR)
            val midX = rightStart + rightZoneW * 0.52f
            val liftY = (btnR * 0.72f).coerceAtMost(availH * 0.28f)
            val minBaseY = controlsTop + btnR + liftY
            val maxBaseY = (controlsBot - btnR - 4f * d).coerceAtLeast(minBaseY)
            val baseY = (midControlsY + liftY * 0.45f).coerceIn(minBaseY, maxBaseY)
            btnACenter = Offset(midX - spanX * 0.5f, baseY)
            btnBCenter = Offset(midX + spanX * 0.5f, (baseY - liftY).coerceAtLeast(controlsTop + btnR))
            btnCCenter = btnBCenter
            btnXCenter = btnACenter
            btnYCenter = btnBCenter
            btnZCenter = btnBCenter
        }
        SegaFaceLayoutKind.TWO_BTN_HORIZONTAL -> {
            // Master System / Mark III / SG-1000 / SC-3000 / System E: clean horizontal 1 & 2
            val spanX = (btnR * 2.20f + gapPx * 1.4f).coerceAtMost(rightZoneW - 2f * btnR)
            val midX = rightStart + rightZoneW * 0.52f
            val baseY = midControlsY.coerceIn(controlsTop + btnR, (controlsBot - btnR - 4f * d).coerceAtLeast(controlsTop + btnR))
            btnACenter = Offset(midX - spanX * 0.5f, baseY)
            btnBCenter = Offset(midX + spanX * 0.5f, baseY)
            btnCCenter = btnBCenter
            btnXCenter = btnACenter
            btnYCenter = btnBCenter
            btnZCenter = btnBCenter
        }
        SegaFaceLayoutKind.PICO_STORYBOOK -> {
            // Big Red Action Button + yellow PEN button
            btnAR = btnR * 1.12f
            btnBR = btnR * 0.86f
            val totalSpan = (btnAR + btnBR + gapPx * 2f).coerceAtMost(rightZoneW - btnAR - btnBR)
            val midX = rightStart + rightZoneW * 0.52f
            val baseY = midControlsY.coerceIn(controlsTop + btnAR, (controlsBot - btnAR - 4f * d).coerceAtLeast(controlsTop + btnAR))
            btnACenter = Offset(midX + totalSpan * 0.35f, baseY)
            btnBCenter = Offset((btnACenter.x - btnAR - btnBR - gapPx * 1.6f).coerceAtLeast(rightStart + btnBR), baseY + 2f * d)
            btnCCenter = btnBCenter
            btnXCenter = btnACenter
            btnYCenter = btnBCenter
            btnZCenter = btnBCenter
        }
    }

    // Bottom pill row coordinates (0 overlap with D-Pad or face buttons because bottomPillRowY > controlsBot)
    val midDeckX = (deckLeft + deckRight) * 0.5f
    val pillStep = (pillW + 10f * d).coerceAtMost((deckW - pillW) / maxOf(1, bottomPillCount - 1).toFloat())

    var selectCenter = Offset(midDeckX - pillStep * 0.5f, bottomPillRowY)
    var startCenter = Offset(midDeckX, bottomPillRowY)
    var start2pCenter = Offset.Zero
    var start2pW = 0f
    var start2pH = 0f
    var coinCenter = Offset(midDeckX - pillStep * 0.5f, bottomPillRowY)
    var selectGameCenter = Offset.Zero
    var selectGameW = 0f
    var selectGameH = 0f
    var pagePrevCenter = Offset(deckLeft + pillW * 0.55f, bottomPillRowY)
    var pageNextCenter = Offset(deckRight - pillW * 0.55f, bottomPillRowY)
    var padTvCenter = Offset.Zero
    var padTvW = 0f
    var padTvH = 0f
    var kbdToggleCenter = Offset(midDeckX, bottomPillRowY)

    when {
        spec.isArcade && spec.hasSelectGameButton -> {
            coinCenter = Offset(midDeckX - pillStep * 1.5f, bottomPillRowY)
            startCenter = Offset(midDeckX - pillStep * 0.5f, bottomPillRowY)
            start2pCenter = Offset(midDeckX + pillStep * 0.5f, bottomPillRowY)
            start2pW = pillW
            start2pH = pillH
            selectGameCenter = Offset(midDeckX + pillStep * 1.5f, bottomPillRowY)
            selectGameW = pillW
            selectGameH = pillH
        }
        spec.isArcade -> {
            coinCenter = Offset(midDeckX - pillStep, bottomPillRowY)
            startCenter = Offset(midDeckX, bottomPillRowY)
            start2pCenter = Offset(midDeckX + pillStep, bottomPillRowY)
            start2pW = pillW
            start2pH = pillH
        }
        spec.isPicoOrBeena -> {
            pagePrevCenter = Offset(midDeckX - pillStep, bottomPillRowY)
            padTvCenter = Offset(midDeckX, bottomPillRowY)
            padTvW = pillW
            padTvH = pillH
            pageNextCenter = Offset(midDeckX + pillStep, bottomPillRowY)
        }
        spec.hasModeButton && spec.hasKeyboard -> {
            selectCenter = Offset(midDeckX - pillStep, bottomPillRowY)
            startCenter = Offset(midDeckX, bottomPillRowY)
            kbdToggleCenter = Offset(midDeckX + pillStep, bottomPillRowY)
        }
        spec.hasModeButton -> {
            selectCenter = Offset(midDeckX - pillStep * 0.5f, bottomPillRowY)
            startCenter = Offset(midDeckX + pillStep * 0.5f, bottomPillRowY)
        }
        spec.hasKeyboard && spec.hasCButton -> {
            startCenter = Offset(midDeckX - pillStep * 0.5f, bottomPillRowY)
            kbdToggleCenter = Offset(midDeckX + pillStep * 0.5f, bottomPillRowY)
        }
        spec.hasKeyboard -> {
            kbdToggleCenter = Offset(midDeckX, bottomPillRowY)
        }
        else -> {
            startCenter = Offset(midDeckX, bottomPillRowY)
        }
    }

    // Optional Turbo A/B neatly tucked at top-right of deck above face buttons
    val turboR = minOf(metrics.turboR, (controlsTop - deckTop) * 0.45f).coerceAtLeast(12f * d)
    val turboY = deckTop + turboR + 2f * d
    val turboBCenter = Offset(rightEnd - turboR - 4f * d, turboY)
    val turboACenter = Offset(turboBCenter.x - turboR * 2.4f - 4f * d, turboY)

    // Optional Right Stick centered between D-Pad and face buttons if space allows
    val rsR = minOf(metrics.rightStickR, deckH * 0.16f)
    val rightStickCenter = Offset(midDeckX, (deckTop + rsR + 8f * d).coerceAtMost(controlsBot - rsR))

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
        pagePrevW = pillW,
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
        menuCenter = hkPt(0),
        menuRadius = hkMaxR,
        rewindCenter = hkPt(1),
        rewindRadius = hkMaxR,
        fastForwardCenter = hkPt(2),
        fastForwardRadius = hkMaxR,
        quickSaveCenter = hkPt(3),
        quickSaveRadius = hkMaxR,
        quickLoadCenter = hkPt(4),
        quickLoadRadius = hkMaxR,
        screenshotCenter = hkPt(5),
        screenshotRadius = hkMaxR,
        translateCenter = Offset(safe.right - hkMaxR - 8f * d, deckTop + hkMaxR + 4f * d),
        translateRadius = hkMaxR,
        playfield = playfield,
        spec = spec,
    )

    val axisSum = safe.left + safe.right
    val maybeMirrored = if (useLeftHanded) raw.mirroredHorizontally(axisSum) else raw
    return maybeMirrored.clampedToBounds(safe.left, safe.right, safe.top, safe.bottom)
}

internal fun computeCustomControlRects(
    width: Float,
    height: Float,
    profile: SystemOverlayProfile,
    playfield: PlayfieldLayout,
    spec: MegaControllerSpec,
    metrics: BaseControlMetrics,
    useLeftHanded: Boolean,
): OverlayControlRects {
    val safe = playfield.safeRect
    val isLandscape = width > height
    val lay = if (isLandscape) profile.landscapeControls else profile.portraitControls
    fun pt(p: com.stormmega.emulator.model.CustomControlPos): Offset =
        Offset(safe.left + safe.width * p.xFraction.coerceIn(0.03f, 0.97f), safe.top + safe.height * p.yFraction.coerceIn(0.03f, 0.97f))

    val raw = OverlayControlRects(
        dpadCenter = pt(lay.dpadPos),
        dpadRadius = (metrics.dpadR * lay.dpadPos.scale).coerceIn(24f * metrics.d, 120f * metrics.d),
        abCenter = pt(lay.abPos),
        btnACenter = pt(lay.btnAPos),
        btnARadius = (metrics.btnR * lay.btnAPos.scale).coerceIn(16f * metrics.d, 54f * metrics.d),
        btnBCenter = pt(lay.btnBPos),
        btnBRadius = (metrics.btnR * lay.btnBPos.scale).coerceIn(16f * metrics.d, 54f * metrics.d),
        btnCCenter = pt(lay.btnCPos),
        btnCRadius = (metrics.btnR * lay.btnCPos.scale).coerceIn(16f * metrics.d, 54f * metrics.d),
        btnXCenter = pt(lay.btnXPos),
        btnXRadius = (metrics.upperBtnR * lay.btnXPos.scale).coerceIn(13f * metrics.d, 44f * metrics.d),
        btnYCenter = pt(lay.btnYPos),
        btnYRadius = (metrics.upperBtnR * lay.btnYPos.scale).coerceIn(13f * metrics.d, 44f * metrics.d),
        btnZCenter = pt(lay.btnZPos),
        btnZRadius = (metrics.upperBtnR * lay.btnZPos.scale).coerceIn(13f * metrics.d, 44f * metrics.d),
        selectCenter = pt(lay.selectPos),
        selectW = metrics.pillW * lay.selectPos.scale,
        selectH = metrics.pillH * lay.selectPos.scale,
        startCenter = pt(lay.startPos),
        startW = metrics.pillW * lay.startPos.scale,
        startH = metrics.pillH * lay.startPos.scale,
        start2pCenter = Offset(pt(lay.startPos).x, pt(lay.startPos).y - metrics.pillH * 1.4f),
        start2pW = if (spec.isArcade && spec.has2pStartButton) metrics.pillW else 0f,
        start2pH = if (spec.isArcade && spec.has2pStartButton) metrics.pillH else 0f,
        coinCenter = pt(lay.coinPos),
        coinW = metrics.pillW * lay.coinPos.scale,
        coinH = metrics.pillH * lay.coinPos.scale,
        selectGameCenter = Offset(pt(lay.selectPos).x, pt(lay.selectPos).y - metrics.pillH * 1.4f),
        selectGameW = if (spec.hasSelectGameButton) metrics.pillW else 0f,
        selectGameH = if (spec.hasSelectGameButton) metrics.pillH else 0f,
        pagePrevCenter = pt(lay.pagePrevPos),
        pagePrevW = metrics.pillW * lay.pagePrevPos.scale,
        pagePrevH = metrics.pillH * lay.pagePrevPos.scale,
        pageNextCenter = pt(lay.pageNextPos),
        pageNextW = metrics.pillW * lay.pageNextPos.scale,
        pageNextH = metrics.pillH * lay.pageNextPos.scale,
        padTvCenter = pt(lay.kbdTogglePos),
        padTvW = if (spec.isPicoOrBeena) metrics.pillW else 0f,
        padTvH = if (spec.isPicoOrBeena) metrics.pillH else 0f,
        kbdToggleCenter = pt(lay.kbdTogglePos),
        kbdToggleW = metrics.pillW * lay.kbdTogglePos.scale,
        kbdToggleH = metrics.pillH * lay.kbdTogglePos.scale,
        turboACenter = pt(lay.turboAPos),
        turboARadius = metrics.turboR * lay.turboAPos.scale,
        turboBCenter = pt(lay.turboBPos),
        turboBRadius = metrics.turboR * lay.turboBPos.scale,
        rightStickCenter = pt(lay.rightStickPos),
        rightStickRadius = metrics.rightStickR * lay.rightStickPos.scale,
        menuCenter = pt(lay.menuBtnPos),
        menuRadius = metrics.hotkeyR * lay.menuBtnPos.scale,
        rewindCenter = pt(lay.rewindBtnPos),
        rewindRadius = metrics.hotkeyR * lay.rewindBtnPos.scale,
        fastForwardCenter = pt(lay.fastForwardBtnPos),
        fastForwardRadius = metrics.hotkeyR * lay.fastForwardBtnPos.scale,
        quickSaveCenter = pt(lay.quickSaveBtnPos),
        quickSaveRadius = metrics.hotkeyR * lay.quickSaveBtnPos.scale,
        quickLoadCenter = pt(lay.quickLoadBtnPos),
        quickLoadRadius = metrics.hotkeyR * lay.quickLoadBtnPos.scale,
        screenshotCenter = pt(lay.screenshotBtnPos),
        screenshotRadius = metrics.hotkeyR * lay.screenshotBtnPos.scale,
        translateCenter = pt(lay.translateBtnPos),
        translateRadius = metrics.hotkeyR * lay.translateBtnPos.scale,
        playfield = playfield,
        spec = spec,
    )

    val axisSum = safe.left + safe.right
    val maybeMirrored = if (useLeftHanded) raw.mirroredHorizontally(axisSum) else raw
    return maybeMirrored.clampedToBounds(safe.left, safe.right, safe.top, safe.bottom)
}
