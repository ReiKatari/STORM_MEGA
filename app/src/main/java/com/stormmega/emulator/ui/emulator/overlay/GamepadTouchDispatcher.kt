package com.stormmega.emulator.ui.emulator.overlay

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerInputScope
import com.stormmega.emulator.model.RightStickMapping
import com.stormmega.emulator.model.SystemOverlayProfile
import ru.stormgames.mega.NativeCore
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot

internal data class VirtualTouchSnapshot(
    val pressedMask: Int = 0,
    val turboMask: Int = 0,
    val p2PressedMask: Int = 0,
    val stickKnobOffset: Offset = Offset.Zero,
    val stickActive: Boolean = false,
    val floatingOrigin: Offset? = null,
    val rightStickKnobOffset: Offset = Offset.Zero,
    val rightStickActive: Boolean = false,
)

/**
 * Multi-touch pointer engine handling:
 * - Mode 0 (3D Sculpted/Classic/Disc D-Pad), Mode 1 (Virtual Stick / Arcade Ball-Top Lever),
 *   Mode 2 (Invisible Floating Stick JOYSTICK_REL_CENTER).
 * - All 20 Sega platform face buttons & pills via MegaControllerSpec (A/B/C/X/Y/Z/1/2/START/MODE/PAUSE/COIN/SELECT_GAME/PICO_RED/PICO_PEN/PAGE-/PAGE+/PAD_TV/KEYB).
 * - Direct on-screen Sega Pico / Beena stylus touch (normX, normY, pressed, onPad).
 * - Optional Turbo A/B and Right Stick.
 */
internal suspend fun PointerInputScope.runGamepadTouchLoop(
    rectsProvider: () -> OverlayControlRects,
    profileProvider: () -> SystemOverlayProfile,
    useLeftHandedProvider: () -> Boolean,
    picoOnPadProvider: () -> Boolean,
    onSnapshotChanged: (VirtualTouchSnapshot) -> Unit,
    onMaskChanged: (keyMask: Int, turboMask: Int) -> Unit,
    onP2AuxMaskChanged: (Int) -> Unit = {},
    onPicoPenChanged: (normX: Float, normY: Float, pressed: Boolean, onPad: Boolean) -> Unit,
    onPicoPageDelta: (Int) -> Unit,
    onTogglePicoPadTv: () -> Unit,
    onToggleKeyboard: () -> Unit,
    onRightStickHotkey: (Int) -> Unit,
    onHapticTick: () -> Unit,
) {
    var stickPointerId = -1L
    var floatingOrigin: Offset? = null
    var rightStickPointerId = -1L
    var picoPenPointerId = -1L
    val prevPressedByPointer = HashMap<Long, Int>()
    var prevCombinedMask = 0
    var prevCombinedTurbo = 0
    var prevCombinedP2 = 0
    var lastRsHotkeyDir = -1

    fun hitCircle(pt: Offset, center: Offset, radius: Float, slop: Float = 1.26f): Boolean =
        hypot(pt.x - center.x, pt.y - center.y) <= radius * slop

    fun hitPill(pt: Offset, center: Offset, w: Float, h: Float): Boolean {
        if (w <= 4f || h <= 4f) return false
        val pad = 8f
        return pt.x >= center.x - w * 0.5f - pad &&
            pt.x <= center.x + w * 0.5f + pad &&
            pt.y >= center.y - h * 0.5f - pad &&
            pt.y <= center.y + h * 0.5f + pad
    }

    fun hitsNonStickControl(pt: Offset, rects: OverlayControlRects, profile: SystemOverlayProfile): Boolean {
        val spec = rects.spec
        if (spec.hasKeyboard && hitPill(pt, rects.kbdToggleCenter, rects.kbdToggleW, rects.kbdToggleH)) return true
        if (spec.isPicoOrBeena) {
            if (hitPill(pt, rects.padTvCenter, rects.padTvW, rects.padTvH)) return true
            if (hitPill(pt, rects.pagePrevCenter, rects.pagePrevW, rects.pagePrevH)) return true
            if (hitPill(pt, rects.pageNextCenter, rects.pageNextW, rects.pageNextH)) return true
        }
        if (profile.showStartSelect) {
            if (spec.isArcade) {
                if (hitPill(pt, rects.coinCenter, rects.coinW, rects.coinH)) return true
                if (hitPill(pt, rects.startCenter, rects.startW, rects.startH)) return true
                if (spec.has2pStartButton && rects.start2pW > 0f && hitPill(pt, rects.start2pCenter, rects.start2pW, rects.start2pH)) return true
                if (spec.hasSelectGameButton && hitPill(pt, rects.selectGameCenter, rects.selectGameW, rects.selectGameH)) return true
            } else {
                if (spec.hasModeButton && hitPill(pt, rects.selectCenter, rects.selectW, rects.selectH)) return true
                if ((spec.hasPauseButton || spec.hasBlueStartButton || spec.hasCButton) && hitPill(pt, rects.startCenter, rects.startW, rects.startH)) return true
            }
        }
        if (profile.showABButtons) {
            if (hitCircle(pt, rects.btnACenter, rects.btnARadius) || hitCircle(pt, rects.btnBCenter, rects.btnBRadius)) return true
            if (!spec.isPicoOrBeena) {
                if (spec.hasCButton && hitCircle(pt, rects.btnCCenter, rects.btnCRadius)) return true
                if (spec.hasXyzButtons && (
                        hitCircle(pt, rects.btnXCenter, rects.btnXRadius) ||
                            hitCircle(pt, rects.btnYCenter, rects.btnYRadius) ||
                            hitCircle(pt, rects.btnZCenter, rects.btnZRadius)
                        )
                ) return true
            }
        }
        return false
    }

    fun isInsideFloatingStickZone(pt: Offset, rects: OverlayControlRects, profile: SystemOverlayProfile, useLeftHanded: Boolean): Boolean {
        val pf = rects.playfield
        if (!pf.isStretchMode && pf.gameRect.contains(pt)) return false
        if (!pf.isLandscape && pf.dockBarRect.contains(pt)) return false
        if (hitsNonStickControl(pt, rects, profile)) return false
        val w = pf.safeRect.right
        val midX = (pf.safeRect.left + w) * 0.5f
        val correctSide = if (useLeftHanded) pt.x >= midX else pt.x < midX
        val belowDock = pf.isLandscape || pt.y >= pf.dockBarRect.bottom
        return correctSide && belowDock
    }

    fun computeDpadMask(pt: Offset, center: Offset, radius: Float): Int {
        val dx = pt.x - center.x
        val dy = pt.y - center.y
        val dead = radius * 0.22f
        if (hypot(dx, dy) < dead) return 0
        var mask = 0
        if (dx < -dead) mask = mask or NativeCore.KEY_LEFT
        if (dx > dead) mask = mask or NativeCore.KEY_RIGHT
        if (dy < -dead) mask = mask or NativeCore.KEY_UP
        if (dy > dead) mask = mask or NativeCore.KEY_DOWN
        return mask
    }

    fun computeStickMaskAndKnob(pt: Offset, origin: Offset, radius: Float): Pair<Int, Offset> {
        val dx = pt.x - origin.x
        val dy = pt.y - origin.y
        val dist = hypot(dx, dy)
        val maxTravel = radius * 0.44f
        val knob = if (dist > maxTravel && dist > 0.001f) {
            Offset(dx * (maxTravel / dist), dy * (maxTravel / dist))
        } else {
            Offset(dx, dy)
        }
        val dead = radius * 0.14f
        if (dist < dead) return 0 to knob
        val deg = ((atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI) + 360.0) % 360.0
        var mask = 0
        when {
            deg >= 337.5 || deg < 22.5 -> mask = NativeCore.KEY_RIGHT
            deg < 67.5 -> mask = NativeCore.KEY_RIGHT or NativeCore.KEY_DOWN
            deg < 112.5 -> mask = NativeCore.KEY_DOWN
            deg < 157.5 -> mask = NativeCore.KEY_DOWN or NativeCore.KEY_LEFT
            deg < 202.5 -> mask = NativeCore.KEY_LEFT
            deg < 247.5 -> mask = NativeCore.KEY_LEFT or NativeCore.KEY_UP
            deg < 292.5 -> mask = NativeCore.KEY_UP
            else -> mask = NativeCore.KEY_UP or NativeCore.KEY_RIGHT
        }
        return mask to knob
    }

    awaitPointerEventScope {
        while (true) {
            val event: PointerEvent = awaitPointerEvent()
            val rects = rectsProvider()
            val profile = profileProvider()
            val spec = rects.spec
            val useLeftHanded = useLeftHandedProvider()
            val leftMode = profile.effectiveLeftControlMode(spec.system)

            var mask = 0
            var turboMask = 0
            var p2Mask = 0
            var stickKnob = Offset.Zero
            var stickActiveNow = false
            var rsKnob = Offset.Zero
            var rsActiveNow = false
            var picoPenDown = false
            var picoNormX = 0.5f
            var picoNormY = 0.5f

            val activeIds = HashSet<Long>(event.changes.size)
            for (ch in event.changes) {
                val id = ch.id.value
                val pt = ch.position

                if (!ch.pressed) {
                    if (id == stickPointerId) {
                        stickPointerId = -1L
                        floatingOrigin = null
                    }
                    if (id == rightStickPointerId) {
                        rightStickPointerId = -1L
                        lastRsHotkeyDir = -1
                    }
                    if (id == picoPenPointerId) {
                        picoPenPointerId = -1L
                        onPicoPenChanged(0.5f, 0.5f, false, picoOnPadProvider())
                    }
                    prevPressedByPointer.remove(id)
                    continue
                }
                activeIds.add(id)

                val isJustPressed = !prevPressedByPointer.containsKey(id)
                var consumedControl = false

                // 1. Direct Pico / Beena stylus touch inside gameRect
                if (spec.isPicoOrBeena && (id == picoPenPointerId || (isJustPressed && rects.playfield.gameRect.contains(pt)))) {
                    picoPenPointerId = id
                    val gr = rects.playfield.gameRect
                    picoNormX = ((pt.x - gr.left) / gr.width.coerceAtLeast(1f)).coerceIn(0f, 1f)
                    picoNormY = ((pt.y - gr.top) / gr.height.coerceAtLeast(1f)).coerceIn(0f, 1f)
                    picoPenDown = true
                    prevPressedByPointer[id] = NativeCore.KEY_PICO_PEN
                    ch.consume()
                    continue
                }

                // 2. One-shot special pills (KEYB, PAD/TV, PAGE-, PAGE+)
                if (spec.hasKeyboard && hitPill(pt, rects.kbdToggleCenter, rects.kbdToggleW, rects.kbdToggleH)) {
                    if (isJustPressed) {
                        onHapticTick()
                        onToggleKeyboard()
                    }
                    prevPressedByPointer[id] = -1
                    ch.consume()
                    continue
                }
                if (spec.isPicoOrBeena && hitPill(pt, rects.padTvCenter, rects.padTvW, rects.padTvH)) {
                    if (isJustPressed) {
                        onHapticTick()
                        onTogglePicoPadTv()
                    }
                    prevPressedByPointer[id] = -2
                    ch.consume()
                    continue
                }
                if (spec.isPicoOrBeena && hitPill(pt, rects.pagePrevCenter, rects.pagePrevW, rects.pagePrevH)) {
                    if (isJustPressed) {
                        onHapticTick()
                        onPicoPageDelta(-1)
                    }
                    mask = mask or NativeCore.KEY_PAGE_PREV
                    prevPressedByPointer[id] = NativeCore.KEY_PAGE_PREV
                    ch.consume()
                    continue
                }
                if (spec.isPicoOrBeena && hitPill(pt, rects.pageNextCenter, rects.pageNextW, rects.pageNextH)) {
                    if (isJustPressed) {
                        onHapticTick()
                        onPicoPageDelta(1)
                    }
                    mask = mask or NativeCore.KEY_PAGE_NEXT
                    prevPressedByPointer[id] = NativeCore.KEY_PAGE_NEXT
                    ch.consume()
                    continue
                }

                // 3. Left directional control (Mode 0 D-Pad, Mode 1 Virtual Stick/Arcade Lever, Mode 2 Floating Stick)
                if (profile.showDpad) {
                    if (leftMode == 2) {
                        if (id == stickPointerId || (stickPointerId == -1L && isJustPressed && isInsideFloatingStickZone(pt, rects, profile, useLeftHanded))) {
                            if (id != stickPointerId) {
                                stickPointerId = id
                                floatingOrigin = pt
                            }
                            val origin = floatingOrigin ?: pt
                            val (sm, knob) = computeStickMaskAndKnob(pt, origin, rects.dpadRadius)
                            mask = mask or sm
                            stickKnob = knob
                            stickActiveNow = true
                            consumedControl = true
                        }
                    } else if (leftMode == 1 || spec.isArcade) {
                        if (id == stickPointerId || (stickPointerId == -1L && hitCircle(pt, rects.dpadCenter, rects.dpadRadius, 1.24f))) {
                            stickPointerId = id
                            val (sm, knob) = computeStickMaskAndKnob(pt, rects.dpadCenter, rects.dpadRadius)
                            mask = mask or sm
                            stickKnob = knob
                            stickActiveNow = true
                            consumedControl = true
                        }
                    } else {
                        if (hitCircle(pt, rects.dpadCenter, rects.dpadRadius, 1.24f)) {
                            mask = mask or computeDpadMask(pt, rects.dpadCenter, rects.dpadRadius)
                            consumedControl = true
                        }
                    }
                }

                // 4. Right Stick (optional)
                if (!consumedControl && profile.showRightStick) {
                    if (id == rightStickPointerId || (rightStickPointerId == -1L && hitCircle(pt, rects.rightStickCenter, rects.rightStickRadius, 1.24f))) {
                        rightStickPointerId = id
                        val (rsm, knob) = computeStickMaskAndKnob(pt, rects.rightStickCenter, rects.rightStickRadius)
                        rsKnob = knob
                        rsActiveNow = true
                        when (RightStickMapping.fromKey(profile.rightStickMapping)) {
                            RightStickMapping.DPAD -> mask = mask or rsm
                            RightStickMapping.AB_LR -> {
                                if ((rsm and NativeCore.KEY_LEFT) != 0) mask = mask or NativeCore.KEY_A
                                if ((rsm and NativeCore.KEY_DOWN) != 0) mask = mask or NativeCore.KEY_B
                                if ((rsm and NativeCore.KEY_RIGHT) != 0) mask = mask or NativeCore.KEY_C
                                if ((rsm and NativeCore.KEY_UP) != 0) mask = mask or NativeCore.KEY_Y
                            }
                            RightStickMapping.TURBO_AB -> {
                                if ((rsm and NativeCore.KEY_LEFT) != 0 || (rsm and NativeCore.KEY_DOWN) != 0) turboMask = turboMask or NativeCore.KEY_A
                                if ((rsm and NativeCore.KEY_RIGHT) != 0 || (rsm and NativeCore.KEY_UP) != 0) turboMask = turboMask or NativeCore.KEY_B
                            }
                            RightStickMapping.HOTKEYS -> {
                                val dir = when {
                                    (rsm and NativeCore.KEY_UP) != 0 -> 0
                                    (rsm and NativeCore.KEY_RIGHT) != 0 -> 1
                                    (rsm and NativeCore.KEY_DOWN) != 0 -> 2
                                    (rsm and NativeCore.KEY_LEFT) != 0 -> 3
                                    else -> -1
                                }
                                if (dir != -1 && dir != lastRsHotkeyDir) {
                                    lastRsHotkeyDir = dir
                                    onRightStickHotkey(dir)
                                }
                            }
                        }
                        consumedControl = true
                    }
                }

                // 5. Sega Face Buttons (supports smooth thumb rolling across adjacent buttons!)
                if (!consumedControl && profile.showABButtons) {
                    var faceHit = 0
                    if (spec.isPicoOrBeena) {
                        if (hitCircle(pt, rects.btnACenter, rects.btnARadius)) faceHit = faceHit or NativeCore.KEY_PICO_RED
                        if (hitCircle(pt, rects.btnBCenter, rects.btnBRadius)) faceHit = faceHit or NativeCore.KEY_PICO_PEN
                    } else {
                        if (hitCircle(pt, rects.btnACenter, rects.btnARadius)) faceHit = faceHit or NativeCore.KEY_A
                        if (hitCircle(pt, rects.btnBCenter, rects.btnBRadius)) faceHit = faceHit or NativeCore.KEY_B
                        if (spec.hasCButton && hitCircle(pt, rects.btnCCenter, rects.btnCRadius)) faceHit = faceHit or NativeCore.KEY_C
                        if (spec.hasXyzButtons) {
                            if (hitCircle(pt, rects.btnXCenter, rects.btnXRadius)) faceHit = faceHit or NativeCore.KEY_X
                            if (hitCircle(pt, rects.btnYCenter, rects.btnYRadius)) faceHit = faceHit or NativeCore.KEY_Y
                            if (hitCircle(pt, rects.btnZCenter, rects.btnZRadius)) faceHit = faceHit or NativeCore.KEY_Z
                        }
                    }
                    if (faceHit != 0) {
                        mask = mask or faceHit
                        consumedControl = true
                    }
                }

                // 6. Turbo A/B buttons
                if (!consumedControl && profile.showTurboButtons) {
                    if (hitCircle(pt, rects.turboACenter, rects.turboARadius)) {
                        turboMask = turboMask or NativeCore.KEY_A
                        consumedControl = true
                    }
                    if (hitCircle(pt, rects.turboBCenter, rects.turboBRadius)) {
                        turboMask = turboMask or NativeCore.KEY_B
                        consumedControl = true
                    }
                }

                // 7. Sega System Pills (START, MODE, PAUSE, COIN, SELECT GAME)
                if (!consumedControl && profile.showStartSelect) {
                    if (spec.isArcade) {
                        if (hitPill(pt, rects.coinCenter, rects.coinW, rects.coinH)) {
                            mask = mask or NativeCore.KEY_COIN
                            consumedControl = true
                        }
                        if (hitPill(pt, rects.startCenter, rects.startW, rects.startH)) {
                            mask = mask or NativeCore.KEY_START
                            consumedControl = true
                        }
                        if (spec.has2pStartButton && rects.start2pW > 0f && hitPill(pt, rects.start2pCenter, rects.start2pW, rects.start2pH)) {
                            p2Mask = p2Mask or NativeCore.KEY_START
                            consumedControl = true
                        }
                        if (spec.hasSelectGameButton && hitPill(pt, rects.selectGameCenter, rects.selectGameW, rects.selectGameH)) {
                            mask = mask or NativeCore.KEY_MODE
                            consumedControl = true
                        }
                    } else {
                        if (spec.hasModeButton && hitPill(pt, rects.selectCenter, rects.selectW, rects.selectH)) {
                            mask = mask or NativeCore.KEY_MODE
                            consumedControl = true
                        }
                        if (spec.hasPauseButton && hitPill(pt, rects.startCenter, rects.startW, rects.startH)) {
                            mask = mask or NativeCore.KEY_PAUSE
                            consumedControl = true
                        } else if ((spec.hasBlueStartButton || spec.hasCButton) && hitPill(pt, rects.startCenter, rects.startW, rects.startH)) {
                            mask = mask or NativeCore.KEY_START
                            consumedControl = true
                        }
                    }
                }

                if (consumedControl) {
                    prevPressedByPointer[id] = mask
                    ch.consume()
                }
            }

            if (picoPenDown) {
                onPicoPenChanged(picoNormX, picoNormY, true, picoOnPadProvider())
            }

            if (mask != prevCombinedMask || turboMask != prevCombinedTurbo) {
                val newlyPressed = (mask and prevCombinedMask.inv()) or (turboMask and prevCombinedTurbo.inv())
                if (newlyPressed != 0) onHapticTick()
                prevCombinedMask = mask
                prevCombinedTurbo = turboMask
                onMaskChanged(mask, turboMask)
            }
            if (p2Mask != prevCombinedP2) {
                val newlyP2 = p2Mask and prevCombinedP2.inv()
                if (newlyP2 != 0) onHapticTick()
                prevCombinedP2 = p2Mask
                onP2AuxMaskChanged(p2Mask)
            }

            onSnapshotChanged(
                VirtualTouchSnapshot(
                    pressedMask = mask,
                    turboMask = turboMask,
                    p2PressedMask = p2Mask,
                    stickKnobOffset = stickKnob,
                    stickActive = stickActiveNow,
                    floatingOrigin = if (leftMode == 2 && stickActiveNow) floatingOrigin else null,
                    rightStickKnobOffset = rsKnob,
                    rightStickActive = rsActiveNow,
                ),
            )
        }
    }
}
