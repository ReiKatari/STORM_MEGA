package com.stormmega.emulator.ui.emulator.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.stormmega.emulator.R
import com.stormmega.emulator.data.MegaConfigDefaults
import com.stormmega.emulator.model.ConsoleSystem
import com.stormmega.emulator.model.SystemOverlayProfile
import kotlin.math.roundToInt

/**
 * Hotkey-ONLY Portrait DockBar & symmetric 2x2 Landscape Hotkey Wings.
 * - ZERO FPS, RetroAchievements, or system status pills inside DockBar or Landscape Wings!
 * - Default Left Control Mode icon is NOT permanently lit (only lights up when user switches away from default!).
 * - Smooth dynamic 220ms toggle highlight + active Fast-Forward pulse halo + long-press radial wheel.
 */
@Composable
internal fun GamepadDockBarHost(
    system: ConsoleSystem,
    profile: SystemOverlayProfile,
    playfield: PlayfieldLayout,
    spec: MegaControllerSpec,
    style: MegaButtonStyle,
    alpha: Float,
    fastForwardActive: Boolean,
    rewindActive: Boolean,
    keyboardVisible: Boolean,
    useLeftHanded: Boolean,
    onMenuClick: () -> Unit,
    onRewindHoldChanged: (Boolean) -> Unit,
    onRewindRadialStart: (Offset) -> Unit = {},
    onRewindRadialMove: (Offset) -> Unit = {},
    onRewindRadialEnd: () -> Unit = {},
    onFastForwardClick: () -> Unit,
    onFastForwardHoldChanged: (Boolean) -> Unit,
    onLongPressRadialStart: (Offset) -> Unit,
    onLongPressRadialMove: (Offset) -> Unit,
    onLongPressRadialEnd: () -> Unit,
    onQuickSave: () -> Unit,
    onQuickLoad: () -> Unit,
    onScreenshot: () -> Unit,
    onCycleLeftControlMode: () -> Unit,
    onToggleLeftHanded: () -> Unit = {},
    onToggleKeyboard: () -> Unit,
    onTranslateClick: (() -> Unit)? = null,
) {
    if (!profile.showQuickStrip) return
    val density = LocalDensity.current
    val curLeftMode = profile.effectiveLeftControlMode(system)
    val defaultLeftMode = MegaConfigDefaults.defaultOverlayFor(system).effectiveLeftControlMode(system)
    val stickNonDefaultActive = curLeftMode != defaultLeftMode
    val overrides = profile.buttonIconOverrides

    val menuDesc = stringResource(R.string.qbtn_menu)
    val rewindDesc = stringResource(R.string.qbtn_rewind)
    val ffDesc = stringResource(R.string.pause_fast_forward)
    val qsaveDesc = stringResource(R.string.qbtn_qsave)
    val qloadDesc = stringResource(R.string.qbtn_qload)
    val shotDesc = stringResource(R.string.qbtn_screenshot)
    val ctrlModeDesc = stringResource(R.string.overlay_left_control_mode)
    val leftHandDesc = stringResource(R.string.overlay_left_handed_mode)
    val kbdDesc = stringResource(R.string.sc3000_keyboard_title)
    val translateDesc = stringResource(R.string.qbtn_translate)

    val nesCrimson = Color(0xFFEF4444)
    val hotkeys = buildList {
        if (profile.showMenuBtn || !profile.showQuickStrip) {
            add(
                DockHotkeySpec(
                    id = DockHotkeyId.MENU,
                    icon = OverlayCustomizationKit.resolveIconOverride(overrides, "MENU", resolveDockDefaultIcon(DockHotkeyId.MENU, curLeftMode)),
                    contentDesc = menuDesc,
                    accent = Color.White,
                    onClick = onMenuClick,
                ),
            )
        }
        if (profile.showQuickSaveBtn) {
            add(
                DockHotkeySpec(
                    id = DockHotkeyId.QUICK_SAVE,
                    icon = OverlayCustomizationKit.resolveIconOverride(overrides, "QUICK_SAVE", resolveDockDefaultIcon(DockHotkeyId.QUICK_SAVE, curLeftMode)),
                    contentDesc = qsaveDesc,
                    accent = Color(0xFF38BDF8),
                    onClick = onQuickSave,
                ),
            )
        }
        if (profile.showQuickLoadBtn) {
            add(
                DockHotkeySpec(
                    id = DockHotkeyId.QUICK_LOAD,
                    icon = OverlayCustomizationKit.resolveIconOverride(overrides, "QUICK_LOAD", resolveDockDefaultIcon(DockHotkeyId.QUICK_LOAD, curLeftMode)),
                    contentDesc = qloadDesc,
                    accent = Color(0xFFA855F7),
                    onClick = onQuickLoad,
                ),
            )
        }
        if (profile.showFastForwardBtn) {
            add(
                DockHotkeySpec(
                    id = DockHotkeyId.FAST_FORWARD,
                    icon = OverlayCustomizationKit.resolveIconOverride(overrides, "FAST_FORWARD", resolveDockDefaultIcon(DockHotkeyId.FAST_FORWARD, curLeftMode)),
                    contentDesc = ffDesc,
                    accent = nesCrimson,
                    active = fastForwardActive,
                    pulseGlow = true,
                    isFastForwardTrigger = true,
                    onClick = onFastForwardClick,
                ),
            )
        }
        if (profile.showRewindBtn) {
            add(
                DockHotkeySpec(
                    id = DockHotkeyId.REWIND,
                    icon = OverlayCustomizationKit.resolveIconOverride(overrides, "REWIND", resolveDockDefaultIcon(DockHotkeyId.REWIND, curLeftMode)),
                    contentDesc = rewindDesc,
                    accent = Color(0xFFA855F7),
                    active = rewindActive,
                    pulseGlow = true,
                    isRewindHold = true,
                ),
            )
        }
        if (profile.showScreenshotBtn) {
            add(
                DockHotkeySpec(
                    id = DockHotkeyId.SCREENSHOT,
                    icon = OverlayCustomizationKit.resolveIconOverride(overrides, "SCREENSHOT", resolveDockDefaultIcon(DockHotkeyId.SCREENSHOT, curLeftMode)),
                    contentDesc = shotDesc,
                    accent = Color(0xFF00E5FF),
                    onClick = onScreenshot,
                ),
            )
        }
        if (!spec.isPicoOrBeena) {
            add(
                DockHotkeySpec(
                    id = DockHotkeyId.CONTROL_MODE,
                    icon = resolveLeftControlModeIcon(curLeftMode),
                    contentDesc = ctrlModeDesc,
                    accent = nesCrimson,
                    active = stickNonDefaultActive,
                    onClick = onCycleLeftControlMode,
                ),
            )
        }
        add(
            DockHotkeySpec(
                id = DockHotkeyId.LEFT_HANDED,
                icon = OverlayCustomizationKit.resolveIconOverride(overrides, "SWAP_SIDES", resolveDockDefaultIcon(DockHotkeyId.LEFT_HANDED, curLeftMode)),
                contentDesc = leftHandDesc,
                accent = nesCrimson,
                active = useLeftHanded,
                onClick = onToggleLeftHanded,
            ),
        )
        if (spec.hasKeyboard) {
            add(
                DockHotkeySpec(
                    id = DockHotkeyId.KEYBOARD,
                    icon = resolveDockDefaultIcon(DockHotkeyId.KEYBOARD, curLeftMode),
                    contentDesc = kbdDesc,
                    accent = Color(0xFF22C55E),
                    active = keyboardVisible,
                    onClick = onToggleKeyboard,
                ),
            )
        }
        if (profile.showTranslateButton && onTranslateClick != null) {
            add(
                DockHotkeySpec(
                    id = DockHotkeyId.TRANSLATE,
                    icon = resolveDockDefaultIcon(DockHotkeyId.TRANSLATE, curLeftMode),
                    contentDesc = translateDesc,
                    accent = Color(0xFFFACC15),
                    onClick = onTranslateClick,
                ),
            )
        }
    }

    if (hotkeys.isEmpty()) return

    val hotkeyScale = (profile.scalePercent.coerceIn(70, 140) / 100f).coerceIn(0.85f, 1.15f)

    if (!playfield.isLandscape && !playfield.isStretchMode) {
        // Portrait Hotkey-Only DockBar (strictly centered icons inside 46dp pill strip)
        val dock = playfield.dockBarRect
        val dockW = with(density) { dock.width.toDp() }
        val dockH = with(density) { dock.height.toDp() }
        val ordered = (if (useLeftHanded) hotkeys.reversed() else hotkeys).take(8)
        val gapDp = if (ordered.size >= 8) 4.dp else 6.dp
        val maxBtnByW = ((dockW - 16.dp - gapDp * (ordered.size - 1)) / ordered.size).coerceAtLeast(24.dp)
        val btnSizeDp = minOf((34.dp * hotkeyScale).coerceIn(28.dp, 38.dp), maxBtnByW)
        val shape = OverlayCustomizationKit.resolveHotkeyShape(profile.hotkeyStyle)

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .offset { IntOffset(dock.left.roundToInt(), dock.top.roundToInt()) }
                .size(dockW, dockH)
                .background(Color(0xEB0B0F1A))
                .drawBehind {
                    val strokePx = 0.8.dp.toPx()
                    val hairline = nesCrimson.copy(alpha = 0.28f)
                    drawLine(hairline, Offset(0f, strokePx * 0.5f), Offset(size.width, strokePx * 0.5f), strokePx)
                    drawLine(hairline, Offset(0f, size.height - strokePx * 0.5f), Offset(size.width, size.height - strokePx * 0.5f), strokePx)
                }
                .windowInsetsPadding(
                    WindowInsets.safeDrawing
                        .only(WindowInsetsSides.Horizontal)
                        .union(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)),
                )
                .padding(horizontal = 12.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(gapDp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ordered.forEach { item ->
                    StormDrawerIconButton(
                        icon = item.icon,
                        contentDescription = item.contentDesc,
                        sizeDp = btnSizeDp,
                        shape = shape,
                        accentColor = item.accent,
                        borderGlow = nesCrimson,
                        active = item.active,
                        pulseGlow = item.pulseGlow,
                        alpha = alpha,
                        isRewindHold = item.isRewindHold,
                        isFastForwardTrigger = item.isFastForwardTrigger,
                        onClick = item.onClick,
                        onRewindHoldChanged = onRewindHoldChanged,
                        onRewindRadialStart = onRewindRadialStart,
                        onRewindRadialMove = onRewindRadialMove,
                        onRewindRadialEnd = onRewindRadialEnd,
                        onFastForwardPressChanged = onFastForwardHoldChanged,
                        onLongPressRadialStart = onLongPressRadialStart,
                        onLongPressRadialMove = onLongPressRadialMove,
                        onLongPressRadialEnd = onLongPressRadialEnd,
                    )
                }
            }
        }
        return
    }

    if (playfield.isLandscape && playfield.hasSideWings) {
        // Landscape Symmetric 2x2 Hotkey Wings
        val splitIdx = (hotkeys.size + 1) / 2
        val leftList = if (useLeftHanded) hotkeys.drop(splitIdx).reversed() else hotkeys.take(splitIdx)
        val rightList = if (useLeftHanded) hotkeys.take(splitIdx).reversed() else hotkeys.drop(splitIdx)
        val wingShape = OverlayCustomizationKit.resolveHotkeyShape(profile.hotkeyStyle)

        LandscapeWingHotkeyGrid(
            wingRect = playfield.leftWingRect,
            isLeftWing = true,
            items = leftList,
            hotkeyScale = hotkeyScale,
            shape = wingShape,
            accentColor = nesCrimson,
            alpha = alpha,
            onRewindHoldChanged = onRewindHoldChanged,
            onRewindRadialStart = onRewindRadialStart,
            onRewindRadialMove = onRewindRadialMove,
            onRewindRadialEnd = onRewindRadialEnd,
            onFastForwardHoldChanged = onFastForwardHoldChanged,
            onLongPressRadialStart = onLongPressRadialStart,
            onLongPressRadialMove = onLongPressRadialMove,
            onLongPressRadialEnd = onLongPressRadialEnd,
        )
        LandscapeWingHotkeyGrid(
            wingRect = playfield.rightWingRect,
            isLeftWing = false,
            items = rightList,
            hotkeyScale = hotkeyScale,
            shape = wingShape,
            accentColor = nesCrimson,
            alpha = alpha,
            onRewindHoldChanged = onRewindHoldChanged,
            onRewindRadialStart = onRewindRadialStart,
            onRewindRadialMove = onRewindRadialMove,
            onRewindRadialEnd = onRewindRadialEnd,
            onFastForwardHoldChanged = onFastForwardHoldChanged,
            onLongPressRadialStart = onLongPressRadialStart,
            onLongPressRadialMove = onLongPressRadialMove,
            onLongPressRadialEnd = onLongPressRadialEnd,
        )
        return
    }

    // Stretch/Fullscreen compact edge trigger pill (Menu + FF + Quick Save/Load)
    val edge = playfield.edgeHandleRect
    val edgeSzDp = with(density) { edge.width.toDp() }.coerceIn(32.dp, 40.dp)
    val shape = OverlayCustomizationKit.resolveHotkeyShape(profile.hotkeyStyle)
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.offset { IntOffset(edge.left.roundToInt(), edge.top.roundToInt()) },
    ) {
        val edgeHotkeys = if (spec.isArcade) {
            (hotkeys.take(4) + hotkeys.filter { it.id == DockHotkeyId.CONTROL_MODE }).distinctBy { it.id }
        } else {
            hotkeys.take(4)
        }
        edgeHotkeys.forEach { item ->
            StormDrawerIconButton(
                icon = item.icon,
                contentDescription = item.contentDesc,
                sizeDp = edgeSzDp,
                shape = shape,
                accentColor = item.accent,
                borderGlow = nesCrimson,
                active = item.active,
                pulseGlow = item.pulseGlow,
                alpha = alpha * 0.85f,
                isRewindHold = item.isRewindHold,
                isFastForwardTrigger = item.isFastForwardTrigger,
                onClick = item.onClick,
                onRewindHoldChanged = onRewindHoldChanged,
                onRewindRadialStart = onRewindRadialStart,
                onRewindRadialMove = onRewindRadialMove,
                onRewindRadialEnd = onRewindRadialEnd,
                onFastForwardPressChanged = onFastForwardHoldChanged,
                onLongPressRadialStart = onLongPressRadialStart,
                onLongPressRadialMove = onLongPressRadialMove,
                onLongPressRadialEnd = onLongPressRadialEnd,
            )
        }
    }
}

@Composable
private fun LandscapeWingHotkeyGrid(
    wingRect: androidx.compose.ui.geometry.Rect,
    isLeftWing: Boolean,
    items: List<DockHotkeySpec>,
    hotkeyScale: Float,
    shape: androidx.compose.ui.graphics.Shape,
    accentColor: Color,
    alpha: Float,
    onRewindHoldChanged: (Boolean) -> Unit,
    onRewindRadialStart: (Offset) -> Unit,
    onRewindRadialMove: (Offset) -> Unit,
    onRewindRadialEnd: () -> Unit,
    onFastForwardHoldChanged: (Boolean) -> Unit,
    onLongPressRadialStart: (Offset) -> Unit,
    onLongPressRadialMove: (Offset) -> Unit,
    onLongPressRadialEnd: () -> Unit,
) {
    if (items.isEmpty() || wingRect.width < 44f) return
    val density = LocalDensity.current
    val wingWDp = with(density) { wingRect.width.toDp() }
    val cols = if (items.size > 2) 2 else items.size
    val gapDp = 6.dp
    val desiredBtnDp = (46.dp * hotkeyScale).coerceIn(38.dp, 54.dp)
    val maxBtnW: Dp = ((wingWDp - 12.dp - gapDp * (cols - 1)) / cols).coerceAtLeast(36.dp)
    val symmetricBtnDp = minOf(desiredBtnDp, maxBtnW).coerceIn(36.dp, 54.dp)
    val btnSizeDp = symmetricBtnDp
    val rows = items.chunked(2)

    Box(
        contentAlignment = if (isLeftWing) Alignment.TopStart else Alignment.TopEnd,
        modifier = Modifier
            .offset { IntOffset(wingRect.left.roundToInt(), (wingRect.top + 6.dp.toPx()).roundToInt()) }
            .size(width = wingWDp, height = btnSizeDp * rows.size + gapDp * (rows.size + 1)),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(gapDp),
            horizontalAlignment = if (isLeftWing) Alignment.Start else Alignment.End,
            modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
        ) {
            rows.forEach { rowItems ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(gapDp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    rowItems.forEach { item ->
                        StormDrawerIconButton(
                            icon = item.icon,
                            contentDescription = item.contentDesc,
                            sizeDp = btnSizeDp,
                            shape = shape,
                            accentColor = item.accent,
                            borderGlow = accentColor,
                            active = item.active,
                            pulseGlow = item.pulseGlow,
                            alpha = alpha,
                            isRewindHold = item.isRewindHold,
                            isFastForwardTrigger = item.isFastForwardTrigger,
                            onClick = item.onClick,
                            onRewindHoldChanged = onRewindHoldChanged,
                            onRewindRadialStart = onRewindRadialStart,
                            onRewindRadialMove = onRewindRadialMove,
                            onRewindRadialEnd = onRewindRadialEnd,
                            onFastForwardPressChanged = onFastForwardHoldChanged,
                            onLongPressRadialStart = onLongPressRadialStart,
                            onLongPressRadialMove = onLongPressRadialMove,
                            onLongPressRadialEnd = onLongPressRadialEnd,
                        )
                    }
                }
            }
        }
    }
}
