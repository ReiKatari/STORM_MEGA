package com.stormmega.emulator.model

import ru.stormgames.mega.NativeCore
import java.util.Locale

object ArcadeTitleResolver {
    private val SHORTNAME_TO_TITLE: Map<String, String> = mapOf(
        // Sega System E
        "astrofl" to "Astro Flash",
        "fantzn2" to "Fantasy Zone II: The Tears of Opa-Opa",
        "fantzn2x" to "Fantasy Zone II: The Tears of Opa-Opa",
        "hangonjr" to "Hang-On Jr.",
        "megano" to "Megumi Rescue",
        "megumi" to "Megumi Rescue",
        "opaopa" to "Opa Opa",
        "ridleofp" to "Riddle of Pythagoras",
        "rinryoku" to "Riddle of Pythagoras",
        "slapshtr" to "Slap Shooter",
        "tetrisse" to "Tetris (System E)",
        "transfrm" to "Transformer",
        // Sega System C / C2
        "bloxeed" to "Bloxeed",
        "bloxeedc" to "Bloxeed",
        "borench" to "Borench",
        "columns" to "Columns",
        "columnsj" to "Columns",
        "columns2" to "Columns II: The Voyage Through Time",
        "columns2j" to "Columns II: The Voyage Through Time",
        "ichidant" to "Puzzle & Action: Ichidant-R",
        "poto" to "PotoPoto",
        "potopoto" to "PotoPoto",
        "puyo" to "Puyo Puyo",
        "puyopuyo" to "Puyo Puyo",
        "puyopuy2" to "Puyo Puyo 2",
        "ribbit" to "Ribbit!",
        "stackcol" to "Stack Columns",
        "stkclmns" to "Stack Columns",
        "tantr" to "Puzzle & Action: Tant-R",
        "tfrceac" to "Thunder Force AC",
        "tfrceacj" to "Thunder Force AC",
        "thunderf" to "Thunder Force AC",
        "twinkle" to "Twinkle Tale / Ichidant-R",
        "twinsqua" to "Twin Squash",
        "wakuwak7" to "Waku Waku 7",
        "wmatch" to "Wrestle War",
        "zunkyou" to "Zunzunkyou no Yabou",
        // Sega Mega Play
        "mp_bio" to "Bio-Hazard Battle (Mega Play)",
        "mp_col3" to "Columns III: Revenge of Columns (Mega Play)",
        "mp_gaxe2" to "Golden Axe II (Mega Play)",
        "mp_gslam" to "Grand Slam (Mega Play)",
        "mp_gunhe" to "Gunstar Heroes (Mega Play)",
        "mp_mazin" to "Mazin Wars (Mega Play)",
        "mp_shnb3" to "Shinobi III: Return of the Ninja Master (Mega Play)",
        "mp_soni2" to "Sonic the Hedgehog 2 (Mega Play)",
        "mp_sonic" to "Sonic the Hedgehog (Mega Play)",
        "mp_sor2" to "Streets of Rage 2 (Mega Play)",
        "mp_twc" to "Tecmo World Cup (Mega Play)",
        // Sega Mega-Tech
        "mt_aftrb" to "After Burner (Mega-Tech)",
        "mt_alien" to "Alien Storm (Mega-Tech)",
        "mt_altrb" to "Altered Beast (Mega-Tech)",
        "mt_arrow" to "Arrow Flash (Mega-Tech)",
        "mt_astro" to "Astro Warrior (Mega-Tech)",
        "mt_bbros" to "Bonanza Bros. (Mega-Tech)",
        "mt_cols" to "Columns (Mega-Tech)",
        "mt_crack" to "Crack Down (Mega-Tech)",
        "mt_eswat" to "ESWAT: City Under Siege (Mega-Tech)",
        "mt_fshrk" to "Fire Shark (Mega-Tech)",
        "mt_gaxe" to "Golden Axe (Mega-Tech)",
        "mt_gaxe2" to "Golden Axe II (Mega-Tech)",
        "mt_ggolf" to "Great Golf (Mega-Tech)",
        "mt_gng" to "Ghouls'n Ghosts (Mega-Tech)",
        "mt_gsocr" to "Great Soccer (Mega-Tech)",
        "mt_kcham" to "Kid Chameleon (Mega-Tech)",
        "mt_lastb" to "Last Battle (Mega-Tech)",
        "mt_mwalk" to "Michael Jackson's Moonwalker (Mega-Tech)",
        "mt_mystd" to "Mystic Defender (Mega-Tech)",
        "mt_outdu" to "OutRun (Mega-Tech)",
        "mt_parlg" to "Arnold Palmer Tournament Golf (Mega-Tech)",
        "mt_revsh" to "The Revenge of Shinobi (Mega-Tech)",
        "mt_shang" to "Super Hang-On (Mega-Tech)",
        "mt_shar2" to "Space Harrier II (Mega-Tech)",
        "mt_shnbi" to "Shinobi (Mega-Tech)",
        "mt_smgp" to "Super Monaco GP (Mega-Tech)",
        "mt_soni2" to "Sonic the Hedgehog 2 (Mega-Tech)",
        "mt_sonic" to "Sonic the Hedgehog (Mega-Tech)",
        "mt_sor" to "Streets of Rage (Mega-Tech)",
        "mt_spman" to "Spider-Man vs. The Kingpin (Mega-Tech)",
        "mt_srage" to "Streets of Rage (Mega-Tech)",
        "mt_stf" to "Super Thunder Blade (Mega-Tech)",
        "mt_tfor2" to "Thunder Force II (Mega-Tech)",
        "mt_tgolf" to "Arnold Palmer Tournament Golf (Mega-Tech)",
        "mt_tlbba" to "Tommy Lasorda Baseball (Mega-Tech)",
        "mt_wcsoc" to "World Championship Soccer (Mega-Tech)",
        "mt_wwar" to "Wrestle War (Mega-Tech)",
        // Sega TeraDrive / Special MAME sets
        "dosv512" to "TeraDrive DOS/V",
        "manhole" to "The Manhole",
    )

    private val SYSTEM_E_SETS = setOf(
        "astrofl", "fantzn2", "fantzn2x", "hangonjr", "megano", "megumi",
        "opaopa", "ridleofp", "rinryoku", "slapshtr", "tetrisse", "transfrm",
    )

    private val SYSTEM_C_SETS = setOf(
        "bloxeed", "bloxeedc", "borench", "columns", "columnsj", "columns2", "columns2j",
    )

    private val SYSTEM_C2_SETS = setOf(
        "ichidant", "poto", "potopoto", "puyo", "puyopuyo", "puyopuy2", "ribbit",
        "stackcol", "stkclmns", "tantr", "tfrceac", "tfrceacj", "thunderf",
        "twinkle", "twinsqua", "wakuwak7", "wmatch", "zunkyou",
    )

    fun isKnownArcadeSet(fileNameOrStem: String): Boolean =
        detectArcadePlatform(fileNameOrStem) != null

    fun detectArcadePlatform(fileNameOrStem: String): Int? {
        val low = normalizeStem(fileNameOrStem)
        if (low.isEmpty()) return null
        return when {
            low.startsWith("mp_") -> NativeCore.PLATFORM_MEGA_PLAY
            low.startsWith("mt_") -> NativeCore.PLATFORM_MEGA_TECH
            low in SYSTEM_E_SETS -> NativeCore.PLATFORM_SYSTEM_E
            low in SYSTEM_C_SETS -> NativeCore.PLATFORM_SYSTEM_C
            low in SYSTEM_C2_SETS -> NativeCore.PLATFORM_SYSTEM_C2
            low == "dosv512" -> NativeCore.PLATFORM_TERADRIVE
            low == "manhole" -> NativeCore.PLATFORM_TERADRIVE
            else -> null
        }
    }

    fun resolveOrNull(fileNameOrStem: String): String? {
        val stem = fileNameOrStem.substringAfterLast('/').substringAfterLast('\\').substringBeforeLast('.').trim()
        if (stem.isBlank()) return null
        val low = stem.lowercase(Locale.ROOT)
        SHORTNAME_TO_TITLE[low]?.let { return it }
        val beforeTag = low.substringBefore('(').substringBefore('[').trim()
        if (beforeTag.isNotEmpty()) {
            SHORTNAME_TO_TITLE[beforeTag]?.let { return it }
        }
        return null
    }

    private fun normalizeStem(fileNameOrStem: String): String {
        val stem = fileNameOrStem.substringAfterLast('/').substringAfterLast('\\').substringBeforeLast('.').trim()
        return stem.lowercase(Locale.ROOT).substringBefore('(').substringBefore('[').trim()
    }
}
