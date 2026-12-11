package com.stormmega.emulator.model

import java.util.Locale

object ArcadeTitleResolver {
    private val SHORTNAME_TO_TITLE: Map<String, String> = mapOf(
        "astrofl" to "Astro Flash",
        "bloxeed" to "Bloxeed",
        "bloxeedc" to "Bloxeed",
        "borench" to "Borench",
        "columns" to "Columns",
        "columns2" to "Columns II: The Voyage Through Time",
        "columns2j" to "Columns II: The Voyage Through Time",
        "columnsj" to "Columns",
        "fantzn2" to "Fantasy Zone II: The Tears of Opa-Opa",
        "fantzn2x" to "Fantasy Zone II: The Tears of Opa-Opa",
        "hangonjr" to "Hang-On Jr.",
        "ichidant" to "Puzzle & Action: Ichidant-R",
        "megano" to "Megumi Rescue",
        "megumi" to "Megumi Rescue",
        "mp_bio" to "Bio-Hazard Battle",
        "mp_col3" to "Columns III: Revenge of Columns",
        "mp_gaxe2" to "Golden Axe II",
        "mp_gslam" to "Grand Slam",
        "mp_gunhe" to "Gunstar Heroes",
        "mp_mazin" to "Mazin Wars",
        "mp_shnb3" to "Shinobi III: Return of the Ninja Master",
        "mp_soni2" to "Sonic the Hedgehog 2",
        "mp_sonic" to "Sonic the Hedgehog",
        "mp_sor2" to "Streets of Rage 2",
        "mp_twc" to "Tecmo World Cup",
        "mt_aftrb" to "After Burner",
        "mt_alien" to "Alien Storm",
        "mt_altrb" to "Altered Beast",
        "mt_arrow" to "Arrow Flash",
        "mt_astro" to "Astro Warrior",
        "mt_bbros" to "Bonanza Bros.",
        "mt_cols" to "Columns",
        "mt_crack" to "Crack Down",
        "mt_eswat" to "ESWAT: City Under Siege",
        "mt_fshrk" to "Fire Shark",
        "mt_gaxe" to "Golden Axe",
        "mt_gaxe2" to "Golden Axe II",
        "mt_ggolf" to "Great Golf",
        "mt_gng" to "Ghouls'n Ghosts",
        "mt_gsocr" to "Great Soccer",
        "mt_kcham" to "Kid Chameleon",
        "mt_lastb" to "Last Battle",
        "mt_mwalk" to "Michael Jackson's Moonwalker",
        "mt_mystd" to "Mystic Defender",
        "mt_outdu" to "OutRun",
        "mt_parlg" to "Arnold Palmer Tournament Golf",
        "mt_revsh" to "The Revenge of Shinobi",
        "mt_shang" to "Super Hang-On",
        "mt_shar2" to "Space Harrier II",
        "mt_shnbi" to "Shinobi",
        "mt_smgp" to "Super Monaco GP",
        "mt_soni2" to "Sonic the Hedgehog 2",
        "mt_sonic" to "Sonic the Hedgehog",
        "mt_sor" to "Streets of Rage",
        "mt_spman" to "Spider-Man vs. The Kingpin",
        "mt_srage" to "Streets of Rage",
        "mt_stf" to "Super Thunder Blade",
        "mt_tfor2" to "Thunder Force II",
        "mt_tgolf" to "Arnold Palmer Tournament Golf",
        "mt_tlbba" to "Tommy Lasorda Baseball",
        "mt_wcsoc" to "World Championship Soccer",
        "mt_wwar" to "Wrestle War",
        "opaopa" to "Opa Opa",
        "poto" to "PotoPoto",
        "potopoto" to "PotoPoto",
        "puyo" to "Puyo Puyo",
        "puyopuy2" to "Puyo Puyo 2",
        "puyopuyo" to "Puyo Puyo",
        "ribbit" to "Ribbit!",
        "ridleofp" to "Riddle of Pythagoras",
        "rinryoku" to "Riddle of Pythagoras",
        "slapshtr" to "Slap Shooter",
        "stackcol" to "Stack Columns",
        "stkclmns" to "Stack Columns",
        "tantr" to "Puzzle & Action: Tant-R",
        "tetrisse" to "Tetris (Sega System E)",
        "tfrceac" to "Thunder Force AC",
        "tfrceacj" to "Thunder Force AC",
        "thunderf" to "Thunder Force AC",
        "transfrm" to "Transformer",
        "twinsqua" to "Twin Squash",
        "wakuwak7" to "Waku Waku 7",
        "wmatch" to "Wrestle War",
        "zunkyou" to "Zunzunkyou no Yabou",
    )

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
}
