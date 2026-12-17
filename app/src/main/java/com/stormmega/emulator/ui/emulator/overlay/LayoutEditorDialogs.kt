package com.stormmega.emulator.ui.emulator.overlay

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Save
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormmega.emulator.R
import com.stormmega.emulator.model.ConsoleSystem
import com.stormmega.emulator.model.ScreenRectConfig
import com.stormmega.emulator.ui.common.StormDsCompactConfirmDialog
import com.stormmega.emulator.ui.common.StormDsDialogScaffold
import com.stormmega.emulator.ui.common.StormDsSwitchPreferenceCard
import com.stormmega.emulator.ui.common.stormTvFocusRing
import com.stormmega.emulator.ui.theme.SpaceGrotesk
import com.stormmega.emulator.ui.theme.watermelon
import kotlin.math.roundToInt

/**
 * Screen Size, Position, Aspect Ratio & Rotation dialog inside LayoutEditorActivity.
 * Uses canonical StormDsDialogScaffold (zero AlertDialog / StormModalDialog).
 */
@Composable
internal fun LayoutEditorScreenConfigDialog(
    system: ConsoleSystem,
    isLandscape: Boolean,
    screenCfg: ScreenRectConfig,
    onChange: (ScreenRectConfig) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val orientLabel = stringResource(if (isLandscape) R.string.layout_landscape else R.string.layout_portrait)

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.layout_screen_title_fmt, system.label, orientLabel),
        icon = Icons.Filled.AspectRatio,
        maxWidth = 620.dp,
        maxHeightFraction = 0.84f,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            val presets = listOf(
                0 to R.string.screen_preset_max_fit,
                1 to R.string.screen_preset_integer,
                2 to R.string.screen_preset_fullscreen,
                3 to R.string.screen_preset_skin,
                4 to R.string.screen_preset_custom,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                presets.forEach { (id, labelRes) ->
                    val sel = screenCfg.screenPreset == id
                    val shape = RoundedCornerShape(10.dp)
                    val src = remember(id) { MutableInteractionSource() }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(shape)
                            .background(if (sel) colors.greenDim else colors.surface2)
                            .border(1.dp, if (sel) colors.green else colors.line, shape)
                            .stormTvFocusRing(src, shape = shape)
                            .clickable(interactionSource = src, indication = null) {
                                onChange(screenCfg.copy(screenPreset = id, useCustom = (id == 4)))
                            }
                            .padding(horizontal = 4.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = stringResource(labelRes),
                            color = if (sel) colors.green else colors.text,
                            fontFamily = SpaceGrotesk,
                            fontSize = 10.5.sp,
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                        )
                    }
                }
            }

            StormDsSwitchPreferenceCard(
                title = stringResource(R.string.screen_hide_skin_fs),
                checked = screenCfg.hideSkinInFullscreen,
                onCheckedChange = { onChange(screenCfg.copy(hideSkinInFullscreen = it)) },
                horizontalPadding = 0.dp,
            )

            // Aspect mode chips
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                val aspects = listOf(
                    0 to R.string.vid_aspect_orig,
                    1 to R.string.vid_aspect_int,
                    2 to R.string.vid_aspect_full,
                )
                aspects.forEach { (mode, res) ->
                    val sel = screenCfg.aspectMode == mode
                    val shape = RoundedCornerShape(10.dp)
                    val src = remember(mode) { MutableInteractionSource() }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(shape)
                            .background(if (sel) colors.greenDim else colors.surface2)
                            .border(1.dp, if (sel) colors.green else colors.line, shape)
                            .stormTvFocusRing(src, shape = shape)
                            .clickable(interactionSource = src, indication = null) {
                                onChange(screenCfg.copy(aspectMode = mode))
                            }
                            .padding(vertical = 8.dp),
                    ) {
                        Text(
                            text = stringResource(res),
                            color = if (sel) colors.green else colors.text,
                            fontFamily = SpaceGrotesk,
                            fontSize = 12.sp,
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                        )
                    }
                }
            }

            if (screenCfg.useCustom || screenCfg.screenPreset == 4) {
                OverlayLabeledSlider(
                    title = "Center X",
                    valueText = "${(screenCfg.centerX * 100f).roundToInt()}%",
                    value = screenCfg.centerX,
                    range = 0.08f..0.92f,
                    onChange = { onChange(screenCfg.copy(centerX = it, useCustom = true, screenPreset = 4)) },
                )
                OverlayLabeledSlider(
                    title = "Center Y",
                    valueText = "${(screenCfg.centerY * 100f).roundToInt()}%",
                    value = screenCfg.centerY,
                    range = 0.08f..0.92f,
                    onChange = { onChange(screenCfg.copy(centerY = it, useCustom = true, screenPreset = 4)) },
                )
                OverlayLabeledSlider(
                    title = "Width",
                    valueText = "${(screenCfg.widthFraction * 100f).roundToInt()}%",
                    value = screenCfg.widthFraction,
                    range = 0.25f..1.0f,
                    onChange = { onChange(screenCfg.copy(widthFraction = it, useCustom = true, screenPreset = 4)) },
                )
                OverlayLabeledSlider(
                    title = "Height",
                    valueText = "${(screenCfg.heightFraction * 100f).roundToInt()}%",
                    value = screenCfg.heightFraction,
                    range = 0.25f..1.0f,
                    onChange = { onChange(screenCfg.copy(heightFraction = it, useCustom = true, screenPreset = 4)) },
                )
            }

            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
internal fun LayoutEditorUnsavedConfirmDialog(
    onSaveAndExit: () -> Unit,
    onDiscardAndExit: () -> Unit,
    onCancel: () -> Unit,
) {
    val colors = watermelon
    StormDsCompactConfirmDialog(
        onDismiss = onDiscardAndExit,
        onConfirm = onSaveAndExit,
        title = stringResource(R.string.layout_unsaved_title),
        message = stringResource(R.string.layout_unsaved_msg),
        icon = Icons.Filled.Save,
        iconTint = colors.green,
        cancelLabel = stringResource(R.string.layout_discard_exit),
        confirmLabel = stringResource(R.string.layout_save_exit),
        confirmColor = colors.green,
    )
}
