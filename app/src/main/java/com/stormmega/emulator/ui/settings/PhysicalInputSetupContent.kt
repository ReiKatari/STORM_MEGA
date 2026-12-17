package com.stormmega.emulator.ui.settings

import android.content.Context
import android.hardware.input.InputManager
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormmega.emulator.R
import com.stormmega.emulator.data.MegaGamepadPortPrefs
import com.stormmega.emulator.data.MegaPrefs
import com.stormmega.emulator.model.ConsoleSystem
import com.stormmega.emulator.model.PhysicalAction
import com.stormmega.emulator.ui.common.StormDsSeekBarPreferenceCard
import com.stormmega.emulator.ui.emulator.EmulatorInputBridge
import com.stormmega.emulator.ui.emulator.overlay.ButtonThemeManager
import com.stormmega.emulator.ui.emulator.overlay.MegaButtonStyle
import com.stormmega.emulator.ui.theme.SpaceGrotesk
import com.stormmega.emulator.ui.theme.watermelon

internal val CONSOLE_ACTIONS = listOf(
    PhysicalAction.UP,
    PhysicalAction.DOWN,
    PhysicalAction.LEFT,
    PhysicalAction.RIGHT,
    PhysicalAction.A,
    PhysicalAction.B,
    PhysicalAction.C,
    PhysicalAction.X,
    PhysicalAction.Y,
    PhysicalAction.Z,
    PhysicalAction.START,
    PhysicalAction.MODE,
)

internal val TURBO_ACTIONS = listOf(
    PhysicalAction.TURBO_A,
    PhysicalAction.TURBO_B,
    PhysicalAction.TURBO_C,
    PhysicalAction.TURBO_X,
    PhysicalAction.TURBO_Y,
    PhysicalAction.TURBO_Z,
)

internal val MEGA_EXTRA_ACTIONS = listOf(
    PhysicalAction.PAUSE,
    PhysicalAction.COIN,
    PhysicalAction.PICO_RED,
    PhysicalAction.PICO_PEN,
    PhysicalAction.PAGE_PREV,
    PhysicalAction.PAGE_NEXT,
)

internal val HOTKEY_ACTIONS = listOf(
    PhysicalAction.OPEN_MENU,
    PhysicalAction.FAST_FORWARD,
    PhysicalAction.HOLD_FAST_FORWARD,
    PhysicalAction.REWIND,
    PhysicalAction.SLOW_MOTION,
    PhysicalAction.FRAME_ADVANCE,
    PhysicalAction.QUICK_SAVE,
    PhysicalAction.QUICK_LOAD,
    PhysicalAction.SAVE_SLOT_PREV,
    PhysicalAction.SAVE_SLOT_NEXT,
    PhysicalAction.TAKE_SCREENSHOT,
    PhysicalAction.TOGGLE_SOFT_INPUT,
    PhysicalAction.SCREEN_VIEW_LOCK,
    PhysicalAction.LOCK_ROTATION,
    PhysicalAction.CYCLE_LAYOUT,
    PhysicalAction.RESET_ROM,
)

@Composable
fun PhysicalInputSetupContent(
    awaitingAction: PhysicalAction?,
    selectedPlayer: Int = 0,
    onSelectPlayer: (Int) -> Unit = {},
    onStartBind: (PhysicalAction) -> Unit,
    onCancelBind: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    var refreshTick by remember { mutableIntStateOf(0) }
    var activePlayer by remember { mutableIntStateOf(selectedPlayer.coerceIn(0, MegaGamepadPortPrefs.MAX_PLAYERS - 1)) }
    LaunchedEffect(selectedPlayer) {
        activePlayer = selectedPlayer.coerceIn(0, MegaGamepadPortPrefs.MAX_PLAYERS - 1)
    }
    val activeStyle = remember(MegaPrefs.overlayStateFor(ConsoleSystem.MEGA_DRIVE).value.buttonStyle) {
        ButtonThemeManager.resolve(
            MegaPrefs.overlayStateFor(ConsoleSystem.MEGA_DRIVE).value.buttonStyle,
            ConsoleSystem.MEGA_DRIVE,
        )
    }

    val playerActions = if (activePlayer == 0) PhysicalAction.entries else CONSOLE_ACTIONS + TURBO_ACTIONS
    val mappedCount = remember(refreshTick, awaitingAction, activePlayer) {
        playerActions.count { MegaGamepadPortPrefs.getPlayerKeyCodeForAction(context, activePlayer, it) != 0 }
    }
    val p1Mapped = remember(refreshTick, awaitingAction) {
        PhysicalAction.entries.count { MegaGamepadPortPrefs.getPlayerKeyCodeForAction(context, 0, it) != 0 }
    }
    val p2Mapped = remember(refreshTick, awaitingAction) {
        (CONSOLE_ACTIONS + TURBO_ACTIONS).count { MegaGamepadPortPrefs.getPlayerKeyCodeForAction(context, 1, it) != 0 }
    }
    val connectedPads = remember(refreshTick) {
        val im = context.getSystemService(Context.INPUT_SERVICE) as? InputManager
        im?.inputDeviceIds?.toList()?.mapNotNull { id ->
            val dev = im.getInputDevice(id) ?: return@mapNotNull null
            if (EmulatorInputBridge.isRealPhysicalGamepad(dev)) dev.name ?: "Gamepad #$id" else null
        } ?: emptyList()
    }
    DisposableEffect(context) {
        val im = context.getSystemService(Context.INPUT_SERVICE) as? InputManager
        val listener = object : InputManager.InputDeviceListener {
            override fun onInputDeviceAdded(deviceId: Int) { refreshTick++ }
            override fun onInputDeviceRemoved(deviceId: Int) { refreshTick++ }
            override fun onInputDeviceChanged(deviceId: Int) { refreshTick++ }
        }
        im?.registerInputDeviceListener(listener, Handler(Looper.getMainLooper()))
        onDispose { runCatching { im?.unregisterInputDeviceListener(listener) } }
    }
    val p1Cyan = Color(0xFF00E5FF)
    val p2Emerald = Color(0xFF22C55E)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                Triple(0, stringResource(R.string.player_1), p1Cyan to p1Mapped),
                Triple(1, stringResource(R.string.player_2), p2Emerald to p2Mapped),
            ).forEach { (slot, title, pair) ->
                val (accent, count) = pair
                val isSelected = activePlayer == slot
                val cardShape = RoundedCornerShape(12.dp)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(cardShape)
                        .background(if (isSelected) accent.copy(alpha = 0.16f) else colors.surface2)
                        .border(if (isSelected) 1.6.dp else 1.dp, if (isSelected) accent else colors.line, cardShape)
                        .clickable {
                            if (activePlayer != slot) {
                                activePlayer = slot
                                onSelectPlayer(slot)
                                refreshTick++
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.SportsEsports, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                        Text(
                            text = title,
                            color = if (isSelected) accent else colors.text,
                            fontFamily = SpaceGrotesk,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = stringResource(R.string.gamepad_port_card_status_fmt, count),
                        color = colors.text2,
                        fontSize = 11.sp,
                        maxLines = 1,
                    )
                }
            }
        }


        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (slot in 2 until 4) {
                val isSelected = activePlayer == slot
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isSelected) colors.greenDim else colors.surface2)
                        .border(1.2.dp, if (isSelected) colors.green else colors.line, RoundedCornerShape(10.dp))
                        .clickable {
                            if (activePlayer != slot) {
                                activePlayer = slot
                                onSelectPlayer(slot)
                                refreshTick++
                            }
                        }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "${slot + 1}P",
                        color = if (isSelected) colors.green else colors.text2,
                        fontFamily = SpaceGrotesk,
                        fontSize = 12.5.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .weight(2f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surface2)
                    .border(1.dp, p1Cyan.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                    .clickable {
                        MegaGamepadPortPrefs.swapPlayer1AndPlayer2(context)
                        refreshTick++
                    }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Icon(Icons.Filled.SwapHoriz, contentDescription = null, tint = p1Cyan, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text(
                    text = stringResource(R.string.gamepad_p1_p2_swap),
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }


        MegaPlayerPortExtraControls(activePlayer = activePlayer, refreshTick = refreshTick, onMutated = { refreshTick++ })

        val playerDeadzone = remember(refreshTick, activePlayer) {
            MegaGamepadPortPrefs.getPlayerDeadzonePercent(context, activePlayer)
        }
        StormDsSeekBarPreferenceCard(
            title = "Deadzone (${activePlayer + 1}P)",
            valueText = "$playerDeadzone%",
            value = playerDeadzone.toFloat(),
            valueRange = 5f..70f,
            steps = 12,
            formatValue = { "${kotlin.math.round(it).toInt().coerceIn(5, 70)}%" },
            horizontalPadding = 0.dp,
            onValueChangeFinished = { v ->
                MegaGamepadPortPrefs.setPlayerDeadzonePercent(context, activePlayer, kotlin.math.round(v).toInt())
                refreshTick++
            },
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surface2)
                .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(R.string.gamepad_connected_devices),
                color = colors.text2,
                fontFamily = SpaceGrotesk,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
            )
            if (connectedPads.isEmpty()) {
                Text(stringResource(R.string.gamepad_no_devices), color = colors.text3, fontSize = 11.sp)
            } else {
                connectedPads.forEachIndexed { idx, padName ->
                    val portAccent = if (idx == 0) p1Cyan else if (idx == 1) p2Emerald else colors.text2
                    Text(
                        text = "${idx + 1}P: $padName",
                        color = portAccent,
                        fontFamily = SpaceGrotesk,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }


        if (awaitingAction != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.greenDim)
                    .border(1.5.dp, colors.green, RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                ConsoleButtonCap3D(
                    action = awaitingAction,
                                        size = 38.dp,
                    isHighlighted = true,
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${actionLabel(awaitingAction)}: ${stringResource(R.string.input_press_any)}",
                        color = colors.green,
                        fontFamily = SpaceGrotesk,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.input_waiting_sub),
                        color = colors.text2,
                        fontSize = 11.sp,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.surface2)
                        .border(1.dp, colors.line, RoundedCornerShape(8.dp))
                        .clickable(onClick = onCancelBind)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text(stringResource(R.string.cancel), color = colors.text, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }


        InputSummaryCard3D(
            mappedCount = mappedCount,
            totalCount = playerActions.size,
            style = activeStyle,
            onAutoMap = {
                MegaGamepadPortPrefs.resetPlayerKeyMappings(context, activePlayer)
                refreshTick++
            },
            onClearAll = {
                MegaGamepadPortPrefs.clearAllPlayerKeyMappings(context, activePlayer)
                refreshTick++
            },
        )

        InputSectionHeader(
            title = "${stringResource(R.string.input_group_console)} (${activePlayer + 1}P)",
            icon = Icons.Filled.SportsEsports,
            accent = activeStyle.glow,
        )
        CONSOLE_ACTIONS.forEach { action ->
            val keyCode = remember(refreshTick, awaitingAction, activePlayer) {
                MegaGamepadPortPrefs.getPlayerKeyCodeForAction(context, activePlayer, action)
            }
            InputRow3D(
                action = action,
                keyCode = keyCode,
                                isBeingConfigured = awaitingAction == action,
                onClick = { onStartBind(action) },
                onClearClick = {
                    MegaGamepadPortPrefs.clearPlayerKeyCodeForAction(context, activePlayer, action)
                    refreshTick++
                },
            )
        }

        Spacer(Modifier.height(4.dp))

        InputSectionHeader(
            title = stringResource(R.string.ctrl_turbo_section),
            icon = Icons.Filled.Bolt,
            accent = Color(0xFFF59E0B),
        )
        if (activePlayer == 0) {
            val coreCfg = MegaPrefs.coreConfigState.value
            StormDsSeekBarPreferenceCard(
                title = stringResource(R.string.ctrl_turbo_rate),
                valueText = "${coreCfg.turboRateHz} Hz",
                value = coreCfg.turboRateHz.toFloat(),
                valueRange = 5f..30f,
                steps = 24,
                formatValue = { "${kotlin.math.round(it).toInt().coerceIn(5, 30)} Hz" },
                horizontalPadding = 0.dp,
                onValueChangeFinished = { v ->
                    val hz = kotlin.math.round(v).toInt().coerceIn(5, 30)
                    MegaPrefs.updateCoreConfig { it.copy(turboRateHz = hz) }
                },
            )
        }
        TURBO_ACTIONS.forEach { action ->
            val keyCode = remember(refreshTick, awaitingAction, activePlayer) {
                MegaGamepadPortPrefs.getPlayerKeyCodeForAction(context, activePlayer, action)
            }
            InputRow3D(
                action = action,
                keyCode = keyCode,
                                isBeingConfigured = awaitingAction == action,
                onClick = { onStartBind(action) },
                onClearClick = {
                    MegaGamepadPortPrefs.clearPlayerKeyCodeForAction(context, activePlayer, action)
                    refreshTick++
                },
            )
        }

        if (activePlayer == 0) {
            Spacer(Modifier.height(4.dp))

            InputSectionHeader(
                title = stringResource(R.string.input_group_sega_special),
                icon = Icons.Filled.SportsEsports,
                accent = activeStyle.glow,
            )
            MEGA_EXTRA_ACTIONS.forEach { action ->
                val keyCode = remember(refreshTick, awaitingAction, activePlayer) {
                    MegaGamepadPortPrefs.getPlayerKeyCodeForAction(context, activePlayer, action)
                }
                InputRow3D(
                    action = action,
                    keyCode = keyCode,
                                        isBeingConfigured = awaitingAction == action,
                    onClick = { onStartBind(action) },
                    onClearClick = {
                        MegaGamepadPortPrefs.clearPlayerKeyCodeForAction(context, activePlayer, action)
                        refreshTick++
                    },
                )
            }

            Spacer(Modifier.height(4.dp))

            InputSectionHeader(
                title = stringResource(R.string.input_group_hotkeys),
                icon = Icons.Filled.Bolt,
                accent = colors.green,
            )
            HOTKEY_ACTIONS.forEach { action ->
                val keyCode = remember(refreshTick, awaitingAction, activePlayer) {
                    MegaGamepadPortPrefs.getPlayerKeyCodeForAction(context, activePlayer, action)
                }
                InputRow3D(
                    action = action,
                    keyCode = keyCode,
                                        isBeingConfigured = awaitingAction == action,
                    onClick = { onStartBind(action) },
                    onClearClick = {
                        MegaGamepadPortPrefs.clearPlayerKeyCodeForAction(context, activePlayer, action)
                        refreshTick++
                    },
                )
            }
        }

    }
}

@Composable
internal fun InputSummaryCard3D(
    mappedCount: Int,
    totalCount: Int,
    style: MegaButtonStyle,
    onAutoMap: () -> Unit,
    onClearAll: () -> Unit,
) {
    val colors = watermelon
    val shape = RoundedCornerShape(16.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.Black.copy(alpha = if (colors.isDark) 0.45f else 0.14f))
            .padding(bottom = 3.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(Brush.verticalGradient(listOf(colors.surface2, colors.surface)))
                .border(1.2.dp, style.glow.copy(alpha = 0.45f), shape)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Mini3DCap("A", style.btnATop to style.btnABottom, style.glow)
                    Mini3DCap("B", style.btnBTop to style.btnBBottom, style.glow)
                    Mini3DCap("C", style.btnCTop to style.btnCBottom, style.glow)
                    Mini3DCap("X", style.upperRowTop to style.upperRowBottom, style.glow)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.ctrl_gamepad),
                        color = colors.text,
                        fontFamily = SpaceGrotesk,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(colors.greenDim)
                            .border(1.dp, colors.green.copy(alpha = 0.40f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.input_mapped_count_fmt, mappedCount, totalCount),
                            color = colors.green,
                            fontFamily = SpaceGrotesk,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Elevated3DActionButton(
                    label = stringResource(R.string.input_auto_map),
                    icon = Icons.Filled.AutoFixHigh,
                    accent = colors.green,
                    onClick = onAutoMap,
                    modifier = Modifier.weight(1f),
                )
                Elevated3DActionButton(
                    label = stringResource(R.string.input_clear_all),
                    icon = Icons.Filled.DeleteOutline,
                    accent = colors.red,
                    onClick = onClearAll,
                    modifier = Modifier.weight(1f),
                )
            }
        }

    }
}

@Composable
private fun Elevated3DActionButton(
    label: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val shape = RoundedCornerShape(11.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(accent.copy(alpha = if (colors.isDark) 0.25f else 0.16f))
            .padding(bottom = 2.5.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.18f), colors.surface2)))
                .border(1.1.dp, accent.copy(alpha = 0.55f), shape)
                .clickable(onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                color = colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
