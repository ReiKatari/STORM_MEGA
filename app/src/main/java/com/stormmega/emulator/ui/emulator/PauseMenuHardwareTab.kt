package com.stormmega.emulator.ui.emulator

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Memory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.stormmega.emulator.R
import com.stormmega.emulator.data.MegaPrefs
import com.stormmega.emulator.model.ConsoleSystem
import com.stormmega.emulator.ui.common.StormChoiceOption
import com.stormmega.emulator.ui.common.StormDsDialogScaffold
import com.stormmega.emulator.ui.common.StormDsPreferenceCard
import com.stormmega.emulator.ui.common.StormDsSeekBarPreferenceCard
import com.stormmega.emulator.ui.common.StormDsSwitchPreferenceCard
import com.stormmega.emulator.ui.common.StormSettingsChoiceDialog
import com.stormmega.emulator.ui.theme.watermelon
import ru.stormgames.mega.NativeCore
import kotlin.math.roundToInt

/**
 * Authentic Sega Hardware Controls Dialog inside Pause Menu (ZERO GBA Sensors leftovers!):
 * - 3-Button / 6-Button Pad toggle.
 * - Sega CD Disc Swap & Tray Control (persists lastDiscIndex, MEGA-070).
 * - Port 1 & Port 2 Peripheral Device (Auto / 3-Btn / 6-Btn / Light Phaser / Menacer /
 *   Justifier / Sega Mega Mouse / Team Player 4P, MEGA-072).
 * - Lock-On Cartridge (None / Sonic & Knuckles / Game Genie / Pro Action Replay, MEGA-069).
 * - Region Override, CPU Overclock (locked to 100% in RA Hardcore), Remove Sprite Limit.
 */
@Composable
internal fun PauseHardwareControlsDialog(
    system: ConsoleSystem,
    raHardcoreActive: Boolean,
    cdDiscInfo: IntArray?,
    onPickSegaCdDisc: () -> Unit,
    onToggleCdTray: () -> Unit,
    onConfigChanged: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val cfg by MegaPrefs.coreConfigState
    var pickingPort by remember { mutableIntStateOf(-1) }
    var pickingLockOn by remember { mutableStateOf(false) }

    val deviceLabels = listOf(
        stringResource(R.string.sega_port_device_auto),
        stringResource(R.string.sega_port_device_3btn),
        stringResource(R.string.sega_port_device_6btn),
        "Light Phaser (Master System)",
        "Menacer (Genesis / MD)",
        "Konami Justifier",
        stringResource(R.string.sega_port_device_mouse),
        stringResource(R.string.sega_port_device_multitap),
    )

    val lockOnLabels = listOf(
        stringResource(R.string.sega_lock_on_none),
        stringResource(R.string.sega_lock_on_sonic_knuckles),
        stringResource(R.string.sega_lock_on_game_genie),
        stringResource(R.string.sega_lock_on_action_replay),
    )

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.sega_port_device_title),
        subtitle = system.label,
        icon = Icons.Filled.Memory,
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
            // 1. 3-Button / 6-Button Pad toggle
            if (system.isSixButtonSystem) {
                StormDsSwitchPreferenceCard(
                    title = stringResource(R.string.set_six_btn_pad),
                    summary = stringResource(if (cfg.sixButtonPad) R.string.pad_mode_6btn else R.string.pad_mode_3btn),
                    icon = Icons.Filled.Gamepad,
                    checked = cfg.sixButtonPad,
                    onCheckedChange = { enabled ->
                        MegaPrefs.updateCoreConfig { it.copy(sixButtonPad = enabled) }
                        onConfigChanged()
                    },
                    horizontalPadding = 0.dp,
                )
            }

            // 2. Port 1 & Port 2 Peripheral Hardware Selector (MEGA-072)
            StormDsPreferenceCard(
                title = "Port 1 (${stringResource(R.string.sega_port_device_title)})",
                summary = deviceLabels.getOrElse(cfg.port1Device) { deviceLabels.first() },
                icon = Icons.Filled.Gamepad,
                horizontalPadding = 0.dp,
                onClick = { pickingPort = 0 },
            )
            StormDsPreferenceCard(
                title = "Port 2 (${stringResource(R.string.sega_port_device_title)})",
                summary = deviceLabels.getOrElse(cfg.port2Device) { deviceLabels.first() },
                icon = Icons.Filled.Gamepad,
                horizontalPadding = 0.dp,
                onClick = { pickingPort = 1 },
            )

            // 3. Sega CD / Mega-CD Disc Swap & Tray Control (MEGA-070)
            if (system.isCdSystem) {
                val ejected = (cdDiscInfo?.getOrNull(0) ?: 0) != 0
                val curDisc = (cdDiscInfo?.getOrNull(1) ?: 0) + 1
                val totalDiscs = (cdDiscInfo?.getOrNull(2) ?: 1).coerceAtLeast(1)
                StormDsPreferenceCard(
                    title = stringResource(R.string.sega_disc_swap),
                    summary = "Disc $curDisc / $totalDiscs" + if (ejected) " (Tray Open)" else "",
                    icon = Icons.Filled.Album,
                    horizontalPadding = 0.dp,
                    onClick = onPickSegaCdDisc,
                )
                StormDsSwitchPreferenceCard(
                    title = "CD Drive Tray Ejected",
                    checked = ejected,
                    onCheckedChange = { onToggleCdTray() },
                    horizontalPadding = 0.dp,
                )
            }

            // 4. Lock-On Cartridge Slot (MEGA-069)
            StormDsPreferenceCard(
                title = stringResource(R.string.sega_lock_on_title),
                summary = lockOnLabels.getOrElse(cfg.lockOnMode) { lockOnLabels.first() },
                icon = Icons.Filled.Extension,
                horizontalPadding = 0.dp,
                onClick = { pickingLockOn = true },
            )

            // 5. Console Region Override
            PauseChipSelectorRow(
                title = "Region",
                options = listOf(
                    NativeCore.REGION_AUTO to "Auto",
                    NativeCore.REGION_USA to "USA",
                    NativeCore.REGION_JPN to "JPN",
                    NativeCore.REGION_EUR to "EUR",
                ),
                selectedId = cfg.regionOverride,
                onSelect = { reg ->
                    MegaPrefs.updateCoreConfig { it.copy(regionOverride = reg) }
                    onConfigChanged()
                },
            )

            // 6. CPU Overclock & Remove Sprite Limit
            StormDsSeekBarPreferenceCard(
                title = stringResource(R.string.sys_overclock),
                summary = if (raHardcoreActive) stringResource(R.string.ra_hardcore_blocked_overclock) else null,
                valueText = "${if (raHardcoreActive) 100 else cfg.cpuOverclockPct}%",
                value = (if (raHardcoreActive) 100 else cfg.cpuOverclockPct).toFloat(),
                valueRange = 50f..200f,
                enabled = !raHardcoreActive,
                onValueChangeFinished = { v ->
                    MegaPrefs.updateCoreConfig { it.copy(cpuOverclockPct = v.roundToInt().coerceIn(50, 200)) }
                    onConfigChanged()
                },
                horizontalPadding = 0.dp,
            )

            StormDsSwitchPreferenceCard(
                title = "Remove Sprite Limit",
                checked = cfg.removeSpriteLimit,
                onCheckedChange = { v ->
                    MegaPrefs.updateCoreConfig { it.copy(removeSpriteLimit = v) }
                    onConfigChanged()
                },
                horizontalPadding = 0.dp,
            )
            Spacer(Modifier.height(6.dp))
        }
    }

    if (pickingPort in 0..1) {
        val currentIdx = if (pickingPort == 0) cfg.port1Device else cfg.port2Device
        StormSettingsChoiceDialog(
            title = "Port ${pickingPort + 1}",
            subtitle = stringResource(R.string.sega_port_device_summary),
            icon = Icons.Filled.Gamepad,
            options = deviceLabels.map { StormChoiceOption(title = it) },
            selectedIndex = currentIdx.coerceIn(0, deviceLabels.lastIndex),
            onSelect = { idx ->
                MegaPrefs.updateCoreConfig { cur ->
                    if (pickingPort == 0) cur.copy(port1Device = idx) else cur.copy(port2Device = idx)
                }
                onConfigChanged()
            },
            onDismiss = { pickingPort = -1 },
        )
    }

    if (pickingLockOn) {
        StormSettingsChoiceDialog(
            title = stringResource(R.string.sega_lock_on_title),
            subtitle = stringResource(R.string.sega_lock_on_summary),
            icon = Icons.Filled.Extension,
            options = lockOnLabels.map { StormChoiceOption(title = it) },
            selectedIndex = cfg.lockOnMode.coerceIn(0, lockOnLabels.lastIndex),
            onSelect = { idx ->
                MegaPrefs.updateCoreConfig { it.copy(lockOnMode = idx) }
                onConfigChanged()
            },
            onDismiss = { pickingLockOn = false },
        )
    }
}
