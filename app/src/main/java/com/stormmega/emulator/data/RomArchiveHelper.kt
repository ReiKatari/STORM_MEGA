package com.stormmega.emulator.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import com.stormmega.emulator.model.ArcadeTitleResolver
import com.stormmega.emulator.model.RomEntry
import com.stormmega.emulator.utils.RemovableStorageHelper
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.Locale
import java.util.zip.ZipInputStream

internal object RomArchiveHelper {
    const val MAX_EXTRACT_BYTES: Long = 64L * 1024L * 1024L
    private const val MAX_DESCRIPTOR_BYTES = 128 * 1024
    private const val STREAM_BUFFER_BYTES = 64 * 1024

    private val CUE_FILE_REGEX = Regex(
        """^\s*FILE\s+(?:"([^"]+)"|(\S+))\s+""",
        setOf(RegexOption.IGNORE_CASE),
    )

    fun resolvePhysicalFile(context: Context, uri: Uri): File? {
        if (uri.scheme == "file") {
            val path = uri.path ?: return null
            return File(path).takeIf { it.isFile && it.canRead() }
        }
        if (uri.scheme == "content" && uri.authority == "com.android.externalstorage.documents") {
            val docId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull() ?: return null
            val colonIdx = docId.indexOf(':')
            if (colonIdx <= 0) return null
            val volumeId = docId.substring(0, colonIdx)
            val relPath = docId.substring(colonIdx + 1).trimStart('/')
            val rootPath = if (volumeId.equals("primary", ignoreCase = true)) {
                "/storage/emulated/0"
            } else {
                RemovableStorageHelper.getRemovableStoragePath(context, volumeId)
            } ?: return null
            val candidate = File(rootPath, relPath)
            if (candidate.isFile && candidate.canRead()) return candidate
        }
        return null
    }

    fun resolveSafFileSize(context: Context, uri: Uri): Long {
        resolvePhysicalFile(context, uri)?.let { f ->
            if (f.length() > 0L) return f.length()
        }
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (idx >= 0 && !cursor.isNull(idx)) {
                        val sz = cursor.getLong(idx)
                        if (sz > 0L) return sz
                    }
                }
            }
        }
        runCatching {
            DocumentFile.fromSingleUri(context, uri)?.length()?.takeIf { it > 0L }?.let { return it }
        }
        runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                if (pfd.statSize > 0L) return pfd.statSize
            }
        }
        return 0L
    }

    fun readBoundedBytes(input: InputStream, maxBytes: Long = MAX_EXTRACT_BYTES): ByteArray? {
        val out = ByteArrayOutputStream(32 * 1024)
        val buf = ByteArray(STREAM_BUFFER_BYTES)
        var total = 0L
        while (true) {
            val rd = input.read(buf)
            if (rd <= 0) break
            total += rd
            if (total > maxBytes) return null
            out.write(buf, 0, rd)
        }
        return out.toByteArray()
    }

    fun streamToFileBounded(input: InputStream, dest: File, maxBytes: Long = MAX_EXTRACT_BYTES): Boolean {
        dest.parentFile?.mkdirs()
        val tmp = File(dest.parentFile, "${dest.name}.tmp")
        return runCatching {
            var total = 0L
            FileOutputStream(tmp).use { fos ->
                val buf = ByteArray(STREAM_BUFFER_BYTES)
                while (true) {
                    val rd = input.read(buf)
                    if (rd <= 0) break
                    total += rd
                    if (total > maxBytes) {
                        tmp.delete()
                        return false
                    }
                    fos.write(buf, 0, rd)
                }
                fos.flush()
            }
            if (!tmp.renameTo(dest)) {
                tmp.copyTo(dest, overwrite = true)
                tmp.delete()
            }
            dest.isFile && dest.length() > 0L
        }.getOrElse {
            tmp.delete()
            false
        }
    }

    fun parseCueReferencedFiles(cueText: String): Set<String> {
        val refs = LinkedHashSet<String>()
        cueText.lineSequence().forEach { line ->
            val m = CUE_FILE_REGEX.find(line) ?: return@forEach
            val raw = m.groupValues[1].ifEmpty { m.groupValues[2] }.trim()
            val base = raw.replace('\\', '/').substringAfterLast('/').trim()
            if (base.isNotEmpty()) refs.add(base)
        }
        return refs
    }

    fun parseGdiReferencedFiles(gdiText: String): Set<String> {
        val refs = LinkedHashSet<String>()
        val rx = Regex("\"([^\"]+)\"|\\s+(\\S+\\.\\w+)\\s+\\d+\\s*$")
        gdiText.lineSequence().forEach { line ->
            val m = rx.find(line) ?: return@forEach
            val raw = m.groupValues[1].ifEmpty { m.groupValues[2] }.trim()
            val base = raw.replace('\\', '/').substringAfterLast('/').trim()
            if (base.isNotEmpty()) refs.add(base)
        }
        return refs
    }

    fun parseM3uReferencedFiles(m3uText: String): Set<String> {
        val refs = LinkedHashSet<String>()
        m3uText.lineSequence().forEach { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) return@forEach
            val base = trimmed.replace('\\', '/').substringAfterLast('/').trim()
            if (base.isNotEmpty()) refs.add(base)
        }
        return refs
    }

    fun readDescriptorText(file: File): String? {
        if (!file.isFile || !file.canRead()) return null
        return runCatching {
            file.inputStream().use { readBoundedBytes(it, MAX_DESCRIPTOR_BYTES.toLong()) }
                ?.toString(Charsets.UTF_8)
        }.getOrNull()
    }

    fun readDescriptorText(context: Context, uri: Uri): String? {
        resolvePhysicalFile(context, uri)?.let { return readDescriptorText(it) }
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use {
                readBoundedBytes(it, MAX_DESCRIPTOR_BYTES.toLong())
            }?.toString(Charsets.UTF_8)
        }.getOrNull()
    }

    fun collectHiddenTrackNamesLocal(children: Array<File>): Set<String> {
        val hidden = HashSet<String>()
        for (child in children) {
            if (!child.isFile) continue
            val ext = child.extension.lowercase(Locale.ROOT)
            if (ext == "cue") {
                val text = readDescriptorText(child) ?: continue
                parseCueReferencedFiles(text).forEach { hidden.add(it.lowercase(Locale.ROOT)) }
            } else if (ext == "ccd") {
                val stem = child.nameWithoutExtension.lowercase(Locale.ROOT)
                hidden.add("$stem.img"); hidden.add("$stem.sub"); hidden.add("$stem.cue")
            } else if (ext == "mds") {
                hidden.add("${child.nameWithoutExtension.lowercase(Locale.ROOT)}.mdf")
            } else if (ext == "gdi") {
                val text = readDescriptorText(child) ?: continue
                parseGdiReferencedFiles(text).forEach { hidden.add(it.lowercase(Locale.ROOT)) }
            } else if (ext == "m3u") {
                val text = readDescriptorText(child) ?: continue
                parseM3uReferencedFiles(text).forEach { ref ->
                    val low = ref.lowercase(Locale.ROOT)
                    hidden.add(low)
                    if (low.endsWith(".cue")) {
                        val subCue = File(child.parentFile, ref)
                        readDescriptorText(subCue)?.let { cueTxt ->
                            parseCueReferencedFiles(cueTxt).forEach { hidden.add(it.lowercase(Locale.ROOT)) }
                        }
                    }
                }
            }
        }
        return hidden
    }

    fun collectHiddenTrackNamesDocument(context: Context, children: Array<DocumentFile>): Set<String> {
        val hidden = HashSet<String>()
        val byLowerName = HashMap<String, DocumentFile>(children.size)
        for (c in children) {
            val n = c.name ?: continue
            if (c.isFile) byLowerName[n.lowercase(Locale.ROOT)] = c
        }
        for (child in children) {
            if (!child.isFile) continue
            val name = child.name ?: continue
            val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
            if (ext == "cue") {
                val text = readDescriptorText(context, child.uri) ?: continue
                parseCueReferencedFiles(text).forEach { hidden.add(it.lowercase(Locale.ROOT)) }
            } else if (ext == "ccd") {
                val stem = name.substringBeforeLast('.').lowercase(Locale.ROOT)
                hidden.add("$stem.img"); hidden.add("$stem.sub"); hidden.add("$stem.cue")
            } else if (ext == "mds") {
                hidden.add("${name.substringBeforeLast('.').lowercase(Locale.ROOT)}.mdf")
            } else if (ext == "gdi") {
                val text = readDescriptorText(context, child.uri) ?: continue
                parseGdiReferencedFiles(text).forEach { hidden.add(it.lowercase(Locale.ROOT)) }
            } else if (ext == "m3u") {
                val text = readDescriptorText(context, child.uri) ?: continue
                parseM3uReferencedFiles(text).forEach { ref ->
                    val low = ref.lowercase(Locale.ROOT)
                    hidden.add(low)
                    if (low.endsWith(".cue")) {
                        val subCue = byLowerName[low]
                        if (subCue != null) {
                            readDescriptorText(context, subCue.uri)?.let { cueTxt ->
                                parseCueReferencedFiles(cueTxt).forEach { hidden.add(it.lowercase(Locale.ROOT)) }
                            }
                        }
                    }
                }
            }
        }
        return hidden
    }

    fun extractRomBytesForInspect(
        context: Context,
        uri: Uri,
        name: String,
        ext: String,
        romExtensions: Set<String>,
    ): Pair<ByteArray, String>? {
        if (ext == "zip") {
            if (ArcadeTitleResolver.isKnownArcadeSet(name)) {
                val zipBytes = openUriStream(context, uri)?.use { readBoundedBytes(it, MAX_EXTRACT_BYTES) }
                if (zipBytes != null && zipBytes.isNotEmpty()) {
                    return zipBytes to name
                }
            }
            var firstRom: Pair<ByteArray, String>? = null
            var largestFallback: Pair<ByteArray, String>? = null
            openUriStream(context, uri)?.use { raw ->
                ZipInputStream(raw).use { zis ->
                    while (true) {
                        val entry = zis.nextEntry ?: break
                        if (entry.isDirectory) continue
                        val base = entry.name.replace('\\', '/').substringAfterLast('/')
                        val low = base.lowercase(Locale.ROOT)
                        val eExt = low.substringAfterLast('.', "")
                        if (eExt in romExtensions || eExt == "rom") {
                            val bytes = readBoundedBytes(zis, MAX_EXTRACT_BYTES)
                            if (bytes != null && bytes.isNotEmpty()) {
                                firstRom = bytes to base
                                break
                            }
                        } else if (!low.endsWith(".prm") && !low.endsWith(".txt") && !low.endsWith(".nv")) {
                            val bytes = readBoundedBytes(zis, MAX_EXTRACT_BYTES)
                            if (bytes != null && bytes.size >= 16384 &&
                                (largestFallback == null || bytes.size > (largestFallback?.first?.size ?: 0))
                            ) {
                                largestFallback = bytes to "$name/$base"
                            }
                        }
                    }
                }
            }
            return firstRom ?: largestFallback
        }

        if (ext == "7z") {
            val tmpArchive = File.createTempFile("storm_mega_", ".7z", context.cacheDir)
            try {
                openUriStream(context, uri)?.use { input ->
                    if (!streamToFileBounded(input, tmpArchive, MAX_EXTRACT_BYTES * 2L)) return null
                } ?: return null
                SevenZFile.builder().setFile(tmpArchive).get().use { sz ->
                    val buf = ByteArray(STREAM_BUFFER_BYTES)
                    while (true) {
                        val entry = sz.nextEntry ?: break
                        if (entry.isDirectory) continue
                        val base = entry.name.replace('\\', '/').substringAfterLast('/')
                        val eExt = base.substringAfterLast('.', "").lowercase(Locale.ROOT)
                        if (eExt in romExtensions || eExt == "rom") {
                            if (entry.size > MAX_EXTRACT_BYTES) return null
                            val out = ByteArrayOutputStream(32 * 1024)
                            var total = 0L
                            while (true) {
                                val rd = sz.read(buf, 0, buf.size)
                                if (rd <= 0) break
                                total += rd
                                if (total > MAX_EXTRACT_BYTES) return null
                                out.write(buf, 0, rd)
                            }
                            if (out.size() > 0) return out.toByteArray() to base
                        }
                    }
                }
            } finally {
                tmpArchive.delete()
            }
            return null
        }

        val bytes = openUriStream(context, uri)?.use { readBoundedBytes(it, MAX_EXTRACT_BYTES) } ?: return null
        return if (bytes.isNotEmpty()) bytes to name else null
    }

    fun materializeDiscOrCueBundle(
        context: Context,
        uri: Uri,
        rom: RomEntry,
        romCacheDir: File,
    ): File? {
        val ext = rom.fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        // Fast-path: physical file with readable siblings on disk
        val physical = resolvePhysicalFile(context, uri)
        if (physical != null) {
            if (ext != "cue" && ext != "m3u") return physical
            val parent = physical.parentFile
            if (parent != null && parent.isDirectory) {
                val refs = if (ext == "cue") {
                    readDescriptorText(physical)?.let { parseCueReferencedFiles(it) }.orEmpty()
                } else {
                    readDescriptorText(physical)?.let { parseM3uReferencedFiles(it) }.orEmpty()
                }
                val allDirectOk = refs.all { ref ->
                    val f = File(parent, ref)
                    f.isFile && f.canRead()
                }
                if (allDirectOk) return physical
            }
        }

        // Materialize into cacheDir/active_roms/<hash>/
        romCacheDir.mkdirs()
        val mainFile = File(romCacheDir, sanitizeCacheFileName(rom.fileName))
        if (!mainFile.isFile || mainFile.length() == 0L) {
            val ok = openUriStream(context, uri)?.use { input ->
                streamToFileBounded(input, mainFile, 2L * 1024L * 1024L * 1024L)
            } ?: false
            if (!ok) return null
        }

        if (ext == "cue" || ext == "m3u") {
            val safParent = findSafParentDir(context, uri)
            if (safParent != null) {
                val siblingsByLower = HashMap<String, DocumentFile>()
                val children = runCatching { safParent.listFiles() }.getOrDefault(emptyArray())
                for (child in children) {
                    val cname = child.name ?: continue
                    if (child.isFile) siblingsByLower[cname.lowercase(Locale.ROOT)] = child
                }
                stageReferencedSiblings(context, mainFile, ext, siblingsByLower, romCacheDir, depth = 0)
            }
        }
        return mainFile
    }

    private fun stageReferencedSiblings(
        context: Context,
        descriptorFile: File,
        ext: String,
        siblingsByLower: Map<String, DocumentFile>,
        romCacheDir: File,
        depth: Int,
    ) {
        if (depth > 2) return
        val text = readDescriptorText(descriptorFile) ?: return
        val refs = if (ext == "cue") parseCueReferencedFiles(text) else parseM3uReferencedFiles(text)
        for (ref in refs) {
            val siblingDoc = siblingsByLower[ref.lowercase(Locale.ROOT)] ?: continue
            val dst = File(romCacheDir, ref)
            if (!dst.isFile || dst.length() == 0L) {
                runCatching {
                    context.contentResolver.openInputStream(siblingDoc.uri)?.use { input ->
                        streamToFileBounded(input, dst, 2L * 1024L * 1024L * 1024L)
                    }
                }
            }
            if (ext == "m3u" && ref.lowercase(Locale.ROOT).endsWith(".cue") && dst.isFile) {
                stageReferencedSiblings(context, dst, "cue", siblingsByLower, romCacheDir, depth + 1)
            }
        }
    }

    fun materializeArchiveToCache(
        context: Context,
        uri: Uri,
        rom: RomEntry,
        romCacheDir: File,
        romExtensions: Set<String>,
    ): File? {
        val ext = rom.fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        romCacheDir.mkdirs()

        // Keep MAME arcade .zip intact so storm_mega_core stitches multi-chip sets directly
        if (ext == "zip" && ArcadeTitleResolver.isKnownArcadeSet(rom.fileName)) {
            resolvePhysicalFile(context, uri)?.let { return it }
            val dstZip = File(romCacheDir, sanitizeCacheFileName(rom.fileName))
            if (dstZip.isFile && dstZip.length() > 0L) return dstZip
            val ok = openUriStream(context, uri)?.use { input ->
                streamToFileBounded(input, dstZip, MAX_EXTRACT_BYTES)
            } ?: false
            return if (ok) dstZip else null
        }

        if (ext == "zip") {
            var chosen: File? = null
            openUriStream(context, uri)?.use { raw ->
                ZipInputStream(raw).use { zis ->
                    while (true) {
                        val entry = zis.nextEntry ?: break
                        if (entry.isDirectory) continue
                        val base = entry.name.replace('\\', '/').substringAfterLast('/')
                        val eExt = base.substringAfterLast('.', "").lowercase(Locale.ROOT)
                        if (eExt in romExtensions || eExt == "rom") {
                            val dst = File(romCacheDir, sanitizeCacheFileName(base))
                            if (dst.isFile && dst.length() > 0L) {
                                chosen = dst
                                break
                            }
                            if (streamToFileBounded(zis, dst, MAX_EXTRACT_BYTES)) {
                                chosen = dst
                                break
                            }
                        }
                    }
                }
            }
            if (chosen != null) return chosen
            // Fallback: copy zip intact for arcade/multi-chip loader
            val dstZip = File(romCacheDir, sanitizeCacheFileName(rom.fileName))
            if (dstZip.isFile && dstZip.length() > 0L) return dstZip
            val ok = openUriStream(context, uri)?.use { input ->
                streamToFileBounded(input, dstZip, MAX_EXTRACT_BYTES)
            } ?: false
            return if (ok) dstZip else null
        }

        if (ext == "7z") {
            val tmpArchive = File.createTempFile("storm_mega_", ".7z", context.cacheDir)
            try {
                openUriStream(context, uri)?.use { input ->
                    if (!streamToFileBounded(input, tmpArchive, MAX_EXTRACT_BYTES * 2L)) return null
                } ?: return null
                SevenZFile.builder().setFile(tmpArchive).get().use { sz ->
                    val buf = ByteArray(STREAM_BUFFER_BYTES)
                    while (true) {
                        val entry = sz.nextEntry ?: break
                        if (entry.isDirectory) continue
                        val base = entry.name.replace('\\', '/').substringAfterLast('/')
                        val eExt = base.substringAfterLast('.', "").lowercase(Locale.ROOT)
                        if (eExt in romExtensions || eExt == "rom") {
                            if (entry.size > MAX_EXTRACT_BYTES) return null
                            val dst = File(romCacheDir, sanitizeCacheFileName(base))
                            if (dst.isFile && dst.length() > 0L) return dst
                            val tmpOut = File(romCacheDir, "${dst.name}.tmp")
                            var total = 0L
                            FileOutputStream(tmpOut).use { fos ->
                                while (true) {
                                    val rd = sz.read(buf, 0, buf.size)
                                    if (rd <= 0) break
                                    total += rd
                                    if (total > MAX_EXTRACT_BYTES) {
                                        tmpOut.delete()
                                        return null
                                    }
                                    fos.write(buf, 0, rd)
                                }
                            }
                            if (!tmpOut.renameTo(dst)) {
                                tmpOut.copyTo(dst, overwrite = true)
                                tmpOut.delete()
                            }
                            if (dst.isFile && dst.length() > 0L) return dst
                        }
                    }
                }
            } finally {
                tmpArchive.delete()
            }
            return null
        }

        resolvePhysicalFile(context, uri)?.let { return it }
        val dst = File(romCacheDir, sanitizeCacheFileName(rom.fileName))
        if (dst.isFile && dst.length() > 0L) return dst
        val ok = openUriStream(context, uri)?.use { input ->
            streamToFileBounded(input, dst, MAX_EXTRACT_BYTES)
        } ?: false
        return if (ok) dst else null
    }

    fun trimActiveRomsCache(activeRoot: File, maxBytes: Long, keepDir: File) {
        val children = activeRoot.listFiles() ?: return
        fun dirSize(f: File): Long =
            if (f.isFile) f.length() else f.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        var total = children.sumOf { dirSize(it) }
        if (total <= maxBytes) return
        val keepCanon = runCatching { keepDir.canonicalPath }.getOrDefault(keepDir.absolutePath)
        val victims = children
            .filter { runCatching { it.canonicalPath }.getOrDefault(it.absolutePath) != keepCanon }
            .sortedBy { it.lastModified() }
        for (victim in victims) {
            if (total <= maxBytes) break
            val sz = dirSize(victim)
            val deleted = if (victim.isDirectory) victim.deleteRecursively() else victim.delete()
            if (deleted) total -= sz
        }
    }

    fun sanitizeCacheFileName(name: String): String =
        name.replace(Regex("[^A-Za-z0-9._ ()-]"), "_")

    fun openUriStream(context: Context, uri: Uri): InputStream? {
        if (uri.scheme == "file") {
            val path = uri.path ?: return null
            return File(path).takeIf { it.isFile && it.canRead() }?.inputStream()
        }
        return runCatching { context.contentResolver.openInputStream(uri) }.getOrNull()
    }

    internal fun findSafParentDir(context: Context, fileUri: Uri): DocumentFile? {
        if (fileUri.scheme != "content") return null
        val authority = fileUri.authority ?: return null
        val docId = runCatching { DocumentsContract.getDocumentId(fileUri) }.getOrNull() ?: return null
        val parentDocId = resolveParentDocId(docId)

        val candidateTreeUris = LinkedHashSet<Uri>()
        for (folderStr in MegaPrefs.getRomFolders()) {
            runCatching { Uri.parse(folderStr) }.getOrNull()
                ?.takeIf { it.scheme == "content" && it.authority == authority }
                ?.let { candidateTreeUris.add(it) }
        }
        runCatching { context.contentResolver.persistedUriPermissions }.getOrNull().orEmpty().forEach { perm ->
            if (perm.isReadPermission && perm.uri.scheme == "content" && perm.uri.authority == authority) {
                candidateTreeUris.add(perm.uri)
            }
        }

        for (treeUri in candidateTreeUris) {
            val rootDoc = runCatching { DocumentFile.fromTreeUri(context, treeUri) }.getOrNull() ?: continue
            if (!rootDoc.exists() || !rootDoc.isDirectory) continue
            val rootId = runCatching { DocumentsContract.getDocumentId(rootDoc.uri) }.getOrNull() ?: continue
            if (parentDocId != null && rootId == parentDocId) return rootDoc
            if (parentDocId != null && parentDocId.startsWith("$rootId/")) {
                var cur: DocumentFile = rootDoc
                val segments = parentDocId.removePrefix("$rootId/").split('/').filter { it.isNotBlank() }
                for (seg in segments) {
                    cur = cur.findFile(seg) ?: break
                }
                val curId = runCatching { DocumentsContract.getDocumentId(cur.uri) }.getOrNull()
                if (cur.isDirectory && curId == parentDocId) return cur
            }
            // Fallback for USB OTG / opaque document IDs where docId does not encode path segments
            findParentDirByBfs(rootDoc, fileUri, docId, maxDepth = 4)?.let { return it }
        }
        if (parentDocId != null) {
            return runCatching {
                val fallbackTree = DocumentsContract.buildTreeDocumentUri(authority, parentDocId)
                DocumentFile.fromTreeUri(context, fallbackTree)?.takeIf { it.isDirectory }
            }.getOrNull()
        }
        return null
    }

    internal fun resolveParentDocId(docId: String): String? {
        if (docId.isBlank()) return null
        val lastSlash = docId.lastIndexOf('/')
        val colonIdx = docId.indexOf(':')
        if (lastSlash > colonIdx) {
            val sub = docId.substring(0, lastSlash)
            if (colonIdx >= 0 && sub.length == colonIdx) return "$sub:"
            return sub.ifBlank { null }
        }
        if (colonIdx >= 0 && colonIdx < docId.lastIndex) {
            return docId.substring(0, colonIdx + 1)
        }
        return null
    }

    private fun findParentDirByBfs(
        rootDir: DocumentFile,
        targetUri: Uri,
        targetDocId: String,
        maxDepth: Int,
    ): DocumentFile? {
        val queue = ArrayDeque<Pair<DocumentFile, Int>>()
        queue.add(rootDir to 0)
        while (queue.isNotEmpty()) {
            val (dir, depth) = queue.removeFirst()
            val children = runCatching { dir.listFiles() }.getOrNull() ?: continue
            for (child in children) {
                if (!child.isDirectory) {
                    val cid = runCatching { DocumentsContract.getDocumentId(child.uri) }.getOrNull()
                    if (child.uri == targetUri || cid == targetDocId) return dir
                } else if (depth < maxDepth) {
                    queue.add(child to (depth + 1))
                }
            }
        }
        return null
    }
}
