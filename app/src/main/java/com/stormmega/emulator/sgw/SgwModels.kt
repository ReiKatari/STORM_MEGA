package com.stormmega.emulator.sgw

import android.net.Uri
import com.stormmega.emulator.model.ConsoleSystem
import com.stormmega.emulator.model.RomEntry
import kotlinx.serialization.Serializable
import ru.stormgames.mega.NativeCore

enum class SgwPlatform(
    val platformId: Int,
    val label: String,
    val queryApi: Boolean = true,
) {
    GENESIS(229, "Sega Genesis"),
    MEGA_DRIVE(608, "Sega Mega Drive"),
    SEGA_CD(235, "Sega CD / Mega-CD"),
    SEGA_32X(224, "Sega 32X"),
    MASTER_SYSTEM(234, "Sega Master System"),
    MARK_III(234, "Sega Mark III", queryApi = false),
    GAME_GEAR(228, "Sega Game Gear"),
    SG_1000(248, "Sega SG-1000 / II"),
    SC_3000(247, "Sega SC-3000"),
    PICO(243, "Sega Pico / Beena"),
    NOMAD(241, "Sega Nomad / TeraDrive"),
    SEGA_ARCADE(548, "Sega Arcade");

    fun toConsoleSystem(): ConsoleSystem = when (this) {
        GENESIS -> ConsoleSystem.GENESIS
        MEGA_DRIVE -> ConsoleSystem.MEGA_DRIVE
        SEGA_CD -> ConsoleSystem.SEGA_CD
        SEGA_32X -> ConsoleSystem.SEGA_32X
        MASTER_SYSTEM -> ConsoleSystem.MASTER_SYSTEM
        MARK_III -> ConsoleSystem.MARK_III
        GAME_GEAR -> ConsoleSystem.GAME_GEAR
        SG_1000 -> ConsoleSystem.SG_1000
        SC_3000 -> ConsoleSystem.SC_3000
        PICO -> ConsoleSystem.PICO
        NOMAD -> ConsoleSystem.NOMAD
        SEGA_ARCADE -> ConsoleSystem.SEGA_ARCADE
    }

    companion object {
        fun fromPlatformId(id: Int): SgwPlatform? = when (id) {
            249 -> SG_1000
            518 -> PICO
            258 -> NOMAD
            547, 549, 256, 257 -> SEGA_ARCADE
            else -> entries.firstOrNull { it.platformId == id }
        }

        fun fromConsoleSystem(system: ConsoleSystem): SgwPlatform = when (system) {
            ConsoleSystem.GENESIS -> GENESIS
            ConsoleSystem.MEGA_DRIVE -> MEGA_DRIVE
            ConsoleSystem.SEGA_CD -> SEGA_CD
            ConsoleSystem.SEGA_32X -> SEGA_32X
            ConsoleSystem.MASTER_SYSTEM -> MASTER_SYSTEM
            ConsoleSystem.MARK_III -> MARK_III
            ConsoleSystem.GAME_GEAR -> GAME_GEAR
            ConsoleSystem.SG_1000 -> SG_1000
            ConsoleSystem.SC_3000 -> SC_3000
            ConsoleSystem.PICO -> PICO
            ConsoleSystem.NOMAD -> NOMAD
            ConsoleSystem.SEGA_ARCADE -> SEGA_ARCADE
        }

        fun fromNativePlatform(platform: Int): SgwPlatform = when (platform) {
            NativeCore.PLATFORM_GENESIS -> GENESIS
            NativeCore.PLATFORM_MEGA_DRIVE -> MEGA_DRIVE
            NativeCore.PLATFORM_SEGA_CD -> SEGA_CD
            NativeCore.PLATFORM_SEGA_32X -> SEGA_32X
            NativeCore.PLATFORM_MASTER_SYSTEM -> MASTER_SYSTEM
            NativeCore.PLATFORM_MARK_III -> MARK_III
            NativeCore.PLATFORM_GAME_GEAR -> GAME_GEAR
            NativeCore.PLATFORM_SG_1000 -> SG_1000
            NativeCore.PLATFORM_SC_3000 -> SC_3000
            NativeCore.PLATFORM_PICO -> PICO
            NativeCore.PLATFORM_NOMAD -> NOMAD
            NativeCore.PLATFORM_SEGA_ARCADE -> SEGA_ARCADE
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
