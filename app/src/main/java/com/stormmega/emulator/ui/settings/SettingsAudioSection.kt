package com.stormmega.emulator.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.stormmega.emulator.R
import com.stormmega.emulator.model.MegaCoreConfig
import com.stormmega.emulator.ui.common.StormDsPreferenceCard
import com.stormmega.emulator.ui.common.StormDsPreferenceCategory
import com.stormmega.emulator.ui.common.StormDsSeekBarPreferenceCard
import com.stormmega.emulator.ui.common.StormDsSwitchPreferenceCard
import com.stormmega.emulator.ui.common.StormHintTrigger
import kotlin.math.roundToInt

@Composable
internal fun SettingsAudioSection(
    cfg: MegaCoreConfig,
    onUpdateConfig: ((MegaCoreConfig) -> MegaCoreConfig) -> Unit,
    onOpenChoice: (SettingsChoiceKind) -> Unit,
) {
    StormDsPreferenceCategory(
        title = stringResource(R.string.aud_cat_output),
        trailing = {
            StormHintTrigger(
                title = stringResource(R.string.aud_cat_output),
                message = stringResource(R.string.settings_sub_audio),
            )
        },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.aud_enable),
        checked = !cfg.audioMuted,
        onCheckedChange = { enabled -> onUpdateConfig { it.copy(audioMuted = !enabled) } },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.aud_mute_ff),
        checked = cfg.muteAudioOnFastForward,
        onCheckedChange = { m -> onUpdateConfig { it.copy(muteAudioOnFastForward = m) } },
    )
    StormDsSeekBarPreferenceCard(
        title = stringResource(R.string.aud_master),
        value = cfg.masterVolume,
        valueRange = 0f..2.0f,
        valueText = "${(cfg.masterVolume * 100f).roundToInt()}%",
        formatValue = { "${(it * 100f).roundToInt()}%" },
        onValueChangeFinished = { v -> onUpdateConfig { it.copy(masterVolume = v.coerceIn(0f, 2.0f)) } },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.aud_latency_title),
        summary = stringResource(R.string.aud_latency_ms_fmt, cfg.audioLatencyMs),
        onClick = { onOpenChoice(SettingsChoiceKind.AUDIO_LATENCY) },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.aud_highpass),
        summary = audioHighpassLabel(cfg.audioHighpassMode),
        onClick = { onOpenChoice(SettingsChoiceKind.AUDIO_HIGHPASS) },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.aud_interp_title),
        summary = audioInterpLabel(cfg.audioInterpMode),
        onClick = { onOpenChoice(SettingsChoiceKind.AUDIO_INTERP) },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.aud_drc),
        checked = cfg.dynamicRateControl,
        onCheckedChange = { c -> onUpdateConfig { it.copy(dynamicRateControl = c) } },
    )
    val panoLevel = cfg.audioStereoPanorama.coerceIn(0, 12)
    val panoSummary = if (panoLevel == 0) {
        stringResource(R.string.audio_stereo_panorama_off)
    } else {
        stringResource(R.string.audio_stereo_panorama_level, panoLevel)
    }
    StormDsPreferenceCard(
        title = stringResource(R.string.audio_stereo_panorama_title),
        summary = panoSummary,
        onClick = { onOpenChoice(SettingsChoiceKind.AUDIO_STEREO_PANORAMA) },
    )

    StormDsPreferenceCategory(stringResource(R.string.sega_fm_core_title))
    StormDsPreferenceCard(
        title = stringResource(R.string.sega_fm_core_title),
        summary = fmCoreLabel(cfg.fmCore),
        onClick = { onOpenChoice(SettingsChoiceKind.FM_CORE) },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.sega_fm_core_ym2413),
        summary = ym2413ModeLabel(cfg.ym2413FmMode),
        onClick = { onOpenChoice(SettingsChoiceKind.YM2413_MODE) },
    )
    StormDsSeekBarPreferenceCard(
        title = "FM (YM2612 / YM2413)",
        value = cfg.fmVolume,
        valueRange = 0f..2f,
        valueText = "${(cfg.fmVolume * 100f).roundToInt()}%",
        formatValue = { "${(it * 100f).roundToInt()}%" },
        onValueChangeFinished = { v -> onUpdateConfig { it.copy(fmVolume = v) } },
    )
    StormDsSeekBarPreferenceCard(
        title = "PSG (SN76489)",
        value = cfg.psgVolume,
        valueRange = 0f..2f,
        valueText = "${(cfg.psgVolume * 100f).roundToInt()}%",
        formatValue = { "${(it * 100f).roundToInt()}%" },
        onValueChangeFinished = { v -> onUpdateConfig { it.copy(psgVolume = v) } },
    )
    StormDsSeekBarPreferenceCard(
        title = "Sega CD PCM",
        value = cfg.pcmVolume,
        valueRange = 0f..2f,
        valueText = "${(cfg.pcmVolume * 100f).roundToInt()}%",
        formatValue = { "${(it * 100f).roundToInt()}%" },
        onValueChangeFinished = { v -> onUpdateConfig { it.copy(pcmVolume = v) } },
    )
    StormDsSeekBarPreferenceCard(
        title = "Sega CD CD-DA",
        value = cfg.cddaVolume,
        valueRange = 0f..2f,
        valueText = "${(cfg.cddaVolume * 100f).roundToInt()}%",
        formatValue = { "${(it * 100f).roundToInt()}%" },
        onValueChangeFinished = { v -> onUpdateConfig { it.copy(cddaVolume = v) } },
    )
}
