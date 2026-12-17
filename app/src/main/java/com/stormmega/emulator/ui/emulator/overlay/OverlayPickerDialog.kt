package com.stormmega.emulator.ui.emulator.overlay

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormmega.emulator.R
import com.stormmega.emulator.data.MegaPrefs
import com.stormmega.emulator.model.ConsoleSystem
import com.stormmega.emulator.ui.common.StormDsDialogScaffold
import com.stormmega.emulator.ui.common.StormPlatformDropdown
import com.stormmega.emulator.ui.common.stormTvFocusRing
import com.stormmega.emulator.ui.theme.SpaceGrotesk
import com.stormmega.emulator.ui.theme.watermelon

/**
 * Modular 20-platform Sega Overlay & Controls customization dialog.
 * Supports 3-mode left control, 3 D-Pad styles, Left-Handed mirror, 20 Sega button themes,
 * hotkey strip toggles, screen/shader settings, and direct launch into LayoutEditorActivity.
 */
@Composable
fun OverlayPickerDialog(
    initialSystem: ConsoleSystem = ConsoleSystem.MEGA_DRIVE,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    var activeSystem by remember(initialSystem) { mutableStateOf(initialSystem) }
    var activeTab by remember { mutableIntStateOf(0) } // 0=Controls & Style, 1=Hotkeys, 2=Screen & Shaders
    val profile by MegaPrefs.overlayStateFor(activeSystem)
    val onAccent = if (colors.green.luminance() > 0.45f) Color(0xFF0B0F14) else Color.White

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.ctrl_overlay_fmt, activeSystem.label),
        subtitle = stringResource(R.string.overlay_layout_presets),
        icon = Icons.Filled.Gamepad,
        fullScreen = true,
        headerAction = {
            val resetSrc = remember { MutableInteractionSource() }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surface2)
                    .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                    .stormTvFocusRing(resetSrc, shape = RoundedCornerShape(10.dp))
                    .clickable(interactionSource = resetSrc, indication = null) {
                        MegaPrefs.saveOverlayProfile(activeSystem, MegaPrefs.defaultOverlayFor(activeSystem))
                    },
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = "Reset", tint = colors.text, modifier = Modifier.size(18.dp))
            }
        },
    ) {
        StormPlatformDropdown(
            selectedSystem = activeSystem,
            onSelectSystem = { activeSystem = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
        )

        // Sub-tabs row + Open Pro Layout Editor CTA (2-row zero-truncation layout)
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 4.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
            ) {
                val tabLabels = listOf(
                    stringResource(R.string.overlay_layout_presets),
                    stringResource(R.string.overlay_quick_strip),
                    stringResource(R.string.pause_screen),
                )
                tabLabels.forEachIndexed { idx, label ->
                    val sel = activeTab == idx
                    val src = remember(idx) { MutableInteractionSource() }
                    val shape = RoundedCornerShape(10.dp)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(shape)
                            .background(if (sel) colors.greenDim else colors.surface2)
                            .border(1.dp, if (sel) colors.green else colors.line, shape)
                            .stormTvFocusRing(src, shape = shape)
                            .clickable(interactionSource = src, indication = null) { activeTab = idx }
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = label,
                            color = if (sel) colors.green else colors.text,
                            fontFamily = SpaceGrotesk,
                            fontSize = 11.5.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            softWrap = true,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            val editSrc = remember { MutableInteractionSource() }
            val editShape = RoundedCornerShape(10.dp)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(editShape)
                    .background(colors.green)
                    .stormTvFocusRing(editSrc, shape = editShape)
                    .clickable(interactionSource = editSrc, indication = null) {
                        context.startActivity(
                            Intent(context, LayoutEditorActivity::class.java).apply {
                                putExtra("system", activeSystem.name)
                            },
                        )
                    }
                    .padding(horizontal = 12.dp, vertical = 9.dp),
            ) {
                Icon(Icons.Filled.Edit, contentDescription = null, tint = onAccent, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.pause_customize),
                    color = onAccent,
                    fontFamily = SpaceGrotesk,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    softWrap = true,
                    textAlign = TextAlign.Center,
                )
            }
        }

        Spacer(Modifier.height(4.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (activeTab) {
                0 -> OverlayControlsAndThemeTab(
                    system = activeSystem,
                    profile = profile,
                    onUpdate = { transform -> MegaPrefs.updateOverlayProfile(activeSystem, transform) },
                )
                1 -> OverlayHotkeySettingsSection(
                    profile = profile,
                    onUpdate = { transform -> MegaPrefs.updateOverlayProfile(activeSystem, transform) },
                )
                else -> OverlayScreenAndShaderSection(
                    system = activeSystem,
                    profile = profile,
                    onUpdate = { transform -> MegaPrefs.updateOverlayProfile(activeSystem, transform) },
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
