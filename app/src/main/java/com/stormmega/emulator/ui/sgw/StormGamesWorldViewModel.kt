package com.stormmega.emulator.ui.sgw

import android.app.Application
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.combine
import android.content.Context
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.stormmega.emulator.R
import com.stormmega.emulator.data.BoxArtRepository
import com.stormmega.emulator.data.MegaPrefs
import com.stormmega.emulator.model.RomEntry
import com.stormmega.emulator.sgw.RomFileReplacementManager
import com.stormmega.emulator.sgw.SgwCatalogRepository
import com.stormmega.emulator.sgw.SgwCatalogSnapshot
import com.stormmega.emulator.sgw.SgwDownloadProgress
import com.stormmega.emulator.sgw.SgwGameEntry
import com.stormmega.emulator.sgw.SgwPlatform
import com.stormmega.emulator.sgw.SgwReplaceResult
import com.stormmega.emulator.sgw.SgwUpdateCandidate
import com.stormmega.emulator.sgw.SgwVersionMatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

enum class SgwStoreTab(val platform: SgwPlatform? = null) {
    ALL(null),
    GENESIS(SgwPlatform.GENESIS),
    MEGA_DRIVE(SgwPlatform.MEGA_DRIVE),
    NOMAD(SgwPlatform.NOMAD),
    TERADRIVE(SgwPlatform.TERADRIVE),
    SEGA_CD(SgwPlatform.SEGA_CD),
    MEGA_CD(SgwPlatform.MEGA_CD),
    SEGA_32X(SgwPlatform.SEGA_32X),
    MASTER_SYSTEM(SgwPlatform.MASTER_SYSTEM),
    MARK_III(SgwPlatform.MARK_III),
    GAME_GEAR(SgwPlatform.GAME_GEAR),
    SG_1000(SgwPlatform.SG_1000),
    SG_1000_II(SgwPlatform.SG_1000_II),
    SC_3000(SgwPlatform.SC_3000),
    PICO(SgwPlatform.PICO),
    BEENA(SgwPlatform.BEENA),
    SYSTEM_E(SgwPlatform.SYSTEM_E),
    SYSTEM_C(SgwPlatform.SYSTEM_C),
    SYSTEM_C2(SgwPlatform.SYSTEM_C2),
    MEGA_TECH(SgwPlatform.MEGA_TECH),
    MEGA_PLAY(SgwPlatform.MEGA_PLAY),
    TRANSLATIONS(null),
    UPDATES(null),
}

class StormGamesWorldViewModel(application: Application) : AndroidViewModel(application) {
    val snapshot: StateFlow<SgwCatalogSnapshot> = SgwCatalogRepository.snapshot
    val isLoading: StateFlow<Boolean> = SgwCatalogRepository.isLoading

    private val _selectedTab = MutableStateFlow(SgwStoreTab.ALL)
    val selectedTab: StateFlow<SgwStoreTab> = _selectedTab.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _downloadProgress = MutableStateFlow<SgwDownloadProgress?>(null)
    val downloadProgress: StateFlow<SgwDownloadProgress?> = _downloadProgress.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _highlightedRomUri = MutableStateFlow<String?>(null)
    val highlightedRomUri: StateFlow<String?> = _highlightedRomUri.asStateFlow()

    private val _lastReplaceResult = MutableStateFlow<SgwReplaceResult?>(null)
    val lastReplaceResult: StateFlow<SgwReplaceResult?> = _lastReplaceResult.asStateFlow()

    private val _installedRoms = MutableStateFlow<List<RomEntry>>(MegaPrefs.getCachedRoms())
    val installedRoms: StateFlow<List<RomEntry>> = _installedRoms.asStateFlow()

    private val _installedMetaByUri = MutableStateFlow(MegaPrefs.getSgwInstalledMeta())
    val installedMetaByUri = _installedMetaByUri.asStateFlow()

    private val _coverFilesByKey = MutableStateFlow<Map<String, File?>>(emptyMap())
    val coverFilesByKey: StateFlow<Map<String, File?>> = _coverFilesByKey.asStateFlow()

    private val inflightCoverKeys = ConcurrentHashMap.newKeySet<String>()
    private val failedCoverAtMs = ConcurrentHashMap<String, Long>()

    private var activeJob: Job? = null
    private val operationMutex = Mutex()
    private val cancelRequested = AtomicBoolean(false)

    init {
        viewModelScope.launch {
            combine(
                MegaPrefs.cachedRomsFlow,
                MegaPrefs.sgwInstalledMetaFlow,
            ) { roms, meta -> roms to meta }
                .distinctUntilChanged()
                .collect { (roms, meta) ->
                    _installedRoms.value = roms
                    _installedMetaByUri.value = meta
                    SgwCatalogRepository.recomputeUpdates(roms)
                }
        }
        refreshCatalog(force = false)
    }

    fun selectTab(tab: SgwStoreTab) {
        _selectedTab.value = tab
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setHighlightedRomUri(uri: String?) {
        _highlightedRomUri.value = uri
    }

    fun clearLastResult() {
        _lastReplaceResult.value = null
    }

    fun resolveCoverForEntry(entry: SgwGameEntry) {
        val key = entry.entryKey
        val existing = _coverFilesByKey.value[key]
        if (existing != null && existing.isFile && existing.length() > 128L) {
            return
        }
        val failedAt = failedCoverAtMs[key]
        if (failedAt != null && (System.currentTimeMillis() - failedAt) < 60_000L) {
            return
        }
        if (!inflightCoverKeys.add(key)) {
            return
        }
        val app = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val resolved = BoxArtRepository.resolveCoverFileForSgw(
                    context = app,
                    title = entry.title,
                    platform = entry.platform.toConsoleSystem(),
                    regions = entry.regions,
                    explicitCoverUrl = entry.coverUrl,
                )
                if (resolved != null && resolved.isFile && resolved.length() > 128L) {
                    failedCoverAtMs.remove(key)
                    _coverFilesByKey.update { current -> current + (key to resolved) }
                } else {
                    failedCoverAtMs[key] = System.currentTimeMillis()
                }
            } finally {
                inflightCoverKeys.remove(key)
            }
        }
    }

    fun onResume() {
        viewModelScope.launch {
            syncLocalLibraryFromDisk(getApplication())
            if (!isLoading.value) {
                refreshCatalog(force = false)
            }
        }
    }

    suspend fun syncLocalLibraryFromDisk(context: Context = getApplication()): List<RomEntry> {
        val existing = withContext(Dispatchers.IO) {
            MegaPrefs.pruneMissingCachedRoms(context)
        }
        _installedRoms.value = existing
        _installedMetaByUri.value = MegaPrefs.getSgwInstalledMeta()
        SgwCatalogRepository.recomputeUpdates(existing)
        return existing
    }

    fun refreshCatalog(force: Boolean = true) {
        viewModelScope.launch {
            val localRoms = withContext(Dispatchers.IO) {
                MegaPrefs.pruneMissingCachedRoms(getApplication())
            }
            _installedRoms.value = localRoms
            _installedMetaByUri.value = MegaPrefs.getSgwInstalledMeta()
            SgwCatalogRepository.refreshCatalog(localRoms, forceRefresh = force)
        }
    }

    fun downloadGame(entry: SgwGameEntry) {
        if (_isBusy.value || operationMutex.isLocked || activeJob?.isActive == true) return
        val app = getApplication<Application>()
        cancelRequested.set(false)
        activeJob = viewModelScope.launch {
            operationMutex.withLock {
                _isBusy.value = true
                try {
                    val statusText = app.getString(R.string.sgw_downloading_status)
                    _downloadProgress.value = SgwDownloadProgress(
                        entryId = entry.id,
                        title = entry.title,
                        downloadedBytes = 0L,
                        totalBytes = entry.fileSizeBytes,
                        statusText = statusText,
                    )
                    var lastProgressMs = 0L
                    val onProgress: (Long, Long) -> Unit = { dl, total ->
                        val now = SystemClock.elapsedRealtime()
                        if ((total > 0L && dl >= total) || now - lastProgressMs >= 100L) {
                            lastProgressMs = now
                            _downloadProgress.value = SgwDownloadProgress(
                                entryId = entry.id,
                                title = entry.title,
                                downloadedBytes = dl,
                                totalBytes = total,
                                statusText = statusText,
                            )
                        }
                    }
                    val existingRom = SgwVersionMatcher.findExistingRomForReplacement(
                        entry = entry,
                        localRoms = _installedRoms.value,
                        installedMetaByUri = _installedMetaByUri.value,
                        updates = snapshot.value.updates,
                    )
                    val result = if (existingRom != null) {
                        RomFileReplacementManager.downloadAndReplaceRom(
                            context = app,
                            oldRom = existingRom,
                            entry = entry,
                            onProgress = onProgress,
                            isCancelled = { cancelRequested.get() },
                        )
                    } else {
                        SgwCatalogRepository.downloadEntry(
                            context = app,
                            entry = entry,
                            onProgress = onProgress,
                            isCancelled = { cancelRequested.get() },
                        )
                    }
                    _downloadProgress.value = null
                    _lastReplaceResult.value = result
                    if (result.success) {
                        syncLocalLibraryFromDisk(app)
                    }
                } finally {
                    _downloadProgress.value = null
                    _isBusy.value = false
                }
            }
        }
    }

    fun updateInstalledRom(candidate: SgwUpdateCandidate) {
        if (_isBusy.value || operationMutex.isLocked || activeJob?.isActive == true) return
        val app = getApplication<Application>()
        cancelRequested.set(false)
        activeJob = viewModelScope.launch {
            operationMutex.withLock {
                _isBusy.value = true
                try {
                    val statusText = app.getString(R.string.sgw_updating_migrating_status)
                    _downloadProgress.value = SgwDownloadProgress(
                        entryId = candidate.remoteEntry.id,
                        title = candidate.remoteEntry.title,
                        downloadedBytes = 0L,
                        totalBytes = candidate.remoteEntry.fileSizeBytes,
                        statusText = statusText,
                    )
                    var lastProgressMs = 0L
                    val result = SgwCatalogRepository.updateLocalRom(
                        context = app,
                        candidate = candidate,
                        onProgress = { dl, total ->
                            val now = SystemClock.elapsedRealtime()
                            if ((total > 0L && dl >= total) || now - lastProgressMs >= 100L) {
                                lastProgressMs = now
                                _downloadProgress.value = SgwDownloadProgress(
                                    entryId = candidate.remoteEntry.id,
                                    title = candidate.remoteEntry.title,
                                    downloadedBytes = dl,
                                    totalBytes = total,
                                    statusText = statusText,
                                )
                            }
                        },
                        isCancelled = { cancelRequested.get() },
                    )
                    _downloadProgress.value = null
                    _lastReplaceResult.value = result
                    if (result.success) {
                        syncLocalLibraryFromDisk(app)
                    }
                } finally {
                    _downloadProgress.value = null
                    _isBusy.value = false
                }
            }
        }
    }

    fun cancelDownload() {
        cancelRequested.set(true)
        activeJob?.cancel()
        _downloadProgress.value = null
    }

    override fun onCleared() {
        cancelRequested.set(true)
        activeJob?.cancel()
        super.onCleared()
    }
}
