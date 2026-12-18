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
import androidx.compose.material.icons.filled.Palette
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
import androidx.compose.ui.platform.LocalContext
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
 * Interactive 3D Console Shell Skin Picker across all 20 Sega platforms.
 * Uses StormDsDialogScaffold and TV focus rings.
 */
@Composable
fun ConsoleSkinPickerDialog(
    initialSystem: ConsoleSystem = ConsoleSystem.MEGA_DRIVE,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    var activeTab by remember(initialSystem) { mutableStateOf(initialSystem) }

    val skinKey by MegaPrefs.skinStateFor(activeTab)
    val dimmingPct by MegaPrefs.skinDimmingStateFor(activeTab)
    val activeSkin = remember(skinKey, activeTab) { MegaSkinId.fromKey(skinKey, activeTab) }
    val skinsForTab = remember(activeTab) { MegaSkinId.forSystem(activeTab) }
    val autoOrient by MegaPrefs.autoSkinBezelState
    val onAccent = if (colors.green.luminance() > 0.45f) Color(0xFF0B0F14) else Color.White

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.skin_title),
        subtitle = stringResource(R.string.skin_subtitle),
        icon = Icons.Filled.Palette,
        maxWidth = 820.dp,
        maxHeightFraction = 0.88f,
    ) {
        StormPlatformDropdown(
            selectedSystem = activeTab,
            onSelectSystem = { activeTab = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
        )

        // Auto Portrait 3D Skin <-> Landscape Bezel toggle
        val autoSrc = remember { MutableInteractionSource() }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 4.dp)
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

        // Shell brightness slider
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.skin_brightness_fmt, "$dimmingPct%"),
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "$dimmingPct%",
                    color = colors.green,
                    fontFamily = WatermelonMono,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Slider(
                value = dimmingPct.toFloat(),
                onValueChange = { MegaPrefs.setSkinDimming(activeTab, it.roundToInt()) },
                valueRange = 30f..100f,
                colors = SliderDefaults.colors(
                    thumbColor = colors.green,
                    activeTrackColor = colors.green,
                    inactiveTrackColor = colors.line,
                ),
            )
        }

        // Grid of 3D Sega hardware skins
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 148.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            items(skinsForTab, key = { "${activeTab.name}_${it.key}" }) { skin ->
                val selected = skin == activeSkin
                val cardSrc = remember(skin) { MutableInteractionSource() }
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
                            MegaPrefs.setSkinKey(activeTab, skin.key)
                            if (skin != MegaSkinId.NONE) {
                                MegaPrefs.setConsoleSkinEnabled(true)
                            }
                        }
                        .padding(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1.65f)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, colors.line.copy(alpha = 0.6f), RoundedCornerShape(10.dp)),
                    ) {
                        ConsoleSkinMiniPreview(skinId = skin, system = activeTab, modifier = Modifier.matchParentSize())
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
                        text = skin.localizedLabel(context),
                        color = colors.text,
                        fontFamily = SpaceGrotesk,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
