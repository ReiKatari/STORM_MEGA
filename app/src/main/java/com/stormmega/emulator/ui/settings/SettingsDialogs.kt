package com.stormmega.emulator.ui.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.stormmega.emulator.R
import com.stormmega.emulator.data.MegaPrefs
import com.stormmega.emulator.model.AppOrientation
import com.stormmega.emulator.model.ConsoleSystem
import com.stormmega.emulator.model.MegaCoreConfig
import com.stormmega.emulator.ui.common.StormChoiceOption
import com.stormmega.emulator.ui.common.StormSettingsChoiceDialog
import com.stormmega.emulator.ui.theme.ACCENT_PRESETS
import com.stormmega.emulator.ui.theme.AppOrientationManager
import com.stormmega.emulator.ui.theme.AppThemeManager
import com.stormmega.emulator.ui.theme.Theme
import ru.stormgames.mega.NativeCore

@Composable
internal fun SettingsChoiceDialogHost(
    kind: SettingsChoiceKind,
    cfg: MegaCoreConfig,
    vkSupported: Boolean,
    shaderTabSystem: ConsoleSystem,
    controlsTabSystem: ConsoleSystem,
    onUpdateConfig: ((MegaCoreConfig) -> MegaCoreConfig) -> Unit,
    onSyncConfig: () -> Unit,
    onShaderSystemChange: (ConsoleSystem) -> Unit,
    onControlsSystemChange: (ConsoleSystem) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current

    if (handleVideoAndControlChoiceDialogs(
            kind = kind,
            cfg = cfg,
            vkSupported = vkSupported,
            shaderTabSystem = shaderTabSystem,
            controlsTabSystem = controlsTabSystem,
            onUpdateConfig = onUpdateConfig,
            onShaderSystemChange = onShaderSystemChange,
            onControlsSystemChange = onControlsSystemChange,
            onDismiss = onDismiss,
        )
    ) {
        return
    }

    when (kind) {
        SettingsChoiceKind.STORM_COMPILER_MODE -> {
            val modes = listOf(
                Triple(NativeCore.COMPILER_COMPATIBILITY, R.string.storm_compiler_mode_compatibility, R.string.storm_compiler_mode_compatibility_desc),
                Triple(NativeCore.COMPILER_BALANCED, R.string.storm_compiler_mode_balanced, R.string.storm_compiler_mode_balanced_desc),
                Triple(NativeCore.COMPILER_PERFORMANCE, R.string.storm_compiler_mode_performance, R.string.storm_compiler_mode_performance_desc),
                Triple(NativeCore.COMPILER_MAXIMUM, R.string.storm_compiler_mode_maximum, R.string.storm_compiler_mode_maximum_desc),
                Triple(NativeCore.COMPILER_AUTO, R.string.storm_compiler_mode_auto, R.string.storm_compiler_mode_auto_desc),
            )
            val selIdx = modes.indexOfFirst { it.first == cfg.stormCompilerMode }.coerceAtLeast(0)
            val opts = modes.map { (_, r, d) -> StormChoiceOption(stringResource(r), stringResource(d)) }
            StormSettingsChoiceDialog(
                title = stringResource(R.string.storm_compiler_mode_title),
                subtitle = opts[selIdx].title,
                icon = Icons.Filled.Speed,
                options = opts,
                selectedIndex = selIdx,
                onSelect = { idx ->
                    val chosen = modes.getOrElse(idx) { modes.last() }.first
                    onUpdateConfig { it.copy(enableStormCompiler = true, stormCompilerMode = chosen) }
                },
                onDismiss = onDismiss,
            )
        }
        SettingsChoiceKind.OPTIMIZATION_PROFILE -> {
            val activeOpt = MegaPrefs.getEffectiveOptimizationProfile()
            val optChoices = listOf(
                Triple(NativeCore.OPT_LITE, R.string.opt_lite, R.string.opt_lite_desc),
                Triple(NativeCore.OPT_BALANCED, R.string.opt_balanced, R.string.opt_balanced_desc),
                Triple(NativeCore.OPT_PERFORMANCE, R.string.opt_performance, R.string.opt_performance_desc),
                Triple(NativeCore.OPT_HIGH_ACCURACY, R.string.opt_accuracy, R.string.opt_accuracy_desc),
            )
            val selIdx = optChoices.indexOfFirst { it.first == activeOpt }.coerceAtLeast(1)
            val opts = optChoices.map { (_, l, d) -> StormChoiceOption(stringResource(l), stringResource(d)) }
            StormSettingsChoiceDialog(
                title = stringResource(R.string.opt_profile_title),
                subtitle = opts[selIdx].title,
                icon = Icons.Filled.Memory,
                options = opts,
                selectedIndex = selIdx,
                onSelect = { idx ->
                    val chosen = optChoices.getOrElse(idx) { optChoices[1] }.first
                    if (chosen == NativeCore.OPT_PERFORMANCE) {
                        applyMaxPerformanceProfile()
                        onSyncConfig()
                    } else {
                        onUpdateConfig { c ->
                            when (chosen) {
                                NativeCore.OPT_LITE -> c.copy(
                                    optimizationProfile = chosen,
                                    rewindBufferMb = 4,
                                    rewindInterval = 2,
                                    runAheadFrames = 0,
                                    audioInterpMode = NativeCore.INTERP_NEAREST,
                                    resolutionScale = 1,
                                )
                                NativeCore.OPT_BALANCED -> c.copy(
                                    optimizationProfile = chosen,
                                    rewindBufferMb = 16,
                                    rewindInterval = 1,
                                    audioInterpMode = NativeCore.INTERP_LINEAR,
                                )
                                else -> c.copy(
                                    optimizationProfile = chosen,
                                    rewindBufferMb = 24,
                                    rewindInterval = 1,
                                    audioInterpMode = NativeCore.INTERP_HERMITE,
                                )
                            }
                        }
                    }
                },
                onDismiss = onDismiss,
            )
        }
        SettingsChoiceKind.REGION_OVERRIDE -> {
            val regions = listOf(
                NativeCore.REGION_AUTO to stringResource(R.string.update_source_auto),
                NativeCore.REGION_USA to stringResource(R.string.region_usa),
                NativeCore.REGION_JPN to stringResource(R.string.region_japan),
                NativeCore.REGION_EUR to stringResource(R.string.region_europe),
            )
            val selIdx = regions.indexOfFirst { it.first == cfg.regionOverride }.coerceAtLeast(0)
            val opts = regions.map { (_, lbl) -> StormChoiceOption(lbl) }
            StormSettingsChoiceDialog(
                title = stringResource(R.string.info_region),
                subtitle = opts[selIdx].title,
                icon = Icons.Filled.Language,
                options = opts,
                selectedIndex = selIdx,
                onSelect = { idx -> onUpdateConfig { it.copy(regionOverride = regions.getOrElse(idx) { regions.first() }.first) } },
                onDismiss = onDismiss,
            )
        }
        SettingsChoiceKind.FM_CORE -> {
            val cores = listOf(
                0 to R.string.sega_fm_core_mame,
                1 to R.string.sega_fm_core_nuked,
                2 to R.string.sega_fm_core_ym2413,
            )
            val selIdx = cores.indexOfFirst { it.first == cfg.fmCore }.coerceAtLeast(0)
            val opts = cores.map { (_, r) -> StormChoiceOption(stringResource(r)) }
            StormSettingsChoiceDialog(
                title = stringResource(R.string.sega_fm_core_title),
                subtitle = stringResource(R.string.sega_fm_core_summary),
                icon = Icons.Filled.GraphicEq,
                options = opts,
                selectedIndex = selIdx,
                onSelect = { idx -> onUpdateConfig { it.copy(fmCore = cores.getOrElse(idx) { cores.first() }.first) } },
                onDismiss = onDismiss,
            )
        }
        SettingsChoiceKind.YM2413_MODE -> {
            val modes = listOf(
                0 to stringResource(R.string.cc_off),
                1 to stringResource(R.string.sega_fm_core_ym2413),
                2 to stringResource(R.string.update_source_auto),
            )
            val selIdx = modes.indexOfFirst { it.first == cfg.ym2413FmMode }.coerceAtLeast(0)
            val opts = modes.map { (_, lbl) -> StormChoiceOption(lbl) }
            StormSettingsChoiceDialog(
                title = stringResource(R.string.sega_fm_core_ym2413),
                subtitle = opts[selIdx].title,
                icon = Icons.Filled.GraphicEq,
                options = opts,
                selectedIndex = selIdx,
                onSelect = { idx -> onUpdateConfig { it.copy(ym2413FmMode = modes.getOrElse(idx) { modes.last() }.first) } },
                onDismiss = onDismiss,
            )
        }
        SettingsChoiceKind.LOCK_ON_MODE -> {
            val modes = listOf(
                0 to R.string.sega_lock_on_none,
                1 to R.string.sega_lock_on_sonic_knuckles,
                2 to R.string.sega_lock_on_game_genie,
                3 to R.string.sega_lock_on_action_replay,
            )
            val selIdx = modes.indexOfFirst { it.first == cfg.lockOnMode }.coerceAtLeast(0)
            val opts = modes.map { (_, r) -> StormChoiceOption(stringResource(r)) }
            StormSettingsChoiceDialog(
                title = stringResource(R.string.sega_lock_on_title),
                subtitle = stringResource(R.string.sega_lock_on_summary),
                icon = Icons.Filled.Memory,
                options = opts,
                selectedIndex = selIdx,
                onSelect = { idx -> onUpdateConfig { it.copy(lockOnMode = modes.getOrElse(idx) { modes.first() }.first) } },
                onDismiss = onDismiss,
            )
        }
        SettingsChoiceKind.PORT1_DEVICE, SettingsChoiceKind.PORT2_DEVICE -> {
            val isPort1 = kind == SettingsChoiceKind.PORT1_DEVICE
            val curVal = if (isPort1) cfg.port1Device else cfg.port2Device
            val devices = listOf(
                0 to R.string.sega_port_device_auto,
                1 to R.string.sega_port_device_3btn,
                2 to R.string.sega_port_device_lightgun,
                3 to R.string.sega_port_device_mouse,
                4 to R.string.sega_port_device_multitap,
            )
            val selIdx = devices.indexOfFirst { it.first == curVal }.coerceAtLeast(0)
            val opts = devices.map { (_, r) -> StormChoiceOption(stringResource(r)) }
            StormSettingsChoiceDialog(
                title = "${stringResource(R.string.sega_port_device_title)} (${if (isPort1) "P1" else "P2"})",
                subtitle = stringResource(R.string.sega_port_device_summary),
                icon = Icons.Filled.Tune,
                options = opts,
                selectedIndex = selIdx,
                onSelect = { idx ->
                    val chosen = devices.getOrElse(idx) { devices.first() }.first
                    onUpdateConfig { if (isPort1) it.copy(port1Device = chosen) else it.copy(port2Device = chosen) }
                },
                onDismiss = onDismiss,
            )
        }
        SettingsChoiceKind.FRAME_SKIP -> {
            val values = listOf(0, 1, 2, 3, 4)
            val selIdx = cfg.frameSkip.coerceIn(0, 4)
            val opts = values.map { fs -> StormChoiceOption(if (fs == 0) stringResource(R.string.off_label) else "$fs") }
            StormSettingsChoiceDialog(
                title = stringResource(R.string.sys_frame_skip),
                subtitle = opts[selIdx].title,
                icon = Icons.Filled.Speed,
                options = opts,
                selectedIndex = selIdx,
                onSelect = { idx -> onUpdateConfig { it.copy(frameSkip = values.getOrElse(idx) { 0 }) } },
                onDismiss = onDismiss,
            )
        }
        SettingsChoiceKind.RUN_AHEAD -> {
            val values = listOf(0, 1, 2)
            val selIdx = cfg.runAheadFrames.coerceIn(0, 2)
            val opts = values.map { ra ->
                StormChoiceOption(if (ra == 0) stringResource(R.string.off_label) else stringResource(R.string.unit_frames_short, ra))
            }
            StormSettingsChoiceDialog(
                title = stringResource(R.string.sys_run_ahead),
                subtitle = opts[selIdx].title,
                icon = Icons.Filled.Speed,
                options = opts,
                selectedIndex = selIdx,
                onSelect = { idx -> onUpdateConfig { it.copy(runAheadFrames = values.getOrElse(idx) { 0 }) } },
                onDismiss = onDismiss,
            )
        }
        SettingsChoiceKind.AUDIO_HIGHPASS -> {
            val hpModes = listOf(
                Triple(NativeCore.HIGHPASS_OFF, R.string.off_label, R.string.aud_hp_off_desc),
                Triple(NativeCore.HIGHPASS_ACCURATE, R.string.aud_hp_accurate, R.string.aud_hp_accurate_desc),
                Triple(NativeCore.HIGHPASS_REMOVE_DC, R.string.aud_hp_dc, R.string.aud_hp_dc_desc),
            )
            val selIdx = hpModes.indexOfFirst { it.first == cfg.audioHighpassMode }.let { if (it >= 0) it else 0 }
            val opts = hpModes.map { (_, r, d) -> StormChoiceOption(stringResource(r), stringResource(d)) }
            StormSettingsChoiceDialog(
                title = stringResource(R.string.aud_highpass),
                subtitle = opts[selIdx].title,
                icon = Icons.Filled.GraphicEq,
                options = opts,
                selectedIndex = selIdx,
                onSelect = { idx ->
                    val chosen = hpModes.getOrElse(idx) { hpModes.first() }.first
                    onUpdateConfig { it.copy(audioHighpassMode = chosen) }
                },
                onDismiss = onDismiss,
            )
        }
        SettingsChoiceKind.AUDIO_LATENCY -> {
            val latencies = listOf(6, 12, 24, 48, 64, 96)
            val selIdx = latencies.indexOf(cfg.audioLatencyMs).let { if (it >= 0) it else 3 }
            val opts = latencies.map { ms ->
                val label = when (ms) {
                    6 -> stringResource(R.string.audio_latency_6ms)
                    12 -> stringResource(R.string.audio_latency_12ms)
                    else -> stringResource(R.string.aud_latency_ms_fmt, ms)
                }
                StormChoiceOption(label)
            }
            StormSettingsChoiceDialog(
                title = stringResource(R.string.aud_latency_title),
                subtitle = opts[selIdx].title,
                icon = Icons.Filled.GraphicEq,
                options = opts,
                selectedIndex = selIdx,
                onSelect = { idx ->
                    onUpdateConfig { it.copy(audioLatencyMs = latencies.getOrElse(idx) { 48 }) }
                },
                onDismiss = onDismiss,
            )
        }
        SettingsChoiceKind.AUDIO_STEREO_PANORAMA -> {
            val levels = (0..12).toList()
            val cur = cfg.audioStereoPanorama.coerceIn(0, 12)
            val selIdx = levels.indexOf(cur).coerceAtLeast(0)
            val opts = levels.map { lvl ->
                val title = if (lvl == 0) {
                    stringResource(R.string.audio_stereo_panorama_off)
                } else {
                    stringResource(R.string.audio_stereo_panorama_level, lvl)
                }
                StormChoiceOption(title, stringResource(R.string.audio_stereo_panorama_desc))
            }
            StormSettingsChoiceDialog(
                title = stringResource(R.string.audio_stereo_panorama_title),
                subtitle = opts[selIdx].title,
                icon = Icons.Filled.GraphicEq,
                options = opts,
                selectedIndex = selIdx,
                onSelect = { idx ->
                    onUpdateConfig { it.copy(audioStereoPanorama = levels.getOrElse(idx) { 0 }) }
                },
                onDismiss = onDismiss,
            )
        }
        SettingsChoiceKind.AUDIO_INTERP -> {
            val interps = listOf(
                Triple(NativeCore.INTERP_NEAREST, R.string.aud_interp_nearest, R.string.aud_interp_nearest_desc),
                Triple(NativeCore.INTERP_LINEAR, R.string.aud_interp_linear, R.string.aud_interp_linear_desc),
                Triple(NativeCore.INTERP_HERMITE, R.string.aud_interp_hermite, R.string.aud_interp_hermite_desc),
            )
            val selIdx = interps.indexOfFirst { it.first == cfg.audioInterpMode }.coerceAtLeast(1)
            val opts = interps.map { (_, r, d) -> StormChoiceOption(stringResource(r), stringResource(d)) }
            StormSettingsChoiceDialog(
                title = stringResource(R.string.aud_interp_title),
                subtitle = opts[selIdx].title,
                icon = Icons.Filled.Tune,
                options = opts,
                selectedIndex = selIdx,
                onSelect = { idx -> onUpdateConfig { it.copy(audioInterpMode = interps.getOrElse(idx) { interps[1] }.first) } },
                onDismiss = onDismiss,
            )
        }
        SettingsChoiceKind.PERIODIC_SAVE -> {
            val intervals = listOf(0, 1, 5, 10)
            val selIdx = intervals.indexOf(cfg.periodicAutoSaveMin).coerceAtLeast(0)
            val opts = intervals.map { m ->
                StormChoiceOption(if (m == 0) stringResource(R.string.off_label) else stringResource(R.string.save_periodic_min_fmt, m))
            }
            StormSettingsChoiceDialog(
                title = stringResource(R.string.save_periodic_title),
                subtitle = opts[selIdx].title,
                icon = Icons.Filled.Save,
                options = opts,
                selectedIndex = selIdx,
                onSelect = { idx -> onUpdateConfig { it.copy(periodicAutoSaveMin = intervals.getOrElse(idx) { 0 }) } },
                onDismiss = onDismiss,
            )
        }
        SettingsChoiceKind.CARD_STYLE -> {
            val styles = listOf(
                "3d_boxart" to R.string.card_style_3d,
                "glassmorphism" to R.string.card_style_glass,
                "flat_minimal" to R.string.card_style_minimal,
            )
            val selIdx = styles.indexOfFirst { it.first == AppThemeManager.cardStyleState.value }.coerceAtLeast(1)
            val opts = styles.map { (_, r) -> StormChoiceOption(stringResource(r)) }
            StormSettingsChoiceDialog(
                title = stringResource(R.string.card_style_title),
                subtitle = opts[selIdx].title,
                icon = Icons.Filled.Palette,
                options = opts,
                selectedIndex = selIdx,
                onSelect = { idx -> AppThemeManager.updateCardStyle(context, styles.getOrElse(idx) { styles[1] }.first) },
                onDismiss = onDismiss,
            )
        }
        SettingsChoiceKind.DISPLAY_NAME -> {
            val selIdx = cfg.romDisplayNameMode.coerceIn(0, 1)
            val opts = listOf(
                StormChoiceOption(stringResource(R.string.display_name_file)),
                StormChoiceOption(stringResource(R.string.display_name_header)),
            )
            StormSettingsChoiceDialog(
                title = stringResource(R.string.display_name_mode),
                subtitle = opts[selIdx].title,
                icon = Icons.Filled.Palette,
                options = opts,
                selectedIndex = selIdx,
                onSelect = { idx -> onUpdateConfig { it.copy(romDisplayNameMode = idx) } },
                onDismiss = onDismiss,
            )
        }
        SettingsChoiceKind.THEME -> {
            val themes = Theme.entries
            val selIdx = themes.indexOf(AppThemeManager.themeState.value).coerceAtLeast(0)
            val opts = themes.map { t -> StormChoiceOption(themeOptionLabel(t)) }
            StormSettingsChoiceDialog(
                title = stringResource(R.string.themes_title),
                subtitle = opts[selIdx].title,
                icon = Icons.Filled.Palette,
                options = opts,
                selectedIndex = selIdx,
                onSelect = { idx -> themes.getOrNull(idx)?.let { AppThemeManager.updateTheme(context, it) } },
                onDismiss = onDismiss,
            )
        }
        SettingsChoiceKind.ACCENT -> {
            val selIdx = ACCENT_PRESETS.indexOfFirst { it.key == AppThemeManager.accentColorState.value }.coerceAtLeast(0)
            StormSettingsChoiceDialog(
                title = stringResource(R.string.accents_title),
                subtitle = ACCENT_PRESETS[selIdx].localizedLabel(),
                icon = Icons.Filled.Palette,
                options = ACCENT_PRESETS.map { StormChoiceOption(it.localizedLabel(), swatchColor = it.previewColor) },
                selectedIndex = selIdx,
                onSelect = { idx -> ACCENT_PRESETS.getOrNull(idx)?.let { AppThemeManager.updateAccent(context, it.key) } },
                onDismiss = onDismiss,
            )
        }
        SettingsChoiceKind.LANGUAGE -> {
            val langs = buildLanguageDisplayOptions()
            val selIdx = langs.indexOfFirst { it.first == cfg.appLanguage }.coerceAtLeast(0)
            val opts = langs.map { (_, flag, label) -> StormChoiceOption("$flag $label") }
            StormSettingsChoiceDialog(
                title = stringResource(R.string.language_title),
                subtitle = opts[selIdx].title,
                icon = Icons.Filled.Language,
                options = opts,
                selectedIndex = selIdx,
                onSelect = { idx ->
                    val tag = langs.getOrElse(idx) { langs.first() }.first
                    onUpdateConfig { it.copy(appLanguage = tag) }
                    MegaPrefs.applyAppLanguage(tag)
                },
                onDismiss = onDismiss,
            )
        }
        SettingsChoiceKind.ORIENTATION -> {
            val optsList = listOf(
                AppOrientation.AUTO to R.string.app_orientation_auto,
                AppOrientation.PORTRAIT to R.string.app_orientation_portrait,
                AppOrientation.LANDSCAPE to R.string.app_orientation_landscape,
            )
            val cur = AppOrientation.fromPrefValue(cfg.appOrientation)
            val selIdx = optsList.indexOfFirst { it.first == cur }.coerceAtLeast(0)
            val opts = optsList.map { (_, r) -> StormChoiceOption(stringResource(r)) }
            StormSettingsChoiceDialog(
                title = stringResource(R.string.app_orientation_title),
                subtitle = opts[selIdx].title,
                icon = Icons.Filled.AspectRatio,
                options = opts,
                selectedIndex = selIdx,
                onSelect = { idx -> optsList.getOrNull(idx)?.first?.let { AppOrientationManager.applyAll(it) } },
                onDismiss = onDismiss,
            )
        }
        SettingsChoiceKind.FPS_POSITION -> {
            val selIdx = cfg.fpsCounterPosition.coerceIn(0, 3)
            val opts = listOf(
                StormChoiceOption(stringResource(R.string.fps_pos_top_left)),
                StormChoiceOption(stringResource(R.string.fps_pos_top_right)),
                StormChoiceOption(stringResource(R.string.fps_pos_bottom_left)),
                StormChoiceOption(stringResource(R.string.fps_pos_bottom_right)),
            )
            StormSettingsChoiceDialog(
                title = stringResource(R.string.fps_position_title),
                subtitle = opts[selIdx].title,
                icon = Icons.Filled.Speed,
                options = opts,
                selectedIndex = selIdx,
                onSelect = { idx -> onUpdateConfig { it.copy(fpsCounterPosition = idx) } },
                onDismiss = onDismiss,
            )
        }
        SettingsChoiceKind.UPDATE_SOURCE -> {
            val sources = listOf(
                "auto" to stringResource(R.string.update_source_auto),
                "storm" to "STORM GAMES WORLD",
                "github" to stringResource(R.string.update_source_github),
            )
            val selIdx = sources.indexOfFirst { it.first == cfg.updateSourcePref }.coerceAtLeast(0)
            val opts = sources.map { (_, label) -> StormChoiceOption(label) }
            StormSettingsChoiceDialog(
                title = stringResource(R.string.update_source_default),
                subtitle = opts[selIdx].title,
                icon = Icons.Filled.SystemUpdate,
                options = opts,
                selectedIndex = selIdx,
                onSelect = { idx ->
                    val chosen = sources.getOrElse(idx) { sources.first() }.first
                    onUpdateConfig { it.copy(updateSourcePref = chosen) }
                },
                onDismiss = onDismiss,
            )
        }
        else -> Unit
    }
}
