package com.stormmega.emulator.ui.emulator

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.graphics.Bitmap
import android.net.Uri
import android.view.Choreographer
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import com.stormmega.emulator.R
import com.stormmega.emulator.data.MegaBiosManager
import com.stormmega.emulator.data.MegaPrefs
import com.stormmega.emulator.data.RomRepository
import com.stormmega.emulator.model.CheatItem
import com.stormmega.emulator.model.RomEntry
import com.stormmega.emulator.ui.emulator.skin.BezelCutoutSpec
import com.stormmega.emulator.ui.emulator.skin.BezelRepository
import com.stormmega.emulator.ui.emulator.skin.SystemBezelStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ru.stormgames.mega.NativeCore
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Modular Sega Emulation Runtime Controller:
 * - Dynamic NTSC/PAL FPS FramePacer (MEGA-028, MEGA-029).
 * - Crash-safe Auto-Save on Exit, Auto-Load on Start, and Periodic Auto-Save timer (MEGA-017).
 * - Real Netplay frame sync & state sync (MEGA-052, MEGA-060).
 * - Sega CD multi-disc swap & lastDiscIndex persistence (MEGA-070), Lock-On, 3/6-btn toggle,
 *   Port 1/2 peripherals (MEGA-072), Pico pen/page, SC-3000/TeraDrive keyboard.
 */
class EmulatorController(
    private val context: Context,
    val rom: RomEntry,
    private val scope: CoroutineScope,
    private val isFreshStart: Boolean,
    private val streamedRomPath: String? = null,
) {
    val perGameOverrides: PerGameRuntimeOverrides = PerGameRuntimeOverrides.load(context, rom)
    val coreLock = Any()
    val framePacer = EmulatorFramePacer()
    val saveManager = EmulatorSaveStateManager(context, rom)
    val netplayBridge = EmulatorNetplayBridge()
    val raBridge = EmulatorRaBridge(
        scope = scope,
        handleProvider = { nativeHandle },
        coreLock = coreLock,
        onToast = ::showToast,
    )

    @Volatile
    var nativeHandle: Long = 0L
        private set

    @Volatile
    var activeRomPath: String = ""
        private set

    val isReadyState = mutableStateOf(false)
    val bootErrorState = mutableStateOf<String?>(null)
    val isPausedState = mutableStateOf(false)
    val fastForwardActiveState = mutableStateOf(false)
    val fastForwardSpeedState = mutableFloatStateOf(MegaPrefs.coreConfigState.value.fastForwardMultiplier)
    val rewindActiveState = mutableStateOf(false)
    val rewindSpeedState = mutableFloatStateOf(MegaPrefs.coreConfigState.value.rewindSpeedMultiplier.coerceIn(0.5f, 4.0f))
    val activeVirtualPortState = mutableIntStateOf(0)
    val slowMotionActiveState = mutableStateOf(false)
    val currentFpsState = mutableFloatStateOf(0f)
    val frameTimeMsState = mutableFloatStateOf(0f)
    val toastMessageState = mutableStateOf<String?>(null)
    val activeSlotState = mutableIntStateOf(MegaPrefs.getActiveQuickSlot())
    val cheatsState = mutableStateOf<List<CheatItem>>(emptyList())
    val saveSlotsState = mutableStateOf<List<SaveSlotInfo>>(emptyList())
    val cdDiscInfoState = mutableStateOf<IntArray?>(null)
    val netplayStatusState = mutableStateOf(NativeCore.NetplayStatusInfo())
    val nativeVideoWState = mutableIntStateOf(rom.consoleSystem.nativeWidth)
    val nativeVideoHState = mutableIntStateOf(rom.consoleSystem.nativeHeight)
    val useVulkanState = mutableStateOf(MegaPrefs.coreConfigState.value.graphicsBackend == 1 && NativeCore.nativeIsVulkanSupported())
    val gamepadConnectedState = mutableStateOf(false)
    val activeBezelCutoutState = mutableStateOf<BezelCutoutSpec?>(null)

    private val running = AtomicBoolean(false)
    private val destroyed = AtomicBoolean(false)
    @Volatile private var thermalThrottle = false
    @Volatile private var frameAdvanceRequested = false
    @Volatile private var touchKeyMask = 0
    @Volatile private var touchTurboMask = 0
    @Volatile private var touchP2AuxMask = 0
    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile private var rewindStepAccum = 0f
    private var ffFrameAccum = 0f
    private val physicalKeyMasks = IntArray(4)
    private val physicalTurboMasks = IntArray(4)
    private val combinedMasksScratch = IntArray(4)

    @Volatile var surfaceBridge: EmulatorSurfaceBridge? = null
    @Volatile var renderParamsProvider: (() -> SurfaceRenderParams)? = null

    private var emuThread: Thread? = null
    private var toastJob: Job? = null
    private var sessionStartMs = System.currentTimeMillis()
    val sessionStartEpochMs: Long get() = sessionStartMs
    private var lastAutoSaveMs = sessionStartMs
    private var lastSramFlushMs = sessionStartMs
    private var turboFrameCounter = 0
    private var choreographer: Choreographer? = null

    fun attachChoreographer() {
        mainHandler.post { choreographer = runCatching { Choreographer.getInstance() }.getOrNull() }
    }

    fun setThermalThrottle(throttled: Boolean) { thermalThrottle = throttled }

    fun refreshBezelCutout() {
        val style = SystemBezelStyle.fromKey(perGameOverrides.applyBezel(MegaPrefs.getOverlayProfile(rom.consoleSystem).bezelStyle))
        activeBezelCutoutState.value = if (style != SystemBezelStyle.NONE && style != SystemBezelStyle.CUSTOM) {
            BezelRepository.getCutoutSpec(context, style.key)
        } else null
    }

    fun bootNativeCore() {
        scope.launch(Dispatchers.IO) {
            // MEGA-036: Register shader/pipeline cache dir ONCE before any GLES/Vulkan surface init!
            NativeCore.nativeSetCacheDir(context.cacheDir.absolutePath)
            MegaBiosManager.ensureBundledBiosExtracted(context)
            refreshBezelCutout()

            val streamedFile = streamedRomPath?.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.isFile }
            val materialized = streamedFile ?: RomRepository.materializeRomToCache(context, rom)
            if (materialized == null || !materialized.isFile) {
                bootErrorState.value = context.getString(R.string.toast_unsupported_rom)
                return@launch
            }
            activeRomPath = materialized.absolutePath

            val handle = NativeCore.nativeCreate()
            if (handle == 0L) {
                bootErrorState.value = context.getString(R.string.toast_unsupported_rom)
                return@launch
            }
            nativeHandle = handle

            val cfg = MegaPrefs.coreConfigState.value
            val profile = MegaPrefs.getOverlayProfile(rom.consoleSystem)
            val raHardcore = MegaPrefs.isRaEnabled() && MegaPrefs.isRaHardcore()
            val softPatchFile = if (!raHardcore && rom.softPatchUri.isNotBlank()) {
                runCatching {
                    RomRepository.materializeUriToCache(context, Uri.parse(rom.softPatchUri), "patch")
                }.getOrNull()
            } else {
                null
            }

            synchronized(coreLock) {
                EmulatorCoreConfigSync.syncAll(
                    context = context,
                    nativeHandle = handle,
                    rom = rom,
                    cfg = cfg,
                    overlayProfile = profile,
                    raHardcoreActive = raHardcore,
                    audioMutedEffective = shouldMuteAudio(),
                )
                val loadRc = NativeCore.nativeLoadRomFile(handle, activeRomPath)
                if (loadRc != 0) {
                    NativeCore.nativeDestroy(handle)
                    nativeHandle = 0L
                    bootErrorState.value = context.getString(R.string.toast_unsupported_rom)
                    return@launch
                }

                // Restore soft patch if configured (non-hardcore only)
                if (softPatchFile != null) {
                    runCatching {
                        NativeCore.nativeApplyPatchFile(handle, softPatchFile.absolutePath)
                    }
                }

                // Restore persistent Sega CD disc selection if saved (MEGA-070)
                if (rom.consoleSystem.isCdSystem) {
                    val savedDisc = saveManager.getLastDiscPath()
                    if (!savedDisc.isNullOrBlank() && savedDisc != activeRomPath && File(savedDisc).isFile) {
                        NativeCore.nativeCdSwapDisc(handle, savedDisc)
                    }
                    cdDiscInfoState.value = NativeCore.nativeCdGetDiscInfo(handle)
                }

                // Load SRAM battery save
                saveManager.loadSram(handle)

                // MEGA-017: Auto-Load on Start (when enabled, not RA Hardcore, and not explicit fresh start)
                if (cfg.autoLoadOnStart && !raHardcore && !isFreshStart) {
                    saveManager.loadState(handle, EmulatorSaveStateManager.AUTO_SAVE_SLOT)
                }

                // Load cheats (non-hardcore only)
                val romKey = RomRepository.getRomStorageKey(rom)
                val savedCheats = MegaPrefs.getCheatsForRom(romKey)
                cheatsState.value = savedCheats
                if (!raHardcore && perGameOverrides.areCheatsEnabled()) applyCheatsLocked(handle, savedCheats) else NativeCore.nativeCheatsClear(handle)

                // Query exact NTSC/PAL native FPS & video dimensions (MEGA-028)
                val wh = IntArray(2)
                val fps = NativeCore.nativeGetVideoInfo(handle, wh)
                if (fps > 15f) framePacer.updateNativeTimingFromFps(fps)
                if (wh[0] > 0 && wh[1] > 0) {
                    nativeVideoWState.intValue = wh[0]
                    nativeVideoHState.intValue = wh[1]
                }

                NativeCore.nativeAudioStart(handle)
                val initCfg = perGameOverrides.applyCoreConfig(MegaPrefs.coreConfigState.value)
                runCatching { NativeCore.nativeSetAudioLatencyMs(handle, initCfg.audioLatencyMs.coerceIn(6, 250)) }
                runCatching { NativeCore.nativeSetAudioStereoPanorama(handle, initCfg.audioStereoPanorama.coerceIn(0, 12)) }
                NativeCore.nativeAudioPause(false)
            }

            saveSlotsState.value = saveManager.listSaveSlots()
            sessionStartMs = System.currentTimeMillis()
            lastAutoSaveMs = sessionStartMs
            lastSramFlushMs = sessionStartMs
            isReadyState.value = true

            raBridge.startSessionForLoadedRom(activeRomPath, rom.platform)
            startEmulationLoop()
        }
    }

    private fun startEmulationLoop() {
        if (!running.compareAndSet(false, true)) return
        val thread = Thread({
            val wh = IntArray(2)
            var fpsFrames = 0
            var fpsWindowStart = System.nanoTime()
            var frameTimeAccumNs = 0L

            while (running.get() && !destroyed.get()) {
                val h = nativeHandle
                if (h == 0L) {
                    java.util.concurrent.locks.LockSupport.parkNanos(5_000_000L)
                    continue
                }

                if (isPausedState.value && !frameAdvanceRequested) {
                    framePacer.resetClock()
                    java.util.concurrent.locks.LockSupport.parkNanos(12_000_000L)
                    continue
                }

                val t0 = System.nanoTime()
                val singleStep = frameAdvanceRequested
                frameAdvanceRequested = false

                // Compute effective turbo & combined key masks
                turboFrameCounter++
                val cfg = MegaPrefs.coreConfigState.value
                val turboHz = cfg.turboRateHz.coerceIn(4, 30)
                val turboPeriod = (framePacer.nativeFps / turboHz.toFloat()).toInt().coerceAtLeast(2)
                val turboOn = (turboFrameCounter % turboPeriod) < (turboPeriod / 2)

                EmulatorInputRouting.combinePlayerMasks(
                    activeVirtualPortState.intValue, touchKeyMask, touchTurboMask, touchP2AuxMask,
                    physicalKeyMasks, physicalTurboMasks, turboOn, combinedMasksScratch,
                )
                val p1Mask = combinedMasksScratch[0]

                synchronized(coreLock) {
                    if (!netplayBridge.isActive() || netplayBridge.latestStatus.mode == NativeCore.NETPLAY_MODE_LOCAL) {
                        NativeCore.nativeSetKeys(h, p1Mask)
                        for (p in 1 until 4) {
                            NativeCore.nativeSetPlayerKeys(h, p, combinedMasksScratch[p])
                        }
                    }

                    // MEGA-052/060: Real Netplay per-frame input exchange & state sync
                    netplayBridge.tickFrame(h, p1Mask)

            if (rewindActiveState.value && !raBridge.hardcoreActiveState.value) {
                NativeCore.nativeSetRewindActive(h, true)
                val (steps, rem) = EmulatorInputRouting.computeRewindStepBatch(rewindStepAccum, rewindSpeedState.floatValue, cfg.rewindInterval)
                rewindStepAccum = rem
                var bufferEmptied = NativeCore.nativeRewindAvailableFrames(h) <= 0
                if (!bufferEmptied) {
                    for (s in 0 until steps) {
                        if (NativeCore.nativeRewindStep(h) != 0) {
                            bufferEmptied = true
                            break
                        }
                    }
                    if (!bufferEmptied && NativeCore.nativeRewindAvailableFrames(h) <= 0) {
                        bufferEmptied = true
                    }
                }
                if (bufferEmptied) {
                    rewindStepAccum = 0f
                    mainHandler.post { rewindActiveState.value = false }
                    NativeCore.nativeSetRewindActive(h, false)
                    NativeCore.nativeFlushRewindAudio(h)
                }
            } else {
                rewindStepAccum = 0f; NativeCore.nativeSetRewindActive(h, false)
                val ffSteps = if (fastForwardActiveState.value && !singleStep) {
                    val spd = fastForwardSpeedState.floatValue
                    when {
                        spd <= 0f || spd >= 10f -> 16
                        spd < 1.0f -> { ffFrameAccum = 0f; 1 }
                        else -> {
                            ffFrameAccum += spd.coerceIn(1.0f, 6.0f)
                            ffFrameAccum.toInt().coerceIn(1, 6).also { ffFrameAccum -= it.toFloat() }
                        }
                    }
                } else { ffFrameAccum = 0f; 1 }
                repeat(ffSteps) { NativeCore.nativeRunFrame(h) }
            }

                    // Track dynamic Sega resolution & NTSC/PAL timing switches
                    if (turboFrameCounter % 30 == 0) {
                        val fps = NativeCore.nativeGetVideoInfo(h, wh)
                        if (fps > 15f) framePacer.updateNativeTimingFromFps(fps)
                        if (wh[0] > 0 && wh[1] > 0 && (wh[0] != nativeVideoWState.intValue || wh[1] != nativeVideoHState.intValue)) {
                            val nw = wh[0]; val nh = wh[1]
                            mainHandler.post { nativeVideoWState.intValue = nw; nativeVideoHState.intValue = nh }
                        }
                    }
                }

                // Trigger lock-free GPU presentation (GLES requestRender / Vulkan render)
                val bridge = surfaceBridge
                if (useVulkanState.value) {
                    val params = renderParamsProvider?.invoke()
                    if (bridge != null && params != null) {
                        bridge.renderVulkanFrame(params)
                    }
                } else {
                    bridge?.requestGlesRender()
                }

                val elapsedNs = System.nanoTime() - t0
                frameTimeAccumNs += elapsedNs
                fpsFrames++

                val nowNs = System.nanoTime()
                if (nowNs - fpsWindowStart >= 500_000_000L) {
                    val secs = (nowNs - fpsWindowStart) / 1_000_000_000.0
                    val fpsNow = (fpsFrames / secs).toFloat()
                    val ftNow = (frameTimeAccumNs / fpsFrames.coerceAtLeast(1)) / 1_000_000f
                    val npNow = netplayBridge.latestStatus
                    mainHandler.post { currentFpsState.floatValue = fpsNow; frameTimeMsState.floatValue = ftNow; netplayStatusState.value = npNow }
                    fpsFrames = 0
                    frameTimeAccumNs = 0L
                    fpsWindowStart = nowNs
                }

                // Periodic SRAM flush (every 15s) & MEGA-017 Periodic Auto-Save timer
                val nowMs = System.currentTimeMillis()
                if (nowMs - lastSramFlushMs >= 15_000L) {
                    lastSramFlushMs = nowMs
                    synchronized(coreLock) { saveManager.saveSramAtomic(h, onlyIfDirty = true) }
                }
                val periodicMin = cfg.periodicAutoSaveMin
                if (periodicMin > 0 && !raBridge.hardcoreActiveState.value &&
                    nowMs - lastAutoSaveMs >= periodicMin * 60_000L
                ) {
                    lastAutoSaveMs = nowMs
                    synchronized(coreLock) { saveManager.saveStateAtomic(h, EmulatorSaveStateManager.AUTO_SAVE_SLOT) }
                }

                if (!singleStep) {
                    val ffSpd = fastForwardSpeedState.floatValue
                    val speed = when {
                        !fastForwardActiveState.value -> 1.0f
                        ffSpd <= 0f || ffSpd >= 10f -> 16.0f
                        ffSpd < 1.0f -> ffSpd.coerceIn(0.25f, 0.99f)
                        else -> 1.0f
                    }
                    framePacer.paceFrame(
                        speedMultiplier = speed,
                        slowMotion = slowMotionActiveState.value,
                        thermalThrottle = thermalThrottle,
                        frameGenEnabled = cfg.frameGenerationEnabled,
                        choreographer = choreographer,
                        useVulkan = useVulkanState.value,
                    )
                }
            }
        }, "storm-mega-emu")
        thread.priority = Thread.MAX_PRIORITY - 1
        emuThread = thread
        thread.start()
    }

    fun applyConfigNow() {
        val h = nativeHandle
        if (h == 0L) return
        val cfg = MegaPrefs.coreConfigState.value
        val profile = MegaPrefs.getOverlayProfile(rom.consoleSystem)
        fastForwardSpeedState.floatValue = cfg.fastForwardMultiplier
        rewindSpeedState.floatValue = cfg.rewindSpeedMultiplier.coerceIn(0.5f, 4.0f)
        refreshBezelCutout()
        synchronized(coreLock) {
            EmulatorCoreConfigSync.syncAll(context, h, rom, cfg, profile, raBridge.hardcoreActiveState.value, shouldMuteAudio())
        }
    }

    fun setTouchMasks(keyMask: Int, turboMask: Int) { touchKeyMask = keyMask; touchTurboMask = turboMask }
    fun setTouchP2AuxMask(p2Mask: Int) { touchP2AuxMask = p2Mask }
    fun setActiveVirtualPort(portIdx: Int) { activeVirtualPortState.intValue = portIdx.coerceIn(0, 1) }

    fun setPhysicalPlayerMasks(playerIdx: Int, mask: Int, turboMask: Int) {
        if (playerIdx in 0..3) {
            physicalKeyMasks[playerIdx] = mask
            physicalTurboMasks[playerIdx] = turboMask
        }
    }

    fun setPicoPen(normX: Float, normY: Float, pressed: Boolean, onPad: Boolean) {
        if (nativeHandle != 0L) NativeCore.nativeSetPicoPen(nativeHandle, normX, normY, pressed, onPad)
    }

    fun turnPicoPage(delta: Int) {
        if (nativeHandle != 0L) NativeCore.nativePicoTurnPage(nativeHandle, delta)
    }

    fun sendKeyboardKey(scancode: Int, pressed: Boolean) {
        if (nativeHandle != 0L) NativeCore.nativeSetKeyboardKey(nativeHandle, scancode, pressed)
    }

    fun setPaused(paused: Boolean) {
        if (paused && rewindActiveState.value) {
            setRewindActive(false)
        }
        isPausedState.value = paused
        if (nativeHandle != 0L) runCatching { NativeCore.nativeAudioPause(paused) }
    }

    fun toggleFastForward(): Boolean = setFastForward(!fastForwardActiveState.value)

    fun setFastForward(enabled: Boolean): Boolean {
        if (enabled && rewindActiveState.value) {
            setRewindActive(false)
        }
        if (fastForwardActiveState.value == enabled) {
            return enabled
        }
        fastForwardActiveState.value = enabled
        val h = nativeHandle
        val mult = if (enabled) fastForwardSpeedState.floatValue else 1.0f
        if (h != 0L) {
            val effMult = if (enabled && (mult <= 0f || mult >= 15.5f)) 16.0f else mult.coerceIn(0.5f, 6.0f)
            runCatching { NativeCore.nativeSetFastForward(h, effMult) }
            applyConfigNow()
        }
        val msg = if (enabled) {
            val lbl = com.stormmega.emulator.ui.emulator.overlay.formatFastForwardSpeedLabel(mult, context.getString(R.string.ff_speed_unlimited))
            "${context.getString(R.string.pause_fast_forward)} $lbl"
        } else context.getString(R.string.toast_ff_off)
        showToast(msg)
        return enabled
    }
    fun selectFastForwardSpeed(speed: Float) {
        fastForwardSpeedState.floatValue = speed
        MegaPrefs.updateCoreConfig { it.copy(fastForwardMultiplier = speed) }
        setFastForward(true)
    }
    fun selectRewindSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 4.0f)
        rewindSpeedState.floatValue = clamped
        MegaPrefs.updateCoreConfig { it.copy(rewindSpeedMultiplier = clamped) }
        showToast(context.getString(R.string.toast_rewind_speed_fmt, com.stormmega.emulator.ui.emulator.overlay.formatRewindSpeedLabel(clamped)))
    }

    fun setRewindActive(active: Boolean) {
        if (active && raBridge.hardcoreActiveState.value) {
            showToast(context.getString(R.string.ra_hardcore_blocked_rewind))
            return
        }
        if (active && fastForwardActiveState.value) {
            setFastForward(false)
        }
        if (active && !MegaPrefs.coreConfigState.value.rewindEnabled) {
            MegaPrefs.updateCoreConfig { it.copy(rewindEnabled = true) }
            applyConfigNow()
        }
        if (active && nativeHandle != 0L && NativeCore.nativeRewindAvailableFrames(nativeHandle) <= 0) {
            rewindActiveState.value = false
            return
        }
        val prev = rewindActiveState.value
        rewindActiveState.value = active
        if (prev && !active && nativeHandle != 0L) {
            runCatching {
                NativeCore.nativeSetRewindActive(nativeHandle, false)
                NativeCore.nativeFlushRewindAudio(nativeHandle)
            }
        }
    }

    fun toggleSlowMotion() { slowMotionActiveState.value = !slowMotionActiveState.value }

    fun requestFrameAdvance() {
        isPausedState.value = true
        frameAdvanceRequested = true
    }

    fun saveSlot(slot: Int) {
        val h = nativeHandle
        if (h == 0L) return
        scope.launch(Dispatchers.IO) {
            val ok = synchronized(coreLock) { saveManager.saveStateAtomic(h, slot) }
            saveSlotsState.value = saveManager.listSaveSlots()
            if (ok) showToast(context.getString(R.string.toast_slot_saved_fmt, slot))
        }
    }

    fun loadSlot(slot: Int) {
        if (raBridge.hardcoreActiveState.value) {
            showToast(context.getString(R.string.ra_hardcore_blocked_load_state))
            return
        }
        val h = nativeHandle
        if (h == 0L) return
        scope.launch(Dispatchers.IO) {
            val ok = synchronized(coreLock) { saveManager.loadState(h, slot) }
            showToast(context.getString(if (ok) R.string.toast_slot_loaded_fmt else R.string.toast_slot_empty_fmt, slot))
        }
    }

    fun deleteSlot(slot: Int) { scope.launch(Dispatchers.IO) { saveManager.deleteSlot(slot); saveSlotsState.value = saveManager.listSaveSlots() } }

    fun takeScreenshot() {
        val h = nativeHandle; if (h == 0L) return
        scope.launch(Dispatchers.IO) {
            val name = synchronized(coreLock) { saveManager.captureAndSaveScreenshot(h) }
            if (name != null) showToast(context.getString(R.string.toast_screenshot_saved_fmt, name))
        }
    }

    fun captureLivePreview(): Bitmap? = if (nativeHandle == 0L) null else synchronized(coreLock) { saveManager.captureLiveFrameBitmap(nativeHandle) }

    fun restartCore() {
        if (nativeHandle == 0L) return
        synchronized(coreLock) { NativeCore.nativeReset(nativeHandle) }
        setPaused(false)
    }

    fun applySoftPatchFromUri(uri: Uri) {
        if (raBridge.hardcoreActiveState.value) { showToast(context.getString(R.string.ra_hardcore_blocked_patch)); return }
        val h = nativeHandle; if (h == 0L) return
        scope.launch(Dispatchers.IO) {
            val file = RomRepository.materializeUriToCache(context, uri, "patch") ?: return@launch
            val rc = synchronized(coreLock) { NativeCore.nativeApplyPatchFile(h, file.absolutePath) }
            if (rc == 0) {
                RomRepository.updateRomInCache(rom.uriString) { it.copy(softPatchUri = uri.toString()) }
                showToast(file.name)
            }
        }
    }

    fun swapSegaCdDiscFromUri(uri: Uri) {
        val h = nativeHandle; if (h == 0L) return
        scope.launch(Dispatchers.IO) {
            val discFile = RomRepository.materializeUriToCache(context, uri, "disc") ?: return@launch
            val rc = synchronized(coreLock) { NativeCore.nativeCdSwapDisc(h, discFile.absolutePath) }
            if (rc == 0) {
                val info = synchronized(coreLock) { NativeCore.nativeCdGetDiscInfo(h) }
                cdDiscInfoState.value = info
                saveManager.saveLastDiscPath(discFile.absolutePath, info?.getOrNull(1) ?: 0)
                showToast(discFile.name)
            }
        }
    }

    fun toggleCdTray() {
        val h = nativeHandle; if (h == 0L) return
        scope.launch(Dispatchers.IO) {
            synchronized(coreLock) {
                val curEjected = (cdDiscInfoState.value?.getOrNull(0) ?: 0) != 0
                NativeCore.nativeCdSetTray(h, !curEjected)
                cdDiscInfoState.value = NativeCore.nativeCdGetDiscInfo(h)
            }
        }
    }

    fun saveAndApplyCheats(updated: List<CheatItem>) {
        cheatsState.value = updated
        MegaPrefs.saveCheatsForRom(RomRepository.getRomStorageKey(rom), updated)
        val h = nativeHandle
        if (h != 0L && !raBridge.hardcoreActiveState.value && perGameOverrides.areCheatsEnabled()) synchronized(coreLock) { applyCheatsLocked(h, updated) }
        else if (h != 0L) synchronized(coreLock) { NativeCore.nativeCheatsClear(h) }
    }

    private fun applyCheatsLocked(h: Long, cheats: List<CheatItem>) {
        NativeCore.nativeCheatsClear(h)
        cheats.forEach { ch -> if (ch.code.isNotBlank()) NativeCore.nativeCheatAdd(h, ch.name, ch.code, ch.enabled) }
    }

    fun performAutoSaveIfAllowed() {
        val h = nativeHandle; if (h == 0L) return
        val cfg = MegaPrefs.coreConfigState.value
        synchronized(coreLock) {
            saveManager.saveSramAtomic(h, onlyIfDirty = false)
            if (cfg.autoSaveOnExit && !raBridge.hardcoreActiveState.value) saveManager.saveStateAtomic(h, EmulatorSaveStateManager.AUTO_SAVE_SLOT)
        }
    }
    fun onActivityPause() { framePacer.resumed = false; if (nativeHandle != 0L) runCatching { NativeCore.nativeAudioPause(true) }; performAutoSaveIfAllowed() }
    fun onActivityResume() { framePacer.resumed = true; if (!isPausedState.value && nativeHandle != 0L) runCatching { NativeCore.nativeAudioPause(false) } }
    fun shutdown() {
        if (!destroyed.compareAndSet(false, true)) return
        running.set(false); raBridge.stop()
        val elapsedSec = ((System.currentTimeMillis() - sessionStartMs) / 1000L).coerceAtLeast(0L)
        if (elapsedSec > 0L) RomRepository.updateRomInCache(rom.uriString) { it.copy(lastPlayedEpochMs = System.currentTimeMillis(), totalPlaySeconds = it.totalPlaySeconds + elapsedSec) }
        val thread = emuThread; emuThread = null; thread?.interrupt()
        Thread({
            runCatching { thread?.join(3500L) }
            val h = nativeHandle
            if (h != 0L) {
                performAutoSaveIfAllowed(); netplayBridge.stop(h)
                synchronized(coreLock) {
                    if (nativeHandle != 0L && (thread == null || !thread.isAlive)) {
                        runCatching { NativeCore.nativeAudioStop() }; runCatching { NativeCore.nativeUnloadRom(h) }; runCatching { NativeCore.nativeDestroy(h) }; nativeHandle = 0L
                    }
                }
            }
        }, "StormMegaTeardown").start()
    }
    fun showToast(msg: String) { toastJob?.cancel(); toastJob = scope.launch { toastMessageState.value = msg; delay(2200L); if (toastMessageState.value == msg) toastMessageState.value = null } }
    private fun shouldMuteAudio(): Boolean { val cfg = MegaPrefs.coreConfigState.value; return cfg.audioMuted || (fastForwardActiveState.value && cfg.muteAudioOnFastForward) }
}
