package com.stormmega.emulator.ui.emulator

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
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Upload
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormmega.emulator.R
import com.stormmega.emulator.data.MegaPrefs
import com.stormmega.emulator.model.ConsoleSystem
import com.stormmega.emulator.ui.common.StormDsDialogScaffold
import com.stormmega.emulator.ui.common.StormDsSwitchPreferenceCard
import com.stormmega.emulator.ui.common.stormTvFocusRing
import com.stormmega.emulator.ui.theme.SpaceGrotesk
import com.stormmega.emulator.ui.theme.WatermelonMono
import com.stormmega.emulator.ui.theme.watermelon

internal enum class PauseSubDialog {
    NONE,
    SAVE_SLOTS,
    VIDEO,
    AUDIO,
    HARDWARE,
    CHEATS,
    RAM_FINDER,
    MULTIPLAYER,
    ACHIEVEMENTS,
    SKIN_PICKER,
    BEZEL_PICKER,
    OVERLAY_PICKER,
    CUSTOMIZER,
}

internal enum class PauseConfirmAction {
    NONE,
    RESET,
    EXIT,
    SWITCH_TO_HARDCORE,
}

internal data class PauseTileItem(
    val key: String,
    val label: String,
    val icon: ImageVector,
    val badge: String? = null,
    val extendedOnly: Boolean = false,
    val destructive: Boolean = false,
    val lockedInHardcore: Boolean = false,
    val active: Boolean = false,
    val onClick: () -> Unit,
)

@Composable
internal fun buildPauseQuickTiles(
    system: ConsoleSystem,
    sixButtonPad: Boolean,
    fastForwardActive: Boolean,
    fastForwardMultiplier: Float,
    rewindAvailableFrames: Int,
    raHardcoreActive: Boolean,
    raBadge: String?,
    resolutionScale: Int,
    activeSlot: Int,
    extendedMenu: Boolean,
    hiddenKeys: Set<String>,
    excludeSpeedTiles: Boolean,
    onQuickSave: () -> Unit,
    onQuickLoad: () -> Unit,
    onToggleFastForward: () -> Unit,
    onRewindStep: () -> Unit,
    onTakeScreenshot: () -> Unit,
    onToggleSixButton: () -> Unit,
    onSwapCdDisc: () -> Unit,
    onOpenHardware: () -> Unit,
    onOpenVideo: () -> Unit,
    onOpenAudio: () -> Unit,
    onOpenCheats: () -> Unit,
    onOpenRamFinder: () -> Unit,
    onOpenMultiplayer: () -> Unit,
    onOpenAchievements: () -> Unit,
    onOpenOverlay: () -> Unit,
    onOpenSkin: () -> Unit,
    onOpenLayoutEditor: () -> Unit,
    onOpenSettings: () -> Unit,
    onRequestRestart: () -> Unit,
    onRequestExit: () -> Unit,
): List<PauseTileItem> {
    val ffBadge = if (fastForwardActive) {
        com.stormmega.emulator.ui.emulator.overlay.formatFastForwardSpeedLabel(
            fastForwardMultiplier,
            stringResource(R.string.ff_speed_unlimited),
        )
    } else null
    val rwBadge = if (raHardcoreActive) "HC" else if (rewindAvailableFrames > 0) stringResource(R.string.unit_frames_short, rewindAvailableFrames) else null

    val all = buildList {
        add(PauseTileItem("save_state", stringResource(R.string.pause_save_state), Icons.Filled.Download, badge = "#$activeSlot", onClick = onQuickSave))
        add(
            PauseTileItem(
                key = "load_state",
                label = stringResource(R.string.pause_load_state),
                icon = Icons.Filled.Upload,
                badge = if (raHardcoreActive) "HC" else "#$activeSlot",
                lockedInHardcore = raHardcoreActive,
                onClick = onQuickLoad,
            ),
        )
        add(
            PauseTileItem(
                key = "fast_forward",
                label = stringResource(R.string.pause_fast_forward),
                icon = Icons.Filled.FastForward,
                badge = ffBadge,
                active = fastForwardActive,
                onClick = onToggleFastForward,
            ),
        )
        add(
            PauseTileItem(
                key = "rewind",
                label = stringResource(R.string.pause_rewind),
                icon = Icons.Filled.History,
                badge = rwBadge,
                lockedInHardcore = raHardcoreActive,
                onClick = onRewindStep,
            ),
        )
        add(
            PauseTileItem(
                key = "multiplayer",
                label = stringResource(R.string.pause_multiplayer),
                icon = Icons.Filled.Cable,
                lockedInHardcore = raHardcoreActive,
                onClick = onOpenMultiplayer,
            ),
        )
        add(PauseTileItem("screenshot", stringResource(R.string.pause_screenshot), Icons.Filled.CameraAlt, onClick = onTakeScreenshot))
        add(PauseTileItem("skins", stringResource(R.string.pause_skins), Icons.Filled.Devices, badge = system.label, onClick = onOpenSkin))
        add(PauseTileItem("overlay", stringResource(R.string.pause_overlay), Icons.Filled.Gamepad, onClick = onOpenOverlay))
        add(PauseTileItem("screen", stringResource(R.string.pause_screen), Icons.Filled.AspectRatio, onClick = onOpenLayoutEditor))
        add(PauseTileItem("video", stringResource(R.string.pause_video), Icons.Filled.Palette, badge = "${resolutionScale}x", extendedOnly = true, onClick = onOpenVideo))
        add(PauseTileItem("audio", stringResource(R.string.pause_audio), Icons.Filled.GraphicEq, extendedOnly = true, onClick = onOpenAudio))
        add(
            PauseTileItem(
                key = "cheats",
                label = stringResource(R.string.pause_cheats),
                icon = Icons.Filled.Tune,
                badge = if (raHardcoreActive) "HC" else null,
                lockedInHardcore = raHardcoreActive,
                onClick = onOpenCheats,
            ),
        )
        add(
            PauseTileItem(
                key = "ram_finder",
                label = stringResource(R.string.pause_ram_finder),
                icon = Icons.Filled.Search,
                badge = if (raHardcoreActive) "HC" else null,
                extendedOnly = true,
                lockedInHardcore = raHardcoreActive,
                onClick = onOpenRamFinder,
            ),
        )
        add(PauseTileItem("hardware", stringResource(R.string.sega_port_device_title), Icons.Filled.Memory, extendedOnly = true, onClick = onOpenHardware))
        if (system.isSixButtonSystem && system != ConsoleSystem.SEGA_32X && system != ConsoleSystem.NOMAD) {
            add(
                PauseTileItem(
                    key = "pad_mode",
                    label = stringResource(if (sixButtonPad) R.string.pad_mode_6btn else R.string.pad_mode_3btn),
                    icon = Icons.Filled.Gamepad,
                    extendedOnly = true,
                    active = sixButtonPad,
                    onClick = onToggleSixButton,
                ),
            )
        }
        if (system.isCdSystem) {
            add(
                PauseTileItem(
                    key = "cd_swap",
                    label = stringResource(R.string.sega_disc_swap),
                    icon = Icons.Filled.Album,
                    extendedOnly = true,
                    onClick = onSwapCdDisc,
                ),
            )
        }
        add(PauseTileItem("achievements", stringResource(R.string.pause_achievements), Icons.Filled.EmojiEvents, badge = raBadge, onClick = onOpenAchievements))
        add(PauseTileItem("settings", stringResource(R.string.settings), Icons.Filled.Settings, onClick = onOpenSettings))
        add(PauseTileItem("reset", stringResource(R.string.pause_reset), Icons.Filled.RestartAlt, destructive = true, onClick = onRequestRestart))
        add(PauseTileItem("exit", stringResource(R.string.pause_exit), Icons.AutoMirrored.Filled.Logout, destructive = true, onClick = onRequestExit))
    }

    val protectedKeys = setOf("save_state", "settings", "reset", "exit")
    return all.filter { tile ->
        val visible = tile.key in protectedKeys || !hiddenKeys.contains(tile.key)
        val speedOk = !excludeSpeedTiles || (tile.key != "fast_forward" && tile.key != "rewind")
        (extendedMenu || !tile.extendedOnly) && visible && speedOk
    }.sortedBy { stormPauseTileCanonicalRank(it.key) }
}

@Composable
internal fun PauseTileCard(
    tile: PauseTileItem,
    compactHeight: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val src = remember(tile.key) { MutableInteractionSource() }
    val shape = RoundedCornerShape(14.dp)
    val tileSurface = when {
        tile.lockedInHardcore -> colors.surface2.copy(alpha = 0.55f)
        tile.destructive -> lerp(colors.surface2, colors.red, if (colors.isDark) 0.16f else 0.12f)
        tile.active -> colors.green.copy(alpha = 0.20f)
        else -> colors.surface2
    }
    val borderCol = when {
        tile.lockedInHardcore -> Color(0xFFFACC15).copy(alpha = 0.35f)
        tile.destructive -> colors.red.copy(alpha = 0.45f)
        tile.active -> colors.green
        else -> colors.line
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(if (compactHeight) 68.dp else 74.dp)
            .alpha(if (tile.lockedInHardcore) 0.6f else 1f)
            .clip(shape)
            .background(tileSurface)
            .border(width = if (tile.active) 1.5.dp else 1.dp, color = borderCol, shape = shape)
            .stormTvFocusRing(src, shape = shape)
            .clickable(interactionSource = src, indication = null, enabled = !tile.lockedInHardcore, onClick = tile.onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp),
    ) {
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            StormPauseTileIcon(
                tileKey = tile.key,
                fallback = tile.icon,
                destructive = tile.destructive,
                locked = tile.lockedInHardcore,
                badgeSize = if (compactHeight) 30.dp else 32.dp,
                iconSize = if (compactHeight) 16.dp else 18.dp,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = tile.label,
                color = if (tile.destructive) colors.red else colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = if (compactHeight) 10.sp else 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                lineHeight = 12.sp,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (!tile.badge.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .clip(RoundedCornerShape(5.dp))
                    .background(if (tile.lockedInHardcore) Color(0xFFFACC15).copy(alpha = 0.2f) else colors.surface.copy(alpha = 0.9f))
                    .padding(horizontal = 4.dp, vertical = 1.dp),
            ) {
                Text(
                    text = tile.badge,
                    color = if (tile.lockedInHardcore) Color(0xFFFACC15) else colors.green,
                    fontFamily = WatermelonMono,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
    }
}

internal fun togglePauseTileVisibility(currentHidden: Set<String>, key: String, show: Boolean): Set<String> =
    if (show) currentHidden - key else currentHidden + key

@Composable
internal fun PauseCustomizerDialog(
    onDismiss: () -> Unit,
) {
    val hidden = MegaPrefs.hiddenPauseTilesState.value
    val configurable = listOf(
        "load_state" to R.string.pause_load_state,
        "fast_forward" to R.string.pause_fast_forward,
        "rewind" to R.string.pause_rewind,
        "multiplayer" to R.string.pause_multiplayer,
        "screenshot" to R.string.pause_screenshot,
        "skins" to R.string.pause_skins,
        "overlay" to R.string.pause_overlay,
        "screen" to R.string.pause_screen,
        "video" to R.string.pause_video,
        "audio" to R.string.pause_audio,
        "cheats" to R.string.pause_cheats,
        "ram_finder" to R.string.pause_ram_finder,
        "hardware" to R.string.sega_port_device_title,
        "achievements" to R.string.pause_achievements,
    )

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.pause_customize),
        icon = Icons.Filled.Tune,
        maxWidth = 560.dp,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            configurable.forEach { (key, labelRes) ->
                val visible = key !in hidden
                StormDsSwitchPreferenceCard(
                    title = stringResource(labelRes),
                    checked = visible,
                    onCheckedChange = { show ->
                        MegaPrefs.setHiddenPauseTiles(togglePauseTileVisibility(hidden, key, show))
                    },
                    horizontalPadding = 0.dp,
                )
            }
        }
    }
}
