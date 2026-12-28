package com.stormmega.emulator.ui.emulator

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Switch
import androidx.compose.material.SwitchDefaults
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideogameAsset
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.stormmega.emulator.R
import com.stormmega.emulator.data.MegaPrefs
import com.stormmega.emulator.model.RomEntry
import com.stormmega.emulator.ui.common.bouncingClickable
import com.stormmega.emulator.ui.library.formatPlayTime
import com.stormmega.emulator.ui.theme.SpaceGrotesk
import com.stormmega.emulator.ui.theme.WatermelonMono
import com.stormmega.emulator.ui.theme.watermelon
import java.io.File
import kotlin.math.roundToInt

@Composable
internal fun PauseTelemetryHeaderCard(
    rom: RomEntry,
    boxArtPath: String?,
    useInternalTitle: Boolean,
    isLandscape: Boolean,
    currentTimeStr: String,
    batteryLevel: Int?,
    formattedSession: String,
    activeBackendLabel: String,
    hoursUnit: String,
    minutesUnit: String,
    hasRaSession: Boolean,
    raHardcoreActive: Boolean,
    raRichPresence: String,
    onToggleHardcore: () -> Unit,
    onResume: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surface)
            .border(1.dp, colors.line, RoundedCornerShape(16.dp))
            .padding(horizontal = 11.dp, vertical = if (isLandscape) 6.dp else 7.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .size(if (isLandscape) 34.dp else 36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.surface2)
                        .border(1.dp, colors.line, RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!boxArtPath.isNullOrBlank()) {
                        AsyncImage(
                            model = ImageRequest.Builder(context).data(File(boxArtPath)).build(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(Icons.Filled.VideogameAsset, contentDescription = null, tint = colors.green, modifier = Modifier.size(18.dp))
                    }
                }
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = rom.formattedTitle(useInternalTitle),
                        color = colors.text,
                        fontFamily = SpaceGrotesk,
                        fontSize = if (isLandscape) 13.5.sp else 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 1.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(colors.red.copy(alpha = 0.18f))
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.pause_paused_label),
                                color = colors.red,
                                fontFamily = SpaceGrotesk,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp,
                            )
                        }
                        if (hasRaSession) {
                            Spacer(Modifier.width(5.dp))
                            val modeCol = if (raHardcoreActive) Color(0xFFFACC15) else Color(0xFF38BDF8)
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(modeCol.copy(alpha = 0.18f))
                                    .border(0.75.dp, modeCol.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                                    .clickable(onClick = onToggleHardcore)
                                    .padding(horizontal = 5.dp, vertical = 1.dp),
                            ) {
                                Text(
                                    text = stringResource(if (raHardcoreActive) R.string.pause_ra_hardcore else R.string.pause_ra_casual),
                                    color = modeCol,
                                    fontFamily = WatermelonMono,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        val pt = formatPlayTime(rom.totalPlaySeconds, hoursUnit = hoursUnit, minutesUnit = minutesUnit)
                        if (pt.isNotEmpty()) {
                            Text(pt, color = colors.text2, fontSize = 9.5.sp, modifier = Modifier.padding(start = 6.dp))
                        }
                        if (isLandscape) {
                            Text(
                                text = buildString {
                                    append(" \u2022 ")
                                    append(currentTimeStr)
                                    if (batteryLevel != null) append(" \u2022 $batteryLevel%")
                                    append(" \u2022 ")
                                    append(formattedSession)
                                },
                                color = colors.text2,
                                fontFamily = WatermelonMono,
                                fontSize = 9.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surface2)
                        .border(1.5.dp, colors.green.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
                        .bouncingClickable(onClick = onResume)
                        .padding(horizontal = 11.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = colors.green, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.pause_resume), color = colors.green, fontFamily = SpaceGrotesk, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
            if (raRichPresence.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = raRichPresence,
                    color = if (raHardcoreActive) Color(0xFFFACC15) else colors.green,
                    fontFamily = WatermelonMono,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!isLandscape) {
                Spacer(Modifier.height(5.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.surface2.copy(alpha = 0.78f))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.AccessTime, contentDescription = null, tint = colors.text2, modifier = Modifier.size(12.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(currentTimeStr, color = colors.text, fontFamily = WatermelonMono, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                    }
                    if (batteryLevel != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.BatteryStd,
                                contentDescription = null,
                                tint = if (batteryLevel <= 20) colors.red else colors.green,
                                modifier = Modifier.size(12.dp),
                            )
                            Spacer(Modifier.width(3.dp))
                            Text("$batteryLevel%", color = colors.text, fontFamily = WatermelonMono, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.HourglassTop, contentDescription = null, tint = colors.text2, modifier = Modifier.size(12.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("$formattedSession \u2022 $activeBackendLabel", color = colors.text2, fontFamily = WatermelonMono, fontSize = 10.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
internal fun PauseQuickSlotBar(
    activeQuickSlot: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(colors.surface2)
            .border(1.dp, colors.line, RoundedCornerShape(11.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Layers, contentDescription = null, tint = colors.green, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(7.dp))
            Text(stringResource(R.string.pause_quick_slot_title), color = colors.text, fontFamily = SpaceGrotesk, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
        }
        Text(stringResource(R.string.pause_quick_slot_fmt, activeQuickSlot), color = colors.green, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun PauseLandscapeControlsSection(
    controller: EmulatorController,
    rewindEnabled: Boolean,
    raHardcore: Boolean,
    activeQuickSlot: Int,
    isExtended: Boolean,
    onOpenMultiplayer: () -> Unit,
    onOpenSlots: () -> Unit,
    onOpenCustomizer: () -> Unit,
) {
    val colors = watermelon
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(colors.surface2)
            .border(1.dp, colors.line, RoundedCornerShape(11.dp))
            .clickable(onClick = onOpenMultiplayer)
            .padding(horizontal = 11.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Icon(Icons.Filled.Cable, contentDescription = null, tint = colors.green, modifier = Modifier.size(16.dp))
            Text(stringResource(R.string.pause_multiplayer), color = colors.text, fontFamily = SpaceGrotesk, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        Text("2P", color = colors.green, fontFamily = WatermelonMono, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
    }

    val ffActive = controller.fastForwardActiveState.value
    val curFf = controller.fastForwardSpeedState.floatValue
    val ffSpeeds = listOf(0.5f, 1.0f, 2.0f, 3.0f, 4.0f, 5.0f, 6.0f, 16.0f)
    val ffMaxLabel = stringResource(R.string.ff_speed_unlimited)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(colors.surface2)
            .border(1.dp, if (ffActive) Color(0xFFEF4444).copy(alpha = 0.7f) else colors.line, RoundedCornerShape(11.dp))
            .padding(horizontal = 9.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(7.dp))
                .clickable { controller.toggleFastForward() }
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Icon(Icons.Filled.FastForward, contentDescription = null, tint = Color(0xFFEF4444), modifier = Modifier.size(15.dp))
                Text(stringResource(R.string.pause_fast_forward), color = colors.text, fontFamily = SpaceGrotesk, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
            Text(
                text = com.stormmega.emulator.ui.emulator.overlay.formatFastForwardSpeedLabel(curFf, ffMaxLabel),
                color = Color(0xFFEF4444),
                fontFamily = WatermelonMono,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        ffSpeeds.chunked(4).forEach { rowSpeeds ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                rowSpeeds.forEach { sp ->
                    val sel = if (sp >= 15.5f) (curFf <= 0f || curFf >= 15.5f) else kotlin.math.abs(curFf - sp) < 0.15f
                    val lbl = com.stormmega.emulator.ui.emulator.overlay.formatFastForwardSpeedLabel(sp, ffMaxLabel)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (sel) Color(0xFFEF4444) else colors.surface)
                            .border(1.dp, if (sel) Color(0xFFEF4444) else colors.line, RoundedCornerShape(7.dp))
                            .clickable {
                                MegaPrefs.updateCoreConfig { it.copy(fastForwardMultiplier = sp) }
                                controller.fastForwardSpeedState.floatValue = sp
                                controller.applyConfigNow()
                            }
                            .padding(horizontal = 5.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(lbl, color = if (sel) Color.White else colors.text2, fontFamily = WatermelonMono, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }
    }

    if (rewindEnabled && !raHardcore) {
        val curRw = controller.rewindSpeedState.floatValue
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(11.dp))
                .background(colors.surface2)
                .border(1.dp, colors.line, RoundedCornerShape(11.dp))
                .padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(
                modifier = Modifier.clip(RoundedCornerShape(7.dp)).clickable { controller.setRewindActive(true) }.padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(Icons.Filled.FastRewind, contentDescription = null, tint = Color(0xFF00E5FF), modifier = Modifier.size(15.dp))
                Text(stringResource(R.string.pause_rewind), color = colors.text, fontFamily = SpaceGrotesk, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
            Spacer(Modifier.weight(1f))
            listOf(0.5f, 1.0f, 2.0f, 3.0f, 4.0f).forEach { sp ->
                val sel = kotlin.math.abs(curRw - sp) < 0.1f
                val lbl = if (sp < 0.75f) "0.5x" else "${sp.roundToInt()}x"
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (sel) Color(0xFF00E5FF) else colors.surface)
                        .border(1.dp, if (sel) Color(0xFF00E5FF) else colors.line, RoundedCornerShape(7.dp))
                        .clickable {
                            MegaPrefs.updateCoreConfig { it.copy(rewindSpeedMultiplier = sp) }
                            controller.rewindSpeedState.floatValue = sp
                            controller.applyConfigNow()
                        }
                        .padding(horizontal = 7.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(lbl, color = if (sel) Color(0xFF05060A) else colors.text2, fontFamily = WatermelonMono, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            modifier = Modifier
                .height(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surface2)
                .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                .clickable(onClick = onOpenSlots)
                .padding(horizontal = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(Icons.Filled.Layers, contentDescription = null, tint = colors.green, modifier = Modifier.size(14.dp))
            Text(stringResource(R.string.pause_quick_slot_fmt, activeQuickSlot), color = colors.green, fontFamily = WatermelonMono, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
        }
        Row(
            modifier = Modifier
                .weight(1f)
                .height(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surface2)
                .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                .clickable { MegaPrefs.setExtendedPauseMenu(!isExtended) }
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.pause_extended_menu),
                color = colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Switch(
                checked = isExtended,
                onCheckedChange = { MegaPrefs.setExtendedPauseMenu(it) },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.green,
                    checkedTrackColor = colors.greenDim,
                    uncheckedThumbColor = colors.text,
                    uncheckedTrackColor = colors.line,
                ),
            )
        }
        Box(
            modifier = Modifier
                .height(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surface2)
                .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                .bouncingClickable(onClick = onOpenCustomizer)
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Tune, contentDescription = stringResource(R.string.pause_customize), tint = colors.green, modifier = Modifier.size(15.dp))
        }
    }
}

@Composable
internal fun PausePortraitFooterBar(
    controller: EmulatorController,
    rewindEnabled: Boolean,
    raHardcore: Boolean,
    isExtended: Boolean,
    onOpenCustomizer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (rewindEnabled && !raHardcore) {
            val rwSpeeds = listOf(0.5f, 1.0f, 2.0f, 3.0f, 4.0f)
            val curRw = controller.rewindSpeedState.floatValue
            val rwLabel = if (curRw < 0.75f) "0.5x" else "${curRw.roundToInt().coerceIn(1, 4)}x"
            Row(
                modifier = Modifier
                    .height(40.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(colors.surface2)
                    .border(1.dp, colors.line, RoundedCornerShape(11.dp))
                    .clickable {
                        val curIdx = rwSpeeds.indexOfFirst { kotlin.math.abs(it - curRw) < 0.1f }.let { if (it >= 0) it else 1 }
                        val nextSp = rwSpeeds[(curIdx + 1) % rwSpeeds.size]
                        MegaPrefs.updateCoreConfig { it.copy(rewindSpeedMultiplier = nextSp) }
                        controller.rewindSpeedState.floatValue = nextSp
                        controller.applyConfigNow()
                    }
                    .padding(horizontal = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(Icons.Filled.FastRewind, contentDescription = null, tint = Color(0xFF00E5FF), modifier = Modifier.size(14.dp))
                Text(rwLabel, color = Color(0xFF00E5FF), fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
        Row(
            modifier = Modifier
                .weight(1f)
                .height(40.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(colors.surface2)
                .border(1.dp, colors.line, RoundedCornerShape(11.dp))
                .clickable { MegaPrefs.setExtendedPauseMenu(!isExtended) }
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f, fill = false)) {
                Icon(Icons.Filled.DashboardCustomize, contentDescription = null, tint = if (isExtended) colors.green else colors.text2, modifier = Modifier.size(15.dp))
                Text(
                    text = stringResource(R.string.pause_extended_menu),
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Switch(
                checked = isExtended,
                onCheckedChange = { MegaPrefs.setExtendedPauseMenu(it) },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.green,
                    checkedTrackColor = colors.greenDim,
                    uncheckedThumbColor = colors.text,
                    uncheckedTrackColor = colors.line,
                ),
            )
        }
        Box(
            modifier = Modifier
                .height(40.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(colors.surface2)
                .border(1.dp, colors.line, RoundedCornerShape(11.dp))
                .bouncingClickable(onClick = onOpenCustomizer)
                .padding(horizontal = 11.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Icon(Icons.Filled.Tune, contentDescription = null, tint = colors.green, modifier = Modifier.size(15.dp))
                Text(stringResource(R.string.pause_customize), color = colors.text, fontFamily = SpaceGrotesk, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
