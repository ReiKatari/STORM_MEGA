package com.stormmega.emulator.ui.emulator

import android.content.Intent
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormmega.emulator.R
import com.stormmega.emulator.data.MegaPrefs
import com.stormmega.emulator.model.CheatItem
import com.stormmega.emulator.model.ConsoleSystem
import com.stormmega.emulator.model.RomEntry
import com.stormmega.emulator.ui.common.StormDsCompactConfirmDialog
import com.stormmega.emulator.ui.common.StormDsDialogScaffold
import com.stormmega.emulator.ui.common.StormRequestInitialFocus
import com.stormmega.emulator.ui.common.stormTvFocusRing
import com.stormmega.emulator.ui.emulator.overlay.LayoutEditorActivity
import com.stormmega.emulator.ui.emulator.overlay.OverlayPickerDialog
import com.stormmega.emulator.ui.emulator.skin.BezelPickerDialog
import com.stormmega.emulator.ui.emulator.skin.ConsoleSkinPickerDialog
import com.stormmega.emulator.ui.ra.GameAchievementsDialog
import com.stormmega.emulator.ui.ra.RaSwitchToHardcoreConfirmDialog
import com.stormmega.emulator.ui.theme.SpaceGrotesk
import com.stormmega.emulator.ui.theme.watermelon
import ru.stormgames.mega.NativeCore
import java.util.UUID

/**
 * Modular Pause Menu Overlay with full Sega Hardware Controls, TV/Gamepad Focus Rings,
 * compact confirmations, and zero GBA Sensors leftovers.
 */
@Composable
fun PauseMenuOverlay(
    controller: EmulatorController,
    rom: RomEntry,
    onResume: () -> Unit,
    onPickSoftPatch: () -> Unit,
    onPickSegaCdDisc: () -> Unit,
    onImportCustomBezel: (ConsoleSystem) -> Unit,
    onExitToLibrary: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val cfgScreen = LocalConfiguration.current
    val isLandscape = cfgScreen.screenWidthDp > cfgScreen.screenHeightDp
    val colors = watermelon
    val cfg by MegaPrefs.coreConfigState
    val system = rom.consoleSystem

    var subDialog by remember { mutableStateOf(PauseSubDialog.NONE) }
    var confirmAction by remember { mutableStateOf(PauseConfirmAction.NONE) }
    val hiddenTiles by MegaPrefs.hiddenPauseTilesState

    BackHandler {
        when {
            confirmAction != PauseConfirmAction.NONE -> confirmAction = PauseConfirmAction.NONE
            subDialog != PauseSubDialog.NONE -> subDialog = PauseSubDialog.NONE
            else -> onResume()
        }
    }

    val resumeFocus = remember { FocusRequester() }
    StormRequestInitialFocus(resumeFocus, subDialog == PauseSubDialog.NONE)

    val raHardcore = controller.raBridge.hardcoreActiveState.value
    val raSubtitle = buildString {
        append(system.label)
        if (MegaPrefs.isRaEnabled() && controller.raBridge.sessionState.value != null) {
            append(" · ")
            append(resources.getString(if (raHardcore) R.string.pause_ra_hardcore else R.string.pause_ra_casual))
        }
    }

    if (subDialog == PauseSubDialog.NONE && confirmAction == PauseConfirmAction.NONE) {
        StormDsDialogScaffold(
            onDismiss = onResume,
            title = rom.formattedTitle(cfg.romDisplayNameMode == 1),
            subtitle = raSubtitle,
            icon = Icons.Filled.Pause,
            maxWidth = if (isLandscape) 880.dp else 720.dp,
            maxHeightFraction = if (isLandscape) 1.0f else 0.88f,
            headerAction = {
                val custSrc = remember { MutableInteractionSource() }
                val shape = RoundedCornerShape(10.dp)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(shape)
                        .background(colors.surface2)
                        .border(1.dp, colors.line, shape)
                        .stormTvFocusRing(custSrc, shape = shape)
                        .clickable(interactionSource = custSrc, indication = null) {
                            subDialog = PauseSubDialog.CUSTOMIZER
                        },
                ) {
                    Icon(Icons.Filled.Tune, contentDescription = null, tint = colors.text, modifier = Modifier.size(18.dp))
                }
            },
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(if (isLandscape) 7.dp else 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = if (isLandscape) 8.dp else 12.dp),
            ) {
                PauseResumeBannerButton(focusRequester = resumeFocus, onResume = onResume)

                val tiles = buildPauseQuickTiles(
                    system = system,
                    sixButtonPad = cfg.sixButtonPad,
                    fastForwardActive = controller.fastForwardActiveState.value,
                    raHardcoreActive = raHardcore,
                    activeSlot = controller.activeSlotState.intValue,
                    hiddenKeys = hiddenTiles,
                    onQuickSave = { controller.saveSlot(controller.activeSlotState.intValue); onResume() },
                    onQuickLoad = { controller.loadSlot(controller.activeSlotState.intValue); onResume() },
                    onOpenSaveSlots = { subDialog = PauseSubDialog.SAVE_SLOTS },
                    onToggleFastForward = { controller.toggleFastForward() },
                    onTakeScreenshot = { controller.takeScreenshot() },
                    onToggleSixButton = {
                        MegaPrefs.updateCoreConfig { it.copy(sixButtonPad = !it.sixButtonPad) }
                        controller.applyConfigNow()
                    },
                    onSwapCdDisc = onPickSegaCdDisc,
                    onOpenHardware = { subDialog = PauseSubDialog.HARDWARE },
                    onOpenVideo = { subDialog = PauseSubDialog.VIDEO },
                    onOpenAudio = { subDialog = PauseSubDialog.AUDIO },
                    onOpenCheats = { subDialog = PauseSubDialog.CHEATS },
                    onOpenMultiplayer = { subDialog = PauseSubDialog.MULTIPLAYER },
                    onOpenAchievements = { subDialog = PauseSubDialog.ACHIEVEMENTS },
                    onOpenOverlay = { subDialog = PauseSubDialog.OVERLAY_PICKER },
                    onOpenSkin = { subDialog = PauseSubDialog.SKIN_PICKER },
                    onOpenBezel = { subDialog = PauseSubDialog.BEZEL_PICKER },
                    onOpenLayoutEditor = {
                        context.startActivity(
                            Intent(context, LayoutEditorActivity::class.java).apply {
                                putExtra("system", system.name)
                            },
                        )
                    },
                    onRequestRestart = { confirmAction = PauseConfirmAction.RESET },
                    onRequestExit = { confirmAction = PauseConfirmAction.EXIT },
                )

                // Responsive 3-column grid
                tiles.chunked(3).forEach { rowTiles ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        rowTiles.forEach { item ->
                            PauseTileCard(item = item, modifier = Modifier.weight(1f))
                        }
                        repeat(3 - rowTiles.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }

                // Soft-patch button row when non-hardcore
                if (!raHardcore) {
                    val patchSrc = remember { MutableInteractionSource() }
                    val shape = RoundedCornerShape(12.dp)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(colors.surface2)
                            .border(1.dp, colors.line, shape)
                            .stormTvFocusRing(patchSrc, shape = shape)
                            .clickable(interactionSource = patchSrc, indication = null, onClick = onPickSoftPatch)
                            .padding(vertical = 10.dp),
                    ) {
                        Text(
                            text = "IPS / BPS / UPS Soft Patch",
                            color = colors.text2,
                            fontFamily = SpaceGrotesk,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))
            }
        }
    }

    // Sub-dialogs
    when (subDialog) {
        PauseSubDialog.SAVE_SLOTS -> PauseSaveSlotsDialog(
            slots = controller.saveSlotsState.value,
            activeSlot = controller.activeSlotState.intValue,
            raHardcoreActive = raHardcore,
            onSelectActiveSlot = { controller.activeSlotState.intValue = it },
            onSaveSlot = { controller.saveSlot(it) },
            onLoadSlot = { controller.loadSlot(it) },
            onDeleteSlot = { controller.deleteSlot(it) },
            onDismiss = { subDialog = PauseSubDialog.NONE },
        )
        PauseSubDialog.VIDEO -> PauseVideoSettingsDialog(
            system = system,
            livePreviewBitmap = remember { controller.captureLivePreview() },
            onConfigChanged = { controller.applyConfigNow() },
            onDismiss = { subDialog = PauseSubDialog.NONE },
        )
        PauseSubDialog.AUDIO -> PauseAudioMixerDialog(
            onConfigChanged = { controller.applyConfigNow() },
            onDismiss = { subDialog = PauseSubDialog.NONE },
        )
        PauseSubDialog.HARDWARE -> PauseHardwareControlsDialog(
            system = system,
            raHardcoreActive = raHardcore,
            cdDiscInfo = controller.cdDiscInfoState.value,
            onPickSegaCdDisc = onPickSegaCdDisc,
            onToggleCdTray = { controller.toggleCdTray() },
            onConfigChanged = { controller.applyConfigNow() },
            onDismiss = { subDialog = PauseSubDialog.NONE },
        )
        PauseSubDialog.CHEATS -> PauseCheatsDialog(
            cheats = controller.cheatsState.value,
            onUpdateCheats = { controller.saveAndApplyCheats(it) },
            onOpenRamFinder = { subDialog = PauseSubDialog.RAM_FINDER },
            onDismiss = { subDialog = PauseSubDialog.NONE },
        )
        PauseSubDialog.RAM_FINDER -> RamCheatFinderDialog(
            system = system,
            onResetSearch = { region, size ->
                val h = controller.nativeHandle
                if (h == 0L) 0 else synchronized(controller.coreLock) { NativeCore.nativeMemSearchReset(h, region, size) }
            },
            onFilterSearch = { op, target ->
                val h = controller.nativeHandle
                if (h == 0L) 0 else synchronized(controller.coreLock) { NativeCore.nativeMemSearchFilter(h, op, target) }
            },
            onFetchResults = {
                val h = controller.nativeHandle
                if (h == 0L) {
                    emptyList()
                } else {
                    val addrs = IntArray(64)
                    val vals = IntArray(64)
                    val n = synchronized(controller.coreLock) { NativeCore.nativeMemSearchGetResults(h, addrs, vals) }.coerceIn(0, 64)
                    (0 until n).map { i -> RamSearchHit(addrs[i], vals[i]) }
                }
            },
            onWriteValue = { region, offset, value, size ->
                val h = controller.nativeHandle
                if (h == 0L) false else synchronized(controller.coreLock) { NativeCore.nativeWriteMemory(h, region, offset, value, size) == 0 }
            },
            onAddAsCheat = { name, code ->
                val updated = controller.cheatsState.value + CheatItem(UUID.randomUUID().toString(), name, code, true)
                controller.saveAndApplyCheats(updated)
                controller.showToast(resources.getString(R.string.ram_cheat_added_fmt, name))
            },
            onDismiss = { subDialog = PauseSubDialog.CHEATS },
        )
        PauseSubDialog.MULTIPLAYER -> MultiplayerDialog(
            nativeHandle = controller.nativeHandle,
            romTitle = rom.displayTitle,
            onDismiss = { subDialog = PauseSubDialog.NONE },
        )
        PauseSubDialog.ACHIEVEMENTS -> GameAchievementsDialog(
            gameTitleFallback = rom.displayTitle,
            session = controller.raBridge.sessionState.value,
            isLoading = controller.raBridge.isLoadingState.value,
            raHardcoreActive = raHardcore,
            richPresenceText = controller.raBridge.richPresenceState.value,
            primedIds = controller.raBridge.primedIdsState.value,
            measuredMap = controller.raBridge.measuredMap,
            onToggleHardcoreMode = { wantHc ->
                if (wantHc && !raHardcore) {
                    subDialog = PauseSubDialog.NONE
                    confirmAction = PauseConfirmAction.SWITCH_TO_HARDCORE
                } else if (!wantHc && raHardcore) {
                    controller.raBridge.switchMode(false) {}
                    controller.applyConfigNow()
                }
            },
            onDismiss = { subDialog = PauseSubDialog.NONE },
        )
        PauseSubDialog.SKIN_PICKER -> ConsoleSkinPickerDialog(
            initialSystem = system,
            onDismiss = { subDialog = PauseSubDialog.NONE },
        )
        PauseSubDialog.BEZEL_PICKER -> BezelPickerDialog(
            initialSystem = system,
            onDismiss = { subDialog = PauseSubDialog.NONE },
            onImportCustomPng = onImportCustomBezel,
        )
        PauseSubDialog.OVERLAY_PICKER -> OverlayPickerDialog(
            initialSystem = system,
            onDismiss = { subDialog = PauseSubDialog.NONE },
        )
        PauseSubDialog.CUSTOMIZER -> PauseCustomizerDialog(
            onDismiss = { subDialog = PauseSubDialog.NONE },
        )
        PauseSubDialog.NONE -> Unit
    }

    // Compact confirmation dialogs (StormDsCompactConfirmDialog)
    when (confirmAction) {
        PauseConfirmAction.RESET -> StormDsCompactConfirmDialog(
            onDismiss = { confirmAction = PauseConfirmAction.NONE },
            onConfirm = {
                confirmAction = PauseConfirmAction.NONE
                controller.restartCore()
            },
            title = stringResource(R.string.pause_reset),
            message = stringResource(R.string.pause_confirm_reset),
            icon = Icons.Filled.Refresh,
            iconTint = Color(0xFFF59E0B),
            confirmLabel = stringResource(R.string.pause_reset),
            confirmColor = Color(0xFFF59E0B),
        )
        PauseConfirmAction.EXIT -> StormDsCompactConfirmDialog(
            onDismiss = { confirmAction = PauseConfirmAction.NONE },
            onConfirm = {
                confirmAction = PauseConfirmAction.NONE
                onExitToLibrary()
            },
            title = stringResource(R.string.pause_exit),
            message = stringResource(R.string.pause_confirm_exit),
            icon = Icons.AutoMirrored.Filled.ExitToApp,
            iconTint = colors.red,
            confirmLabel = stringResource(R.string.pause_exit),
            confirmColor = colors.red,
        )
        PauseConfirmAction.SWITCH_TO_HARDCORE -> RaSwitchToHardcoreConfirmDialog(
            onConfirm = {
                confirmAction = PauseConfirmAction.NONE
                controller.raBridge.switchMode(true) {
                    controller.saveAndApplyCheats(controller.cheatsState.value.map { it.copy(enabled = false) })
                    controller.restartCore()
                }
                controller.applyConfigNow()
            },
            onDismiss = { confirmAction = PauseConfirmAction.NONE },
        )
        PauseConfirmAction.NONE -> Unit
    }
}
