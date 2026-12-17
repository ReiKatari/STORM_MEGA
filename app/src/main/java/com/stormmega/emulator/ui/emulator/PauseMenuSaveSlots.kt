package com.stormmega.emulator.ui.emulator

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Upload
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormmega.emulator.R
import com.stormmega.emulator.data.MegaPrefs
import com.stormmega.emulator.ui.common.StormDsDialogScaffold
import com.stormmega.emulator.ui.common.stormTvFocusRing
import com.stormmega.emulator.ui.theme.SpaceGrotesk
import com.stormmega.emulator.ui.theme.WatermelonMono
import com.stormmega.emulator.ui.theme.watermelon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun PauseSaveSlotsDialog(
    slots: List<SaveSlotInfo>,
    activeSlot: Int,
    raHardcoreActive: Boolean,
    onSelectActiveSlot: (Int) -> Unit,
    onSaveSlot: (Int) -> Unit,
    onLoadSlot: (Int) -> Unit,
    onDeleteSlot: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val fmt = remember { SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()) }

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.pause_slots),
        subtitle = if (raHardcoreActive) stringResource(R.string.ra_hardcore_blocked_load_state) else null,
        icon = Icons.Filled.History,
        maxWidth = 680.dp,
        maxHeightFraction = 0.86f,
    ) {
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            items(slots, key = { it.slot }) { info ->
                val isQuick = info.slot == activeSlot
                val shape = RoundedCornerShape(13.dp)
                val rowSrc = remember(info.slot) { MutableInteractionSource() }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(if (isQuick) colors.greenDim else colors.surface2)
                        .border(if (isQuick) 1.5.dp else 1.dp, if (isQuick) colors.green else colors.line, shape)
                        .stormTvFocusRing(rowSrc, shape = shape)
                        .clickable(interactionSource = rowSrc, indication = null) {
                            onSelectActiveSlot(info.slot)
                            MegaPrefs.setActiveQuickSlot(info.slot)
                        }
                        .padding(10.dp),
                ) {
                    SlotThumbnailBox(thumbFile = info.thumbFile, slot = info.slot)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.pause_quick_slot_fmt, info.slot),
                            color = colors.text,
                            fontFamily = SpaceGrotesk,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (info.exists) fmt.format(Date(info.timestampMs)) else stringResource(R.string.empty_slot),
                            color = colors.text2,
                            fontFamily = WatermelonMono,
                            fontSize = 11.5.sp,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SlotActionIcon(
                            icon = Icons.Filled.Save,
                            tint = colors.green,
                            enabled = true,
                            onClick = { onSaveSlot(info.slot) },
                        )
                        SlotActionIcon(
                            icon = Icons.Filled.Upload,
                            tint = Color(0xFF38BDF8),
                            enabled = info.exists && !raHardcoreActive,
                            onClick = { onLoadSlot(info.slot); onDismiss() },
                        )
                        if (info.exists) {
                            SlotActionIcon(
                                icon = Icons.Filled.Delete,
                                tint = colors.red,
                                enabled = true,
                                onClick = { onDeleteSlot(info.slot) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SlotThumbnailBox(thumbFile: File?, slot: Int) {
    val colors = watermelon
    val bmp by produceState<ImageBitmap?>(initialValue = null, key1 = thumbFile?.absolutePath, key2 = thumbFile?.lastModified()) {
        value = if (thumbFile != null && thumbFile.isFile) {
            withContext(Dispatchers.IO) {
                runCatching { BitmapFactory.decodeFile(thumbFile.absolutePath)?.asImageBitmap() }.getOrNull()
            }
        } else {
            null
        }
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(width = 72.dp, height = 52.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF0B0F1A))
            .border(1.dp, colors.line, RoundedCornerShape(8.dp)),
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp as ImageBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        } else {
            Text(
                text = "#$slot",
                color = colors.text2,
                fontFamily = WatermelonMono,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun SlotActionIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = watermelon
    val shape = RoundedCornerShape(10.dp)
    val src = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(36.dp)
            .alpha(if (enabled) 1f else 0.35f)
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.line, shape)
            .stormTvFocusRing(src, shape = shape)
            .clickable(interactionSource = src, indication = null, enabled = enabled, onClick = onClick),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
    }
}
