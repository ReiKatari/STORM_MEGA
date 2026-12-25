package com.stormmega.emulator.ui.emulator

import android.content.Context
import com.stormmega.emulator.data.MegaBiosManager
import com.stormmega.emulator.data.MegaPrefs
import com.stormmega.emulator.data.ShaderRepository
import com.stormmega.emulator.model.ConsoleSystem
import com.stormmega.emulator.model.MegaCoreConfig
import com.stormmega.emulator.model.RomEntry
import com.stormmega.emulator.model.SystemOverlayProfile
import ru.stormgames.mega.NativeCore
import kotlin.math.roundToInt

/**
 * Synchronizes MegaCoreConfig & per-system overlay shader/hardware preferences
 * into the STORM CORE native engine (all Sega audio/video/peripheral/compiler hooks).
 */
object EmulatorCoreConfigSync {

    fun syncAll(
        context: Context,
        nativeHandle: Long,
        rom: RomEntry,
        cfg: MegaCoreConfig,
        overlayProfile: SystemOverlayProfile,
        raHardcoreActive: Boolean,
        audioMutedEffective: Boolean,
    ) {
        if (nativeHandle == 0L) return
        val ov = PerGameRuntimeOverrides.load(context, rom)
        val effCfg = ov.applyCoreConfig(cfg)
        val effOverlay = ov.applyOverlay(overlayProfile)

        val effectiveCore = if (rom.coreOverride >= 0) rom.coreOverride else effCfg.preferredCore
        val effectiveOverclock = if (raHardcoreActive) 100 else effCfg.cpuOverclockPct.coerceIn(50, 400)
        val effectiveRewind = effCfg.rewindEnabled && !raHardcoreActive
        val effectiveRunAhead = if (raHardcoreActive) 0 else effCfg.runAheadFrames.coerceIn(0, 4)
        val biosDir = effCfg.biosDir.ifBlank { MegaBiosManager.bundledBiosDir(context).absolutePath }

        val chVols = FloatArray(6) { idx ->
            effCfg.channelVolumes.getOrElse(idx) { 1f }.coerceIn(0f, 1.5f)
        }
        val masterVol = if (audioMutedEffective) 0f else effCfg.masterVolume.coerceIn(0f, 2.0f)

        val effectiveFilter = if (effOverlay.retroArchShaderPath.isBlank()) {
            effCfg.videoFilter
        } else {
            effOverlay.shaderOverlay
        }

        NativeCore.nativeSetConfig(
            handle = nativeHandle,
            preferredCore = effectiveCore,
            regionOverride = effCfg.regionOverride,
            sixButtonPad = effCfg.sixButtonPad || rom.consoleSystem == ConsoleSystem.SEGA_32X || rom.consoleSystem == ConsoleSystem.NOMAD,
            ym2413FmMode = effCfg.ym2413FmMode,
            overclockPct = effectiveOverclock,
            removeSpriteLimit = effCfg.removeSpriteLimit,
            colorCorrectionMode = effCfg.colorCorrectionMode,
            lcdGhosting = effCfg.lcdGhosting,
            videoFilter = effectiveFilter,
            audioHighpassMode = effCfg.audioHighpassMode,
            audioInterpMode = effCfg.audioInterpMode,
            channelVolumes = chVols,
            masterVolume = masterVol,
            runAheadFrames = effectiveRunAhead,
            rewindEnabled = effectiveRewind,
            rewindBufferMb = effCfg.rewindBufferMb,
            rewindInterval = effCfg.rewindInterval,
            biosDir = biosDir,
            skipBiosIntro = effCfg.skipBiosIntro,
            dynamicRateControl = effCfg.dynamicRateControl,
            drcMaxSkew = effCfg.drcMaxSkew,
        )

        // Sega hardware peripheral ports (Port 1 & Port 2: 3-btn/6-btn/Lightgun/Mouse/Team Player)
        NativeCore.nativeSetPeripheralPort(nativeHandle, 0, mapConfigDeviceToNative(effCfg.port1Device))
        NativeCore.nativeSetPeripheralPort(nativeHandle, 1, mapConfigDeviceToNative(effCfg.port2Device))

        // Sega Video Options: Blargg NTSC, Interlaced deinterlace, LCD filter, Lock-On Cartridge
        val lcdFilterOn = if (rom.consoleSystem == ConsoleSystem.GAME_GEAR && effCfg.lcdGhosting > 0) 1 else 0
        NativeCore.nativeSetVideoOptions(
            handle = nativeHandle,
            blarggNtsc = effCfg.blarggNtscMode.coerceIn(0, 4),
            interlacedMode = effCfg.interlacedMode.coerceIn(0, 2),
            lcdFilter = lcdFilterOn,
            lockOnMode = effCfg.lockOnMode.coerceIn(0, 3),
        )

        // Sega Audio Options: YM2612 / YM2413 FM synth core, preamps, CD-DA & PCM mix
        NativeCore.nativeSetAudioOptions(
            handle = nativeHandle,
            ym2612Core = effCfg.fmCore.coerceIn(0, 2),
            ym2413Core = effCfg.ym2413FmMode.coerceIn(0, 2),
            lowpassPct = 0,
            fmPreampPct = (effCfg.fmVolume * 100f).roundToInt().coerceIn(0, 200),
            psgPreampPct = (effCfg.psgVolume * 100f).roundToInt().coerceIn(0, 200),
            cddaVolPct = (effCfg.cddaVolume * 100f).roundToInt().coerceIn(0, 200),
            pcmVolPct = (effCfg.pcmVolume * 100f).roundToInt().coerceIn(0, 200),
        )

        // Upscaling, Performance, STORM CORE Optimization Profile & STORM COMPILER
        runCatching { NativeCore.nativeSetAudioLatencyMs(nativeHandle, effCfg.audioLatencyMs.coerceIn(6, 250)) }
        runCatching { NativeCore.nativeSetAudioStereoPanorama(nativeHandle, effCfg.audioStereoPanorama.coerceIn(0, 12)) }
        NativeCore.nativeSetUpscale(nativeHandle, effCfg.resolutionScale.coerceIn(1, 4), effCfg.upscaleMode)
        NativeCore.nativeSetPerformance(nativeHandle, effectiveOverclock, effCfg.frameSkip.coerceIn(0, 4))
        NativeCore.nativeSetOptimizationProfile(nativeHandle, MegaPrefs.getEffectiveOptimizationProfile())
        NativeCore.nativeSetCompilerConfig(nativeHandle, effCfg.enableStormCompiler, effCfg.stormCompilerMode)
        NativeCore.nativeSetEmulationThreadTuning(pinBigCores = true, adpfEnabled = true)

        // Post-processing: AMD FSR 1/3, Frame Generation, 3D Depth
        val fsrMode = when (effectiveFilter) {
            NativeCore.FILTER_FSR1 -> 1
            NativeCore.FILTER_FSR3 -> 2
            else -> 0
        }
        val sharpness = (effCfg.fsrSharpness.coerceIn(0, 100) / 100f)
        NativeCore.nativeSetPostProcess(
            fsrMode = fsrMode,
            rcasSharpness = sharpness,
            fsrQuality = effCfg.fsrQualityMode.coerceIn(0, 5),
            frameGenEnabled = effCfg.frameGenerationEnabled && !effCfg.consoleSkinEnabled,
        )
        NativeCore.nativeSetDepth3d(
            mode = if (effCfg.consoleSkinEnabled) NativeCore.DEPTH_3D_OFF else effCfg.depth3dMode.coerceIn(0, 3),
            strength = (effCfg.depth3dStrength.coerceIn(0, 100) / 100f),
        )

        // RetroArch .slangp preset (librashader)
        val slangp = effOverlay.retroArchShaderPath
        val resolvedShader = if (slangp.isNotBlank()) {
            ShaderRepository.resolvePlayableSlangpPath(context, slangp)
        } else {
            ""
        }
        NativeCore.nativeSetRetroArchShader(resolvedShader)
    }

    fun mapConfigDeviceToNative(cfgDevice: Int): Int = when (cfgDevice) {
        0 -> NativeCore.PERIPHERAL_AUTO
        1 -> NativeCore.PERIPHERAL_3BTN
        2 -> NativeCore.PERIPHERAL_6BTN
        3 -> NativeCore.PERIPHERAL_LIGHT_PHASER
        4 -> NativeCore.PERIPHERAL_MENACER
        5 -> NativeCore.PERIPHERAL_JUSTIFIER
        6 -> NativeCore.PERIPHERAL_MOUSE
        7 -> NativeCore.PERIPHERAL_TEAM_PLAYER
        else -> NativeCore.PERIPHERAL_AUTO
    }
}
