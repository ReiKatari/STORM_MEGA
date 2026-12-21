@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.stormmega.emulator.ui.emulator.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormmega.emulator.R
import com.stormmega.emulator.model.ConsoleSystem
import com.stormmega.emulator.model.OrientationControlsLayout
import com.stormmega.emulator.model.SystemOverlayProfile
import com.stormmega.emulator.ui.common.StormPlatformDropdown
import com.stormmega.emulator.ui.theme.SpaceGrotesk
import com.stormmega.emulator.ui.theme.watermelon
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow

/**
 * Pro Studio Top Toolbar: 20 Sega platform dropdown, Rulers, Snap Grid,
 * Mirror L<->R, 40-step Undo/Redo, Screen Size/Pos, Orientation toggle, Reset, Save.
 */
@Composable
internal fun LayoutEditorTopToolbar(
    activeSystem: ConsoleSystem,
    showRulers: Boolean,
    gridMode: GridSnapMode,
    mirrorEnabled: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    hasUnsavedChanges: Boolean,
    onSelectSystem: (ConsoleSystem) -> Unit,
    onToggleRulers: () -> Unit,
    onCycleGrid: () -> Unit,
    onToggleMirror: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onOpenScreenDialog: () -> Unit,
    onToggleOrientation: () -> Unit,
    onResetLayout: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val onAccent = if (colors.green.luminance() > 0.45f) Color(0xFF0B0F14) else Color.White

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xE0090D18))
            .border(0.8.dp, Color(0x3394A3B8))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Row 1: Studio action buttons
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier
                .fillMaxWidth(),
        ) {
            ToolbarIconChip(Icons.Filled.Straighten, stringResource(R.string.layout_rulers), active = showRulers, onClick = onToggleRulers)
            ToolbarIconChip(Icons.Filled.GridOn, "${stringResource(R.string.layout_snap_grid)} ${gridMode.label}", active = gridMode != GridSnapMode.OFF, onClick = onCycleGrid)
            ToolbarIconChip(Icons.Filled.CompareArrows, stringResource(R.string.layout_mirror_lr), active = mirrorEnabled, onClick = onToggleMirror)
            ToolbarIconChip(Icons.AutoMirrored.Filled.Undo, stringResource(R.string.layout_undo), active = false, enabled = canUndo, onClick = onUndo)
            ToolbarIconChip(Icons.AutoMirrored.Filled.Redo, stringResource(R.string.layout_redo), active = false, enabled = canRedo, onClick = onRedo)
            ToolbarIconChip(Icons.Filled.AspectRatio, stringResource(R.string.layout_screen_btn), active = false, onClick = onOpenScreenDialog)
            ToolbarIconChip(Icons.Filled.ScreenRotation, "", active = false, onClick = onToggleOrientation)
            ToolbarIconChip(Icons.Filled.Refresh, "", active = false, onClick = onResetLayout)

            val saveShape = RoundedCornerShape(10.dp)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(saveShape)
                    .background(if (hasUnsavedChanges) colors.green else Color(0xFF1E293B))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onSave)
                    .padding(horizontal = 11.dp, vertical = 7.dp),
            ) {
                Icon(Icons.Filled.Save, contentDescription = null, tint = if (hasUnsavedChanges) onAccent else Color.White, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.save),
                    color = if (hasUnsavedChanges) onAccent else Color.White,
                    fontFamily = SpaceGrotesk,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        // Row 2: All 20 canonical Sega platforms Dropdown with ic_plat_*.png icons
        StormPlatformDropdown(
            selectedSystem = activeSystem,
            onSelectSystem = onSelectSystem,
            compact = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun ToolbarIconChip(
    icon: ImageVector,
    label: String,
    active: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = watermelon
    val shape = RoundedCornerShape(10.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .alpha(if (enabled) 1f else 0.38f)
            .clip(shape)
            .background(if (active) colors.greenDim else Color(0xFF161D2D))
            .border(1.dp, if (active) colors.green else Color(0x4094A3B8), shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
                onClick = onClick,
            )
            .padding(horizontal = if (label.isEmpty()) 8.dp else 9.dp, vertical = 7.dp),
    ) {
        Icon(icon, contentDescription = label.ifEmpty { null }, tint = if (active) colors.green else Color.White, modifier = Modifier.size(15.dp))
        if (label.isNotEmpty()) {
            Spacer(Modifier.width(4.dp))
            Text(
                text = label,
                color = if (active) colors.green else Color(0xFFE2E8F0),
                fontFamily = SpaceGrotesk,
                fontSize = 11.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

/**
 * Interactive draggable canvas for all active Sega controls on the current system (MegaControllerSpec).
 */
@Composable
internal fun LayoutEditorDraggableControlsCanvas(
    spec: MegaControllerSpec,
    profile: SystemOverlayProfile,
    controlsLayout: OrientationControlsLayout,
    safeRect: Rect,
    selectedElement: EditorElement?,
    onSelect: (EditorElement) -> Unit,
    onDragStart: (EditorElement) -> Unit,
    onDragDelta: (EditorElement, Offset) -> Unit,
    onDragEnd: () -> Unit,
) {
    val density = LocalDensity.current
    val style = remember(profile.buttonStyle, spec.system) {
        OverlayCustomizationKit.applyAccentOverride(
            ButtonThemeManager.resolve(profile.buttonStyle, spec.system),
            profile.customAccentColorHex,
        )
    }
    val activeElems = remember(spec, profile) { LayoutEditorSnapEngine.activeElementsFor(spec, profile) }
    val alpha = (profile.opacityPercent.coerceIn(25, 100) / 100f)

    Box(modifier = Modifier.fillMaxSize()) {
        activeElems.forEach { elem ->
            val pos = LayoutEditorSnapEngine.getPosition(controlsLayout, elem)
            val cx = safeRect.left + safeRect.width * pos.xFraction
            val cy = safeRect.top + safeRect.height * pos.yFraction
            val isPill = elem == EditorElement.MODE || elem == EditorElement.START ||
                elem == EditorElement.COIN || elem == EditorElement.PAGE_PREV ||
                elem == EditorElement.PAGE_NEXT || elem == EditorElement.KBD_TOGGLE
            val isDpad = elem == EditorElement.DPAD || elem == EditorElement.RIGHT_STICK
            val isHotkey = elem == EditorElement.MENU || elem == EditorElement.REWIND ||
                elem == EditorElement.FAST_FORWARD || elem == EditorElement.QUICK_SAVE ||
                elem == EditorElement.QUICK_LOAD || elem == EditorElement.SCREENSHOT

            val wDp = when {
                isDpad -> (88f * pos.scale).coerceIn(54f, 132f).dp
                isPill -> (64f * pos.scale).coerceIn(46f, 100f).dp
                isHotkey -> (36f * pos.scale).coerceIn(26f, 54f).dp
                else -> (54f * pos.scale).coerceIn(36f, 82f).dp
            }
            val hDp = when {
                isPill -> (28f * pos.scale).coerceIn(22f, 42f).dp
                else -> wDp
            }
            val wPx = with(density) { wDp.toPx() }
            val hPx = with(density) { hDp.toPx() }
            val selected = elem == selectedElement
            val shape = if (isPill) RoundedCornerShape(999.dp) else CircleShape
            val label = LayoutEditorSnapEngine.labelForElement(elem, spec)

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .offset { IntOffset((cx - wPx * 0.5f).roundToInt(), (cy - hPx * 0.5f).roundToInt()) }
                    .size(wDp, hDp)
                    .clip(shape)
                    .background(
                        if (selected) style.glow.copy(alpha = 0.36f)
                        else style.btnATop.copy(alpha = 0.72f * alpha),
                    )
                    .border(
                        width = if (selected) 2.2.dp else 1.2.dp,
                        color = if (selected) style.glow else Color.White.copy(alpha = 0.55f),
                        shape = shape,
                    )
                    .pointerInput(elem) {
                        detectDragGestures(
                            onDragStart = {
                                onSelect(elem)
                                onDragStart(elem)
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                onDragDelta(elem, dragAmount)
                            },
                            onDragEnd = { onDragEnd() },
                            onDragCancel = { onDragEnd() },
                        )
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { onSelect(elem) },
            ) {
                Text(
                    text = label,
                    color = Color.White,
                    fontFamily = SpaceGrotesk,
                    fontSize = if (isPill || isHotkey) 10.sp else 12.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                )
            }
        }
    }
}
