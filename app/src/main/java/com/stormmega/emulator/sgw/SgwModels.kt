package com.stormmega.emulator.sgw

import android.net.Uri
import com.stormmega.emulator.model.ConsoleSystem
import com.stormmega.emulator.model.RomEntry
import kotlinx.serialization.Serializable
import ru.stormgames.mega.NativeCore

enum class SgwPlatform(
    val platformId: Int,
    val label: String,
    val linkedGroup: String,
    val queryApi: Boolean = true,
) {
    GENESIS(229, "Sega Genesis", "sega_md_genesis"),
    MEGA_DRIVE(608, "Sega Mega Drive", "sega_md_genesis"),
    NOMAD(241, "Sega Nomad", "sega_md_genesis"),
    TERADRIVE(258, "Sega TeraDrive", "sega_md_genesis"),
    SEGA_CD(235, "Sega CD", "sega_cd_megacd"),
    MEGA_CD(235, "Sega Mega-CD", "sega_cd_megacd", queryApi = false),
    SEGA_32X(224, "Sega 32X", "sega_32x"),
    MASTER_SYSTEM(234, "Sega Master System", "sega_sms_mk3"),
    MARK_III(234, "Sega Mark III", "sega_sms_mk3", queryApi = false),
    GAME_GEAR(228, "Sega Game Gear", "sega_game_gear"),
    SG_1000(248, "Sega SG-1000", "sega_sg1000"),
    SG_1000_II(249, "Sega SG-1000 II", "sega_sg1000_ii"),
    SC_3000(247, "Sega SC-3000", "sega_sc3000"),
    PICO(243, "Sega Pico", "sega_pico"),
    BEENA(518, "Sega Beena", "sega_beena"),
    SYSTEM_E(547, "Sega System E", "sega_system_e"),
    SYSTEM_C(256, "Sega System C", "sega_system_c"),
    SYSTEM_C2(257, "Sega System C2", "sega_system_c2"),
    MEGA_TECH(548, "Sega Mega-Tech", "sega_mega_tech"),
    MEGA_PLAY(549, "Sega Mega Play", "sega_mega_play");

    fun matchesLinkedGroup(other: SgwPlatform): Boolean = this == other || linkedGroup == other.linkedGroup

    fun toConsoleSystem(): ConsoleSystem = when (this) {
        GENESIS -> ConsoleSystem.GENESIS
        MEGA_DRIVE -> ConsoleSystem.MEGA_DRIVE
        NOMAD -> ConsoleSystem.NOMAD
        TERADRIVE -> ConsoleSystem.TERADRIVE
        SEGA_CD -> ConsoleSystem.SEGA_CD
        MEGA_CD -> ConsoleSystem.MEGA_CD
        SEGA_32X -> ConsoleSystem.SEGA_32X
        MASTER_SYSTEM -> ConsoleSystem.MASTER_SYSTEM
        MARK_III -> ConsoleSystem.MARK_III
        GAME_GEAR -> ConsoleSystem.GAME_GEAR
        SG_1000 -> ConsoleSystem.SG_1000
        SG_1000_II -> ConsoleSystem.SG_1000_II
        SC_3000 -> ConsoleSystem.SC_3000
        PICO -> ConsoleSystem.PICO
        BEENA -> ConsoleSystem.BEENA
        SYSTEM_E -> ConsoleSystem.SYSTEM_E
        SYSTEM_C -> ConsoleSystem.SYSTEM_C
        SYSTEM_C2 -> ConsoleSystem.SYSTEM_C2
        MEGA_TECH -> ConsoleSystem.MEGA_TECH
        MEGA_PLAY -> ConsoleSystem.MEGA_PLAY
    }

    fun matchesFilter(entry: SgwGameEntry): Boolean =
        entry.platform == this || entry.platform.linkedGroup == linkedGroup

    fun matchesPlatform(other: SgwPlatform): Boolean =
        other == this || other.linkedGroup == linkedGroup

    companion object {
        fun matchesFilter(filterPlatform: SgwPlatform?, entry: SgwGameEntry): Boolean =
            filterPlatform == null || filterPlatform.matchesFilter(entry)

        fun fromPlatformId(id: Int): SgwPlatform? =
            entries.firstOrNull { it.queryApi && it.platformId == id }
                ?: entries.firstOrNull { it.platformId == id }

        fun fromConsoleSystem(system: ConsoleSystem): SgwPlatform = when (system) {
            ConsoleSystem.GENESIS -> GENESIS
            ConsoleSystem.MEGA_DRIVE -> MEGA_DRIVE
            ConsoleSystem.NOMAD -> NOMAD
            ConsoleSystem.TERADRIVE -> TERADRIVE
            ConsoleSystem.SEGA_CD -> SEGA_CD
            ConsoleSystem.MEGA_CD -> MEGA_CD
            ConsoleSystem.SEGA_32X -> SEGA_32X
            ConsoleSystem.MASTER_SYSTEM -> MASTER_SYSTEM
            ConsoleSystem.MARK_III -> MARK_III
            ConsoleSystem.GAME_GEAR -> GAME_GEAR
            ConsoleSystem.SG_1000 -> SG_1000
            ConsoleSystem.SG_1000_II -> SG_1000_II
            ConsoleSystem.SC_3000 -> SC_3000
            ConsoleSystem.PICO -> PICO
            ConsoleSystem.BEENA -> BEENA
            ConsoleSystem.SYSTEM_E -> SYSTEM_E
            ConsoleSystem.SYSTEM_C -> SYSTEM_C
            ConsoleSystem.SYSTEM_C2 -> SYSTEM_C2
            ConsoleSystem.MEGA_TECH -> MEGA_TECH
            ConsoleSystem.MEGA_PLAY -> MEGA_PLAY
        }

        fun fromNativePlatform(platform: Int): SgwPlatform = when (platform) {
            NativeCore.PLATFORM_GENESIS -> GENESIS
            NativeCore.PLATFORM_MEGA_DRIVE -> MEGA_DRIVE
            NativeCore.PLATFORM_NOMAD -> NOMAD
            NativeCore.PLATFORM_TERADRIVE -> TERADRIVE
            NativeCore.PLATFORM_SEGA_CD -> SEGA_CD
            NativeCore.PLATFORM_MEGA_CD -> MEGA_CD
            NativeCore.PLATFORM_SEGA_32X -> SEGA_32X
            NativeCore.PLATFORM_MASTER_SYSTEM -> MASTER_SYSTEM
            NativeCore.PLATFORM_MARK_III -> MARK_III
            NativeCore.PLATFORM_GAME_GEAR -> GAME_GEAR
            NativeCore.PLATFORM_SG_1000 -> SG_1000
            NativeCore.PLATFORM_SG_1000_II -> SG_1000_II
            NativeCore.PLATFORM_SC_3000 -> SC_3000
            NativeCore.PLATFORM_PICO -> PICO
            NativeCore.PLATFORM_BEENA -> BEENA
            NativeCore.PLATFORM_SYSTEM_E -> SYSTEM_E
            NativeCore.PLATFORM_SYSTEM_C -> SYSTEM_C
            NativeCore.PLATFORM_SYSTEM_C2 -> SYSTEM_C2
            NativeCore.PLATFORM_MEGA_TECH, NativeCore.PLATFORM_SEGA_ARCADE -> MEGA_TECH
            NativeCore.PLATFORM_MEGA_PLAY -> MEGA_PLAY
            else -> MEGA_DRIVE
        }
    }
}

enum class SgwSourceKind {
    MAIN_CATALOG,
    TRANSLATION,
}

enum class SgwEntryStatus {
    NOT_INSTALLED,
    INSTALLED,
    UPDATE_AVAILABLE,
}

data class SgwTranslationRelease(
    val id: Int,
    val gameId: Int,
    val version: String,
    val translatorTeam: String,
    val notes: String,
    val fileUrl: String,
    val fileSizeBytes: Long,
    val updatedAt: String,
    val translationType: String? = null,
    val progress: Int? = null,
    val fileName: String? = null,
    val chdSha1: String? = null,
)

data class SgwGameEntry(
    val id: Int,
    val title: String,
    val normalizedTitle: String,
    val platform: SgwPlatform,
    val version: String,
    val releaseYear: Int?,
    val fileSizeBytes: Long,
    val coverUrl: String?,
    val downloadUrl: String,
    val fallbackDownloadUrl: String?,
    val sourceKind: SgwSourceKind,
    val hasTranslation: Boolean = false,
    val translatorTeam: String? = null,
    val translationReleaseId: Int? = null,
    val isStormTeam: Boolean = false,
    val regions: List<String> = emptyList(),
    val codeName: String? = null,
    val serialId: String? = null,
    val translationVersion: String? = null,
    val translationType: String? = null,
    val translationProgress: Int? = null,
    val translationNotes: String? = null,
    val fallbackDownloadUrls: List<String> = emptyList(),
    val md5: String? = null,
    val crc: String? = null,
    val chdSha1: String? = null,
    val fileName: String? = null,
    val gameVersion: String? = null,
) {
    val entryKey: String
        get() = "${platform.name}_${sourceKind.name}_${id}_${translationReleaseId ?: 0}"
}

data class SgwUpdateCandidate(
    val localRom: RomEntry,
    val localVersion: String?,
    val remoteEntry: SgwGameEntry,
    val updateReason: SgwUpdateReason,
)

enum class SgwUpdateReason {
    NEWER_VERSION,
    RUSSIAN_TRANSLATION_AVAILABLE,
    TRANSLATION_UPDATE,
}

data class SgwCatalogSnapshot(
    val gamesByPlatform: Map<SgwPlatform, List<SgwGameEntry>> = emptyMap(),
    val translations: List<SgwGameEntry> = emptyList(),
    val updates: List<SgwUpdateCandidate> = emptyList(),
    val fetchedAtEpochMs: Long = 0L,
    val errorMessage: String? = null,
) {
    fun gamesFor(platform: SgwPlatform): List<SgwGameEntry> {
        val direct = gamesByPlatform[platform].orEmpty()
        return if (direct.isNotEmpty()) direct
        else if (platform == SgwPlatform.MARK_III) gamesByPlatform[SgwPlatform.MASTER_SYSTEM].orEmpty()
        else emptyList()
    }

    val allMainGames: List<SgwGameEntry>
        get() = gamesByPlatform.values.flatten()
}

data class SgwDownloadProgress(
    val entryId: Int,
    val title: String,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val statusText: String,
    val isCompleted: Boolean = false,
    val isError: Boolean = false,
)

data class SgwReplaceResult(
    val success: Boolean,
    val newRomUri: Uri? = null,
    val newFileName: String? = null,
    val migratedSavesCount: Int = 0,
    val migratedStatesCount: Int = 0,
    val errorMessage: String? = null,
    val httpStatusCode: Int? = null,
)

@Serializable
data class SgwInstalledMeta(
    val uriString: String = "",
    val gameId: Int = 0,
    val releaseId: Int = 0,
    val platform: SgwPlatform? = null,
    val version: String = "",
    val translationVersion: String? = null,
    val internalBuild: Int = 0,
    val md5: String? = null,
    val crc32: String? = null,
    val isRussian: Boolean = false,
    val isTranslated: Boolean = false,
    val isStormTeam: Boolean = false,
    val translatorTeam: String? = null,
    val fileName: String = "",
    val regions: List<String> = emptyList(),
    val installedAtEpochMs: Long = 0L,
)
