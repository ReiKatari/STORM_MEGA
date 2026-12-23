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

        val effectiveCore = if (rom.coreOverride >= 0) rom.coreOverride else cfg.preferredCore
        val effectiveOverclock = if (raHardcoreActive) 100 else cfg.cpuOverclockPct.coerceIn(50, 400)
        val effectiveRewind = cfg.rewindEnabled && !raHardcoreActive
        val effectiveRunAhead = if (raHardcoreActive) 0 else cfg.runAheadFrames.coerceIn(0, 4)
        val biosDir = cfg.biosDir.ifBlank { MegaBiosManager.bundledBiosDir(context).absolutePath }

        val chVols = FloatArray(6) { idx ->
            cfg.channelVolumes.getOrElse(idx) { 1f }.coerceIn(0f, 1.5f)
        }
        val masterVol = if (audioMutedEffective) 0f else cfg.masterVolume.coerceIn(0f, 2.0f)

        val effectiveFilter = if (overlayProfile.retroArchShaderPath.isBlank()) {
            cfg.videoFilter
        } else {
            overlayProfile.shaderOverlay
        }

        NativeCore.nativeSetConfig(
            handle = nativeHandle,
            preferredCore = effectiveCore,
            regionOverride = cfg.regionOverride,
            sixButtonPad = cfg.sixButtonPad || rom.consoleSystem == ConsoleSystem.SEGA_32X || rom.consoleSystem == ConsoleSystem.NOMAD,
            ym2413FmMode = cfg.ym2413FmMode,
            overclockPct = effectiveOverclock,
            removeSpriteLimit = cfg.removeSpriteLimit,
            colorCorrectionMode = cfg.colorCorrectionMode,
            lcdGhosting = cfg.lcdGhosting,
            videoFilter = effectiveFilter,
            audioHighpassMode = cfg.audioHighpassMode,
            audioInterpMode = cfg.audioInterpMode,
            channelVolumes = chVols,
            masterVolume = masterVol,
            runAheadFrames = effectiveRunAhead,
            rewindEnabled = effectiveRewind,
            rewindBufferMb = cfg.rewindBufferMb,
            rewindInterval = cfg.rewindInterval,
            biosDir = biosDir,
            skipBiosIntro = cfg.skipBiosIntro,
            dynamicRateControl = cfg.dynamicRateControl,
            drcMaxSkew = cfg.drcMaxSkew,
        )

        // Sega hardware peripheral ports (Port 1 & Port 2: 3-btn/6-btn/Lightgun/Mouse/Team Player)
        NativeCore.nativeSetPeripheralPort(nativeHandle, 0, mapConfigDeviceToNative(cfg.port1Device))
        NativeCore.nativeSetPeripheralPort(nativeHandle, 1, mapConfigDeviceToNative(cfg.port2Device))

        // Sega Video Options: Blargg NTSC, Interlaced deinterlace, LCD filter, Lock-On Cartridge
        val lcdFilterOn = if (rom.consoleSystem == ConsoleSystem.GAME_GEAR && cfg.lcdGhosting > 0) 1 else 0
        NativeCore.nativeSetVideoOptions(
            handle = nativeHandle,
            blarggNtsc = cfg.blarggNtscMode.coerceIn(0, 4),
            interlacedMode = cfg.interlacedMode.coerceIn(0, 2),
            lcdFilter = lcdFilterOn,
            lockOnMode = cfg.lockOnMode.coerceIn(0, 3),
        )

        // Sega Audio Options: YM2612 / YM2413 FM synth core, preamps, CD-DA & PCM mix
        NativeCore.nativeSetAudioOptions(
            handle = nativeHandle,
            ym2612Core = cfg.fmCore.coerceIn(0, 2),
            ym2413Core = cfg.ym2413FmMode.coerceIn(0, 2),
            lowpassPct = 0,
            fmPreampPct = (cfg.fmVolume * 100f).roundToInt().coerceIn(0, 200),
            psgPreampPct = (cfg.psgVolume * 100f).roundToInt().coerceIn(0, 200),
            cddaVolPct = (cfg.cddaVolume * 100f).roundToInt().coerceIn(0, 200),
            pcmVolPct = (cfg.pcmVolume * 100f).roundToInt().coerceIn(0, 200),
        )

        // Upscaling, Performance, STORM CORE Optimization Profile & STORM COMPILER
        runCatching { NativeCore.nativeSetAudioLatencyMs(nativeHandle, cfg.audioLatencyMs.coerceIn(6, 250)) }
        runCatching { NativeCore.nativeSetAudioStereoPanorama(nativeHandle, cfg.audioStereoPanorama.coerceIn(0, 12)) }
        NativeCore.nativeSetUpscale(nativeHandle, cfg.resolutionScale.coerceIn(1, 4), cfg.upscaleMode)
        NativeCore.nativeSetPerformance(nativeHandle, effectiveOverclock, cfg.frameSkip.coerceIn(0, 4))
        NativeCore.nativeSetOptimizationProfile(nativeHandle, MegaPrefs.getEffectiveOptimizationProfile())
        NativeCore.nativeSetCompilerConfig(nativeHandle, cfg.enableStormCompiler, cfg.stormCompilerMode)
        NativeCore.nativeSetEmulationThreadTuning(pinBigCores = true, adpfEnabled = true)

        // Post-processing: AMD FSR 1/3, Frame Generation, 3D Depth
        val fsrMode = when (effectiveFilter) {
            NativeCore.FILTER_FSR1 -> 1
            NativeCore.FILTER_FSR3 -> 2
            else -> 0
        }
        val sharpness = (cfg.fsrSharpness.coerceIn(0, 100) / 100f)
        NativeCore.nativeSetPostProcess(
            fsrMode = fsrMode,
            rcasSharpness = sharpness,
            fsrQuality = cfg.fsrQualityMode.coerceIn(0, 5),
            frameGenEnabled = cfg.frameGenerationEnabled && !cfg.consoleSkinEnabled,
        )
        NativeCore.nativeSetDepth3d(
            mode = if (cfg.consoleSkinEnabled) NativeCore.DEPTH_3D_OFF else cfg.depth3dMode.coerceIn(0, 3),
            strength = (cfg.depth3dStrength.coerceIn(0, 100) / 100f),
        )

        // RetroArch .slangp preset (librashader)
        val slangp = overlayProfile.retroArchShaderPath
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
