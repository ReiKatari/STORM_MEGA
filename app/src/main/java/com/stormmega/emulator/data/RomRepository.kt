package com.stormmega.emulator.data

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.documentfile.provider.DocumentFile
import com.stormmega.emulator.R
import com.stormmega.emulator.StormMegaApplication
import com.stormmega.emulator.model.ArcadeTitleResolver
import com.stormmega.emulator.model.RomEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.stormgames.mega.NativeCore
import java.io.File
import java.security.MessageDigest
import java.util.Locale

object RomRepository {
    val ROM_EXTENSIONS = setOf(
        "md", "gen", "smd", "bin", "32x",
        "chd", "cue", "iso", "m3u",
        "sms", "gg", "sg", "sc", "pico", "bna",
    )
    private val DISC_EXTENSIONS = setOf("chd", "cue", "iso", "m3u")
    private val ARCHIVE_EXTENSIONS = setOf("zip", "7z")
    private val GENERIC_ROM_BASENAMES = setOf(
        "disc", "disk", "cd", "cd1", "cd2", "disc1", "disc2", "disk1", "disk2",
        "game", "rom", "image", "iso", "track01", "track 01", "track1", "track 1",
        "data", "sega", "segacd", "megacd", "default", "main", "boot", "title",
    )
    private val GENERIC_PARENT_FOLDERS = setOf(
        "roms", "rom", "games", "game", "sega", "sega cd", "segacd", "mega cd",
        "mega-cd", "cd", "iso", "chd", "chds", "cue", "bin", "disc", "disk",
        "download", "downloads", "0", "primary", "emulated", "storage", "tree", "document", "root",
    )
    private val AUTO_DISCOVERY_SUBDIRS = listOf(
        "SEGA/Genesis",
        "SEGA/Mega Drive",
        "SEGA/Sega CD",
        "SEGA/Sega 32X",
        "SEGA/Master System",
        "SEGA/Mark III",
        "SEGA/Game Gear",
        "SEGA/SG-1000",
        "SEGA/SC-3000",
        "SEGA/Pico",
        "SEGA/Nomad",
        "SEGA/Arcade",
        "CONSOLES/Sega Genesis",
        "CONSOLES/Sega Mega Drive",
        "CONSOLES/Sega CD",
        "CONSOLES/Sega 32X",
        "CONSOLES/Sega Master System",
        "CONSOLES/Sega Mark III",
        "CONSOLES/Sega SG-1000",
        "CONSOLES/Sega SC-3000",
        "CONSOLES/Sega Mega-CD",
        "CONSOLES/Sega SG-1000 II",
        "CONSOLES/Sega Pico",
        "CONSOLES/Sega Beena",
        "CONSOLES/Sega TeraDrive",
        "HANDHELDS/Sega Game Gear",
        "HANDHELDS/Sega Nomad",
        "ARCADES/Sega Arcade",
        "ARCADES/Sega System E",
        "ARCADES/Sega System C",
        "ARCADES/Sega System C2",
        "ARCADES/Sega Mega-Tech",
        "ARCADES/Sega Mega Play",
    )
    private val VALID_PLATFORMS = setOf(
        NativeCore.PLATFORM_GENESIS,
        NativeCore.PLATFORM_MEGA_DRIVE,
        NativeCore.PLATFORM_SEGA_CD,
        NativeCore.PLATFORM_SEGA_32X,
        NativeCore.PLATFORM_MASTER_SYSTEM,
        NativeCore.PLATFORM_MARK_III,
        NativeCore.PLATFORM_GAME_GEAR,
        NativeCore.PLATFORM_SG_1000,
        NativeCore.PLATFORM_SC_3000,
        NativeCore.PLATFORM_PICO,
        NativeCore.PLATFORM_NOMAD,
        NativeCore.PLATFORM_SEGA_ARCADE,
        NativeCore.PLATFORM_MEGA_CD,
        NativeCore.PLATFORM_SG_1000_II,
        NativeCore.PLATFORM_BEENA,
        NativeCore.PLATFORM_TERADRIVE,
        NativeCore.PLATFORM_SYSTEM_E,
        NativeCore.PLATFORM_SYSTEM_C,
        NativeCore.PLATFORM_SYSTEM_C2,
        NativeCore.PLATFORM_MEGA_TECH,
        NativeCore.PLATFORM_MEGA_PLAY,
    )

    fun getDefaultFallbackRomsDir(context: Context): File =
        File(context.getExternalFilesDir(null) ?: context.filesDir, "roms").apply { mkdirs() }

    fun hasLocalFallbackRoms(context: Context): Boolean {
        val dir = File(context.getExternalFilesDir(null) ?: context.filesDir, "roms")
        if (!dir.isDirectory) return false
        return dir.listFiles()?.any { f ->
            f.isFile && f.extension.lowercase(Locale.ROOT) in (ROM_EXTENSIONS + ARCHIVE_EXTENSIONS)
        } == true
    }

    private fun resolveFolderPlatformOverride(folderHint: String?, detected: Int): Int {
        val low = folderHint?.lowercase(Locale.ROOT).orEmpty()
        if (low.isBlank()) return detected
        return when {
            "sega nomad" in low || "/nomad" in low -> NativeCore.PLATFORM_NOMAD
            "teradrive" in low || "tera drive" in low -> NativeCore.PLATFORM_TERADRIVE
            "mega play" in low || "megaplay" in low || "mega-play" in low -> NativeCore.PLATFORM_MEGA_PLAY
            "mega-tech" in low || "megatech" in low || "mega tech" in low || "sega arcade" in low -> NativeCore.PLATFORM_MEGA_TECH
            "system c2" in low || "system-c2" in low || "system_c2" in low -> NativeCore.PLATFORM_SYSTEM_C2
            "system c" in low || "system-c" in low || "system_c" in low -> NativeCore.PLATFORM_SYSTEM_C
            "system e" in low || "system-e" in low || "system_e" in low -> NativeCore.PLATFORM_SYSTEM_E
            "mark iii" in low || "mark_iii" in low || "mark-iii" in low -> NativeCore.PLATFORM_MARK_III
            "master system" in low -> NativeCore.PLATFORM_MASTER_SYSTEM
            "sg-1000 ii" in low || "sg1000 ii" in low || "sg-1000 2" in low -> NativeCore.PLATFORM_SG_1000_II
            "sg-1000" in low || "sg1000" in low -> NativeCore.PLATFORM_SG_1000
            "sc-3000" in low || "sc3000" in low -> NativeCore.PLATFORM_SC_3000
            "beena" in low -> NativeCore.PLATFORM_BEENA
            "sega pico" in low || "/pico" in low -> NativeCore.PLATFORM_PICO
            "mega drive" in low || "megadrive" in low -> NativeCore.PLATFORM_MEGA_DRIVE
            "genesis" in low -> NativeCore.PLATFORM_GENESIS
            "mega-cd" in low || "mega_cd" in low || "mega cd" in low || "megacd" in low -> NativeCore.PLATFORM_MEGA_CD
            "sega cd" in low || "segacd" in low -> NativeCore.PLATFORM_SEGA_CD
            "32x" in low -> NativeCore.PLATFORM_SEGA_32X
            "game gear" in low || "gamegear" in low -> NativeCore.PLATFORM_GAME_GEAR
            else -> detected
        }
    }

    fun getAutoDiscoveredDirs(): List<File> {
        val gamesRoots = buildList {
            add(File("/storage/emulated/0/Games"))
            add(File("/storage/emulated/0/GAMES"))
            runCatching { Environment.getExternalStorageDirectory() }.getOrNull()?.let { ext ->
                add(File(ext, "Games"))
                add(File(ext, "GAMES"))
            }
        }.distinctBy { runCatching { it.canonicalPath }.getOrDefault(it.absolutePath).lowercase(Locale.ROOT) }

        val out = mutableListOf<File>()
        val seenPaths = HashSet<String>()
        for (root in gamesRoots) {
            if (!root.isDirectory || !root.canRead()) continue
            for (rel in AUTO_DISCOVERY_SUBDIRS) {
                val dir = File(root, rel)
                if (dir.isDirectory && dir.canRead()) {
                    val key = runCatching { dir.canonicalPath }.getOrDefault(dir.absolutePath).lowercase(Locale.ROOT)
                    if (seenPaths.add(key)) out.add(dir)
                }
            }
        }
        return out
    }

    fun hasAnyScanSource(context: Context): Boolean =
        MegaPrefs.getRomFolders().isNotEmpty() ||
            hasLocalFallbackRoms(context) ||
            getAutoDiscoveredDirs().isNotEmpty()

    suspend fun scanFolders(context: Context, forceRescan: Boolean = false): List<RomEntry> = withContext(Dispatchers.IO) {
        val cachedRoms = MegaPrefs.getCachedRoms()
        val existingByUri = cachedRoms.associateBy { it.uriString }
        val result = mutableListOf<RomEntry>()
        val folders = MegaPrefs.getRomFolders()
        val scannedLocalDirKeys = HashSet<String>()
        val unreachableFolders = mutableListOf<String>()

        for (folderStr in folders) {
            val treeUri = runCatching { Uri.parse(folderStr) }.getOrNull()
            if (treeUri == null) {
                unreachableFolders.add(folderStr)
                continue
            }
            if (treeUri.scheme == "file" || treeUri.scheme == null) {
                val dir = treeUri.path?.let { File(it) }
                if (dir != null && dir.isDirectory && dir.canRead()) {
                    val canonical = runCatching { dir.canonicalPath }.getOrDefault(dir.absolutePath)
                    if (scannedLocalDirKeys.add(canonical)) {
                        scanLocalDir(context, dir, existingByUri, result, depth = 0, forceRescan = forceRescan)
                    }
                } else {
                    unreachableFolders.add(folderStr)
                }
                continue
            }
            val rootDoc = runCatching { DocumentFile.fromTreeUri(context, treeUri) }.getOrNull()
            if (rootDoc == null || !rootDoc.exists() || !rootDoc.isDirectory) {
                unreachableFolders.add(folderStr)
                continue
            }
            val ok = scanDocumentDir(context, rootDoc, existingByUri, result, depth = 0, forceRescan = forceRescan)
            if (!ok) {
                unreachableFolders.add(folderStr)
            }
        }

        val fallbackDir = File(context.getExternalFilesDir(null) ?: context.filesDir, "roms")
        if (fallbackDir.isDirectory && fallbackDir.canRead()) {
            val canonical = runCatching { fallbackDir.canonicalPath }.getOrDefault(fallbackDir.absolutePath)
            if (scannedLocalDirKeys.add(canonical)) {
                scanLocalDir(context, fallbackDir, existingByUri, result, depth = 0, forceRescan = forceRescan)
            }
        }

        for (autoDir in getAutoDiscoveredDirs()) {
            val canonical = runCatching { autoDir.canonicalPath }.getOrDefault(autoDir.absolutePath)
            if (scannedLocalDirKeys.add(canonical)) {
                scanLocalDir(context, autoDir, existingByUri, result, depth = 0, forceRescan = forceRescan)
            }
        }

        if (unreachableFolders.isNotEmpty()) {
            for (prev in cachedRoms) {
                if (RomDeletionHelper.belongsToUnreachableFolder(prev.uriString, unreachableFolders)) {
                    result.add(prev)
                }
            }
        }

        val seenUris = HashSet<String>(result.size)
        val seenPhysicalKeys = HashSet<String>(result.size)
        val deduped = ArrayList<RomEntry>(result.size)
        for (entry in result) {
            if (!seenUris.add(entry.uriString)) continue
            val physicalKey = resolvePhysicalPathKey(entry.uriString)
            if (physicalKey != null && !seenPhysicalKeys.add(physicalKey)) continue
            deduped.add(entry)
        }
        MegaPrefs.saveCachedRoms(deduped)
        deduped
    }

    private fun resolvePhysicalPathKey(uriString: String): String? {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return null
        if (uri.scheme == "file") {
            val p = uri.path ?: return null
            return runCatching { File(p).canonicalPath }.getOrDefault(p)
        }
        if (uri.scheme == "content" && uri.authority == "com.android.externalstorage.documents") {
            val docId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull() ?: return null
            if (docId.startsWith("primary:")) {
                val rel = docId.removePrefix("primary:").trimStart('/')
                val f = File("/storage/emulated/0", rel)
                return runCatching { f.canonicalPath }.getOrDefault(f.absolutePath)
            }
        }
        return null
    }

    private fun scanLocalDir(
        context: Context,
        dir: File,
        existingByUri: Map<String, RomEntry>,
        out: MutableList<RomEntry>,
        depth: Int,
        forceRescan: Boolean,
    ) {
        if (depth > 8) return
        val children = dir.listFiles() ?: return
        // Pass 1: collect .cue / .m3u referenced tracks to hide companion .bin/.iso/.wav files
        val hiddenTracks = RomArchiveHelper.collectHiddenTrackNamesLocal(children)

        // Pass 2: inspect visible ROMs and recurse subdirectories
        for (child in children) {
            if (child.isDirectory) {
                scanLocalDir(context, child, existingByUri, out, depth + 1, forceRescan)
                continue
            }
            val name = child.name
            if (name.lowercase(Locale.ROOT) in hiddenTracks) continue
            val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
            if (ext !in ROM_EXTENSIONS && ext !in ARCHIVE_EXTENSIONS) continue

            val uri = Uri.fromFile(child)
            val uriStr = uri.toString()
            val isArchive = ext in ARCHIVE_EXTENSIONS
            val childSize = child.length()
            val folderHint = child.parentFile?.absolutePath ?: dir.absolutePath
            val prev = existingByUri[uriStr]
            if (!forceRescan && prev != null && prev.platform in VALID_PLATFORMS && prev.md5.isNotBlank() && !isGenericRomTitle(prev.internalTitle) &&
                (isArchive || childSize <= 0L || prev.romSize == childSize)
            ) {
                val fixedPlat = resolveFolderPlatformOverride(folderHint, prev.platform)
                out.add(if (fixedPlat != prev.platform) prev.copy(platform = fixedPlat) else prev)
                continue
            }
            val inspected = inspectUri(context, uri, name, folderHint)?.let { fresh ->
                mergePrevUserMetadata(fresh, prev)
            }
            if (inspected != null) out.add(inspected)
        }
    }

    private fun scanDocumentDir(
        context: Context,
        dir: DocumentFile,
        existingByUri: Map<String, RomEntry>,
        out: MutableList<RomEntry>,
        depth: Int,
        forceRescan: Boolean,
    ): Boolean {
        if (depth > 8) return true
        val children = runCatching { dir.listFiles() }.getOrNull() ?: return false
        // Pass 1: collect .cue / .m3u referenced tracks to hide companion .bin/.iso/.wav files
        val hiddenTracks = RomArchiveHelper.collectHiddenTrackNamesDocument(context, children)

        // Pass 2: inspect visible ROMs and recurse subdirectories
        for (child in children) {
            val childName = child.name ?: continue
            if (child.isDirectory) {
                scanDocumentDir(context, child, existingByUri, out, depth + 1, forceRescan)
                continue
            }
            if (childName.lowercase(Locale.ROOT) in hiddenTracks) continue
            val ext = childName.substringAfterLast('.', "").lowercase(Locale.ROOT)
            if (ext !in ROM_EXTENSIONS && ext !in ARCHIVE_EXTENSIONS) continue

            val uriStr = child.uri.toString()
            val isArchive = ext in ARCHIVE_EXTENSIONS
            val childSize = child.length()
            val folderHint = dir.name ?: child.uri.path
            val prev = existingByUri[uriStr]
            if (!forceRescan && prev != null && prev.platform in VALID_PLATFORMS && prev.md5.isNotBlank() && !isGenericRomTitle(prev.internalTitle) &&
                (isArchive || childSize <= 0L || prev.romSize == childSize)
            ) {
                val fixedPlat = resolveFolderPlatformOverride(folderHint, prev.platform)
                out.add(if (fixedPlat != prev.platform) prev.copy(platform = fixedPlat) else prev)
                continue
            }

            val inspected = inspectUri(context, child.uri, childName, folderHint)?.let { fresh ->
                mergePrevUserMetadata(fresh, prev)
            }
            if (inspected != null) out.add(inspected)
        }
        return true
    }

    private fun mergePrevUserMetadata(fresh: RomEntry, prev: RomEntry?): RomEntry {
        if (prev == null) return fresh
        return fresh.copy(
            isFavorite = prev.isFavorite,
            coreOverride = prev.coreOverride,
            softPatchUri = prev.softPatchUri,
            customName = prev.customName,
            lastPlayedEpochMs = prev.lastPlayedEpochMs,
            totalPlaySeconds = prev.totalPlaySeconds,
        )
    }

    fun inspectUri(
        context: Context,
        uri: Uri,
        fileNameHint: String? = null,
        folderHint: String? = null,
    ): RomEntry? {
        val effectiveFolderHint = folderHint ?: uri.path
        val name = fileNameHint ?: resolveFileName(context, uri)
        val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)

        if (ext in DISC_EXTENSIONS) {
            val physical = RomArchiveHelper.resolvePhysicalFile(context, uri)
            val fileLen = physical?.length() ?: RomArchiveHelper.resolveSafFileSize(context, uri)
            val raHash = physical?.let { f ->
                runCatching { NativeCore.nativeComputeRaHash(f.absolutePath, NativeCore.PLATFORM_SEGA_CD) }.getOrNull()
            }.orEmpty()
            val chdSha1Hex = if (ext == "chd" && physical != null) readChdV5Sha1(physical).orEmpty() else ""
            val md5Hex = raHash.ifBlank {
                MessageDigest.getInstance("MD5").digest(name.toByteArray()).joinToString("") { "%02x".format(it) }
            }
            val discPlatform = resolveFolderPlatformOverride(effectiveFolderHint, NativeCore.PLATFORM_SEGA_CD)
            return RomEntry(
                uriString = uri.toString(),
                fileName = name,
                internalTitle = resolveGenericRomTitle(name, uri, effectiveFolderHint),
                platform = discPlatform,
                gameCode = "",
                region = resolveNormalizedRomRegion("WW", name),
                crc32 = 0L,
                md5 = md5Hex,
                chdSha1 = chdSha1Hex,
                romSize = fileLen,
                hwFlags = NativeCore.HW_CD or NativeCore.HW_6BTN,
            )
        }

        val arcadeKnownPlatform = if (ext == "zip") ArcadeTitleResolver.detectArcadePlatform(name) else null
        val romBytesPair = runCatching {
            RomArchiveHelper.extractRomBytesForInspect(context, uri, name, ext, ROM_EXTENSIONS)
        }.getOrNull()

        if (romBytesPair == null) {
            if (arcadeKnownPlatform != null) {
                val fileLen = RomArchiveHelper.resolveSafFileSize(context, uri)
                val md5Hex = MessageDigest.getInstance("MD5").digest(name.toByteArray())
                    .joinToString("") { "%02x".format(it) }
                return RomEntry(
                    uriString = uri.toString(),
                    fileName = name,
                    internalTitle = ArcadeTitleResolver.resolveOrNull(name) ?: resolveGenericRomTitle(name, uri, effectiveFolderHint),
                    platform = resolveFolderPlatformOverride(effectiveFolderHint, arcadeKnownPlatform),
                    gameCode = "",
                    region = resolveNormalizedRomRegion("WW", name),
                    crc32 = 0L,
                    md5 = md5Hex,
                    romSize = fileLen,
                    hwFlags = NativeCore.HW_6BTN,
                )
            }
            return null
        }

        val (bytes, innerName) = romBytesPair
        val info = runCatching { NativeCore.inspectRomBuffer(bytes, innerName) }.getOrNull()
        val basePlatform = when {
            arcadeKnownPlatform != null -> arcadeKnownPlatform
            info != null && info.platform != NativeCore.PLATFORM_NONE -> info.platform
            else -> return null
        }

        val resolvedPlatform = when {
            ext == "zip" && basePlatform !in listOf(
                NativeCore.PLATFORM_SEGA_32X,
                NativeCore.PLATFORM_GAME_GEAR,
                NativeCore.PLATFORM_MASTER_SYSTEM,
                NativeCore.PLATFORM_MARK_III,
                NativeCore.PLATFORM_SG_1000,
                NativeCore.PLATFORM_SC_3000,
                NativeCore.PLATFORM_PICO,
            ) -> {
                val lowName = name.lowercase(Locale.ROOT)
                when {
                    "megaplay" in lowName || "mega play" in lowName || "mega-play" in lowName -> NativeCore.PLATFORM_MEGA_PLAY
                    "megatech" in lowName || "mega-tech" in lowName || "mega tech" in lowName -> NativeCore.PLATFORM_MEGA_TECH
                    "system c2" in lowName || "system-c2" in lowName || "system_c2" in lowName -> NativeCore.PLATFORM_SYSTEM_C2
                    "system c" in lowName || "system-c" in lowName || "system_c" in lowName -> NativeCore.PLATFORM_SYSTEM_C
                    "system e" in lowName || "system-e" in lowName || "system_e" in lowName -> NativeCore.PLATFORM_SYSTEM_E
                    "arcade" in lowName -> NativeCore.PLATFORM_MEGA_TECH
                    else -> basePlatform
                }
            }
            else -> basePlatform
        }.let { base -> resolveFolderPlatformOverride(effectiveFolderHint, base) }

        val fallbackMd5 = if (info == null || info.md5.isBlank()) {
            MessageDigest.getInstance("MD5").digest(bytes).joinToString("") { "%02x".format(it) }
        } else {
            info.md5
        }

        return RomEntry(
            uriString = uri.toString(),
            fileName = name,
            internalTitle = info?.title?.takeIf { it.isNotBlank() && !isGenericRomTitle(it) } ?: resolveGenericRomTitle(name, uri, effectiveFolderHint),
            platform = resolvedPlatform,
            gameCode = info?.gameCode.orEmpty(),
            region = resolveNormalizedRomRegion(info?.region.orEmpty(), name),
            crc32 = info?.crc32 ?: 0L,
            md5 = fallbackMd5,
            romSize = info?.romSize?.takeIf { it > 0L } ?: bytes.size.toLong(),
            hwFlags = info?.hwFlags ?: 0,
        )
    }

    internal fun isGenericRomTitle(rawTitle: String): Boolean {
        val trimmed = rawTitle.trim()
        if (trimmed.isBlank()) return true
        val ext = trimmed.substringAfterLast('.', "").lowercase(Locale.ROOT)
        val noExt = if ('.' in trimmed && ext in (ROM_EXTENSIONS + ARCHIVE_EXTENSIONS + setOf("gdi"))) trimmed.substringBeforeLast('.') else trimmed
        val norm = noExt.replace('_', ' ').replace('-', ' ').replace(Regex("""\s+"""), " ").trim().lowercase(Locale.ROOT)
        return norm.isBlank() || norm in GENERIC_ROM_BASENAMES || Regex("""^(?:disc|disk|cd|track)\s*\d+$""").matches(norm)
    }

    internal fun resolveGenericRomTitle(fileName: String, uri: Uri, folderHint: String?): String {
        val fallback = fileName.substringBeforeLast('.').ifBlank { fileName }
        if (!isGenericRomTitle(fallback)) return fallback
        val uriSegs = Uri.decode(uri.path.orEmpty()).split('/', '\\')
            .filter { it.isNotBlank() && !it.equals(fileName, ignoreCase = true) }.map { it.substringAfter(':') }.reversed()
        val hintSegs = folderHint.orEmpty().split('/', '\\').filter { it.isNotBlank() }.map { it.substringAfter(':') }.reversed()
        for (raw in (hintSegs + uriSegs)) {
            val clean = raw.replace('_', ' ').replace(Regex("""\s+"""), " ").trim()
            if (clean.isNotBlank() && clean.lowercase(Locale.ROOT) !in GENERIC_PARENT_FOLDERS && !isGenericRomTitle(clean)) return clean
        }
        return fallback
    }

    internal fun readChdV5Sha1(file: File): String? {
        return runCatching {
            if (!file.isFile || file.length() < 124L) return null
            val header = ByteArray(124)
            file.inputStream().use { input ->
                var off = 0
                while (off < header.size) {
                    val n = input.read(header, off, header.size - off)
                    if (n <= 0) return null
                    off += n
                }
            }
            val magic = String(header, 0, 8, Charsets.US_ASCII)
            if (magic != "MComprHD") return null
            fun readU32BE(o: Int): Long =
                ((header[o].toLong() and 0xFFL) shl 24) or
                    ((header[o + 1].toLong() and 0xFFL) shl 16) or
                    ((header[o + 2].toLong() and 0xFFL) shl 8) or
                    (header[o + 3].toLong() and 0xFFL)
            val headerLen = readU32BE(8)
            val version = readU32BE(12)
            if (headerLen < 124L || version != 5L) return null
            val sha1Bytes = header.copyOfRange(84, 104)
            if (sha1Bytes.all { it == 0.toByte() }) return null
            sha1Bytes.joinToString("") { "%02x".format(it) }
        }.getOrNull()
    }

    fun resolveFileName(context: Context, uri: Uri): String {
        runCatching { DocumentFile.fromSingleUri(context, uri)?.name }.getOrNull()?.let { return it }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "game.md"
    }

    suspend fun materializeRomToCache(context: Context, rom: RomEntry): File? = withContext(Dispatchers.IO) {
        val uri = runCatching { Uri.parse(rom.uriString) }.getOrNull() ?: return@withContext null
        val ext = rom.fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        val activeRoot = File(context.cacheDir, "active_roms").apply { mkdirs() }
        val romCacheDir = File(activeRoot, getRomStorageKey(rom))

        val result = if (ext in DISC_EXTENSIONS) {
            RomArchiveHelper.materializeDiscOrCueBundle(context, uri, rom, romCacheDir)
        } else {
            RomArchiveHelper.materializeArchiveToCache(context, uri, rom, romCacheDir, ROM_EXTENSIONS)
        }
        if (romCacheDir.isDirectory) {
            runCatching { romCacheDir.setLastModified(System.currentTimeMillis()) }
            val maxCacheBytes = if (MegaConfigDefaults.is64BitProcess()) 512L * 1024L * 1024L else 256L * 1024L * 1024L
            RomArchiveHelper.trimActiveRomsCache(activeRoot, maxCacheBytes, romCacheDir)
        }
        result
    }

    suspend fun materializeUriToCache(context: Context, uri: Uri, prefix: String): File? = withContext(Dispatchers.IO) {
        val name = RomArchiveHelper.sanitizeCacheFileName(resolveFileName(context, uri))
        val dir = File(context.cacheDir, prefix).apply { mkdirs() }
        val outFile = File(dir, name)
        runCatching {
            val ok = RomArchiveHelper.openUriStream(context, uri)?.use { input ->
                RomArchiveHelper.streamToFileBounded(input, outFile, 2L * 1024L * 1024L * 1024L)
            } ?: false
            if (ok) outFile else null
        }.getOrNull()
    }

    fun getRomStorageKey(rom: RomEntry): String {
        val seed = when {
            (rom.isCloudSgw || rom.uriString.startsWith("sgw://")) && rom.sgwGameId > 0 ->
                "sgw_${rom.platform}_${rom.sgwGameId}"
            rom.md5.isNotBlank() -> rom.md5
            else -> rom.uriString
        }
        val md = MessageDigest.getInstance("SHA-1").digest(seed.toByteArray())
        return md.take(12).joinToString("") { "%02x".format(it) }
    }

    fun getSaveDir(context: Context): File =
        File(context.getExternalFilesDir(null) ?: context.filesDir, "saves").apply { mkdirs() }

    fun getStateDir(context: Context): File =
        File(context.getExternalFilesDir(null) ?: context.filesDir, "states").apply { mkdirs() }

    fun getSramFile(context: Context, rom: RomEntry): File {
        val saveDir = getSaveDir(context); val key = getRomStorageKey(rom)
        val primary = File(saveDir, "$key.${if (rom.consoleSystem.isCdSystem) "brm" else "srm"}")
        if (primary.isFile) return primary
        return File(saveDir, "$key.sav").takeIf(File::isFile) ?: primary
    }

    fun getCdCartBramFile(context: Context, rom: RomEntry): File = File(getSaveDir(context), "${getRomStorageKey(rom)}_cart.brm")
    fun getStateFile(context: Context, rom: RomEntry, slot: Int): File = File(getStateDir(context), "${getRomStorageKey(rom)}_slot$slot.ss")
    fun getStateThumbFile(context: Context, rom: RomEntry, slot: Int): File = File(getStateDir(context), "${getRomStorageKey(rom)}_slot$slot.png")

    fun updateRomInCache(uriString: String, transform: (RomEntry) -> RomEntry): List<RomEntry> =
        MegaPrefs.getCachedRoms().map { if (it.uriString == uriString) transform(it) else it }.also(MegaPrefs::saveCachedRoms)

    @StringRes
    fun regionRes(rawRegion: String): Int? = when (rawRegion.trim().lowercase(Locale.ROOT)) {
        "usa", "us", "u" -> R.string.region_usa; "europe", "eur", "eu", "e" -> R.string.region_europe
        "japan", "jpn", "jp", "j" -> R.string.region_japan; "russia", "rus", "ru" -> R.string.region_russia
        "world", "ww", "wld", "w" -> R.string.region_world; else -> null
    }

    private fun canonicalRegionCode(rawRegion: String): String = when (rawRegion.trim().uppercase(Locale.ROOT)) {
        "USA", "US", "U" -> "USA"; "EUROPE", "EUR", "EU", "E" -> "EUR"; "JAPAN", "JPN", "JP", "J" -> "JPN"
        "RUSSIA", "RUS", "RU", "R" -> "RUS"; "KOREA", "KOR", "KR" -> "KOR"; "CHINA", "CHN", "CN" -> "CHN"
        "GERMANY", "GER", "DE" -> "GER"; "FRANCE", "FRA", "FR" -> "FRA"; "ITALY", "ITA", "IT" -> "ITA"
        "SPAIN", "SPA", "ES" -> "SPA"; "AUSTRALIA", "AUS", "AU" -> "AUS"; "TAIWAN", "TWN", "TW" -> "TWN"
        "WORLD", "WW", "WLD", "W", "" -> "WW"; else -> rawRegion.trim().uppercase(Locale.ROOT)
    }

    fun localizeRegion(rawRegion: String): String =
        regionRes(rawRegion)?.let { StormMegaApplication.appString(it) } ?: canonicalRegionCode(rawRegion)

    @Composable
    fun localizedRegion(rawRegion: String): String =
        regionRes(rawRegion)?.let { stringResource(it) } ?: canonicalRegionCode(rawRegion)

    internal fun resolveNormalizedRomRegion(headerRegion: String, fileName: String): String {
        val u = fileName.uppercase(Locale.ROOT)
        if ("[RUS]" in u || "[M. RUS]" in u || "(RU)" in u || "[RU]" in u || "(RUSSIA)" in u) return "RUS"
        val clean = headerRegion.trim()
        return if (clean.isBlank() || clean.equals("WW", true) || clean.equals("WLD", true) || clean.equals("World", true)) {
            detectRegionFallback(fileName)
        } else clean
    }

    private fun detectRegionFallback(fileName: String): String {
        val u = fileName.uppercase(Locale.ROOT)
        return when {
            "[RUS]" in u || "[M. RUS]" in u || "(RU)" in u || "[RU]" in u || "(RUS" in u || "(RUSSIA" in u -> "RUS"
            "(USA" in u || "(U)" in u || "[U]" in u || "[US]" in u -> "USA"
            "(EUR" in u || "(E)" in u || "[E]" in u || "[EU]" in u || "(EUROPE" in u -> "EUR"
            "(JPN" in u || "(JAPAN" in u || "(J)" in u || "[J]" in u || "[JP]" in u -> "JPN"
            "(AUS" in u || "(AUSTRALIA" in u || "(A)" in u -> "AUS"
            "(GER" in u || "(GERMANY" in u -> "GER"; "(FRA" in u || "(FRANCE" in u -> "FRA"
            "(ITA" in u || "(ITALY" in u -> "ITA"; "(SPA" in u || "(SPAIN" in u -> "SPA"
            else -> "WW"
        }
    }
}
