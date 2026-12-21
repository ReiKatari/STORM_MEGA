package com.stormmega.emulator.sgw

import com.stormmega.emulator.data.StormHttpClient
import com.stormmega.emulator.R
import com.stormmega.emulator.StormMegaApplication
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicReference

object SgwApiClient {
    const val BASE_URL = "https://stormgamesworld.ru"
    private val USER_AGENT: String get() = StormHttpClient.userAgent

    internal data class ParsedModTranslation(
        val translator: String?,
        val version: String?,
        val rawInfo: String?,
    )

    internal data class ModEntryRaw(
        val name: String = "",
        val description: String = "",
        val type: String = "",
        val lang: String = "",
    )

    data class DownloadOutcome(
        val success: Boolean,
        val file: File? = null,
        val suggestedFileName: String? = null,
        val httpStatusCode: Int? = null,
        val errorMessage: String? = null,
    )

    private val jsonClient: OkHttpClient get() = StormHttpClient.apiClient

    val downloadClient: OkHttpClient get() = StormHttpClient.downloadClient

    val imageHttpClient: OkHttpClient get() = StormHttpClient.mediaClient

    private val resolvedPlatformIds = ConcurrentHashMap<SgwPlatform, Int>()
    private val resolvedIdToPlatform = ConcurrentHashMap<Int, SgwPlatform>()
    @Volatile
    private var platformsResolved = false
    private val platformsMutex = Mutex()

    internal fun stripVersionPrefix(raw: String): String =
        SgwVersionMatcher.stripVersionPrefix(raw)

    internal fun isCoverConflictingWithRegions(coverUrl: String, regions: List<String>): Boolean =
        SgwJsonParser.isCoverConflictingWithRegions(coverUrl, regions)

    internal fun stripHtmlTagsAndEntities(raw: String): String =
        SgwJsonParser.stripHtmlTagsAndEntities(raw)

    internal fun extractCodeNameAndSerialId(finalTitle: String): Pair<String?, String?> =
        SgwJsonParser.extractCodeNameAndSerialId(finalTitle)

    internal fun parseModsTranslationInfo(modsArray: JSONArray?): ParsedModTranslation =
        SgwJsonParser.parseModsTranslationInfo(modsArray)

    internal fun parseModsTranslationInfo(entries: List<ModEntryRaw>): ParsedModTranslation =
        SgwJsonParser.parseModsTranslationInfo(entries)

    internal fun effectivePlatformId(platform: SgwPlatform): Int =
        resolvedPlatformIds[platform] ?: platform.platformId

    private fun resolvePlatformFromId(id: Int): SgwPlatform? =
        resolvedIdToPlatform[id] ?: SgwPlatform.fromPlatformId(id)

    private suspend fun ensurePlatformsResolved() {
        if (platformsResolved) return
        platformsMutex.lock()
        try {
            if (platformsResolved) return
            runCatching {
                val body = executeGetString("$BASE_URL/api/platforms?all=1")
                val arr = SgwJsonParser.extractArray(body, "platforms", "data")
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optInt("id", 0)
                    val name = SgwJsonParser.optCleanStringStatic(obj, "name")
                    if (id <= 0 || name.isBlank()) continue
                    when (name) {
                        "Sega Genesis" -> { resolvedPlatformIds[SgwPlatform.GENESIS] = id; resolvedIdToPlatform[id] = SgwPlatform.GENESIS }
                        "Sega Mega Drive" -> { resolvedPlatformIds[SgwPlatform.MEGA_DRIVE] = id; resolvedIdToPlatform[id] = SgwPlatform.MEGA_DRIVE }
                        "Sega Nomad" -> { resolvedPlatformIds[SgwPlatform.NOMAD] = id; resolvedIdToPlatform[id] = SgwPlatform.NOMAD }
                        "Sega TeraDrive" -> { resolvedPlatformIds[SgwPlatform.TERADRIVE] = id; resolvedIdToPlatform[id] = SgwPlatform.TERADRIVE }
                        "Sega CD" -> { resolvedPlatformIds[SgwPlatform.SEGA_CD] = id; resolvedIdToPlatform[id] = SgwPlatform.SEGA_CD }
                        "Sega Mega-CD" -> { resolvedPlatformIds[SgwPlatform.MEGA_CD] = id; resolvedIdToPlatform[id] = SgwPlatform.MEGA_CD }
                        "Sega 32X" -> { resolvedPlatformIds[SgwPlatform.SEGA_32X] = id; resolvedIdToPlatform[id] = SgwPlatform.SEGA_32X }
                        "Sega Master System" -> { resolvedPlatformIds[SgwPlatform.MASTER_SYSTEM] = id; resolvedIdToPlatform[id] = SgwPlatform.MASTER_SYSTEM }
                        "Sega Mark III" -> { resolvedPlatformIds[SgwPlatform.MARK_III] = id; resolvedIdToPlatform[id] = SgwPlatform.MARK_III }
                        "Sega Game Gear" -> { resolvedPlatformIds[SgwPlatform.GAME_GEAR] = id; resolvedIdToPlatform[id] = SgwPlatform.GAME_GEAR }
                        "Sega SG-1000" -> { resolvedPlatformIds[SgwPlatform.SG_1000] = id; resolvedIdToPlatform[id] = SgwPlatform.SG_1000 }
                        "Sega SG-1000 II" -> { resolvedPlatformIds[SgwPlatform.SG_1000_II] = id; resolvedIdToPlatform[id] = SgwPlatform.SG_1000_II }
                        "Sega SC-3000" -> { resolvedPlatformIds[SgwPlatform.SC_3000] = id; resolvedIdToPlatform[id] = SgwPlatform.SC_3000 }
                        "Sega Pico" -> { resolvedPlatformIds[SgwPlatform.PICO] = id; resolvedIdToPlatform[id] = SgwPlatform.PICO }
                        "Sega Beena" -> { resolvedPlatformIds[SgwPlatform.BEENA] = id; resolvedIdToPlatform[id] = SgwPlatform.BEENA }
                        "Sega System E" -> { resolvedPlatformIds[SgwPlatform.SYSTEM_E] = id; resolvedIdToPlatform[id] = SgwPlatform.SYSTEM_E }
                        "Sega System C" -> { resolvedPlatformIds[SgwPlatform.SYSTEM_C] = id; resolvedIdToPlatform[id] = SgwPlatform.SYSTEM_C }
                        "Sega System C2" -> { resolvedPlatformIds[SgwPlatform.SYSTEM_C2] = id; resolvedIdToPlatform[id] = SgwPlatform.SYSTEM_C2 }
                        "Sega Mega-Tech" -> { resolvedPlatformIds[SgwPlatform.MEGA_TECH] = id; resolvedIdToPlatform[id] = SgwPlatform.MEGA_TECH }
                        "Sega Mega Play" -> { resolvedPlatformIds[SgwPlatform.MEGA_PLAY] = id; resolvedIdToPlatform[id] = SgwPlatform.MEGA_PLAY }
                    }
                }
            }
            platformsResolved = true
        } finally {
            platformsMutex.unlock()
        }
    }

    suspend fun fetchGames(platform: SgwPlatform): Result<List<SgwGameEntry>> = withContext(Dispatchers.IO) {
        runCatching {
            ensurePlatformsResolved()
            val pid = effectivePlatformId(platform)
            if (pid <= 0) return@runCatching emptyList<SgwGameEntry>()
            val collected = ArrayList<SgwGameEntry>()
            var cursor: String? = null
            val seenCursors = HashSet<String>()
            for (page in 0 until 25) {
                val url = buildString {
                    append("$BASE_URL/api/games?platformId=$pid")
                    if (!cursor.isNullOrBlank()) {
                        append("&cursor=")
                        append(URLEncoder.encode(cursor, "UTF-8"))
                    }
                }
                val body = executeGetString(url)
                val (pageEntries, nextCursor) = SgwJsonParser.parseGamesPageResponse(
                    body,
                    platform,
                    SgwSourceKind.MAIN_CATALOG,
                )
                collected.addAll(pageEntries)
                if (nextCursor.isNullOrBlank() || !seenCursors.add(nextCursor)) {
                    break
                }
                cursor = nextCursor
            }
            collected
        }
    }

    suspend fun fetchTranslatedGames(platform: SgwPlatform): Result<List<SgwGameEntry>> = withContext(Dispatchers.IO) {
        runCatching {
            ensurePlatformsResolved()
            val pid = effectivePlatformId(platform)
            if (pid <= 0) return@runCatching emptyList<SgwGameEntry>()
            val url = "$BASE_URL/api/translations?mode=games&platformId=$pid&onlyTranslated=true"
            val body = executeGetString(url)
            val arr = SgwJsonParser.extractArray(body, "games", "items", "data")
            SgwJsonParser.parseTranslatedArray(arr, forcedPlatform = platform, ::resolvePlatformFromId)
        }
    }

    suspend fun fetchTranslationsOverview(): Result<List<SgwGameEntry>> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "$BASE_URL/api/translations?mode=overview"
            val body = executeGetString(url)
            val arr = SgwJsonParser.extractArray(body, "translatedGames", "games", "items", "data")
            SgwJsonParser.parseTranslatedArray(arr, forcedPlatform = null, ::resolvePlatformFromId)
        }
    }

    suspend fun downloadWithResume(
        entry: SgwGameEntry,
        partFile: File,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
        isCancelled: () -> Boolean,
    ): DownloadOutcome = withContext(Dispatchers.IO) {
        val urls = (
            listOf(entry.downloadUrl) +
                entry.fallbackDownloadUrls +
                listOfNotNull(entry.fallbackDownloadUrl)
            )
            .filter { it.isNotBlank() }
            .distinct()
        if (urls.isEmpty()) {
            return@withContext DownloadOutcome(
                success = false,
                errorMessage = StormMegaApplication.appString(R.string.err_url_missing),
            )
        }

        var lastError = StormMegaApplication.appString(R.string.err_download_failed)
        var lastStatus: Int? = null
        var all404 = true
        val activeCall = AtomicReference<Call?>(null)
        val completionHandle = currentCoroutineContext()[Job]?.invokeOnCompletion {
            activeCall.get()?.cancel()
        }

        try {
            for ((urlIndex, targetUrl) in urls.withIndex()) {
                if (urlIndex > 0) {
                    partFile.delete()
                }
                var useRange = true
                for (attempt in 0..1) {
                    if (isCancelled() || !currentCoroutineContext().isActive) {
                        activeCall.get()?.cancel()
                        return@withContext DownloadOutcome(
                            success = false,
                            errorMessage = StormMegaApplication.appString(R.string.err_cancelled),
                        )
                    }

                    var existingBytes = if (useRange && partFile.exists()) partFile.length() else 0L
                    val reqBuilder = Request.Builder()
                        .url(targetUrl)
                        .header("User-Agent", USER_AGENT)
                        .header("Accept", "*/*")
                        .header("Accept-Encoding", "identity")
                    if (existingBytes > 0L) {
                        reqBuilder.header("Range", "bytes=$existingBytes-")
                    }

                    val call = downloadClient.newCall(reqBuilder.build())
                    activeCall.set(call)
                    if (isCancelled() || !currentCoroutineContext().isActive) {
                        call.cancel()
                        return@withContext DownloadOutcome(
                            success = false,
                            errorMessage = StormMegaApplication.appString(R.string.err_cancelled),
                        )
                    }

                    var retryWithoutRange = false
                    try {
                        call.execute().use { response ->
                            lastStatus = response.code
                            if (response.code != 404) {
                                all404 = false
                            }
                            if (response.code == 416) {
                                partFile.delete()
                                existingBytes = 0L
                                if (useRange) {
                                    useRange = false
                                    retryWithoutRange = true
                                    return@use
                                }
                                lastError = StormMegaApplication.appString(R.string.err_http_fmt, 416)
                                return@use
                            }
                            if (!response.isSuccessful && response.code != 206) {
                                lastError = StormMegaApplication.appString(R.string.err_http_fmt, response.code)
                                return@use
                            }

                            val body = response.body ?: run {
                                lastError = StormMegaApplication.appString(R.string.err_empty_body)
                                return@use
                            }

                            val contentType = (response.header("Content-Type") ?: body.contentType()?.toString())
                                .orEmpty()
                                .lowercase()
                            if (contentType.contains("text/html") || contentType.contains("application/json")) {
                                partFile.delete()
                                lastError = StormMegaApplication.appString(R.string.err_unexpected_content_type_fmt, contentType)
                                return@use
                            }

                            val appendMode = response.code == 206 && existingBytes > 0L
                            if (!appendMode && existingBytes > 0L) {
                                partFile.delete()
                                existingBytes = 0L
                            }

                            val contentLength = body.contentLength()
                            val totalBytes = if (contentLength > 0L) existingBytes + contentLength else entry.fileSizeBytes
                            val dispName = parseFileNameFromHeaders(
                                response.header("X-Filename"),
                                response.header("Content-Disposition"),
                            ) ?: inferFilenameFromUrl(response.request.url.toString(), entry)

                            partFile.parentFile?.mkdirs()
                            body.byteStream().use { input ->
                                FileOutputStream(partFile, appendMode).use { output ->
                                    val buf = ByteArray(64 * 1024)
                                    var copied = existingBytes
                                    onProgress(copied, totalBytes)
                                    while (true) {
                                        if (isCancelled() || !currentCoroutineContext().isActive) {
                                            call.cancel()
                                            throw CancellationException(StormMegaApplication.appString(R.string.err_cancelled))
                                        }
                                        val read = input.read(buf)
                                        if (read < 0) break
                                        output.write(buf, 0, read)
                                        copied += read
                                        onProgress(copied, totalBytes)
                                    }
                                    output.flush()
                                }
                            }

                            if (partFile.length() <= 0L) {
                                lastError = StormMegaApplication.appString(R.string.err_empty_download)
                                return@use
                            }
                            if (entry.fileSizeBytes > 0L && partFile.length() != entry.fileSizeBytes) {
                                partFile.delete()
                                lastError = StormMegaApplication.appString(R.string.err_download_failed)
                                return@use
                            }

                            return@withContext DownloadOutcome(
                                success = true,
                                file = partFile,
                                suggestedFileName = dispName,
                                httpStatusCode = response.code,
                            )
                        }
                    } catch (_: CancellationException) {
                        call.cancel()
                        return@withContext DownloadOutcome(
                            success = false,
                            errorMessage = StormMegaApplication.appString(R.string.err_cancelled),
                        )
                    } catch (t: Throwable) {
                        all404 = false
                        lastError = t.message ?: t::class.java.simpleName
                        if (isCancelled() || !currentCoroutineContext().isActive) {
                            call.cancel()
                            return@withContext DownloadOutcome(
                                success = false,
                                errorMessage = StormMegaApplication.appString(R.string.err_cancelled),
                            )
                        }
                    } finally {
                        activeCall.compareAndSet(call, null)
                    }

                    if (!retryWithoutRange) {
                        break
                    }
                }
            }
        } finally {
            completionHandle?.dispose()
        }

        if (all404) {
            return@withContext DownloadOutcome(
                success = false,
                httpStatusCode = 404,
                errorMessage = StormMegaApplication.appString(R.string.err_file_404),
            )
        }

        DownloadOutcome(
            success = false,
            httpStatusCode = lastStatus,
            errorMessage = lastError,
        )
    }

    private suspend fun executeGetString(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .build()
        val call = jsonClient.newCall(request)
        val completionHandle = currentCoroutineContext()[Job]?.invokeOnCompletion {
            call.cancel()
        }
        return try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("${StormMegaApplication.appString(R.string.err_http_fmt, response.code)} ($url)")
                }
                response.body?.string().orEmpty()
            }
        } finally {
            completionHandle?.dispose()
        }
    }

    private fun parseFileNameFromHeaders(xFilename: String?, contentDisposition: String?): String? {
        if (!xFilename.isNullOrBlank()) {
            val decoded = runCatching { URLDecoder.decode(xFilename.trim(), "UTF-8") }.getOrDefault(xFilename.trim())
            if (decoded.isNotBlank()) return decoded.substringAfterLast('/').substringAfterLast('\\')
        }
        if (contentDisposition.isNullOrBlank()) return null
        val utf8Match = Regex("""filename\*\s*=\s*(?:UTF-8''|utf-8'')([^;\r\n]+)""").find(contentDisposition)
        if (utf8Match != null) {
            val decoded = runCatching { URLDecoder.decode(utf8Match.groupValues[1].trim().trim('"'), "UTF-8") }.getOrNull()
            if (!decoded.isNullOrBlank()) return decoded.substringAfterLast('/').substringAfterLast('\\')
        }
        val match = Regex("""filename\*?=(?:UTF-8'')?"?([^";\r\n]+)"?""", RegexOption.IGNORE_CASE).find(contentDisposition)
        return match?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
    }

    private fun inferFilenameFromUrl(url: String, entry: SgwGameEntry): String {
        val tail = url.substringBefore('?').substringAfterLast('/').trim()
        val knownExts = arrayOf(".md", ".gen", ".smd", ".bin", ".68k", ".sgd", ".sms", ".gg", ".sg", ".sc", ".32x", ".cue", ".chd", ".iso", ".m3u", ".pico", ".zip", ".7z")
        if (knownExts.any { tail.endsWith(it, ignoreCase = true) }) {
            return tail
        }
        entry.fileName?.trim()?.takeIf { it.isNotBlank() }?.let { raw ->
            val clean = raw.substringAfterLast('/').substringAfterLast('\\').trim()
            if (clean.isNotBlank()) return clean
        }
        val safeBase = entry.title.replace(Regex("""[\\/:*?"<>|]"""), "_").trim().ifBlank { "game_${entry.id}" }
        val low = safeBase.lowercase()
        for (knownExt in knownExts) {
            if (low.endsWith(knownExt)) return safeBase
        }
        val defaultExt = when (entry.platform) {
            SgwPlatform.SEGA_CD, SgwPlatform.MEGA_CD -> "chd"
            SgwPlatform.SEGA_32X -> "32x"
            SgwPlatform.MASTER_SYSTEM, SgwPlatform.MARK_III -> "sms"
            SgwPlatform.GAME_GEAR -> "gg"
            SgwPlatform.SG_1000, SgwPlatform.SG_1000_II -> "sg"
            SgwPlatform.SC_3000 -> "sc"
            SgwPlatform.PICO, SgwPlatform.BEENA -> "bin"
            SgwPlatform.SYSTEM_E, SgwPlatform.SYSTEM_C, SgwPlatform.SYSTEM_C2, SgwPlatform.MEGA_TECH, SgwPlatform.MEGA_PLAY -> "zip"
            else -> "md"
        }
        return "$safeBase.$defaultExt"
    }
}
