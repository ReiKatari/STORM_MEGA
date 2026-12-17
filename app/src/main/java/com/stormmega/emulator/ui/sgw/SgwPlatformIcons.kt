package com.stormmega.emulator.ui.sgw

import androidx.annotation.DrawableRes
import com.stormmega.emulator.R
import com.stormmega.emulator.sgw.SgwPlatform
import java.util.Locale

internal object SgwPlatformIcons {
    fun iconNameForRegion(code: String?): String {
        val norm = code?.trim()?.uppercase(Locale.ROOT).orEmpty()
        return when (norm) {
            "", "ALL" -> "ic_reg_all"
            "US", "USA" -> "ic_reg_usa"
            "EU", "EUR", "EUROPE" -> "ic_reg_eur"
            "JP", "JPN", "JAPAN" -> "ic_reg_jpn"
            "WW", "WORLD" -> "ic_reg_ww"
            "BR", "BRA", "BRAZIL" -> "ic_reg_bra"
            "KR", "KOR", "KOREA" -> "ic_reg_kor"
            else -> "ic_reg_ww"
        }
    }

    @DrawableRes
    fun iconResForRegion(code: String?): Int = when (iconNameForRegion(code)) {
        "ic_reg_all" -> R.drawable.ic_reg_all
        "ic_reg_usa" -> R.drawable.ic_reg_usa
        "ic_reg_eur" -> R.drawable.ic_reg_eur
        "ic_reg_jpn" -> R.drawable.ic_reg_jpn
        "ic_reg_bra" -> R.drawable.ic_reg_bra
        "ic_reg_kor" -> R.drawable.ic_reg_kor
        else -> R.drawable.ic_reg_ww
    }

    fun iconNameForSourceKey(sourceKey: String?): String {
        val norm = sourceKey?.trim()?.lowercase(Locale.ROOT).orEmpty()
        return when {
            norm.isEmpty() || norm == "all" -> "ic_src_all"
            norm == "storm_team" || norm == "storm team" -> "ic_src_storm_team"
            norm == "translations" -> "ic_cat_translations"
            norm == "installed" -> "ic_src_installed"
            else -> "ic_src_other_team"
        }
    }

    @DrawableRes
    fun iconResForSource(filter: SgwStatusFilter): Int = when (filter) {
        SgwStatusFilter.All -> R.drawable.ic_src_all
        SgwStatusFilter.StormTeam -> R.drawable.ic_src_storm_team
        SgwStatusFilter.Translations -> R.drawable.ic_cat_translations
        SgwStatusFilter.Installed -> R.drawable.ic_src_installed
        is SgwStatusFilter.Team -> R.drawable.ic_src_other_team
    }

    fun iconNameForPlatform(platform: SgwPlatform?): String = when (platform) {
        null -> "ic_plat_all"
        SgwPlatform.GENESIS -> "ic_plat_genesis"
        SgwPlatform.MEGA_DRIVE -> "ic_plat_mega_drive"
        SgwPlatform.NOMAD -> "ic_plat_nomad"
        SgwPlatform.TERADRIVE -> "ic_plat_teradrive"
        SgwPlatform.SEGA_CD -> "ic_plat_sega_cd"
        SgwPlatform.MEGA_CD -> "ic_plat_mega_cd"
        SgwPlatform.SEGA_32X -> "ic_plat_sega_32x"
        SgwPlatform.MASTER_SYSTEM -> "ic_plat_master_system"
        SgwPlatform.MARK_III -> "ic_plat_mark_iii"
        SgwPlatform.GAME_GEAR -> "ic_plat_game_gear"
        SgwPlatform.SG_1000 -> "ic_plat_sg1000"
        SgwPlatform.SG_1000_II -> "ic_plat_sg1000_ii"
        SgwPlatform.SC_3000 -> "ic_plat_sc3000"
        SgwPlatform.PICO -> "ic_plat_pico"
        SgwPlatform.BEENA -> "ic_plat_beena"
        SgwPlatform.SYSTEM_E -> "ic_plat_system_e"
        SgwPlatform.SYSTEM_C -> "ic_plat_system_c"
        SgwPlatform.SYSTEM_C2 -> "ic_plat_system_c2"
        SgwPlatform.MEGA_TECH -> "ic_plat_mega_tech"
        SgwPlatform.MEGA_PLAY -> "ic_plat_mega_play"
    }

    @DrawableRes
    fun iconResForPlatform(platform: SgwPlatform?): Int = when (platform) {
        null -> R.drawable.ic_plat_all
        SgwPlatform.GENESIS -> R.drawable.ic_plat_genesis
        SgwPlatform.MEGA_DRIVE -> R.drawable.ic_plat_mega_drive
        SgwPlatform.NOMAD -> R.drawable.ic_plat_nomad
        SgwPlatform.TERADRIVE -> R.drawable.ic_plat_teradrive
        SgwPlatform.SEGA_CD -> R.drawable.ic_plat_sega_cd
        SgwPlatform.MEGA_CD -> R.drawable.ic_plat_mega_cd
        SgwPlatform.SEGA_32X -> R.drawable.ic_plat_sega_32x
        SgwPlatform.MASTER_SYSTEM -> R.drawable.ic_plat_master_system
        SgwPlatform.MARK_III -> R.drawable.ic_plat_mark_iii
        SgwPlatform.GAME_GEAR -> R.drawable.ic_plat_game_gear
        SgwPlatform.SG_1000 -> R.drawable.ic_plat_sg1000
        SgwPlatform.SG_1000_II -> R.drawable.ic_plat_sg1000_ii
        SgwPlatform.SC_3000 -> R.drawable.ic_plat_sc3000
        SgwPlatform.PICO -> R.drawable.ic_plat_pico
        SgwPlatform.BEENA -> R.drawable.ic_plat_beena
        SgwPlatform.SYSTEM_E -> R.drawable.ic_plat_system_e
        SgwPlatform.SYSTEM_C -> R.drawable.ic_plat_system_c
        SgwPlatform.SYSTEM_C2 -> R.drawable.ic_plat_system_c2
        SgwPlatform.MEGA_TECH -> R.drawable.ic_plat_mega_tech
        SgwPlatform.MEGA_PLAY -> R.drawable.ic_plat_mega_play
    }

    @DrawableRes
    fun iconResForTab(tab: SgwStoreTab): Int? = when (tab) {
        SgwStoreTab.ALL -> R.drawable.ic_plat_all
        SgwStoreTab.TRANSLATIONS -> R.drawable.ic_cat_translations
        SgwStoreTab.UPDATES -> null
        else -> tab.platform?.let(::iconResForPlatform)
    }
}
