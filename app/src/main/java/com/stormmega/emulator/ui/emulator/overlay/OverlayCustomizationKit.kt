@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.stormmega.emulator.ui.emulator.overlay

import androidx.annotation.StringRes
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Upload
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormmega.emulator.R
import com.stormmega.emulator.ui.common.stormTvFocusRing
import com.stormmega.emulator.ui.theme.SpaceGrotesk
import com.stormmega.emulator.ui.theme.watermelon
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow

object OverlayCustomizationKit {

    data class ColorSwatch(val hex: String, @StringRes val labelRes: Int, val color: Color)
    data class StyleOption(val key: String, @StringRes val labelRes: Int)
    data class IconChoice(val key: String, @StringRes val labelRes: Int, val icon: ImageVector?)

    val ACCENT_SWATCHES = listOf(
        ColorSwatch("", R.string.overlay_swatch_auto, Color(0xFF00E5FF)),
        ColorSwatch("#00E5FF", R.string.overlay_swatch_cyan, Color(0xFF00E5FF)),
        ColorSwatch("#22C55E", R.string.overlay_swatch_emerald, Color(0xFF22C55E)),
        ColorSwatch("#3B82F6", R.string.overlay_swatch_cobalt, Color(0xFF3B82F6)),
        ColorSwatch("#A855F7", R.string.overlay_swatch_violet, Color(0xFFA855F7)),
        ColorSwatch("#FF2E93", R.string.overlay_swatch_pink, Color(0xFFFF2E93)),
        ColorSwatch("#EF4444", R.string.overlay_swatch_crimson, Color(0xFFEF4444)),
        ColorSwatch("#F59E0B", R.string.overlay_swatch_amber, Color(0xFFF59E0B)),
        ColorSwatch("#FACC15", R.string.overlay_swatch_gold, Color(0xFFFACC15)),
        ColorSwatch("#F8FAFC", R.string.overlay_swatch_pearl, Color(0xFFF8FAFC)),
    )

    val DPAD_STYLES = listOf(
        StyleOption("sculpted", R.string.dpad_style_sculpted),
        StyleOption("classic", R.string.dpad_style_classic),
        StyleOption("disc", R.string.dpad_style_disc),
    )

    val STICK_STYLES = listOf(
        StyleOption("classic", R.string.overlay_stick_classic),
        StyleOption("neon_ring", R.string.overlay_stick_neon_ring),
        StyleOption("cyber_hex", R.string.overlay_stick_cyber_hex),
        StyleOption("arcade_ball", R.string.overlay_stick_arcade_ball),
    )

    val HOTKEY_STYLES = listOf(
        StyleOption("circle", R.string.overlay_hotkey_circle),
        StyleOption("rounded_square", R.string.overlay_hotkey_rounded_square),
        StyleOption("pill", R.string.overlay_hotkey_pill),
    )

    val ICON_CHOICES = listOf(
        IconChoice("", R.string.overlay_swatch_auto, null),
        IconChoice("menu", R.string.qbtn_menu, Icons.Filled.Menu),
        IconChoice("tune", R.string.settings, Icons.Filled.Tune),
        IconChoice("history", R.string.qbtn_rewind, Icons.Filled.History),
        IconChoice("ff", R.string.pause_fast_forward, Icons.Filled.FastForward),
        IconChoice("bolt", R.string.ctrl_turbo_section, Icons.Filled.Bolt),
        IconChoice("flash", R.string.pause_fast_forward, Icons.Filled.FlashOn),
        IconChoice("save", R.string.qbtn_qsave, Icons.Filled.Save),
        IconChoice("bookmark", R.string.pause_slots, Icons.Filled.Bookmark),
        IconChoice("upload", R.string.qbtn_qload, Icons.Filled.Upload),
        IconChoice("camera", R.string.qbtn_screenshot, Icons.Filled.CameraAlt),
        IconChoice("gamepad", R.string.ctrl_gamepad, Icons.Filled.Gamepad),
        IconChoice("play", R.string.pause_resume, Icons.Filled.PlayArrow),
        IconChoice("refresh", R.string.pause_reset, Icons.Filled.Refresh),
        IconChoice("star", R.string.rom_filter_favorites, Icons.Filled.Star),
        IconChoice("heart", R.string.rom_filter_favorites, Icons.Filled.Favorite),
        IconChoice("target", R.string.overlay_right_stick_mapping, Icons.Filled.GpsFixed),
        IconChoice("shield", R.string.pause_ra_hardcore, Icons.Filled.Security),
        IconChoice("close", R.string.close, Icons.Filled.Close),
    )

    fun parseHexColor(hex: String?): Color? {
        if (hex.isNullOrBlank()) return null
        val clean = hex.trim().removePrefix("#")
        val parsed = clean.toLongOrNull(16) ?: return null
        return when (clean.length) {
            6 -> Color((0xFF000000L or parsed).toInt())
            8 -> Color(parsed.toInt())
            else -> null
        }
    }

    fun applyAccentOverride(base: MegaButtonStyle, accentHex: String?): MegaButtonStyle {
        val custom = parseHexColor(accentHex) ?: return base
        return base.copy(
            dpadBorder = lerp(base.dpadBorder, custom, 0.72f),
            btnATop = lerp(base.btnATop, custom, 0.50f),
            btnBTop = lerp(base.btnBTop, custom, 0.42f),
            btnCTop = lerp(base.btnCTop, custom, 0.46f),
            shoulderTop = lerp(base.shoulderTop, custom, 0.48f),
            glow = custom,
        )
    }

    fun resolveDpadStyle(raw: String?): String = when (raw?.lowercase()) {
        "classic", "disc", "sculpted" -> raw.lowercase()
        else -> "sculpted"
    }

    fun resolveHotkeyShape(styleKey: String?): Shape = when (styleKey?.lowercase()) {
        "rounded_square" -> RoundedCornerShape(11.dp)
        "pill" -> RoundedCornerShape(16.dp)
        else -> CircleShape
    }

    fun resolveIconOverride(overrides: Map<String, String>, slotKey: String, defaultIcon: ImageVector): ImageVector {
        val k = overrides[slotKey]?.lowercase() ?: return defaultIcon
        return ICON_CHOICES.firstOrNull { it.key == k }?.icon ?: defaultIcon
    }
}

@Composable
fun AccentColorSwatchRow(
    selectedHex: String,
    onSelectHex: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
        OverlayCustomizationKit.ACCENT_SWATCHES.forEach { sw ->
            val selected = selectedHex.equals(sw.hex, ignoreCase = true)
            val src = remember(sw.hex) { MutableInteractionSource() }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .stormTvFocusRing(src, shape = RoundedCornerShape(10.dp))
                    .clickable(interactionSource = src, indication = null) { onSelectHex(sw.hex) }
                    .padding(horizontal = 4.dp, vertical = 4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(sw.color)
                        .border(
                            width = if (selected) 2.5.dp else 1.dp,
                            color = if (selected) Color.White else colors.line,
                            shape = CircleShape,
                        ),
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = stringResource(sw.labelRes),
                    color = if (selected) colors.green else colors.text2,
                    fontFamily = SpaceGrotesk,
                    fontSize = 10.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                )
            }
        }
    }
}
