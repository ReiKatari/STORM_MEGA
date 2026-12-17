package com.stormmega.emulator.ui.common

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.DropdownMenu
import androidx.compose.material.DropdownMenuItem
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormmega.emulator.R
import com.stormmega.emulator.model.ConsoleSystem
import com.stormmega.emulator.ui.theme.SpaceGrotesk
import com.stormmega.emulator.ui.theme.WatermelonMono
import com.stormmega.emulator.ui.theme.watermelon

data class StormDropdownOption<T>(
    val value: T,
    val label: String,
    @DrawableRes val iconRes: Int? = null,
    val vectorIcon: ImageVector? = null,
    val count: Int? = null,
)

@DrawableRes
fun iconResForConsoleSystem(system: ConsoleSystem?): Int = when (system) {
    null -> R.drawable.ic_plat_all
    ConsoleSystem.GENESIS -> R.drawable.ic_plat_genesis
    ConsoleSystem.MEGA_DRIVE -> R.drawable.ic_plat_mega_drive
    ConsoleSystem.NOMAD -> R.drawable.ic_plat_nomad
    ConsoleSystem.TERADRIVE -> R.drawable.ic_plat_teradrive
    ConsoleSystem.SEGA_CD -> R.drawable.ic_plat_sega_cd
    ConsoleSystem.MEGA_CD -> R.drawable.ic_plat_mega_cd
    ConsoleSystem.SEGA_32X -> R.drawable.ic_plat_sega_32x
    ConsoleSystem.MASTER_SYSTEM -> R.drawable.ic_plat_master_system
    ConsoleSystem.MARK_III -> R.drawable.ic_plat_mark_iii
    ConsoleSystem.GAME_GEAR -> R.drawable.ic_plat_game_gear
    ConsoleSystem.SG_1000 -> R.drawable.ic_plat_sg1000
    ConsoleSystem.SG_1000_II -> R.drawable.ic_plat_sg1000_ii
    ConsoleSystem.SC_3000 -> R.drawable.ic_plat_sc3000
    ConsoleSystem.PICO -> R.drawable.ic_plat_pico
    ConsoleSystem.BEENA -> R.drawable.ic_plat_beena
    ConsoleSystem.SYSTEM_E -> R.drawable.ic_plat_system_e
    ConsoleSystem.SYSTEM_C -> R.drawable.ic_plat_system_c
    ConsoleSystem.SYSTEM_C2 -> R.drawable.ic_plat_system_c2
    ConsoleSystem.MEGA_TECH -> R.drawable.ic_plat_mega_tech
    ConsoleSystem.MEGA_PLAY -> R.drawable.ic_plat_mega_play
}

/**
 * Reusable Dropdown selector displaying bespoke ic_plat_*.png icons (20.dp) to the LEFT
 * of every platform/option name, optional count badge, check mark, and TV focus ring.
 */
@Composable
fun <T> StormIconDropdown(
    selected: T,
    options: List<StormDropdownOption<T>>,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    prefixLabel: String? = null,
    accentColor: Color? = null,
    compact: Boolean = false,
) {
    val colors = watermelon
    val accent = accentColor ?: colors.green
    var expanded by remember { mutableStateOf(false) }
    val activeOpt = remember(selected, options) {
        options.firstOrNull { it.value == selected } ?: options.firstOrNull()
    }
    val src = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(11.dp)

    Box(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = if (compact) 36.dp else 42.dp)
                .clip(shape)
                .background(colors.surface2)
                .border(1.1.dp, if (expanded) accent else colors.line, shape)
                .stormTvFocusRing(src, shape = shape)
                .clickable(interactionSource = src, indication = null) { expanded = true }
                .padding(horizontal = 12.dp, vertical = if (compact) 6.dp else 8.dp),
        ) {
            if (activeOpt?.iconRes != null) {
                Image(
                    painter = painterResource(activeOpt.iconRes),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(20.dp)
                        .clip(RoundedCornerShape(5.dp)),
                )
                Spacer(Modifier.width(9.dp))
            } else if (activeOpt?.vectorIcon != null) {
                Icon(
                    imageVector = activeOpt.vectorIcon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(9.dp))
            }
            if (!prefixLabel.isNullOrBlank()) {
                Text(
                    text = "$prefixLabel: ",
                    color = colors.text3,
                    fontFamily = SpaceGrotesk,
                    fontSize = if (compact) 11.5.sp else 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
            }
            Text(
                text = activeOpt?.label.orEmpty(),
                color = colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = if (compact) 12.sp else 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (activeOpt?.count != null) {
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(accent.copy(alpha = 0.16f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = activeOpt.count.toString(),
                        color = accent,
                        fontFamily = WatermelonMono,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Filled.KeyboardArrowDown,
                contentDescription = null,
                tint = colors.text2,
                modifier = Modifier.size(18.dp),
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier
                .background(colors.surface)
                .heightIn(max = 360.dp),
        ) {
            StormPopupImmersiveEffect()
            options.forEach { opt ->
                val isSel = opt.value == selected
                DropdownMenuItem(
                    onClick = {
                        expanded = false
                        onSelect(opt.value)
                    },
                    modifier = Modifier.background(if (isSel) accent.copy(alpha = 0.14f) else Color.Transparent),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (opt.iconRes != null) {
                            Image(
                                painter = painterResource(opt.iconRes),
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(RoundedCornerShape(5.dp)),
                            )
                        } else if (opt.vectorIcon != null) {
                            Icon(
                                imageVector = opt.vectorIcon,
                                contentDescription = null,
                                tint = if (isSel) accent else colors.text2,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Text(
                            text = opt.label,
                            color = if (isSel) accent else colors.text,
                            fontFamily = SpaceGrotesk,
                            fontSize = 13.sp,
                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (opt.count != null) {
                            Text(
                                text = opt.count.toString(),
                                color = if (isSel) accent else colors.text3,
                                fontFamily = WatermelonMono,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        if (isSel) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StormPlatformDropdown(
    selectedSystem: ConsoleSystem,
    onSelectSystem: (ConsoleSystem) -> Unit,
    modifier: Modifier = Modifier,
    systems: List<ConsoleSystem> = ConsoleSystem.entries,
    prefixLabel: String? = null,
    compact: Boolean = false,
) {
    val options = remember(systems) {
        systems.map { sys ->
            StormDropdownOption(
                value = sys,
                label = sys.label,
                iconRes = iconResForConsoleSystem(sys),
            )
        }
    }
    StormIconDropdown(
        selected = selectedSystem,
        options = options,
        onSelect = onSelectSystem,
        modifier = modifier,
        prefixLabel = prefixLabel,
        compact = compact,
    )
}
