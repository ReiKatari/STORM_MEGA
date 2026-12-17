package com.stormmega.emulator.data

import android.content.Context
import android.net.Uri
import androidx.preference.PreferenceManager
import com.stormmega.emulator.BuildConfig
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.CRC32

data class MegaBiosEntryStatus(
    val key: String,
    val fileName: String,
    val requiredFor: String,
    val source: String, // "USER_OVERRIDE", "BUILT_IN", or "MISSING"
    val path: String,
    val sizeBytes: Long,
    val crc32Hex: String,
    val sha256Hex: String,
    val isVerified: Boolean,
)

object MegaBiosManager {
    private const val PREF_BIOS_PACK_VER = "bios_pack_ver"
    private const val MAX_BIOS_IMPORT_BYTES = 8 * 1024 * 1024
    private val biosExtractLock = Any()

    private data class BiosCatalogEntry(
        val key: String,
        val assetPath: String,
        val canonicalName: String,
        val system: String,
        val expectedSizeBytes: Long,
        val verifiedCrc32: String,
        val verifiedSha256: String,
        val targetPaths: List<String>,
    )

    @Volatile
    private var cachedCatalog: List<BiosCatalogEntry>? = null

    fun bundledBiosDir(context: Context): File =
        File(context.filesDir, "bios").apply { mkdirs() }

    private fun userOverrideFile(dir: File, assetRelPath: String): File {
        val target = File(dir, assetRelPath)
        return File(target.parentFile ?: dir, "${target.name}.user")
    }

    private fun loadCatalog(context: Context): List<BiosCatalogEntry> {
        cachedCatalog?.let { return it }
        val parsed = ArrayList<BiosCatalogEntry>()
        val raw = runCatching {
            context.assets.open("bios/bios_aliases.json").bufferedReader().use { it.readText() }
        }.getOrNull()
        if (!raw.isNullOrBlank()) {
            runCatching {
                val root = JSONObject(raw)
                val arr = root.optJSONArray("uniqueAssets") ?: return@runCatching
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val assetPath = item.optString("assetPath").trim()
                    if (assetPath.isEmpty()) continue
                    val canonical = item.optString("canonicalName", assetPath).trim().ifEmpty { assetPath }
                    val system = item.optString("system", canonical).trim()
                    val sha256 = item.optString("sha256", "").trim().lowercase(Locale.ROOT)
                    val crc32 = item.optString("crc32", "").trim().lowercase(Locale.ROOT)
                    val sizeBytes = item.optLong("sizeBytes", 0L)
                    val targets = ArrayList<String>()
                    val tArr = item.optJSONArray("targetPaths")
                    if (tArr != null) {
                        for (j in 0 until tArr.length()) {
                            val tp = tArr.optString(j).trim()
                            if (tp.isNotEmpty()) targets.add(tp)
                        }
                    }
                    if (targets.isEmpty()) targets.add(canonical)
                    val key = canonical.substringBeforeLast('.').lowercase(Locale.ROOT)
                        .replace(Regex("[^a-z0-9_]+"), "_")
                    parsed.add(
                        BiosCatalogEntry(
                            key = key,
                            assetPath = assetPath,
                            canonicalName = canonical,
                            system = system,
                            expectedSizeBytes = sizeBytes,
                            verifiedCrc32 = crc32,
                            verifiedSha256 = sha256,
                            targetPaths = targets,
                        ),
                    )
                }
            }
        }
        if (parsed.isNotEmpty()) {
            cachedCatalog = parsed
        }
        return parsed
    }

    fun ensureBundledBiosExtracted(context: Context, force: Boolean = false) {
        synchronized(biosExtractLock) {
            val prefs = PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
            val dir = bundledBiosDir(context)
            val catalog = loadCatalog(context)
            val packVer = prefs.getInt(PREF_BIOS_PACK_VER, 0)
            val needsPackRefresh = force || packVer != BuildConfig.VERSION_CODE

            if (!needsPackRefresh && catalog.isNotEmpty()) {
                val allPresent = catalog.all { entry ->
                    val f = File(dir, entry.assetPath)
                    f.isFile && f.length() > 0L
                }
                if (allPresent) return
            }

            // Restore user overrides first
            for (entry in catalog) {
                val overrideFile = userOverrideFile(dir, entry.assetPath)
                if (overrideFile.isFile && overrideFile.length() > 0L) {
                    val bytes = runCatching { overrideFile.readBytes() }.getOrNull()
                    if (bytes != null && bytes.isNotEmpty()) {
                        writeEntryAndAliases(dir, entry, bytes)
                    }
                }
            }

            // Extract bundled assets for entries without user override
            for (entry in catalog) {
                val overrideFile = userOverrideFile(dir, entry.assetPath)
                if (overrideFile.isFile && overrideFile.length() > 0L) continue
                val activeFile = File(dir, entry.assetPath)
                val missingAlias = entry.targetPaths.any { rel ->
                    val af = File(dir, rel)
                    !af.isFile || af.length() == 0L
                }
                if (!needsPackRefresh && activeFile.isFile && activeFile.length() > 0L && !missingAlias) {
                    continue
                }
                val bytes = runCatching {
                    context.assets.open("bios/${entry.assetPath}").use { it.readBytes() }
                }.getOrNull()
                if (bytes != null && bytes.isNotEmpty()) {
                    writeEntryAndAliases(dir, entry, bytes)
                }
            }

            prefs.edit().putInt(PREF_BIOS_PACK_VER, BuildConfig.VERSION_CODE).apply()
        }
    }

    private fun writeEntryAndAliases(dir: File, entry: BiosCatalogEntry, bytes: ByteArray) {
        val activeFile = File(dir, entry.assetPath)
        StormAtomicFile.writeBytesAtomic(activeFile, bytes)
        for (rel in entry.targetPaths) {
            if (rel == entry.assetPath) continue
            val aliasFile = File(dir, rel)
            StormAtomicFile.writeBytesAtomic(aliasFile, bytes)
        }
    }

    private fun resolveCatalogEntry(context: Context, key: String): BiosCatalogEntry {
        val catalog = loadCatalog(context)
        val norm = key.trim().lowercase(Locale.ROOT)
        return catalog.firstOrNull {
            it.key == norm ||
                it.canonicalName.equals(key.trim(), ignoreCase = true) ||
                it.assetPath.equals(key.trim(), ignoreCase = true)
        } ?: throw IllegalArgumentException("Unknown BIOS key: $key")
    }

    private fun buildStatus(context: Context, entry: BiosCatalogEntry): MegaBiosEntryStatus {
        val dir = bundledBiosDir(context)
        val overrideFile = userOverrideFile(dir, entry.assetPath)
        val activeFile = File(dir, entry.assetPath)
        if (!activeFile.isFile || activeFile.length() == 0L) {
            ensureBundledBiosExtracted(context)
        }
        val source = when {
            overrideFile.isFile && overrideFile.length() > 0L -> "USER_OVERRIDE"
            activeFile.isFile && activeFile.length() > 0L -> "BUILT_IN"
            else -> "MISSING"
        }
        if (source == "MISSING" || !activeFile.isFile) {
            return MegaBiosEntryStatus(
                key = entry.key,
                fileName = entry.canonicalName,
                requiredFor = entry.system,
                source = "MISSING",
                path = activeFile.absolutePath,
                sizeBytes = 0L,
                crc32Hex = "",
                sha256Hex = "",
                isVerified = false,
            )
        }
        val bytes = runCatching { activeFile.readBytes() }.getOrNull() ?: ByteArray(0)
        if (bytes.isEmpty()) {
            return MegaBiosEntryStatus(
                key = entry.key,
                fileName = entry.canonicalName,
                requiredFor = entry.system,
                source = "MISSING",
                path = activeFile.absolutePath,
                sizeBytes = 0L,
                crc32Hex = "",
                sha256Hex = "",
                isVerified = false,
            )
        }
        val sizeBytes = bytes.size.toLong()
        val crc = CRC32().apply { update(bytes) }.value
        val crc32Hex = String.format(Locale.US, "%08x", crc)
        val shaBytes = MessageDigest.getInstance("SHA-256").digest(bytes)
        val sha256Hex = shaBytes.joinToString("") { String.format(Locale.US, "%02x", it.toInt() and 0xFF) }
        val isVerified = (entry.expectedSizeBytes <= 0L || sizeBytes == entry.expectedSizeBytes) && (
            (entry.verifiedCrc32.isNotEmpty() && crc32Hex.equals(entry.verifiedCrc32, ignoreCase = true)) ||
                (entry.verifiedSha256.isNotEmpty() && sha256Hex.equals(entry.verifiedSha256, ignoreCase = true))
            )
        return MegaBiosEntryStatus(
            key = entry.key,
            fileName = entry.canonicalName,
            requiredFor = entry.system,
            source = source,
            path = activeFile.absolutePath,
            sizeBytes = sizeBytes,
            crc32Hex = crc32Hex,
            sha256Hex = sha256Hex,
            isVerified = isVerified,
        )
    }

    fun getBiosStatuses(context: Context): List<MegaBiosEntryStatus> {
        ensureBundledBiosExtracted(context)
        return loadCatalog(context).map { buildStatus(context, it) }
    }

    fun importCustomBios(context: Context, key: String, uri: Uri): Result<MegaBiosEntryStatus> = runCatching {
        val entry = resolveCatalogEntry(context, key)
        val bytes = openUriStream(context, uri)?.use { input ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(8192)
            var total = 0
            while (total <= MAX_BIOS_IMPORT_BYTES) {
                val toRead = minOf(buf.size, MAX_BIOS_IMPORT_BYTES + 1 - total)
                val rd = input.read(buf, 0, toRead)
                if (rd <= 0) break
                out.write(buf, 0, rd)
                total += rd
            }
            out.toByteArray()
        } ?: error("Unable to read BIOS file")

        if (bytes.isEmpty() || bytes.size > MAX_BIOS_IMPORT_BYTES) {
            throw IllegalArgumentException("Invalid BIOS size: ${bytes.size} bytes")
        }

        val dir = bundledBiosDir(context)
        val overrideFile = userOverrideFile(dir, entry.assetPath)
        synchronized(biosExtractLock) {
            StormAtomicFile.writeBytesAtomic(overrideFile, bytes)
            writeEntryAndAliases(dir, entry, bytes)
        }
        buildStatus(context, entry)
    }

    fun resetBiosToBuiltIn(context: Context, key: String): MegaBiosEntryStatus {
        val entry = resolveCatalogEntry(context, key)
        val dir = bundledBiosDir(context)
        val overrideFile = userOverrideFile(dir, entry.assetPath)
        synchronized(biosExtractLock) {
            if (overrideFile.exists()) runCatching { overrideFile.delete() }
            val builtInBytes = runCatching {
                context.assets.open("bios/${entry.assetPath}").use { it.readBytes() }
            }.getOrNull()
            if (builtInBytes != null && builtInBytes.isNotEmpty()) {
                writeEntryAndAliases(dir, entry, builtInBytes)
            } else {
                val activeFile = File(dir, entry.assetPath)
                if (activeFile.exists()) runCatching { activeFile.delete() }
            }
        }
        return buildStatus(context, entry)
    }

    private fun openUriStream(context: Context, uri: Uri) =
        if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
            File(uri.path.orEmpty()).takeIf { it.isFile && it.canRead() }?.inputStream()
        } else {
            context.contentResolver.openInputStream(uri)
        }
}
