package com.stormmega.emulator.ui.emulator.skin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Slider
import androidx.compose.material.SliderDefaults
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Upload
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormmega.emulator.R
import com.stormmega.emulator.data.MegaPrefs
import com.stormmega.emulator.model.ConsoleSystem
import com.stormmega.emulator.ui.common.StormDsDialogScaffold
import com.stormmega.emulator.ui.common.StormPlatformDropdown
import com.stormmega.emulator.ui.common.WatermelonSwitch
import com.stormmega.emulator.ui.common.stormTvFocusRing
import com.stormmega.emulator.ui.theme.SpaceGrotesk
import com.stormmega.emulator.ui.theme.WatermelonMono
import com.stormmega.emulator.ui.theme.watermelon
import kotlin.math.roundToInt

/**
 * Interactive 4K Screen Bezels & Side Art picker across all 20 Sega platforms.
 * Supports built-in studio WebP bezels, dimming slider, and custom PNG/WebP import.
 */
@Composable
fun BezelPickerDialog(
    initialSystem: ConsoleSystem = ConsoleSystem.MEGA_DRIVE,
    onDismiss: () -> Unit,
    onImportCustomPng: ((ConsoleSystem) -> Unit)? = null,
) {
    val colors = watermelon
    var activeTab by remember(initialSystem) { mutableStateOf(initialSystem) }
    val profile by MegaPrefs.overlayStateFor(activeTab)
    val activeStyle = SystemBezelStyle.fromKey(profile.bezelStyle)
    val autoOrient by MegaPrefs.autoSkinBezelState
    val onAccent = if (colors.green.luminance() > 0.45f) Color(0xFF0B0F14) else Color.White

    val styles = remember(profile.customBezelPath) {
        SystemBezelStyle.entries.filter { it != SystemBezelStyle.CUSTOM || profile.customBezelPath.isNotBlank() }
    }

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.bezel_picker_title),
        subtitle = stringResource(R.string.bezel_auto_adapt_hint),
        icon = Icons.Filled.Image,
        fullScreen = true,
    ) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 160.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    StormPlatformDropdown(
                        selectedSystem = activeTab,
                        onSelectSystem = { activeTab = it },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    )

                    Spacer(Modifier.height(6.dp))
                    val autoSrc = remember { MutableInteractionSource() }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surface2)
                            .border(1.dp, if (autoOrient) colors.green.copy(alpha = 0.6f) else colors.line, RoundedCornerShape(12.dp))
                            .stormTvFocusRing(autoSrc, shape = RoundedCornerShape(12.dp))
                            .clickable(interactionSource = autoSrc, indication = null) {
                                MegaPrefs.setAutoSkinBezelOrientation(!autoOrient)
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(
                                text = stringResource(R.string.auto_skin_bezel_title),
                                color = colors.text,
                                fontFamily = SpaceGrotesk,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = stringResource(R.string.auto_skin_bezel_sub),
                                color = colors.text2,
                                fontSize = 10.5.sp,
                            )
                        }
                        WatermelonSwitch(
                            checked = autoOrient,
                            onCheckedChange = { MegaPrefs.setAutoSkinBezelOrientation(it) },
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.bezel_dimming_title),
                            color = colors.text,
                            fontFamily = SpaceGrotesk,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "${profile.bezelDimmingPercent}%",
                            color = colors.green,
                            fontFamily = WatermelonMono,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Slider(
                        value = profile.bezelDimmingPercent.toFloat(),
                        onValueChange = { v ->
                            MegaPrefs.updateOverlayProfile(activeTab) { it.copy(bezelDimmingPercent = v.roundToInt().coerceIn(30, 100)) }
                        },
                        valueRange = 30f..100f,
                        colors = SliderDefaults.colors(
                            thumbColor = colors.green,
                            activeTrackColor = colors.green,
                            inactiveTrackColor = colors.line,
                        ),
                    )

                    if (onImportCustomPng != null) {
                        val importSrc = remember { MutableInteractionSource() }
                        val shape = RoundedCornerShape(12.dp)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 2.dp)
                                .clip(shape)
                                .background(colors.surface2)
                                .border(1.dp, colors.line, shape)
                                .stormTvFocusRing(importSrc, shape = shape)
                                .clickable(interactionSource = importSrc, indication = null) {
                                    onImportCustomPng(activeTab)
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Upload,
                                contentDescription = null,
                                tint = colors.green,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.bezel_import_png),
                                    color = colors.text,
                                    fontFamily = SpaceGrotesk,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = stringResource(R.string.bezel_import_png_sub),
                                    color = colors.text2,
                                    fontSize = 11.sp,
                                )
                            }
                        }
                    }
                }
            }

            items(styles, key = { "${activeTab.name}_${it.key}" }) { style ->
                val selected = style == activeStyle
                val cardSrc = remember(style) { MutableInteractionSource() }
                val shape = RoundedCornerShape(14.dp)
                Column(
                    modifier = Modifier
                        .clip(shape)
                        .background(if (selected) colors.greenDim else colors.surface2)
                        .border(
                            width = if (selected) 1.8.dp else 1.dp,
                            color = if (selected) colors.green else colors.line,
                            shape = shape,
                        )
                        .stormTvFocusRing(cardSrc, shape = shape)
                        .clickable(interactionSource = cardSrc, indication = null) {
                            MegaPrefs.updateOverlayProfile(activeTab) { it.copy(bezelStyle = style.key) }
                        }
                        .padding(start = 9.dp, end = 9.dp, top = 8.dp, bottom = 11.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1.75f)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, colors.line.copy(alpha = 0.6f), RoundedCornerShape(10.dp)),
                    ) {
                        BezelMiniPreview(
                            system = activeTab,
                            style = style,
                            customPath = profile.customBezelPath,
                            modifier = Modifier.matchParentSize(),
                        )
                        if (selected) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(colors.green),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = onAccent,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(style.labelRes),
                        color = colors.text,
                        fontFamily = SpaceGrotesk,
                        fontSize = 12.5.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stringResource(style.descRes),
                        color = colors.text2,
                        fontSize = 11.sp,
                        lineHeight = 14.5.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
