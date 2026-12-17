package com.stormmega.emulator.ui.settings

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormmega.emulator.R
import com.stormmega.emulator.data.MegaBiosEntryStatus
import com.stormmega.emulator.data.MegaConfigDefaults
import com.stormmega.emulator.data.MegaPrefs
import com.stormmega.emulator.model.FastForwardMode
import com.stormmega.emulator.model.MegaCoreConfig
import com.stormmega.emulator.ui.common.StormDsPreferenceCard
import com.stormmega.emulator.ui.common.StormDsPreferenceCategory
import com.stormmega.emulator.ui.common.StormDsSeekBarPreferenceCard
import com.stormmega.emulator.ui.common.StormDsSwitchPreferenceCard
import com.stormmega.emulator.ui.common.stormTvFocusRing
import com.stormmega.emulator.ui.theme.SpaceGrotesk
import com.stormmega.emulator.ui.theme.WatermelonMono
import com.stormmega.emulator.ui.theme.watermelon
import ru.stormgames.mega.NativeCore

@Composable
internal fun SettingsCoreBiosSection(
    cfg: MegaCoreConfig,
    biosStatuses: List<MegaBiosEntryStatus>,
    onUpdateConfig: ((MegaCoreConfig) -> MegaCoreConfig) -> Unit,
    onOpenChoice: (SettingsChoiceKind) -> Unit,
    onImportBios: (String) -> Unit,
    onResetBios: (String) -> Unit,
    onVerifyBios: () -> Unit,
) {
    val context = LocalContext.current
    val effectiveProfile = remember(cfg.optimizationProfile) { MegaPrefs.getEffectiveOptimizationProfile() }
    val ramMb = remember {
        runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val mi = ActivityManager.MemoryInfo()
            am?.getMemoryInfo(mi)
            (mi.totalMem / (1024L * 1024L)).toInt()
        }.getOrDefault(0)
    }
    val recommendedProfile = remember(ramMb) {
        if (ramMb in 1..3200 || Build.SUPPORTED_64_BIT_ABIS.isEmpty()) NativeCore.OPT_LITE else NativeCore.OPT_BALANCED
    }
    val maxRewindMb = remember { MegaConfigDefaults.maxRewindBufferMb() }

    StormDsPreferenceCategory(stringResource(R.string.set_system_title))
    StormDsPreferenceCard(
        title = stringResource(R.string.opt_profile_title),
        summary = "${optimizationProfileLabel(effectiveProfile)}\n" +
            stringResource(R.string.opt_device_info_fmt, Build.MODEL ?: "Android", ramMb, optimizationProfileLabel(recommendedProfile)),
        onClick = { onOpenChoice(SettingsChoiceKind.OPTIMIZATION_PROFILE) },
    )
    StormDsSwitchPreferenceCard(
        title = NativeCore.COMPILER_BRAND_NAME,
        summary = compilerModeLabel(cfg),
        checked = cfg.enableStormCompiler,
        onCheckedChange = { enabled -> onUpdateConfig { it.copy(enableStormCompiler = enabled) } },
    )
    if (cfg.enableStormCompiler) {
        StormDsPreferenceCard(
            title = stringResource(R.string.storm_compiler_mode_title),
            summary = compilerModeLabel(cfg),
            onClick = { onOpenChoice(SettingsChoiceKind.STORM_COMPILER_MODE) },
        )
    }
    StormDsPreferenceCard(
        title = stringResource(R.string.info_region),
        summary = regionOverrideLabel(cfg.regionOverride),
        onClick = { onOpenChoice(SettingsChoiceKind.REGION_OVERRIDE) },
    )

    StormDsPreferenceCategory(stringResource(R.string.sega_port_device_title))
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.set_six_btn_pad),
        checked = cfg.sixButtonPad,
        onCheckedChange = { c -> onUpdateConfig { it.copy(sixButtonPad = c) } },
    )
    StormDsPreferenceCard(
        title = "${stringResource(R.string.sega_port_device_title)} (P1)",
        summary = portDeviceLabel(cfg.port1Device),
        onClick = { onOpenChoice(SettingsChoiceKind.PORT1_DEVICE) },
    )
    StormDsPreferenceCard(
        title = "${stringResource(R.string.sega_port_device_title)} (P2)",
        summary = portDeviceLabel(cfg.port2Device),
        onClick = { onOpenChoice(SettingsChoiceKind.PORT2_DEVICE) },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.sega_lock_on_title),
        summary = lockOnModeLabel(cfg.lockOnMode),
        onClick = { onOpenChoice(SettingsChoiceKind.LOCK_ON_MODE) },
    )

    StormDsPreferenceCategory(stringResource(R.string.ff_speed_title))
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

    StormDsPreferenceCategory(stringResource(R.string.sys_cat_cpu))
    StormDsPreferenceCard(
        title = stringResource(R.string.sys_run_ahead),
        summary = if (cfg.runAheadFrames == 0) stringResource(R.string.cc_off) else "${cfg.runAheadFrames}",
        onClick = { onOpenChoice(SettingsChoiceKind.RUN_AHEAD) },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.sys_frame_skip),
        summary = if (cfg.frameSkip == 0) stringResource(R.string.cc_off) else "${cfg.frameSkip}",
        onClick = { onOpenChoice(SettingsChoiceKind.FRAME_SKIP) },
    )
    StormDsSeekBarPreferenceCard(
        title = stringResource(R.string.sys_overclock),
        value = cfg.cpuOverclockPct.toFloat(),
        valueRange = 50f..200f,
        steps = 5,
        valueText = if (MegaPrefs.raHardcoreState.value) stringResource(R.string.set_overclock_hardcore) else "${cfg.cpuOverclockPct}%",
        formatValue = { "${(it.toInt() / 25 * 25).coerceIn(50, 200)}%" },
        enabled = !MegaPrefs.raHardcoreState.value,
        onValueChangeFinished = { v -> onUpdateConfig { it.copy(cpuOverclockPct = (v.toInt() / 25 * 25).coerceIn(50, 200)) } },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.sys_rewind),
        checked = cfg.rewindEnabled,
        onCheckedChange = { c -> onUpdateConfig { it.copy(rewindEnabled = c) } },
    )
    if (cfg.rewindEnabled) {
        StormDsSeekBarPreferenceCard(
            title = stringResource(R.string.sys_rewind),
            value = cfg.rewindBufferMb.coerceIn(2, maxRewindMb).toFloat(),
            valueRange = 2f..maxRewindMb.toFloat(),
            valueText = "${cfg.rewindBufferMb.coerceIn(2, maxRewindMb)} MB",
            formatValue = { "${it.toInt().coerceIn(2, maxRewindMb)} MB" },
            onValueChangeFinished = { v -> onUpdateConfig { it.copy(rewindBufferMb = v.toInt().coerceIn(2, maxRewindMb)) } },
        )
    }
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.sys_skip_bios),
        checked = cfg.skipBiosIntro,
        onCheckedChange = { c -> onUpdateConfig { it.copy(skipBiosIntro = c) } },
    )

    StormDsPreferenceCategory(stringResource(R.string.bios_manager_title))
    StormDsPreferenceCard(
        title = stringResource(R.string.bios_manager_verify),
        summary = stringResource(R.string.bios_manager_summary),
        onClick = onVerifyBios,
    )
    biosStatuses.forEach { status ->
        MegaBiosStatusCard(
            status = status,
            onImportCustom = { onImportBios(status.key) },
            onResetBuiltIn = { onResetBios(status.key) },
        )
    }
}

@Composable
private fun MegaBiosStatusCard(
    status: MegaBiosEntryStatus,
    onImportCustom: () -> Unit,
    onResetBuiltIn: () -> Unit,
) {
    val colors = watermelon
    val source = status.source
    val isUserOverride = source == "USER_OVERRIDE"
    val isMissing = source == "MISSING"
    val isVerified = status.isVerified

    val statusText = when {
        isMissing -> stringResource(R.string.bios_manager_status_missing)
        isVerified -> stringResource(R.string.bios_manager_status_found)
        else -> stringResource(R.string.bios_ok_fmt, source)
    }
    val statusAccent = when {
        isMissing -> colors.red
        isVerified -> colors.green
        else -> Color(0xFFF59E0B)
    }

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
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = status.fileName,
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (status.requiredFor.isNotBlank()) {
                    Text(
                        text = status.requiredFor,
                        color = colors.text2,
                        fontFamily = SpaceGrotesk,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(statusAccent.copy(alpha = 0.16f))
                    .border(1.dp, statusAccent.copy(alpha = 0.50f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text(
                    text = statusText,
                    color = statusAccent,
                    fontFamily = SpaceGrotesk,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (!isMissing) {
            val details = buildString {
                appendLine("$source | ${status.sizeBytes} B | CRC32: ${status.crc32Hex}")
                if (status.sha256Hex.isNotBlank()) {
                    append("SHA-256: ${status.sha256Hex}")
                }
            }.trimEnd()
            Text(
                text = details,
                color = colors.text2,
                fontFamily = WatermelonMono,
                fontSize = 10.5.sp,
                lineHeight = 15.sp,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val importSrc = remember { MutableInteractionSource() }
            val resetSrc = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.greenDim)
                    .border(1.dp, colors.green.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                    .stormTvFocusRing(importSrc, shape = RoundedCornerShape(10.dp))
                    .clickable(interactionSource = importSrc, indication = LocalIndication.current, onClick = onImportCustom)
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.bios_manager_import),
                    color = colors.green,
                    fontFamily = SpaceGrotesk,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isUserOverride) colors.red.copy(alpha = 0.14f) else colors.surface2)
                    .border(
                        1.dp,
                        if (isUserOverride) colors.red.copy(alpha = 0.55f) else colors.line,
                        RoundedCornerShape(10.dp),
                    )
                    .let { m ->
                        if (isUserOverride) {
                            m.stormTvFocusRing(resetSrc, shape = RoundedCornerShape(10.dp))
                                .clickable(interactionSource = resetSrc, indication = LocalIndication.current, onClick = onResetBuiltIn)
                        } else {
                            m
                        }
                    }
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.reset),
                    color = if (isUserOverride) colors.red else colors.text3,
                    fontFamily = SpaceGrotesk,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
