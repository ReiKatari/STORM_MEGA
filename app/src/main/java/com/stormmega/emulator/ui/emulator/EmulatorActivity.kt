package com.stormmega.emulator.ui.emulator

import android.annotation.SuppressLint

import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import com.stormmega.emulator.ui.common.isSoftwareKeyboardVisible
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.CircularProgressIndicator
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.stormmega.emulator.R
import com.stormmega.emulator.data.MegaPrefs
import com.stormmega.emulator.model.AppOrientation
import com.stormmega.emulator.model.ConsoleSystem
import com.stormmega.emulator.model.FastForwardMode
import com.stormmega.emulator.model.OverlayLayoutPreset
import com.stormmega.emulator.model.PhysicalAction
import com.stormmega.emulator.model.RomEntry
import com.stormmega.emulator.model.SystemOverlayProfile
import com.stormmega.emulator.ui.common.LocalIsTvMode
import com.stormmega.emulator.ui.common.ProvideStormTvMode
import com.stormmega.emulator.ui.common.StormTvInputDispatcher
import com.stormmega.emulator.ui.common.StormTvMode
import com.stormmega.emulator.ui.emulator.overlay.PlayfieldLayoutSolver
import com.stormmega.emulator.ui.emulator.overlay.VirtualGamepadOverlay
import com.stormmega.emulator.ui.emulator.skin.BezelRepository
import com.stormmega.emulator.ui.emulator.skin.ConsoleBezelOverlayView
import com.stormmega.emulator.ui.emulator.skin.ConsoleSkinOverlayView
import com.stormmega.emulator.ui.emulator.skin.MegaSkinId
import com.stormmega.emulator.ui.emulator.skin.SystemBezelStyle
import com.stormmega.emulator.ui.theme.AppOrientationManager
import com.stormmega.emulator.ui.theme.AppThemeManager
import com.stormmega.emulator.ui.theme.SpaceGrotesk
import com.stormmega.emulator.ui.theme.StormWatermelonTheme
import com.stormmega.emulator.ui.theme.watermelon
import kotlinx.serialization.json.Json
import ru.stormgames.mega.NativeCore

/**
 * Modular STORM MEGA Emulation Activity powered by STORM CORE & STORM COMPILER.
 * - Registers shader cache dir BEFORE GLES/Vulkan surface init (MEGA-036).
 * - Full Android TV / Gamepad / TV Remote / Air-Mouse parity (auto-hides touch on TV).
 * - Zero coreLock on GL render thread; Auto-Save/Auto-Load via StormAtomicFile (MEGA-017).
 */
class EmulatorActivity : ComponentActivity() {

    companion object {
        const val EXTRA_ROM_JSON = "extra_rom_json"
        const val EXTRA_FRESH_START = "extra_fresh_start"
        const val EXTRA_STREAMED_ROM_PATH = "extra_streamed_rom_path"
        private val json = Json { ignoreUnknownKeys = true }
    }

    private lateinit var controller: EmulatorController
    private lateinit var inputBridge: EmulatorInputBridge
    private lateinit var motionAndThermal: EmulatorMotionAndThermal
    private lateinit var surfaceBridge: EmulatorSurfaceBridge
    private var shaderSource: String = ""
    private var focusManagerRef: FocusManager? = null
    private var pendingBezelSystem: ConsoleSystem = ConsoleSystem.MEGA_DRIVE

    private val softPatchPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) controller.applySoftPatchFromUri(uri)
    }

    private val cdDiscPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) controller.swapSegaCdDiscFromUri(uri)
    }

    private val customBezelPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val saved = BezelRepository.importCustomBezel(this, uri, pendingBezelSystem)
            if (saved != null) {
                MegaPrefs.updateOverlayProfile(pendingBezelSystem) {
                    it.copy(bezelStyle = SystemBezelStyle.CUSTOM.key, customBezelPath = saved)
                }
                controller.refreshBezelCutout()
            }
        }
    }

    private val tvDispatcher = StormTvInputDispatcher(
        focusManagerProvider = { focusManagerRef },
        isGameplayPassthrough = { !controller.isPausedState.value },
        onBack = {
            onBackPressedDispatcher.onBackPressed()
            true
        },
        onMenu = {
            controller.setPaused(!controller.isPausedState.value)
            true
        },
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MegaPrefs.init(this)
        AppThemeManager.applyEdgeToEdgeTheme(this)
        AppThemeManager.applyImmersiveFullscreen(this)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        // MEGA-036: Register shader cache dir ONCE before any surface creation
        NativeCore.nativeSetCacheDir(cacheDir.absolutePath)

        val romJson = intent.getStringExtra(EXTRA_ROM_JSON)
        val rom = romJson?.let { runCatching { json.decodeFromString<RomEntry>(it) }.getOrNull() }
        if (rom == null) {
            finish()
            return
        }

        val freshStart = intent.getBooleanExtra(EXTRA_FRESH_START, false)
        val streamedPath = intent.getStringExtra(EXTRA_STREAMED_ROM_PATH)
        shaderSource = runCatching { assets.open("storm_mega_crt.glsl").bufferedReader().use { it.readText() } }.getOrDefault("")

        controller = EmulatorController(
            context = this,
            rom = rom,
            scope = lifecycleScope,
            isFreshStart = freshStart,
            streamedRomPath = streamedPath,
        )
        controller.attachChoreographer()
        controller.framePacer.displayRefreshHz = resolveDisplayRefreshHz()

        val cfg = MegaPrefs.coreConfigState.value
        surfaceBridge = EmulatorSurfaceBridge(
            context = this,
            customVulkanDriverPath = cfg.customVulkanDriverPath,
            onVulkanFallbackToGles = {
                runOnUiThread {
                    controller.useVulkanState.value = false
                    surfaceBridge.glView?.let { gl -> gl.post { runCatching { gl.onResume() }; runCatching { gl.requestRender() } } }
                    controller.showToast(getString(R.string.vid_vk_not_supported))
                }
            },
            onCustomDriverReverted = {
                MegaPrefs.updateCoreConfig { it.copy(customVulkanDriverPath = "") }
                controller.showToast("Custom Vulkan driver reverted to system driver")
            },
        )
        controller.surfaceBridge = surfaceBridge

        inputBridge = EmulatorInputBridge(
            context = this,
            onTogglePauseMenu = ::togglePauseFromInput,
            onHotkeyAction = ::handlePhysicalHotkey,
            onPlayerMaskChanged = { p, m, tm -> controller.setPhysicalPlayerMasks(p, m, tm) },
            onGamepadPresenceChanged = { present -> controller.gamepadConnectedState.value = present },
            onBackRequested = { onBackPressedDispatcher.onBackPressed() },
        )
        inputBridge.rebuildFastInputCache()
        inputBridge.registerInputDeviceListener()

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    handleEmulatorBackPressed()
                }
            },
        )

        motionAndThermal = EmulatorMotionAndThermal(
            context = this,
            onThermalThrottleChanged = { throttled -> controller.setThermalThrottle(throttled) },
        )
        motionAndThermal.registerThermalListener()

        // Ensure compiler branding reference & config sync are initialized on core boot
        val brandTag = NativeCore.CORE_BRAND_NAME
        if (brandTag.isNotEmpty()) {
            controller.bootNativeCore()
        }

        setContent {
            StormWatermelonTheme {
                ProvideStormTvMode {
                    focusManagerRef = LocalFocusManager.current
                    EmulatorScreenHost(
                        controller = controller,
                        surfaceBridge = surfaceBridge,
                        shaderSource = shaderSource,
                        onPickSoftPatch = { softPatchPicker.launch(arrayOf("*/*")) },
                        onPickSegaCdDisc = { cdDiscPicker.launch(arrayOf("*/*")) },
                        onImportCustomBezel = { sys ->
                            pendingBezelSystem = sys
                            customBezelPicker.launch(arrayOf("image/*"))
                        },
                        onResumeFromPause = {
                            inputBridge.rebuildFastInputCache()
                            controller.setPaused(false)
                        },
                        onExitToLibrary = {
                            controller.performAutoSaveIfAllowed()
                            finish()
                        },
                    )
                }
            }
        }
    }

    private fun togglePauseFromInput() {
        val nextPaused = !controller.isPausedState.value
        if (nextPaused) {
            inputBridge.clearAllPressed()
        } else {
            inputBridge.rebuildFastInputCache()
        }
        controller.setPaused(nextPaused)
    }

    private fun handleEmulatorBackPressed() {
        if (!::controller.isInitialized) return
        when (resolvePauseBackDecision(controller.isPausedState.value)) {
            PauseBackDecision.DISMISS_SUB_MODAL -> Unit
            PauseBackDecision.RESUME_GAMEPLAY -> {
                inputBridge.rebuildFastInputCache()
                controller.setPaused(false)
            }
            PauseBackDecision.OPEN_PAUSE_MENU -> {
                inputBridge.clearAllPressed()
                controller.setPaused(true)
            }
        }
    }

    private fun handlePhysicalHotkey(action: PhysicalAction, pressed: Boolean) {
        val cfg = MegaPrefs.coreConfigState.value
        when (action) {
            PhysicalAction.FAST_FORWARD -> {
                if (FastForwardMode.fromPrefValue(cfg.fastForwardMode) == FastForwardMode.HOLD) {
                    controller.setFastForward(pressed)
                } else if (pressed) {
                    controller.toggleFastForward()
                }
            }
            PhysicalAction.HOLD_FAST_FORWARD -> controller.setFastForward(pressed)
            PhysicalAction.REWIND -> controller.setRewindActive(pressed)
            PhysicalAction.SLOW_MOTION -> if (pressed) controller.toggleSlowMotion()
            PhysicalAction.FRAME_ADVANCE -> if (pressed) controller.requestFrameAdvance()
            PhysicalAction.QUICK_SAVE -> if (pressed) controller.saveSlot(controller.activeSlotState.intValue)
            PhysicalAction.QUICK_LOAD -> if (pressed) controller.loadSlot(controller.activeSlotState.intValue)
            PhysicalAction.SAVE_SLOT_PREV -> if (pressed) {
                val next = if (controller.activeSlotState.intValue <= 1) 10 else controller.activeSlotState.intValue - 1
                controller.activeSlotState.intValue = next
                MegaPrefs.setActiveQuickSlot(next)
                controller.showToast(getString(R.string.pause_quick_slot_fmt, next))
            }
            PhysicalAction.SAVE_SLOT_NEXT -> if (pressed) {
                val next = if (controller.activeSlotState.intValue >= 10) 1 else controller.activeSlotState.intValue + 1
                controller.activeSlotState.intValue = next
                MegaPrefs.setActiveQuickSlot(next)
                controller.showToast(getString(R.string.pause_quick_slot_fmt, next))
            }
            PhysicalAction.TAKE_SCREENSHOT -> if (pressed) controller.takeScreenshot()
            PhysicalAction.OPEN_MENU, PhysicalAction.PAUSE_TOGGLE -> if (pressed) {
                controller.setPaused(!controller.isPausedState.value)
            }
            PhysicalAction.TOGGLE_SOFT_INPUT -> if (pressed) {
                MegaPrefs.updateCoreConfig { it.copy(showTouchControls = !it.showTouchControls) }
            }
            PhysicalAction.SCREEN_VIEW_LOCK -> if (pressed) {
                val next = !cfg.screenViewLocked
                MegaPrefs.updateCoreConfig { it.copy(screenViewLocked = next) }
                controller.showToast(getString(if (next) R.string.screen_view_locked_toast else R.string.screen_view_unlocked_toast))
            }
            PhysicalAction.LOCK_ROTATION -> if (pressed) {
                val next = when (MegaPrefs.getAppOrientation()) {
                    AppOrientation.PORTRAIT -> AppOrientation.LANDSCAPE
                    AppOrientation.LANDSCAPE -> AppOrientation.AUTO
                    AppOrientation.AUTO -> AppOrientation.LANDSCAPE
                }
                AppOrientationManager.applyAll(next)
                val labelRes = when (next) {
                    AppOrientation.AUTO -> R.string.app_orientation_auto
                    AppOrientation.PORTRAIT -> R.string.app_orientation_portrait
                    AppOrientation.LANDSCAPE -> R.string.app_orientation_landscape
                }
                controller.showToast(getString(labelRes))
            }
            PhysicalAction.CYCLE_LAYOUT -> if (pressed) {
                val presets = listOf(
                    OverlayLayoutPreset.CLASSIC_HANDHELD,
                    OverlayLayoutPreset.WIDE_GRIP,
                    OverlayLayoutPreset.COMPACT_MINIMAL,
                    OverlayLayoutPreset.FLOATING_GLASS,
                )
                val sys = controller.rom.consoleSystem
                val cur = OverlayLayoutPreset.fromKey(MegaPrefs.overlayStateFor(sys).value.layoutPreset)
                val next = presets[(presets.indexOf(cur) + 1) % presets.size]
                MegaPrefs.updateOverlayProfile(sys) { it.copy(layoutPreset = next.key) }
                val labelRes = when (next) {
                    OverlayLayoutPreset.CLASSIC_HANDHELD -> R.string.preset_classic_handheld
                    OverlayLayoutPreset.WIDE_GRIP -> R.string.preset_wide_grip
                    OverlayLayoutPreset.COMPACT_MINIMAL -> R.string.preset_compact_minimal
                    OverlayLayoutPreset.FLOATING_GLASS -> R.string.preset_floating_glass
                    OverlayLayoutPreset.CUSTOM -> R.string.screen_preset_custom
                }
                controller.showToast(getString(labelRes))
            }
            PhysicalAction.RESET_ROM -> if (pressed) controller.restartCore()
            else -> Unit
        }
    }

    private fun resolveDisplayRefreshHz(): Float = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display?.refreshRate ?: 60f
        } else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay?.refreshRate ?: 60f
        }
    }.getOrDefault(60f)

    override fun onResume() {
        super.onResume()
        AppThemeManager.applyImmersiveFullscreen(this)
        if (::surfaceBridge.isInitialized) {
            val latestDrv = MegaPrefs.coreConfigState.value.customVulkanDriverPath
            if (surfaceBridge.updateVulkanDriverIfChanged(latestDrv) && ::controller.isInitialized && controller.useVulkanState.value) {
                surfaceBridge.vulkanReady.set(false)
            }
            surfaceBridge.glView?.let { gl -> gl.post { runCatching { gl.onResume() } } }
        }
        if (::inputBridge.isInitialized) inputBridge.rebuildFastInputCache()
        if (::controller.isInitialized) controller.onActivityResume()
        if (::motionAndThermal.isInitialized) {
            val cfg = MegaPrefs.coreConfigState.value
            motionAndThermal.registerSensors(cfg.depth3dMode == NativeCore.DEPTH_3D_GYRO_PARALLAX && !cfg.consoleSkinEnabled)
        }
    }

    override fun onPause() {
        super.onPause()
        if (::motionAndThermal.isInitialized) motionAndThermal.unregisterSensors()
        if (::surfaceBridge.isInitialized) surfaceBridge.glView?.onPause()
        if (::controller.isInitialized) controller.onActivityPause()
    }

    override fun onDestroy() {
        if (::inputBridge.isInitialized) {
            inputBridge.unregisterInputDeviceListener()
        }
        if (::motionAndThermal.isInitialized) {
            motionAndThermal.unregisterSensors()
            motionAndThermal.unregisterThermalListener()
        }
        if (::controller.isInitialized) controller.shutdown()
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) if (!isSoftwareKeyboardVisible(window?.decorView)) AppThemeManager.applyImmersiveFullscreen(this)
    }

    @SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (isSoftwareKeyboardVisible(window?.decorView) && event.keyCode != KeyEvent.KEYCODE_BUTTON_B) {
            return super.dispatchKeyEvent(event)
        }
        if (::controller.isInitialized && ::inputBridge.isInitialized) {
            if (inputBridge.handleKeyEvent(event, controller.isPausedState.value)) return true
        }
        return tvDispatcher.dispatchKeyEvent(event) { super.dispatchKeyEvent(it) }
    }

    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        if (isSoftwareKeyboardVisible(window?.decorView)) {
            return super.dispatchGenericMotionEvent(ev)
        }
        if (::controller.isInitialized && ::inputBridge.isInitialized && !controller.isPausedState.value) {
            if (inputBridge.handleGenericMotionEvent(ev, false)) return true
        }
        return tvDispatcher.dispatchGenericMotionEvent(ev) { super.dispatchGenericMotionEvent(it) }
    }
}

@Composable
private fun EmulatorScreenHost(
    controller: EmulatorController,
    surfaceBridge: EmulatorSurfaceBridge,
    shaderSource: String,
    onPickSoftPatch: () -> Unit,
    onPickSegaCdDisc: () -> Unit,
    onImportCustomBezel: (ConsoleSystem) -> Unit,
    onResumeFromPause: () -> Unit,
    onExitToLibrary: () -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val layoutDir = LocalLayoutDirection.current
    val isTv = LocalIsTvMode.current || StormTvMode.isTv(context)
    val colors = watermelon

    val perGameOv = remember(controller.rom) { controller.perGameOverrides }
    val rawCfg by MegaPrefs.coreConfigState
    val system = controller.rom.consoleSystem
    val rawOverlayProfile by MegaPrefs.overlayStateFor(system)
    val cfg = remember(rawCfg, perGameOv) { perGameOv.applyCoreConfig(rawCfg) }
    val overlayProfile = remember(rawOverlayProfile, perGameOv) { perGameOv.applyOverlay(rawOverlayProfile) }
    val skinKey by MegaPrefs.skinStateFor(system)
    val skinDimming by MegaPrefs.skinDimmingStateFor(system)
    val autoOrient by MegaPrefs.autoSkinBezelState

    val activeSkin = remember(skinKey, cfg.consoleSkinEnabled, system) {
        if (cfg.consoleSkinEnabled) MegaSkinId.fromKey(skinKey, system) else MegaSkinId.NONE
    }
    val bezelCutout by controller.activeBezelCutoutState

    LaunchedEffect(rawCfg, rawOverlayProfile) {
        controller.applyConfigNow()
    }

    val cutout = WindowInsets.displayCutout
    val safeL = cutout.getLeft(density, layoutDir).toFloat()
    val safeR = cutout.getRight(density, layoutDir).toFloat()
    val safeT = cutout.getTop(density).toFloat()
    val safeB = cutout.getBottom(density).toFloat()

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        val fullW = constraints.maxWidth.coerceAtLeast(64)
        val fullH = constraints.maxHeight.coerceAtLeast(64)
        val isLand = fullW > fullH
        val screenCfg = if (isLand) overlayProfile.landscapeScreen else overlayProfile.portraitScreen
        val effectiveActiveSkin = perGameOv.resolveSkin(skinKey, rawCfg.consoleSkinEnabled, autoOrient, isLand, system)
        val effectiveBezelCutout = if (effectiveActiveSkin == MegaSkinId.NONE) bezelCutout else null

        val playfield = remember(
            fullW, fullH, system, activeSkin, cfg.aspectMode,
            controller.nativeVideoWState.intValue, controller.nativeVideoHState.intValue,
            screenCfg, safeL, safeT, safeR, safeB, density.density, bezelCutout,
        ) {
            PlayfieldLayoutSolver.solve(
                containerW = fullW,
                containerH = fullH,
                system = system,
                skinId = effectiveActiveSkin,
                aspectMode = cfg.aspectMode,
                nativeW = controller.nativeVideoWState.intValue,
                nativeH = controller.nativeVideoHState.intValue,
                customScreen = screenCfg,
                safeLeftPx = safeL,
                safeTopPx = safeT,
                safeRightPx = safeR,
                safeBottomPx = safeB,
                densityPx = density.density,
                bezelCutout = effectiveBezelCutout,
            )
        }

        val renderParams = SurfaceRenderParams(
            nativeHandle = controller.nativeHandle,
            viewportRect = playfield.gameRect,
            surfaceWidth = fullW,
            surfaceHeight = fullH,
            displayMode = if (overlayProfile.retroArchShaderPath.isBlank()) cfg.videoFilter else overlayProfile.shaderOverlay,
            rotationDeg = screenCfg.rotationDeg,
            ghosting = (cfg.lcdGhosting.coerceIn(0, 100) / 100f),
            ccStrength = if (cfg.colorCorrectionMode != NativeCore.CC_DISABLED) 1f else 0f,
            integerScaling = cfg.aspectMode == 1 || screenCfg.screenPreset == 1,
        )
        controller.renderParamsProvider = { renderParams }

        // 1. Hardware-accelerated GPU Surface (Vulkan or GLES 3->2 fallback)
        EmulatorSurfaceHost(
            useVulkan = controller.useVulkanState.value,
            shaderSource = shaderSource,
            bridge = surfaceBridge,
            paramsProvider = { renderParams },
        )

        // 2. Async 4K Bezel Overlay (mutually exclusive with 3D Console Skin)
        if (effectiveActiveSkin == MegaSkinId.NONE) {
            ConsoleBezelOverlayView(
                system = system,
                profile = overlayProfile,
                screenRect = playfield.gameRect,
            )
        }

        // 3. 3D Sega Hardware Console Skin Overlay
        if (effectiveActiveSkin != MegaSkinId.NONE) {
            ConsoleSkinOverlayView(
                skinId = effectiveActiveSkin,
                screenRect = playfield.gameRect,
                dimmingPercent = skinDimming,
                system = system,
            )
        }

        // 4. Virtual Gamepad Overlay (auto-hidden on Android TV & when physical gamepad hides touch)
        val hideForGamepad = controller.gamepadConnectedState.value && cfg.hideTouchOnGamepad
        val showOverlay = !isTv && cfg.showTouchControls && (!hideForGamepad || cfg.keepHotkeysOnGamepad)
        if (showOverlay && controller.isReadyState.value) {
            VirtualGamepadOverlay(
                system = system,
                profile = overlayProfile,
                sixButtonPad = cfg.sixButtonPad,
                skinId = effectiveActiveSkin,
                aspectMode = cfg.aspectMode,
                bezelCutout = effectiveBezelCutout,
                safeLeftPx = safeL,
                safeTopPx = safeT,
                safeRightPx = safeR,
                safeBottomPx = safeB,
                fastForwardActive = controller.fastForwardActiveState.value,
                fastForwardSpeed = controller.fastForwardSpeedState.floatValue,
                rewindActive = controller.rewindActiveState.value,
                rewindSpeed = controller.rewindSpeedState.floatValue,
                showOnlyHotkeys = hideForGamepad && cfg.keepHotkeysOnGamepad,
                onTouchMaskChanged = { m, tm -> controller.setTouchMasks(m, tm) },
                onP2AuxMaskChanged = { p2m -> controller.setTouchP2AuxMask(p2m) },
                onPicoPenChanged = { nx, ny, p, pad -> controller.setPicoPen(nx, ny, p, pad) },
                onPicoPageDelta = { d -> controller.turnPicoPage(d) },
                onKeyboardKeyEvent = { sc, pr -> controller.sendKeyboardKey(sc, pr) },
                onMenuClick = { controller.setPaused(true) },
                onRewindHoldChanged = { held -> controller.setRewindActive(held) },
                onSelectRewindSpeed = { speed -> controller.selectRewindSpeed(speed) },
                onFastForwardClick = { controller.toggleFastForward() },
                onFastForwardHoldChanged = { active -> controller.setFastForward(active) },
                onSelectFastForwardSpeed = { speed -> controller.selectFastForwardSpeed(speed) },
                onQuickSave = { controller.saveSlot(controller.activeSlotState.intValue) },
                onQuickLoad = { controller.loadSlot(controller.activeSlotState.intValue) },
                onScreenshot = { controller.takeScreenshot() },
                onCycleLeftControlMode = {
                    val cur = overlayProfile.effectiveLeftControlMode(system)
                    val next = SystemOverlayProfile.nextLeftControlMode(system, cur)
                    MegaPrefs.updateOverlayProfile(system) {
                        it.copy(leftControlMode = next, useAnalogStick = next != 0)
                    }
                },
                onRightStickHotkey = { dir ->
                    when (dir) {
                        0 -> controller.saveSlot(controller.activeSlotState.intValue)
                        1 -> controller.toggleFastForward()
                        2 -> controller.loadSlot(controller.activeSlotState.intValue)
                        3 -> controller.takeScreenshot()
                    }
                },
            )
        }

        // 5. Floating FPS badge (default OFF), Netplay pill, RA banners, and Toast notifications
        EmulatorFpsAndBanners(
            showFpsCounter = cfg.showFpsCounter,
            fpsPosition = cfg.fpsCounterPosition,
            currentFpsProvider = { controller.currentFpsState.floatValue },
            frameTimeMsProvider = { controller.frameTimeMsState.floatValue },
            netplayStatus = controller.netplayStatusState.value,
            toastMessage = controller.toastMessageState.value,
            raBridge = controller.raBridge,
        )

        // 6. Boot spinner or error overlay
        if (!controller.isReadyState.value) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xDD070A12)),
            ) {
                val err = controller.bootErrorState.value
                if (err != null) {
                    Text(
                        text = err,
                        color = colors.red,
                        fontFamily = SpaceGrotesk,
                        fontSize = 15.sp,
                        modifier = Modifier.padding(24.dp),
                    )
                } else {
                    CircularProgressIndicator(color = colors.green)
                }
            }
        }


                    // Wave 2: Floating In-Game SGW Walkthrough Overlay (never pauses gameplay)
                    StormWalkthroughHudHost(
                        gameTitle = controller.rom.displayTitle,
                        platformName = "Mega Drive",
                        sgwPlatformId = 229,
                        isRaHardcore = false,
                        onApplyCheat = null,
                    )

        // 7. Pause Menu Overlay with Sega Hardware Controls & TV focus navigation
        if (controller.isPausedState.value) {
            PauseMenuOverlay(
                controller = controller,
                rom = controller.rom,
                onResume = onResumeFromPause,
                onPickSoftPatch = onPickSoftPatch,
                onPickSegaCdDisc = onPickSegaCdDisc,
                onImportCustomBezel = onImportCustomBezel,
                onExitToLibrary = onExitToLibrary,
            )
        }
    }
}
