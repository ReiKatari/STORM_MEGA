@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.stormmega.emulator.ui.emulator.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Slider
import androidx.compose.material.SliderDefaults
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormmega.emulator.R
import com.stormmega.emulator.model.ConsoleSystem
import com.stormmega.emulator.model.OverlayLayoutPreset
import com.stormmega.emulator.model.RightStickMapping
import com.stormmega.emulator.model.SystemOverlayProfile
import com.stormmega.emulator.ui.common.StormDsSwitchPreferenceCard
import com.stormmega.emulator.ui.common.stormTvFocusRing
import com.stormmega.emulator.ui.theme.SpaceGrotesk
import com.stormmega.emulator.ui.theme.WatermelonMono
import com.stormmega.emulator.ui.theme.watermelon
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow

/**
 * Controls, 3-mode left control, 3 D-Pad styles, Left-Handed mirror, Scale/Opacity,
 * and 20 Sega Button Theme selector inside OverlayPickerDialog.
 */
@Composable
internal fun OverlayControlsAndThemeTab(
    system: ConsoleSystem,
    profile: SystemOverlayProfile,
    onUpdate: ((SystemOverlayProfile) -> SystemOverlayProfile) -> Unit,
) {
    val colors = watermelon
    val onAccent = if (colors.green.luminance() > 0.45f) Color(0xFF0B0F14) else Color.White
    val curLeftMode = profile.effectiveLeftControlMode(system)
    val curDpadStyle = OverlayCustomizationKit.resolveDpadStyle(profile.stickStyle)

    // 1. Left Control Mode (Arcade: 8-Way Lever <-> Floating Stick; Console: D-Pad / Stick / Floating)
    Text(
        text = stringResource(R.string.overlay_left_control_mode),
        color = colors.text,
        fontFamily = SpaceGrotesk,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
    )
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
    ) {
        val modes = if (system.isArcadeSystem) {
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
        modes.forEach { (modeId, label) ->
            val sel = curLeftMode == modeId
            val src = remember(modeId) { MutableInteractionSource() }
            val shape = RoundedCornerShape(10.dp)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(shape)
                    .background(if (sel) colors.green else colors.surface2)
                    .border(1.dp, if (sel) colors.green else colors.line, shape)
                    .stormTvFocusRing(src, shape = shape)
                    .clickable(interactionSource = src, indication = null) {
                        onUpdate { it.copy(leftControlMode = modeId, useAnalogStick = modeId != 0) }
                    }
                    .padding(horizontal = 8.dp, vertical = 9.dp),
            ) {
                Text(
                    text = label,
                    color = if (sel) onAccent else colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 11.5.sp,
                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 2,
                    softWrap = true,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }

    // 2. D-Pad Style (Sculpted 3D / Classic Cross / Concave Disc)
    if (curLeftMode == 0 && !system.isPicoFamily && !system.isArcadeSystem) {
        Text(
            text = stringResource(R.string.layout_dpad),
            color = colors.text,
            fontFamily = SpaceGrotesk,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
        ) {
            OverlayCustomizationKit.DPAD_STYLES.forEach { opt ->
                val sel = curDpadStyle == opt.key
                val src = remember(opt.key) { MutableInteractionSource() }
                val shape = RoundedCornerShape(10.dp)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(shape)
                        .background(if (sel) colors.greenDim else colors.surface2)
                        .border(1.dp, if (sel) colors.green else colors.line, shape)
                        .stormTvFocusRing(src, shape = shape)
                        .clickable(interactionSource = src, indication = null) {
                            onUpdate { it.copy(stickStyle = opt.key) }
                        }
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = stringResource(opt.labelRes),
                        color = if (sel) colors.green else colors.text,
                        fontFamily = SpaceGrotesk,
                        fontSize = 11.5.sp,
                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 2,
                        softWrap = true,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }

    // 3. Layout Presets
    Text(
        text = stringResource(R.string.overlay_layout_presets),
        color = colors.text,
        fontFamily = SpaceGrotesk,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
        val presets = listOf(
            OverlayLayoutPreset.CLASSIC_HANDHELD to stringResource(R.string.preset_classic_handheld),
            OverlayLayoutPreset.WIDE_GRIP to stringResource(R.string.preset_wide_grip),
            OverlayLayoutPreset.COMPACT_MINIMAL to stringResource(R.string.preset_compact_minimal),
            OverlayLayoutPreset.FLOATING_GLASS to stringResource(R.string.preset_floating_glass),
            OverlayLayoutPreset.CUSTOM to stringResource(R.string.screen_preset_custom),
        )
        presets.forEach { (preset, label) ->
            val sel = OverlayLayoutPreset.fromKey(profile.layoutPreset) == preset
            val src = remember(preset) { MutableInteractionSource() }
            val shape = RoundedCornerShape(10.dp)
            Box(
                modifier = Modifier
                    .clip(shape)
                    .background(if (sel) colors.greenDim else colors.surface2)
                    .border(1.dp, if (sel) colors.green else colors.line, shape)
                    .stormTvFocusRing(src, shape = shape)
                    .clickable(interactionSource = src, indication = null) {
                        onUpdate { it.copy(layoutPreset = preset.key) }
                    }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(
                    text = label,
                    color = if (sel) colors.green else colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 12.sp,
                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                )
            }
        }
    }

    // 4. Scale (70%-140%) & Opacity (20%-100%) sliders
    OverlayLabeledSlider(
        title = stringResource(R.string.overlay_scale),
        valueText = "${profile.scalePercent}%",
        value = profile.scalePercent.toFloat(),
        range = 70f..140f,
        onChange = { v -> onUpdate { it.copy(scalePercent = v.roundToInt().coerceIn(70, 140)) } },
    )
    OverlayLabeledSlider(
        title = stringResource(R.string.overlay_opacity),
        valueText = "${profile.opacityPercent}%",
        value = profile.opacityPercent.toFloat(),
        range = 20f..100f,
        onChange = { v -> onUpdate { it.copy(opacityPercent = v.roundToInt().coerceIn(20, 100)) } },
    )

    // 5. Sega Button Theme Swatches (all 20 styles)
    val resolvedBtnStyle = ButtonThemeManager.resolve(profile.buttonStyle, system)
    Text(
        text = stringResource(R.string.overlay_button_style_fmt, resolvedBtnStyle.localizedLabel()),
        color = colors.text,
        fontFamily = SpaceGrotesk,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
        ButtonThemeManager.STYLES.forEach { st ->
            val sel = st.key.equals(resolvedBtnStyle.key, ignoreCase = true)
            val src = remember(st.key) { MutableInteractionSource() }
            val shape = RoundedCornerShape(12.dp)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .clip(shape)
                    .background(if (sel) colors.greenDim else colors.surface2)
                    .border(if (sel) 1.5.dp else 1.dp, if (sel) colors.green else colors.line, shape)
                    .stormTvFocusRing(src, shape = shape)
                    .clickable(interactionSource = src, indication = null) {
                        onUpdate { it.copy(buttonStyle = st.key) }
                    }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(st.glow)
                        .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape),
                )
                Text(
                    text = st.localizedLabel(),
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 12.sp,
                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    }

    AccentColorSwatchRow(
        selectedHex = profile.customAccentColorHex,
        onSelectHex = { hex -> onUpdate { it.copy(customAccentColorHex = hex) } },
    )

    // 6. Toggles: Left-Handed Mirror, Haptics, Turbo A/B, Right Stick
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.overlay_left_handed_mode),
        checked = profile.useLeftHandedMode || profile.swapDpadAndStick,
        onCheckedChange = { v -> onUpdate { it.copy(useLeftHandedMode = v, swapDpadAndStick = v) } },
        horizontalPadding = 0.dp,
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.overlay_haptics),
        checked = profile.hapticsEnabled,
        onCheckedChange = { v -> onUpdate { it.copy(hapticsEnabled = v) } },
        horizontalPadding = 0.dp,
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.overlay_show_turbo),
        summary = stringResource(R.string.overlay_show_turbo_sub),
        checked = profile.showTurboButtons,
        onCheckedChange = { v -> onUpdate { it.copy(showTurboButtons = v) } },
        horizontalPadding = 0.dp,
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.overlay_show_right_stick),
        summary = stringResource(R.string.overlay_show_right_stick_sub),
        checked = profile.showRightStick,
        onCheckedChange = { v -> onUpdate { it.copy(showRightStick = v) } },
        horizontalPadding = 0.dp,
    )
    if (profile.showRightStick) {
        Text(
            text = stringResource(R.string.overlay_right_stick_mapping),
            color = colors.text,
            fontFamily = SpaceGrotesk,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val mappings = listOf(
                RightStickMapping.DPAD to R.string.rstick_map_dpad,
                RightStickMapping.AB_LR to R.string.rstick_map_ab_lr,
                RightStickMapping.TURBO_AB to R.string.rstick_map_turbo,
                RightStickMapping.HOTKEYS to R.string.rstick_map_hotkeys,
            )
            mappings.forEach { (m, labelRes) ->
                val sel = RightStickMapping.fromKey(profile.rightStickMapping) == m
                val src = remember(m) { MutableInteractionSource() }
                val shape = RoundedCornerShape(10.dp)
                Box(
                    modifier = Modifier
                        .clip(shape)
                        .background(if (sel) colors.greenDim else colors.surface2)
                        .border(1.dp, if (sel) colors.green else colors.line, shape)
                        .stormTvFocusRing(src, shape = shape)
                        .clickable(interactionSource = src, indication = null) {
                            onUpdate { it.copy(rightStickMapping = m.key) }
                        }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = stringResource(labelRes),
                        color = if (sel) colors.green else colors.text,
                        fontFamily = SpaceGrotesk,
                        fontSize = 11.5.sp,
                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
internal fun OverlayLabeledSlider(
    title: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    val colors = watermelon
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surface2)
            .border(1.dp, colors.line, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = title,
                color = colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = valueText,
                color = colors.green,
                fontFamily = WatermelonMono,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(2.dp))
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = colors.green,
                activeTrackColor = colors.green,
                inactiveTrackColor = colors.line,
            ),
        )
    }
}
