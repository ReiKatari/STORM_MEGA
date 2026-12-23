package com.stormmega.emulator.ui.emulator.overlay

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Translate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.stormmega.emulator.model.ConsoleSystem
import com.stormmega.emulator.model.OverlayLayoutPreset
import com.stormmega.emulator.model.SystemOverlayProfile
import com.stormmega.emulator.ui.emulator.skin.BezelCutoutSpec
import com.stormmega.emulator.ui.emulator.skin.MegaSkinId
import com.stormmega.emulator.ui.emulator.skin.Skin3DRepository
import com.stormmega.emulator.ui.emulator.skin.Skin3DTouchAlignmentMapper
import ru.stormgames.mega.NativeCore
import kotlin.math.roundToInt

/**
 * Full 20-platform authentic Sega Virtual Gamepad Overlay:
 * - Zero controller shell background behind buttons.
 * - Portrait bottom-anchored enlarged controls & Landscape spacious ergonomic wings.
 * - Hotkey-only DockBar & 2x2 Landscape Wings with smooth dynamic glow + Fast-Forward Radial Pie Wheel.
 * - Dedicated SC-3000 & TeraDrive bottom-deck Virtual Keyboard (0 screen overlap).
 * - Dedicated Pico & Beena 4-Color Arrows + Big Red Action + PEN + P1..P6 + PAD/TV toggle.
 * - 5 Sega Arcade systems with 8-Way Ball-Top Arcade Lever + COIN + 1P START (+ SELECT GAME).
 */
@Composable
fun VirtualGamepadOverlay(
    system: ConsoleSystem,
    profile: SystemOverlayProfile,
    sixButtonPad: Boolean,
    skinId: MegaSkinId = MegaSkinId.NONE,
    aspectMode: Int = 0,
    bezelCutout: BezelCutoutSpec? = null,
    safeLeftPx: Float = 0f,
    safeTopPx: Float = 0f,
    safeRightPx: Float = 0f,
    safeBottomPx: Float = 0f,
    fastForwardActive: Boolean = false,
    fastForwardSpeed: Float = 2.0f,
    rewindActive: Boolean = false,
    rewindSpeed: Float = 1.0f,
    showOnlyHotkeys: Boolean = false,
    onTouchMaskChanged: (keyMask: Int, turboMask: Int) -> Unit,
    onP2AuxMaskChanged: (Int) -> Unit = {},
    onPicoPenChanged: (normX: Float, normY: Float, pressed: Boolean, onPad: Boolean) -> Unit = { _, _, _, _ -> },
    onPicoPageDelta: (Int) -> Unit = {},
    onKeyboardKeyEvent: (scancode: Int, pressed: Boolean) -> Unit = { _, _ -> },
    onMenuClick: () -> Unit,
    onRewindHoldChanged: (Boolean) -> Unit,
    onSelectRewindSpeed: (Float) -> Unit = {},
    onFastForwardClick: () -> Unit,
    onFastForwardHoldChanged: (Boolean) -> Unit = {},
    onSelectFastForwardSpeed: (Float) -> Unit = {},
    onQuickSave: () -> Unit,
    onQuickLoad: () -> Unit,
    onScreenshot: () -> Unit,
    onCycleLeftControlMode: () -> Unit = {},
    onRightStickHotkey: (Int) -> Unit = {},
    onTranslateClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val baseStyle = remember(profile.buttonStyle, system) { ButtonThemeManager.resolve(profile.buttonStyle, system) }
    val style = remember(baseStyle, profile.customAccentColorHex) {
        OverlayCustomizationKit.applyAccentOverride(baseStyle, profile.customAccentColorHex)
    }
    val alpha = (profile.opacityPercent.coerceIn(20, 100) / 100f)
    val useLeftHanded = profile.useLeftHandedMode || profile.swapDpadAndStick
    val radialState = remember { StormFastForwardRadialState() }
    val rewindRadialState = remember { StormRewindRadialState() }
    val wheelRadiusPx = with(density) { STORM_FF_WHEEL_RADIUS_DP.toPx() }
    val rwWheelRadiusPx = with(density) { STORM_RW_WHEEL_RADIUS_DP.toPx() }

    var keyboardVisible by remember(system) { mutableStateOf(false) }
    var picoOnPad by remember(system) { mutableStateOf(true) }
    var picoCurrentPage by remember(system) { mutableIntStateOf(0) }
    var touchSnap by remember { mutableStateOf(VirtualTouchSnapshot()) }

    fun hapticTick() {
        if (profile.hapticsEnabled) {
            runCatching { view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val fullW = constraints.maxWidth.coerceAtLeast(64).toFloat()
        val fullH = constraints.maxHeight.coerceAtLeast(64).toFloat()

        val rawRects = remember(
            fullW, fullH, system, profile, sixButtonPad, skinId, aspectMode, bezelCutout,
            safeLeftPx, safeTopPx, safeRightPx, safeBottomPx, density.density, useLeftHanded,
        ) {
            computeOverlayControlRects(
                width = fullW,
                height = fullH,
                system = system,
                profile = profile,
                safeLeftPx = safeLeftPx,
                safeTopPx = safeTopPx,
                safeRightPx = safeRightPx,
                safeBottomPx = safeBottomPx,
                densityPx = density.density,
                sixButtonPad = sixButtonPad,
                skinId = skinId,
                aspectMode = aspectMode,
                bezelCutout = bezelCutout,
                useLeftHanded = useLeftHanded,
            )
        }
        val rects = remember(
            rawRects, context, skinId, system, profile.layoutPreset,
            fullW, fullH, safeLeftPx, safeTopPx, safeRightPx, safeBottomPx, useLeftHanded,
        ) {
            alignMegaRectsWithSkin3D(
                context = context,
                rects = rawRects,
                system = system,
                skinId = skinId,
                layoutPreset = profile.layoutPreset,
                containerW = fullW,
                containerH = fullH,
                safeLeftPx = safeLeftPx,
                safeTopPx = safeTopPx,
                safeRightPx = safeRightPx,
                safeBottomPx = safeBottomPx,
                useLeftHanded = useLeftHanded,
            )
        }

        val curRects by rememberUpdatedState(rects)
        val curProfile by rememberUpdatedState(profile)
        val curLeftHanded by rememberUpdatedState(useLeftHanded)
        val curPicoOnPad by rememberUpdatedState(picoOnPad)
        val spec = rects.spec
        val leftMode = profile.effectiveLeftControlMode(system)

        // Multi-touch controller canvas (disabled while virtual keyboard covers lower deck)
        if (!showOnlyHotkeys && !keyboardVisible) {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(system, sixButtonPad) {
                        runGamepadTouchLoop(
                            rectsProvider = { curRects },
                            profileProvider = { curProfile },
                            useLeftHandedProvider = { curLeftHanded },
                            picoOnPadProvider = { curPicoOnPad },
                            onSnapshotChanged = { touchSnap = it },
                            onMaskChanged = onTouchMaskChanged,
                            onP2AuxMaskChanged = onP2AuxMaskChanged,
                            onPicoPenChanged = onPicoPenChanged,
                            onPicoPageDelta = { delta ->
                                picoCurrentPage = (picoCurrentPage + delta).coerceIn(0, 5)
                                onPicoPageDelta(delta)
                            },
                            onTogglePicoPadTv = { picoOnPad = !picoOnPad },
                            onToggleKeyboard = { keyboardVisible = !keyboardVisible },
                            onRightStickHotkey = onRightStickHotkey,
                            onHapticTick = ::hapticTick,
                        )
                    },
            ) {
                // 1. Left Control: 3D Sculpted/Classic/Disc D-Pad, Virtual Stick/Arcade Ball-Top, or Floating Stick
                if (profile.showDpad) {
                    when {
                        spec.isPicoOrBeena -> {
                            Modern3DDpad(
                                center = rects.dpadCenter,
                                radiusPx = rects.dpadRadius,
                                pressedMask = touchSnap.pressedMask,
                                style = style,
                                alpha = alpha,
                                dpadStyleKey = profile.effectiveDpadStyle(),
                                leftControlStyle = SegaLeftControlStyle.PICO_COLOR_ARROWS,
                            )
                        }
                        leftMode == 2 -> {
                            FloatingInvisibleAnalogStick(
                                origin = touchSnap.floatingOrigin,
                                knobOffset = touchSnap.stickKnobOffset,
                                radiusPx = rects.dpadRadius,
                                style = style,
                                alpha = alpha,
                            )
                        }
                        leftMode == 1 || spec.isArcade -> {
                            ModernAnalogStick(
                                center = rects.dpadCenter,
                                radiusPx = rects.dpadRadius,
                                knobOffset = touchSnap.stickKnobOffset,
                                active = touchSnap.stickActive,
                                style = style,
                                alpha = alpha,
                                stickStyleKey = profile.stickStyle,
                                isArcadeBallTop = spec.isArcade,
                            )
                        }
                        else -> {
                            Modern3DDpad(
                                center = rects.dpadCenter,
                                radiusPx = rects.dpadRadius,
                                pressedMask = touchSnap.pressedMask,
                                style = style,
                                alpha = alpha,
                                dpadStyleKey = profile.effectiveDpadStyle(),
                                leftControlStyle = spec.leftStyle,
                            )
                        }
                    }
                }

                // 2. Sega Face Buttons rendered directly from MegaControllerSpec
                if (profile.showABButtons) {
                    spec.faceButtons.forEach { fb ->
                        val (pos, rad, topC, botC) = when (fb.id) {
                            "A", "PICO_RED" -> Quad(rects.btnACenter, rects.btnARadius, fb.customTopColor ?: style.btnATop, fb.customBottomColor ?: style.btnABottom)
                            "B", "PICO_PEN" -> Quad(rects.btnBCenter, rects.btnBRadius, fb.customTopColor ?: style.btnBTop, fb.customBottomColor ?: style.btnBBottom)
                            "C" -> Quad(rects.btnCCenter, rects.btnCRadius, style.btnCTop, style.btnCBottom)
                            "X" -> Quad(rects.btnXCenter, rects.btnXRadius, style.upperRowTop, style.upperRowBottom)
                            "Y" -> Quad(rects.btnYCenter, rects.btnYRadius, style.upperRowTop, style.upperRowBottom)
                            else -> Quad(rects.btnZCenter, rects.btnZRadius, style.upperRowTop, style.upperRowBottom)
                        }
                        SegaFaceButton(
                            center = pos,
                            radiusPx = rad,
                            label = fb.label,
                            pressed = (touchSnap.pressedMask and fb.keyMask) != 0,
                            topColor = topC,
                            bottomColor = botC,
                            glowColor = style.glow,
                            labelColor = style.labelColor,
                            alpha = alpha,
                            isUpperMetallic = fb.isUpperRow,
                        )
                    }
                }

                // 3. Optional Turbo A/B buttons
                if (profile.showTurboButtons) {
                    SegaFaceButton(
                        center = rects.turboACenter,
                        radiusPx = rects.turboARadius,
                        label = "TA",
                        pressed = (touchSnap.turboMask and NativeCore.KEY_A) != 0,
                        topColor = style.shoulderTop,
                        bottomColor = style.shoulderBottom,
                        glowColor = style.glow,
                        labelColor = style.labelColor,
                        alpha = alpha * 0.92f,
                    )
                    SegaFaceButton(
                        center = rects.turboBCenter,
                        radiusPx = rects.turboBRadius,
                        label = "TB",
                        pressed = (touchSnap.turboMask and NativeCore.KEY_B) != 0,
                        topColor = style.shoulderTop,
                        bottomColor = style.shoulderBottom,
                        glowColor = style.glow,
                        labelColor = style.labelColor,
                        alpha = alpha * 0.92f,
                    )
                }

                // 4. Optional Right Analog Stick
                if (profile.showRightStick) {
                    ModernAnalogStick(
                        center = rects.rightStickCenter,
                        radiusPx = rects.rightStickRadius,
                        knobOffset = touchSnap.rightStickKnobOffset,
                        active = touchSnap.rightStickActive,
                        style = style,
                        alpha = alpha,
                        stickStyleKey = profile.stickStyle,
                    )
                }

                // 5. System & Special Pills (START, MODE, PAUSE, COIN, SELECT GAME, KEYB, PAGE-, PAGE+, PAD/TV)
                if (profile.showStartSelect) {
                    if (spec.isArcade) {
                        SegaPillButton(
                            center = rects.coinCenter,
                            widthPx = rects.coinW,
                            heightPx = rects.coinH,
                            label = "COIN",
                            pressed = (touchSnap.pressedMask and NativeCore.KEY_COIN) != 0,
                            style = style,
                            alpha = alpha,
                        )
                        SegaPillButton(
                            center = rects.startCenter,
                            widthPx = rects.startW,
                            heightPx = rects.startH,
                            label = "1P START",
                            pressed = (touchSnap.pressedMask and NativeCore.KEY_START) != 0,
                            style = style,
                            alpha = alpha,
                        )
                        if (spec.has2pStartButton && rects.start2pW > 0f) {
                            SegaPillButton(
                                center = rects.start2pCenter,
                                widthPx = rects.start2pW,
                                heightPx = rects.start2pH,
                                label = "2P START",
                                pressed = (touchSnap.p2PressedMask and NativeCore.KEY_START) != 0,
                                style = style,
                                alpha = alpha,
                            )
                        }
                        if (spec.hasSelectGameButton) {
                            SegaPillButton(
                                center = rects.selectGameCenter,
                                widthPx = rects.selectGameW,
                                heightPx = rects.selectGameH,
                                label = "GAME",
                                pressed = (touchSnap.pressedMask and NativeCore.KEY_MODE) != 0,
                                style = style,
                                alpha = alpha,
                            )
                        }
                    } else if (spec.isPicoOrBeena) {
                        SegaPillButton(
                            center = rects.pagePrevCenter,
                            widthPx = rects.pagePrevW,
                            heightPx = rects.pagePrevH,
                            label = "PAGE-",
                            pressed = (touchSnap.pressedMask and NativeCore.KEY_PAGE_PREV) != 0,
                            style = style,
                            alpha = alpha,
                        )
                        SegaPillButton(
                            center = rects.padTvCenter,
                            widthPx = rects.padTvW,
                            heightPx = rects.padTvH,
                            label = if (picoOnPad) "PAD" else "TV",
                            pressed = false,
                            style = style,
                            alpha = alpha,
                            activeHighlight = !picoOnPad,
                        )
                        SegaPillButton(
                            center = rects.pageNextCenter,
                            widthPx = rects.pageNextW,
                            heightPx = rects.pageNextH,
                            label = "PAGE+",
                            pressed = (touchSnap.pressedMask and NativeCore.KEY_PAGE_NEXT) != 0,
                            style = style,
                            alpha = alpha,
                        )
                        // Direct P1..P6 page strip cleanly placed inside top of Portrait deck
                        if (!rects.playfield.isLandscape) {
                            PicoPageSelectorPill(
                                currentPage = picoCurrentPage,
                                onSelectPage = { target ->
                                    val delta = target - picoCurrentPage
                                    if (delta != 0) {
                                        picoCurrentPage = target
                                        onPicoPageDelta(delta)
                                        hapticTick()
                                    }
                                },
                                accentColor = style.glow,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .offset {
                                        IntOffset(0, (rects.playfield.portraitDeckRect.top + 8.dp.toPx()).roundToInt())
                                    },
                            )
                        }
                    } else {
                        if (spec.hasModeButton) {
                            SegaPillButton(
                                center = rects.selectCenter,
                                widthPx = rects.selectW,
                                heightPx = rects.selectH,
                                label = "MODE",
                                pressed = (touchSnap.pressedMask and NativeCore.KEY_MODE) != 0,
                                style = style,
                                alpha = alpha,
                            )
                        }
                        if (spec.hasPauseButton) {
                            SegaPillButton(
                                center = rects.startCenter,
                                widthPx = rects.startW,
                                heightPx = rects.startH,
                                label = "PAUSE",
                                pressed = (touchSnap.pressedMask and NativeCore.KEY_PAUSE) != 0,
                                style = style,
                                alpha = alpha,
                            )
                        } else if (spec.hasBlueStartButton || spec.hasCButton) {
                            SegaPillButton(
                                center = rects.startCenter,
                                widthPx = rects.startW,
                                heightPx = rects.startH,
                                label = "START",
                                pressed = (touchSnap.pressedMask and NativeCore.KEY_START) != 0,
                                style = style,
                                alpha = alpha,
                                accentBlue = spec.hasBlueStartButton,
                            )
                        }
                        if (spec.hasKeyboard) {
                            SegaPillButton(
                                center = rects.kbdToggleCenter,
                                widthPx = rects.kbdToggleW,
                                heightPx = rects.kbdToggleH,
                                label = "KEYB",
                                pressed = false,
                                style = style,
                                alpha = alpha,
                                activeHighlight = keyboardVisible,
                            )
                        }
                    }
                }
            }
        }

        // 6. Hotkey-Only Portrait DockBar / 2x2 Landscape Hotkey Wings
        GamepadDockBarHost(
            system = system,
            profile = profile,
            playfield = rects.playfield,
            spec = spec,
            style = style,
            alpha = alpha,
            fastForwardActive = fastForwardActive,
            rewindActive = rewindActive,
            keyboardVisible = keyboardVisible,
            useLeftHanded = useLeftHanded,
            onMenuClick = onMenuClick,
            onRewindHoldChanged = onRewindHoldChanged,
            onRewindRadialStart = { anchor ->
                hapticTick()
                rewindRadialState.openFromDoubleTap(anchor)
            },
            onRewindRadialMove = { rootPt ->
                rewindRadialState.updateDragPointer(rootPt, rwWheelRadiusPx, ::hapticTick)
            },
            onRewindRadialEnd = {
                rewindRadialState.finishDragRelease { chosenSpeed ->
                    hapticTick()
                    onSelectRewindSpeed(chosenSpeed)
                }
            },
            onFastForwardClick = onFastForwardClick,
            onFastForwardHoldChanged = onFastForwardHoldChanged,
            onLongPressRadialStart = { anchor ->
                hapticTick()
                radialState.openFromDoubleTap(anchor)
            },
            onLongPressRadialMove = { rootPt ->
                radialState.updateDragPointer(rootPt, wheelRadiusPx, ::hapticTick)
            },
            onLongPressRadialEnd = {
                radialState.finishDragRelease { chosenSpeed ->
                    hapticTick()
                    onSelectFastForwardSpeed(chosenSpeed)
                }
            },
            onQuickSave = onQuickSave,
            onQuickLoad = onQuickLoad,
            onScreenshot = onScreenshot,
            onCycleLeftControlMode = {
                hapticTick()
                onCycleLeftControlMode()
            },
            onToggleLeftHanded = {
                hapticTick()
                com.stormmega.emulator.data.MegaPrefs.updateOverlayProfile(system) {
                    it.copy(swapDpadAndStick = !it.swapDpadAndStick)
                }
            },
            onToggleKeyboard = {
                hapticTick()
                keyboardVisible = !keyboardVisible
            },
            onTranslateClick = onTranslateClick?.let { cb ->
                {
                    // Explicit Icons.Filled.Translate glyph is rendered in GamepadPlatformDockControls
                    val _unused = Icons.Filled.Translate
                    cb()
                }
            },
        )

        // 7. SC-3000 & TeraDrive Bottom-Deck Virtual Keyboard (replaces lower deck, ZERO game overlap!)
        if (keyboardVisible && spec.hasKeyboard) {
            val kbdRect = if (!rects.playfield.isLandscape) {
                rects.playfield.portraitDeckRect
            } else {
                val kh = (fullH * 0.44f).coerceIn(190f, fullH - 40f)
                Rect(safeLeftPx, fullH - safeBottomPx - kh, fullW - safeRightPx, fullH - safeBottomPx)
            }
            Sc3000KeyboardPanel(
                deckRect = kbdRect,
                accentColor = style.glow,
                onKeyEvent = onKeyboardKeyEvent,
                onClose = { keyboardVisible = false },
                system = system,
            )
        }

        // 8. Circular Fast-Forward Speed Radial Pie Wheel (fast double-tap <= 280ms on FF button)
        StormFastForwardRadialMenu(
            state = radialState,
            currentSpeed = fastForwardSpeed,
            accentColor = style.glow,
            viewportW = fullW,
            viewportH = fullH,
            safeLeftPx = safeLeftPx,
            safeTopPx = safeTopPx,
            safeRightPx = safeRightPx,
            safeBottomPx = safeBottomPx,
            onSelectSpeed = { speed ->
                hapticTick()
                onSelectFastForwardSpeed(speed)
            },
        )

        // 9. Circular Rewind Speed Radial Pie Wheel (fast double-tap <= 280ms on Rewind button)
        StormRewindRadialMenu(
            state = rewindRadialState,
            currentSpeed = rewindSpeed,
            accentColor = style.glow,
            viewportW = fullW,
            viewportH = fullH,
            safeLeftPx = safeLeftPx,
            safeTopPx = safeTopPx,
            safeRightPx = safeRightPx,
            safeBottomPx = safeBottomPx,
            onSelectSpeed = { speed ->
                hapticTick()
                onSelectRewindSpeed(speed)
            },
        )
    }
}

private data class Quad(
    val center: androidx.compose.ui.geometry.Offset,
    val radius: Float,
    val topColor: Color,
    val bottomColor: Color,
)

private fun alignMegaRectsWithSkin3D(
    context: android.content.Context,
    rects: OverlayControlRects,
    system: ConsoleSystem,
    skinId: MegaSkinId,
    layoutPreset: String,
    containerW: Float,
    containerH: Float,
    safeLeftPx: Float,
    safeTopPx: Float,
    safeRightPx: Float,
    safeBottomPx: Float,
    useLeftHanded: Boolean,
): OverlayControlRects {
    if (skinId == MegaSkinId.NONE) return rects
    if (OverlayLayoutPreset.fromKey(layoutPreset) == OverlayLayoutPreset.CUSTOM) return rects
    if (rects.spec.isPicoOrBeena || rects.spec.isArcade) return rects

    val isLandscape = containerW > containerH
    val platKey = (skinId.system ?: system).name.lowercase()
    val styleKey = Skin3DRepository.resolveStyleKey(skinId)
    val regions = Skin3DTouchAlignmentMapper.resolveComposeRegions(
        context = context,
        skinAssetPathOrId = "${platKey}__${styleKey}",
        isLandscape = isLandscape,
        containerWidth = containerW,
        containerHeight = containerH,
    )
    if (regions.isEmpty()) return rects

    val dockRect = rects.playfield.dockBarRect
    val minYFloor = if (!isLandscape && !dockRect.isEmpty) maxOf(safeTopPx, dockRect.bottom + 4f) else safeTopPx
    fun alignedCenter(key: String, halfW: Float, halfH: Float, fallback: Offset): Offset {
        val reg = regions[key] ?: return fallback
        val cxRaw = if (useLeftHanded) (containerW - reg.center.x) else reg.center.x
        val minX = safeLeftPx + halfW + 2f
        val maxX = (containerW - safeRightPx - halfW - 2f).coerceAtLeast(minX)
        val minY = minYFloor + halfH + 2f
        val maxY = (containerH - safeBottomPx - halfH - 2f).coerceAtLeast(minY)
        return Offset(cxRaw.coerceIn(minX, maxX), reg.center.y.coerceIn(minY, maxY))
    }

    val spec = rects.spec
    return rects.copy(
        dpadCenter = alignedCenter("dpad", rects.dpadRadius, rects.dpadRadius, rects.dpadCenter),
        btnACenter = alignedCenter("a", rects.btnARadius, rects.btnARadius, rects.btnACenter),
        btnBCenter = alignedCenter("b", rects.btnBRadius, rects.btnBRadius, rects.btnBCenter),
        btnCCenter = if (spec.hasCButton) alignedCenter("c", rects.btnCRadius, rects.btnCRadius, rects.btnCCenter) else rects.btnCCenter,
        btnXCenter = if (spec.hasXyzButtons) alignedCenter("x", rects.btnXRadius, rects.btnXRadius, rects.btnXCenter) else rects.btnXCenter,
        btnYCenter = if (spec.hasXyzButtons) alignedCenter("y", rects.btnYRadius, rects.btnYRadius, rects.btnYCenter) else rects.btnYCenter,
        btnZCenter = if (spec.hasXyzButtons) alignedCenter("z", rects.btnZRadius, rects.btnZRadius, rects.btnZCenter) else rects.btnZCenter,
        selectCenter = if (spec.hasModeButton) alignedCenter("mode", rects.selectW * 0.5f, rects.selectH * 0.5f, rects.selectCenter) else rects.selectCenter,
        startCenter = alignedCenter("start", rects.startW * 0.5f, rects.startH * 0.5f, rects.startCenter),
    )
}
