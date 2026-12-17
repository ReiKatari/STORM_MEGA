package com.stormmega.emulator.ui.emulator.skin

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import com.stormmega.emulator.R
import com.stormmega.emulator.data.MegaConfigDefaults
import com.stormmega.emulator.model.ConsoleSystem

/**
 * 120 Authentic Sega Hardware Replica & STORM Studio 3D Console Skins across all 20 Sega platforms.
 * Zero painted text or logo decals: pure precision-shaded 3D console hardware geometry.
 */
enum class MegaSkinId(
    val key: String,
    val system: ConsoleSystem?,
    val defaultLabel: String,
    @StringRes val labelRes: Int = 0,
) {
    NONE("none", null, "Off (No 3D Shell)", R.string.skin_none),

    // 1. Sega Genesis (10 editions)
    GEN_MODEL1_HD("genesis_blue_ring", ConsoleSystem.GENESIS, "Genesis Model 1 HD Graphics"),
    GEN_MODEL1_VA6("gen_model1_va6", ConsoleSystem.GENESIS, "Genesis Model 1 Classic"),
    GEN_MODEL2_MK1631("gen_model2_mk1631", ConsoleSystem.GENESIS, "Genesis Model 2"),
    GEN_MODEL3("gen_model3", ConsoleSystem.GENESIS, "Genesis 3 Compact"),
    GEN_XEYE("gen_xeye", ConsoleSystem.GENESIS, "JVC X'Eye Studio"),
    GEN_MAJESCO("gen_majesco", ConsoleSystem.GENESIS, "Genesis Majesco Matte"),
    GEN_CLEAR_SMOKE("gen_clear_smoke", ConsoleSystem.GENESIS, "Genesis Smoke Translucent"),
    GEN_STORM_AURORA("gen_storm_aurora", ConsoleSystem.GENESIS, "STORM GENESIS AURORA"),
    GEN_STORM_OBSIDIAN("gen_storm_obsidian", ConsoleSystem.GENESIS, "STORM GENESIS OBSIDIAN GOLD"),
    GEN_STORM_COBALT("gen_storm_cobalt", ConsoleSystem.GENESIS, "STORM GENESIS COBALT NEON"),

    // 2. Sega Mega Drive (10 editions)
    MD_JP_MODEL1("mega_drive_model1", ConsoleSystem.MEGA_DRIVE, "Mega Drive Model 1 JP"),
    MD_EU_PAL("md_eu_pal", ConsoleSystem.MEGA_DRIVE, "Mega Drive Model 1 PAL"),
    MD_MODEL2_JP("md_model2_jp", ConsoleSystem.MEGA_DRIVE, "Mega Drive 2 JP"),
    MD_MODEL2_EU("md_model2_eu", ConsoleSystem.MEGA_DRIVE, "Mega Drive 2 EU"),
    MD_ASIAN_SILVER("md_asian_silver", ConsoleSystem.MEGA_DRIVE, "Mega Drive Asian Ring"),
    MD_SONIC_BLUE("md_sonic_blue", ConsoleSystem.MEGA_DRIVE, "Mega Drive Sonic Cobalt"),
    MD_CLEAR_ICE("md_clear_ice", ConsoleSystem.MEGA_DRIVE, "Mega Drive Clear Ice"),
    MD_STORM_AURORA("md_storm_aurora", ConsoleSystem.MEGA_DRIVE, "STORM MEGA DRIVE AURORA"),
    MD_STORM_CYBER("md_storm_cyber", ConsoleSystem.MEGA_DRIVE, "STORM MEGA DRIVE CYBER"),
    MD_STORM_CRIMSON("md_storm_crimson", ConsoleSystem.MEGA_DRIVE, "STORM MEGA DRIVE CRIMSON"),

    // 3. Sega CD / Mega-CD (10 editions)
    SCD_MODEL1("sega_cd_model1", ConsoleSystem.SEGA_CD, "Sega CD Model 1 Front-Loader"),
    SCD_MODEL2("mega_cd_model2", ConsoleSystem.MEGA_CD, "Sega Mega-CD Model 2 Sidecar"),
    MCD_MODEL1_JP("mcd_model1_jp", ConsoleSystem.MEGA_CD, "Mega-CD Model 1 JP"),
    MCD_MODEL2_PAL("mcd_model2_pal", ConsoleSystem.MEGA_CD, "Mega-CD 2 PAL"),
    SCD_CDX("scd_cdx", ConsoleSystem.SEGA_CD, "Sega CDX / Multi-Mega"),
    SCD_WONDERMEGA_M1("scd_wondermega_m1", ConsoleSystem.SEGA_CD, "WonderMega RG-M1"),
    SCD_WONDERMEGA_M2("scd_wondermega_m2", ConsoleSystem.SEGA_CD, "WonderMega RG-M2"),
    SCD_LASERACTIVE("scd_laseractive", ConsoleSystem.SEGA_CD, "LaserActive PAC-S1"),
    SCD_STORM_AURORA("scd_storm_aurora", ConsoleSystem.SEGA_CD, "STORM SEGA CD AURORA"),
    SCD_STORM_TITANIUM("scd_storm_titanium", ConsoleSystem.MEGA_CD, "STORM MEGA-CD TITANIUM"),

    // 4. Sega 32X (10 editions)
    S32X_MUSHROOM("sega_32x_mushroom", ConsoleSystem.SEGA_32X, "Sega 32X Super 32X"),
    S32X_NEPTUNE("s32x_neptune", ConsoleSystem.SEGA_32X, "Sega Neptune Prototype"),
    S32X_GEN1_TOWER("s32x_gen1_tower", ConsoleSystem.SEGA_32X, "Tower of Power M1+CD+32X"),
    S32X_GEN2_TOWER("s32x_gen2_tower", ConsoleSystem.SEGA_32X, "Tower of Power M2+32X"),
    S32X_SUPER_JP("s32x_super_jp", ConsoleSystem.SEGA_32X, "Super 32X Japan"),
    S32X_ARCADE_RED("s32x_arcade_red", ConsoleSystem.SEGA_32X, "Sega 32X Arcade Red"),
    S32X_SMOKE_CLEAR("s32x_smoke_clear", ConsoleSystem.SEGA_32X, "Sega 32X Clear Smoke"),
    S32X_STORM_AURORA("s32x_storm_aurora", ConsoleSystem.SEGA_32X, "STORM 32X AURORA"),
    S32X_STORM_PLASMA("s32x_storm_plasma", ConsoleSystem.SEGA_32X, "STORM 32X PLASMA"),
    S32X_STORM_GOLD("s32x_storm_gold", ConsoleSystem.SEGA_32X, "STORM 32X OBSIDIAN GOLD"),

    // 5. Sega Master System (10 editions)
    SMS_MODEL1("master_system_model1", ConsoleSystem.MASTER_SYSTEM, "Master System Model 1 Grid"),
    SMS_MODEL2_GREY("sms_model2_grey", ConsoleSystem.MASTER_SYSTEM, "Master System II Grey"),
    SMS_MODEL2_WHITE("sms_model2_white", ConsoleSystem.MASTER_SYSTEM, "Master System II Pearl White"),
    SMS_BRASIL_BLUE("sms_brasil_blue", ConsoleSystem.MASTER_SYSTEM, "Master System Super Compact"),
    SMS_GIRL_PINK("sms_girl_pink", ConsoleSystem.MASTER_SYSTEM, "Master System Rose Edition"),
    SMS_POWER_BASE("sms_power_base", ConsoleSystem.MASTER_SYSTEM, "Power Base Converter"),
    SMS_CLEAR_GRAPHITE("sms_clear_graphite", ConsoleSystem.MASTER_SYSTEM, "Master System Clear Graphite"),
    SMS_STORM_AURORA("sms_storm_aurora", ConsoleSystem.MASTER_SYSTEM, "STORM MASTER SYSTEM AURORA"),
    SMS_STORM_RED("sms_storm_red", ConsoleSystem.MASTER_SYSTEM, "STORM MASTER SYSTEM REDLINE"),
    SMS_STORM_NEON("sms_storm_neon", ConsoleSystem.MASTER_SYSTEM, "STORM MASTER SYSTEM NEON"),

    // 6. Sega Mark III (10 editions)
    MK3_WHITE("mark_iii_white", ConsoleSystem.MARK_III, "Sega Mark III Ivory White"),
    MK3_FM_UNIT("mk3_fm_unit", ConsoleSystem.MARK_III, "Mark III + FM Sound Unit"),
    MK3_TELECON("mk3_telecon", ConsoleSystem.MARK_III, "Mark III Telecon Pack"),
    MK3_CHARCOAL("mk3_charcoal", ConsoleSystem.MARK_III, "Mark III Charcoal Matte"),
    MK3_GOLD_TRIM("mk3_gold_trim", ConsoleSystem.MARK_III, "Mark III Gold Crest"),
    MK3_CYBER_BLUE("mk3_cyber_blue", ConsoleSystem.MARK_III, "Mark III Electric Blue"),
    MK3_CLEAR_AMBER("mk3_clear_amber", ConsoleSystem.MARK_III, "Mark III Clear Amber"),
    MK3_STORM_AURORA("mk3_storm_aurora", ConsoleSystem.MARK_III, "STORM MARK III AURORA"),
    MK3_STORM_CARBON("mk3_storm_carbon", ConsoleSystem.MARK_III, "STORM MARK III CARBON"),
    MK3_STORM_CRIMSON("mk3_storm_crimson", ConsoleSystem.MARK_III, "STORM MARK III CRIMSON"),

    // 7. Sega Game Gear (10 editions)
    GG_SMOKE("game_gear_smoke", ConsoleSystem.GAME_GEAR, "Game Gear Classic Smoke"),
    GG_BLUE("gg_blue", ConsoleSystem.GAME_GEAR, "Game Gear Sports Blue"),
    GG_RED("gg_red", ConsoleSystem.GAME_GEAR, "Game Gear Crimson Red"),
    GG_YELLOW("gg_yellow", ConsoleSystem.GAME_GEAR, "Game Gear Canary Yellow"),
    GG_WHITE("gg_white", ConsoleSystem.GAME_GEAR, "Game Gear Pearl White"),
    GG_BLACK("gg_black", ConsoleSystem.GAME_GEAR, "Game Gear Jet Black"),
    GG_KIDS("gg_kids", ConsoleSystem.GAME_GEAR, "Kids Gear Pink & Cyan"),
    GG_RAYEARTH("gg_rayearth", ConsoleSystem.GAME_GEAR, "Magic Knight Red Chrome"),
    GG_STORM_AURORA("gg_storm_aurora", ConsoleSystem.GAME_GEAR, "STORM GAME GEAR AURORA"),
    GG_STORM_OBSIDIAN("gg_storm_obsidian", ConsoleSystem.GAME_GEAR, "STORM GAME GEAR OBSIDIAN"),

    // 8. Sega SG-1000 / II (10 editions)
    SG1000_I("sg1000_i", ConsoleSystem.SG_1000, "SG-1000 Model I Cream & Maroon"),
    SG1000_II("sg1000_ii", ConsoleSystem.SG_1000_II, "SG-1000 II Black & Red"),
    SG1000_II_WHITE("sg1000_ii_white", ConsoleSystem.SG_1000_II, "SG-1000 II Pearl Ivory"),
    OTHELLO_MULTIVISION("sg1000_multivision", ConsoleSystem.SG_1000, "Othello Multivision FG-1000"),
    OTHELLO_FG2000("sg1000_fg2000", ConsoleSystem.SG_1000, "Othello Multivision FG-2000"),
    SG1000_CARD_CATCHER("sg1000_card", ConsoleSystem.SG_1000, "SG-1000 Card Catcher Steel"),
    SG1000_CLEAR_ONYX("sg1000_clear", ConsoleSystem.SG_1000_II, "SG-1000 Clear Onyx"),
    SG1000_STORM_AURORA("sg1000_storm_aurora", ConsoleSystem.SG_1000, "STORM SG-1000 AURORA"),
    SG1000_STORM_GOLD("sg1000_storm_gold", ConsoleSystem.SG_1000_II, "STORM SG-1000 GOLD"),
    SG1000_STORM_BLUE("sg1000_storm_blue", ConsoleSystem.SG_1000, "STORM SG-1000 COBALT"),

    // 9. Sega SC-3000 (10 editions)
    SC3000_BLACK("sc3000_black", ConsoleSystem.SC_3000, "SC-3000 Classic Black"),
    SC3000_RED("sc3000_red", ConsoleSystem.SC_3000, "SC-3000 Cardinal Red"),
    SC3000_WHITE("sc3000_white", ConsoleSystem.SC_3000, "SC-3000 Cream White"),
    SC3000H_BLK("sc3000h_blk", ConsoleSystem.SC_3000, "SC-3000H Mechanical Dark"),
    SC3000H_SLV("sc3000h_slv", ConsoleSystem.SC_3000, "SC-3000H Silver Studio"),
    SF7000_DECK("sc3000_sf7000", ConsoleSystem.SC_3000, "SF-7000 Super Control"),
    SC3000_CLEAR_CARBON("sc3000_clear", ConsoleSystem.SC_3000, "SC-3000 Clear Carbon"),
    SC3000_STORM_AURORA("sc3000_storm_aurora", ConsoleSystem.SC_3000, "STORM SC-3000 AURORA"),
    SC3000_STORM_MATRIX("sc3000_storm_matrix", ConsoleSystem.SC_3000, "STORM SC-3000 MATRIX"),
    SC3000_STORM_GOLD("sc3000_storm_gold", ConsoleSystem.SC_3000, "STORM SC-3000 AMBER GOLD"),

    // 10. Sega Pico / Beena (10 editions)
    PICO_CLASSIC("pico_classic", ConsoleSystem.PICO, "Sega Pico Blue & Yellow"),
    PICO_PINK("pico_pink", ConsoleSystem.PICO, "Sega Pico Pastel Pink"),
    PICO_RED_JP("pico_red_jp", ConsoleSystem.PICO, "Kids Computer Pico Red"),
    PICO_TEAL("pico_teal", ConsoleSystem.PICO, "Sega Pico Sonic Teal"),
    BEENA_PASTEL("beena_pastel", ConsoleSystem.BEENA, "Advanced Pico Beena Pastel"),
    BEENA_BLUE("pico_beena_blue", ConsoleSystem.BEENA, "Advanced Pico Beena Sky Blue"),
    PICO_ORANGE("pico_amber", ConsoleSystem.PICO, "Pico Sunny Orange"),
    PICO_STORM_AURORA("pico_storm_aurora", ConsoleSystem.PICO, "STORM PICO AURORA"),
    PICO_STORM_CANDY("pico_storm_candy", ConsoleSystem.BEENA, "STORM PICO BUBBLEGUM"),
    PICO_STORM_CYBER("pico_storm_cyber", ConsoleSystem.PICO, "STORM PICO CYBER MINT"),

    // 11. Sega Nomad / TeraDrive (10 editions)
    NOMAD_BLACK("nomad_black", ConsoleSystem.NOMAD, "Sega Nomad Classic Black"),
    NOMAD_SMOKE("nomad_smoke", ConsoleSystem.NOMAD, "Sega Nomad Translucent Smoke"),
    NOMAD_BLUE("nomad_blue", ConsoleSystem.NOMAD, "Sega Nomad Genesis Blue"),
    TERADRIVE_IBM("teradrive_ibm", ConsoleSystem.TERADRIVE, "Sega TeraDrive Charcoal"),
    TERADRIVE_WHT("nomad_teradrive_wht", ConsoleSystem.TERADRIVE, "Sega TeraDrive Ivory"),
    MEGAJET_BLACK("nomad_megajet", ConsoleSystem.NOMAD, "Sega Mega Jet"),
    NOMAD_CLEAR_PURPLE("nomad_clear_purple", ConsoleSystem.NOMAD, "Sega Nomad Clear Violet"),
    NOMAD_STORM_AURORA("nomad_storm_aurora", ConsoleSystem.NOMAD, "STORM NOMAD AURORA"),
    NOMAD_STORM_GOLD("nomad_storm_gold", ConsoleSystem.NOMAD, "STORM NOMAD OBSIDIAN GOLD"),
    NOMAD_STORM_NEON("nomad_storm_neon", ConsoleSystem.TERADRIVE, "STORM TERADRIVE NEON"),

    // 12. Sega Arcade (10 editions)
    ARC_MEGATECH("mega_tech_arcade", ConsoleSystem.MEGA_TECH, "Mega-Tech Arcade Cabinet"),
    ARC_MEGAPLAY("arc_megaplay", ConsoleSystem.MEGA_PLAY, "Mega Play Arcade"),
    ARC_SYSTEM_C2("arc_system_c2", ConsoleSystem.SYSTEM_C2, "Sega System C2 Cabinet"),
    ARC_SYSTEM_E("arc_system_e", ConsoleSystem.SYSTEM_E, "Sega System E Candy"),
    ARC_ASTRO_CITY("arc_astro_city", ConsoleSystem.SYSTEM_C, "Astro City White & Green"),
    ARC_NEW_ASTRO("arc_new_astro", ConsoleSystem.SYSTEM_C, "New Astro City Pink"),
    ARC_BLAST_CITY("arc_blast_city", ConsoleSystem.MEGA_TECH, "Blast City Cobalt"),
    ARC_STORM_AURORA("arc_storm_aurora", ConsoleSystem.MEGA_TECH, "STORM ARCADE AURORA"),
    ARC_STORM_AMBER("arc_storm_amber", ConsoleSystem.MEGA_PLAY, "STORM ARCADE AMBER CRT"),
    ARC_STORM_CRIMSON("arc_storm_crimson", ConsoleSystem.SYSTEM_C2, "STORM ARCADE CRIMSON");

    fun localizedLabel(context: Context): String {
        if (labelRes != 0) return context.getString(labelRes)
        val resId = context.resources.getIdentifier("skin_$key", "string", context.packageName)
        return if (resId != 0) context.getString(resId) else defaultLabel
    }

    companion object {
        fun fromKey(key: String?): MegaSkinId {
            if (key.isNullOrBlank() || key.equals(NONE.key, ignoreCase = true)) return NONE
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) }?.let { return it }
            val migrated = MegaConfigDefaults.migrateLegacySkinKey(key, ConsoleSystem.MEGA_DRIVE)
            return entries.firstOrNull { it.key.equals(migrated, ignoreCase = true) } ?: NONE
        }

        fun fromKey(key: String?, system: ConsoleSystem): MegaSkinId {
            if (key.equals(NONE.key, ignoreCase = true)) return NONE
            if (!key.isNullOrBlank()) {
                entries.firstOrNull { it.key.equals(key, ignoreCase = true) }?.let { return it }
                val migrated = MegaConfigDefaults.migrateLegacySkinKey(key, system)
                entries.firstOrNull { it.key.equals(migrated, ignoreCase = true) }?.let { return it }
            }
            return entries.firstOrNull { it.system == system } ?: NONE
        }

        fun forSystem(system: ConsoleSystem): List<MegaSkinId> {
            val direct = entries.filter { it.system == system }
            val related = entries.filter { item ->
                val s = item.system ?: return@filter false
                if (s == system) return@filter false
                s.matchesLinkedGroup(system) ||
                    (system.isArcadeSystem && s.isArcadeSystem) ||
                    (system.isPicoFamily && s.isPicoFamily) ||
                    ((system == ConsoleSystem.SG_1000 || system == ConsoleSystem.SG_1000_II) &&
                        (s == ConsoleSystem.SG_1000 || s == ConsoleSystem.SG_1000_II))
            }
            val base = (direct + related).distinct()
            val padded = if (base.size >= 10) {
                base
            } else {
                val extra = entries.filter { it != NONE && it !in base }.take(10 - base.size)
                base + extra
            }
            return listOf(NONE) + padded
        }
    }
}

internal enum class HardwareShellForm {
    GENESIS_M1, GENESIS_M2, MEGA_DRIVE, SEGA_CD, SEGA_32X, MASTER_SYSTEM, MARK_III,
    GAME_GEAR, SG_1000, SC_3000, PICO, NOMAD, ARCADE, AURORA
}

internal data class MegaSkinPalette(
    val bodyTop: Color,
    val bodyBottom: Color,
    val bezelOuter: Color,
    val bezelInner: Color,
    val accent: Color,
    val secondaryTrim: Color,
    val powerLed: Color,
    val form: HardwareShellForm,
    val translucent: Boolean = false,
    val metallic: Boolean = false,
    val darkTheme: Boolean = true,
)

internal fun resolveMegaSkinPalette(id: MegaSkinId): MegaSkinPalette = when (id) {
    // 1. Genesis
    MegaSkinId.GEN_MODEL1_HD -> MegaSkinPalette(Color(0xFF1E2026), Color(0xFF0D0E12), Color(0xFFD1D5DB), Color(0xFF090A0D), Color(0xFF3B82F6), Color(0xFFEF4444), Color(0xFFFF2442), HardwareShellForm.GENESIS_M1)
    MegaSkinId.GEN_MODEL1_VA6 -> MegaSkinPalette(Color(0xFF23252C), Color(0xFF101116), Color(0xFF9CA3AF), Color(0xFF0A0B0E), Color(0xFFCBD5E1), Color(0xFFDC2626), Color(0xFFFF2442), HardwareShellForm.GENESIS_M1)
    MegaSkinId.GEN_MODEL2_MK1631 -> MegaSkinPalette(Color(0xFF22242A), Color(0xFF121318), Color(0xFF64748B), Color(0xFF090A0D), Color(0xFFDC2626), Color(0xFFE5E7EB), Color(0xFF22C55E), HardwareShellForm.GENESIS_M2)
    MegaSkinId.GEN_MODEL3 -> MegaSkinPalette(Color(0xFF2A2D34), Color(0xFF16181E), Color(0xFF94A3B8), Color(0xFF0D0E12), Color(0xFFF59E0B), Color(0xFFCBD5E1), Color(0xFF22C55E), HardwareShellForm.GENESIS_M2)
    MegaSkinId.GEN_XEYE -> MegaSkinPalette(Color(0xFF1E222B), Color(0xFF0C0E14), Color(0xFF38BDF8), Color(0xFF090C12), Color(0xFF0EA5E9), Color(0xFF64748B), Color(0xFF38BDF8), HardwareShellForm.SEGA_CD)
    MegaSkinId.GEN_MAJESCO -> MegaSkinPalette(Color(0xFF282A30), Color(0xFF14151A), Color(0xFF9CA3AF), Color(0xFF0B0C10), Color(0xFFEF4444), Color(0xFF6B7280), Color(0xFF22C55E), HardwareShellForm.GENESIS_M2)
    MegaSkinId.GEN_CLEAR_SMOKE -> MegaSkinPalette(Color(0xFF2C3340), Color(0xFF141821), Color(0xFF94A3B8), Color(0xFF0B0E14), Color(0xFF38BDF8), Color(0xFFCBD5E1), Color(0xFF38BDF8), HardwareShellForm.GENESIS_M1, translucent = true)
    MegaSkinId.GEN_STORM_AURORA -> MegaSkinPalette(Color(0xFF0E1528), Color(0xFF050812), Color(0xFF00E5FF), Color(0xFF070A14), Color(0xFF00E5FF), Color(0xFF7C3AED), Color(0xFF00E5FF), HardwareShellForm.AURORA)
    MegaSkinId.GEN_STORM_OBSIDIAN -> MegaSkinPalette(Color(0xFF1A1714), Color(0xFF0A0907), Color(0xFFF59E0B), Color(0xFF0F0D09), Color(0xFFFBBF24), Color(0xFFD97706), Color(0xFFFBBF24), HardwareShellForm.AURORA, metallic = true)
    MegaSkinId.GEN_STORM_COBALT -> MegaSkinPalette(Color(0xFF0F1B3D), Color(0xFF070D21), Color(0xFF3B82F6), Color(0xFF090F1E), Color(0xFF60A5FA), Color(0xFF22D3EE), Color(0xFF60A5FA), HardwareShellForm.AURORA)

    // 2. Mega Drive
    MegaSkinId.MD_JP_MODEL1 -> MegaSkinPalette(Color(0xFF1D1F26), Color(0xFF0C0D12), Color(0xFF7C3AED), Color(0xFF090A0F), Color(0xFF3B82F6), Color(0xFFDC2626), Color(0xFFFF2442), HardwareShellForm.MEGA_DRIVE)
    MegaSkinId.MD_EU_PAL -> MegaSkinPalette(Color(0xFF20222A), Color(0xFF0E1016), Color(0xFFD1D5DB), Color(0xFF090A0E), Color(0xFFE5E7EB), Color(0xFFEF4444), Color(0xFFFF2442), HardwareShellForm.MEGA_DRIVE)
    MegaSkinId.MD_MODEL2_JP -> MegaSkinPalette(Color(0xFF23252C), Color(0xFF111218), Color(0xFFDC2626), Color(0xFF090A0D), Color(0xFFEF4444), Color(0xFF3B82F6), Color(0xFF22C55E), HardwareShellForm.GENESIS_M2)
    MegaSkinId.MD_MODEL2_EU -> MegaSkinPalette(Color(0xFF24262E), Color(0xFF12131A), Color(0xFF9CA3AF), Color(0xFF0A0B0F), Color(0xFFDC2626), Color(0xFFF8FAFC), Color(0xFF22C55E), HardwareShellForm.GENESIS_M2)
    MegaSkinId.MD_ASIAN_SILVER -> MegaSkinPalette(Color(0xFF2D313B), Color(0xFF171921), Color(0xFFE2E8F0), Color(0xFF0D0F14), Color(0xFFF8FAFC), Color(0xFF60A5FA), Color(0xFF38BDF8), HardwareShellForm.MEGA_DRIVE, metallic = true)
    MegaSkinId.MD_SONIC_BLUE -> MegaSkinPalette(Color(0xFF1D4ED8), Color(0xFF11266E), Color(0xFFFACC15), Color(0xFF0B142E), Color(0xFFFACC15), Color(0xFFEF4444), Color(0xFF38BDF8), HardwareShellForm.MEGA_DRIVE)
    MegaSkinId.MD_CLEAR_ICE -> MegaSkinPalette(Color(0xFFCBD5E1), Color(0xFF8CA0B8), Color(0xFF334155), Color(0xFF0E131C), Color(0xFF7DD3FC), Color(0xFF1D4ED8), Color(0xFF38BDF8), HardwareShellForm.MEGA_DRIVE, translucent = true, darkTheme = false)
    MegaSkinId.MD_STORM_AURORA -> MegaSkinPalette(Color(0xFF10132A), Color(0xFF050714), Color(0xFFA855F7), Color(0xFF070916), Color(0xFF00E5FF), Color(0xFFA855F7), Color(0xFF00E5FF), HardwareShellForm.AURORA)
    MegaSkinId.MD_STORM_CYBER -> MegaSkinPalette(Color(0xFF1B0D2B), Color(0xFF080412), Color(0xFFFF2E93), Color(0xFF0B0616), Color(0xFF00F5D4), Color(0xFFFF2E93), Color(0xFF00F5D4), HardwareShellForm.AURORA)
    MegaSkinId.MD_STORM_CRIMSON -> MegaSkinPalette(Color(0xFF2B0E14), Color(0xFF120508), Color(0xFFEF4444), Color(0xFF120709), Color(0xFFFCA5A5), Color(0xFFDC2626), Color(0xFFEF4444), HardwareShellForm.AURORA)

    // 3. Sega CD / Mega-CD
    MegaSkinId.SCD_MODEL1 -> MegaSkinPalette(Color(0xFF1C1E24), Color(0xFF0B0C10), Color(0xFF22C55E), Color(0xFF090A0E), Color(0xFFEF4444), Color(0xFF22C55E), Color(0xFF22C55E), HardwareShellForm.SEGA_CD)
    MegaSkinId.SCD_MODEL2 -> MegaSkinPalette(Color(0xFF23252C), Color(0xFF101218), Color(0xFF64748B), Color(0xFF0A0B0F), Color(0xFF38BDF8), Color(0xFFEF4444), Color(0xFF22C55E), HardwareShellForm.SEGA_CD)
    MegaSkinId.MCD_MODEL1_JP -> MegaSkinPalette(Color(0xFF1D1F28), Color(0xFF0C0E14), Color(0xFF3B82F6), Color(0xFF080A10), Color(0xFF60A5FA), Color(0xFF22C55E), Color(0xFF22C55E), HardwareShellForm.SEGA_CD)
    MegaSkinId.MCD_MODEL2_PAL -> MegaSkinPalette(Color(0xFF24262E), Color(0xFF111319), Color(0xFFD1D5DB), Color(0xFF0A0B0F), Color(0xFFE5E7EB), Color(0xFFDC2626), Color(0xFF22C55E), HardwareShellForm.SEGA_CD)
    MegaSkinId.SCD_CDX -> MegaSkinPalette(Color(0xFF252830), Color(0xFF12141A), Color(0xFF9CA3AF), Color(0xFF0B0D12), Color(0xFFF59E0B), Color(0xFFEF4444), Color(0xFFFF2442), HardwareShellForm.SEGA_CD)
    MegaSkinId.SCD_WONDERMEGA_M1 -> MegaSkinPalette(Color(0xFF1D222D), Color(0xFF0C0F16), Color(0xFF2DD4BF), Color(0xFF090C12), Color(0xFF2DD4BF), Color(0xFFF59E0B), Color(0xFF2DD4BF), HardwareShellForm.SEGA_CD, metallic = true)
    MegaSkinId.SCD_WONDERMEGA_M2 -> MegaSkinPalette(Color(0xFF252934), Color(0xFF11141C), Color(0xFF60A5FA), Color(0xFF0A0D14), Color(0xFF38BDF8), Color(0xFF818CF8), Color(0xFF38BDF8), HardwareShellForm.SEGA_CD)
    MegaSkinId.SCD_LASERACTIVE -> MegaSkinPalette(Color(0xFF1E2026), Color(0xFF0B0C10), Color(0xFFFACC15), Color(0xFF0A0A0D), Color(0xFFF59E0B), Color(0xFF94A3B8), Color(0xFF22C55E), HardwareShellForm.SEGA_CD, metallic = true)
    MegaSkinId.SCD_STORM_AURORA -> MegaSkinPalette(Color(0xFF0D172B), Color(0xFF050A14), Color(0xFF00E5FF), Color(0xFF070C17), Color(0xFF00E5FF), Color(0xFF22C55E), Color(0xFF00E5FF), HardwareShellForm.AURORA)
    MegaSkinId.SCD_STORM_TITANIUM -> MegaSkinPalette(Color(0xFF374151), Color(0xFF181D26), Color(0xFF93C5FD), Color(0xFF0F131A), Color(0xFFDBEAFE), Color(0xFF38BDF8), Color(0xFF38BDF8), HardwareShellForm.SEGA_CD, metallic = true)

    // 4. Sega 32X
    MegaSkinId.S32X_MUSHROOM -> MegaSkinPalette(Color(0xFF23252C), Color(0xFF101116), Color(0xFFFACC15), Color(0xFF0A0B0F), Color(0xFFFACC15), Color(0xFFDC2626), Color(0xFF22C55E), HardwareShellForm.SEGA_32X)
    MegaSkinId.S32X_NEPTUNE -> MegaSkinPalette(Color(0xFF1F222A), Color(0xFF0E1016), Color(0xFFEF4444), Color(0xFF0A0B0E), Color(0xFFDC2626), Color(0xFF94A3B8), Color(0xFF22C55E), HardwareShellForm.SEGA_32X)
    MegaSkinId.S32X_GEN1_TOWER -> MegaSkinPalette(Color(0xFF1A1C22), Color(0xFF090A0E), Color(0xFFE5E7EB), Color(0xFF08090C), Color(0xFF22C55E), Color(0xFFEF4444), Color(0xFF22C55E), HardwareShellForm.SEGA_32X)
    MegaSkinId.S32X_GEN2_TOWER -> MegaSkinPalette(Color(0xFF24262E), Color(0xFF111218), Color(0xFF9CA3AF), Color(0xFF0A0B0F), Color(0xFFF59E0B), Color(0xFFDC2626), Color(0xFF22C55E), HardwareShellForm.SEGA_32X)
    MegaSkinId.S32X_SUPER_JP -> MegaSkinPalette(Color(0xFF1F2129), Color(0xFF0E1016), Color(0xFF3B82F6), Color(0xFF090B10), Color(0xFF60A5FA), Color(0xFFEF4444), Color(0xFFFF2442), HardwareShellForm.SEGA_32X)
    MegaSkinId.S32X_ARCADE_RED -> MegaSkinPalette(Color(0xFF7F1D1D), Color(0xFF3B0909), Color(0xFFFCA5A5), Color(0xFF180707), Color(0xFFFACC15), Color(0xFFEF4444), Color(0xFFFACC15), HardwareShellForm.SEGA_32X)
    MegaSkinId.S32X_SMOKE_CLEAR -> MegaSkinPalette(Color(0xFF2D3340), Color(0xFF13161E), Color(0xFFFACC15), Color(0xFF0C0E14), Color(0xFFFDE047), Color(0xFF94A3B8), Color(0xFF38BDF8), HardwareShellForm.SEGA_32X, translucent = true)
    MegaSkinId.S32X_STORM_AURORA -> MegaSkinPalette(Color(0xFF13102B), Color(0xFF060514), Color(0xFFFF2E93), Color(0xFF090714), Color(0xFF00E5FF), Color(0xFFFF2E93), Color(0xFF00E5FF), HardwareShellForm.AURORA)
    MegaSkinId.S32X_STORM_PLASMA -> MegaSkinPalette(Color(0xFF1C1033), Color(0xFF0A0518), Color(0xFFA855F7), Color(0xFF0B0714), Color(0xFFC084FC), Color(0xFF38BDF8), Color(0xFFC084FC), HardwareShellForm.AURORA)
    MegaSkinId.S32X_STORM_GOLD -> MegaSkinPalette(Color(0xFF1F1A12), Color(0xFF0C0A06), Color(0xFFF59E0B), Color(0xFF100D08), Color(0xFFFBBF24), Color(0xFFD97706), Color(0xFFFBBF24), HardwareShellForm.AURORA, metallic = true)

    // 5. Master System
    MegaSkinId.SMS_MODEL1 -> MegaSkinPalette(Color(0xFF22242A), Color(0xFF101217), Color(0xFFDC2626), Color(0xFF0C0D11), Color(0xFFEF4444), Color(0xFFF8FAFC), Color(0xFF22C55E), HardwareShellForm.MASTER_SYSTEM)
    MegaSkinId.SMS_MODEL2_GREY -> MegaSkinPalette(Color(0xFF343842), Color(0xFF1D2028), Color(0xFFCBD5E1), Color(0xFF101218), Color(0xFF94A3B8), Color(0xFFEF4444), Color(0xFF22C55E), HardwareShellForm.MASTER_SYSTEM)
    MegaSkinId.SMS_MODEL2_WHITE -> MegaSkinPalette(Color(0xFFE5E7EB), Color(0xFFB8C0CC), Color(0xFF2563EB), Color(0xFF141B29), Color(0xFF3B82F6), Color(0xFFEF4444), Color(0xFF22C55E), HardwareShellForm.MASTER_SYSTEM, darkTheme = false)
    MegaSkinId.SMS_BRASIL_BLUE -> MegaSkinPalette(Color(0xFF1D4ED8), Color(0xFF102A7A), Color(0xFF93C5FD), Color(0xFF0B142E), Color(0xFF60A5FA), Color(0xFFEF4444), Color(0xFF38BDF8), HardwareShellForm.MASTER_SYSTEM)
    MegaSkinId.SMS_GIRL_PINK -> MegaSkinPalette(Color(0xFFF472B6), Color(0xFFBE185D), Color(0xFFFBCFE8), Color(0xFF261020), Color(0xFFF472B6), Color(0xFFA855F7), Color(0xFF38BDF8), HardwareShellForm.MASTER_SYSTEM)
    MegaSkinId.SMS_POWER_BASE -> MegaSkinPalette(Color(0xFF1E2026), Color(0xFF0E1015), Color(0xFF9CA3AF), Color(0xFF0A0B0F), Color(0xFFEF4444), Color(0xFF64748B), Color(0xFFFF2442), HardwareShellForm.MASTER_SYSTEM)
    MegaSkinId.SMS_CLEAR_GRAPHITE -> MegaSkinPalette(Color(0xFF374151), Color(0xFF1B2029), Color(0xFFCBD5E1), Color(0xFF0E1117), Color(0xFFEF4444), Color(0xFF94A3B8), Color(0xFF22C55E), HardwareShellForm.MASTER_SYSTEM, translucent = true)
    MegaSkinId.SMS_STORM_AURORA -> MegaSkinPalette(Color(0xFF0E1629), Color(0xFF050812), Color(0xFF00E5FF), Color(0xFF070B15), Color(0xFF00E5FF), Color(0xFFEF4444), Color(0xFF00E5FF), HardwareShellForm.AURORA)
    MegaSkinId.SMS_STORM_RED -> MegaSkinPalette(Color(0xFF2D0D12), Color(0xFF140507), Color(0xFFEF4444), Color(0xFF110708), Color(0xFFEF4444), Color(0xFFF8FAFC), Color(0xFFEF4444), HardwareShellForm.AURORA)
    MegaSkinId.SMS_STORM_NEON -> MegaSkinPalette(Color(0xFF102421), Color(0xFF061110), Color(0xFF2DD4BF), Color(0xFF071211), Color(0xFF2DD4BF), Color(0xFF22C55E), Color(0xFF2DD4BF), HardwareShellForm.AURORA)

    // 6. Mark III
    MegaSkinId.MK3_WHITE -> MegaSkinPalette(Color(0xFFF1ECE1), Color(0xFFCFC7B6), Color(0xFF1E293B), Color(0xFF14161D), Color(0xFFEF4444), Color(0xFF3B82F6), Color(0xFFFF2442), HardwareShellForm.MARK_III, darkTheme = false)
    MegaSkinId.MK3_FM_UNIT -> MegaSkinPalette(Color(0xFFE8E2D4), Color(0xFFC2B9A5), Color(0xFFD97706), Color(0xFF16130E), Color(0xFFF59E0B), Color(0xFFDC2626), Color(0xFF22C55E), HardwareShellForm.MARK_III, darkTheme = false)
    MegaSkinId.MK3_TELECON -> MegaSkinPalette(Color(0xFF262A34), Color(0xFF12141B), Color(0xFFEF4444), Color(0xFF0C0D12), Color(0xFFEF4444), Color(0xFFFACC15), Color(0xFF22C55E), HardwareShellForm.MARK_III)
    MegaSkinId.MK3_CHARCOAL -> MegaSkinPalette(Color(0xFF2B2D35), Color(0xFF14151B), Color(0xFF94A3B8), Color(0xFF0C0D11), Color(0xFFCBD5E1), Color(0xFFDC2626), Color(0xFFFF2442), HardwareShellForm.MARK_III)
    MegaSkinId.MK3_GOLD_TRIM -> MegaSkinPalette(Color(0xFFF3EAD3), Color(0xFFD1C29E), Color(0xFFD4AF37), Color(0xFF19150C), Color(0xFFF59E0B), Color(0xFFB45309), Color(0xFF22C55E), HardwareShellForm.MARK_III, metallic = true, darkTheme = false)
    MegaSkinId.MK3_CYBER_BLUE -> MegaSkinPalette(Color(0xFF1E3A8A), Color(0xFF0F1D48), Color(0xFF60A5FA), Color(0xFF0B1228), Color(0xFF38BDF8), Color(0xFFFACC15), Color(0xFF38BDF8), HardwareShellForm.MARK_III)
    MegaSkinId.MK3_CLEAR_AMBER -> MegaSkinPalette(Color(0xFFF59E0B), Color(0xFF9A5804), Color(0xFF451A03), Color(0xFF171008), Color(0xFFFDE047), Color(0xFFD97706), Color(0xFF22C55E), HardwareShellForm.MARK_III, translucent = true)
    MegaSkinId.MK3_STORM_AURORA -> MegaSkinPalette(Color(0xFF0E172A), Color(0xFF050914), Color(0xFF38BDF8), Color(0xFF080D18), Color(0xFF00E5FF), Color(0xFFF59E0B), Color(0xFF00E5FF), HardwareShellForm.AURORA)
    MegaSkinId.MK3_STORM_CARBON -> MegaSkinPalette(Color(0xFF1F222A), Color(0xFF0C0E12), Color(0xFF64748B), Color(0xFF08090C), Color(0xFF38BDF8), Color(0xFF94A3B8), Color(0xFF38BDF8), HardwareShellForm.AURORA)
    MegaSkinId.MK3_STORM_CRIMSON -> MegaSkinPalette(Color(0xFF330F17), Color(0xFF150509), Color(0xFFF43F5E), Color(0xFF12070A), Color(0xFFFDA4AF), Color(0xFFE11D48), Color(0xFFF43F5E), HardwareShellForm.AURORA)

    // 7. Game Gear
    MegaSkinId.GG_SMOKE -> MegaSkinPalette(Color(0xFF333B48), Color(0xFF151921), Color(0xFF94A3B8), Color(0xFF0D1016), Color(0xFF38BDF8), Color(0xFFEF4444), Color(0xFFFF2442), HardwareShellForm.GAME_GEAR, translucent = true)
    MegaSkinId.GG_BLACK -> MegaSkinPalette(Color(0xFF24262E), Color(0xFF111218), Color(0xFF64748B), Color(0xFF0A0B0F), Color(0xFFEF4444), Color(0xFF3B82F6), Color(0xFFFF2442), HardwareShellForm.GAME_GEAR)
    MegaSkinId.GG_BLUE -> MegaSkinPalette(Color(0xFF1D4ED8), Color(0xFF102975), Color(0xFF93C5FD), Color(0xFF0B142E), Color(0xFF60A5FA), Color(0xFF22C55E), Color(0xFFFF2442), HardwareShellForm.GAME_GEAR)
    MegaSkinId.GG_RED -> MegaSkinPalette(Color(0xFFDC2626), Color(0xFF7F1D1D), Color(0xFFFCA5A5), Color(0xFF180808), Color(0xFFF8FAFC), Color(0xFFEF4444), Color(0xFF22C55E), HardwareShellForm.GAME_GEAR)
    MegaSkinId.GG_YELLOW -> MegaSkinPalette(Color(0xFFFACC15), Color(0xFFCA8A04), Color(0xFF27272A), Color(0xFF141418), Color(0xFFEF4444), Color(0xFF3B82F6), Color(0xFFFF2442), HardwareShellForm.GAME_GEAR, darkTheme = false)
    MegaSkinId.GG_WHITE -> MegaSkinPalette(Color(0xFFF1F5F9), Color(0xFFCBD5E1), Color(0xFF475569), Color(0xFF161A24), Color(0xFF3B82F6), Color(0xFFEF4444), Color(0xFFFF2442), HardwareShellForm.GAME_GEAR, darkTheme = false)
    MegaSkinId.GG_KIDS -> MegaSkinPalette(Color(0xFFEC4899), Color(0xFF9D174D), Color(0xFF06B6D4), Color(0xFF1E1024), Color(0xFF22D3EE), Color(0xFFFACC15), Color(0xFF22D3EE), HardwareShellForm.GAME_GEAR)
    MegaSkinId.GG_RAYEARTH -> MegaSkinPalette(Color(0xFF991B1B), Color(0xFF450A0A), Color(0xFFFDE047), Color(0xFF1A0909), Color(0xFFFACC15), Color(0xFFEF4444), Color(0xFFFACC15), HardwareShellForm.GAME_GEAR, metallic = true)
    MegaSkinId.GG_STORM_AURORA -> MegaSkinPalette(Color(0xFF0E1529), Color(0xFF050812), Color(0xFF00E5FF), Color(0xFF070B16), Color(0xFF00E5FF), Color(0xFFA855F7), Color(0xFF00E5FF), HardwareShellForm.AURORA)
    MegaSkinId.GG_STORM_OBSIDIAN -> MegaSkinPalette(Color(0xFF1C1917), Color(0xFF090807), Color(0xFFF59E0B), Color(0xFF100E09), Color(0xFFFBBF24), Color(0xFFEF4444), Color(0xFFFBBF24), HardwareShellForm.AURORA, metallic = true)

    // 8. SG-1000 / II
    MegaSkinId.SG1000_I -> MegaSkinPalette(Color(0xFFEAE3D2), Color(0xFFC5B9A0), Color(0xFF7F1D1D), Color(0xFF1C1010), Color(0xFF991B1B), Color(0xFFF59E0B), Color(0xFFFF2442), HardwareShellForm.SG_1000, darkTheme = false)
    MegaSkinId.SG1000_II -> MegaSkinPalette(Color(0xFF1F2128), Color(0xFF0E0F14), Color(0xFFDC2626), Color(0xFF0A0B0E), Color(0xFFEF4444), Color(0xFFE5E7EB), Color(0xFFFF2442), HardwareShellForm.SG_1000)
    MegaSkinId.SG1000_II_WHITE -> MegaSkinPalette(Color(0xFFF2EDE2), Color(0xFFCDC5B3), Color(0xFFDC2626), Color(0xFF1A1616), Color(0xFFEF4444), Color(0xFF334155), Color(0xFFFF2442), HardwareShellForm.SG_1000, darkTheme = false)
    MegaSkinId.OTHELLO_MULTIVISION -> MegaSkinPalette(Color(0xFF282B32), Color(0xFF12141A), Color(0xFF22C55E), Color(0xFF0B110D), Color(0xFF4ADE80), Color(0xFFEF4444), Color(0xFF22C55E), HardwareShellForm.SG_1000)
    MegaSkinId.OTHELLO_FG2000 -> MegaSkinPalette(Color(0xFFE2E8F0), Color(0xFF94A3B8), Color(0xFF1E293B), Color(0xFF11151E), Color(0xFF3B82F6), Color(0xFF22C55E), Color(0xFF22C55E), HardwareShellForm.SG_1000, darkTheme = false)
    MegaSkinId.SG1000_CARD_CATCHER -> MegaSkinPalette(Color(0xFF475569), Color(0xFF1E293B), Color(0xFFCBD5E1), Color(0xFF0F172A), Color(0xFF93C5FD), Color(0xFFEF4444), Color(0xFF38BDF8), HardwareShellForm.SG_1000, metallic = true)
    MegaSkinId.SG1000_CLEAR_ONYX -> MegaSkinPalette(Color(0xFF27272A), Color(0xFF111114), Color(0xFFEF4444), Color(0xFF0A0A0D), Color(0xFFF87171), Color(0xFF94A3B8), Color(0xFFFF2442), HardwareShellForm.SG_1000, translucent = true)
    MegaSkinId.SG1000_STORM_AURORA -> MegaSkinPalette(Color(0xFF0D1628), Color(0xFF050912), Color(0xFF00E5FF), Color(0xFF070B15), Color(0xFF00E5FF), Color(0xFFEF4444), Color(0xFF00E5FF), HardwareShellForm.AURORA)
    MegaSkinId.SG1000_STORM_GOLD -> MegaSkinPalette(Color(0xFF241D11), Color(0xFF0E0B06), Color(0xFFFACC15), Color(0xFF120E08), Color(0xFFFDE047), Color(0xFFD97706), Color(0xFFFACC15), HardwareShellForm.AURORA, metallic = true)
    MegaSkinId.SG1000_STORM_BLUE -> MegaSkinPalette(Color(0xFF112046), Color(0xFF070D21), Color(0xFF38BDF8), Color(0xFF080F1E), Color(0xFF60A5FA), Color(0xFF22D3EE), Color(0xFF38BDF8), HardwareShellForm.AURORA)

    // 9. SC-3000
    MegaSkinId.SC3000_BLACK -> MegaSkinPalette(Color(0xFF20222A), Color(0xFF0E1016), Color(0xFF94A3B8), Color(0xFF0A0B0F), Color(0xFFEF4444), Color(0xFF64748B), Color(0xFFFF2442), HardwareShellForm.SC_3000)
    MegaSkinId.SC3000_RED -> MegaSkinPalette(Color(0xFFB91C1C), Color(0xFF690D0D), Color(0xFFFCA5A5), Color(0xFF180808), Color(0xFFF8FAFC), Color(0xFF1F2937), Color(0xFF22C55E), HardwareShellForm.SC_3000)
    MegaSkinId.SC3000_WHITE -> MegaSkinPalette(Color(0xFFEDE8DC), Color(0xFFC8C0AE), Color(0xFF334155), Color(0xFF151821), Color(0xFFEF4444), Color(0xFF475569), Color(0xFFFF2442), HardwareShellForm.SC_3000, darkTheme = false)
    MegaSkinId.SC3000H_BLK -> MegaSkinPalette(Color(0xFF1B1D24), Color(0xFF0A0B10), Color(0xFF60A5FA), Color(0xFF08090D), Color(0xFF38BDF8), Color(0xFF94A3B8), Color(0xFF38BDF8), HardwareShellForm.SC_3000)
    MegaSkinId.SC3000H_SLV -> MegaSkinPalette(Color(0xFFD1D5DB), Color(0xFF8E96A3), Color(0xFF1F2937), Color(0xFF11151E), Color(0xFF2563EB), Color(0xFF64748B), Color(0xFF22C55E), HardwareShellForm.SC_3000, metallic = true, darkTheme = false)
    MegaSkinId.SF7000_DECK -> MegaSkinPalette(Color(0xFF333844), Color(0xFF171A22), Color(0xFF2DD4BF), Color(0xFF0C0E14), Color(0xFF2DD4BF), Color(0xFFF59E0B), Color(0xFF22C55E), HardwareShellForm.SC_3000)
    MegaSkinId.SC3000_CLEAR_CARBON -> MegaSkinPalette(Color(0xFF272A34), Color(0xFF101218), Color(0xFF38BDF8), Color(0xFF0A0C12), Color(0xFF7DD3FC), Color(0xFF94A3B8), Color(0xFF38BDF8), HardwareShellForm.SC_3000, translucent = true)
    MegaSkinId.SC3000_STORM_AURORA -> MegaSkinPalette(Color(0xFF0E1629), Color(0xFF050914), Color(0xFF00E5FF), Color(0xFF070B15), Color(0xFF00E5FF), Color(0xFFA855F7), Color(0xFF00E5FF), HardwareShellForm.AURORA)
    MegaSkinId.SC3000_STORM_MATRIX -> MegaSkinPalette(Color(0xFF0B1F16), Color(0xFF040E09), Color(0xFF22C55E), Color(0xFF050E09), Color(0xFF4ADE80), Color(0xFF10B981), Color(0xFF22C55E), HardwareShellForm.AURORA)
    MegaSkinId.SC3000_STORM_GOLD -> MegaSkinPalette(Color(0xFF211B11), Color(0xFF0D0A06), Color(0xFFF59E0B), Color(0xFF100D08), Color(0xFFFBBF24), Color(0xFFD97706), Color(0xFFFBBF24), HardwareShellForm.AURORA, metallic = true)

    // 10. Pico / Beena
    MegaSkinId.PICO_CLASSIC -> MegaSkinPalette(Color(0xFF2563EB), Color(0xFF1740A8), Color(0xFFFACC15), Color(0xFF101B38), Color(0xFFEF4444), Color(0xFFFACC15), Color(0xFF22C55E), HardwareShellForm.PICO)
    MegaSkinId.PICO_PINK -> MegaSkinPalette(Color(0xFFF472B6), Color(0xFFDB2777), Color(0xFFFDE047), Color(0xFF261020), Color(0xFFFACC15), Color(0xFF38BDF8), Color(0xFF38BDF8), HardwareShellForm.PICO)
    MegaSkinId.PICO_RED_JP -> MegaSkinPalette(Color(0xFFDC2626), Color(0xFF991B1B), Color(0xFFFEF08A), Color(0xFF220A0A), Color(0xFFFACC15), Color(0xFF3B82F6), Color(0xFF22C55E), HardwareShellForm.PICO)
    MegaSkinId.PICO_TEAL -> MegaSkinPalette(Color(0xFF0D9488), Color(0xFF115E59), Color(0xFF99F6E4), Color(0xFF0B2220), Color(0xFFFACC15), Color(0xFF2DD4BF), Color(0xFF2DD4BF), HardwareShellForm.PICO)
    MegaSkinId.BEENA_PASTEL -> MegaSkinPalette(Color(0xFFF8FAFC), Color(0xFFCBD5E1), Color(0xFF38BDF8), Color(0xFF151E2E), Color(0xFF0EA5E9), Color(0xFFF59E0B), Color(0xFF22C55E), HardwareShellForm.PICO, darkTheme = false)
    MegaSkinId.BEENA_BLUE -> MegaSkinPalette(Color(0xFF38BDF8), Color(0xFF0284C7), Color(0xFFE0F2FE), Color(0xFF0E1D2F), Color(0xFFFACC15), Color(0xFFF43F5E), Color(0xFF22C55E), HardwareShellForm.PICO)
    MegaSkinId.PICO_ORANGE -> MegaSkinPalette(Color(0xFFF97316), Color(0xFFC2410C), Color(0xFFFEF08A), Color(0xFF241208), Color(0xFFEF4444), Color(0xFFFACC15), Color(0xFF22C55E), HardwareShellForm.PICO)
    MegaSkinId.PICO_STORM_AURORA -> MegaSkinPalette(Color(0xFF101933), Color(0xFF070C1A), Color(0xFF00E5FF), Color(0xFF090E1D), Color(0xFF00E5FF), Color(0xFFF472B6), Color(0xFF00E5FF), HardwareShellForm.AURORA)
    MegaSkinId.PICO_STORM_CANDY -> MegaSkinPalette(Color(0xFFEC4899), Color(0xFF831843), Color(0xFF2DD4BF), Color(0xFF1D0D1A), Color(0xFF2DD4BF), Color(0xFFFACC15), Color(0xFF2DD4BF), HardwareShellForm.PICO)
    MegaSkinId.PICO_STORM_CYBER -> MegaSkinPalette(Color(0xFF0F2925), Color(0xFF051210), Color(0xFF34D399), Color(0xFF071412), Color(0xFF6EE7B7), Color(0xFF38BDF8), Color(0xFF34D399), HardwareShellForm.AURORA)

    // 11. Nomad / TeraDrive
    MegaSkinId.NOMAD_BLACK -> MegaSkinPalette(Color(0xFF22242C), Color(0xFF101116), Color(0xFF64748B), Color(0xFF090A0E), Color(0xFF3B82F6), Color(0xFFEF4444), Color(0xFFFF2442), HardwareShellForm.NOMAD)
    MegaSkinId.NOMAD_SMOKE -> MegaSkinPalette(Color(0xFF323946), Color(0xFF141821), Color(0xFF94A3B8), Color(0xFF0C0F16), Color(0xFF60A5FA), Color(0xFFEF4444), Color(0xFFFF2442), HardwareShellForm.NOMAD, translucent = true)
    MegaSkinId.NOMAD_BLUE -> MegaSkinPalette(Color(0xFF1E40AF), Color(0xFF102263), Color(0xFF93C5FD), Color(0xFF0B132B), Color(0xFF38BDF8), Color(0xFFEF4444), Color(0xFF38BDF8), HardwareShellForm.NOMAD)
    MegaSkinId.TERADRIVE_IBM -> MegaSkinPalette(Color(0xFF262A33), Color(0xFF12141A), Color(0xFFCBD5E1), Color(0xFF0B0D12), Color(0xFF38BDF8), Color(0xFF22C55E), Color(0xFF22C55E), HardwareShellForm.NOMAD)
    MegaSkinId.TERADRIVE_WHT -> MegaSkinPalette(Color(0xFFECE8DD), Color(0xFFC5BFAE), Color(0xFF334155), Color(0xFF151820), Color(0xFF2563EB), Color(0xFF22C55E), Color(0xFF22C55E), HardwareShellForm.NOMAD, darkTheme = false)
    MegaSkinId.MEGAJET_BLACK -> MegaSkinPalette(Color(0xFF1B1D24), Color(0xFF0B0C10), Color(0xFF7C3AED), Color(0xFF08090E), Color(0xFFA855F7), Color(0xFFEF4444), Color(0xFFFF2442), HardwareShellForm.NOMAD)
    MegaSkinId.NOMAD_CLEAR_PURPLE -> MegaSkinPalette(Color(0xFF6D28D9), Color(0xFF31106B), Color(0xFFC4B5FD), Color(0xFF110922), Color(0xFFA78BFA), Color(0xFF38BDF8), Color(0xFF38BDF8), HardwareShellForm.NOMAD, translucent = true)
    MegaSkinId.NOMAD_STORM_AURORA -> MegaSkinPalette(Color(0xFF0E1528), Color(0xFF050812), Color(0xFF00E5FF), Color(0xFF070A14), Color(0xFF00E5FF), Color(0xFF22C55E), Color(0xFF00E5FF), HardwareShellForm.AURORA)
    MegaSkinId.NOMAD_STORM_GOLD -> MegaSkinPalette(Color(0xFF1E1912), Color(0xFF0B0906), Color(0xFFF59E0B), Color(0xFF100D08), Color(0xFFFBBF24), Color(0xFFD97706), Color(0xFFFBBF24), HardwareShellForm.AURORA, metallic = true)
    MegaSkinId.NOMAD_STORM_NEON -> MegaSkinPalette(Color(0xFF180C29), Color(0xFF080412), Color(0xFFFF2E93), Color(0xFF0B0616), Color(0xFF00F5D4), Color(0xFFFF2E93), Color(0xFF00F5D4), HardwareShellForm.AURORA)

    // 12. Sega Arcade
    MegaSkinId.ARC_MEGATECH -> MegaSkinPalette(Color(0xFF1C2029), Color(0xFF0B0D12), Color(0xFF38BDF8), Color(0xFF07090E), Color(0xFF0EA5E9), Color(0xFFEF4444), Color(0xFF38BDF8), HardwareShellForm.ARCADE)
    MegaSkinId.ARC_MEGAPLAY -> MegaSkinPalette(Color(0xFF1E222B), Color(0xFF0C0E14), Color(0xFFF59E0B), Color(0xFF090A0E), Color(0xFFFBBF24), Color(0xFF3B82F6), Color(0xFFFACC15), HardwareShellForm.ARCADE)
    MegaSkinId.ARC_SYSTEM_C2 -> MegaSkinPalette(Color(0xFF232732), Color(0xFF10131A), Color(0xFFEF4444), Color(0xFF090B0F), Color(0xFFEF4444), Color(0xFFFACC15), Color(0xFF22C55E), HardwareShellForm.ARCADE)
    MegaSkinId.ARC_SYSTEM_E -> MegaSkinPalette(Color(0xFF1F2A38), Color(0xFF0E141E), Color(0xFF22C55E), Color(0xFF090E14), Color(0xFF4ADE80), Color(0xFF38BDF8), Color(0xFF22C55E), HardwareShellForm.ARCADE)
    MegaSkinId.ARC_ASTRO_CITY -> MegaSkinPalette(Color(0xFFF1F5F9), Color(0xFFCBD5E1), Color(0xFF22C55E), Color(0xFF121820), Color(0xFF16A34A), Color(0xFF22C55E), Color(0xFF22C55E), HardwareShellForm.ARCADE, darkTheme = false)
    MegaSkinId.ARC_NEW_ASTRO -> MegaSkinPalette(Color(0xFFF8FAFC), Color(0xFFD1D5DB), Color(0xFFEC4899), Color(0xFF16141F), Color(0xFFEC4899), Color(0xFF38BDF8), Color(0xFF38BDF8), HardwareShellForm.ARCADE, darkTheme = false)
    MegaSkinId.ARC_BLAST_CITY -> MegaSkinPalette(Color(0xFF1E3A8A), Color(0xFF0F1D48), Color(0xFF60A5FA), Color(0xFF0A1126), Color(0xFF38BDF8), Color(0xFFF59E0B), Color(0xFF38BDF8), HardwareShellForm.ARCADE)
    MegaSkinId.ARC_STORM_AURORA -> MegaSkinPalette(Color(0xFF0D1426), Color(0xFF050812), Color(0xFF00E5FF), Color(0xFF070A14), Color(0xFF00E5FF), Color(0xFFA855F7), Color(0xFF00E5FF), HardwareShellForm.AURORA)
    MegaSkinId.ARC_STORM_AMBER -> MegaSkinPalette(Color(0xFF21180E), Color(0xFF0D0905), Color(0xFFF59E0B), Color(0xFF100C07), Color(0xFFFBBF24), Color(0xFFEA580C), Color(0xFFF59E0B), HardwareShellForm.ARCADE)
    MegaSkinId.ARC_STORM_CRIMSON -> MegaSkinPalette(Color(0xFF2B0E14), Color(0xFF120508), Color(0xFFEF4444), Color(0xFF120709), Color(0xFFF87171), Color(0xFFFACC15), Color(0xFFEF4444), HardwareShellForm.ARCADE)

    MegaSkinId.NONE -> MegaSkinPalette(
        Color(0xFF0D1429), Color(0xFF050814), Color(0xFF00E5FF), Color(0xFF070B16),
        Color(0xFF00E5FF), Color(0xFF7C3AED), Color(0xFF00E5FF), HardwareShellForm.AURORA,
    )
}
