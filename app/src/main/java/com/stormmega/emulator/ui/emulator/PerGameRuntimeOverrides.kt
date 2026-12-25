package com.stormmega.emulator.ui.emulator

import android.content.Context
import com.stormmega.emulator.data.RomRepository
import com.stormmega.emulator.model.ConsoleSystem
import com.stormmega.emulator.model.MegaCoreConfig
import com.stormmega.emulator.model.RomEntry
import com.stormmega.emulator.model.SystemOverlayProfile
import com.stormmega.emulator.ui.emulator.skin.MegaSkinId

/**
 * Single Source of Truth for runtime consumption of per-game `rom_override_*` keys
 * written by `StormPerGameUnifiedSection` and `RomDetailsSavesTab` into `storm_mega_ui_prefs`.
 */
data class PerGameRuntimeOverrides(
    val filter: Int = -1,
    val aspect: Int = -1,
    val shader: String = "",
    val resScale: Int = -1,
    val bezel: String = "",
    val skin: String = "",
    val audioLatency: Int = -1,
    val stereoPanorama: Int = -1,
    val layoutPreset: String = "",
    val dpadStyle: String = "",
    val compiler: Int = -1,
    val cheatsEnabled: Int = -1,
) {
    fun applyFilter(globalFilter: Int): Int = if (filter >= 0) filter else globalFilter

    fun applyAspect(globalAspect: Int): Int = if (aspect >= 0) aspect else globalAspect

    fun applyShaderPath(globalPath: String): String = when {
        shader.isBlank() -> globalPath
        shader.equals("none", ignoreCase = true) || shader.equals("off", ignoreCase = true) -> ""
        else -> shader
    }

    fun applyResScale(globalScale: Int): Int = if (resScale > 0) resScale else globalScale

    fun applyBezel(globalBezel: String): String = if (bezel.isNotBlank()) bezel else globalBezel

    fun applySkinEnabled(globalEnabled: Boolean): Boolean = when {
        skin.equals("on", ignoreCase = true) -> true
        skin.equals("off", ignoreCase = true) -> false
        else -> globalEnabled
    }

    fun resolveSkin(skinKey: String, globalEnabled: Boolean, autoOrient: Boolean, isLand: Boolean, system: ConsoleSystem): MegaSkinId {
        val enabled = when {
            skin.equals("on", ignoreCase = true) -> true
            skin.equals("off", ignoreCase = true) -> false
            autoOrient -> !isLand
            else -> globalEnabled
        }
        return if (enabled) MegaSkinId.fromKey(skinKey, system) else MegaSkinId.NONE
    }

    fun applyAudioLatency(globalMs: Int): Int = if (audioLatency > 0) audioLatency else globalMs

    fun applyStereoPanorama(globalLevel: Int): Int = if (stereoPanorama >= 0) stereoPanorama else globalLevel

    fun applyCompiler(globalMode: Int): Int = if (compiler >= 0) compiler else globalMode

    fun areCheatsEnabled(): Boolean = cheatsEnabled != 0

    fun applyCoreConfig(cfg: MegaCoreConfig): MegaCoreConfig = cfg.copy(
        videoFilter = applyFilter(cfg.videoFilter),
        aspectMode = applyAspect(cfg.aspectMode),
        resolutionScale = applyResScale(cfg.resolutionScale),
        audioLatencyMs = applyAudioLatency(cfg.audioLatencyMs),
        audioStereoPanorama = applyStereoPanorama(cfg.audioStereoPanorama),
        enableStormCompiler = cfg.enableStormCompiler || compiler >= 0,
        stormCompilerMode = applyCompiler(cfg.stormCompilerMode),
        consoleSkinEnabled = applySkinEnabled(cfg.consoleSkinEnabled),
    )

    fun applyOverlay(profile: SystemOverlayProfile): SystemOverlayProfile {
        val nextLeft = when {
            dpadStyle.equals("CROSS", ignoreCase = true) -> 0
            dpadStyle.equals("STICK", ignoreCase = true) -> 1
            dpadStyle.equals("FLOATING", ignoreCase = true) -> 2
            else -> profile.leftControlMode
        }
        val nextAnalog = when {
            dpadStyle.equals("CROSS", ignoreCase = true) -> false
            dpadStyle.equals("STICK", ignoreCase = true) || dpadStyle.equals("FLOATING", ignoreCase = true) -> true
            else -> profile.useAnalogStick
        }
        return profile.copy(
            shaderOverlay = applyFilter(profile.shaderOverlay),
            retroArchShaderPath = applyShaderPath(profile.retroArchShaderPath),
            bezelStyle = applyBezel(profile.bezelStyle),
            layoutPreset = if (layoutPreset.isNotBlank()) layoutPreset else profile.layoutPreset,
            leftControlMode = nextLeft,
            useAnalogStick = nextAnalog,
        )
    }

    companion object {
        private const val PREFS_NAME = "storm_mega_ui_prefs"
        val EMPTY = PerGameRuntimeOverrides()

        fun load(context: Context, rom: RomEntry?): PerGameRuntimeOverrides {
            if (rom == null) return EMPTY
            val key = RomRepository.getRomStorageKey(rom)
            val p = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return PerGameRuntimeOverrides(
                filter = p.getInt("rom_override_filter_$key", -1),
                aspect = p.getInt("rom_override_aspect_$key", -1),
                shader = p.getString("rom_override_shader_$key", "").orEmpty(),
                resScale = p.getInt("rom_override_res_scale_$key", -1),
                bezel = p.getString("rom_override_bezel_$key", "").orEmpty(),
                skin = p.getString("rom_override_skin_$key", "").orEmpty(),
                audioLatency = p.getInt("rom_override_audio_latency_$key", -1),
                stereoPanorama = p.getInt("rom_override_stereo_panorama_$key", -1),
                layoutPreset = p.getString("rom_override_layout_preset_$key", "").orEmpty(),
                dpadStyle = p.getString("rom_override_dpad_style_$key", "").orEmpty(),
                compiler = p.getInt("rom_override_compiler_$key", -1),
                cheatsEnabled = p.getInt("rom_override_cheats_enabled_$key", -1),
            )
        }
    }
}
