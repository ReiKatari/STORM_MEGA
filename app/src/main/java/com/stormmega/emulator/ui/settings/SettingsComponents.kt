package com.stormmega.emulator.ui.settings

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormmega.emulator.BuildConfig
import com.stormmega.emulator.R
import com.stormmega.emulator.data.MegaPrefs
import com.stormmega.emulator.model.MegaCoreConfig
import com.stormmega.emulator.model.PhysicalAction
import com.stormmega.emulator.ui.common.StormDsPreferenceCard
import com.stormmega.emulator.ui.common.StormDsPreferenceCategory
import com.stormmega.emulator.ui.common.StormHintTrigger
import com.stormmega.emulator.ui.common.stormHorizontalSafePadding
import com.stormmega.emulator.ui.common.stormTopSystemBarPadding
import com.stormmega.emulator.ui.common.stormTvFocusRing
import com.stormmega.emulator.ui.theme.AppThemeManager
import com.stormmega.emulator.ui.theme.SpaceGrotesk
import com.stormmega.emulator.ui.theme.Theme
import com.stormmega.emulator.ui.theme.watermelon
import ru.stormgames.mega.NativeCore

internal enum class SettingsPage {
    HOME,
    SYSTEM,
    VIDEO,
    AUDIO,
    CONTROLS,
    GAMEPAD,
    SAVE_FILES,
    MULTIPLAYER,
    RETROACHIEVEMENTS,
    LIBRARY,
    GENERAL,
    ABOUT,
}

internal data class SettingsSearchEntry(
    val title: String,
    val summary: String,
    val categoryTitle: String,
    val page: SettingsPage,
    val icon: ImageVector,
)

internal enum class SettingsChoiceKind {
    STORM_COMPILER_MODE,
    OPTIMIZATION_PROFILE,
    REGION_OVERRIDE,
    FM_CORE,
    YM2413_MODE,
    BLARGG_NTSC,
    INTERLACED_MODE,
    LOCK_ON_MODE,
    PORT1_DEVICE,
    PORT2_DEVICE,
    SHADER_SYSTEM,
    SHADER_PRESET,
    CONTROLS_SYSTEM,
    COLOR_CORRECTION,
    FRAME_SKIP,
    RUN_AHEAD,
    RESOLUTION_SCALE,
    ASPECT_MODE,
    AUDIO_HIGHPASS,
    RENDERER,
    FSR_QUALITY,
    DEPTH3D_MODE,
    DEPTH3D_STRENGTH,
    UPSCALER,
    AUDIO_LATENCY,
    AUDIO_STEREO_PANORAMA,
    AUDIO_INTERP,
    RIGHT_STICK_MAPPING,
    FAST_FORWARD_SPEED,
    REWIND_SPEED,
    PERIODIC_SAVE,
    CARD_STYLE,
    DISPLAY_NAME,
    THEME,
    ACCENT,
    LANGUAGE,
    ORIENTATION,
    FPS_POSITION,
    UPDATE_SOURCE,
}

internal val MEGA_FAST_FORWARD_SPEEDS: List<Float> = listOf(0.5f, 1.0f, 2.0f, 3.0f, 4.0f, 5.0f, 6.0f, 0.0f)
internal val MEGA_REWIND_SPEEDS: List<Float> = listOf(0.5f, 1.0f, 1.5f, 2.0f, 3.0f, 4.0f)

internal fun formatRewindSpeedLabelSettings(mult: Float): String = when {
    mult % 1f == 0f -> "${mult.toInt()}x"
    else -> "${String.format(java.util.Locale.US, "%.1f", mult)}x"
}

internal fun isUnlimitedFastForwardSpeed(mult: Float): Boolean = mult <= 0f || mult >= 9.9f

internal val MEGA_RESOLUTION_SCALES = listOf(
    1 to "320x224",
    2 to "640x448",
    3 to "960x672",
    4 to "1280x896",
)

@Composable
internal fun formatFastForwardSpeedLabel(mult: Float): String = when {
    isUnlimitedFastForwardSpeed(mult) -> stringResource(R.string.ff_speed_unlimited)
    kotlin.math.abs(mult - 0.5f) < 0.08f -> "0.5x"
    mult == 1.5f -> "1.5x"
    else -> "${mult.toInt()}x"
}

@Composable
internal fun buildLanguageDisplayOptions(): List<Triple<String, String, String>> = listOf(
    Triple("system", "\uD83C\uDF10", stringResource(R.string.language_system)),
    Triple("en", "\uD83C\uDDFA\uD83C\uDDF8", "English"),
    Triple("ru", "\uD83C\uDDF7\uD83C\uDDFA", "Русский"),
    Triple("de", "\uD83C\uDDE9\uD83C\uDDEA", "Deutsch"),
    Triple("fr", "\uD83C\uDDEB\uD83C\uDDF7", "Français"),
    Triple("es", "\uD83C\uDDEA\uD83C\uDDF8", "Español"),
    Triple("it", "\uD83C\uDDEE\uD83C\uDDF9", "Italiano"),
    Triple("pt-BR", "\uD83C\uDDE7\uD83C\uDDF7", "Português (BR)"),
    Triple("id", "\uD83C\uDDEE\uD83C\uDDE9", "Bahasa Indonesia"),
    Triple("ja", "\uD83C\uDDEF\uD83C\uDDF5", "日本語"),
    Triple("zh-Hans", "\uD83C\uDDE8\uD83C\uDDF3", "简体中文"),
    Triple("ko", "\uD83C\uDDF0\uD83C\uDDF7", "한국어"),
    Triple("hi", "\uD83C\uDDEE\uD83C\uDDF3", "हिन्दी"),
)

@Composable
internal fun compilerModeLabel(cfg: MegaCoreConfig): String = stringResource(
    when (if (cfg.enableStormCompiler) cfg.stormCompilerMode.coerceIn(0, 4) else NativeCore.COMPILER_COMPATIBILITY) {
        NativeCore.COMPILER_COMPATIBILITY -> R.string.storm_compiler_mode_compatibility
        NativeCore.COMPILER_BALANCED -> R.string.storm_compiler_mode_balanced
        NativeCore.COMPILER_PERFORMANCE -> R.string.storm_compiler_mode_performance
        NativeCore.COMPILER_MAXIMUM -> R.string.storm_compiler_mode_maximum
        else -> R.string.storm_compiler_mode_auto
    },
)

@Composable
internal fun regionOverrideLabel(region: Int): String = when (region) {
    NativeCore.REGION_USA -> stringResource(R.string.region_usa)
    NativeCore.REGION_JPN -> stringResource(R.string.region_japan)
    NativeCore.REGION_EUR -> stringResource(R.string.region_europe)
    else -> stringResource(R.string.update_source_auto)
}

@Composable
internal fun fmCoreLabel(mode: Int): String = stringResource(
    when (mode) {
        1 -> R.string.sega_fm_core_nuked
        2 -> R.string.sega_fm_core_ym2413
        else -> R.string.sega_fm_core_mame
    },
)

@Composable
internal fun ym2413ModeLabel(mode: Int): String = when (mode) {
    0 -> stringResource(R.string.cc_off)
    1 -> stringResource(R.string.sega_fm_core_ym2413)
    else -> stringResource(R.string.update_source_auto)
}

@Composable
internal fun blarggNtscLabel(mode: Int): String = stringResource(
    when (mode) {
        1 -> R.string.sega_blargg_ntsc_composite
        2 -> R.string.sega_blargg_ntsc_svideo
        3 -> R.string.sega_blargg_ntsc_rgb
        else -> R.string.sega_blargg_ntsc_off
    },
)

@Composable
internal fun interlacedModeLabel(mode: Int): String = stringResource(
    when (mode) {
        1 -> R.string.sega_interlaced_weave
        2 -> R.string.sega_interlaced_progressive
        else -> R.string.sega_interlaced_bob
    },
)

@Composable
internal fun lockOnModeLabel(mode: Int): String = stringResource(
    when (mode) {
        1 -> R.string.sega_lock_on_sonic_knuckles
        2 -> R.string.sega_lock_on_game_genie
        3 -> R.string.sega_lock_on_action_replay
        else -> R.string.sega_lock_on_none
    },
)

@Composable
internal fun portDeviceLabel(device: Int): String = stringResource(
    when (device) {
        1 -> R.string.sega_port_device_3btn
        2 -> R.string.sega_port_device_lightgun
        3 -> R.string.sega_port_device_mouse
        4 -> R.string.sega_port_device_multitap
        else -> R.string.sega_port_device_auto
    },
)

@Composable
internal fun optimizationProfileLabel(profile: Int): String = stringResource(
    when (profile) {
        NativeCore.OPT_LITE -> R.string.opt_lite
        NativeCore.OPT_PERFORMANCE -> R.string.opt_performance
        NativeCore.OPT_HIGH_ACCURACY -> R.string.opt_accuracy
        else -> R.string.opt_balanced
    },
)

@Composable
internal fun audioHighpassLabel(mode: Int): String = stringResource(
    when (mode) {
        NativeCore.HIGHPASS_OFF -> R.string.cc_off
        NativeCore.HIGHPASS_ACCURATE -> R.string.aud_hp_accurate
        else -> R.string.aud_hp_dc
    },
)

@Composable
internal fun audioInterpLabel(mode: Int): String = stringResource(
    when (mode) {
        NativeCore.INTERP_NEAREST -> R.string.aud_interp_nearest
        NativeCore.INTERP_LINEAR -> R.string.aud_interp_linear
        else -> R.string.aud_interp_hermite
    },
)

@Composable
internal fun themeOptionLabel(theme: Theme): String = stringResource(
    when (theme) {
        Theme.STORM_NIGHT -> R.string.theme_opt_night
        Theme.STORM_DAY -> R.string.theme_opt_day
        Theme.MIDNIGHT -> R.string.theme_opt_midnight
        Theme.CYBERPUNK -> R.string.theme_opt_cyberpunk
        Theme.GOTHIC -> R.string.theme_opt_gothic
        Theme.MATRIX -> R.string.theme_opt_matrix
        Theme.SOLAR -> R.string.theme_opt_solar
        Theme.SAKURA -> R.string.theme_opt_sakura
        Theme.CLASSIC_OLED -> R.string.theme_opt_classic_oled
        Theme.SYSTEM -> R.string.theme_sub_system
    },
)

@Composable
internal fun SettingsHeaderBar(
    currentPage: SettingsPage,
    launchedInGame: Boolean,
    onReturnToGame: () -> Unit,
    onOpenSearch: () -> Unit,
    headerHint: (@Composable () -> Unit)? = null,
    tvBgActive: Boolean = false,
) {
    val colors = watermelon
    val pageTitle = when (currentPage) {
        SettingsPage.HOME -> stringResource(R.string.settings)
        SettingsPage.SYSTEM -> stringResource(R.string.set_system_title)
        SettingsPage.VIDEO -> stringResource(R.string.set_video_title)
        SettingsPage.AUDIO -> stringResource(R.string.set_audio_title)
        SettingsPage.CONTROLS -> stringResource(R.string.set_controls_title)
        SettingsPage.GAMEPAD -> stringResource(R.string.ctrl_gamepad)
        SettingsPage.SAVE_FILES -> stringResource(R.string.set_save_files)
        SettingsPage.MULTIPLAYER -> stringResource(R.string.set_multiplayer_title)
        SettingsPage.RETROACHIEVEMENTS -> stringResource(R.string.set_ra_title)
        SettingsPage.LIBRARY -> stringResource(R.string.set_library_title)
        SettingsPage.GENERAL -> stringResource(R.string.set_general_title)
        SettingsPage.ABOUT -> stringResource(R.string.set_about_title)
    }
    val pageSubtitle = when (currentPage) {
        SettingsPage.HOME -> stringResource(R.string.settings_sub_home)
        SettingsPage.SYSTEM -> stringResource(R.string.settings_sub_system)
        SettingsPage.VIDEO -> stringResource(R.string.settings_sub_video)
        SettingsPage.AUDIO -> stringResource(R.string.settings_sub_audio)
        SettingsPage.CONTROLS -> stringResource(R.string.settings_sub_controls)
        SettingsPage.GAMEPAD -> stringResource(R.string.settings_sub_gamepad)
        SettingsPage.SAVE_FILES -> stringResource(R.string.settings_sub_save_files)
        SettingsPage.MULTIPLAYER -> stringResource(R.string.settings_sub_multiplayer)
        SettingsPage.RETROACHIEVEMENTS -> stringResource(R.string.settings_sub_ra)
        SettingsPage.LIBRARY -> stringResource(R.string.settings_sub_library)
        SettingsPage.GENERAL -> stringResource(R.string.settings_sub_general)
        SettingsPage.ABOUT -> stringResource(R.string.settings_sub_about)
    }
    val pageIcon = when (currentPage) {
        SettingsPage.HOME -> Icons.Filled.Settings
        SettingsPage.SYSTEM -> Icons.Filled.Memory
        SettingsPage.VIDEO -> Icons.Filled.Videocam
        SettingsPage.AUDIO -> Icons.Filled.GraphicEq
        SettingsPage.CONTROLS, SettingsPage.GAMEPAD -> Icons.Filled.Gamepad
        SettingsPage.SAVE_FILES -> Icons.Filled.Description
        SettingsPage.MULTIPLAYER -> Icons.Filled.Cable
        SettingsPage.RETROACHIEVEMENTS -> Icons.Filled.EmojiEvents
        SettingsPage.LIBRARY -> Icons.Filled.Folder
        SettingsPage.GENERAL -> Icons.Filled.Settings
        SettingsPage.ABOUT -> Icons.Filled.Info
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (tvBgActive) androidx.compose.ui.graphics.Color.Transparent else colors.bg)
            .stormTopSystemBarPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .stormHorizontalSafePadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = pageIcon,
                contentDescription = null,
                tint = colors.green,
                modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = pageTitle,
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = pageSubtitle,
                    color = colors.text2,
                    fontSize = 11.sp,
                )
            }
            if (launchedInGame) {
                Spacer(Modifier.width(8.dp))
                val returnSrc = remember { MutableInteractionSource() }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.greenDim)
                        .border(1.dp, colors.green, RoundedCornerShape(8.dp))
                        .stormTvFocusRing(returnSrc, shape = RoundedCornerShape(8.dp))
                        .clickable(interactionSource = returnSrc, indication = LocalIndication.current, onClick = onReturnToGame)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = colors.green, modifier = Modifier.size(16.dp))
                    Text(
                        text = stringResource(R.string.settings_return_to_game),
                        color = colors.green,
                        fontFamily = SpaceGrotesk,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
            if (currentPage == SettingsPage.HOME) {
                Spacer(Modifier.width(4.dp))
                val searchSrc = remember { MutableInteractionSource() }
                IconButton(
                    onClick = onOpenSearch,
                    interactionSource = searchSrc,
                    modifier = Modifier.size(36.dp).stormTvFocusRing(searchSrc, shape = RoundedCornerShape(10.dp)),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = stringResource(R.string.settings_search_hint),
                        tint = colors.text2,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(Modifier.width(2.dp))
            if (currentPage == SettingsPage.HOME && headerHint != null) {
                headerHint()
            } else {
                StormHintTrigger(
                    title = pageTitle,
                    message = pageSubtitle,
                )
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
    }
}

@Composable
internal fun SettingsHomeContent(
    cfg: MegaCoreConfig,
    vkSupported: Boolean,
    isTabletTwoCol: Boolean,
    firstCardFocusRequester: FocusRequester? = null,
    onNavigatePage: (SettingsPage) -> Unit,
) {
    val cleanAppVer = BuildConfig.VERSION_NAME.trim().removePrefix("v").removePrefix("V")
    val cModeLabel = compilerModeLabel(cfg)
    val systemLiveSub = "STORM CORE \u2022 ${if (cfg.enableStormCompiler) cModeLabel else "${cfg.cpuOverclockPct}%"}"
    val rendererShort = if (cfg.graphicsBackend == 1 && vkSupported) "Vulkan" else "OpenGL"
    val resScales = MEGA_RESOLUTION_SCALES
    val activeResDim = resScales.firstOrNull { it.first == cfg.resolutionScale.coerceIn(1, 4) }?.second ?: resScales.first().second
    val videoLiveSub = "$rendererShort \u2022 ${stringResource(R.string.vid_scale_native_res_fmt, cfg.resolutionScale, activeResDim)}"
    val audioInterpShort = stringResource(
        when (cfg.audioInterpMode) {
            NativeCore.INTERP_NEAREST -> R.string.aud_interp_nearest
            NativeCore.INTERP_HERMITE -> R.string.aud_interp_hermite
            else -> R.string.aud_interp_linear
        },
    )
    val audioStateLabel = if (cfg.audioMuted) stringResource(R.string.off_label) else stringResource(R.string.aud_latency_ms_fmt, cfg.audioLatencyMs)
    val audioLiveSub = "$audioStateLabel \u2022 $audioInterpShort"
    val controlsLiveSub = "${stringResource(R.string.ctrl_gamepad)} \u2022 ${stringResource(R.string.skin_title)}"
    val periodicSub = if (cfg.periodicAutoSaveMin <= 0) {
        stringResource(R.string.off_label)
    } else {
        stringResource(R.string.save_periodic_min_fmt, cfg.periodicAutoSaveMin)
    }
    val saveFilesLiveSub = "${if (cfg.autoSaveOnExit) stringResource(R.string.save_auto_exit_title) else stringResource(R.string.off_label)} \u2022 $periodicSub"
    val folderCount = MegaPrefs.romFoldersState.value.size
    val cardStyleLabel = when (AppThemeManager.cardStyleState.value) {
        "3d_boxart" -> stringResource(R.string.card_style_3d)
        "flat_minimal" -> stringResource(R.string.card_style_minimal)
        else -> stringResource(R.string.card_style_glass)
    }
    val libraryLiveSub = "${stringResource(R.string.rom_folders_count_fmt, folderCount)} \u2022 $cardStyleLabel"
    val activeThemeName = themeOptionLabel(AppThemeManager.themeState.value)
    val langTagLabel = when (cfg.appLanguage) {
        "system", "" -> stringResource(R.string.language_system)
        else -> cfg.appLanguage
    }
    val generalLiveSub = "$activeThemeName \u2022 $langTagLabel"
    val channelLabel = stringResource(R.string.update_channel_stable)
    val aboutLiveSub = "STORM MEGA $cleanAppVer \u2022 $channelLabel"
    val raRev = MegaPrefs.raPrefsRevState.intValue
    val raUser = remember(raRev) { MegaPrefs.getRaUsername() }
    val raHasToken = remember(raRev) { MegaPrefs.getRaToken().isNotBlank() }
    val raPoints = remember(raRev) { MegaPrefs.getRaPoints() }
    val raLiveSub = if (raUser.isNotBlank() && raHasToken) {
        stringResource(R.string.ra_connected_as, "$raUser (${stringResource(R.string.unit_pts_fmt, raPoints)})")
    } else {
        stringResource(R.string.ra_not_connected)
    }

    val renderCategory: @Composable (
        title: String,
        items: List<Triple<ImageVector, String, Pair<String, () -> Unit>>>,
        focusFirst: Boolean,
    ) -> Unit = { catTitle, items, focusFirst ->
        StormDsPreferenceCategory(catTitle)
        if (isTabletTwoCol) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                items.chunked(2).forEachIndexed { rIdx, pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        pair.forEachIndexed { cIdx, (icon, title, subAndClick) ->
                            val reqMod = if (focusFirst && rIdx == 0 && cIdx == 0 && firstCardFocusRequester != null) {
                                Modifier.weight(1f).focusRequester(firstCardFocusRequester)
                            } else {
                                Modifier.weight(1f)
                            }
                            Box(modifier = reqMod) {
                                StormDsPreferenceCard(
                                    title = title,
                                    summary = subAndClick.first,
                                    icon = icon,
                                    horizontalPadding = 0.dp,
                                    onClick = subAndClick.second,
                                )
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        } else {
            items.forEachIndexed { idx, (icon, title, subAndClick) ->
                val reqMod = if (focusFirst && idx == 0 && firstCardFocusRequester != null) {
                    Modifier.focusRequester(firstCardFocusRequester)
                } else {
                    Modifier
                }
                Box(modifier = reqMod) {
                    StormDsPreferenceCard(title = title, summary = subAndClick.first, icon = icon, onClick = subAndClick.second)
                }
            }
        }
    }

    renderCategory(
        stringResource(R.string.cat_emulation_hardware),
        listOf(
            Triple(Icons.Filled.Memory, stringResource(R.string.set_system_title), systemLiveSub to { onNavigatePage(SettingsPage.SYSTEM) }),
            Triple(Icons.Filled.Videocam, stringResource(R.string.set_video_title), videoLiveSub to { onNavigatePage(SettingsPage.VIDEO) }),
            Triple(Icons.Filled.GraphicEq, stringResource(R.string.set_audio_title), audioLiveSub to { onNavigatePage(SettingsPage.AUDIO) }),
            Triple(Icons.Filled.Gamepad, stringResource(R.string.set_controls_title), controlsLiveSub to { onNavigatePage(SettingsPage.CONTROLS) }),
        ),
        true,
    )
    renderCategory(
        stringResource(R.string.cat_features_tools),
        listOf(
            Triple(Icons.Filled.EmojiEvents, stringResource(R.string.set_ra_title), raLiveSub to { onNavigatePage(SettingsPage.RETROACHIEVEMENTS) }),
            Triple(Icons.Filled.Cable, stringResource(R.string.set_multiplayer_title), stringResource(R.string.set_multiplayer_summary) to { onNavigatePage(SettingsPage.MULTIPLAYER) }),
        ),
        false,
    )
    renderCategory(
        stringResource(R.string.cat_library_saves),
        listOf(
            Triple(Icons.Filled.Folder, stringResource(R.string.set_library_title), libraryLiveSub to { onNavigatePage(SettingsPage.LIBRARY) }),
            Triple(Icons.Filled.Description, stringResource(R.string.set_save_files), saveFilesLiveSub to { onNavigatePage(SettingsPage.SAVE_FILES) }),
        ),
        false,
    )
    renderCategory(
        stringResource(R.string.cat_interface_info),
        listOf(
            Triple(Icons.Filled.Settings, stringResource(R.string.set_general_title), generalLiveSub to { onNavigatePage(SettingsPage.GENERAL) }),
            Triple(Icons.Filled.Info, stringResource(R.string.set_about_title), aboutLiveSub to { onNavigatePage(SettingsPage.ABOUT) }),
        ),
        false,
    )
}

internal fun actionLabelRes(action: PhysicalAction): Int = when (action) {
    PhysicalAction.UP -> R.string.key_up
    PhysicalAction.DOWN -> R.string.key_down
    PhysicalAction.LEFT -> R.string.key_left
    PhysicalAction.RIGHT -> R.string.key_right
    PhysicalAction.A -> R.string.key_a
    PhysicalAction.B -> R.string.key_b
    PhysicalAction.C -> R.string.key_c
    PhysicalAction.X -> R.string.key_x
    PhysicalAction.Y -> R.string.key_y
    PhysicalAction.Z -> R.string.key_z
    PhysicalAction.TURBO_A -> R.string.action_turbo_a
    PhysicalAction.TURBO_B -> R.string.action_turbo_b
    PhysicalAction.TURBO_C -> R.string.action_turbo_c
    PhysicalAction.TURBO_X -> R.string.action_turbo_x
    PhysicalAction.TURBO_Y -> R.string.action_turbo_y
    PhysicalAction.TURBO_Z -> R.string.action_turbo_z
    PhysicalAction.START -> R.string.key_start
    PhysicalAction.MODE -> R.string.key_mode
    PhysicalAction.PAUSE -> R.string.key_pause
    PhysicalAction.COIN -> R.string.key_coin
    PhysicalAction.PICO_RED -> R.string.key_pico_red
    PhysicalAction.PICO_PEN -> R.string.key_pico_pen
    PhysicalAction.PAGE_PREV -> R.string.key_page_prev
    PhysicalAction.PAGE_NEXT -> R.string.key_page_next
    PhysicalAction.FAST_FORWARD -> R.string.key_ff
    PhysicalAction.HOLD_FAST_FORWARD -> R.string.hotkey_hold_fast_forward
    PhysicalAction.REWIND -> R.string.key_rewind
    PhysicalAction.SLOW_MOTION -> R.string.hotkey_slow_motion
    PhysicalAction.FRAME_ADVANCE -> R.string.hotkey_frame_advance
    PhysicalAction.QUICK_SAVE -> R.string.key_qsave
    PhysicalAction.QUICK_LOAD -> R.string.key_qload
    PhysicalAction.SAVE_SLOT_PREV -> R.string.hotkey_slot_prev
    PhysicalAction.SAVE_SLOT_NEXT -> R.string.hotkey_slot_next
    PhysicalAction.TAKE_SCREENSHOT -> R.string.hotkey_screenshot
    PhysicalAction.OPEN_MENU -> R.string.hotkey_open_menu
    PhysicalAction.PAUSE_TOGGLE -> R.string.key_pause
    PhysicalAction.TOGGLE_SOFT_INPUT -> R.string.hotkey_toggle_touch
    PhysicalAction.SCREEN_VIEW_LOCK -> R.string.input_lock_screen_view
    PhysicalAction.LOCK_ROTATION -> R.string.hotkey_lock_rotation
    PhysicalAction.CYCLE_LAYOUT -> R.string.hotkey_cycle_layout
    PhysicalAction.RESET_ROM -> R.string.hotkey_reset_rom
}

internal fun actionDisplayName(context: Context, action: PhysicalAction): String =
    context.getString(actionLabelRes(action))

internal fun formatSafFolderLabel(
    uriString: String,
    internalLabel: String,
    sdLabel: String,
): Pair<String, String> {
    val decoded = Uri.decode(uriString)
    val afterTree = decoded.substringAfter("/tree/", decoded).substringBefore("/document/")
    val colonIdx = afterTree.indexOf(':')
    if (colonIdx >= 0) {
        val volume = afterTree.substring(0, colonIdx)
        val relPath = afterTree.substring(colonIdx + 1).trim('/')
        val storageLabel = if (volume.equals("primary", ignoreCase = true)) internalLabel else sdLabel
        if (relPath.isEmpty()) {
            return storageLabel to storageLabel
        }
        val segments = relPath.split('/').filter { it.isNotBlank() }
        val title = segments.lastOrNull() ?: storageLabel
        val fullPath = (listOf(storageLabel) + segments).joinToString(" / ")
        return title to fullPath
    }
    val fallback = afterTree.substringAfterLast('/').ifBlank { decoded }
    return fallback to afterTree
}
