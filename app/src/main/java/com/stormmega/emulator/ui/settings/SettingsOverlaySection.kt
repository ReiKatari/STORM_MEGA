package com.stormmega.emulator.ui.settings

import com.stormmega.emulator.model.FastForwardMode
import com.stormmega.emulator.ui.settings.formatRewindSpeedLabelSettings
import com.stormmega.emulator.ui.emulator.overlay.formatFastForwardSpeedLabel
import androidx.compose.runtime.getValue

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormmega.emulator.R
import com.stormmega.emulator.data.MegaPrefs
import com.stormmega.emulator.model.ConsoleSystem
import com.stormmega.emulator.model.MegaCoreConfig
import com.stormmega.emulator.model.RightStickMapping
import com.stormmega.emulator.ui.common.StormDsPreferenceCard
import com.stormmega.emulator.ui.common.StormDsPreferenceCategory
import com.stormmega.emulator.ui.common.StormDsSeekBarPreferenceCard
import com.stormmega.emulator.ui.common.StormDsSwitchPreferenceCard
import com.stormmega.emulator.ui.common.StormPlatformDropdown
import com.stormmega.emulator.ui.common.stormTvFocusRing
import com.stormmega.emulator.ui.emulator.overlay.ButtonThemeManager
import com.stormmega.emulator.ui.emulator.skin.MegaSkinId
import com.stormmega.emulator.ui.emulator.skin.SystemBezelStyle
import com.stormmega.emulator.ui.theme.SpaceGrotesk
import com.stormmega.emulator.ui.theme.watermelon

@Composable
internal fun SettingsOverlaySection(
    cfg: MegaCoreConfig,
    controlsTabSystem: ConsoleSystem,
    onUpdateConfig: ((MegaCoreConfig) -> MegaCoreConfig) -> Unit,
    onOpenChoice: (SettingsChoiceKind) -> Unit,
    onControlsSystemChange: (ConsoleSystem) -> Unit,
    onOpenLayoutEditor: (ConsoleSystem) -> Unit,
    onOpenSkinPicker: (ConsoleSystem) -> Unit,
    onOpenBezelPicker: (ConsoleSystem) -> Unit,
    onOpenOverlayPicker: (ConsoleSystem) -> Unit,
    onOpenGamepadPage: (Int) -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val profile = MegaPrefs.overlayStateFor(controlsTabSystem).value
    val activeSkinKey = MegaPrefs.skinStateFor(controlsTabSystem).value
    val activeSkinDim = MegaPrefs.skinDimmingStateFor(controlsTabSystem).intValue
    val bezelStyle = SystemBezelStyle.fromKey(profile.bezelStyle)
    val resolvedButtonLabel = ButtonThemeManager.resolve(profile.buttonStyle, controlsTabSystem).localizedLabel()
    val resolvedSkinLabel = MegaSkinId.fromKey(activeSkinKey, controlsTabSystem).localizedLabel(context)

    StormDsPreferenceCategory(stringResource(R.string.ctrl_gamepad))
    StormDsPreferenceCard(
        title = "${stringResource(R.string.ctrl_gamepad)} - ${stringResource(R.string.player_1)}",
        summary = stringResource(R.string.ctrl_gamepad_sub),
        icon = Icons.Filled.Gamepad,
        onClick = { onOpenGamepadPage(0) },
    )
    StormDsPreferenceCard(
        title = "${stringResource(R.string.ctrl_gamepad)} - ${stringResource(R.string.player_2)}",
        summary = stringResource(R.string.ctrl_gamepad_sub),
        icon = Icons.Filled.Gamepad,
        onClick = { onOpenGamepadPage(1) },
    )

    StormDsPreferenceCategory(stringResource(R.string.ctrl_select_console))
    StormPlatformDropdown(
        selectedSystem = controlsTabSystem,
        onSelectSystem = onControlsSystemChange,
        prefixLabel = stringResource(R.string.ctrl_select_console),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.ctrl_screen_fmt, controlsTabSystem.label),
        summary = "${profile.opacityPercent}% | ${profile.scalePercent}%",
        icon = Icons.Filled.CropFree,
        onClick = { onOpenLayoutEditor(controlsTabSystem) },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.ctrl_overlay_fmt, controlsTabSystem.label),
        summary = resolvedButtonLabel,
        icon = Icons.Filled.Palette,
        onClick = { onOpenOverlayPicker(controlsTabSystem) },
    )
    val bezelStyleLabel = stringResource(SystemBezelStyle.fromKey(profile.bezelStyle).labelRes)
    val skinSummary = if (cfg.consoleSkinEnabled) MegaPrefs.getSkinKey(controlsTabSystem) else stringResource(R.string.disabled)
    StormDsPreferenceCard(
        title = stringResource(R.string.skin_bezel_unified_title),
        summary = "${controlsTabSystem.label} - $skinSummary / $bezelStyleLabel",
        onClick = { onOpenSkinPicker(controlsTabSystem) },
    )

    StormDsPreferenceCategory(stringResource(R.string.ctrl_show_touch_title))
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.ctrl_show_touch_title),
        summary = stringResource(R.string.ctrl_show_touch_sub),
        checked = cfg.showTouchControls,
        onCheckedChange = { c -> onUpdateConfig { it.copy(showTouchControls = c) } },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.ctrl_hide_touch_gamepad_title),
        summary = stringResource(R.string.ctrl_hide_touch_gamepad_sub),
        checked = cfg.hideTouchOnGamepad,
        onCheckedChange = { c -> onUpdateConfig { it.copy(hideTouchOnGamepad = c) } },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.overlay_left_handed_mode),
        checked = cfg.useLeftHandedMode,
        onCheckedChange = { c ->
            onUpdateConfig { it.copy(useLeftHandedMode = c) }
            MegaPrefs.updateOverlayProfile(controlsTabSystem) { it.copy(useLeftHandedMode = c) }
        },
    )

    // Left control mode selector (D-Pad / Virtual Stick / Floating Invisible Stick)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surface)
            .border(1.dp, colors.line, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.overlay_left_control_mode),
            color = colors.text,
            fontFamily = SpaceGrotesk,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
        )
        val activeLeftMode = profile.effectiveLeftControlMode(controlsTabSystem)
        val modes = if (controlsTabSystem.isArcadeSystem) {
            listOf(
                1 to stringResource(R.string.overlay_left_mode_arcade_lever),
                2 to stringResource(R.string.overlay_left_mode_arcade_floating),
            )
        } else {
            listOf(
                0 to stringResource(R.string.overlay_left_mode_dpad),
                1 to stringResource(R.string.overlay_left_mode_stick),
                2 to stringResource(R.string.overlay_left_mode_floating),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            modes.forEach { (modeId, label) ->
                val sel = activeLeftMode == modeId
                val src = remember(modeId) { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (sel) colors.greenDim else colors.surface2)
                        .border(1.dp, if (sel) colors.green else colors.line, RoundedCornerShape(10.dp))
                        .stormTvFocusRing(src, shape = RoundedCornerShape(10.dp))
                        .clickable(interactionSource = src, indication = LocalIndication.current) {
                            onUpdateConfig { it.copy(leftControlMode = modeId) }
                            MegaPrefs.updateOverlayProfile(controlsTabSystem) {
                                it.copy(leftControlMode = modeId, useAnalogStick = modeId != 0)
                            }
                        }
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        color = if (sel) colors.green else colors.text2,
                        fontFamily = SpaceGrotesk,
                        fontSize = 11.sp,
                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 2,
                        softWrap = true,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }

    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.screen_view_lock_title),
        summary = stringResource(R.string.screen_view_lock_summary),
        checked = cfg.screenViewLocked,
        onCheckedChange = { c -> onUpdateConfig { it.copy(screenViewLocked = c) } },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.ff_speed_title),
        summary = formatFastForwardSpeedLabel(cfg.fastForwardMultiplier),
        onClick = { onOpenChoice(SettingsChoiceKind.FAST_FORWARD_SPEED) },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.rewind_speed_title),
        summary = formatRewindSpeedLabelSettings(cfg.rewindSpeedMultiplier),
        onClick = { onOpenChoice(SettingsChoiceKind.REWIND_SPEED) },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.ff_mode_hold_title),
        summary = stringResource(R.string.ff_mode_hold_sub),
        checked = FastForwardMode.fromPrefValue(cfg.fastForwardMode) == FastForwardMode.HOLD,
        onCheckedChange = { hold ->
            onUpdateConfig {
                it.copy(fastForwardMode = if (hold) FastForwardMode.HOLD.prefValue else FastForwardMode.TOGGLE.prefValue)
            }
        },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.sensor_rumble),
        checked = cfg.rumbleEnabled,
        onCheckedChange = { c -> onUpdateConfig { it.copy(rumbleEnabled = c) } },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.overlay_right_stick_mapping),
        summary = stringResource(RightStickMapping.fromKey(profile.rightStickMapping).labelRes),
        onClick = { onOpenChoice(SettingsChoiceKind.RIGHT_STICK_MAPPING) },
    )
    StormDsPreferenceCategory(stringResource(R.string.ctrl_turbo_section))
    StormDsSeekBarPreferenceCard(
        title = stringResource(R.string.ctrl_turbo_rate),
        value = cfg.turboRateHz.toFloat(),
        valueRange = 5f..30f,
        steps = 4,
        valueText = "${cfg.turboRateHz} Hz",
        formatValue = { "${it.toInt().coerceIn(5, 30)} Hz" },
        onValueChangeFinished = { v -> onUpdateConfig { it.copy(turboRateHz = v.toInt().coerceIn(5, 30)) } },
    )
}
