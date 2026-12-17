package com.stormmega.emulator.ui.emulator

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.stormmega.emulator.R
import com.stormmega.emulator.netplay.UnifiedMultiplayerMode
import com.stormmega.emulator.netplay.UnifiedNetplay4ModeSection
import com.stormmega.emulator.ui.common.StormDsDialogScaffold

/**
 * Unified 4-Mode Multiplayer Panel (Local / LAN TCP / Internet Relay / Local-over-Internet).
 * Wired 100% to Wave 1A's unified nativeNetplay* APIs (MEGA-052, MEGA-060).
 */
@Composable
fun MultiplayerPanelContent(
    nativeHandle: Long,
    romTitle: String? = null,
    onModeActivated: ((UnifiedMultiplayerMode) -> Unit)? = null,
) {
    UnifiedNetplay4ModeSection(
        nativeHandle = nativeHandle,
        romTitle = romTitle,
        onModeActivated = onModeActivated,
    )
}

/**
 * Full-featured Multiplayer Hub overlay invoked from MainActivity top bar.
 */
@Composable
fun MultiplayerHubOverlay(
    onDismiss: () -> Unit,
) {
    MultiplayerDialog(
        nativeHandle = 0L,
        romTitle = null,
        onDismiss = onDismiss,
    )
}

/**
 * In-game and library Multiplayer Dialog using canonical StormDsDialogScaffold.
 */
@Composable
fun MultiplayerDialog(
    nativeHandle: Long,
    romTitle: String? = null,
    onDismiss: () -> Unit,
) {
    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.menu_multiplayer),
        subtitle = stringResource(R.string.set_multiplayer_summary),
        icon = Icons.Filled.Groups,
        maxWidth = 760.dp,
        maxHeightFraction = 0.88f,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            MultiplayerPanelContent(
                nativeHandle = nativeHandle,
                romTitle = romTitle,
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}
