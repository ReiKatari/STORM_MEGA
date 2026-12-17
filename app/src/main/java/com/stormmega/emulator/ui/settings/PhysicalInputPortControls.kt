package com.stormmega.emulator.ui.settings

import android.hardware.input.InputManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.stormmega.emulator.R
import com.stormmega.emulator.data.MegaGamepadPortPrefs
import com.stormmega.emulator.data.MegaPrefs
import com.stormmega.emulator.ui.common.StormDsPreferenceCard
import com.stormmega.emulator.ui.common.StormDsSeekBarPreferenceCard
import com.stormmega.emulator.ui.common.StormDsSwitchPreferenceCard
import com.stormmega.emulator.ui.emulator.EmulatorInputBridge

@Composable
internal fun MegaPlayerPortExtraControls(
    activePlayer: Int,
    refreshTick: Int,
    onMutated: () -> Unit,
) {
    val context = LocalContext.current
    val connectedPads = remember(refreshTick, activePlayer) {
        val im = context.getSystemService(InputManager::class.java)
        im?.inputDeviceIds?.toList()?.mapNotNull { id ->
            val dev = im.getInputDevice(id) ?: return@mapNotNull null
            if (!EmulatorInputBridge.isRealPhysicalGamepad(dev)) return@mapNotNull null
            dev.descriptor.orEmpty() to (dev.name?.trim().orEmpty().ifBlank { "Gamepad #${dev.id}" })
        } ?: emptyList()
    }
    val assignedDesc = remember(refreshTick, activePlayer) {
        MegaGamepadPortPrefs.getPlayerDeviceDescriptor(context, activePlayer)
    }
    val assignedLabel = remember(assignedDesc, connectedPads) {
        if (assignedDesc.isBlank()) "Auto"
        else connectedPads.firstOrNull { it.first == assignedDesc }?.second ?: assignedDesc.take(18)
    }
    StormDsPreferenceCard(
        title = "${stringResource(R.string.input_assigned_controller)} (${activePlayer + 1}P)",
        summary = assignedLabel,
        horizontalPadding = 0.dp,
        onClick = {
            val options = listOf("") + connectedPads.map { it.first }
            val idx = options.indexOf(assignedDesc).coerceAtLeast(0)
            MegaGamepadPortPrefs.setPlayerDeviceDescriptor(context, activePlayer, options[(idx + 1) % options.size])
            onMutated()
        },
    )
    val vib = remember(refreshTick, activePlayer) {
        MegaGamepadPortPrefs.isPlayerVibrationEnabled(context, activePlayer)
    }
    StormDsSwitchPreferenceCard(
        title = "${stringResource(R.string.overlay_haptics)} (${activePlayer + 1}P)",
        summary = stringResource(R.string.sensor_rumble),
        checked = vib,
        horizontalPadding = 0.dp,
        onCheckedChange = {
            MegaGamepadPortPrefs.setPlayerVibrationEnabled(context, activePlayer, it)
            onMutated()
        },
    )
}

@Composable
internal fun MegaPlayerTurboRateCard(
    activePlayer: Int,
    refreshTick: Int,
    onMutated: () -> Unit,
) {
    val context = LocalContext.current
    val hz = remember(refreshTick, activePlayer, MegaPrefs.coreConfigState.value.turboRateHz) {
        MegaGamepadPortPrefs.getPlayerTurboRateHz(context, activePlayer)
    }
    StormDsSeekBarPreferenceCard(
        title = "${stringResource(R.string.ctrl_turbo_rate)} (${activePlayer + 1}P)",
        valueText = "$hz Hz",
        value = hz.toFloat(),
        valueRange = 5f..30f,
        steps = 24,
        formatValue = { "${kotlin.math.round(it).toInt().coerceIn(5, 30)} Hz" },
        horizontalPadding = 0.dp,
        onValueChangeFinished = { v ->
            MegaGamepadPortPrefs.setPlayerTurboRateHz(context, activePlayer, kotlin.math.round(v).toInt().coerceIn(5, 30))
            onMutated()
        },
    )
}
