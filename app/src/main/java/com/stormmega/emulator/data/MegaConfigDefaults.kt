package com.stormmega.emulator.data

import android.os.Process
import com.stormmega.emulator.model.ConsoleSystem
import com.stormmega.emulator.model.MegaCoreConfig
import com.stormmega.emulator.model.OrientationControlsLayout
import com.stormmega.emulator.model.OverlayLayoutPreset
import com.stormmega.emulator.model.SystemOverlayProfile
import ru.stormgames.mega.NativeCore

object MegaConfigDefaults {

    fun is64BitProcess(): Boolean = runCatching { Process.is64Bit() }.getOrDefault(true)

    /** Enforces <= 16 MiB rewind buffer cap on 32-bit processes to prevent OOM. */
    fun maxRewindBufferMb(): Int = if (is64BitProcess()) 64 else 16

    fun defaultSkinFor(system: ConsoleSystem): String = when (system) {
        ConsoleSystem.GENESIS -> "genesis_blue_ring"
        ConsoleSystem.MEGA_DRIVE -> "mega_drive_model1"
        ConsoleSystem.NOMAD -> "nomad_black"
        ConsoleSystem.TERADRIVE -> "teradrive_ibm"
        ConsoleSystem.SEGA_CD -> "sega_cd_model1"
        ConsoleSystem.MEGA_CD -> "mega_cd_model2"
        ConsoleSystem.SEGA_32X -> "sega_32x_mushroom"
        ConsoleSystem.MASTER_SYSTEM -> "master_system_model1"
        ConsoleSystem.MARK_III -> "mark_iii_white"
        ConsoleSystem.GAME_GEAR -> "game_gear_smoke"
        ConsoleSystem.SG_1000, ConsoleSystem.SG_1000_II -> "sg1000_ii"
        ConsoleSystem.SC_3000 -> "sc3000_black"
        ConsoleSystem.PICO -> "pico_classic"
        ConsoleSystem.BEENA -> "beena_pastel"
        ConsoleSystem.SYSTEM_E,
        ConsoleSystem.SYSTEM_C,
        ConsoleSystem.SYSTEM_C2,
        ConsoleSystem.MEGA_TECH,
        ConsoleSystem.MEGA_PLAY -> "mega_tech_arcade"
    }

    fun defaultButtonStyleFor(system: ConsoleSystem): String = when (system) {
        ConsoleSystem.GENESIS -> "genesis_blue_ring"
        ConsoleSystem.MEGA_DRIVE -> "mega_drive_model1"
        ConsoleSystem.NOMAD -> "nomad_black"
        ConsoleSystem.TERADRIVE -> "teradrive_ibm"
        ConsoleSystem.SEGA_CD, ConsoleSystem.MEGA_CD -> "saturn_style_6b"
        ConsoleSystem.SEGA_32X -> "sega_32x_mushroom"
        ConsoleSystem.MASTER_SYSTEM, ConsoleSystem.MARK_III -> "master_system_crimson"
        ConsoleSystem.GAME_GEAR -> "game_gear_smoke"
        ConsoleSystem.SG_1000, ConsoleSystem.SG_1000_II, ConsoleSystem.SC_3000 -> "sg1000_graphite"
        ConsoleSystem.PICO, ConsoleSystem.BEENA -> "pico_playful"
        ConsoleSystem.SYSTEM_E,
        ConsoleSystem.SYSTEM_C,
        ConsoleSystem.SYSTEM_C2,
        ConsoleSystem.MEGA_TECH,
        ConsoleSystem.MEGA_PLAY -> "mega_tech_amber"
    }

    fun migrateLegacySkinKey(raw: String, system: ConsoleSystem): String = when (raw.lowercase()) {
        "gen_model1_hd" -> "genesis_blue_ring"
        "md_jp_model1" -> "mega_drive_model1"
        "scd_model1" -> "sega_cd_model1"
        "scd_model2" -> "mega_cd_model2"
        "s32x_mushroom" -> "sega_32x_mushroom"
        "sms_model1" -> "master_system_model1"
        "mk3_white" -> "mark_iii_white"
        "gg_black" -> "game_gear_smoke"
        "md_teradrive" -> "teradrive_ibm"
        "pico_beena" -> "beena_pastel"
        "arc_megatech" -> "mega_tech_arcade"
        else -> if (raw.isBlank()) defaultSkinFor(system) else raw
    }

    fun migrateLegacyButtonStyle(raw: String, system: ConsoleSystem): String {
        val low = raw.lowercase()
        if (low.isBlank() || low.startsWith("gba") || low.startsWith("gbc") || low.startsWith("gbm") || low.startsWith("dmg")) {
            return defaultButtonStyleFor(system)
        }
        return raw
    }

    fun defaultOverlayFor(system: ConsoleSystem): SystemOverlayProfile {
        val isArcade = system.isArcadeSystem
        return SystemOverlayProfile(
            layoutVersion = 16,
            buttonStyle = defaultButtonStyleFor(system),
            shaderOverlay = NativeCore.FILTER_NEAREST,
            dpadStyle = "sculpted",
            useAnalogStick = isArcade,
            leftControlMode = if (isArcade) 1 else 0,
            useLeftHandedMode = false,
            showSixButtons = system.isSixButtonSystem,
            showShoulders = false,
            showTranslateButton = false,
            showTurboButtons = false,
            portraitControls = OrientationControlsLayout.defaultPortrait(system),
            landscapeControls = OrientationControlsLayout.defaultLandscape(system),
        )
    }

    fun migrateOverlayProfile(
        system: ConsoleSystem,
        decoded: SystemOverlayProfile,
    ): Pair<SystemOverlayProfile, Boolean> {
        val migratedBtn = migrateLegacyButtonStyle(decoded.buttonStyle, system)
        var current = decoded
        var dirty = false
        if (current.layoutVersion < 14 || migratedBtn != current.buttonStyle) {
            val isCustom = current.layoutPreset.equals(OverlayLayoutPreset.CUSTOM.key, ignoreCase = true)
            current = current.copy(
                layoutVersion = 14,
                buttonStyle = migratedBtn,
                leftControlMode = current.effectiveLeftControlMode(system),
                portraitControls = if (isCustom) current.portraitControls else OrientationControlsLayout.defaultPortrait(system),
                landscapeControls = if (isCustom) current.landscapeControls else OrientationControlsLayout.defaultLandscape(system),
            )
            dirty = true
        }
        if (current.layoutVersion < 15) {
            val legacyDpad = current.stickStyle.trim().lowercase()
            val resolvedDpad = if (legacyDpad == "disc" || legacyDpad == "sculpted") legacyDpad else "sculpted"
            current = current.copy(
                layoutVersion = 15,
                dpadStyle = resolvedDpad,
                showTurboButtons = false,
            )
            dirty = true
        }
        if (current.layoutVersion < 16) {
            current = current.copy(
                layoutVersion = 16,
                showTurboButtons = false,
            )
            dirty = true
        }
        return current to dirty
    }

    fun sanitizeCoreConfig(cfg: MegaCoreConfig): MegaCoreConfig {
        val allowedStrength = when {
            cfg.depth3dStrength <= 37 -> 25
            cfg.depth3dStrength <= 62 -> 50
            cfg.depth3dStrength <= 87 -> 75
            else -> 100
        }
        val effFfMult = when {
            !cfg.fastForwardMultiplier.isFinite() -> 2.0f
            cfg.fastForwardMultiplier <= 0f -> 0.0f // 0.0f = MAX / Unlimited
            cfg.fastForwardMultiplier >= 15.5f -> 16.0f // 16.0f = MAX / Unlimited
            else -> cfg.fastForwardMultiplier.coerceIn(0.5f, 6.0f)
        }
        val maxRewind = maxRewindBufferMb()
        return cfg.copy(
            preferredCore = cfg.preferredCore.coerceIn(NativeCore.CORE_AUTO, NativeCore.CORE_PICODRIVE),
            regionOverride = cfg.regionOverride.coerceIn(NativeCore.REGION_AUTO, NativeCore.REGION_EUR),
            ym2413FmMode = cfg.ym2413FmMode.coerceIn(0, 2),
            fmCore = cfg.fmCore.coerceIn(0, 2),
            blarggNtscMode = cfg.blarggNtscMode.coerceIn(0, 3),
            interlacedMode = cfg.interlacedMode.coerceIn(0, 2),
            lockOnMode = cfg.lockOnMode.coerceIn(0, 3),
            port1Device = cfg.port1Device.coerceIn(0, 4),
            port2Device = cfg.port2Device.coerceIn(0, 4),
            lcdGhosting = cfg.lcdGhosting.coerceIn(0, 100),
            cddaVolume = cfg.cddaVolume.coerceIn(0f, 2f),
            pcmVolume = cfg.pcmVolume.coerceIn(0f, 2f),
            fmVolume = cfg.fmVolume.coerceIn(0f, 2f),
            psgVolume = cfg.psgVolume.coerceIn(0f, 2f),
            masterVolume = cfg.masterVolume.coerceIn(0f, 2f),
            rewindBufferMb = cfg.rewindBufferMb.coerceIn(2, maxRewind),
            rewindInterval = cfg.rewindInterval.coerceIn(1, 8),
            rewindSpeedMultiplier = cfg.rewindSpeedMultiplier.coerceIn(0.5f, 4.0f),
            runAheadFrames = cfg.runAheadFrames.coerceIn(0, 4),
            fastForwardMultiplier = effFfMult,
            audioLatencyMs = cfg.audioLatencyMs.coerceIn(6, 250),
            periodicAutoSaveMin = cfg.periodicAutoSaveMin.coerceIn(0, 60),
            resolutionScale = cfg.resolutionScale.coerceIn(1, 4),
            fsrSharpness = cfg.fsrSharpness.coerceIn(0, 100),
            fsrQualityMode = cfg.fsrQualityMode.coerceIn(0, 5),
            depth3dMode = cfg.depth3dMode.coerceIn(0, 3),
            depth3dStrength = allowedStrength,
            turboRateHz = cfg.turboRateHz.coerceIn(5, 30),
            audioStereoPanorama = cfg.audioStereoPanorama.coerceIn(0, 12),
            leftControlMode = cfg.leftControlMode.coerceIn(0, 2),
            updateChannel = "stable",
            stormCompilerMode = if (cfg.enableStormCompiler) {
                cfg.stormCompilerMode.coerceIn(NativeCore.COMPILER_COMPATIBILITY, NativeCore.COMPILER_AUTO)
            } else {
                NativeCore.COMPILER_OFF
            },
        )
    }
}
