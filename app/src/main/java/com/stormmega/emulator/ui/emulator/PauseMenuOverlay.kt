package com.stormmega.emulator.ui.emulator

import android.content.Context
import android.content.Intent
import android.os.BatteryManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.stormmega.emulator.R
import com.stormmega.emulator.data.BoxArtRepository
import com.stormmega.emulator.data.MegaPrefs
import com.stormmega.emulator.model.CheatItem
import com.stormmega.emulator.model.ConsoleSystem
import com.stormmega.emulator.model.RomEntry
import com.stormmega.emulator.ui.common.StormBackButtonBottomPadding
import com.stormmega.emulator.ui.common.StormDsCompactConfirmDialog
import com.stormmega.emulator.ui.common.StormHintTrigger
import com.stormmega.emulator.ui.common.StormModalBackBarLandscapeReservedHeight
import com.stormmega.emulator.ui.common.StormModalBackBarReservedHeight
import com.stormmega.emulator.ui.common.UnifiedBackButton
import com.stormmega.emulator.ui.common.stormHorizontalSafePadding
import com.stormmega.emulator.ui.common.stormTopSystemBarPadding
import com.stormmega.emulator.ui.emulator.overlay.LayoutEditorActivity
import com.stormmega.emulator.ui.emulator.overlay.OverlayPickerDialog
import com.stormmega.emulator.ui.emulator.skin.BezelPickerDialog
import com.stormmega.emulator.ui.emulator.skin.UnifiedSkinBezelDialog
import com.stormmega.emulator.ui.ra.GameAchievementsDialog
import com.stormmega.emulator.ui.ra.RaSwitchToHardcoreConfirmDialog
import com.stormmega.emulator.ui.settings.SettingsActivity
import com.stormmega.emulator.ui.theme.rememberStormBlockFocusCycle
import com.stormmega.emulator.ui.theme.stormBlockFocusCycle
import com.stormmega.emulator.ui.theme.watermelon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import ru.stormgames.mega.NativeCore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Unified STORM DREAM Pause Menu layout (clean, zero filter banner):
 * Telemetry header + Quick Slot bar + 3-col squircle grid + Extended toggle +
 * Customize pill + circular UnifiedBackButton.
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
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.screenWidthDp > configuration.screenHeightDp
    val colors = watermelon
    val cfg by MegaPrefs.coreConfigState
    val system = rom.consoleSystem

    var subDialog by remember { mutableStateOf(PauseSubDialog.NONE) }
    var confirmAction by remember { mutableStateOf(PauseConfirmAction.NONE) }
    var activeQuickSlot by remember { mutableIntStateOf(controller.activeSlotState.intValue) }
    val hiddenTiles by MegaPrefs.hiddenPauseTilesState
    val isExtended by MegaPrefs.extendedPauseMenuState
    val boxArtPath = remember(context, rom) { BoxArtRepository.getCachedBoxArtPath(context, rom) }

    val batteryManager = remember(context) { context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager }
    var batteryLevel by remember { mutableStateOf<Int?>(null) }
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    var currentTimeStr by remember { mutableStateOf(timeFmt.format(Date())) }
    var sessionDurationMs by remember { mutableStateOf((System.currentTimeMillis() - controller.sessionStartEpochMs).coerceAtLeast(0L)) }

    LaunchedEffect(batteryManager) {
        while (true) {
            val level = withContext(Dispatchers.IO) {
                batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
            }
            batteryLevel = if (level in 0..100) level else null
            currentTimeStr = timeFmt.format(Date())
            sessionDurationMs = (System.currentTimeMillis() - controller.sessionStartEpochMs).coerceAtLeast(0L)
            delay(15_000L)
        }
    }

    val hoursUnit = stringResource(R.string.unit_hours_short)
    val minutesUnit = stringResource(R.string.unit_minutes_short)
    val formattedSession = remember(sessionDurationMs, hoursUnit, minutesUnit) {
        val secs = sessionDurationMs / 1000L
        val mins = secs / 60L
        val hrs = mins / 60L
        val rem = mins % 60L
        when {
            mins < 1L -> resources.getString(R.string.pause_session_lt_min)
            hrs > 0L -> "${hrs}${hoursUnit} ${rem}${minutesUnit}"
            else -> "${mins}${minutesUnit}"
        }
    }

    val raSession = controller.raBridge.sessionState.value
    val raHardcore = controller.raBridge.hardcoreActiveState.value
    val raRichPresence = controller.raBridge.richPresenceState.value
    val raBadge = raSession?.let {
        val unlocked = if (raHardcore) it.hardcoreUnlockedCount else it.unlockedCount
        "$unlocked/${it.totalCount}"
    }
    val activeBackendLabel = if (controller.useVulkanState.value) "Vulkan" else "GLES3"
    val rewindAvailableFrames = remember(controller.isPausedState.value, controller.nativeHandle) {
        val h = controller.nativeHandle
        if (h == 0L) 0 else synchronized(controller.coreLock) { NativeCore.nativeRewindAvailableFrames(h) }
    }

    BackHandler {
        when {
            confirmAction != PauseConfirmAction.NONE -> confirmAction = PauseConfirmAction.NONE
            subDialog != PauseSubDialog.NONE -> subDialog = PauseSubDialog.NONE
            else -> onResume()
        }
    }

    val isLandscapePauseSplit = isLandscape
    val pauseFocusCycle = rememberStormBlockFocusCycle(2)

    if (subDialog == PauseSubDialog.NONE && confirmAction == PauseConfirmAction.NONE) {
        val displayedTiles = buildPauseQuickTiles(
            system = system,
            sixButtonPad = cfg.sixButtonPad,
            fastForwardActive = controller.fastForwardActiveState.value,
            fastForwardMultiplier = controller.fastForwardSpeedState.floatValue,
            rewindAvailableFrames = rewindAvailableFrames,
            raHardcoreActive = raHardcore,
            raBadge = raBadge,
            resolutionScale = cfg.resolutionScale,
            activeSlot = activeQuickSlot,
            extendedMenu = isExtended,
            hiddenKeys = hiddenTiles,
            excludeSpeedTiles = isLandscapePauseSplit,
            onQuickSave = { controller.saveSlot(activeQuickSlot); onResume() },
            onQuickLoad = { controller.loadSlot(activeQuickSlot); onResume() },
            onToggleFastForward = { controller.toggleFastForward() },
            onRewindStep = { controller.setRewindActive(true) },
            onTakeScreenshot = { controller.takeScreenshot(); onResume() },
            onToggleSixButton = {
                MegaPrefs.updateCoreConfig { it.copy(sixButtonPad = !it.sixButtonPad) }
                controller.applyConfigNow()
            },
            onSwapCdDisc = onPickSegaCdDisc,
            onOpenHardware = { subDialog = PauseSubDialog.HARDWARE },
            onOpenVideo = { subDialog = PauseSubDialog.VIDEO },
            onOpenAudio = { subDialog = PauseSubDialog.AUDIO },
            onOpenCheats = { subDialog = PauseSubDialog.CHEATS },
            onOpenRamFinder = { subDialog = PauseSubDialog.RAM_FINDER },
            onOpenMultiplayer = { subDialog = PauseSubDialog.MULTIPLAYER },
            onOpenAchievements = { subDialog = PauseSubDialog.ACHIEVEMENTS },
            onOpenOverlay = { subDialog = PauseSubDialog.OVERLAY_PICKER },
            onOpenSkin = { subDialog = PauseSubDialog.SKIN_PICKER },
            onOpenLayoutEditor = {
                context.startActivity(
                    Intent(context, LayoutEditorActivity::class.java).apply { putExtra("system", system.name) },
                )
            },
            onOpenSettings = { context.startActivity(Intent(context, SettingsActivity::class.java)) },
            onRequestRestart = { confirmAction = PauseConfirmAction.RESET },
            onRequestExit = { confirmAction = PauseConfirmAction.EXIT },
        )

        val gridColumns = if (isLandscapePauseSplit) { if (displayedTiles.size <= 9) 3 else 4 } else 3
        val panelMaxWidth = if (isLandscapePauseSplit) 1280.dp else 460.dp
        val horizontalEdge = if (isLandscape) 16.dp else 12.dp
        val compactHeight = displayedTiles.size > 12

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (colors.isDark) 0.84f else 0.68f))
                .stormBlockFocusCycle(pauseFocusCycle)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onResume() },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .stormTopSystemBarPadding()
                    .stormHorizontalSafePadding()
                    .padding(
                        top = if (isLandscape) 4.dp else 6.dp,
                        bottom = if (isLandscape) StormModalBackBarLandscapeReservedHeight else StormModalBackBarReservedHeight,
                    ),
                contentAlignment = if (isLandscape) Alignment.TopCenter else Alignment.BottomCenter,
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = panelMaxWidth)
                        .fillMaxWidth()
                        .then(if (isLandscape) Modifier.fillMaxHeight() else Modifier)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (isLandscapePauseSplit) {
                        val leftPaneWeight = 0.42f
                        Row(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(leftPaneWeight)
                                    .fillMaxHeight()
                                    .focusRequester(pauseFocusCycle.blocks[0])
                                    .focusGroup()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                PauseTelemetryHeaderCard(
                                    rom = rom,
                                    boxArtPath = boxArtPath,
                                    useInternalTitle = cfg.romDisplayNameMode == 1,
                                    isLandscape = true,
                                    currentTimeStr = currentTimeStr,
                                    batteryLevel = batteryLevel,
                                    formattedSession = formattedSession,
                                    activeBackendLabel = activeBackendLabel,
                                    hoursUnit = hoursUnit,
                                    minutesUnit = minutesUnit,
                                    hasRaSession = raSession != null,
                                    raHardcoreActive = raHardcore,
                                    raRichPresence = raRichPresence,
                                    onToggleHardcore = {
                                        if (!raHardcore) {
                                            confirmAction = PauseConfirmAction.SWITCH_TO_HARDCORE
                                        } else {
                                            controller.raBridge.switchMode(false) {}
                                            controller.applyConfigNow()
                                        }
                                    },
                                    onResume = onResume,
                                )
                                PauseLandscapeControlsSection(
                                    controller = controller,
                                    rewindEnabled = cfg.rewindEnabled,
                                    raHardcore = raHardcore,
                                    activeQuickSlot = activeQuickSlot,
                                    isExtended = isExtended,
                                    onOpenMultiplayer = { subDialog = PauseSubDialog.MULTIPLAYER },
                                    onOpenSlots = { subDialog = PauseSubDialog.SAVE_SLOTS },
                                    onOpenCustomizer = { subDialog = PauseSubDialog.CUSTOMIZER },
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f - leftPaneWeight)
                                    .fillMaxHeight()
                                    .focusRequester(pauseFocusCycle.blocks[1])
                                    .focusGroup(),
                            ) {
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(gridColumns),
                                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                                    verticalArrangement = Arrangement.spacedBy(7.dp),
                                    contentPadding = PaddingValues(bottom = 6.dp),
                                    modifier = Modifier.fillMaxSize(),
                                ) {
                                    items(displayedTiles, key = { it.key }) { tile ->
                                        PauseTileCard(tile = tile, compactHeight = compactHeight)
                                    }
                                }
                            }
                        }
                    } else {
                        Box(modifier = Modifier.padding(horizontal = horizontalEdge, vertical = 4.dp)) {
                            PauseTelemetryHeaderCard(
                                rom = rom,
                                boxArtPath = boxArtPath,
                                useInternalTitle = cfg.romDisplayNameMode == 1,
                                isLandscape = false,
                                currentTimeStr = currentTimeStr,
                                batteryLevel = batteryLevel,
                                formattedSession = formattedSession,
                                activeBackendLabel = activeBackendLabel,
                                hoursUnit = hoursUnit,
                                minutesUnit = minutesUnit,
                                hasRaSession = raSession != null,
                                raHardcoreActive = raHardcore,
                                raRichPresence = raRichPresence,
                                onToggleHardcore = {
                                    if (!raHardcore) {
                                        confirmAction = PauseConfirmAction.SWITCH_TO_HARDCORE
                                    } else {
                                        controller.raBridge.switchMode(false) {}
                                        controller.applyConfigNow()
                                    }
                                },
                                onResume = onResume,
                            )
                        }
                        PauseQuickSlotBar(
                            activeQuickSlot = activeQuickSlot,
                            onClick = { subDialog = PauseSubDialog.SAVE_SLOTS },
                            modifier = Modifier.padding(horizontal = horizontalEdge, vertical = 3.dp),
                        )
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(gridColumns),
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp),
                            contentPadding = PaddingValues(bottom = 6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .heightIn(max = 520.dp)
                                .padding(horizontal = horizontalEdge, vertical = 4.dp),
                        ) {
                            items(displayedTiles, key = { it.key }) { tile ->
                                PauseTileCard(tile = tile, compactHeight = compactHeight)
                            }
                        }
                        PausePortraitFooterBar(
                            controller = controller,
                            rewindEnabled = cfg.rewindEnabled,
                            raHardcore = raHardcore,
                            isExtended = isExtended,
                            onOpenCustomizer = { subDialog = PauseSubDialog.CUSTOMIZER },
                            modifier = Modifier.padding(horizontal = horizontalEdge, vertical = 4.dp),
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .stormHorizontalSafePadding()
                    .padding(bottom = if (isLandscape) 4.dp else StormBackButtonBottomPadding),
                contentAlignment = Alignment.Center,
            ) {
                UnifiedBackButton(onClick = onResume)
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .stormHorizontalSafePadding()
                    .padding(end = 16.dp, bottom = if (isLandscape) 8.dp else StormBackButtonBottomPadding + 6.dp),
            ) {
                StormHintTrigger(
                    title = stringResource(R.string.pause_customize),
                    message = stringResource(R.string.general_extended_pause_sub),
                    tint = colors.text2,
                )
            }
        }
    }

    when (subDialog) {
        PauseSubDialog.SAVE_SLOTS -> PauseSaveSlotsDialog(
            slots = controller.saveSlotsState.value,
            activeSlot = activeQuickSlot,
            raHardcoreActive = raHardcore,
            onSelectActiveSlot = { slot ->
                activeQuickSlot = slot; controller.activeSlotState.intValue = slot; MegaPrefs.setActiveQuickSlot(slot)
            },
            onSaveSlot = { slot ->
                activeQuickSlot = slot; controller.activeSlotState.intValue = slot; MegaPrefs.setActiveQuickSlot(slot); controller.saveSlot(slot)
            },
            onLoadSlot = { slot ->
                activeQuickSlot = slot; controller.activeSlotState.intValue = slot; MegaPrefs.setActiveQuickSlot(slot); controller.loadSlot(slot); subDialog = PauseSubDialog.NONE; onResume()
            },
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
                if (h == 0L) emptyList() else {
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
                controller.saveAndApplyCheats(controller.cheatsState.value + CheatItem(UUID.randomUUID().toString(), name, code, true))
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
            session = raSession,
            isLoading = controller.raBridge.isLoadingState.value,
            raHardcoreActive = raHardcore,
            richPresenceText = raRichPresence,
            primedIds = controller.raBridge.primedIdsState.value,
            measuredMap = controller.raBridge.measuredMap,
            onToggleHardcoreMode = { wantHc ->
                if (wantHc && !raHardcore) {
                    subDialog = PauseSubDialog.NONE; confirmAction = PauseConfirmAction.SWITCH_TO_HARDCORE
                } else if (!wantHc && raHardcore) {
                    controller.raBridge.switchMode(false) {}; controller.applyConfigNow()
                }
            },
            onDismiss = { subDialog = PauseSubDialog.NONE },
        )
        PauseSubDialog.SKIN_PICKER -> UnifiedSkinBezelDialog(
            initialSystem = system, initialTab = 0, onDismiss = { subDialog = PauseSubDialog.NONE }, onImportCustomPng = onImportCustomBezel,
        )
        PauseSubDialog.BEZEL_PICKER -> BezelPickerDialog(
            initialSystem = system, onDismiss = { subDialog = PauseSubDialog.NONE }, onImportCustomPng = onImportCustomBezel,
        )
        PauseSubDialog.OVERLAY_PICKER -> OverlayPickerDialog(
            initialSystem = system, onDismiss = { subDialog = PauseSubDialog.NONE },
        )
        PauseSubDialog.CUSTOMIZER -> PauseCustomizerDialog(onDismiss = { subDialog = PauseSubDialog.NONE })
        PauseSubDialog.NONE -> Unit
    }

    when (confirmAction) {
        PauseConfirmAction.RESET -> StormDsCompactConfirmDialog(
            onDismiss = { confirmAction = PauseConfirmAction.NONE },
            onConfirm = { confirmAction = PauseConfirmAction.NONE; controller.restartCore() },
            title = stringResource(R.string.pause_reset),
            message = stringResource(R.string.pause_confirm_reset),
            icon = Icons.Filled.Refresh,
            iconTint = Color(0xFFF59E0B),
            confirmLabel = stringResource(R.string.pause_reset),
            confirmColor = Color(0xFFF59E0B),
        )
        PauseConfirmAction.EXIT -> StormDsCompactConfirmDialog(
            onDismiss = { confirmAction = PauseConfirmAction.NONE },
            onConfirm = { confirmAction = PauseConfirmAction.NONE; onExitToLibrary() },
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
