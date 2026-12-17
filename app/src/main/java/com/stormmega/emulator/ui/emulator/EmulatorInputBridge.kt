package com.stormmega.emulator.ui.emulator

import android.content.Context
import android.hardware.input.InputManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import com.stormmega.emulator.data.MegaGamepadPortPrefs
import com.stormmega.emulator.data.MegaPrefs
import com.stormmega.emulator.model.GamepadAxisBinding
import com.stormmega.emulator.model.PhysicalAction
import ru.stormgames.mega.NativeCore
import kotlin.math.abs

internal enum class PauseBackDecision {
    DISMISS_SUB_MODAL,
    RESUME_GAMEPLAY,
    OPEN_PAUSE_MENU,
}

internal fun resolvePauseBackDecision(
    isPausedMenuOpen: Boolean,
    hasOpenSubModal: Boolean = false,
): PauseBackDecision = when {
    hasOpenSubModal -> PauseBackDecision.DISMISS_SUB_MODAL
    isPausedMenuOpen -> PauseBackDecision.RESUME_GAMEPLAY
    else -> PauseBackDecision.OPEN_PAUSE_MENU
}

internal class AxisHotkeyEdgeTracker(
    private val slotCount: Int = 4,
    private val actionCount: Int = PhysicalAction.entries.size,
) {
    private val active = Array(slotCount) { BooleanArray(actionCount) }

    fun isActive(slot: Int, action: PhysicalAction): Boolean {
        val s = slot.coerceIn(0, slotCount - 1)
        return active[s][action.ordinal]
    }

    fun evaluateBindings(
        slot: Int,
        bindings: List<Triple<Int, PhysicalAction, Pair<Float, Float>>>,
        onEdge: (PhysicalAction, Boolean) -> Unit,
    ) {
        val s = slot.coerceIn(0, slotCount - 1)
        val slotState = active[s]
        val nextActive = BooleanArray(actionCount)
        for ((encoded, action, rawAndMin) in bindings) {
            if (action.coreKeyMask != 0) continue
            val ord = action.ordinal
            val wasActive = slotState[ord]
            val isPressed = GamepadAxisBinding.isAxisActive(
                encoded = encoded,
                rawValue = rawAndMin.first,
                wasActive = wasActive,
                rangeMin = rawAndMin.second,
            )
            if (isPressed) {
                nextActive[ord] = true
            }
        }
        val allActions = PhysicalAction.entries
        for (ord in 0 until actionCount) {
            val now = nextActive[ord]
            if (now != slotState[ord]) {
                slotState[ord] = now
                onEdge(allActions[ord], now)
            }
        }
    }

    fun releaseAll(onEdge: (PhysicalAction, Boolean) -> Unit) {
        val allActions = PhysicalAction.entries
        for (s in 0 until slotCount) {
            val slotState = active[s]
            for (ord in 0 until actionCount) {
                if (slotState[ord]) {
                    slotState[ord] = false
                    onEdge(allActions[ord], false)
                }
            }
        }
    }
}

/**
 * Physical gamepad (1P..4P via MegaGamepadPortPrefs), keyboard, TV Remote, and Air-Mouse
 * input bridge for STORM MEGA:
 * - Gamepad START + SELECT (MODE) combo opens Pause Menu cleanly.
 * - Air-Mouse secondary/right-click opens Pause Menu during gameplay.
 * - TV Remote Back / Menu / PlayPause delegates cleanly without double-toggling.
 * - Detects physical controller attachment to support hideTouchOnGamepad.
 */
class EmulatorInputBridge(
    private val context: Context,
    private val onTogglePauseMenu: () -> Unit,
    private val onHotkeyAction: (action: PhysicalAction, pressed: Boolean) -> Unit,
    private val onPlayerMaskChanged: (playerIdx: Int, mask: Int, turboMask: Int) -> Unit,
    private val onGamepadPresenceChanged: (Boolean) -> Unit,
    private val onBackRequested: () -> Unit = onTogglePauseMenu,
) {
    private val playerDeviceIds = IntArray(4) { -1 }
    private val playerButtonMasks = IntArray(4)
    private val playerAxisMasks = IntArray(4)
    private val playerTurboMasks = IntArray(4)
    private val playerAxisTurboMasks = IntArray(4)
    private val playerDeadzones = FloatArray(4) { 0.25f }
    private val playerKeyMaps = Array<Map<Int, PhysicalAction>>(4) { emptyMap() }
    private val axisHotkeyTracker = AxisHotkeyEdgeTracker()

    private var startSelectComboFired = false
    private var lastRightClickMs = 0L
    private var prevSecondaryDown = false
    private var deviceListener: InputManager.InputDeviceListener? = null

    companion object {
        private val EXCLUDED_DEVICE_NAME_TOKENS = listOf(
            "fingerprint",
            "uinput-fpc",
            "fpc_",
            "goodix",
            "silead",
            "accelerometer",
            "gyroscope",
            "proximity",
            "light_sensor",
            "magnetic",
        )

        fun isRealPhysicalGamepadName(name: String?): Boolean {
            val low = name?.lowercase() ?: return true
            return EXCLUDED_DEVICE_NAME_TOKENS.none { low.contains(it) }
        }

        fun isRealPhysicalGamepad(dev: InputDevice): Boolean {
            if (dev.isVirtual) return false
            if (!isRealPhysicalGamepadName(dev.name)) return false
            val src = dev.sources
            val hasPad = (src and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
            val hasJoy = (src and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
            if (!hasPad && !hasJoy) return false
            if (hasPad) return true
            // Pure SOURCE_JOYSTICK: confirm real joystick axes or gamepad buttons (excludes sensors)
            val hasAxes = dev.motionRanges.any { mr ->
                mr.axis == MotionEvent.AXIS_X ||
                    mr.axis == MotionEvent.AXIS_Y ||
                    mr.axis == MotionEvent.AXIS_Z ||
                    mr.axis == MotionEvent.AXIS_RZ ||
                    mr.axis == MotionEvent.AXIS_HAT_X ||
                    mr.axis == MotionEvent.AXIS_HAT_Y
            }
            if (hasAxes) return true
            return runCatching {
                dev.hasKeys(
                    KeyEvent.KEYCODE_BUTTON_A,
                    KeyEvent.KEYCODE_BUTTON_B,
                    KeyEvent.KEYCODE_BUTTON_START,
                ).any { it }
            }.getOrDefault(false)
        }
    }

    fun registerInputDeviceListener() {
        if (deviceListener != null) return
        val im = context.getSystemService(Context.INPUT_SERVICE) as? InputManager ?: return
        val listener = object : InputManager.InputDeviceListener {
            override fun onInputDeviceAdded(deviceId: Int) {
                detectConnectedGamepads()
            }

            override fun onInputDeviceRemoved(deviceId: Int) {
                detectConnectedGamepads()
            }

            override fun onInputDeviceChanged(deviceId: Int) {
                detectConnectedGamepads()
            }
        }
        deviceListener = listener
        im.registerInputDeviceListener(listener, Handler(Looper.getMainLooper()))
        detectConnectedGamepads()
    }

    fun unregisterInputDeviceListener() {
        val listener = deviceListener ?: return
        deviceListener = null
        val im = context.getSystemService(Context.INPUT_SERVICE) as? InputManager ?: return
        runCatching { im.unregisterInputDeviceListener(listener) }
    }

    fun rebuildFastInputCache() = refreshKeyMappings()

    fun swapPlayer1AndPlayer2Slots() {
        val prev0 = playerDeviceIds[0]
        playerDeviceIds[0] = playerDeviceIds[1]
        playerDeviceIds[1] = prev0
        refreshKeyMappings()
    }

    fun refreshKeyMappings() {
        for (p in 0 until 4) {
            playerKeyMaps[p] = MegaPrefs.buildFastKeyMap(p)
            playerDeadzones[p] = MegaGamepadPortPrefs.getPlayerDeadzonePercent(context, p) / 100f
        }
        detectConnectedGamepads()
    }

    fun detectConnectedGamepads(): Boolean {
        val im = context.getSystemService(Context.INPUT_SERVICE) as? InputManager ?: return false
        val ids = im.inputDeviceIds
        val connectedIds = LinkedHashSet<Int>()
        for (id in ids) {
            val dev = im.getInputDevice(id) ?: continue
            if (isRealPhysicalGamepad(dev)) {
                connectedIds.add(id)
            }
        }
        for (i in 0 until 4) {
            val devId = playerDeviceIds[i]
            if (devId != -1 && devId !in connectedIds) {
                playerDeviceIds[i] = -1
                playerButtonMasks[i] = 0
                playerAxisMasks[i] = 0
                playerTurboMasks[i] = 0
                playerAxisTurboMasks[i] = 0
                onPlayerMaskChanged(i, 0, 0)
            }
        }
        val pinnedByDesc = HashMap<String, Int>()
        for (slot in 0 until 4) {
            val d = MegaGamepadPortPrefs.getPlayerDeviceDescriptor(context, slot)
            if (d.isNotBlank() && !pinnedByDesc.containsKey(d)) pinnedByDesc[d] = slot
        }
        if (pinnedByDesc.isNotEmpty()) {
            for (id in connectedIds) {
                val desc = im.getInputDevice(id)?.descriptor.orEmpty()
                val pinned = pinnedByDesc[desc]
                if (pinned != null && pinned in 0 until 4) {
                    for (k in 0 until 4) if (playerDeviceIds[k] == id) playerDeviceIds[k] = -1
                    playerDeviceIds[pinned] = id
                }
            }
        }
        for (id in connectedIds) {
            assignPlayerSlot(id)
        }
        val found = connectedIds.isNotEmpty()
        onGamepadPresenceChanged(found)
        return found
    }

    private fun isGamepadDevice(dev: InputDevice): Boolean = isRealPhysicalGamepad(dev)

    private fun assignPlayerSlot(deviceId: Int): Int {
        for (i in 0 until 4) {
            if (playerDeviceIds[i] == deviceId) return i
        }
        for (i in 0 until 4) {
            if (playerDeviceIds[i] == -1) {
                playerDeviceIds[i] = deviceId
                return i
            }
        }
        return 0
    }

    fun clearAllPressed() {
        for (p in 0 until 4) {
            playerButtonMasks[p] = 0
            playerAxisMasks[p] = 0
            playerTurboMasks[p] = 0
            playerAxisTurboMasks[p] = 0
            onPlayerMaskChanged(p, 0, 0)
        }
        axisHotkeyTracker.releaseAll(onHotkeyAction)
        startSelectComboFired = false
    }

    fun handleKeyEvent(event: KeyEvent, isPausedMenuOpen: Boolean): Boolean {
        val code = event.keyCode
        val isDown = event.action == KeyEvent.ACTION_DOWN
        val isUp = event.action == KeyEvent.ACTION_UP
        if (!isDown && !isUp) return false

        if (code == KeyEvent.KEYCODE_BACK) {
            if (isDown && event.repeatCount == 0) {
                onBackRequested()
            }
            return true
        }

        if (!isPausedMenuOpen && isDown && event.repeatCount == 0) {
            when (code) {
                KeyEvent.KEYCODE_MENU,
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                KeyEvent.KEYCODE_BUTTON_MODE,
                KeyEvent.KEYCODE_ESCAPE,
                -> {
                    onTogglePauseMenu()
                    return true
                }
            }
        }
        if (isPausedMenuOpen) return false

        val dev = event.device
        val playerIdx = if (dev != null && isGamepadDevice(dev)) {
            onGamepadPresenceChanged(true)
            assignPlayerSlot(dev.id)
        } else {
            0
        }

        val action = playerKeyMaps[playerIdx][code] ?: resolveFallbackKeyboardAction(code) ?: return false
        if (action.coreKeyMask == 0) {
            if (isDown && event.repeatCount > 0) return true
            onHotkeyAction(action, isDown)
            return true
        }

        if (action.isTurbo) {
            playerTurboMasks[playerIdx] = if (isDown) {
                playerTurboMasks[playerIdx] or action.coreKeyMask
            } else {
                playerTurboMasks[playerIdx] and action.coreKeyMask.inv()
            }
        } else {
            playerButtonMasks[playerIdx] = if (isDown) {
                playerButtonMasks[playerIdx] or action.coreKeyMask
            } else {
                playerButtonMasks[playerIdx] and action.coreKeyMask.inv()
            }
        }

        val combinedP1 = playerButtonMasks[0] or playerAxisMasks[0]
        val startAndSelect = (combinedP1 and NativeCore.KEY_START) != 0 && (combinedP1 and NativeCore.KEY_MODE) != 0
        if (startAndSelect && !startSelectComboFired) {
            startSelectComboFired = true
            clearAllPressed()
            onTogglePauseMenu()
            return true
        } else if (!startAndSelect) {
            startSelectComboFired = false
        }

        onPlayerMaskChanged(
            playerIdx,
            playerButtonMasks[playerIdx] or playerAxisMasks[playerIdx],
            playerTurboMasks[playerIdx] or playerAxisTurboMasks[playerIdx],
        )
        return true
    }

    fun handleGenericMotionEvent(event: MotionEvent, isPausedMenuOpen: Boolean): Boolean {
        if (isPausedMenuOpen) return false

        val isMouse = (event.source and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE ||
            (event.source and InputDevice.SOURCE_TOUCHPAD) == InputDevice.SOURCE_TOUCHPAD
        if (isMouse) {
            val secMask = MotionEvent.BUTTON_SECONDARY or MotionEvent.BUTTON_BACK
            val secNow = (event.buttonState and secMask) != 0
            val pressed = (event.actionMasked == MotionEvent.ACTION_BUTTON_PRESS &&
                (event.actionButton == MotionEvent.BUTTON_SECONDARY || event.actionButton == MotionEvent.BUTTON_BACK)) ||
                (event.actionMasked == MotionEvent.ACTION_DOWN && secNow && !prevSecondaryDown)
            prevSecondaryDown = secNow
            if (pressed) {
                val now = SystemClock.uptimeMillis()
                if (now - lastRightClickMs > 220L) {
                    lastRightClickMs = now
                    onTogglePauseMenu()
                    return true
                }
            }
            return false
        }

        val isJoy = (event.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK ||
            (event.source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
        if (!isJoy || event.actionMasked != MotionEvent.ACTION_MOVE) return false

        val dev = event.device
        val playerIdx = if (dev != null) {
            onGamepadPresenceChanged(true)
            assignPlayerSlot(dev.id)
        } else {
            0
        }

        val keyMap = playerKeyMaps[playerIdx]
        val boundAxes = HashSet<Int>(8)
        val hotkeySamples = ArrayList<Triple<Int, PhysicalAction, Pair<Float, Float>>>(8)
        var axisMask = 0
        var axisTurboMask = 0

        for ((encoded, action) in keyMap) {
            if (!GamepadAxisBinding.isAxis(encoded)) continue
            val axis = GamepadAxisBinding.axisCode(encoded)
            boundAxes.add(axis)
            val rawVal = event.getAxisValue(axis)
            val rangeMin = dev?.getMotionRange(axis, event.source)?.min ?: 0.0f
            if (action.coreKeyMask != 0) {
                if (GamepadAxisBinding.isAxisActive(encoded, rawVal, wasActive = false, rangeMin = rangeMin)) {
                    if (action.isTurbo) axisTurboMask = axisTurboMask or action.coreKeyMask
                    else axisMask = axisMask or action.coreKeyMask
                }
            } else {
                hotkeySamples.add(Triple(encoded, action, rawVal to rangeMin))
            }
        }

        axisHotkeyTracker.evaluateBindings(playerIdx, hotkeySamples, onHotkeyAction)

        val lx = if (MotionEvent.AXIS_X in boundAxes) 0f else event.getAxisValue(MotionEvent.AXIS_X)
        val ly = if (MotionEvent.AXIS_Y in boundAxes) 0f else event.getAxisValue(MotionEvent.AXIS_Y)
        val hx = if (MotionEvent.AXIS_HAT_X in boundAxes) 0f else event.getAxisValue(MotionEvent.AXIS_HAT_X)
        val hy = if (MotionEvent.AXIS_HAT_Y in boundAxes) 0f else event.getAxisValue(MotionEvent.AXIS_HAT_Y)
        val dz = playerDeadzones[playerIdx].coerceIn(0.05f, 0.70f)
        val x = if (abs(hx) >= dz) hx else lx
        val y = if (abs(hy) >= dz) hy else ly

        if (x < -dz) axisMask = axisMask or NativeCore.KEY_LEFT
        if (x > dz) axisMask = axisMask or NativeCore.KEY_RIGHT
        if (y < -dz) axisMask = axisMask or NativeCore.KEY_UP
        if (y > dz) axisMask = axisMask or NativeCore.KEY_DOWN

        if (axisMask != playerAxisMasks[playerIdx] || axisTurboMask != playerAxisTurboMasks[playerIdx]) {
            playerAxisMasks[playerIdx] = axisMask
            playerAxisTurboMasks[playerIdx] = axisTurboMask
            onPlayerMaskChanged(
                playerIdx,
                playerButtonMasks[playerIdx] or axisMask,
                playerTurboMasks[playerIdx] or axisTurboMask,
            )
        }
        return true
    }

    private fun resolveFallbackKeyboardAction(keyCode: Int): PhysicalAction? = when (keyCode) {
        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W -> PhysicalAction.UP
        KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> PhysicalAction.DOWN
        KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> PhysicalAction.LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> PhysicalAction.RIGHT
        KeyEvent.KEYCODE_Z, KeyEvent.KEYCODE_J -> PhysicalAction.A
        KeyEvent.KEYCODE_X, KeyEvent.KEYCODE_K -> PhysicalAction.B
        KeyEvent.KEYCODE_C, KeyEvent.KEYCODE_L -> PhysicalAction.C
        KeyEvent.KEYCODE_Q -> PhysicalAction.X
        KeyEvent.KEYCODE_E -> PhysicalAction.Y
        KeyEvent.KEYCODE_R -> PhysicalAction.Z
        KeyEvent.KEYCODE_ENTER -> PhysicalAction.START
        KeyEvent.KEYCODE_TAB -> PhysicalAction.MODE
        else -> null
    }
}
