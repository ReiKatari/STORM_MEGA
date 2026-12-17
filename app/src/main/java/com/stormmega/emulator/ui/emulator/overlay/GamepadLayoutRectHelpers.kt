package com.stormmega.emulator.ui.emulator.overlay

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.stormmega.emulator.model.ConsoleSystem
import com.stormmega.emulator.model.OverlayLayoutPreset
import com.stormmega.emulator.model.SystemOverlayProfile
import com.stormmega.emulator.ui.emulator.skin.BezelCutoutSpec
import com.stormmega.emulator.ui.emulator.skin.MegaSkinId

/**
 * Resolved pixel coordinates & radii for every virtual control on screen.
 * Shared by VirtualGamepadOverlay, GamepadTouchDispatcher, LayoutEditorActivity, and unit tests.
 */
data class OverlayControlRects(
    val dpadCenter: Offset,
    val dpadRadius: Float,
    val abCenter: Offset,
    val btnACenter: Offset,
    val btnARadius: Float,
    val btnBCenter: Offset,
    val btnBRadius: Float,
    val btnCCenter: Offset,
    val btnCRadius: Float,
    val btnXCenter: Offset,
    val btnXRadius: Float,
    val btnYCenter: Offset,
    val btnYRadius: Float,
    val btnZCenter: Offset,
    val btnZRadius: Float,
    val selectCenter: Offset,
    val selectW: Float,
    val selectH: Float,
    val startCenter: Offset,
    val startW: Float,
    val startH: Float,
    val start2pCenter: Offset = Offset.Zero,
    val start2pW: Float = 0f,
    val start2pH: Float = 0f,
    val coinCenter: Offset,
    val coinW: Float,
    val coinH: Float,
    val selectGameCenter: Offset = Offset.Zero,
    val selectGameW: Float = 0f,
    val selectGameH: Float = 0f,
    val pagePrevCenter: Offset,
    val pagePrevW: Float,
    val pagePrevH: Float,
    val pageNextCenter: Offset,
    val pageNextW: Float,
    val pageNextH: Float,
    val padTvCenter: Offset = Offset.Zero,
    val padTvW: Float = 0f,
    val padTvH: Float = 0f,
    val kbdToggleCenter: Offset,
    val kbdToggleW: Float,
    val kbdToggleH: Float,
    val turboACenter: Offset,
    val turboARadius: Float,
    val turboBCenter: Offset,
    val turboBRadius: Float,
    val rightStickCenter: Offset,
    val rightStickRadius: Float,
    val menuCenter: Offset,
    val menuRadius: Float,
    val rewindCenter: Offset,
    val rewindRadius: Float,
    val fastForwardCenter: Offset,
    val fastForwardRadius: Float,
    val quickSaveCenter: Offset,
    val quickSaveRadius: Float,
    val quickLoadCenter: Offset,
    val quickLoadRadius: Float,
    val screenshotCenter: Offset,
    val screenshotRadius: Float,
    val translateCenter: Offset,
    val translateRadius: Float,
    val playfield: PlayfieldLayout,
    val spec: MegaControllerSpec,
)

/**
 * Unified Enlarged Default Control Metrics (scalePercent = 100):
 * - D-Pad / Arcade Lever Radius: minDim * (0.185f landscape / 0.172f portrait), clamped [46dp, 96dp]
 * - Primary Face Button Radius:  minDim * (0.088f landscape / 0.082f portrait), clamped [24dp, 39dp]
 * - Upper Row (X/Y/Z) Radius:    baseBtnR * 0.80f
 * - Pill Width (MODE/COIN/START/PAUSE): minDim * 0.162f, clamped [48dp, 76dp]
 */
internal data class BaseControlMetrics(
    val d: Float,
    val dpadR: Float,
    val btnR: Float,
    val upperBtnR: Float,
    val pillW: Float,
    val pillH: Float,
    val turboR: Float,
    val rightStickR: Float,
    val hotkeyR: Float,
)

internal fun computeBaseControlMetrics(
    width: Float,
    height: Float,
    scaleFactor: Float,
    densityPx: Float,
): BaseControlMetrics {
    val d = PlayfieldLayoutSolver.effectiveDensity(width, height, densityPx)
    val isLandscape = width > height
    val minDim = minOf(width, height)
    fun dp(v: Float): Float = v * d

    val baseDpadR = (minDim * (if (isLandscape) 0.185f else 0.172f)).coerceIn(dp(46f), dp(96f))
    val baseBtnR = (minDim * (if (isLandscape) 0.088f else 0.082f)).coerceIn(dp(24f), dp(39f))
    val basePillW = (minDim * 0.162f).coerceIn(dp(48f), dp(76f))
    val basePillH = (basePillW * 0.40f).coerceIn(dp(22f), dp(32f))

    val dpadR = (baseDpadR * scaleFactor).coerceIn(dp(34f), dp(112f))
    val btnR = (baseBtnR * scaleFactor).coerceIn(dp(18f), dp(48f))
    val upperBtnR = (btnR * 0.80f).coerceIn(dp(15f), dp(38f))
    val pillW = (basePillW * scaleFactor).coerceIn(dp(42f), dp(92f))
    val pillH = (basePillH * scaleFactor).coerceIn(dp(20f), dp(36f))
    val turboR = (btnR * 0.66f).coerceIn(dp(14f), dp(28f))
    val rightStickR = (dpadR * 0.62f).coerceIn(dp(28f), dp(58f))
    val hotkeyR = (dp(17f) * scaleFactor.coerceIn(0.85f, 1.15f)).coerceIn(dp(14f), dp(22f))

    return BaseControlMetrics(
        d = d,
        dpadR = dpadR,
        btnR = btnR,
        upperBtnR = upperBtnR,
        pillW = pillW,
        pillH = pillH,
        turboR = turboR,
        rightStickR = rightStickR,
        hotkeyR = hotkeyR,
    )
}

internal fun OverlayControlRects.mirroredHorizontally(axisSum: Float): OverlayControlRects {
    fun Offset.mx(): Offset = Offset(axisSum - x, y)
    return copy(
        dpadCenter = dpadCenter.mx(),
        abCenter = abCenter.mx(),
        btnACenter = btnACenter.mx(),
        btnBCenter = btnBCenter.mx(),
        btnCCenter = btnCCenter.mx(),
        btnXCenter = btnXCenter.mx(),
        btnYCenter = btnYCenter.mx(),
        btnZCenter = btnZCenter.mx(),
        selectCenter = selectCenter.mx(),
        startCenter = startCenter.mx(),
        start2pCenter = start2pCenter.mx(),
        coinCenter = coinCenter.mx(),
        selectGameCenter = selectGameCenter.mx(),
        pagePrevCenter = pagePrevCenter.mx(),
        pageNextCenter = pageNextCenter.mx(),
        padTvCenter = padTvCenter.mx(),
        kbdToggleCenter = kbdToggleCenter.mx(),
        turboACenter = turboACenter.mx(),
        turboBCenter = turboBCenter.mx(),
        rightStickCenter = rightStickCenter.mx(),
        menuCenter = menuCenter.mx(),
        rewindCenter = rewindCenter.mx(),
        fastForwardCenter = fastForwardCenter.mx(),
        quickSaveCenter = quickSaveCenter.mx(),
        quickLoadCenter = quickLoadCenter.mx(),
        screenshotCenter = screenshotCenter.mx(),
        translateCenter = translateCenter.mx(),
    )
}

internal fun OverlayControlRects.clampedToBounds(
    minX: Float,
    maxX: Float,
    minY: Float,
    maxY: Float,
): OverlayControlRects {
    fun clampPt(p: Offset, rx: Float, ry: Float): Offset {
        val loX = (minX + rx).coerceAtMost((minX + maxX) * 0.5f)
        val hiX = (maxX - rx).coerceAtLeast(loX)
        val loY = (minY + ry).coerceAtMost((minY + maxY) * 0.5f)
        val hiY = (maxY - ry).coerceAtLeast(loY)
        return Offset(p.x.coerceIn(loX, hiX), p.y.coerceIn(loY, hiY))
    }
    return copy(
        dpadCenter = clampPt(dpadCenter, dpadRadius, dpadRadius),
        btnACenter = clampPt(btnACenter, btnARadius, btnARadius),
        btnBCenter = clampPt(btnBCenter, btnBRadius, btnBRadius),
        btnCCenter = clampPt(btnCCenter, btnCRadius, btnCRadius),
        btnXCenter = clampPt(btnXCenter, btnXRadius, btnXRadius),
        btnYCenter = clampPt(btnYCenter, btnYRadius, btnYRadius),
        btnZCenter = clampPt(btnZCenter, btnZRadius, btnZRadius),
        selectCenter = clampPt(selectCenter, selectW * 0.5f, selectH * 0.5f),
        startCenter = clampPt(startCenter, startW * 0.5f, startH * 0.5f),
        start2pCenter = if (start2pW > 0f) clampPt(start2pCenter, start2pW * 0.5f, start2pH * 0.5f) else start2pCenter,
        coinCenter = clampPt(coinCenter, coinW * 0.5f, coinH * 0.5f),
        selectGameCenter = if (selectGameW > 0f) clampPt(selectGameCenter, selectGameW * 0.5f, selectGameH * 0.5f) else selectGameCenter,
        pagePrevCenter = clampPt(pagePrevCenter, pagePrevW * 0.5f, pagePrevH * 0.5f),
        pageNextCenter = clampPt(pageNextCenter, pageNextW * 0.5f, pageNextH * 0.5f),
        padTvCenter = if (padTvW > 0f) clampPt(padTvCenter, padTvW * 0.5f, padTvH * 0.5f) else padTvCenter,
        kbdToggleCenter = clampPt(kbdToggleCenter, kbdToggleW * 0.5f, kbdToggleH * 0.5f),
        turboACenter = clampPt(turboACenter, turboARadius, turboARadius),
        turboBCenter = clampPt(turboBCenter, turboBRadius, turboBRadius),
        rightStickCenter = clampPt(rightStickCenter, rightStickRadius, rightStickRadius),
        menuCenter = clampPt(menuCenter, menuRadius, menuRadius),
        rewindCenter = clampPt(rewindCenter, rewindRadius, rewindRadius),
        fastForwardCenter = clampPt(fastForwardCenter, fastForwardRadius, fastForwardRadius),
        quickSaveCenter = clampPt(quickSaveCenter, quickSaveRadius, quickSaveRadius),
        quickLoadCenter = clampPt(quickLoadCenter, quickLoadRadius, quickLoadRadius),
        screenshotCenter = clampPt(screenshotCenter, screenshotRadius, screenshotRadius),
        translateCenter = clampPt(translateCenter, translateRadius, translateRadius),
    )
}

/**
 * Computes exact non-overlapping overlay geometry for any of the 20 Sega platforms
 * in Portrait or Landscape, supporting scale 70%-140%, 3-btn/6-btn mode, and Left-Handed mirror.
 */
fun computeOverlayControlRects(
    width: Float,
    height: Float,
    system: ConsoleSystem,
    profile: SystemOverlayProfile,
    safeLeftPx: Float = 0f,
    safeTopPx: Float = 0f,
    safeRightPx: Float = 0f,
    safeBottomPx: Float = 0f,
    densityPx: Float = 2.75f,
    sixButtonPad: Boolean = profile.showSixButtons,
    skinId: MegaSkinId = MegaSkinId.NONE,
    aspectMode: Int = 0,
    bezelCutout: BezelCutoutSpec? = null,
    useLeftHanded: Boolean = profile.useLeftHandedMode || profile.swapDpadAndStick,
): OverlayControlRects {
    val isLandscape = width > height
    val spec = MegaControllerSpec.forSystem(system, sixButtonPad = sixButtonPad)
    val screenCfg = if (isLandscape) profile.landscapeScreen else profile.portraitScreen
    val playfield = PlayfieldLayoutSolver.solve(
        containerW = width.toInt().coerceAtLeast(64),
        containerH = height.toInt().coerceAtLeast(64),
        system = system,
        skinId = skinId,
        aspectMode = aspectMode,
        customScreen = screenCfg,
        safeLeftPx = safeLeftPx,
        safeTopPx = safeTopPx,
        safeRightPx = safeRightPx,
        safeBottomPx = safeBottomPx,
        densityPx = densityPx,
        bezelCutout = bezelCutout,
    )

    val preset = OverlayLayoutPreset.fromKey(profile.layoutPreset)
    val scaleFactor = (profile.scalePercent.coerceIn(70, 140) / 100f)
    val metrics = computeBaseControlMetrics(width, height, scaleFactor, densityPx)

    if (preset == OverlayLayoutPreset.CUSTOM) {
        return computeCustomControlRects(
            width = width,
            height = height,
            profile = profile,
            playfield = playfield,
            spec = spec,
            metrics = metrics,
            useLeftHanded = useLeftHanded,
        )
    }

    return if (isLandscape) {
        computeLandscapeOverlayRects(
            width = width,
            height = height,
            profile = profile,
            playfield = playfield,
            spec = spec,
            metrics = metrics,
            useLeftHanded = useLeftHanded,
        )
    } else {
        computePortraitOverlayRects(
            width = width,
            height = height,
            profile = profile,
            playfield = playfield,
            spec = spec,
            metrics = metrics,
            useLeftHanded = useLeftHanded,
        )
    }
}

/**
 * Helper returning all active visual bounding rects for overlap testing and Layout Editor hit-testing.
 */
fun collectActiveControlBoxes(
    rects: OverlayControlRects,
    includeHotkeys: Boolean = true,
    includeTurbo: Boolean = false,
): List<Pair<String, Rect>> {
    fun circle(c: Offset, r: Float): Rect = Rect(c.x - r, c.y - r, c.x + r, c.y + r)
    fun pill(c: Offset, w: Float, h: Float): Rect = Rect(c.x - w * 0.5f, c.y - h * 0.5f, c.x + w * 0.5f, c.y + h * 0.5f)

    val spec = rects.spec
    val out = ArrayList<Pair<String, Rect>>(18)
    out += "DPAD" to circle(rects.dpadCenter, rects.dpadRadius)
    out += "A" to circle(rects.btnACenter, rects.btnARadius)
    out += "B" to circle(rects.btnBCenter, rects.btnBRadius)

    if (spec.hasCButton) {
        out += "C" to circle(rects.btnCCenter, rects.btnCRadius)
    }
    if (spec.hasXyzButtons) {
        out += "X" to circle(rects.btnXCenter, rects.btnXRadius)
        out += "Y" to circle(rects.btnYCenter, rects.btnYRadius)
        out += "Z" to circle(rects.btnZCenter, rects.btnZRadius)
    }
    if (spec.isArcade) {
        out += "COIN" to pill(rects.coinCenter, rects.coinW, rects.coinH)
        out += "START" to pill(rects.startCenter, rects.startW, rects.startH)
        if (spec.has2pStartButton && rects.start2pW > 0f) {
            out += "START_2P" to pill(rects.start2pCenter, rects.start2pW, rects.start2pH)
        }
        if (spec.hasSelectGameButton && rects.selectGameW > 0f) {
            out += "SELECT_GAME" to pill(rects.selectGameCenter, rects.selectGameW, rects.selectGameH)
        }
    } else if (spec.isPicoOrBeena) {
        out += "PG-" to pill(rects.pagePrevCenter, rects.pagePrevW, rects.pagePrevH)
        out += "PG+" to pill(rects.pageNextCenter, rects.pageNextW, rects.pageNextH)
        if (rects.padTvW > 0f) {
            out += "PAD_TV" to pill(rects.padTvCenter, rects.padTvW, rects.padTvH)
        }
    } else {
        if (spec.hasModeButton) {
            out += "MODE" to pill(rects.selectCenter, rects.selectW, rects.selectH)
        }
        if (spec.hasPauseButton || spec.hasBlueStartButton || spec.hasCButton) {
            out += "START" to pill(rects.startCenter, rects.startW, rects.startH)
        }
        if (spec.hasKeyboard) {
            out += "KEYB" to pill(rects.kbdToggleCenter, rects.kbdToggleW, rects.kbdToggleH)
        }
    }
    if (includeTurbo) {
        out += "TA" to circle(rects.turboACenter, rects.turboARadius)
        out += "TB" to circle(rects.turboBCenter, rects.turboBRadius)
    }
    if (includeHotkeys) {
        out += "MENU" to circle(rects.menuCenter, rects.menuRadius)
        out += "RW" to circle(rects.rewindCenter, rects.rewindRadius)
        out += "FF" to circle(rects.fastForwardCenter, rects.fastForwardRadius)
        out += "QS" to circle(rects.quickSaveCenter, rects.quickSaveRadius)
        out += "QL" to circle(rects.quickLoadCenter, rects.quickLoadRadius)
        out += "SS" to circle(rects.screenshotCenter, rects.screenshotRadius)
    }
    return out
}
