package com.stormmega.emulator.ui.emulator.skin

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlin.math.roundToInt
import androidx.compose.ui.unit.IntSize
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import com.stormmega.emulator.R
import com.stormmega.emulator.model.ConsoleSystem
import com.stormmega.emulator.model.ScreenRectConfig

/**
 * 120 Authentic Sega Hardware Replica & STORM Studio 3D Console Skins across all 12 systems.
 * Rendered in high-precision offscreen Canvas layers with 3D specular shading,
 * translucent PCB internals, speaker grilles, disc bays, and hardware decals.
 */
enum class GbcaSkinId(
    val key: String,
    val system: ConsoleSystem?,
    val defaultLabel: String,
    @StringRes val labelRes: Int = 0,
) {
    NONE("none", null, "Off (No 3D Shell)", R.string.skin_none),

    // 1. Sega Genesis (10 editions)
    GEN_MODEL1_HD("gen_model1_hd", ConsoleSystem.GENESIS, "Genesis Model 1 HD Graphics"),
    GEN_MODEL1_VA6("gen_model1_va6", ConsoleSystem.GENESIS, "Genesis Model 1 Classic"),
    GEN_MODEL2_MK1631("gen_model2_mk1631", ConsoleSystem.GENESIS, "Genesis Model 2"),
    GEN_MODEL3("gen_model3", ConsoleSystem.GENESIS, "Genesis 3 Compact"),
    GEN_XEYE("gen_xeye", ConsoleSystem.GENESIS, "JVC X'Eye Studio"),
    GEN_MAJESCO("gen_majesco", ConsoleSystem.GENESIS, "Genesis Majesco Matte"),
    GEN_CLEAR_SMOKE("gen_clear_smoke", ConsoleSystem.GENESIS, "Genesis Smoke Translucent"),
    GEN_STORM_AURORA("gen_storm_aurora", ConsoleSystem.GENESIS, "STORM Genesis Aurora"),
    GEN_STORM_OBSIDIAN("gen_storm_obsidian", ConsoleSystem.GENESIS, "STORM Genesis Obsidian Gold"),
    GEN_STORM_COBALT("gen_storm_cobalt", ConsoleSystem.GENESIS, "STORM Genesis Cobalt Neon"),

    // 2. Sega Mega Drive (10 editions)
    MD_JP_MODEL1("md_jp_model1", ConsoleSystem.MEGA_DRIVE, "Mega Drive Model 1 JP"),
    MD_EU_PAL("md_eu_pal", ConsoleSystem.MEGA_DRIVE, "Mega Drive Model 1 PAL"),
    MD_MODEL2_JP("md_model2_jp", ConsoleSystem.MEGA_DRIVE, "Mega Drive 2 JP"),
    MD_MODEL2_EU("md_model2_eu", ConsoleSystem.MEGA_DRIVE, "Mega Drive 2 EU"),
    MD_ASIAN_SILVER("md_asian_silver", ConsoleSystem.MEGA_DRIVE, "Mega Drive Asian Ring"),
    MD_SONIC_BLUE("md_sonic_blue", ConsoleSystem.MEGA_DRIVE, "Mega Drive Sonic Cobalt"),
    MD_CLEAR_ICE("md_clear_ice", ConsoleSystem.MEGA_DRIVE, "Mega Drive Clear Ice"),
    MD_STORM_AURORA("md_storm_aurora", ConsoleSystem.MEGA_DRIVE, "STORM Mega Drive Aurora"),
    MD_STORM_CYBER("md_storm_cyber", ConsoleSystem.MEGA_DRIVE, "STORM Mega Drive Cyber"),
    MD_STORM_CRIMSON("md_storm_crimson", ConsoleSystem.MEGA_DRIVE, "STORM Mega Drive Crimson"),

    // 3. Sega CD / Mega-CD (10 editions)
    SCD_MODEL1("scd_model1", ConsoleSystem.SEGA_CD, "Sega CD Model 1 Front-Loader"),
    SCD_MODEL2("scd_model2", ConsoleSystem.SEGA_CD, "Sega CD Model 2 Sidecar"),
    MCD_MODEL1_JP("mcd_model1_jp", ConsoleSystem.MEGA_CD, "Mega-CD Model 1 JP"),
    MCD_MODEL2_PAL("mcd_model2_pal", ConsoleSystem.MEGA_CD, "Mega-CD 2 PAL"),
    SCD_CDX("scd_cdx", ConsoleSystem.SEGA_CD, "Sega CDX / Multi-Mega"),
    SCD_WONDERMEGA_M1("scd_wondermega_m1", ConsoleSystem.SEGA_CD, "WonderMega RG-M1"),
    SCD_WONDERMEGA_M2("scd_wondermega_m2", ConsoleSystem.SEGA_CD, "WonderMega RG-M2"),
    SCD_LASERACTIVE("scd_laseractive", ConsoleSystem.SEGA_CD, "LaserActive PAC-S1"),
    SCD_STORM_AURORA("scd_storm_aurora", ConsoleSystem.SEGA_CD, "STORM Sega CD Aurora"),
    SCD_STORM_TITANIUM("scd_storm_titanium", ConsoleSystem.SEGA_CD, "STORM Sega CD Titanium"),

    // 4. Sega 32X (10 editions)
    S32X_MUSHROOM("s32x_mushroom", ConsoleSystem.SEGA_32X, "Sega 32X Super 32X"),
    S32X_NEPTUNE("s32x_neptune", ConsoleSystem.SEGA_32X, "Sega Neptune Prototype"),
    S32X_GEN1_TOWER("s32x_gen1_tower", ConsoleSystem.SEGA_32X, "Tower of Power M1+CD+32X"),
    S32X_GEN2_TOWER("s32x_gen2_tower", ConsoleSystem.SEGA_32X, "Tower of Power M2+32X"),
    S32X_SUPER_JP("s32x_super_jp", ConsoleSystem.SEGA_32X, "Super 32X Japan"),
    S32X_ARCADE_RED("s32x_arcade_red", ConsoleSystem.SEGA_32X, "Sega 32X Arcade Red"),
    S32X_SMOKE_CLEAR("s32x_smoke_clear", ConsoleSystem.SEGA_32X, "Sega 32X Clear Smoke"),
    S32X_STORM_AURORA("s32x_storm_aurora", ConsoleSystem.SEGA_32X, "STORM 32X Aurora"),
    S32X_STORM_PLASMA("s32x_storm_plasma", ConsoleSystem.SEGA_32X, "STORM 32X Plasma"),
    S32X_STORM_GOLD("s32x_storm_gold", ConsoleSystem.SEGA_32X, "STORM 32X Obsidian Gold"),

    // 5. Sega Master System (10 editions)
    SMS_MODEL1("sms_model1", ConsoleSystem.MASTER_SYSTEM, "Master System Model 1 Grid"),
    SMS_MODEL2_GREY("sms_model2_grey", ConsoleSystem.MASTER_SYSTEM, "Master System II Grey"),
    SMS_MODEL2_WHITE("sms_model2_white", ConsoleSystem.MASTER_SYSTEM, "Master System II TecToy White"),
    SMS_BRASIL_BLUE("sms_brasil_blue", ConsoleSystem.MASTER_SYSTEM, "Master System Super Compact"),
    SMS_GIRL_PINK("sms_girl_pink", ConsoleSystem.MASTER_SYSTEM, "Master System Girl Edition"),
    SMS_POWER_BASE("sms_power_base", ConsoleSystem.MASTER_SYSTEM, "Power Base Converter"),
    SMS_CLEAR_GRAPHITE("sms_clear_graphite", ConsoleSystem.MASTER_SYSTEM, "Master System Clear Graphite"),
    SMS_STORM_AURORA("sms_storm_aurora", ConsoleSystem.MASTER_SYSTEM, "STORM Master System Aurora"),
    SMS_STORM_RED("sms_storm_red", ConsoleSystem.MASTER_SYSTEM, "STORM Master System Redline"),
    SMS_STORM_NEON("sms_storm_neon", ConsoleSystem.MASTER_SYSTEM, "STORM Master System Neon"),

    // 6. Sega Mark III (10 editions)
    MK3_WHITE("mk3_white", ConsoleSystem.MARK_III, "Sega Mark III Ivory White"),
    MK3_FM_UNIT("mk3_fm_unit", ConsoleSystem.MARK_III, "Mark III + FM Sound Unit"),
    MK3_TELECON("mk3_telecon", ConsoleSystem.MARK_III, "Mark III Telecon Pack"),
    MK3_CHARCOAL("mk3_charcoal", ConsoleSystem.MARK_III, "Mark III Charcoal Matte"),
    MK3_GOLD_TRIM("mk3_gold_trim", ConsoleSystem.MARK_III, "Mark III Gold Crest"),
    MK3_CYBER_BLUE("mk3_cyber_blue", ConsoleSystem.MARK_III, "Mark III Electric Blue"),
    MK3_CLEAR_AMBER("mk3_clear_amber", ConsoleSystem.MARK_III, "Mark III Clear Amber"),
    MK3_STORM_AURORA("mk3_storm_aurora", ConsoleSystem.MARK_III, "STORM Mark III Aurora"),
    MK3_STORM_CARBON("mk3_storm_carbon", ConsoleSystem.MARK_III, "STORM Mark III Carbon"),
    MK3_STORM_CRIMSON("mk3_storm_crimson", ConsoleSystem.MARK_III, "STORM Mark III Crimson"),

    // 7. Sega Game Gear (10 editions)
    GG_BLACK("gg_black", ConsoleSystem.GAME_GEAR, "Game Gear Classic Black"),
    GG_BLUE("gg_blue", ConsoleSystem.GAME_GEAR, "Game Gear Sports Blue"),
    GG_RED("gg_red", ConsoleSystem.GAME_GEAR, "Game Gear Crimson Red"),
    GG_YELLOW("gg_yellow", ConsoleSystem.GAME_GEAR, "Game Gear Canary Yellow"),
    GG_WHITE("gg_white", ConsoleSystem.GAME_GEAR, "Game Gear Pearl White"),
    GG_SMOKE("gg_smoke", ConsoleSystem.GAME_GEAR, "Game Gear Smoke Translucent"),
    GG_KIDS("gg_kids", ConsoleSystem.GAME_GEAR, "Kids Gear Pink & Cyan"),
    GG_RAYEARTH("gg_rayearth", ConsoleSystem.GAME_GEAR, "Magic Knight Red Chrome"),
    GG_STORM_AURORA("gg_storm_aurora", ConsoleSystem.GAME_GEAR, "STORM Game Gear Aurora"),
    GG_STORM_OBSIDIAN("gg_storm_obsidian", ConsoleSystem.GAME_GEAR, "STORM Game Gear Obsidian"),

    // 8. Sega SG-1000 / II (10 editions)
    SG1000_I("sg1000_i", ConsoleSystem.SG_1000, "SG-1000 Model I Cream & Maroon"),
    SG1000_II("sg1000_ii", ConsoleSystem.SG_1000_II, "SG-1000 II Black & Red"),
    SG1000_II_WHITE("sg1000_ii_white", ConsoleSystem.SG_1000_II, "SG-1000 II Pearl Ivory"),
    OTHELLO_MULTIVISION("sg1000_multivision", ConsoleSystem.SG_1000, "Othello Multivision FG-1000"),
    OTHELLO_FG2000("sg1000_fg2000", ConsoleSystem.SG_1000, "Othello Multivision FG-2000"),
    SG1000_CARD_CATCHER("sg1000_card", ConsoleSystem.SG_1000, "SG-1000 Card Catcher Steel"),
    SG1000_CLEAR_ONYX("sg1000_clear", ConsoleSystem.SG_1000, "SG-1000 Clear Onyx"),
    SG1000_STORM_AURORA("sg1000_storm_aurora", ConsoleSystem.SG_1000, "STORM SG-1000 Aurora"),
    SG1000_STORM_GOLD("sg1000_storm_gold", ConsoleSystem.SG_1000, "STORM SG-1000 Gold"),
    SG1000_STORM_BLUE("sg1000_storm_blue", ConsoleSystem.SG_1000, "STORM SG-1000 Cobalt"),

    // 9. Sega SC-3000 (10 editions)
    SC3000_BLACK("sc3000_black", ConsoleSystem.SC_3000, "SC-3000 Classic Black"),
    SC3000_RED("sc3000_red", ConsoleSystem.SC_3000, "SC-3000 Cardinal Red"),
    SC3000_WHITE("sc3000_white", ConsoleSystem.SC_3000, "SC-3000 Cream White"),
    SC3000H_BLK("sc3000h_blk", ConsoleSystem.SC_3000, "SC-3000H Mechanical Dark"),
    SC3000H_SLV("sc3000h_slv", ConsoleSystem.SC_3000, "SC-3000H Silver Studio"),
    SF7000_DECK("sc3000_sf7000", ConsoleSystem.SC_3000, "SF-7000 Super Control"),
    SC3000_CLEAR_CARBON("sc3000_clear", ConsoleSystem.SC_3000, "SC-3000 Clear Carbon"),
    SC3000_STORM_AURORA("sc3000_storm_aurora", ConsoleSystem.SC_3000, "STORM SC-3000 Aurora"),
    SC3000_STORM_MATRIX("sc3000_storm_matrix", ConsoleSystem.SC_3000, "STORM SC-3000 Matrix"),
    SC3000_STORM_GOLD("sc3000_storm_gold", ConsoleSystem.SC_3000, "STORM SC-3000 Amber Gold"),

    // 10. Sega Pico / Beena (10 editions)
    PICO_CLASSIC("pico_classic", ConsoleSystem.PICO, "Sega Pico Blue & Yellow"),
    PICO_PINK("pico_pink", ConsoleSystem.PICO, "Sega Pico Pastel Pink"),
    PICO_RED_JP("pico_red_jp", ConsoleSystem.PICO, "Kids Computer Pico Red"),
    PICO_TEAL("pico_teal", ConsoleSystem.PICO, "Sega Pico Sonic Teal"),
    BEENA_WHITE("pico_beena_white", ConsoleSystem.BEENA, "Advanced Pico Beena White"),
    BEENA_BLUE("pico_beena_blue", ConsoleSystem.BEENA, "Advanced Pico Beena Sky Blue"),
    PICO_ANPANMAN("pico_amber", ConsoleSystem.PICO, "Pico Sunny Orange"),
    PICO_STORM_AURORA("pico_storm_aurora", ConsoleSystem.PICO, "STORM Pico Aurora"),
    PICO_STORM_CANDY("pico_storm_candy", ConsoleSystem.PICO, "STORM Pico Bubblegum"),
    PICO_STORM_CYBER("pico_storm_cyber", ConsoleSystem.PICO, "STORM Pico Cyber Mint"),

    // 11. Sega Nomad / TeraDrive (10 editions)
    NOMAD_BLACK("nomad_black", ConsoleSystem.NOMAD, "Sega Nomad Classic Black"),
    NOMAD_SMOKE("nomad_smoke", ConsoleSystem.NOMAD, "Sega Nomad Translucent Smoke"),
    NOMAD_BLUE("nomad_blue", ConsoleSystem.NOMAD, "Sega Nomad Genesis Blue"),
    TERADRIVE_BLK("nomad_teradrive_blk", ConsoleSystem.TERADRIVE, "Sega TeraDrive Charcoal"),
    TERADRIVE_WHT("nomad_teradrive_wht", ConsoleSystem.TERADRIVE, "Sega TeraDrive Ivory"),
    MEGAJET_BLACK("nomad_megajet", ConsoleSystem.NOMAD, "Sega Mega Jet"),
    NOMAD_CLEAR_PURPLE("nomad_clear_purple", ConsoleSystem.NOMAD, "Sega Nomad Clear Violet"),
    NOMAD_STORM_AURORA("nomad_storm_aurora", ConsoleSystem.NOMAD, "STORM Nomad Aurora"),
    NOMAD_STORM_GOLD("nomad_storm_gold", ConsoleSystem.NOMAD, "STORM Nomad Obsidian Gold"),
    NOMAD_STORM_NEON("nomad_storm_neon", ConsoleSystem.NOMAD, "STORM Nomad Neon Pulse"),

    // 12. Sega Arcade (10 editions)
    ARC_MEGATECH("arc_megatech", ConsoleSystem.MEGA_TECH, "Mega-Tech Arcade Cabinet"),
    ARC_MEGAPLAY("arc_megaplay", ConsoleSystem.MEGA_PLAY, "Mega Play Arcade"),
    ARC_SYSTEM_C2("arc_system_c2", ConsoleSystem.SYSTEM_C2, "Sega System C / C2"),
    ARC_SYSTEM_E("arc_system_e", ConsoleSystem.SYSTEM_E, "Sega System E Candy"),
    ARC_ASTRO_CITY("arc_astro_city", ConsoleSystem.SYSTEM_C, "Astro City White & Green"),
    ARC_NEW_ASTRO("arc_new_astro", ConsoleSystem.SYSTEM_C, "New Astro City Pink"),
    ARC_BLAST_CITY("arc_blast_city", ConsoleSystem.MEGA_TECH, "Blast City Cobalt"),
    ARC_STORM_AURORA("arc_storm_aurora", ConsoleSystem.MEGA_TECH, "STORM Arcade Aurora"),
    ARC_STORM_AMBER("arc_storm_amber", ConsoleSystem.MEGA_PLAY, "STORM Arcade Amber CRT"),
    ARC_STORM_CRIMSON("arc_storm_crimson", ConsoleSystem.SYSTEM_C2, "STORM Arcade Crimson");

    fun localizedLabel(context: Context): String {
        if (labelRes != 0) return context.getString(labelRes)
        val resId = context.resources.getIdentifier("skin_$key", "string", context.packageName)
        return if (resId != 0) context.getString(resId) else defaultLabel
    }

    companion object {
        fun fromKey(key: String?): GbcaSkinId =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: NONE

        fun fromKey(key: String?, system: ConsoleSystem): GbcaSkinId {
            if (key.equals(NONE.key, ignoreCase = true)) return NONE
            return entries.firstOrNull { it.key.equals(key, ignoreCase = true) }
                ?: entries.firstOrNull { it.system == system }
                ?: NONE
        }

        fun forSystem(system: ConsoleSystem): List<GbcaSkinId> {
            val direct = entries.filter { it.system == system }
            val linked = entries.filter { it.system != null && it.system != system && (it.system.matchesLinkedGroup(system) || (system.isArcadeSystem && it.system.isArcadeSystem)) }
            return listOf(NONE) + direct + linked
        }
    }
}

private enum class HardwareShellForm {
    GENESIS_M1, GENESIS_M2, MEGA_DRIVE, SEGA_CD, SEGA_32X, MASTER_SYSTEM, MARK_III, GAME_GEAR, SG_1000, SC_3000, PICO, NOMAD, ARCADE, AURORA
}

private data class SkinColors(
    val bodyTop: Color,
    val bodyBottom: Color,
    val bezelOuter: Color,
    val bezelInner: Color,
    val accent: Color,
    val secondaryTrim: Color,
    val brandText: Color,
    val powerLed: Color,
    val form: HardwareShellForm,
    val translucent: Boolean = false,
    val metallic: Boolean = false,
    val title: String = "SEGA MEGA",
    val subtitle: String = "16-BIT HIGH DEFINITION GRAPHICS",
    val darkTheme: Boolean = true,
)

private fun resolvePalette(id: GbcaSkinId): SkinColors = when (id) {
    // 1. Genesis
    GbcaSkinId.GEN_MODEL1_HD -> SkinColors(Color(0xFF1E2026), Color(0xFF0D0E12), Color(0xFFD1D5DB), Color(0xFF090A0D), Color(0xFFE5E7EB), Color(0xFFEF4444), Color(0xFFF8FAFC), Color(0xFFFF2442), HardwareShellForm.GENESIS_M1, title = "SEGA GENESIS", subtitle = "HIGH DEFINITION GRAPHICS")
    GbcaSkinId.GEN_MODEL1_VA6 -> SkinColors(Color(0xFF23252C), Color(0xFF101116), Color(0xFF9CA3AF), Color(0xFF0A0B0E), Color(0xFFCBD5E1), Color(0xFFDC2626), Color(0xFFE2E8F0), Color(0xFFFF2442), HardwareShellForm.GENESIS_M1, title = "SEGA GENESIS", subtitle = "16-BIT CARTRIDGE SYSTEM")
    GbcaSkinId.GEN_MODEL2_MK1631 -> SkinColors(Color(0xFF22242A), Color(0xFF121318), Color(0xFF64748B), Color(0xFF090A0D), Color(0xFFDC2626), Color(0xFFE5E7EB), Color(0xFFF8FAFC), Color(0xFF22C55E), HardwareShellForm.GENESIS_M2, title = "GENESIS", subtitle = "16-BIT MK-1631")
    GbcaSkinId.GEN_MODEL3 -> SkinColors(Color(0xFF2A2D34), Color(0xFF16181E), Color(0xFF94A3B8), Color(0xFF0D0E12), Color(0xFFF59E0B), Color(0xFFCBD5E1), Color(0xFFF1F5F9), Color(0xFF22C55E), HardwareShellForm.GENESIS_M2, title = "GENESIS 3", subtitle = "COMPACT 16-BIT")
    GbcaSkinId.GEN_XEYE -> SkinColors(Color(0xFF1E222B), Color(0xFF0C0E14), Color(0xFF38BDF8), Color(0xFF090C12), Color(0xFF0EA5E9), Color(0xFF64748B), Color(0xFFE0F2FE), Color(0xFF38BDF8), HardwareShellForm.SEGA_CD, title = "JVC X'EYE", subtitle = "MULTIMEDIA CD+G SYSTEM")
    GbcaSkinId.GEN_MAJESCO -> SkinColors(Color(0xFF282A30), Color(0xFF14151A), Color(0xFF9CA3AF), Color(0xFF0B0C10), Color(0xFFEF4444), Color(0xFF6B7280), Color(0xFFF8FAFC), Color(0xFF22C55E), HardwareShellForm.GENESIS_M2, title = "GENESIS", subtitle = "MAJESCO EDITION")
    GbcaSkinId.GEN_CLEAR_SMOKE -> SkinColors(Color(0xFF2C3340), Color(0xFF141821), Color(0xFF94A3B8), Color(0xFF0B0E14), Color(0xFF38BDF8), Color(0xFFCBD5E1), Color(0xFFF1F5F9), Color(0xFF38BDF8), HardwareShellForm.GENESIS_M1, translucent = true, title = "SEGA GENESIS", subtitle = "SMOKE TRANSLUCENT")
    GbcaSkinId.GEN_STORM_AURORA -> SkinColors(Color(0xFF0E1528), Color(0xFF050812), Color(0xFF00E5FF), Color(0xFF070A14), Color(0xFF00E5FF), Color(0xFF7C3AED), Color(0xFFE0F2FE), Color(0xFF00E5FF), HardwareShellForm.AURORA, title = "STORM GENESIS", subtitle = "AURORA STUDIO")
    GbcaSkinId.GEN_STORM_OBSIDIAN -> SkinColors(Color(0xFF1A1714), Color(0xFF0A0907), Color(0xFFF59E0B), Color(0xFF0F0D09), Color(0xFFFBBF24), Color(0xFFD97706), Color(0xFFFEF3C7), Color(0xFFFBBF24), HardwareShellForm.AURORA, metallic = true, title = "STORM GENESIS", subtitle = "OBSIDIAN GOLD")
    GbcaSkinId.GEN_STORM_COBALT -> SkinColors(Color(0xFF0F1B3D), Color(0xFF070D21), Color(0xFF3B82F6), Color(0xFF090F1E), Color(0xFF60A5FA), Color(0xFF22D3EE), Color(0xFFDBEAFE), Color(0xFF60A5FA), HardwareShellForm.AURORA, title = "STORM GENESIS", subtitle = "COBALT NEON")

    // 2. Mega Drive
    GbcaSkinId.MD_JP_MODEL1 -> SkinColors(Color(0xFF1D1F26), Color(0xFF0C0D12), Color(0xFF7C3AED), Color(0xFF090A0F), Color(0xFF3B82F6), Color(0xFFDC2626), Color(0xFFF8FAFC), Color(0xFFFF2442), HardwareShellForm.MEGA_DRIVE, title = "MEGA DRIVE", subtitle = "16-BIT AV INTELLIGENT TERMINAL")
    GbcaSkinId.MD_EU_PAL -> SkinColors(Color(0xFF20222A), Color(0xFF0E1016), Color(0xFFD1D5DB), Color(0xFF090A0E), Color(0xFFE5E7EB), Color(0xFFEF4444), Color(0xFFF8FAFC), Color(0xFFFF2442), HardwareShellForm.MEGA_DRIVE, title = "MEGA DRIVE", subtitle = "PAL 16-BIT SYSTEM")
    GbcaSkinId.MD_MODEL2_JP -> SkinColors(Color(0xFF23252C), Color(0xFF111218), Color(0xFFDC2626), Color(0xFF090A0D), Color(0xFFEF4444), Color(0xFF3B82F6), Color(0xFFF8FAFC), Color(0xFF22C55E), HardwareShellForm.GENESIS_M2, title = "MEGA DRIVE 2", subtitle = "COMPACT 16-BIT")
    GbcaSkinId.MD_MODEL2_EU -> SkinColors(Color(0xFF24262E), Color(0xFF12131A), Color(0xFF9CA3AF), Color(0xFF0A0B0F), Color(0xFFDC2626), Color(0xFFF8FAFC), Color(0xFFF1F5F9), Color(0xFF22C55E), HardwareShellForm.GENESIS_M2, title = "MEGA DRIVE II", subtitle = "EUROPEAN EDITION")
    GbcaSkinId.MD_ASIAN_SILVER -> SkinColors(Color(0xFF2D313B), Color(0xFF171921), Color(0xFFE2E8F0), Color(0xFF0D0F14), Color(0xFFF8FAFC), Color(0xFF60A5FA), Color(0xFFF8FAFC), Color(0xFF38BDF8), HardwareShellForm.MEGA_DRIVE, metallic = true, title = "MEGA DRIVE", subtitle = "ASIAN SILVER RING")
    GbcaSkinId.MD_SONIC_BLUE -> SkinColors(Color(0xFF1D4ED8), Color(0xFF11266E), Color(0xFFFACC15), Color(0xFF0B142E), Color(0xFFFACC15), Color(0xFFEF4444), Color(0xFFFEF9C3), Color(0xFF38BDF8), HardwareShellForm.MEGA_DRIVE, title = "MEGA DRIVE", subtitle = "SONIC COBALT EDITION")
    GbcaSkinId.MD_CLEAR_ICE -> SkinColors(Color(0xFFCBD5E1), Color(0xFF8CA0B8), Color(0xFF334155), Color(0xFF0E131C), Color(0xFF7DD3FC), Color(0xFF1D4ED8), Color(0xFFF8FAFC), Color(0xFF38BDF8), HardwareShellForm.MEGA_DRIVE, translucent = true, darkTheme = false, title = "MEGA DRIVE", subtitle = "CLEAR ICE")
    GbcaSkinId.MD_STORM_AURORA -> SkinColors(Color(0xFF10132A), Color(0xFF050714), Color(0xFFA855F7), Color(0xFF070916), Color(0xFF00E5FF), Color(0xFFA855F7), Color(0xFFE0F2FE), Color(0xFF00E5FF), HardwareShellForm.AURORA, title = "STORM MEGA DRIVE", subtitle = "AURORA PRO")
    GbcaSkinId.MD_STORM_CYBER -> SkinColors(Color(0xFF1B0D2B), Color(0xFF080412), Color(0xFFFF2E93), Color(0xFF0B0616), Color(0xFF00F5D4), Color(0xFFFF2E93), Color(0xFFFCE7F3), Color(0xFF00F5D4), HardwareShellForm.AURORA, title = "STORM MEGA DRIVE", subtitle = "CYBER NEON")
    GbcaSkinId.MD_STORM_CRIMSON -> SkinColors(Color(0xFF2B0E14), Color(0xFF120508), Color(0xFFEF4444), Color(0xFF120709), Color(0xFFFCA5A5), Color(0xFFDC2626), Color(0xFFFEF2F2), Color(0xFFEF4444), HardwareShellForm.AURORA, title = "STORM MEGA DRIVE", subtitle = "CRIMSON DRIVE")

    // 3. Sega CD / Mega-CD
    GbcaSkinId.SCD_MODEL1 -> SkinColors(Color(0xFF1C1E24), Color(0xFF0B0C10), Color(0xFF22C55E), Color(0xFF090A0E), Color(0xFFEF4444), Color(0xFF22C55E), Color(0xFFF8FAFC), Color(0xFF22C55E), HardwareShellForm.SEGA_CD, title = "SEGA CD", subtitle = "MODEL 1 FRONT-LOADER")
    GbcaSkinId.SCD_MODEL2 -> SkinColors(Color(0xFF23252C), Color(0xFF101218), Color(0xFF64748B), Color(0xFF0A0B0F), Color(0xFF38BDF8), Color(0xFFEF4444), Color(0xFFF8FAFC), Color(0xFF22C55E), HardwareShellForm.SEGA_CD, title = "SEGA CD 2", subtitle = "16-BIT CD EXPANSION")
    GbcaSkinId.MCD_MODEL1_JP -> SkinColors(Color(0xFF1D1F28), Color(0xFF0C0E14), Color(0xFF3B82F6), Color(0xFF080A10), Color(0xFF60A5FA), Color(0xFF22C55E), Color(0xFFDBEAFE), Color(0xFF22C55E), HardwareShellForm.SEGA_CD, title = "MEGA-CD", subtitle = "HIGH SPEC CD-ROM")
    GbcaSkinId.MCD_MODEL2_PAL -> SkinColors(Color(0xFF24262E), Color(0xFF111319), Color(0xFFD1D5DB), Color(0xFF0A0B0F), Color(0xFFE5E7EB), Color(0xFFDC2626), Color(0xFFF8FAFC), Color(0xFF22C55E), HardwareShellForm.SEGA_CD, title = "MEGA-CD II", subtitle = "PAL COMPACT CD")
    GbcaSkinId.SCD_CDX -> SkinColors(Color(0xFF252830), Color(0xFF12141A), Color(0xFF9CA3AF), Color(0xFF0B0D12), Color(0xFFF59E0B), Color(0xFFEF4444), Color(0xFFF8FAFC), Color(0xFFFF2442), HardwareShellForm.SEGA_CD, title = "SEGA CDX", subtitle = "PORTABLE CD + CARTRIDGE")
    GbcaSkinId.SCD_WONDERMEGA_M1 -> SkinColors(Color(0xFF1D222D), Color(0xFF0C0F16), Color(0xFF2DD4BF), Color(0xFF090C12), Color(0xFF2DD4BF), Color(0xFFF59E0B), Color(0xFFCCFBF1), Color(0xFF2DD4BF), HardwareShellForm.SEGA_CD, metallic = true, title = "WONDERMEGA", subtitle = "RG-M1 VICTOR AUDIO")
    GbcaSkinId.SCD_WONDERMEGA_M2 -> SkinColors(Color(0xFF252934), Color(0xFF11141C), Color(0xFF60A5FA), Color(0xFF0A0D14), Color(0xFF38BDF8), Color(0xFF818CF8), Color(0xFFE0F2FE), Color(0xFF38BDF8), HardwareShellForm.SEGA_CD, title = "WONDERMEGA M2", subtitle = "MIDI & KARAOKE READY")
    GbcaSkinId.SCD_LASERACTIVE -> SkinColors(Color(0xFF1E2026), Color(0xFF0B0C10), Color(0xFFFACC15), Color(0xFF0A0A0D), Color(0xFFF59E0B), Color(0xFF94A3B8), Color(0xFFFEF08A), Color(0xFF22C55E), HardwareShellForm.SEGA_CD, metallic = true, title = "LASERACTIVE", subtitle = "PIONEER PAC-S10")
    GbcaSkinId.SCD_STORM_AURORA -> SkinColors(Color(0xFF0D172B), Color(0xFF050A14), Color(0xFF00E5FF), Color(0xFF070C17), Color(0xFF00E5FF), Color(0xFF22C55E), Color(0xFFE0F2FE), Color(0xFF00E5FF), HardwareShellForm.AURORA, title = "STORM SEGA CD", subtitle = "AURORA OPTICAL")
    GbcaSkinId.SCD_STORM_TITANIUM -> SkinColors(Color(0xFF374151), Color(0xFF181D26), Color(0xFF93C5FD), Color(0xFF0F131A), Color(0xFFDBEAFE), Color(0xFF38BDF8), Color(0xFFF8FAFC), Color(0xFF38BDF8), HardwareShellForm.SEGA_CD, metallic = true, title = "STORM SEGA CD", subtitle = "TITANIUM DISC")

    // 4. Sega 32X
    GbcaSkinId.S32X_MUSHROOM -> SkinColors(Color(0xFF23252C), Color(0xFF101116), Color(0xFFFACC15), Color(0xFF0A0B0F), Color(0xFFFACC15), Color(0xFFDC2626), Color(0xFFFEF08A), Color(0xFF22C55E), HardwareShellForm.SEGA_32X, title = "SEGA 32X", subtitle = "DUAL HITACHI SH-2 32-BIT")
    GbcaSkinId.S32X_NEPTUNE -> SkinColors(Color(0xFF1F222A), Color(0xFF0E1016), Color(0xFFEF4444), Color(0xFF0A0B0E), Color(0xFFDC2626), Color(0xFF94A3B8), Color(0xFFF8FAFC), Color(0xFF22C55E), HardwareShellForm.SEGA_32X, title = "SEGA NEPTUNE", subtitle = "INTEGRATED 32X PROTOTYPE")
    GbcaSkinId.S32X_GEN1_TOWER -> SkinColors(Color(0xFF1A1C22), Color(0xFF090A0E), Color(0xFFE5E7EB), Color(0xFF08090C), Color(0xFF22C55E), Color(0xFFEF4444), Color(0xFFF8FAFC), Color(0xFF22C55E), HardwareShellForm.SEGA_32X, title = "TOWER OF POWER", subtitle = "MODEL 1 + CD + 32X")
    GbcaSkinId.S32X_GEN2_TOWER -> SkinColors(Color(0xFF24262E), Color(0xFF111218), Color(0xFF9CA3AF), Color(0xFF0A0B0F), Color(0xFFF59E0B), Color(0xFFDC2626), Color(0xFFF8FAFC), Color(0xFF22C55E), HardwareShellForm.SEGA_32X, title = "TOWER OF POWER", subtitle = "MODEL 2 + CD 2 + 32X")
    GbcaSkinId.S32X_SUPER_JP -> SkinColors(Color(0xFF1F2129), Color(0xFF0E1016), Color(0xFF3B82F6), Color(0xFF090B10), Color(0xFF60A5FA), Color(0xFFEF4444), Color(0xFFDBEAFE), Color(0xFFFF2442), HardwareShellForm.SEGA_32X, title = "SUPER 32X", subtitle = "SH-2 BOOSTER JAPAN")
    GbcaSkinId.S32X_ARCADE_RED -> SkinColors(Color(0xFF7F1D1D), Color(0xFF3B0909), Color(0xFFFCA5A5), Color(0xFF180707), Color(0xFFFACC15), Color(0xFFEF4444), Color(0xFFFEF2F2), Color(0xFFFACC15), HardwareShellForm.SEGA_32X, title = "SEGA 32X", subtitle = "ARCADE RED EDITION")
    GbcaSkinId.S32X_SMOKE_CLEAR -> SkinColors(Color(0xFF2D3340), Color(0xFF13161E), Color(0xFFFACC15), Color(0xFF0C0E14), Color(0xFFFDE047), Color(0xFF94A3B8), Color(0xFFFEF9C3), Color(0xFF38BDF8), HardwareShellForm.SEGA_32X, translucent = true, title = "SEGA 32X", subtitle = "CLEAR SMOKE")
    GbcaSkinId.S32X_STORM_AURORA -> SkinColors(Color(0xFF13102B), Color(0xFF060514), Color(0xFFFF2E93), Color(0xFF090714), Color(0xFF00E5FF), Color(0xFFFF2E93), Color(0xFFE0F2FE), Color(0xFF00E5FF), HardwareShellForm.AURORA, title = "STORM 32X", subtitle = "AURORA DUAL-SH2")
    GbcaSkinId.S32X_STORM_PLASMA -> SkinColors(Color(0xFF1C1033), Color(0xFF0A0518), Color(0xFFA855F7), Color(0xFF0B0714), Color(0xFFC084FC), Color(0xFF38BDF8), Color(0xFFF3E8FF), Color(0xFFC084FC), HardwareShellForm.AURORA, title = "STORM 32X", subtitle = "PLASMA VIOLET")
    GbcaSkinId.S32X_STORM_GOLD -> SkinColors(Color(0xFF1F1A12), Color(0xFF0C0A06), Color(0xFFF59E0B), Color(0xFF100D08), Color(0xFFFBBF24), Color(0xFFD97706), Color(0xFFFEF3C7), Color(0xFFFBBF24), HardwareShellForm.AURORA, metallic = true, title = "STORM 32X", subtitle = "OBSIDIAN GOLD")

    // 5. Sega Master System
    GbcaSkinId.SMS_MODEL1 -> SkinColors(Color(0xFF22242A), Color(0xFF101217), Color(0xFFDC2626), Color(0xFF0C0D11), Color(0xFFEF4444), Color(0xFFF8FAFC), Color(0xFFF8FAFC), Color(0xFF22C55E), HardwareShellForm.MASTER_SYSTEM, title = "MASTER SYSTEM", subtitle = "POWER BASE GRAPHIC GRID")
    GbcaSkinId.SMS_MODEL2_GREY -> SkinColors(Color(0xFF343842), Color(0xFF1D2028), Color(0xFFCBD5E1), Color(0xFF101218), Color(0xFF94A3B8), Color(0xFFEF4444), Color(0xFFF8FAFC), Color(0xFF22C55E), HardwareShellForm.MASTER_SYSTEM, title = "MASTER SYSTEM II", subtitle = "COMPACT 8-BIT")
    GbcaSkinId.SMS_MODEL2_WHITE -> SkinColors(Color(0xFFE5E7EB), Color(0xFFB8C0CC), Color(0xFF2563EB), Color(0xFF141B29), Color(0xFF3B82F6), Color(0xFFEF4444), Color(0xFFDBEAFE), Color(0xFF22C55E), HardwareShellForm.MASTER_SYSTEM, darkTheme = false, title = "MASTER SYSTEM II", subtitle = "TECTOY PEARL WHITE")
    GbcaSkinId.SMS_BRASIL_BLUE -> SkinColors(Color(0xFF1D4ED8), Color(0xFF102A7A), Color(0xFF93C5FD), Color(0xFF0B142E), Color(0xFF60A5FA), Color(0xFFEF4444), Color(0xFFEFF6FF), Color(0xFF38BDF8), HardwareShellForm.MASTER_SYSTEM, title = "MASTER SYSTEM", subtitle = "SUPER COMPACT BLUE")
    GbcaSkinId.SMS_GIRL_PINK -> SkinColors(Color(0xFFF472B6), Color(0xFFBE185D), Color(0xFFFBCFE8), Color(0xFF261020), Color(0xFFF472B6), Color(0xFFA855F7), Color(0xFFFDF2F8), Color(0xFF38BDF8), HardwareShellForm.MASTER_SYSTEM, title = "MASTER SYSTEM", subtitle = "GIRL EDITION")
    GbcaSkinId.SMS_POWER_BASE -> SkinColors(Color(0xFF1E2026), Color(0xFF0E1015), Color(0xFF9CA3AF), Color(0xFF0A0B0F), Color(0xFFEF4444), Color(0xFF64748B), Color(0xFFF8FAFC), Color(0xFFFF2442), HardwareShellForm.MASTER_SYSTEM, title = "POWER BASE", subtitle = "FM + SEGA CARD CONVERTER")
    GbcaSkinId.SMS_CLEAR_GRAPHITE -> SkinColors(Color(0xFF374151), Color(0xFF1B2029), Color(0xFFCBD5E1), Color(0xFF0E1117), Color(0xFFEF4444), Color(0xFF94A3B8), Color(0xFFF1F5F9), Color(0xFF22C55E), HardwareShellForm.MASTER_SYSTEM, translucent = true, title = "MASTER SYSTEM", subtitle = "CLEAR GRAPHITE")
    GbcaSkinId.SMS_STORM_AURORA -> SkinColors(Color(0xFF0E1629), Color(0xFF050812), Color(0xFF00E5FF), Color(0xFF070B15), Color(0xFF00E5FF), Color(0xFFEF4444), Color(0xFFE0F2FE), Color(0xFF00E5FF), HardwareShellForm.AURORA, title = "STORM MASTER SYSTEM", subtitle = "AURORA 8-BIT")
    GbcaSkinId.SMS_STORM_RED -> SkinColors(Color(0xFF2D0D12), Color(0xFF140507), Color(0xFFEF4444), Color(0xFF110708), Color(0xFFEF4444), Color(0xFFF8FAFC), Color(0xFFFEF2F2), Color(0xFFEF4444), HardwareShellForm.AURORA, title = "STORM MASTER SYSTEM", subtitle = "REDLINE GRID")
    GbcaSkinId.SMS_STORM_NEON -> SkinColors(Color(0xFF102421), Color(0xFF061110), Color(0xFF2DD4BF), Color(0xFF071211), Color(0xFF2DD4BF), Color(0xFF22C55E), Color(0xFFCCFBF1), Color(0xFF2DD4BF), HardwareShellForm.AURORA, title = "STORM MASTER SYSTEM", subtitle = "NEON MATRIX")

    // 6. Sega Mark III
    GbcaSkinId.MK3_WHITE -> SkinColors(Color(0xFFF1ECE1), Color(0xFFCFC7B6), Color(0xFF1E293B), Color(0xFF14161D), Color(0xFFEF4444), Color(0xFF3B82F6), Color(0xFFF8FAFC), Color(0xFFFF2442), HardwareShellForm.MARK_III, darkTheme = false, title = "SEGA MARK III", subtitle = "MY CARD & CARTRIDGE")
    GbcaSkinId.MK3_FM_UNIT -> SkinColors(Color(0xFFE8E2D4), Color(0xFFC2B9A5), Color(0xFFD97706), Color(0xFF16130E), Color(0xFFF59E0B), Color(0xFFDC2626), Color(0xFFFEF3C7), Color(0xFF22C55E), HardwareShellForm.MARK_III, darkTheme = false, title = "MARK III FM", subtitle = "YM2413 SOUND UNIT")
    GbcaSkinId.MK3_TELECON -> SkinColors(Color(0xFF262A34), Color(0xFF12141B), Color(0xFFEF4444), Color(0xFF0C0D12), Color(0xFFEF4444), Color(0xFFFACC15), Color(0xFFF8FAFC), Color(0xFF22C55E), HardwareShellForm.MARK_III, title = "TELECON PACK", subtitle = "WIRELESS RF EDITION")
    GbcaSkinId.MK3_CHARCOAL -> SkinColors(Color(0xFF2B2D35), Color(0xFF14151B), Color(0xFF94A3B8), Color(0xFF0C0D11), Color(0xFFCBD5E1), Color(0xFFDC2626), Color(0xFFF1F5F9), Color(0xFFFF2442), HardwareShellForm.MARK_III, title = "SEGA MARK III", subtitle = "CHARCOAL MATTE")
    GbcaSkinId.MK3_GOLD_TRIM -> SkinColors(Color(0xFFF3EAD3), Color(0xFFD1C29E), Color(0xFFD4AF37), Color(0xFF19150C), Color(0xFFF59E0B), Color(0xFFB45309), Color(0xFFFEF3C7), Color(0xFF22C55E), HardwareShellForm.MARK_III, metallic = true, darkTheme = false, title = "SEGA MARK III", subtitle = "GOLD CREST")
    GbcaSkinId.MK3_CYBER_BLUE -> SkinColors(Color(0xFF1E3A8A), Color(0xFF0F1D48), Color(0xFF60A5FA), Color(0xFF0B1228), Color(0xFF38BDF8), Color(0xFFFACC15), Color(0xFFDBEAFE), Color(0xFF38BDF8), HardwareShellForm.MARK_III, title = "SEGA MARK III", subtitle = "ELECTRIC BLUE")
    GbcaSkinId.MK3_CLEAR_AMBER -> SkinColors(Color(0xFFF59E0B), Color(0xFF9A5804), Color(0xFF451A03), Color(0xFF171008), Color(0xFFFDE047), Color(0xFFD97706), Color(0xFFFEF3C7), Color(0xFF22C55E), HardwareShellForm.MARK_III, translucent = true, title = "SEGA MARK III", subtitle = "CLEAR AMBER")
    GbcaSkinId.MK3_STORM_AURORA -> SkinColors(Color(0xFF0E172A), Color(0xFF050914), Color(0xFF38BDF8), Color(0xFF080D18), Color(0xFF00E5FF), Color(0xFFF59E0B), Color(0xFFE0F2FE), Color(0xFF00E5FF), HardwareShellForm.AURORA, title = "STORM MARK III", subtitle = "AURORA FM")
    GbcaSkinId.MK3_STORM_CARBON -> SkinColors(Color(0xFF1F222A), Color(0xFF0C0E12), Color(0xFF64748B), Color(0xFF08090C), Color(0xFF38BDF8), Color(0xFF94A3B8), Color(0xFFE2E8F0), Color(0xFF38BDF8), HardwareShellForm.AURORA, title = "STORM MARK III", subtitle = "CARBON EDITION")
    GbcaSkinId.MK3_STORM_CRIMSON -> SkinColors(Color(0xFF330F17), Color(0xFF150509), Color(0xFFF43F5E), Color(0xFF12070A), Color(0xFFFDA4AF), Color(0xFFE11D48), Color(0xFFFFF1F2), Color(0xFFF43F5E), HardwareShellForm.AURORA, title = "STORM MARK III", subtitle = "CRIMSON FM")

    // 7. Sega Game Gear
    GbcaSkinId.GG_BLACK -> SkinColors(Color(0xFF24262E), Color(0xFF111218), Color(0xFF64748B), Color(0xFF0A0B0F), Color(0xFFEF4444), Color(0xFF3B82F6), Color(0xFFF8FAFC), Color(0xFFFF2442), HardwareShellForm.GAME_GEAR, title = "GAME GEAR", subtitle = "COLOR MATRIX PORTABLE")
    GbcaSkinId.GG_BLUE -> SkinColors(Color(0xFF1D4ED8), Color(0xFF102975), Color(0xFF93C5FD), Color(0xFF0B142E), Color(0xFF60A5FA), Color(0xFF22C55E), Color(0xFFEFF6FF), Color(0xFFFF2442), HardwareShellForm.GAME_GEAR, title = "GAME GEAR", subtitle = "SPORTS BLUE")
    GbcaSkinId.GG_RED -> SkinColors(Color(0xFFDC2626), Color(0xFF7F1D1D), Color(0xFFFCA5A5), Color(0xFF180808), Color(0xFFF8FAFC), Color(0xFFEF4444), Color(0xFFFEF2F2), Color(0xFF22C55E), HardwareShellForm.GAME_GEAR, title = "GAME GEAR", subtitle = "CRIMSON LIMITED")
    GbcaSkinId.GG_YELLOW -> SkinColors(Color(0xFFFACC15), Color(0xFFCA8A04), Color(0xFF27272A), Color(0xFF141418), Color(0xFFEF4444), Color(0xFF3B82F6), Color(0xFFFEF9C3), Color(0xFFFF2442), HardwareShellForm.GAME_GEAR, darkTheme = false, title = "GAME GEAR", subtitle = "CANARY YELLOW")
    GbcaSkinId.GG_WHITE -> SkinColors(Color(0xFFF1F5F9), Color(0xFFCBD5E1), Color(0xFF475569), Color(0xFF161A24), Color(0xFF3B82F6), Color(0xFFEF4444), Color(0xFFF8FAFC), Color(0xFFFF2442), HardwareShellForm.GAME_GEAR, darkTheme = false, title = "GAME GEAR", subtitle = "PEARL WHITE")
    GbcaSkinId.GG_SMOKE -> SkinColors(Color(0xFF333B48), Color(0xFF151921), Color(0xFF94A3B8), Color(0xFF0D1016), Color(0xFF38BDF8), Color(0xFFEF4444), Color(0xFFF1F5F9), Color(0xFFFF2442), HardwareShellForm.GAME_GEAR, translucent = true, title = "GAME GEAR", subtitle = "SMOKE TRANSLUCENT")
    GbcaSkinId.GG_KIDS -> SkinColors(Color(0xFFEC4899), Color(0xFF9D174D), Color(0xFF06B6D4), Color(0xFF1E1024), Color(0xFF22D3EE), Color(0xFFFACC15), Color(0xFFFDF2F8), Color(0xFF22D3EE), HardwareShellForm.GAME_GEAR, title = "KIDS GEAR", subtitle = "VIRTUA FIGHTER MINI")
    GbcaSkinId.GG_RAYEARTH -> SkinColors(Color(0xFF991B1B), Color(0xFF450A0A), Color(0xFFFDE047), Color(0xFF1A0909), Color(0xFFFACC15), Color(0xFFEF4444), Color(0xFFFEF08A), Color(0xFFFACC15), HardwareShellForm.GAME_GEAR, metallic = true, title = "GAME GEAR", subtitle = "MAGIC KNIGHT CHROME")
    GbcaSkinId.GG_STORM_AURORA -> SkinColors(Color(0xFF0E1529), Color(0xFF050812), Color(0xFF00E5FF), Color(0xFF070B16), Color(0xFF00E5FF), Color(0xFFA855F7), Color(0xFFE0F2FE), Color(0xFF00E5FF), HardwareShellForm.AURORA, title = "STORM GAME GEAR", subtitle = "AURORA BACKLIT")
    GbcaSkinId.GG_STORM_OBSIDIAN -> SkinColors(Color(0xFF1C1917), Color(0xFF090807), Color(0xFFF59E0B), Color(0xFF100E09), Color(0xFFFBBF24), Color(0xFFEF4444), Color(0xFFFEF3C7), Color(0xFFFBBF24), HardwareShellForm.AURORA, metallic = true, title = "STORM GAME GEAR", subtitle = "OBSIDIAN GOLD")

    // 8. Sega SG-1000 / II
    GbcaSkinId.SG1000_I -> SkinColors(Color(0xFFEAE3D2), Color(0xFFC5B9A0), Color(0xFF7F1D1D), Color(0xFF1C1010), Color(0xFF991B1B), Color(0xFFF59E0B), Color(0xFFFEF2F2), Color(0xFFFF2442), HardwareShellForm.SG_1000, darkTheme = false, title = "SG-1000", subtitle = "SEGA GAME 1000")
    GbcaSkinId.SG1000_II -> SkinColors(Color(0xFF1F2128), Color(0xFF0E0F14), Color(0xFFDC2626), Color(0xFF0A0B0E), Color(0xFFEF4444), Color(0xFFE5E7EB), Color(0xFFF8FAFC), Color(0xFFFF2442), HardwareShellForm.SG_1000, title = "SG-1000 II", subtitle = "PERSONAL COMPUTER GAME")
    GbcaSkinId.SG1000_II_WHITE -> SkinColors(Color(0xFFF2EDE2), Color(0xFFCDC5B3), Color(0xFFDC2626), Color(0xFF1A1616), Color(0xFFEF4444), Color(0xFF334155), Color(0xFFF8FAFC), Color(0xFFFF2442), HardwareShellForm.SG_1000, darkTheme = false, title = "SG-1000 II", subtitle = "PEARL IVORY")
    GbcaSkinId.OTHELLO_MULTIVISION -> SkinColors(Color(0xFF282B32), Color(0xFF12141A), Color(0xFF22C55E), Color(0xFF0B110D), Color(0xFF4ADE80), Color(0xFFEF4444), Color(0xFFDCFCE7), Color(0xFF22C55E), HardwareShellForm.SG_1000, title = "MULTIVISION", subtitle = "TSUKUDA FG-1000")
    GbcaSkinId.OTHELLO_FG2000 -> SkinColors(Color(0xFFE2E8F0), Color(0xFF94A3B8), Color(0xFF1E293B), Color(0xFF11151E), Color(0xFF3B82F6), Color(0xFF22C55E), Color(0xFFF8FAFC), Color(0xFF22C55E), HardwareShellForm.SG_1000, darkTheme = false, title = "MULTIVISION", subtitle = "TSUKUDA FG-2000")
    GbcaSkinId.SG1000_CARD_CATCHER -> SkinColors(Color(0xFF475569), Color(0xFF1E293B), Color(0xFFCBD5E1), Color(0xFF0F172A), Color(0xFF93C5FD), Color(0xFFEF4444), Color(0xFFF8FAFC), Color(0xFF38BDF8), HardwareShellForm.SG_1000, metallic = true, title = "SG-1000 II", subtitle = "CARD CATCHER STEEL")
    GbcaSkinId.SG1000_CLEAR_ONYX -> SkinColors(Color(0xFF27272A), Color(0xFF111114), Color(0xFFEF4444), Color(0xFF0A0A0D), Color(0xFFF87171), Color(0xFF94A3B8), Color(0xFFF4F4F5), Color(0xFFFF2442), HardwareShellForm.SG_1000, translucent = true, title = "SG-1000 II", subtitle = "CLEAR ONYX")
    GbcaSkinId.SG1000_STORM_AURORA -> SkinColors(Color(0xFF0D1628), Color(0xFF050912), Color(0xFF00E5FF), Color(0xFF070B15), Color(0xFF00E5FF), Color(0xFFEF4444), Color(0xFFE0F2FE), Color(0xFF00E5FF), HardwareShellForm.AURORA, title = "STORM SG-1000", subtitle = "AURORA 8-BIT")
    GbcaSkinId.SG1000_STORM_GOLD -> SkinColors(Color(0xFF241D11), Color(0xFF0E0B06), Color(0xFFFACC15), Color(0xFF120E08), Color(0xFFFDE047), Color(0xFFD97706), Color(0xFFFEF9C3), Color(0xFFFACC15), HardwareShellForm.AURORA, metallic = true, title = "STORM SG-1000", subtitle = "GOLD EDITION")
    GbcaSkinId.SG1000_STORM_BLUE -> SkinColors(Color(0xFF112046), Color(0xFF070D21), Color(0xFF38BDF8), Color(0xFF080F1E), Color(0xFF60A5FA), Color(0xFF22D3EE), Color(0xFFE0F2FE), Color(0xFF38BDF8), HardwareShellForm.AURORA, title = "STORM SG-1000", subtitle = "COBALT EDITION")

    // 9. Sega SC-3000
    GbcaSkinId.SC3000_BLACK -> SkinColors(Color(0xFF20222A), Color(0xFF0E1016), Color(0xFF94A3B8), Color(0xFF0A0B0F), Color(0xFFEF4444), Color(0xFF64748B), Color(0xFFF8FAFC), Color(0xFFFF2442), HardwareShellForm.SC_3000, title = "SEGA SC-3000", subtitle = "SEGA COMPUTER BASIC")
    GbcaSkinId.SC3000_RED -> SkinColors(Color(0xFFB91C1C), Color(0xFF690D0D), Color(0xFFFCA5A5), Color(0xFF180808), Color(0xFFF8FAFC), Color(0xFF1F2937), Color(0xFFFEF2F2), Color(0xFF22C55E), HardwareShellForm.SC_3000, title = "SEGA SC-3000", subtitle = "CARDINAL RED")
    GbcaSkinId.SC3000_WHITE -> SkinColors(Color(0xFFEDE8DC), Color(0xFFC8C0AE), Color(0xFF334155), Color(0xFF151821), Color(0xFFEF4444), Color(0xFF475569), Color(0xFFF8FAFC), Color(0xFFFF2442), HardwareShellForm.SC_3000, darkTheme = false, title = "SEGA SC-3000", subtitle = "CREAM WHITE")
    GbcaSkinId.SC3000H_BLK -> SkinColors(Color(0xFF1B1D24), Color(0xFF0A0B10), Color(0xFF60A5FA), Color(0xFF08090D), Color(0xFF38BDF8), Color(0xFF94A3B8), Color(0xFFE0F2FE), Color(0xFF38BDF8), HardwareShellForm.SC_3000, title = "SEGA SC-3000H", subtitle = "HARD-KEY WORKSTATION")
    GbcaSkinId.SC3000H_SLV -> SkinColors(Color(0xFFD1D5DB), Color(0xFF8E96A3), Color(0xFF1F2937), Color(0xFF11151E), Color(0xFF2563EB), Color(0xFF64748B), Color(0xFFF8FAFC), Color(0xFF22C55E), HardwareShellForm.SC_3000, metallic = true, darkTheme = false, title = "SEGA SC-3000H", subtitle = "SILVER STUDIO")
    GbcaSkinId.SF7000_DECK -> SkinColors(Color(0xFF333844), Color(0xFF171A22), Color(0xFF2DD4BF), Color(0xFF0C0E14), Color(0xFF2DD4BF), Color(0xFFF59E0B), Color(0xFFCCFBF1), Color(0xFF22C55E), HardwareShellForm.SC_3000, title = "SF-7000", subtitle = "SUPER CONTROL STATION")
    GbcaSkinId.SC3000_CLEAR_CARBON -> SkinColors(Color(0xFF272A34), Color(0xFF101218), Color(0xFF38BDF8), Color(0xFF0A0C12), Color(0xFF7DD3FC), Color(0xFF94A3B8), Color(0xFFE0F2FE), Color(0xFF38BDF8), HardwareShellForm.SC_3000, translucent = true, title = "SEGA SC-3000", subtitle = "CLEAR CARBON")
    GbcaSkinId.SC3000_STORM_AURORA -> SkinColors(Color(0xFF0E1629), Color(0xFF050914), Color(0xFF00E5FF), Color(0xFF070B15), Color(0xFF00E5FF), Color(0xFFA855F7), Color(0xFFE0F2FE), Color(0xFF00E5FF), HardwareShellForm.AURORA, title = "STORM SC-3000", subtitle = "AURORA WORKSTATION")
    GbcaSkinId.SC3000_STORM_MATRIX -> SkinColors(Color(0xFF0B1F16), Color(0xFF040E09), Color(0xFF22C55E), Color(0xFF050E09), Color(0xFF4ADE80), Color(0xFF10B981), Color(0xFFDCFCE7), Color(0xFF22C55E), HardwareShellForm.AURORA, title = "STORM SC-3000", subtitle = "GREEN MATRIX")
    GbcaSkinId.SC3000_STORM_GOLD -> SkinColors(Color(0xFF211B11), Color(0xFF0D0A06), Color(0xFFF59E0B), Color(0xFF100D08), Color(0xFFFBBF24), Color(0xFFD97706), Color(0xFFFEF3C7), Color(0xFFFBBF24), HardwareShellForm.AURORA, metallic = true, title = "STORM SC-3000", subtitle = "AMBER GOLD")

    // 10. Sega Pico / Beena
    GbcaSkinId.PICO_CLASSIC -> SkinColors(Color(0xFF2563EB), Color(0xFF1740A8), Color(0xFFFACC15), Color(0xFF101B38), Color(0xFFEF4444), Color(0xFFFACC15), Color(0xFFFEF9C3), Color(0xFF22C55E), HardwareShellForm.PICO, title = "SEGA PICO", subtitle = "MAGIC STORYBOOK PEN")
    GbcaSkinId.PICO_PINK -> SkinColors(Color(0xFFF472B6), Color(0xFFDB2777), Color(0xFFFDE047), Color(0xFF261020), Color(0xFFFACC15), Color(0xFF38BDF8), Color(0xFFFDF2F8), Color(0xFF38BDF8), HardwareShellForm.PICO, title = "SEGA PICO", subtitle = "PASTEL PINK")
    GbcaSkinId.PICO_RED_JP -> SkinColors(Color(0xFFDC2626), Color(0xFF991B1B), Color(0xFFFEF08A), Color(0xFF220A0A), Color(0xFFFACC15), Color(0xFF3B82F6), Color(0xFFFEF2F2), Color(0xFF22C55E), HardwareShellForm.PICO, title = "KIDS PICO", subtitle = "JAPAN RED EDITION")
    GbcaSkinId.PICO_TEAL -> SkinColors(Color(0xFF0D9488), Color(0xFF115E59), Color(0xFF99F6E4), Color(0xFF0B2220), Color(0xFFFACC15), Color(0xFF2DD4BF), Color(0xFFCCFBF1), Color(0xFF2DD4BF), HardwareShellForm.PICO, title = "SEGA PICO", subtitle = "SONIC TEAL")
    GbcaSkinId.BEENA_WHITE -> SkinColors(Color(0xFFF8FAFC), Color(0xFFCBD5E1), Color(0xFF38BDF8), Color(0xFF151E2E), Color(0xFF0EA5E9), Color(0xFFF59E0B), Color(0xFFE0F2FE), Color(0xFF22C55E), HardwareShellForm.PICO, darkTheme = false, title = "PICO BEENA", subtitle = "ADVANCED EDUTAINMENT")
    GbcaSkinId.BEENA_BLUE -> SkinColors(Color(0xFF38BDF8), Color(0xFF0284C7), Color(0xFFE0F2FE), Color(0xFF0E1D2F), Color(0xFFFACC15), Color(0xFFF43F5E), Color(0xFFF8FAFC), Color(0xFF22C55E), HardwareShellForm.PICO, title = "PICO BEENA", subtitle = "SKY BLUE")
    GbcaSkinId.PICO_ANPANMAN -> SkinColors(Color(0xFFF97316), Color(0xFFC2410C), Color(0xFFFEF08A), Color(0xFF241208), Color(0xFFEF4444), Color(0xFFFACC15), Color(0xFFFFF7ED), Color(0xFF22C55E), HardwareShellForm.PICO, title = "SEGA PICO", subtitle = "SUNNY ORANGE")
    GbcaSkinId.PICO_STORM_AURORA -> SkinColors(Color(0xFF101933), Color(0xFF070C1A), Color(0xFF00E5FF), Color(0xFF090E1D), Color(0xFF00E5FF), Color(0xFFF472B6), Color(0xFFE0F2FE), Color(0xFF00E5FF), HardwareShellForm.AURORA, title = "STORM PICO", subtitle = "AURORA PEN")
    GbcaSkinId.PICO_STORM_CANDY -> SkinColors(Color(0xFFEC4899), Color(0xFF831843), Color(0xFF2DD4BF), Color(0xFF1D0D1A), Color(0xFF2DD4BF), Color(0xFFFACC15), Color(0xFFFDF2F8), Color(0xFF2DD4BF), HardwareShellForm.PICO, title = "STORM PICO", subtitle = "BUBBLEGUM POP")
    GbcaSkinId.PICO_STORM_CYBER -> SkinColors(Color(0xFF0F2925), Color(0xFF051210), Color(0xFF34D399), Color(0xFF071412), Color(0xFF6EE7B7), Color(0xFF38BDF8), Color(0xFFD1FAE5), Color(0xFF34D399), HardwareShellForm.AURORA, title = "STORM PICO", subtitle = "CYBER MINT")

    // 11. Sega Nomad / TeraDrive
    GbcaSkinId.NOMAD_BLACK -> SkinColors(Color(0xFF22242C), Color(0xFF101116), Color(0xFF64748B), Color(0xFF090A0E), Color(0xFF3B82F6), Color(0xFFEF4444), Color(0xFFF8FAFC), Color(0xFFFF2442), HardwareShellForm.NOMAD, title = "SEGA NOMAD", subtitle = "GENESIS PORTABLE")
    GbcaSkinId.NOMAD_SMOKE -> SkinColors(Color(0xFF323946), Color(0xFF141821), Color(0xFF94A3B8), Color(0xFF0C0F16), Color(0xFF60A5FA), Color(0xFFEF4444), Color(0xFFF1F5F9), Color(0xFFFF2442), HardwareShellForm.NOMAD, translucent = true, title = "SEGA NOMAD", subtitle = "SMOKE TRANSLUCENT")
    GbcaSkinId.NOMAD_BLUE -> SkinColors(Color(0xFF1E40AF), Color(0xFF102263), Color(0xFF93C5FD), Color(0xFF0B132B), Color(0xFF38BDF8), Color(0xFFEF4444), Color(0xFFDBEAFE), Color(0xFF38BDF8), HardwareShellForm.NOMAD, title = "SEGA NOMAD", subtitle = "GENESIS BLUE")
    GbcaSkinId.TERADRIVE_BLK -> SkinColors(Color(0xFF262A33), Color(0xFF12141A), Color(0xFFCBD5E1), Color(0xFF0B0D12), Color(0xFF38BDF8), Color(0xFF22C55E), Color(0xFFF8FAFC), Color(0xFF22C55E), HardwareShellForm.NOMAD, title = "TERADRIVE", subtitle = "SEGA x IBM 286 HYBRID")
    GbcaSkinId.TERADRIVE_WHT -> SkinColors(Color(0xFFECE8DD), Color(0xFFC5BFAE), Color(0xFF334155), Color(0xFF151820), Color(0xFF2563EB), Color(0xFF22C55E), Color(0xFFF8FAFC), Color(0xFF22C55E), HardwareShellForm.NOMAD, darkTheme = false, title = "TERADRIVE", subtitle = "IBM IVORY EDITION")
    GbcaSkinId.MEGAJET_BLACK -> SkinColors(Color(0xFF1B1D24), Color(0xFF0B0C10), Color(0xFF7C3AED), Color(0xFF08090E), Color(0xFFA855F7), Color(0xFFEF4444), Color(0xFFF3E8FF), Color(0xFFFF2442), HardwareShellForm.NOMAD, title = "MEGA JET", subtitle = "AIRLINE HANDHELD TERMINAL")
    GbcaSkinId.NOMAD_CLEAR_PURPLE -> SkinColors(Color(0xFF6D28D9), Color(0xFF31106B), Color(0xFFC4B5FD), Color(0xFF110922), Color(0xFFA78BFA), Color(0xFF38BDF8), Color(0xFFF3E8FF), Color(0xFF38BDF8), HardwareShellForm.NOMAD, translucent = true, title = "SEGA NOMAD", subtitle = "CLEAR VIOLET")
    GbcaSkinId.NOMAD_STORM_AURORA -> SkinColors(Color(0xFF0E1528), Color(0xFF050812), Color(0xFF00E5FF), Color(0xFF070A14), Color(0xFF00E5FF), Color(0xFF22C55E), Color(0xFFE0F2FE), Color(0xFF00E5FF), HardwareShellForm.AURORA, title = "STORM NOMAD", subtitle = "AURORA HANDHELD")
    GbcaSkinId.NOMAD_STORM_GOLD -> SkinColors(Color(0xFF1E1912), Color(0xFF0B0906), Color(0xFFF59E0B), Color(0xFF100D08), Color(0xFFFBBF24), Color(0xFFD97706), Color(0xFFFEF3C7), Color(0xFFFBBF24), HardwareShellForm.AURORA, metallic = true, title = "STORM NOMAD", subtitle = "OBSIDIAN GOLD")
    GbcaSkinId.NOMAD_STORM_NEON -> SkinColors(Color(0xFF180C29), Color(0xFF080412), Color(0xFFFF2E93), Color(0xFF0B0616), Color(0xFF00F5D4), Color(0xFFFF2E93), Color(0xFFFCE7F3), Color(0xFF00F5D4), HardwareShellForm.AURORA, title = "STORM NOMAD", subtitle = "NEON PULSE")

    // 12. Sega Arcade
    GbcaSkinId.ARC_MEGATECH -> SkinColors(Color(0xFF1C2029), Color(0xFF0B0D12), Color(0xFF38BDF8), Color(0xFF07090E), Color(0xFF0EA5E9), Color(0xFFEF4444), Color(0xFFE0F2FE), Color(0xFF38BDF8), HardwareShellForm.ARCADE, title = "MEGA-TECH", subtitle = "DUAL-SCREEN ARCADE SYSTEM")
    GbcaSkinId.ARC_MEGAPLAY -> SkinColors(Color(0xFF1E222B), Color(0xFF0C0E14), Color(0xFFF59E0B), Color(0xFF090A0E), Color(0xFFFBBF24), Color(0xFF3B82F6), Color(0xFFFEF3C7), Color(0xFFFACC15), HardwareShellForm.ARCADE, title = "MEGA PLAY", subtitle = "COIN-OP 16-BIT BOARD")
    GbcaSkinId.ARC_SYSTEM_C2 -> SkinColors(Color(0xFF232732), Color(0xFF10131A), Color(0xFFEF4444), Color(0xFF090B0F), Color(0xFFEF4444), Color(0xFFFACC15), Color(0xFFFEF2F2), Color(0xFF22C55E), HardwareShellForm.ARCADE, title = "SYSTEM C / C2", subtitle = "SEGA ARCADE HARDWARE")
    GbcaSkinId.ARC_SYSTEM_E -> SkinColors(Color(0xFF1F2A38), Color(0xFF0E141E), Color(0xFF22C55E), Color(0xFF090E14), Color(0xFF4ADE80), Color(0xFF38BDF8), Color(0xFFDCFCE7), Color(0xFF22C55E), HardwareShellForm.ARCADE, title = "SYSTEM E", subtitle = "8-BIT DUAL VDP ARCADE")
    GbcaSkinId.ARC_ASTRO_CITY -> SkinColors(Color(0xFFF1F5F9), Color(0xFFCBD5E1), Color(0xFF22C55E), Color(0xFF121820), Color(0xFF16A34A), Color(0xFF22C55E), Color(0xFFDCFCE7), Color(0xFF22C55E), HardwareShellForm.ARCADE, darkTheme = false, title = "ASTRO CITY", subtitle = "SEGA CANDY CABINET")
    GbcaSkinId.ARC_NEW_ASTRO -> SkinColors(Color(0xFFF8FAFC), Color(0xFFD1D5DB), Color(0xFFEC4899), Color(0xFF16141F), Color(0xFFEC4899), Color(0xFF38BDF8), Color(0xFFFDF2F8), Color(0xFF38BDF8), HardwareShellForm.ARCADE, darkTheme = false, title = "NEW ASTRO CITY", subtitle = "STEREO CANDY CAB")
    GbcaSkinId.ARC_BLAST_CITY -> SkinColors(Color(0xFF1E3A8A), Color(0xFF0F1D48), Color(0xFF60A5FA), Color(0xFF0A1126), Color(0xFF38BDF8), Color(0xFFF59E0B), Color(0xFFDBEAFE), Color(0xFF38BDF8), HardwareShellForm.ARCADE, title = "BLAST CITY", subtitle = "JVS TRI-SYNC CABINET")
    GbcaSkinId.ARC_STORM_AURORA -> SkinColors(Color(0xFF0D1426), Color(0xFF050812), Color(0xFF00E5FF), Color(0xFF070A14), Color(0xFF00E5FF), Color(0xFFA855F7), Color(0xFFE0F2FE), Color(0xFF00E5FF), HardwareShellForm.AURORA, title = "STORM ARCADE", subtitle = "AURORA CANDY CAB")
    GbcaSkinId.ARC_STORM_AMBER -> SkinColors(Color(0xFF21180E), Color(0xFF0D0905), Color(0xFFF59E0B), Color(0xFF100C07), Color(0xFFFBBF24), Color(0xFFEA580C), Color(0xFFFEF3C7), Color(0xFFF59E0B), HardwareShellForm.ARCADE, title = "STORM ARCADE", subtitle = "AMBER CRT STUDIO")
    GbcaSkinId.ARC_STORM_CRIMSON -> SkinColors(Color(0xFF2B0E14), Color(0xFF120508), Color(0xFFEF4444), Color(0xFF120709), Color(0xFFF87171), Color(0xFFFACC15), Color(0xFFFEF2F2), Color(0xFFEF4444), HardwareShellForm.ARCADE, title = "STORM ARCADE", subtitle = "CRIMSON CABINET")

    GbcaSkinId.NONE -> SkinColors(
        Color(0xFF0D1429), Color(0xFF050814), Color(0xFF00E5FF), Color(0xFF070B16),
        Color(0xFF00E5FF), Color(0xFF7C3AED), Color(0xFFE0F2FE), Color(0xFF00E5FF),
        HardwareShellForm.AURORA, title = "STORM MEGA", subtitle = "SEGA MULTI-SYSTEM",
    )
}

fun computeGameViewportRect(
    containerW: Int,
    containerH: Int,
    @Suppress("UNUSED_PARAMETER") system: ConsoleSystem,
    skinId: GbcaSkinId,
    aspectMode: Int,
    nativeW: Int,
    nativeH: Int,
    customScreen: ScreenRectConfig? = null,
    safeLeftPx: Float = 0f,
    safeTopPx: Float = 0f,
    safeRightPx: Float = 0f,
    safeBottomPx: Float = 0f,
): Rect {
    val rotated = customScreen != null && (customScreen.rotationDeg == 90 || customScreen.rotationDeg == 270)
    val srcW = (if (rotated) nativeH else nativeW).coerceAtLeast(64).toFloat()
    val srcH = (if (rotated) nativeW else nativeH).coerceAtLeast(64).toFloat()
    val srcAspect = srcW / srcH
    val cw = (containerW.toFloat() - safeLeftPx - safeRightPx).coerceAtLeast(64f)
    val ch = (containerH.toFloat() - safeTopPx - safeBottomPx).coerceAtLeast(64f)
    val originX = safeLeftPx
    val originY = safeTopPx
    val isLandscape = containerW > containerH

    if (customScreen != null && (customScreen.useCustom || customScreen.screenPreset == 4)) {
        val boxW = cw * customScreen.widthFraction.coerceIn(0.20f, 1.0f)
        val boxH = ch * customScreen.heightFraction.coerceIn(0.20f, 1.0f)
        var targetW: Float
        var targetH: Float
        when (customScreen.aspectMode) {
            2, 3 -> {
                targetW = boxW
                targetH = boxH
            }
            1 -> {
                val intScale = minOf((boxW / srcW).toInt(), (boxH / srcH).toInt()).coerceAtLeast(1)
                targetW = srcW * intScale
                targetH = srcH * intScale
            }
            else -> {
                if (boxW / boxH > srcAspect) {
                    targetH = boxH
                    targetW = targetH * srcAspect
                } else {
                    targetW = boxW
                    targetH = targetW / srcAspect
                }
            }
        }
        val cx = cw * customScreen.centerX.coerceIn(0.05f, 0.95f)
        val cy = ch * customScreen.centerY.coerceIn(0.05f, 0.95f)
        val left = originX + (cx - targetW / 2f).coerceIn(0f, (cw - targetW).coerceAtLeast(0f))
        val top = originY + (cy - targetH / 2f).coerceIn(0f, (ch - targetH).coerceAtLeast(0f))
        return Rect(left, top, left + targetW, top + targetH)
    }

    val preset = customScreen?.screenPreset ?: 0
    val effAspect = customScreen?.aspectMode ?: aspectMode

    if (preset == 2 || (skinId == GbcaSkinId.NONE && effAspect == 2)) {
        return Rect(0f, 0f, containerW.toFloat().coerceAtLeast(1f), containerH.toFloat().coerceAtLeast(1f))
    }

    if (preset == 1) {
        val maxFitW = if (isLandscape) containerW.toFloat().coerceAtLeast(64f) else cw * 0.96f
        val maxFitH = if (isLandscape) containerH.toFloat().coerceAtLeast(64f) else ch * 0.44f
        var targetW: Float
        var targetH: Float
        if (maxFitW / maxFitH > srcAspect) {
            targetH = maxFitH
            targetW = targetH * srcAspect
        } else {
            targetW = maxFitW
            targetH = targetW / srcAspect
        }
        if (effAspect == 1) {
            val intScale = minOf((targetW / srcW).toInt(), (targetH / srcH).toInt()).coerceAtLeast(1)
            targetW = srcW * intScale
            targetH = srcH * intScale
        }
        val left = if (isLandscape) (containerW.toFloat() - targetW) / 2f else originX + (cw - targetW) / 2f
        val top = if (isLandscape) (containerH.toFloat() - targetH) / 2f else originY + (ch * 0.105f).coerceAtMost((ch - targetH) / 2f)
        return Rect(left, top, left + targetW, top + targetH)
    }

    if (skinId == GbcaSkinId.NONE) {
        val availW = if (isLandscape) containerW.toFloat().coerceAtLeast(64f) else cw * 0.94f
        val availH = if (isLandscape) containerH.toFloat().coerceAtLeast(64f) else ch * 0.43f
        var targetW: Float
        var targetH: Float
        if (availW / availH > srcAspect) {
            targetH = availH
            targetW = targetH * srcAspect
        } else {
            targetW = availW
            targetH = targetW / srcAspect
        }
        if (effAspect == 1) {
            val intScale = minOf((targetW / srcW).toInt(), (targetH / srcH).toInt()).coerceAtLeast(1)
            targetW = srcW * intScale
            targetH = srcH * intScale
        }
        val left = if (isLandscape) (containerW.toFloat() - targetW) / 2f else originX + (cw - targetW) / 2f
        val top = if (isLandscape) (containerH.toFloat() - targetH) / 2f else originY + (ch * 0.095f).coerceAtLeast(24f)
        return Rect(left, top, left + targetW, top + targetH)
    }

    if (preset == 3) {
        val maxIntW = cw * (if (isLandscape) 0.64f else 0.94f)
        val maxIntH = ch * (if (isLandscape) 0.88f else 0.45f)
        val intScale = minOf((maxIntW / srcW).toInt(), (maxIntH / srcH).toInt()).coerceAtLeast(1)
        val targetW = srcW * intScale
        val targetH = srcH * intScale
        val left = originX + (cw - targetW) / 2f
        val top = originY + if (isLandscape) (ch - targetH) / 2f else (ch * 0.115f).coerceAtLeast(24f)
        return Rect(left, top, left + targetW, top + targetH)
    }

    val availW = cw * (if (isLandscape) 0.58f else 0.78f)
    val availH = ch * (if (isLandscape) 0.74f else 0.41f)
    var targetW: Float
    var targetH: Float
    if (availW / availH > srcAspect) {
        targetH = availH
        targetW = targetH * srcAspect
    } else {
        targetW = availW
        targetH = targetW / srcAspect
    }
    if (effAspect == 1) {
        val intScale = minOf((targetW / srcW).toInt(), (targetH / srcH).toInt()).coerceAtLeast(1)
        targetW = srcW * intScale
        targetH = srcH * intScale
    }
    val left = originX + (cw - targetW) / 2f
    val top = originY + if (isLandscape) (ch - targetH) / 2f else (ch * 0.125f).coerceAtLeast(28f)
    return Rect(left, top, left + targetW, top + targetH)
}

@Composable
fun ConsoleSkinOverlayView(
    skinId: GbcaSkinId,
    screenRect: Rect,
    dimmingPercent: Int = 100,
    modifier: Modifier = Modifier,
) {
    if (skinId == GbcaSkinId.NONE) return
    val palette = remember(skinId) { resolvePalette(skinId) }
    val dimFactor = (dimmingPercent.coerceIn(30, 100) / 100f)
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val wInt = constraints.maxWidth
        val hInt = constraints.maxHeight
        if (wInt <= 1 || hInt <= 1) return@BoxWithConstraints

        var cachedBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
        var renderedW by remember { mutableIntStateOf(0) }
        var renderedH by remember { mutableIntStateOf(0) }

        LaunchedEffect(wInt, hInt, skinId, screenRect, dimmingPercent) {
            if (renderedW != 0 && (renderedW != wInt || renderedH != hInt)) {
                kotlinx.coroutines.delay(45L)
            }
            val built = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                val imageBitmap = ImageBitmap(wInt, hInt, ImageBitmapConfig.Argb8888)
                val offscreenCanvas = ComposeCanvas(imageBitmap)
                val drawScope = CanvasDrawScope()
                drawScope.draw(
                    density = density,
                    layoutDirection = layoutDirection,
                    canvas = offscreenCanvas,
                    size = Size(wInt.toFloat(), hInt.toFloat()),
                ) {
                    val w = size.width
                    val h = size.height
                    val holePath = Path().apply {
                        addRoundRect(RoundRect(rect = screenRect, cornerRadius = CornerRadius(6f, 6f)))
                    }
                    clipPath(holePath, clipOp = ClipOp.Difference) {
                        drawSegaHardwareChassis(w, h, screenRect, palette, dimFactor)
                    }
                    drawRoundRect(
                        color = Color.Black.copy(alpha = 0.85f),
                        topLeft = Offset(screenRect.left - 2.5f, screenRect.top - 2.5f),
                        size = Size(screenRect.width + 5f, screenRect.height + 5f),
                        cornerRadius = CornerRadius(8f, 8f),
                        style = Stroke(width = 3.5f),
                    )
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.14f * dimFactor),
                        topLeft = Offset(screenRect.left - 4f, screenRect.top - 4f),
                        size = Size(screenRect.width + 8f, screenRect.height + 8f),
                        cornerRadius = CornerRadius(10f, 10f),
                        style = Stroke(width = 1.2f),
                    )
                }
                imageBitmap.prepareToDraw()
                imageBitmap
            }
            cachedBitmap = built
            renderedW = wInt
            renderedH = hInt
        }

        val activeBmp = cachedBitmap
        if (activeBmp != null) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val dw = size.width.roundToInt().coerceAtLeast(1)
                val dh = size.height.roundToInt().coerceAtLeast(1)
                if (activeBmp.width == dw && activeBmp.height == dh) {
                    drawImage(activeBmp)
                } else {
                    drawImage(activeBmp, dstSize = IntSize(dw, dh))
                }
            }
        }
    }
}

private fun DrawScope.drawSegaHardwareChassis(
    w: Float,
    h: Float,
    screenRect: Rect,
    p: SkinColors,
    dim: Float,
) {
    val isLandscape = w > h
    val topCol = p.bodyTop.scaleRgb(dim)
    val botCol = p.bodyBottom.scaleRgb(dim)

    drawRect(brush = Brush.verticalGradient(listOf(topCol, botCol)), size = Size(w, h))
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = (if (p.metallic) 0.26f else 0.14f) * dim),
                Color.Transparent,
                Color.Black.copy(alpha = 0.28f),
            ),
            start = Offset(0f, 0f),
            end = Offset(w, h),
        ),
        size = Size(w, h),
    )

    if (p.metallic) {
        val bandCount = 24
        for (i in 0 until bandCount) {
            val y = (h / bandCount) * i
            drawLine(
                color = Color.White.copy(alpha = (if (i % 3 == 0) 0.05f else 0.02f) * dim),
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1.4f,
            )
        }
    }

    if (p.translucent) {
        drawTranslucentPcbInternals(w, h, screenRect, dim)
    }

    val edgeInset = (minOf(w, h) * 0.018f).coerceIn(4f, 12f)
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.28f * dim), Color.Black.copy(alpha = 0.36f))),
        topLeft = Offset(edgeInset, edgeInset),
        size = Size(w - edgeInset * 2f, h - edgeInset * 2f),
        cornerRadius = CornerRadius(24f, 24f),
        style = Stroke(width = 2.4f),
    )

    val padX = (screenRect.width * 0.09f).coerceIn(14f, 42f)
    val padTop = (screenRect.height * 0.105f).coerceIn(14f, 34f)
    val padBot = (screenRect.height * 0.16f).coerceIn(18f, 48f)
    val bezelRect = Rect(
        left = (screenRect.left - padX).coerceAtLeast(6f),
        top = (screenRect.top - padTop).coerceAtLeast(6f),
        right = (screenRect.right + padX).coerceAtMost(w - 6f),
        bottom = (screenRect.bottom + padBot).coerceAtMost(h - 6f),
    )

    when (p.form) {
        HardwareShellForm.GENESIS_M1, HardwareShellForm.MEGA_DRIVE -> drawModel1DiscSculpting(w, h, bezelRect, isLandscape, p, dim)
        HardwareShellForm.GENESIS_M2 -> drawModel2Sculpting(w, h, bezelRect, p, dim)
        HardwareShellForm.SEGA_CD -> drawSegaCdSculpting(w, h, bezelRect, p, dim)
        HardwareShellForm.SEGA_32X -> draw32xMushroomSculpting(w, h, bezelRect, p, dim)
        HardwareShellForm.MASTER_SYSTEM, HardwareShellForm.MARK_III -> drawSmsGridSculpting(w, h, bezelRect, p, dim)
        HardwareShellForm.GAME_GEAR -> drawGameGearSculpting(w, h, bezelRect, isLandscape, p, dim)
        HardwareShellForm.SG_1000, HardwareShellForm.SC_3000 -> drawScComputerSculpting(w, h, bezelRect, p, dim)
        HardwareShellForm.PICO -> drawPicoBookSculpting(w, h, p, dim)
        HardwareShellForm.NOMAD -> drawNomadSculpting(w, h, bezelRect, isLandscape, p, dim)
        HardwareShellForm.ARCADE -> drawArcadeCabinetSculpting(w, h, bezelRect, p, dim)
        HardwareShellForm.AURORA -> drawAuroraPlasmaAccents(w, h, p, dim)
    }

    val lensRadius = when (p.form) {
        HardwareShellForm.GAME_GEAR, HardwareShellForm.NOMAD -> 24f
        HardwareShellForm.PICO -> 20f
        HardwareShellForm.ARCADE -> 12f
        else -> 16f
    }
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.45f),
        topLeft = Offset(bezelRect.left - 2f, bezelRect.top - 1f),
        size = Size(bezelRect.width + 4f, bezelRect.height + 5f),
        cornerRadius = CornerRadius(lensRadius + 2f, lensRadius + 2f),
    )
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(p.bezelInner.scaleRgb(dim * 1.15f), p.bezelInner.scaleRgb(dim * 0.85f)),
            startY = bezelRect.top,
            endY = bezelRect.bottom,
        ),
        topLeft = Offset(bezelRect.left, bezelRect.top),
        size = Size(bezelRect.width, bezelRect.height),
        cornerRadius = CornerRadius(lensRadius, lensRadius),
    )
    val glintPath = Path().apply {
        moveTo(bezelRect.left + lensRadius, bezelRect.top)
        lineTo(bezelRect.left + bezelRect.width * 0.45f, bezelRect.top)
        lineTo(bezelRect.left + bezelRect.width * 0.16f, bezelRect.bottom)
        lineTo(bezelRect.left, bezelRect.bottom - lensRadius)
        close()
    }
    drawPath(glintPath, color = Color.White.copy(alpha = 0.045f * dim))

    drawRoundRect(
        brush = Brush.horizontalGradient(listOf(p.accent.copy(alpha = 0.72f * dim), p.secondaryTrim.copy(alpha = 0.72f * dim))),
        topLeft = Offset(bezelRect.left, bezelRect.top),
        size = Size(bezelRect.width, bezelRect.height),
        cornerRadius = CornerRadius(lensRadius, lensRadius),
        style = Stroke(width = if (p.form == HardwareShellForm.AURORA) 3f else 2.2f),
    )

    drawSegaLensDetails(bezelRect, screenRect, padX, padTop, padBot, p, dim)
}

private fun DrawScope.drawTranslucentPcbInternals(w: Float, h: Float, screenRect: Rect, dim: Float) {
    val traceCol = Color(0xFFD4AF37).copy(alpha = 0.16f * dim)
    val pcbDark = Color(0xFF0A241A).copy(alpha = 0.24f * dim)
    val chipCol = Color(0xFF090B10).copy(alpha = 0.32f * dim)
    val pcbTop = (screenRect.bottom + 20f).coerceAtMost(h * 0.70f)
    drawRoundRect(pcbDark, Offset(w * 0.06f, pcbTop), Size(w * 0.88f, (h - pcbTop - 16f).coerceAtLeast(24f)), CornerRadius(14f, 14f))
    val chipSize = minOf(w, h) * 0.13f
    val chipX = w * 0.44f
    val chipY = (pcbTop + 22f).coerceAtMost(h - chipSize - 22f)
    if (chipY > screenRect.bottom + 10f) {
        drawRoundRect(chipCol, Offset(chipX, chipY), Size(chipSize, chipSize), CornerRadius(4f, 4f))
        val pinStep = chipSize / 6f
        for (i in 1..5) {
            drawLine(traceCol, Offset(chipX - 5f, chipY + i * pinStep), Offset(chipX, chipY + i * pinStep), 1.4f)
            drawLine(traceCol, Offset(chipX + chipSize, chipY + i * pinStep), Offset(chipX + chipSize + 5f, chipY + i * pinStep), 1.4f)
        }
    }
    for (i in 0..5) {
        val y = h * (0.14f + i * 0.13f)
        drawLine(traceCol, Offset(w * 0.04f, y), Offset(w * 0.16f, y), 1.8f)
        drawCircle(traceCol, 2.5f, Offset(w * 0.16f, y))
        drawLine(traceCol, Offset(w * 0.84f, y), Offset(w * 0.96f, y), 1.8f)
        drawCircle(traceCol, 2.5f, Offset(w * 0.84f, y))
    }
}

private fun DrawScope.drawModel1DiscSculpting(w: Float, h: Float, bezelRect: Rect, isLandscape: Boolean, p: SkinColors, dim: Float) {
    val ringR = (minOf(w, h) * 0.24f).coerceIn(40f, 120f)
    val ringCx = if (isLandscape) w * 0.14f else w * 0.5f
    val ringCy = if (isLandscape) h * 0.5f else (bezelRect.bottom + h) * 0.52f
    drawCircle(Color.Black.copy(alpha = 0.26f), ringR, Offset(ringCx, ringCy))
    drawCircle(p.accent.copy(alpha = 0.36f * dim), ringR, Offset(ringCx, ringCy), style = Stroke(3.5f))
    drawCircle(p.secondaryTrim.copy(alpha = 0.45f * dim), ringR * 0.72f, Offset(ringCx, ringCy), style = Stroke(2f))
    for (i in 0..7) {
        val vx = w * 0.14f + i * (w * 0.032f)
        drawLine(Color.Black.copy(alpha = 0.42f), Offset(vx, 8f), Offset(vx, (bezelRect.top - 4f).coerceAtLeast(14f)), 3f)
    }
}

private fun DrawScope.drawModel2Sculpting(w: Float, h: Float, bezelRect: Rect, p: SkinColors, dim: Float) {
    val rad = minOf(w, h) * 0.20f
    drawCircle(Color.Black.copy(alpha = 0.24f), rad, Offset(w * 0.5f, bezelRect.bottom + rad * 0.95f))
    drawCircle(p.accent.copy(alpha = 0.45f * dim), rad, Offset(w * 0.5f, bezelRect.bottom + rad * 0.95f), style = Stroke(2.5f))
    val pillW = 36f
    drawRoundRect(p.secondaryTrim.copy(alpha = 0.75f * dim), Offset(w * 0.24f, h * 0.88f), Size(pillW, 12f), CornerRadius(6f, 6f))
    drawRoundRect(p.accent.copy(alpha = 0.75f * dim), Offset(w * 0.76f - pillW, h * 0.88f), Size(pillW, 12f), CornerRadius(6f, 6f))
}

private fun DrawScope.drawSegaCdSculpting(w: Float, h: Float, bezelRect: Rect, p: SkinColors, dim: Float) {
    val discR = (minOf(w, h) * 0.22f).coerceIn(36f, 110f)
    val cx = w * 0.5f
    val cy = bezelRect.bottom + discR + 18f
    if (cy + discR < h) {
        drawCircle(Color.Black.copy(alpha = 0.30f), discR, Offset(cx, cy))
        drawCircle(p.accent.copy(alpha = 0.50f * dim), discR, Offset(cx, cy), style = Stroke(3f))
        drawCircle(p.secondaryTrim.copy(alpha = 0.45f * dim), discR * 0.28f, Offset(cx, cy), style = Stroke(2f))
    }
    drawLine(p.accent.copy(alpha = 0.65f * dim), Offset(w * 0.08f, bezelRect.top * 0.5f), Offset(w * 0.92f, bezelRect.top * 0.5f), 2.5f)
}

private fun DrawScope.draw32xMushroomSculpting(w: Float, h: Float, bezelRect: Rect, p: SkinColors, dim: Float) {
    drawArc(
        color = p.accent.copy(alpha = 0.40f * dim),
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(w * 0.08f, 6f),
        size = Size(w * 0.84f, bezelRect.top.coerceAtLeast(24f)),
        style = Stroke(width = 3.5f),
    )
    for (i in 0..10) {
        val x = w * 0.12f + i * (w * 0.075f)
        drawLine(Color.Black.copy(alpha = 0.45f), Offset(x, h - 18f), Offset(x, h - 4f), 4f)
    }
}

private fun DrawScope.drawSmsGridSculpting(w: Float, h: Float, bezelRect: Rect, p: SkinColors, dim: Float) {
    val gridCol = Color.White.copy(alpha = (if (p.darkTheme) 0.07f else 0.14f) * dim)
    val step = (minOf(w, h) * 0.08f).coerceIn(22f, 44f)
    var x = step
    while (x < w) {
        drawLine(gridCol, Offset(x, 0f), Offset(x, h), 1f)
        x += step
    }
    var y = step
    while (y < h) {
        drawLine(gridCol, Offset(0f, y), Offset(w, y), 1f)
        y += step
    }
    drawLine(p.accent.copy(alpha = 0.85f * dim), Offset(0f, bezelRect.bottom + 14f), Offset(w, bezelRect.bottom + 14f), 3.5f)
}

private fun DrawScope.drawGameGearSculpting(w: Float, h: Float, bezelRect: Rect, isLandscape: Boolean, p: SkinColors, dim: Float) {
    val gripW = (w * 0.06f).coerceIn(12f, 30f)
    drawRoundRect(Color.Black.copy(alpha = 0.25f), Offset(0f, h * 0.22f), Size(gripW, h * 0.56f), CornerRadius(14f, 14f))
    drawRoundRect(Color.Black.copy(alpha = 0.25f), Offset(w - gripW, h * 0.22f), Size(gripW, h * 0.56f), CornerRadius(14f, 14f))
    val spX = if (isLandscape) (bezelRect.right + w) * 0.5f - 10f else w * 0.82f
    val spY = if (isLandscape) h * 0.24f else h * 0.88f
    for (r in 0..2) {
        for (c in 0..3) {
            drawCircle(Color.Black.copy(alpha = 0.45f), 2.2f, Offset(spX + c * 7f, spY + r * 7f))
        }
    }
}

private fun DrawScope.drawScComputerSculpting(w: Float, h: Float, bezelRect: Rect, p: SkinColors, dim: Float) {
    drawRect(p.accent.copy(alpha = 0.22f * dim), Offset(0f, bezelRect.bottom + 10f), Size(w, 16f))
    for (i in 0..12) {
        val x = w * 0.1f + i * (w * 0.065f)
        drawLine(Color.Black.copy(alpha = 0.38f), Offset(x, 6f), Offset(x, 18f), 2.8f)
    }
}

private fun DrawScope.drawPicoBookSculpting(w: Float, h: Float, p: SkinColors, dim: Float) {
    val railW = (w * 0.04f).coerceIn(10f, 22f)
    drawRect(p.accent.copy(alpha = 0.85f * dim), Offset(0f, 0f), Size(railW, h))
    drawRect(p.secondaryTrim.copy(alpha = 0.85f * dim), Offset(w - railW, 0f), Size(railW, h))
    for (k in 0..3) {
        val cy = h * (0.2f + k * 0.2f)
        drawCircle(p.secondaryTrim.copy(alpha = 0.9f * dim), 6f, Offset(railW * 0.5f, cy))
    }
}

private fun DrawScope.drawNomadSculpting(w: Float, h: Float, bezelRect: Rect, isLandscape: Boolean, p: SkinColors, dim: Float) {
    val spX = if (isLandscape) w * 0.86f else w * 0.80f
    val spY = if (isLandscape) h * 0.20f else h * 0.88f
    for (r in 0..2) {
        for (c in 0..2) {
            drawCircle(Color.Black.copy(alpha = 0.5f), 2.4f, Offset(spX + c * 8f, spY + r * 8f))
        }
    }
    drawLine(p.accent.copy(alpha = 0.72f * dim), Offset(bezelRect.left, bezelRect.bottom + 10f), Offset(bezelRect.right, bezelRect.bottom + 10f), 2.6f)
}

private fun DrawScope.drawArcadeCabinetSculpting(w: Float, h: Float, bezelRect: Rect, p: SkinColors, dim: Float) {
    val railW = (w * 0.032f).coerceIn(8f, 18f)
    drawRect(p.accent.copy(alpha = 0.85f * dim), Offset(0f, 0f), Size(railW, h))
    drawRect(p.accent.copy(alpha = 0.85f * dim), Offset(w - railW, 0f), Size(railW, h))
    drawRoundRect(
        brush = Brush.horizontalGradient(listOf(p.accent.copy(alpha = 0.25f * dim), p.secondaryTrim.copy(alpha = 0.25f * dim))),
        topLeft = Offset(w * 0.14f, 6f),
        size = Size(w * 0.72f, (bezelRect.top - 12f).coerceAtLeast(16f)),
        cornerRadius = CornerRadius(8f, 8f),
    )
}

private fun DrawScope.drawAuroraPlasmaAccents(w: Float, h: Float, p: SkinColors, dim: Float) {
    drawLine(
        brush = Brush.verticalGradient(listOf(Color.Transparent, p.accent.copy(alpha = 0.85f * dim), Color.Transparent)),
        start = Offset(3f, h * 0.08f),
        end = Offset(3f, h * 0.92f),
        strokeWidth = 3.5f,
    )
    drawLine(
        brush = Brush.verticalGradient(listOf(Color.Transparent, p.secondaryTrim.copy(alpha = 0.85f * dim), Color.Transparent)),
        start = Offset(w - 3f, h * 0.08f),
        end = Offset(w - 3f, h * 0.92f),
        strokeWidth = 3.5f,
    )
}

private fun DrawScope.drawSegaLensDetails(
    bezelRect: Rect,
    screenRect: Rect,
    padX: Float,
    padTop: Float,
    padBot: Float,
    p: SkinColors,
    dim: Float,
) {
    if (bezelRect.width > 160f) {
        drawIntoCanvas { canvas ->
            val txtP = Paint().apply {
                isAntiAlias = true
                color = p.brandText.copy(alpha = 0.85f * dim).toArgb()
                textAlign = Paint.Align.CENTER
                textSize = (padTop * 0.34f).coerceIn(7f, 11.5f)
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                letterSpacing = 0.08f
            }
            canvas.nativeCanvas.drawText(p.subtitle, bezelRect.center.x, bezelRect.top + padTop * 0.62f, txtP)
        }
    }

    val ledCenter = Offset(bezelRect.left + padX * 0.45f, screenRect.top + screenRect.height * 0.28f)
    drawCircle(p.powerLed.copy(alpha = 0.35f), 9f, ledCenter)
    drawCircle(p.powerLed, 4f, ledCenter)
    drawCircle(Color.White.copy(alpha = 0.65f), 1.4f, Offset(ledCenter.x - 1f, ledCenter.y - 1f))

    if (p.form == HardwareShellForm.SEGA_CD) {
        val accessLed = Offset(ledCenter.x, ledCenter.y + 18f)
        drawCircle(Color(0xFFEF4444).copy(alpha = 0.28f), 7f, accessLed)
        drawCircle(Color(0xFFEF4444).copy(alpha = 0.88f * dim), 3.2f, accessLed)
    }

    drawIntoCanvas { canvas ->
        val fontSize = (padBot * 0.40f).coerceIn(10f, 20f)
        val baseY = screenRect.bottom + padBot * 0.68f
        val paint = Paint().apply {
            isAntiAlias = true
            color = p.brandText.copy(alpha = 0.92f * dim).toArgb()
            textAlign = Paint.Align.CENTER
            textSize = fontSize
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD_ITALIC)
            letterSpacing = 0.08f
        }
        canvas.nativeCanvas.drawText(p.title, bezelRect.center.x, baseY, paint)
    }
}

private fun Color.scaleRgb(factor: Float): Color {
    val f = factor.coerceIn(0f, 1.5f)
    return Color(
        red = (red * f).coerceIn(0f, 1f),
        green = (green * f).coerceIn(0f, 1f),
        blue = (blue * f).coerceIn(0f, 1f),
        alpha = alpha,
    )
}
