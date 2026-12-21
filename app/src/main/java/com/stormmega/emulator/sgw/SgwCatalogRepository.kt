package com.stormmega.emulator.sgw

import android.content.Context
import com.stormmega.emulator.data.MegaPrefs
import com.stormmega.emulator.model.RomEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Locale

object SgwCatalogRepository {
    private val _snapshot = MutableStateFlow(SgwCatalogSnapshot())
    val snapshot: StateFlow<SgwCatalogSnapshot> = _snapshot.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val refreshMutex = Mutex()
    @Volatile
    private var lastCoverCatalogAttemptMs: Long = 0L

    suspend fun ensureCatalogForCoverFallback(): SgwCatalogSnapshot {
        val current = _snapshot.value
        if (current.allMainGames.isNotEmpty() || current.translations.isNotEmpty()) {
            return current
        }
        val now = System.currentTimeMillis()
        if (now - lastCoverCatalogAttemptMs < 5 * 60_000L) {
            return current
        }
        lastCoverCatalogAttemptMs = now
        return runCatching {
            refreshCatalog(localRoms = emptyList(), forceRefresh = false)
        }.getOrDefault(_snapshot.value)
    }

    suspend fun refreshCatalog(localRoms: List<RomEntry>, forceRefresh: Boolean = false): SgwCatalogSnapshot {
        return refreshMutex.withLock {
            val current = _snapshot.value
            val now = System.currentTimeMillis()
            val hasCachedCatalog = current.allMainGames.isNotEmpty() || current.translations.isNotEmpty()
            if (!forceRefresh && current.fetchedAtEpochMs > 0L && hasCachedCatalog && now - current.fetchedAtEpochMs < 15 * 60_000L) {
                val installedMeta = MegaPrefs.getSgwInstalledMeta()
                val updates = withContext(Dispatchers.Default) {
                    SgwVersionMatcher.findUpdates(
                        localRoms = localRoms,
                        mainEntries = current.allMainGames,
                        translationEntries = current.translations,
                        installedMetaByUri = installedMeta,
                    )
                }
                val updated = current.copy(updates = updates)
                _snapshot.value = updated
                return@withLock updated
            }

            _isLoading.value = true
            try {
                val fetched = withContext(Dispatchers.IO) {
                    coroutineScope {
                        val queryPlatforms = SgwPlatform.entries.filter { it.queryApi }
                        val mainDeferreds = queryPlatforms.associateWith { platform ->
                            async { SgwApiClient.fetchGames(platform) }
                        }
                        val transDeferreds = queryPlatforms.associateWith { platform ->
                            async { SgwApiClient.fetchTranslatedGames(platform) }
                        }
                        val overviewDeferred = async { SgwApiClient.fetchTranslationsOverview() }

                        val mainResults = mainDeferreds.mapValues { (_, def) -> def.await() }
                        val transResults = transDeferreds.mapValues { (_, def) -> def.await() }
                        val overviewRes = overviewDeferred.await()

                        val rawByPlatform = mainResults.mapValues { (_, res) ->
                            res.getOrDefault(emptyList()).distinctBy { it.platform to it.id }
                        }
                        val perPlatformTranslations = transResults.values.flatMap { it.getOrDefault(emptyList()) }
                        val overviewTranslations = overviewRes.getOrDefault(emptyList())
                        val rawTranslations = mergeTranslationSources(perPlatformTranslations, overviewTranslations)

                        val transByPlatformId = rawTranslations.associateBy { it.platform to it.id }
                        val transById = rawTranslations.associateBy { it.id }
                        val allMain = rawByPlatform.values.flatten()
                        val mainByPlatformId = allMain.associateBy { it.platform to it.id }
                        val mainById = allMain.associateBy { it.id }

                        fun buildPlatformEntries(platform: SgwPlatform): List<SgwGameEntry> {
                            return deduplicateCatalogEntries(
                                rawByPlatform[platform].orEmpty().map { main ->
                                    val trans = transByPlatformId[main.platform to main.id] ?: transById[main.id]
                                    enrichMainWithTranslation(main, trans)
                                },
                            )
                        }

                        val gamesByPlatform = queryPlatforms.associateWith { buildPlatformEntries(it) }
                        val translations = deduplicateCatalogEntries(
                            rawTranslations.map { trans ->
                                val main = mainByPlatformId[trans.platform to trans.id] ?: mainById[trans.id]
                                enrichTranslationWithMain(trans, main)
                            },
                        )

                        val errors = mainResults.values.mapNotNull { it.exceptionOrNull()?.message } +
                            transResults.values.mapNotNull { it.exceptionOrNull()?.message }
                        val allMainEntries = gamesByPlatform.values.flatten()
                        val allEmpty = allMainEntries.isEmpty() && translations.isEmpty()
                        val err = errors.takeIf { allEmpty }?.firstOrNull()

                        val installedMeta = MegaPrefs.getSgwInstalledMeta()
                        val updates = withContext(Dispatchers.Default) {
                            SgwVersionMatcher.findUpdates(
                                localRoms = localRoms,
                                mainEntries = allMainEntries,
                                translationEntries = translations,
                                installedMetaByUri = installedMeta,
                            )
                        }
                        SgwCatalogSnapshot(
                            gamesByPlatform = gamesByPlatform,
                            translations = translations,
                            updates = updates,
                            fetchedAtEpochMs = if (errors.isEmpty()) System.currentTimeMillis() else 0L,
                            errorMessage = err,
                        )
                    }
                }
                _snapshot.value = fetched
                fetched
            } finally {
                _isLoading.value = false
            }
        }
    }

    suspend fun recomputeUpdates(localRoms: List<RomEntry>) {
        val current = _snapshot.value
        if (current.allMainGames.isEmpty() && current.translations.isEmpty()) {
            return
        }
        val installedMeta = MegaPrefs.getSgwInstalledMeta()
        val updates = withContext(Dispatchers.Default) {
            SgwVersionMatcher.findUpdates(
                localRoms = localRoms,
                mainEntries = current.allMainGames,
                translationEntries = current.translations,
                installedMetaByUri = installedMeta,
            )
        }
        _snapshot.value = current.copy(updates = updates)
    }

    suspend fun downloadEntry(
        context: Context,
        entry: SgwGameEntry,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
        isCancelled: () -> Boolean,
    ): SgwReplaceResult {
        return RomFileReplacementManager.downloadNewRom(context, entry, onProgress, isCancelled)
    }

    suspend fun updateLocalRom(
        context: Context,
        candidate: SgwUpdateCandidate,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
        isCancelled: () -> Boolean,
    ): SgwReplaceResult {
        return RomFileReplacementManager.downloadAndReplaceRom(
            context = context,
            oldRom = candidate.localRom,
            entry = candidate.remoteEntry,
            onProgress = onProgress,
            isCancelled = isCancelled,
        )
    }

    private fun enrichMainWithTranslation(main: SgwGameEntry, trans: SgwGameEntry?): SgwGameEntry {
        if (trans == null) return main
        if (!(main.id == trans.id && SgwVersionMatcher.isTranslatedCatalogEntry(main)) && !main.hasTranslation) {
            return main
        }
        val effectiveRelId = trans.translationReleaseId?.takeIf { it > 0 } ?: main.translationReleaseId?.takeIf { it > 0 }
        val combinedUrls = (
            listOfNotNull(effectiveRelId?.let { "${SgwApiClient.BASE_URL}/dl/$it" }) +
                listOf(trans.downloadUrl) +
                trans.fallbackDownloadUrls +
                listOfNotNull(trans.fallbackDownloadUrl) +
                listOf(main.downloadUrl) +
                main.fallbackDownloadUrls +
                listOfNotNull(main.fallbackDownloadUrl) +
                listOf(
                    "${SgwApiClient.BASE_URL}/dl/game/${main.id}",
                    "${SgwApiClient.BASE_URL}/api/games/${main.id}/download",
                )
            )
            .filter { it.isNotBlank() }
            .distinct()
        val primaryUrl = combinedUrls.firstOrNull() ?: main.downloadUrl
        val fallbacks = combinedUrls.drop(1)
        val preservedGameVersion = main.gameVersion?.takeIf { it.isNotBlank() }
            ?: main.version.takeIf { it.isNotBlank() }
            ?: trans.gameVersion?.takeIf { it.isNotBlank() }
        return main.copy(
            version = preservedGameVersion ?: main.version,
            gameVersion = preservedGameVersion,
            coverUrl = main.coverUrl ?: trans.coverUrl,
            downloadUrl = primaryUrl,
            fallbackDownloadUrl = fallbacks.firstOrNull(),
            fallbackDownloadUrls = fallbacks,
            hasTranslation = true,
            translationReleaseId = trans.translationReleaseId ?: main.translationReleaseId,
            translatorTeam = trans.translatorTeam?.takeIf { it.isNotBlank() } ?: main.translatorTeam,
            translationVersion = trans.translationVersion?.takeIf { it.isNotBlank() } ?: main.translationVersion,
            translationType = trans.translationType?.takeIf { it.isNotBlank() } ?: main.translationType,
            translationProgress = trans.translationProgress ?: main.translationProgress,
            translationNotes = trans.translationNotes?.takeIf { it.isNotBlank() } ?: main.translationNotes,
            isStormTeam = trans.isStormTeam || main.isStormTeam,
            fileSizeBytes = if (main.fileSizeBytes > 0L) main.fileSizeBytes else trans.fileSizeBytes,
            regions = main.regions.ifEmpty { trans.regions },
            codeName = main.codeName ?: trans.codeName,
            serialId = main.serialId ?: trans.serialId,
            md5 = trans.md5?.takeIf { it.isNotBlank() } ?: main.md5,
            crc = trans.crc?.takeIf { it.isNotBlank() } ?: main.crc,
            chdSha1 = trans.chdSha1?.takeIf { it.isNotBlank() } ?: main.chdSha1,
            fileName = trans.fileName?.takeIf { it.isNotBlank() } ?: main.fileName,
        )
    }

    private fun enrichTranslationWithMain(trans: SgwGameEntry, main: SgwGameEntry?): SgwGameEntry {
        if (main == null) return trans
        val effectiveRelId = trans.translationReleaseId?.takeIf { it > 0 } ?: main.translationReleaseId?.takeIf { it > 0 }
        val combinedUrls = (
            listOfNotNull(effectiveRelId?.let { "${SgwApiClient.BASE_URL}/dl/$it" }) +
                listOf(trans.downloadUrl) +
                trans.fallbackDownloadUrls +
                listOfNotNull(trans.fallbackDownloadUrl) +
                listOf(main.downloadUrl) +
                main.fallbackDownloadUrls +
                listOfNotNull(main.fallbackDownloadUrl) +
                listOf(
                    "${SgwApiClient.BASE_URL}/dl/game/${trans.id}",
                    "${SgwApiClient.BASE_URL}/api/games/${trans.id}/download",
                )
            )
            .filter { it.isNotBlank() }
            .distinct()
        val primaryUrl = combinedUrls.firstOrNull() ?: trans.downloadUrl
        val fallbacks = combinedUrls.drop(1)
        val resolvedGameVersion = trans.gameVersion?.takeIf { it.isNotBlank() }
            ?: main.gameVersion?.takeIf { it.isNotBlank() }
            ?: main.version.takeIf { it.isNotBlank() }
            ?: trans.version
        return trans.copy(
            codeName = trans.codeName ?: main.codeName,
            serialId = trans.serialId ?: main.serialId,
            regions = trans.regions.ifEmpty { main.regions },
            coverUrl = trans.coverUrl ?: main.coverUrl,
            version = resolvedGameVersion,
            gameVersion = resolvedGameVersion.takeIf { it.isNotBlank() },
            translationVersion = trans.translationVersion?.takeIf { it.isNotBlank() } ?: main.translationVersion,
            fileSizeBytes = if (trans.fileSizeBytes > 0L) trans.fileSizeBytes else main.fileSizeBytes,
            downloadUrl = primaryUrl,
            fallbackDownloadUrl = fallbacks.firstOrNull(),
            fallbackDownloadUrls = fallbacks,
            md5 = trans.md5?.takeIf { it.isNotBlank() } ?: main.md5,
            crc = trans.crc?.takeIf { it.isNotBlank() } ?: main.crc,
            chdSha1 = trans.chdSha1?.takeIf { it.isNotBlank() } ?: main.chdSha1,
            fileName = trans.fileName?.takeIf { it.isNotBlank() } ?: main.fileName,
        )
    }

    private data class BaseGroupKey(
        val platform: SgwPlatform,
        val normalizedTitle: String,
        val regionKey: String,
        val baseVersion: String,
    )

    private data class TranslationVariantKey(
        val translatorKey: String,
        val translationVersion: String,
    )

    internal fun deduplicateCatalogEntries(entries: List<SgwGameEntry>): List<SgwGameEntry> {
        if (entries.size <= 1) {
            return entries.map(::normalizeTranslatedVersion)
        }

        val byBaseGroup = LinkedHashMap<BaseGroupKey, MutableList<SgwGameEntry>>()
        for (entry in entries) {
            val regionKey = SgwVersionMatcher.normalizeRegions(entry.regions)
                .distinct()
                .sorted()
                .joinToString(",")
            val baseVer = SgwVersionMatcher.baseGameVersion(entry).ifBlank { "1.0" }
            val key = BaseGroupKey(
                platform = entry.platform,
                normalizedTitle = entry.normalizedTitle,
                regionKey = regionKey,
                baseVersion = baseVer,
            )
            byBaseGroup.getOrPut(key) { ArrayList() }.add(entry)
        }

        val out = ArrayList<SgwGameEntry>(entries.size)
        for (group in byBaseGroup.values) {
            val untranslated = ArrayList<SgwGameEntry>()
            val translated = ArrayList<SgwGameEntry>()
            for (item in group) {
                if (SgwVersionMatcher.isTranslatedCatalogEntry(item)) {
                    translated.add(item)
                } else {
                    untranslated.add(item)
                }
            }

            if (untranslated.isNotEmpty()) {
                out.add(mergeDuplicates(untranslated))
            }

            if (translated.isNotEmpty()) {
                val rich = translated.filterNot(::isBareLegacyStub)
                val activeTranslated = if (rich.isNotEmpty()) rich else translated
                val byVariant = LinkedHashMap<TranslationVariantKey, MutableList<SgwGameEntry>>()
                for (item in activeTranslated) {
                    val tKey = item.translatorTeam?.trim()?.lowercase(Locale.ROOT).orEmpty()
                    val vKey = item.translationVersion
                        ?.let(SgwApiClient::stripVersionPrefix)
                        ?.takeIf { it.isNotBlank() }
                        ?: "1.0"
                    byVariant.getOrPut(TranslationVariantKey(tKey, vKey)) { ArrayList() }.add(item)
                }
                for (variantGroup in byVariant.values) {
                    out.add(normalizeTranslatedVersion(mergeDuplicates(variantGroup)))
                }
            }
        }
        return out
    }

    private fun isBareLegacyStub(entry: SgwGameEntry): Boolean {
        return entry.hasTranslation &&
            entry.translatorTeam.isNullOrBlank() &&
            entry.translationVersion.isNullOrBlank() &&
            entry.translationReleaseId == null
    }

    private fun normalizeTranslatedVersion(entry: SgwGameEntry): SgwGameEntry {
        if (!SgwVersionMatcher.isTranslatedCatalogEntry(entry)) return entry
        val clean = entry.translationVersion
            ?.let(SgwApiClient::stripVersionPrefix)
            ?.takeIf { it.isNotBlank() }
            ?: "1.0"
        return if (clean == entry.translationVersion) entry else entry.copy(translationVersion = clean)
    }

    internal fun mergeTranslationSources(
        perPlatform: List<SgwGameEntry>,
        overview: List<SgwGameEntry>,
    ): List<SgwGameEntry> {
        if (overview.isEmpty()) return perPlatform.distinctBy { it.platform to it.id }
        if (perPlatform.isEmpty()) return overview.distinctBy { it.platform to it.id }
        val grouped = LinkedHashMap<Pair<SgwPlatform, Int>, MutableList<SgwGameEntry>>()
        for (item in perPlatform) {
            grouped.getOrPut(item.platform to item.id) { ArrayList(2) }.add(item)
        }
        for (item in overview) {
            grouped.getOrPut(item.platform to item.id) { ArrayList(2) }.add(item)
        }
        val merged = ArrayList<SgwGameEntry>(grouped.size)
        for (group in grouped.values) {
            merged.add(mergeDuplicates(group))
        }
        return merged
    }

    private fun mergeDuplicates(group: List<SgwGameEntry>): SgwGameEntry {
        if (group.size == 1) return group[0]
        val best = group.maxWithOrNull(compareBy<SgwGameEntry> { entryRichnessScore(it) }.thenBy { -it.id })
            ?: group[0]

        val bestRelId = best.translationReleaseId?.takeIf { it > 0 }
            ?: group.firstNotNullOfOrNull { it.translationReleaseId?.takeIf { id -> id > 0 } }
        val mergedUrls = (
            listOfNotNull(bestRelId?.let { "${SgwApiClient.BASE_URL}/dl/$it" }) +
                group.flatMap { listOf(it.downloadUrl) + it.fallbackDownloadUrls + listOfNotNull(it.fallbackDownloadUrl) }
            )
            .filter { it.isNotBlank() }
            .distinct()
        val primaryUrl = mergedUrls.firstOrNull().orEmpty()
        val fallbackUrls = mergedUrls.drop(1)

        return best.copy(
            downloadUrl = primaryUrl,
            fallbackDownloadUrl = fallbackUrls.firstOrNull(),
            fallbackDownloadUrls = fallbackUrls,
            codeName = best.codeName ?: group.firstNotNullOfOrNull { it.codeName?.takeIf(String::isNotBlank) },
            serialId = best.serialId ?: group.firstNotNullOfOrNull { it.serialId?.takeIf(String::isNotBlank) },
            coverUrl = best.coverUrl ?: group.firstNotNullOfOrNull { it.coverUrl?.takeIf(String::isNotBlank) },
            fileSizeBytes = if (best.fileSizeBytes > 0L) best.fileSizeBytes else group.maxOf { it.fileSizeBytes },
            md5 = best.md5?.takeIf(String::isNotBlank) ?: group.firstNotNullOfOrNull { it.md5?.takeIf(String::isNotBlank) },
            crc = best.crc?.takeIf(String::isNotBlank) ?: group.firstNotNullOfOrNull { it.crc?.takeIf(String::isNotBlank) },
            chdSha1 = best.chdSha1?.takeIf(String::isNotBlank) ?: group.firstNotNullOfOrNull { it.chdSha1?.takeIf(String::isNotBlank) },
            fileName = best.fileName?.takeIf(String::isNotBlank) ?: group.firstNotNullOfOrNull { it.fileName?.takeIf(String::isNotBlank) },
            gameVersion = best.gameVersion ?: group.firstNotNullOfOrNull { it.gameVersion?.takeIf(String::isNotBlank) },
            regions = best.regions.ifEmpty { group.firstOrNull { it.regions.isNotEmpty() }?.regions.orEmpty() },
            releaseYear = best.releaseYear ?: group.firstNotNullOfOrNull { it.releaseYear },
            translationReleaseId = bestRelId,
            translationVersion = best.translationVersion?.takeIf(String::isNotBlank) ?: group.firstNotNullOfOrNull { it.translationVersion?.takeIf(String::isNotBlank) },
            translatorTeam = best.translatorTeam?.takeIf(String::isNotBlank) ?: group.firstNotNullOfOrNull { it.translatorTeam?.takeIf(String::isNotBlank) },
            translationType = best.translationType ?: group.firstNotNullOfOrNull { it.translationType?.takeIf(String::isNotBlank) },
            translationProgress = best.translationProgress ?: group.firstNotNullOfOrNull { it.translationProgress },
            translationNotes = best.translationNotes ?: group.firstNotNullOfOrNull { it.translationNotes?.takeIf(String::isNotBlank) },
        )
    }

    private fun entryRichnessScore(entry: SgwGameEntry): Int {
        var score = 0
        if (entry.isStormTeam) score += 16
        if (!entry.translatorTeam.isNullOrBlank()) score += 8
        if (!entry.translationVersion.isNullOrBlank()) score += 4
        if (entry.translationReleaseId != null) score += 8
        if (!entry.codeName.isNullOrBlank()) score += 4
        if (!entry.serialId.isNullOrBlank()) score += 2
        if (!entry.coverUrl.isNullOrBlank()) score += 2
        if (entry.fileSizeBytes > 0L) score += 2
        if (!entry.md5.isNullOrBlank() || !entry.crc.isNullOrBlank() || !entry.chdSha1.isNullOrBlank()) score += 2
        if (!entry.fileName.isNullOrBlank()) score += 1
        return score
    }
}
