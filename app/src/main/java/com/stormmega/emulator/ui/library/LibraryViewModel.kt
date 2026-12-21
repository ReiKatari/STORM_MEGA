package com.stormmega.emulator.ui.library

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stormmega.emulator.data.BoxArtRepository
import com.stormmega.emulator.data.MegaPrefs
import com.stormmega.emulator.data.RetroAchievementsClient
import com.stormmega.emulator.data.RomDeleteResult
import com.stormmega.emulator.data.RomDeleteStatus
import com.stormmega.emulator.data.RomDeletionHelper
import com.stormmega.emulator.data.RomRepository
import com.stormmega.emulator.model.RomEntry
import com.stormmega.emulator.model.RomFilter
import com.stormmega.emulator.model.RomModFilter
import com.stormmega.emulator.model.RomModFilterOption
import com.stormmega.emulator.model.RomModTagExtractor
import com.stormmega.emulator.model.RomSortMode
import com.stormmega.emulator.model.RomViewMode
import com.stormmega.emulator.sgw.SgwCatalogRepository
import com.stormmega.emulator.sgw.SgwCatalogSnapshot
import com.stormmega.emulator.sgw.SgwDirectPlayManager
import com.stormmega.emulator.sgw.SgwInstalledMeta
import com.stormmega.emulator.utils.RemovableStorageHelper
import com.stormmega.emulator.utils.StorageVolumeDescriptor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

data class LibraryUiState(
    val roms: List<RomEntry> = emptyList(),
    val localRoms: List<RomEntry> = emptyList(),
    val sgwSnapshot: SgwCatalogSnapshot = SgwCatalogSnapshot(),
    val sgwDirectPlayEnabled: Boolean = false,
    val cloudFavoriteUris: Set<String> = emptySet(),
    val filteredRoms: List<RomEntry> = emptyList(),
    val continuePlayingRoms: List<RomEntry> = emptyList(),
    val quickResumeHasSave: Boolean = false,
    val quickResumeSaveTimestampMs: Long? = null,
    val boxArtMap: Map<String, String> = emptyMap(),
    val installedMetaByUri: Map<String, SgwInstalledMeta> = emptyMap(),
    val romsWithSaves: Set<String> = emptySet(),
    val confirmedRaHashes: Set<String> = emptySet(),
    val availableModOptions: List<RomModFilterOption> = emptyList(),
    val totalModRomsCount: Int = 0,
    val filter: RomFilter = RomFilter.ALL,
    val modFilter: RomModFilter = RomModFilter.NONE,
    val sortMode: RomSortMode = RomSortMode.TITLE,
    val sortAscending: Boolean = true,
    val viewMode: RomViewMode = RomViewMode.LIST,
    val searchQuery: String = "",
    val isScanning: Boolean = false,
    val hasConfiguredFolders: Boolean = false,
    val hasNearbyRooms: Boolean = false,
    val storageVolumes: List<StorageVolumeDescriptor> = emptyList(),
)

class LibraryViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    private var initialized = false
    private val scanMutex = Mutex()
    private var scanJob: Job? = null
    private var coverLoadJob: Job? = null
    private var sgwUpdateCheckJob: Job? = null
    private var raBadgeJob: Job? = null
    private var savesIndexJob: Job? = null

    init {
        viewModelScope.launch {
            MegaPrefs.cachedRomsFlow.collect { cached ->
                if (!_uiState.value.isScanning && cached.isNotEmpty()) {
                    applyRomsUpdate(cached)
                }
            }
        }
        viewModelScope.launch {
            MegaPrefs.sgwInstalledMetaFlow.collect { meta ->
                _uiState.update { cur ->
                    recomputeDerived(cur.copy(installedMetaByUri = meta))
                }
            }
        }
        viewModelScope.launch {
            SgwCatalogRepository.snapshot.collect { snap ->
                _uiState.update { cur ->
                    recomputeDerived(cur.copy(sgwSnapshot = snap))
                }
            }
        }
        viewModelScope.launch {
            MegaPrefs.coreConfigFlow
                .map { it.sgwDirectPlayEnabled }
                .distinctUntilChanged()
                .collect { enabled ->
                    _uiState.update { cur ->
                        recomputeDerived(cur.copy(sgwDirectPlayEnabled = enabled))
                    }
                    if (enabled && SgwCatalogRepository.snapshot.value.allMainGames.isEmpty()) {
                        SgwCatalogRepository.refreshCatalog(_uiState.value.localRoms, forceRefresh = false)
                    }
                }
        }
    }

    fun initialize(context: Context) {
        if (initialized) return
        initialized = true
        val initialFilter = RomFilter.ALL
        val initialSort = MegaPrefs.getRomSortMode()
        val initialAsc = initialSort == RomSortMode.TITLE || initialSort == RomSortMode.PLATFORM
        val initialView = MegaPrefs.getRomViewMode()
        val initialRoms = MegaPrefs.cachedRomsFlow.value
        val initialMeta = MegaPrefs.sgwInstalledMetaFlow.value
        val directPlay = MegaPrefs.coreConfigState.value.sgwDirectPlayEnabled
        val cloudFavs = MegaPrefs.getCloudFavoriteUris()
        val hasFolders = MegaPrefs.getRomFolders().isNotEmpty()
        val appContext = context.applicationContext
        _uiState.update { cur ->
            recomputeDerived(
                cur.copy(
                    localRoms = initialRoms,
                    roms = initialRoms,
                    installedMetaByUri = initialMeta,
                    sgwSnapshot = SgwCatalogRepository.snapshot.value,
                    sgwDirectPlayEnabled = directPlay,
                    cloudFavoriteUris = cloudFavs,
                    filter = initialFilter,
                    sortMode = initialSort,
                    sortAscending = initialAsc,
                    viewMode = initialView,
                    hasConfiguredFolders = hasFolders,
                ),
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            val volumes = runCatching { RemovableStorageHelper.listStorageVolumes(appContext) }.getOrDefault(emptyList())
            val foldersNow = runCatching { MegaPrefs.getRomFolders().isNotEmpty() }.getOrDefault(hasFolders)
            _uiState.update { it.copy(storageVolumes = volumes, hasConfiguredFolders = foldersNow) }
        }
        if (directPlay && SgwCatalogRepository.snapshot.value.allMainGames.isEmpty()) {
            viewModelScope.launch {
                SgwCatalogRepository.refreshCatalog(initialRoms, forceRefresh = false)
            }
        }
    }

    fun refreshStorageVolumes(context: Context) {
        val appContext = context.applicationContext
        viewModelScope.launch(Dispatchers.IO) {
            val volumes = runCatching { RemovableStorageHelper.listStorageVolumes(appContext, forceRefresh = true) }.getOrDefault(emptyList())
            _uiState.update { it.copy(storageVolumes = volumes) }
        }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { cur -> recomputeDerived(cur.copy(searchQuery = query)) }
    }

    fun setFilter(filter: RomFilter) {
        MegaPrefs.setRomFilter(filter)
        _uiState.update { cur ->
            val nextMod = if (filter == RomFilter.ALL) RomModFilter.NONE else cur.modFilter
            recomputeDerived(cur.copy(filter = filter, modFilter = nextMod))
        }
    }

    fun toggleModFilter(selection: RomModFilter) {
        _uiState.update { cur ->
            val next = if (cur.modFilter == selection) RomModFilter.NONE else selection
            recomputeDerived(cur.copy(modFilter = next))
        }
    }

    fun toggleSort(mode: RomSortMode) {
        _uiState.update { cur ->
            val nextAsc: Boolean
            val nextMode: RomSortMode
            if (mode == cur.sortMode) {
                nextMode = cur.sortMode
                nextAsc = !cur.sortAscending
            } else {
                nextMode = mode
                nextAsc = mode == RomSortMode.TITLE || mode == RomSortMode.PLATFORM
                MegaPrefs.setRomSortMode(mode)
            }
            recomputeDerived(cur.copy(sortMode = nextMode, sortAscending = nextAsc))
        }
    }

    fun toggleViewMode() {
        _uiState.update { cur ->
            val next = if (cur.viewMode == RomViewMode.GRID) RomViewMode.LIST else RomViewMode.GRID
            MegaPrefs.setRomViewMode(next)
            cur.copy(viewMode = next)
        }
    }

    fun refreshDerivedForDisplayMode() {
        _uiState.update { cur -> recomputeDerived(cur) }
    }

    fun toggleFavorite(rom: RomEntry) {
        if (rom.isCloudSgw || rom.uriString.startsWith("sgw://")) {
            val nextCloudFavs = MegaPrefs.toggleCloudFavorite(rom.uriString)
            _uiState.update { cur ->
                recomputeDerived(cur.copy(cloudFavoriteUris = nextCloudFavs))
            }
            return
        }
        val updated = _uiState.value.localRoms.map {
            if (it.uriString == rom.uriString) it.copy(isFavorite = !it.isFavorite) else it
        }
        applyRomsUpdate(updated)
        MegaPrefs.saveCachedRoms(updated)
    }

    fun deleteLocalRom(context: Context, rom: RomEntry, onResult: (RomDeleteResult) -> Unit) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                RomDeletionHelper.deleteLocalRom(context, rom)
            }
            if (result.status == RomDeleteStatus.DELETED) {
                val updated = _uiState.value.localRoms.filterNot { it.uriString == rom.uriString }
                applyRomsUpdate(updated)
                SgwCatalogRepository.recomputeUpdates(updated)
            }
            onResult(result)
        }
    }

    fun linkSoftPatch(rom: RomEntry, uri: Uri) {
        if (rom.isCloudSgw || rom.uriString.startsWith("sgw://")) return
        val updated = _uiState.value.localRoms.map {
            if (it.uriString == rom.uriString) it.copy(softPatchUri = uri.toString()) else it
        }
        applyRomsUpdate(updated)
        MegaPrefs.saveCachedRoms(updated)
    }

    fun markRomHasSave(uriString: String) {
        _uiState.update { cur ->
            recomputeDerived(cur.copy(romsWithSaves = cur.romsWithSaves + uriString))
        }
    }

    fun saveCustomCover(context: Context, rom: RomEntry, uri: Uri, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val saved = BoxArtRepository.saveCustomCover(context, rom, uri)
            if (saved != null) {
                _uiState.update { cur ->
                    cur.copy(boxArtMap = cur.boxArtMap + (rom.uriString to saved))
                }
                onResult(true)
            } else {
                onResult(false)
            }
        }
    }

    fun clearCustomCover(context: Context, rom: RomEntry, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val removed = withContext(Dispatchers.IO) {
                BoxArtRepository.clearCustomCover(context, rom)
            }
            val cfg = MegaPrefs.coreConfigState.value
            val fallback = withContext(Dispatchers.IO) {
                BoxArtRepository.getCachedBoxArtPath(
                    context,
                    rom,
                    allowLibretro = cfg.showLibretroCovers,
                    allowRa = cfg.showRaCovers,
                )
            }
            _uiState.update { cur ->
                val nextMap = if (fallback != null) {
                    cur.boxArtMap + (rom.uriString to fallback)
                } else {
                    cur.boxArtMap - rom.uriString
                }
                cur.copy(boxArtMap = nextMap)
            }
            onResult(removed)
        }
    }

    fun rescanLibrary(context: Context, forceRescan: Boolean = false) {
        if (!forceRescan && (scanJob?.isActive == true || scanMutex.isLocked)) return
        if (!RomRepository.hasAnyScanSource(context)) {
            scanJob?.cancel()
            MegaPrefs.saveCachedRoms(emptyList())
            MegaPrefs.saveSgwInstalledMetaMap(emptyMap())
            _uiState.update { cur ->
                recomputeDerived(
                    cur.copy(
                        localRoms = emptyList(),
                        installedMetaByUri = emptyMap(),
                        isScanning = false,
                        hasConfiguredFolders = false,
                    ),
                )
            }
            sgwUpdateCheckJob?.cancel()
            sgwUpdateCheckJob = viewModelScope.launch { SgwCatalogRepository.recomputeUpdates(emptyList()) }
            return
        }
        if (forceRescan) {
            scanJob?.cancel()
        }
        val appContext = context.applicationContext
        val configuredFolders = MegaPrefs.getRomFolders().isNotEmpty()
        scanJob = viewModelScope.launch {
            scanMutex.withLock {
                _uiState.update { it.copy(isScanning = true, hasConfiguredFolders = configuredFolders) }
                try {
                    val scanned = RomRepository.scanFolders(appContext, forceRescan = forceRescan)
                    val meta = MegaPrefs.getSgwInstalledMeta()
                    val foldersNow = MegaPrefs.getRomFolders().isNotEmpty()
                    _uiState.update { cur ->
                        recomputeDerived(cur.copy(localRoms = scanned, installedMetaByUri = meta, isScanning = false, hasConfiguredFolders = foldersNow))
                    }
                    checkSgwGameUpdates(scanned)
                } catch (e: Throwable) {
                    _uiState.update { it.copy(isScanning = false) }
                    if (e is CancellationException) throw e
                }
            }
        }
    }

    fun onResumeRefresh(context: Context) {
        val meta = MegaPrefs.getSgwInstalledMeta()
        val foldersNow = MegaPrefs.getRomFolders().isNotEmpty()
        _uiState.update { cur -> recomputeDerived(cur.copy(installedMetaByUri = meta, hasConfiguredFolders = foldersNow)) }
        if (MegaPrefs.consumeRomFoldersDirty()) {
            if (!RomRepository.hasAnyScanSource(context)) {
                MegaPrefs.saveCachedRoms(emptyList())
                MegaPrefs.saveSgwInstalledMetaMap(emptyMap())
                _uiState.update { cur ->
                    recomputeDerived(cur.copy(localRoms = emptyList(), installedMetaByUri = emptyMap(), hasConfiguredFolders = false))
                }
                sgwUpdateCheckJob?.cancel()
                sgwUpdateCheckJob = viewModelScope.launch { SgwCatalogRepository.recomputeUpdates(emptyList()) }
            } else {
                rescanLibrary(context, forceRescan = true)
            }
            return
        }
        if (scanJob?.isActive == true || scanMutex.isLocked) return
        val cachedInitial = MegaPrefs.getCachedRoms()
        applyRomsUpdate(cachedInitial)
        val appContext = context.applicationContext
        sgwUpdateCheckJob?.cancel()
        sgwUpdateCheckJob = viewModelScope.launch {
            if (_uiState.value.isScanning || scanJob?.isActive == true || scanMutex.isLocked) return@launch
            val cached = withContext(Dispatchers.IO) {
                if (_uiState.value.isScanning || scanJob?.isActive == true || scanMutex.isLocked) {
                    MegaPrefs.getCachedRoms()
                } else {
                    MegaPrefs.pruneMissingCachedRoms(appContext)
                }
            }
            val freshMeta = MegaPrefs.getSgwInstalledMeta()
            _uiState.update { cur ->
                recomputeDerived(cur.copy(localRoms = cached, installedMetaByUri = freshMeta))
            }
            val cfg = MegaPrefs.coreConfigState.value
            preloadCovers(appContext, cached, cfg.showLibretroCovers, cfg.showRaCovers)
            if (cfg.autoCheckGameUpdates && cached.isNotEmpty()) {
                if (SgwCatalogRepository.snapshot.value.fetchedAtEpochMs == 0L) {
                    SgwCatalogRepository.refreshCatalog(cached, forceRefresh = false)
                } else {
                    SgwCatalogRepository.recomputeUpdates(cached)
                }
            } else if (cfg.autoCheckGameUpdates) {
                SgwCatalogRepository.recomputeUpdates(emptyList())
            }
        }
    }

    fun refreshCovers(context: Context, useLibretro: Boolean, useRa: Boolean, coverCacheGen: Int) {
        if (coverCacheGen > 0) {
            _uiState.update { it.copy(boxArtMap = emptyMap()) }
        }
        preloadCovers(context, _uiState.value.roms, useLibretro, useRa)
    }

    fun refreshSavesIndex(context: Context) {
        val state = _uiState.value
        val roms = state.roms
        val continueRoms = state.continuePlayingRoms
        savesIndexJob?.cancel()
        savesIndexJob = viewModelScope.launch {
            val (savedUris, qrHasSave, qrTimestamp) = withContext(Dispatchers.IO) {
                indexRomSaves(context, roms, continueRoms)
            }
            _uiState.update { cur ->
                recomputeDerived(
                    cur.copy(
                        romsWithSaves = savedUris,
                        quickResumeHasSave = qrHasSave,
                        quickResumeSaveTimestampMs = qrTimestamp,
                    ),
                )
            }
        }
    }

    fun verifyRaBadgesIfNeeded(showRaBadge: Boolean) {
        val state = _uiState.value
        val roms = state.roms
        if ((!showRaBadge && state.filter != RomFilter.RETRO_ACHIEVEMENTS) || roms.isEmpty()) return
        raBadgeJob?.cancel()
        raBadgeJob = viewModelScope.launch {
            val (initialConfirmed, toCheck) = withContext(Dispatchers.IO) {
                val cached = MegaPrefs.getCachedRaGameIds()
                val confirmed = HashSet<String>()
                for ((hash, id) in cached) {
                    if (id > 0) confirmed.add(hash)
                }
                val missing = roms.map { it.md5.trim().lowercase() }
                    .filter { it.length == 32 && !cached.containsKey(it) }
                    .distinct()
                confirmed.toSet() to missing
            }
            _uiState.update { cur -> recomputeDerived(cur.copy(confirmedRaHashes = initialConfirmed)) }
            if (toCheck.isEmpty()) return@launch

            val sem = Semaphore(4)
            val newlyConfirmed = ConcurrentHashMap.newKeySet<String>()
            coroutineScope {
                toCheck.forEach { hash ->
                    launch(Dispatchers.IO) {
                        sem.withPermit {
                            if (RetroAchievementsClient.verifyRomHasAchievements(hash)) {
                                newlyConfirmed.add(hash)
                            }
                        }
                    }
                }
            }
            if (newlyConfirmed.isNotEmpty()) {
                _uiState.update { cur ->
                    recomputeDerived(cur.copy(confirmedRaHashes = initialConfirmed + newlyConfirmed))
                }
            }
        }
    }

    private fun checkSgwGameUpdates(roms: List<RomEntry>) {
        if (!MegaPrefs.coreConfigState.value.autoCheckGameUpdates) return
        sgwUpdateCheckJob?.cancel()
        sgwUpdateCheckJob = viewModelScope.launch {
            if (roms.isEmpty()) {
                SgwCatalogRepository.recomputeUpdates(emptyList())
            } else {
                SgwCatalogRepository.refreshCatalog(roms, forceRefresh = false)
            }
        }
    }

    private fun preloadCovers(context: Context, roms: List<RomEntry>, useLibretro: Boolean, useRa: Boolean) {
        coverLoadJob?.cancel()
        if (roms.isEmpty()) {
            _uiState.update { it.copy(boxArtMap = emptyMap()) }
            return
        }
        coverLoadJob = viewModelScope.launch {
            val (cachedMap, pending) = withContext(Dispatchers.IO) {
                val found = HashMap<String, String>(roms.size)
                val toFetch = ArrayList<RomEntry>()
                for (rom in roms) {
                    val cached = BoxArtRepository.getCachedBoxArtPath(
                        context,
                        rom,
                        allowLibretro = useLibretro,
                        allowRa = useRa,
                    )
                    if (cached != null) {
                        found[rom.uriString] = cached
                    } else if (useLibretro || useRa) {
                        toFetch.add(rom)
                    }
                }
                found to toFetch
            }
            val activeUris = roms.mapTo(HashSet(roms.size)) { it.uriString }
            _uiState.update { cur ->
                val pruned = cur.boxArtMap.filterKeys { it in activeUris }
                cur.copy(boxArtMap = pruned + cachedMap)
            }
            if (pending.isEmpty()) return@launch

            val semaphore = Semaphore(6)
            coroutineScope {
                pending.forEach { rom ->
                    launch(Dispatchers.IO) {
                        semaphore.withPermit {
                            val fetched = BoxArtRepository.fetchOrGetBoxArt(
                                context,
                                rom,
                                useLibretro = useLibretro,
                                useRa = useRa,
                            )
                            if (fetched != null) {
                                withContext(Dispatchers.Main) {
                                    _uiState.update { cur ->
                                        cur.copy(boxArtMap = cur.boxArtMap + (rom.uriString to fetched))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun applyRomsUpdate(localRoms: List<RomEntry>) {
        _uiState.update { cur -> recomputeDerived(cur.copy(localRoms = localRoms)) }
    }

    private fun recomputeDerived(state: LibraryUiState): LibraryUiState {
        val useHeaderTitle = MegaPrefs.coreConfigState.value.romDisplayNameMode == 1
        val catalogEntries = (state.sgwSnapshot.allMainGames + state.sgwSnapshot.translations)
        val mergedRoms = SgwDirectPlayManager.mergeCatalogWithLocalRoms(
            localRoms = state.localRoms,
            catalogEntries = catalogEntries,
            installedMetaByUri = state.installedMetaByUri,
            directPlayEnabled = state.sgwDirectPlayEnabled,
            cloudFavoriteUris = state.cloudFavoriteUris,
        )
        val continuePlaying = mergedRoms
            .filter { it.lastPlayedEpochMs > 0L || it.totalPlaySeconds > 0L }
            .sortedWith(
                compareByDescending<RomEntry> { it.lastPlayedEpochMs }
                    .thenByDescending { it.totalPlaySeconds },
            )
            .take(12)
        val (modOptions, modCount) = RomModTagExtractor.collectAvailableModOptions(mergedRoms)
        val filtered = filterAndSortRoms(
            roms = mergedRoms,
            filter = state.filter,
            modFilter = state.modFilter,
            sortMode = state.sortMode,
            sortAscending = state.sortAscending,
            searchQuery = state.searchQuery,
            confirmedRaHashes = state.confirmedRaHashes,
            romsWithSaves = state.romsWithSaves,
            installedMetaByUri = state.installedMetaByUri,
            useHeaderTitle = useHeaderTitle,
        )
        return state.copy(
            roms = mergedRoms,
            filteredRoms = filtered,
            continuePlayingRoms = continuePlaying,
            availableModOptions = modOptions,
            totalModRomsCount = modCount,
        )
    }
}
