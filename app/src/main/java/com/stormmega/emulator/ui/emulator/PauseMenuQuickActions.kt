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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.VideogameAsset
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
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
    val accent: Color? = null,
    val active: Boolean = false,
    val enabled: Boolean = true,
    val badge: String? = null,
    val onClick: () -> Unit,
)

@Composable
internal fun buildPauseQuickTiles(
    system: ConsoleSystem,
    sixButtonPad: Boolean,
    fastForwardActive: Boolean,
    raHardcoreActive: Boolean,
    activeSlot: Int,
    hiddenKeys: Set<String>,
    onQuickSave: () -> Unit,
    onQuickLoad: () -> Unit,
    onOpenSaveSlots: () -> Unit,
    onToggleFastForward: () -> Unit,
    onTakeScreenshot: () -> Unit,
    onToggleSixButton: () -> Unit,
    onSwapCdDisc: () -> Unit,
    onOpenHardware: () -> Unit,
    onOpenVideo: () -> Unit,
    onOpenAudio: () -> Unit,
    onOpenCheats: () -> Unit,
    onOpenMultiplayer: () -> Unit,
    onOpenAchievements: () -> Unit,
    onOpenOverlay: () -> Unit,
    onOpenSkin: () -> Unit,
    onOpenBezel: () -> Unit,
    onOpenLayoutEditor: () -> Unit,
    onRequestRestart: () -> Unit,
    onRequestExit: () -> Unit,
): List<PauseTileItem> {
    val colors = watermelon
    val all = buildList {
        add(PauseTileItem("qsave", stringResource(R.string.key_qsave), Icons.Filled.Save, badge = "#$activeSlot", onClick = onQuickSave))
        add(
            PauseTileItem(
                key = "qload",
                label = stringResource(R.string.qbtn_qload),
                icon = Icons.Filled.Upload,
                enabled = !raHardcoreActive,
                badge = "#$activeSlot",
                onClick = onQuickLoad,
            ),
        )
        add(PauseTileItem("slots", stringResource(R.string.pause_slots), Icons.Filled.History, onClick = onOpenSaveSlots))
        add(
            PauseTileItem(
                key = "ff",
                label = stringResource(R.string.pause_fast_forward),
                icon = Icons.Filled.FastForward,
                active = fastForwardActive,
                onClick = onToggleFastForward,
            ),
        )
        add(PauseTileItem("shot", stringResource(R.string.pause_screenshot), Icons.Filled.CameraAlt, onClick = onTakeScreenshot))

        // Sega 16-bit quick 3-Button / 6-Button toggle
        if (system.isSixButtonSystem && system != ConsoleSystem.SEGA_32X && system != ConsoleSystem.NOMAD) {
            add(
                PauseTileItem(
                    key = "pad_mode",
                    label = stringResource(if (sixButtonPad) R.string.pad_mode_6btn else R.string.pad_mode_3btn),
                    icon = Icons.Filled.Gamepad,
                    active = sixButtonPad,
                    onClick = onToggleSixButton,
                ),
            )
        }
        // Sega CD / Mega-CD quick Disc Swap
        if (system.isCdSystem) {
            add(
                PauseTileItem(
                    key = "cd_swap",
                    label = stringResource(R.string.sega_disc_swap),
                    icon = Icons.Filled.Album,
                    accent = Color(0xFF22C55E),
                    onClick = onSwapCdDisc,
                ),
            )
        }

        // Sega Hardware Controls (Port 1/2 devices, Lock-On, Region, Overclock)
        add(PauseTileItem("hardware", stringResource(R.string.sega_port_device_title), Icons.Filled.Memory, onClick = onOpenHardware))
        add(PauseTileItem("video", stringResource(R.string.pause_video), Icons.Filled.Tune, onClick = onOpenVideo))
        add(PauseTileItem("audio", stringResource(R.string.pause_audio), Icons.Filled.VolumeUp, onClick = onOpenAudio))
        add(PauseTileItem("cheats", stringResource(R.string.pause_cheats), Icons.Filled.BugReport, enabled = !raHardcoreActive, onClick = onOpenCheats))
        add(PauseTileItem("multiplayer", stringResource(R.string.menu_multiplayer), Icons.Filled.Groups, enabled = !raHardcoreActive, onClick = onOpenMultiplayer))
        add(PauseTileItem("trophies", stringResource(R.string.pause_achievements), Icons.Filled.EmojiEvents, accent = Color(0xFFFACC15), onClick = onOpenAchievements))
        add(PauseTileItem("overlay", stringResource(R.string.pause_customize), Icons.Filled.VideogameAsset, onClick = onOpenOverlay))
        add(PauseTileItem("skin", stringResource(R.string.screen_preset_skin), Icons.Filled.Palette, onClick = onOpenSkin))
        add(PauseTileItem("bezel", stringResource(R.string.bezel_picker_title), Icons.Filled.Image, onClick = onOpenBezel))
        add(PauseTileItem("layout", stringResource(R.string.layout_screen_btn), Icons.Filled.Edit, onClick = onOpenLayoutEditor))

        // Mandatory order: Restart right before Exit!
        add(PauseTileItem("restart", stringResource(R.string.pause_reset), Icons.Filled.Refresh, accent = Color(0xFFF59E0B), onClick = onRequestRestart))
        add(PauseTileItem("exit", stringResource(R.string.pause_exit), Icons.AutoMirrored.Filled.ExitToApp, accent = colors.red, onClick = onRequestExit))
    }

    val protectedKeys = setOf("qsave", "slots", "restart", "exit")
    return all.filter { it.key in protectedKeys || it.key !in hiddenKeys }.sortedBy { stormPauseTileCanonicalRank(it.key) }
}

@Composable
internal fun PauseResumeBannerButton(
    focusRequester: FocusRequester,
    onResume: () -> Unit,
) {
    val colors = watermelon
    val onAccent = if (colors.green.luminance() > 0.45f) Color(0xFF0B0F14) else Color.White
    val src = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(14.dp)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(shape)
            .background(colors.green)
            .focusRequester(focusRequester)
            .stormTvFocusRing(src, shape = shape, focusBorderColor = Color.White)
            .clickable(interactionSource = src, indication = null, onClick = onResume)
            .padding(horizontal = 16.dp),
    ) {
        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = onAccent, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.v870_overlay_resume_game),
            color = onAccent,
            fontFamily = SpaceGrotesk,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
        )
    }
}

@Composable
internal fun PauseTileCard(
    item: PauseTileItem,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val isDestructive = item.key == "reset" || item.key == "restart" || item.key == "exit"
    val accent = item.accent ?: colors.green
    val shape = RoundedCornerShape(14.dp)
    val src = remember(item.key) { MutableInteractionSource() }
    val tileSurface = when {
        !item.enabled -> colors.surface2.copy(alpha = 0.55f)
        isDestructive -> lerp(colors.surface2, colors.red, if (colors.isDark) 0.16f else 0.12f)
        item.active -> accent.copy(alpha = 0.20f)
        else -> colors.surface2
    }
    val borderCol = when {
        !item.enabled -> Color(0xFFFACC15).copy(alpha = 0.35f)
        isDestructive -> colors.red.copy(alpha = 0.45f)
        item.active -> accent
        else -> colors.line
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .height(78.dp)
            .alpha(if (item.enabled) 1f else 0.55f)
            .clip(shape)
            .background(tileSurface)
            .border(
                width = if (item.active) 1.5.dp else 1.dp,
                color = borderCol,
                shape = shape,
            )
            .stormTvFocusRing(src, shape = shape)
            .clickable(interactionSource = src, indication = null, enabled = item.enabled, onClick = item.onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp),
    ) {
        Box {
            StormPauseTileIcon(
                tileKey = item.key,
                fallback = item.icon,
                destructive = isDestructive,
                locked = !item.enabled,
                badgeSize = 32.dp,
                iconSize = 18.dp,
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (item.badge != null) "${item.label} ${item.badge}" else item.label,
            color = when {
                !item.enabled -> colors.text2.copy(alpha = 0.55f)
                isDestructive -> colors.red
                else -> colors.text
            },
            fontFamily = SpaceGrotesk,
            fontSize = 11.5.sp,
            fontWeight = if (item.active) FontWeight.Bold else FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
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
        "qload" to R.string.qbtn_qload,
        "ff" to R.string.pause_fast_forward,
        "shot" to R.string.pause_screenshot,
        "hardware" to R.string.sega_port_device_title,
        "video" to R.string.pause_video,
        "audio" to R.string.pause_audio,
        "cheats" to R.string.pause_cheats,
        "multiplayer" to R.string.menu_multiplayer,
        "trophies" to R.string.pause_achievements,
        "overlay" to R.string.pause_customize,
        "skin" to R.string.screen_preset_skin,
        "bezel" to R.string.bezel_picker_title,
        "layout" to R.string.layout_screen_btn,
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
