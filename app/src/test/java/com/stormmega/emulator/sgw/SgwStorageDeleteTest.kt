package com.stormmega.emulator.sgw

import com.stormmega.emulator.data.RomDeleteStatus
import com.stormmega.emulator.data.RomDeletionHelper
import com.stormmega.emulator.model.RomEntry
import com.stormmega.emulator.ui.sgw.SgwPlatformIcons
import com.stormmega.emulator.utils.RemovableStorageHelper
import com.stormmega.emulator.utils.StorageVolumeKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.stormgames.mega.NativeCore
import java.io.File
import java.nio.file.Files

class SgwStorageDeleteTest {

    private fun resolveRepoRoot(): File {
        var cur: File? = File(".").canonicalFile
        while (cur != null) {
            if (File(cur, "app/src/main/res/values/strings.xml").isFile) return cur
            cur = cur.parentFile
        }
        error("Could not locate STORM MEGA repository root")
    }

    @Test
    fun sgwPlatformIconsCoverAllPlatformsAndAssetsExist() {
        val root = resolveRepoRoot()
        val androidDir = File(root, "app/src/main/res/drawable-nodpi")

        assertEquals("ic_plat_all", SgwPlatformIcons.iconNameForPlatform(null))
        assertTrue(File(androidDir, "ic_plat_all.png").isFile)

        SgwPlatform.entries.forEach { plat ->
            val iconName = SgwPlatformIcons.iconNameForPlatform(plat)
            assertTrue("Icon name must start with ic_plat_ for $plat", iconName.startsWith("ic_plat_"))
            assertTrue("Missing Android drawable $iconName.png", File(androidDir, "$iconName.png").isFile)
        }
        assertTrue(File(root, "windows/assets/icon.png").isFile)
        val winAppJs = File(root, "windows/ui/app.js").readText(Charsets.UTF_8)
        assertTrue(winAppJs.contains("const ICON = {"))
        assertTrue(winAppJs.contains("sgwPlatform"))
        val winSgw = File(root, "windows/src/sgw.rs").readText(Charsets.UTF_8)
        assertTrue(winSgw.contains("https://stormgamesworld.ru"))
    }

    private fun makeRom(
        uriString: String,
        fileName: String,
        internalTitle: String,
        platform: Int,
        gameCode: String = "",
        region: String = "World",
        crc32: Long = 0L,
        md5: String = "",
        romSize: Long = 1024L,
        hwFlags: Int = 0,
        isCloudSgw: Boolean = false,
        sgwGameId: Int = 0,
    ) = RomEntry(
        uriString = uriString,
        fileName = fileName,
        internalTitle = internalTitle,
        platform = platform,
        gameCode = gameCode,
        region = region,
        crc32 = crc32,
        md5 = md5,
        romSize = romSize,
        hwFlags = hwFlags,
        isCloudSgw = isCloudSgw,
        sgwGameId = sgwGameId,
    )

    @Test
    fun deleteHelperDeletesLocalFileAndCueTracksAndBlocksCloudSgw() {
        val tempDir = Files.createTempDirectory("storm_mega_del_test").toFile()
        try {
            val romFile = File(tempDir, "Sonic.md").apply { writeBytes(ByteArray(1024) { 0x55 }) }
            val localRom = makeRom(
                uriString = romFile.toURI().toString(),
                fileName = romFile.name,
                internalTitle = "Sonic",
                platform = NativeCore.PLATFORM_MEGA_DRIVE,
            )
            val res = RomDeletionHelper.deleteLocalFileEntry(localRom)
            assertEquals(RomDeleteStatus.DELETED, res.status)
            assertEquals(1, res.deletedFilesCount)
            assertFalse("Local ROM file must be removed", romFile.exists())

            val binTrack = File(tempDir, "Disc1.bin").apply { writeBytes(ByteArray(512) { 1 }) }
            val sharedTrack = File(tempDir, "SharedAudio.bin").apply { writeBytes(ByteArray(512) { 2 }) }
            val cueFile = File(tempDir, "GameA.cue").apply {
                writeText("FILE \"Disc1.bin\" BINARY\nFILE \"SharedAudio.bin\" BINARY\n")
            }
            File(tempDir, "GameB.cue").apply {
                writeText("FILE \"SharedAudio.bin\" BINARY\n")
            }
            val cueRom = makeRom(
                uriString = cueFile.toURI().toString(),
                fileName = cueFile.name,
                internalTitle = "GameA",
                platform = NativeCore.PLATFORM_SEGA_CD,
            )
            val cueRes = RomDeletionHelper.deleteLocalFileEntry(cueRom)
            assertEquals(RomDeleteStatus.DELETED, cueRes.status)
            assertFalse(cueFile.exists())
            assertFalse("Unshared CUE track must be deleted", binTrack.exists())
            assertTrue("Shared CUE track must be preserved", sharedTrack.exists())

            val cloudRom = makeRom(
                uriString = "sgw://game/mega_drive/42/0",
                fileName = "CloudGame.md",
                internalTitle = "CloudGame",
                platform = NativeCore.PLATFORM_MEGA_DRIVE,
                isCloudSgw = true,
                sgwGameId = 42,
            )
            val cloudRes = RomDeletionHelper.deleteLocalFileEntry(cloudRom)
            assertEquals(RomDeleteStatus.BLOCKED_CLOUD, cloudRes.status)
            assertEquals(0, cloudRes.deletedFilesCount)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun removableStorageHandlesNullUuidAndPreservesUnreachableFolders() {
        val keyFromMedia = RemovableStorageHelper.resolveVolumeKey(
            uuid = null,
            mediaStoreVolumeName = "usb_otg_exfat",
            directoryPath = "/storage/USB1",
            description = "USB Drive",
            fallbackIndex = 1,
        )
        assertEquals("usb_otg_exfat", keyFromMedia)

        val keyFromFallback = RemovableStorageHelper.resolveVolumeKey(
            uuid = null,
            mediaStoreVolumeName = null,
            directoryPath = null,
            description = "Samsung USB OTG",
            fallbackIndex = 2,
        )
        assertTrue("Synthetic key must be non-blank", keyFromFallback.startsWith("usb_"))
        assertEquals(StorageVolumeKind.USB_OTG, RemovableStorageHelper.classifyVolumeKind("USB Mass Storage", "/mnt/usb"))
        assertEquals(StorageVolumeKind.MICRO_SD, RemovableStorageHelper.classifyVolumeKind("SD Card", "/storage/1234-5678"))

        val unreachableSaf = listOf("content://com.android.externalstorage.documents/tree/ABCD-1234%3ARoms")
        val safChild = "content://com.android.externalstorage.documents/tree/ABCD-1234%3ARoms/document/ABCD-1234%3ARoms%2FSonic.md"
        val otherSaf = "content://com.android.externalstorage.documents/tree/primary%3ARoms/document/primary%3ARoms%2FAladdin.md"
        assertTrue(RomDeletionHelper.belongsToUnreachableFolder(safChild, unreachableSaf))
        assertFalse(RomDeletionHelper.belongsToUnreachableFolder(otherSaf, unreachableSaf))

        val unreachableLocal = listOf("file:///storage/USB1/ROMS")
        assertTrue(RomDeletionHelper.belongsToUnreachableFolder("file:///storage/USB1/ROMS/Sub/Game.md", unreachableLocal))
        assertFalse(RomDeletionHelper.belongsToUnreachableFolder("file:///storage/emulated/0/ROMS/Game.md", unreachableLocal))
    }

    @Test
    fun sgwDirectPlayMergesCloudItemsAndEvictsLruStreamCache() {
        val localSonic = makeRom(
            uriString = "file:///roms/Sonic.md",
            fileName = "Sonic the Hedgehog.md",
            internalTitle = "Sonic the Hedgehog",
            platform = NativeCore.PLATFORM_MEGA_DRIVE,
            md5 = "11111111111111111111111111111111",
        )
        val installedMeta = mapOf(
            localSonic.uriString to SgwInstalledMeta(
                gameId = 10,
                platform = SgwPlatform.MEGA_DRIVE,
                version = "1.0",
                isTranslated = false,
                md5 = localSonic.md5,
            ),
        )
        val catalog = listOf(
            SgwGameEntry(
                id = 10,
                title = "Sonic the Hedgehog",
                normalizedTitle = "sonic the hedgehog",
                platform = SgwPlatform.MEGA_DRIVE,
                version = "1.0",
                releaseYear = 1991,
                fileSizeBytes = 512_000L,
                coverUrl = "https://stormgamesworld.ru/covers/10.png",
                downloadUrl = "https://stormgamesworld.ru/api/games/10/download",
                fallbackDownloadUrl = null,
                sourceKind = SgwSourceKind.MAIN_CATALOG,
                hasTranslation = false,
                translatorTeam = null,
            ),
            SgwGameEntry(
                id = 20,
                title = "Streets of Rage 2",
                normalizedTitle = "streets of rage 2",
                platform = SgwPlatform.MEGA_DRIVE,
                version = "1.0",
                releaseYear = 1992,
                fileSizeBytes = 2_097_152L,
                coverUrl = "https://stormgamesworld.ru/covers/20.png",
                downloadUrl = "https://stormgamesworld.ru/api/games/20/download",
                fallbackDownloadUrl = null,
                sourceKind = SgwSourceKind.TRANSLATION,
                hasTranslation = true,
                translatorTeam = "STORM TEAM",
                translationReleaseId = 7,
                isStormTeam = true,
            ),
        )

        val disabled = SgwDirectPlayManager.mergeCatalogWithLocalRoms(
            localRoms = listOf(localSonic),
            catalogEntries = catalog,
            installedMetaByUri = installedMeta,
            directPlayEnabled = false,
        )
        assertEquals(1, disabled.size)

        val enabled = SgwDirectPlayManager.mergeCatalogWithLocalRoms(
            localRoms = listOf(localSonic),
            catalogEntries = catalog,
            installedMetaByUri = installedMeta,
            directPlayEnabled = true,
            cloudFavoriteUris = setOf("sgw://game/mega_drive/20/7"),
        )
        assertEquals("Installed SGW game must deduplicate; only cloud game 20 added", 2, enabled.size)
        val cloud = enabled.first { it.isCloudSgw }
        assertEquals(20, cloud.sgwGameId)
        assertTrue(cloud.isFavorite)
        assertTrue(cloud.sgwIsStormTeam)
        assertEquals("RUS", cloud.region)

        val cacheRoot = Files.createTempDirectory("storm_mega_lru_test").toFile()
        try {
            val oldDir = File(cacheRoot, "2_100_0").apply { mkdirs() }
            File(oldDir, "old.md").writeBytes(ByteArray(600))
            oldDir.setLastModified(1_000_000L)

            val midDir = File(cacheRoot, "2_101_0").apply { mkdirs() }
            File(midDir, "mid.md").writeBytes(ByteArray(600))
            midDir.setLastModified(2_000_000L)

            val keepDir = File(cacheRoot, "2_102_0").apply { mkdirs() }
            File(keepDir, "new.md").writeBytes(ByteArray(600))
            keepDir.setLastModified(3_000_000L)

            val evicted = SgwDirectPlayManager.trimStreamCache(cacheRoot, maxBytes = 1000L, keepDir = keepDir)
            assertEquals(2, evicted)
            assertFalse(oldDir.exists())
            assertFalse(midDir.exists())
            assertTrue("Protected keepDir must survive eviction", keepDir.exists())
        } finally {
            cacheRoot.deleteRecursively()
        }
    }
}
