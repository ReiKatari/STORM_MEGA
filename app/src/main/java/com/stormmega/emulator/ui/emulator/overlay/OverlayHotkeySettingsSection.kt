package com.stormmega.emulator.ui.emulator.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormmega.emulator.R
import com.stormmega.emulator.model.SystemOverlayProfile
import com.stormmega.emulator.ui.common.StormDsSwitchPreferenceCard
import com.stormmega.emulator.ui.common.stormTvFocusRing
import com.stormmega.emulator.ui.theme.SpaceGrotesk
import com.stormmega.emulator.ui.theme.watermelon

/**
 * Hotkey-strip visibility & shape settings inside OverlayPickerDialog.
 */
@Composable
internal fun OverlayHotkeySettingsSection(
    profile: SystemOverlayProfile,
    onUpdate: ((SystemOverlayProfile) -> SystemOverlayProfile) -> Unit,
) {
    val colors = watermelon

    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.overlay_quick_strip),
        checked = profile.showQuickStrip,
        onCheckedChange = { v -> onUpdate { it.copy(showQuickStrip = v) } },
        horizontalPadding = 0.dp,
    )

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        OverlayCustomizationKit.HOTKEY_STYLES.forEach { opt ->
            val sel = profile.hotkeyStyle.equals(opt.key, ignoreCase = true)
            val src = remember(opt.key) { MutableInteractionSource() }
            val shape = RoundedCornerShape(10.dp)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .clip(shape)
                    .background(if (sel) colors.greenDim else colors.surface2)
                    .border(1.dp, if (sel) colors.green else colors.line, shape)
                    .stormTvFocusRing(src, shape = shape)
                    .clickable(interactionSource = src, indication = null) {
                        onUpdate { it.copy(hotkeyStyle = opt.key) }
                    }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
            ) {
                Text(
                    text = stringResource(opt.labelRes),
                    color = if (sel) colors.green else colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 11.5.sp,
                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                )
            }
        }
    }

    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.hotkey_open_menu),
        checked = profile.showMenuBtn,
        onCheckedChange = { v -> onUpdate { it.copy(showMenuBtn = v) } },
        horizontalPadding = 0.dp,
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.qbtn_rewind),
        checked = profile.showRewindBtn,
        onCheckedChange = { v -> onUpdate { it.copy(showRewindBtn = v) } },
        horizontalPadding = 0.dp,
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.pause_fast_forward),
        checked = profile.showFastForwardBtn,
        onCheckedChange = { v -> onUpdate { it.copy(showFastForwardBtn = v) } },
        horizontalPadding = 0.dp,
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.key_qsave),
        checked = profile.showQuickSaveBtn,
        onCheckedChange = { v -> onUpdate { it.copy(showQuickSaveBtn = v) } },
        horizontalPadding = 0.dp,
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.qbtn_qload),
        checked = profile.showQuickLoadBtn,
        onCheckedChange = { v -> onUpdate { it.copy(showQuickLoadBtn = v) } },
        horizontalPadding = 0.dp,
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.qbtn_screenshot),
        checked = profile.showScreenshotBtn,
        onCheckedChange = { v -> onUpdate { it.copy(showScreenshotBtn = v) } },
        horizontalPadding = 0.dp,
    )
}
