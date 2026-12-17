package com.stormmega.emulator.ui.emulator.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormmega.emulator.R
import com.stormmega.emulator.model.ConsoleSystem
import com.stormmega.emulator.model.SystemOverlayProfile
import com.stormmega.emulator.ui.common.StormDsPreferenceCard
import com.stormmega.emulator.ui.common.StormDsSwitchPreferenceCard
import com.stormmega.emulator.ui.common.StormShaderGalleryDialog
import com.stormmega.emulator.ui.common.stormTvFocusRing
import com.stormmega.emulator.ui.theme.SpaceGrotesk
import com.stormmega.emulator.ui.theme.watermelon

/**
 * Screen display mode presets & RetroArch .slangp shader picker inside OverlayPickerDialog.
 */
@Composable
internal fun OverlayScreenAndShaderSection(
    system: ConsoleSystem,
    profile: SystemOverlayProfile,
    onUpdate: ((SystemOverlayProfile) -> SystemOverlayProfile) -> Unit,
) {
    val colors = watermelon
    var showShaderGallery by remember { mutableStateOf(false) }

    Text(
        text = stringResource(R.string.screen_preset_title),
        color = colors.text,
        fontFamily = SpaceGrotesk,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
    )
    val presets = listOf(
        0 to R.string.screen_preset_max_fit,
        1 to R.string.screen_preset_integer,
        2 to R.string.screen_preset_fullscreen,
        3 to R.string.screen_preset_skin,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        presets.forEach { (presetId, labelRes) ->
            val sel = profile.landscapeScreen.screenPreset == presetId
            val src = remember(presetId) { MutableInteractionSource() }
            val shape = RoundedCornerShape(10.dp)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .clip(shape)
                    .background(if (sel) colors.greenDim else colors.surface2)
                    .border(1.dp, if (sel) colors.green else colors.line, shape)
                    .stormTvFocusRing(src, shape = shape)
                    .clickable(interactionSource = src, indication = null) {
                        onUpdate { cur ->
                            cur.copy(
                                portraitScreen = cur.portraitScreen.copy(screenPreset = presetId, useCustom = false),
                                landscapeScreen = cur.landscapeScreen.copy(screenPreset = presetId, useCustom = false),
                            )
                        }
                    }
                    .padding(horizontal = 6.dp, vertical = 9.dp),
            ) {
                Text(
                    text = stringResource(labelRes),
                    color = if (sel) colors.green else colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 11.sp,
                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    }

    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.screen_hide_skin_fs),
        checked = profile.landscapeScreen.hideSkinInFullscreen,
        onCheckedChange = { v ->
            onUpdate { cur ->
                cur.copy(
                    portraitScreen = cur.portraitScreen.copy(hideSkinInFullscreen = v),
                    landscapeScreen = cur.landscapeScreen.copy(hideSkinInFullscreen = v),
                )
            }
        },
        horizontalPadding = 0.dp,
    )

    val shaderSummary = profile.retroArchShaderPath
        .takeIf { it.isNotBlank() }
        ?.substringAfterLast('/')
        ?: stringResource(R.string.shader_off_name)
    StormDsPreferenceCard(
        title = stringResource(R.string.vid_shaders),
        summary = shaderSummary,
        icon = Icons.Filled.AutoAwesome,
        horizontalPadding = 0.dp,
        onClick = { showShaderGallery = true },
    )

    if (showShaderGallery) {
        StormShaderGalleryDialog(
            initialSystem = system,
            onApplied = { _, filterId, slangpPath ->
                onUpdate { it.copy(shaderOverlay = filterId, retroArchShaderPath = slangpPath) }
                showShaderGallery = false
            },
            onDismiss = { showShaderGallery = false },
        )
    }
}
