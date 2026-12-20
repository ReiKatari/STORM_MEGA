package com.stormmega.emulator.ui.emulator

import android.graphics.Bitmap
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import com.stormmega.emulator.ui.emulator.skin.UnifiedSkinBezelDialog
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
import com.stormmega.emulator.data.MegaPrefs
import com.stormmega.emulator.model.ConsoleSystem
import com.stormmega.emulator.ui.common.StormDsDialogScaffold
import com.stormmega.emulator.ui.common.StormDsPreferenceCard
import com.stormmega.emulator.ui.common.StormDsSeekBarPreferenceCard
import com.stormmega.emulator.ui.common.StormDsSwitchPreferenceCard
import com.stormmega.emulator.ui.common.StormShaderGalleryDialog
import com.stormmega.emulator.ui.common.stormTvFocusRing
import com.stormmega.emulator.ui.theme.SpaceGrotesk
import com.stormmega.emulator.ui.theme.watermelon
import ru.stormgames.mega.NativeCore
import kotlin.math.roundToInt

@Composable
internal fun PauseVideoSettingsDialog(
    system: ConsoleSystem,
    livePreviewBitmap: Bitmap?,
    onConfigChanged: () -> Unit,
    onDismiss: () -> Unit,
) {
    val cfg by MegaPrefs.coreConfigState
    val profile by MegaPrefs.overlayStateFor(system)
    var showShaders by remember { mutableStateOf(false) }

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.pause_video),
        icon = Icons.Filled.Tune,
        maxWidth = 680.dp,
        maxHeightFraction = 0.86f,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            val activeShaderName = profile.retroArchShaderPath
                .takeIf { it.isNotBlank() }
                ?.substringAfterLast('/')
                ?: stringResource(R.string.shader_off_name)
            StormDsPreferenceCard(
                title = stringResource(R.string.vid_shaders),
                summary = activeShaderName,
                icon = Icons.Filled.AutoAwesome,
                horizontalPadding = 0.dp,
                onClick = { showShaders = true },
            )

            // Aspect Ratio chips
            PauseChipSelectorRow(
                title = stringResource(R.string.vid_aspect),
                options = listOf(
                    0 to stringResource(R.string.vid_aspect_orig),
                    1 to stringResource(R.string.vid_aspect_int),
                    2 to stringResource(R.string.vid_aspect_full),
                ),
                selectedId = cfg.aspectMode,
                onSelect = { mode ->
                    MegaPrefs.updateCoreConfig { it.copy(aspectMode = mode) }
                    onConfigChanged()
                },
            )

            // Blargg NTSC filter (Sega waterfall dithering & composite rainbow)
            PauseChipSelectorRow(
                title = stringResource(R.string.sega_blargg_ntsc_title),
                options = listOf(
                    0 to stringResource(R.string.off_label),
                    1 to "Composite",
                    2 to "S-Video",
                    3 to "RGB",
                ),
                selectedId = cfg.blarggNtscMode,
                onSelect = { mode ->
                    MegaPrefs.updateCoreConfig { it.copy(blarggNtscMode = mode) }
                    onConfigChanged()
                },
            )

            // Interlaced video mode
            PauseChipSelectorRow(
                title = stringResource(R.string.sega_interlaced_title),
                options = listOf(
                    0 to "Bob",
                    1 to "Weave",
                    2 to "Progressive",
                ),
                selectedId = cfg.interlacedMode,
                onSelect = { mode ->
                    MegaPrefs.updateCoreConfig { it.copy(interlacedMode = mode) }
                    onConfigChanged()
                },
            )

            // Color correction & LCD ghosting
            StormDsSeekBarPreferenceCard(
                title = stringResource(R.string.pause_lcd_ghosting),
                valueText = "${cfg.lcdGhosting}%",
                value = cfg.lcdGhosting.toFloat(),
                valueRange = 0f..100f,
                onValueChangeFinished = { v ->
                    MegaPrefs.updateCoreConfig { it.copy(lcdGhosting = v.roundToInt().coerceIn(0, 100)) }
                    onConfigChanged()
                },
                horizontalPadding = 0.dp,
            )

            StormDsSwitchPreferenceCard(
                title = stringResource(R.string.fps_counter_title),
                summary = stringResource(R.string.fps_counter_sub),
                checked = cfg.showFpsCounter,
                onCheckedChange = { v ->
                    MegaPrefs.updateCoreConfig { it.copy(showFpsCounter = v) }
                },
                horizontalPadding = 0.dp,
            )

            StormDsSwitchPreferenceCard(
                title = stringResource(R.string.ctrl_skin_enabled),
                summary = stringResource(R.string.ctrl_skin_enabled_sub),
                checked = cfg.consoleSkinEnabled,
                onCheckedChange = { v ->
                    MegaPrefs.setConsoleSkinEnabled(v)
                    onConfigChanged()
                },
                horizontalPadding = 0.dp,
            )
            Spacer(Modifier.height(6.dp))
        }
    }

    if (showShaders) {
        StormShaderGalleryDialog(
            initialSystem = system,
            liveFrameBitmap = livePreviewBitmap,
            onApplied = { _, filterId, slangpPath ->
                MegaPrefs.updateOverlayProfile(system) {
                    it.copy(shaderOverlay = filterId, retroArchShaderPath = slangpPath)
                }
                if (slangpPath.isBlank()) {
                    MegaPrefs.updateCoreConfig { it.copy(videoFilter = filterId) }
                }
                onConfigChanged()
                showShaders = false
            },
            onDismiss = { showShaders = false },
        )
    }
}

@Composable
internal fun PauseAudioMixerDialog(
    onConfigChanged: () -> Unit,
    onDismiss: () -> Unit,
) {
    val cfg by MegaPrefs.coreConfigState

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.pause_audio),
        icon = Icons.Filled.VolumeUp,
        maxWidth = 680.dp,
        maxHeightFraction = 0.86f,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            StormDsSwitchPreferenceCard(
                title = stringResource(R.string.pause_audio),
                checked = !cfg.audioMuted,
                onCheckedChange = { enabled ->
                    MegaPrefs.updateCoreConfig { it.copy(audioMuted = !enabled) }
                    onConfigChanged()
                },
                horizontalPadding = 0.dp,
            )

            StormDsSeekBarPreferenceCard(
                title = "Master",
                valueText = "${(cfg.masterVolume * 100f).roundToInt()}%",
                value = cfg.masterVolume * 100f,
                valueRange = 0f..150f,
                onValueChangeFinished = { v ->
                    MegaPrefs.updateCoreConfig { it.copy(masterVolume = (v / 100f).coerceIn(0f, 1.5f)) }
                    onConfigChanged()
                },
                horizontalPadding = 0.dp,
            )

            PauseChipSelectorRow(
                title = stringResource(R.string.sega_fm_core_title),
                options = listOf(
                    0 to "MAME YM2612",
                    1 to "Nuked OPN2",
                    2 to "Nuked YM3438",
                ),
                selectedId = cfg.fmCore,
                onSelect = { id ->
                    MegaPrefs.updateCoreConfig { it.copy(fmCore = id) }
                    onConfigChanged()
                },
            )

            StormDsSeekBarPreferenceCard(
                title = "YM2612 / YM2413 FM",
                valueText = "${(cfg.fmVolume * 100f).roundToInt()}%",
                value = cfg.fmVolume * 100f,
                valueRange = 0f..200f,
                onValueChangeFinished = { v ->
                    MegaPrefs.updateCoreConfig { it.copy(fmVolume = (v / 100f).coerceIn(0f, 2f)) }
                    onConfigChanged()
                },
                horizontalPadding = 0.dp,
            )

            StormDsSeekBarPreferenceCard(
                title = "SN76489 PSG",
                valueText = "${(cfg.psgVolume * 100f).roundToInt()}%",
                value = cfg.psgVolume * 100f,
                valueRange = 0f..200f,
                onValueChangeFinished = { v ->
                    MegaPrefs.updateCoreConfig { it.copy(psgVolume = (v / 100f).coerceIn(0f, 2f)) }
                    onConfigChanged()
                },
                horizontalPadding = 0.dp,
            )

            StormDsSeekBarPreferenceCard(
                title = "Sega CD Audio (CD-DA)",
                valueText = "${(cfg.cddaVolume * 100f).roundToInt()}%",
                value = cfg.cddaVolume * 100f,
                valueRange = 0f..200f,
                onValueChangeFinished = { v ->
                    MegaPrefs.updateCoreConfig { it.copy(cddaVolume = (v / 100f).coerceIn(0f, 2f)) }
                    onConfigChanged()
                },
                horizontalPadding = 0.dp,
            )

            StormDsSeekBarPreferenceCard(
                title = "Sega CD PCM / 32X PWM",
                valueText = "${(cfg.pcmVolume * 100f).roundToInt()}%",
                value = cfg.pcmVolume * 100f,
                valueRange = 0f..200f,
                onValueChangeFinished = { v ->
                    MegaPrefs.updateCoreConfig { it.copy(pcmVolume = (v / 100f).coerceIn(0f, 2f)) }
                    onConfigChanged()
                },
                horizontalPadding = 0.dp,
            )

            PauseChipSelectorRow(
                title = "Audio Interpolation",
                options = listOf(
                    NativeCore.INTERP_NEAREST to "Nearest",
                    NativeCore.INTERP_LINEAR to "Linear",
                    NativeCore.INTERP_HERMITE to "Hermite",
                ),
                selectedId = cfg.audioInterpMode,
                onSelect = { id ->
                    MegaPrefs.updateCoreConfig { it.copy(audioInterpMode = id) }
                    onConfigChanged()
                },
            )
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
internal fun PauseChipSelectorRow(
    title: String,
    options: List<Pair<Int, String>>,
    selectedId: Int,
    onSelect: (Int) -> Unit,
) {
    val colors = watermelon
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            color = colors.text,
            fontFamily = SpaceGrotesk,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            options.forEach { (id, label) ->
                val sel = id == selectedId
                val shape = RoundedCornerShape(10.dp)
                val src = remember(title, id) { MutableInteractionSource() }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(shape)
                        .background(if (sel) colors.greenDim else colors.surface2)
                        .border(1.dp, if (sel) colors.green else colors.line, shape)
                        .stormTvFocusRing(src, shape = shape)
                        .clickable(interactionSource = src, indication = null) { onSelect(id) }
                        .padding(horizontal = 6.dp, vertical = 9.dp),
                ) {
                    Text(
                        text = label,
                        color = if (sel) colors.green else colors.text,
                        fontFamily = SpaceGrotesk,
                        fontSize = 11.5.sp,
                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
