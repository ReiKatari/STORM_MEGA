package com.stormmega.emulator.data

import android.app.ActivityManager
import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.core.os.LocaleListCompat
import androidx.preference.PreferenceManager
import com.stormmega.emulator.model.AppOrientation
import com.stormmega.emulator.model.CheatItem
import com.stormmega.emulator.model.ConsoleSystem
import com.stormmega.emulator.model.MegaCoreConfig
import com.stormmega.emulator.model.OrientationControlsLayout
import com.stormmega.emulator.model.OverlayLayoutPreset
import com.stormmega.emulator.model.PhysicalAction
import com.stormmega.emulator.model.RomEntry
import com.stormmega.emulator.model.RomFilter
import com.stormmega.emulator.model.RomSortMode
import com.stormmega.emulator.model.RomViewMode
import com.stormmega.emulator.model.SystemOverlayProfile
import com.stormmega.emulator.sgw.SgwInstalledMeta
import com.stormmega.emulator.vulkandriver.InstalledVulkanDriver
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import org.json.JSONArray
import ru.stormgames.mega.NativeCore
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
object MegaPrefs {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private lateinit var prefs: SharedPreferences
    private lateinit var appCtxRef: Context
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val coreConfigLock = Any()
    private val warmupStarted = AtomicBoolean(false)
    private val warmupBarrier = CompletableDeferred<Unit>()
    private val _cachedRomsFlow = MutableStateFlow<List<RomEntry>>(emptyList())
    val cachedRomsFlow: StateFlow<List<RomEntry>> = _cachedRomsFlow.asStateFlow()
    private val _sgwInstalledMetaFlow = MutableStateFlow<Map<String, SgwInstalledMeta>>(emptyMap())
    val sgwInstalledMetaFlow: StateFlow<Map<String, SgwInstalledMeta>> = _sgwInstalledMetaFlow.asStateFlow()
    val coreConfigState = mutableStateOf(MegaCoreConfig())
    private val _coreConfigFlow = MutableStateFlow(coreConfigState.value)
    val coreConfigFlow: StateFlow<MegaCoreConfig> = _coreConfigFlow.asStateFlow()
    // Lazy per-system state caches (avoid decoding 20 system profiles synchronously on cold start)
    private val skinStates = ConcurrentHashMap<ConsoleSystem, MutableState<String>>()
    private val skinDimmingStates = ConcurrentHashMap<ConsoleSystem, MutableIntState>()
    private val overlayStates = ConcurrentHashMap<ConsoleSystem, MutableState<SystemOverlayProfile>>()
    val romFoldersState = mutableStateOf<List<String>>(emptyList())
    val raHardcoreState = mutableStateOf(false)
    val raPrefsRevState = mutableIntStateOf(0)
    val hiddenPauseTilesState = mutableStateOf<Set<String>>(emptySet())
    val extendedPauseMenuState = mutableStateOf(false)
    val installedVulkanDriversState = mutableStateOf<List<InstalledVulkanDriver>>(emptyList())
    val coverCacheGenState = mutableStateOf(0)
    val autoSkinBezelState = mutableStateOf(false)
    @Volatile
    private var romFoldersDirty: Boolean = false
    fun consumeRomFoldersDirty(): Boolean {
        val d = romFoldersDirty
        romFoldersDirty = false
        return d
    }
    var detectedTotalRamMb: Long = 4096L
        private set
    var detectedPrimaryAbi: String = "arm64-v8a"
        private set
    var isLowEndDevice: Boolean = false
        private set
    fun defaultSkinKeyFor(system: ConsoleSystem): String = MegaConfigDefaults.defaultSkinFor(system)
    fun defaultSkinFor(system: ConsoleSystem): String = MegaConfigDefaults.defaultSkinFor(system)
    fun defaultOverlayFor(system: ConsoleSystem): SystemOverlayProfile = MegaConfigDefaults.defaultOverlayFor(system)
    fun init(context: Context) {
        if (::prefs.isInitialized) return
        val appCtx = context.applicationContext
        appCtxRef = appCtx
        prefs = PreferenceManager.getDefaultSharedPreferences(appCtx)
        detectedPrimaryAbi = Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a"
        isLowEndDevice = Build.SUPPORTED_64_BIT_ABIS.isEmpty()
        var loaded = loadCoreConfig()
        var dirty = false
        val migVer = prefs.getInt("mega_prefs_migration_ver", 0)
        if (migVer < 2) {
            loaded = loaded.copy(
                showPlatformBadge = false,
                showLibretroCovers = true,
                showRegionBadge = true,
                showHardwareBadges = true,
                showRaBadge = true,
                updateChannel = "stable",
            )
            if (migVer == 0) {
                loaded = loaded.copy(showFpsCounter = false)
            }
            dirty = true
        }
        if (loaded.biosDir.isBlank()) {
            loaded = loaded.copy(biosDir = MegaBiosManager.bundledBiosDir(appCtx).absolutePath)
            dirty = true
        }
        if (!loaded.updateChannel.equals("stable", ignoreCase = true)) {
            loaded = loaded.copy(updateChannel = "stable")
            dirty = true
        }
        if (dirty) {
            val sanitized = MegaConfigDefaults.sanitizeCoreConfig(loaded)
            loaded = sanitized
            prefs.edit()
                .putString("core_config_json", json.encodeToString(sanitized))
                .putInt("mega_prefs_migration_ver", 2)
                .putInt("ui_cover_defaults_version", 1)
                .apply()
        }
        coreConfigState.value = loaded
        _coreConfigFlow.value = loaded
        applyAppLanguage(loaded.appLanguage)
        romFoldersState.value = MegaStorageHelper.loadRomFolders(prefs)
        installedVulkanDriversState.value = MegaStorageHelper.loadInstalledVulkanDrivers(prefs)
        raHardcoreState.value = prefs.getBoolean("ra_hardcore", false)
        hiddenPauseTilesState.value = prefs.getStringSet("pause_menu_hidden_tiles", emptySet())?.toSet() ?: emptySet()
        extendedPauseMenuState.value = prefs.getBoolean("extended_pause_menu", false)
        warmupAsync(appCtx)
    }
    suspend fun awaitWarmup() {
        warmupBarrier.await()
    }
    internal fun isInitialized(): Boolean = ::prefs.isInitialized
    fun warmupAsync(context: Context) {
        val appCtx = context.applicationContext
        if (!warmupStarted.compareAndSet(false, true)) return
        ioScope.launch {
            try {
                MegaBiosManager.ensureBundledBiosExtracted(appCtx)
                detectDeviceCapabilities(appCtx)
                synchronized(coreConfigLock) {
                    var current = coreConfigState.value
                    var configDirty = false
                    if (current.optimizationProfile < 0) {
                        val autoProfile = if (isLowEndDevice) NativeCore.OPT_LITE else NativeCore.OPT_BALANCED
                        current = if (autoProfile == NativeCore.OPT_LITE) {
                            current.copy(
                                optimizationProfile = NativeCore.OPT_LITE,
                                rewindBufferMb = minOf(4, MegaConfigDefaults.maxRewindBufferMb()),
                                rewindInterval = 2,
                                audioInterpMode = NativeCore.INTERP_NEAREST,
                                lcdGhosting = 0,
                                runAheadFrames = 0,
                                resolutionScale = 1,
                            )
                        } else {
                            current.copy(optimizationProfile = NativeCore.OPT_BALANCED)
                        }
                        configDirty = true
                    }
                    if (current.biosDir.isBlank()) {
                        current = current.copy(biosDir = MegaBiosManager.bundledBiosDir(appCtx).absolutePath)
                        configDirty = true
                    }
                    if (configDirty) {
                        val sanitized = MegaConfigDefaults.sanitizeCoreConfig(current)
                        coreConfigState.value = sanitized
                        _coreConfigFlow.value = sanitized
                        prefs.edit().putString("core_config_json", json.encodeToString(sanitized)).apply()
                    }
                }
                installedVulkanDriversState.value = MegaStorageHelper.loadInstalledVulkanDrivers(prefs)
                _cachedRomsFlow.value = getCachedRoms()
                _sgwInstalledMetaFlow.value = getSgwInstalledMeta()
            } finally {
                warmupBarrier.complete(Unit)
            }
        }
    }
    fun ensureBundledBiosExtracted(context: Context) = MegaBiosManager.ensureBundledBiosExtracted(context)
    fun getBiosStatuses(context: Context): List<MegaBiosEntryStatus> = MegaBiosManager.getBiosStatuses(context)
    fun importCustomBios(context: Context, key: String, uri: Uri): Result<MegaBiosEntryStatus> =
        MegaBiosManager.importCustomBios(context, key, uri)
    fun resetBiosToBuiltIn(context: Context, key: String): MegaBiosEntryStatus =
        MegaBiosManager.resetBiosToBuiltIn(context, key)
    private fun detectDeviceCapabilities(context: Context) {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val mi = ActivityManager.MemoryInfo()
        if (am != null) {
            am.getMemoryInfo(mi)
            detectedTotalRamMb = (mi.totalMem / (1024L * 1024L)).coerceAtLeast(512L)
        }
        detectedPrimaryAbi = Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a"
        val profile = runCatching {
            com.stormmega.emulator.impl.DevicePerformanceProfiler.inspectDevice(context)
        }.getOrNull()
        val is32BitOnly = Build.SUPPORTED_64_BIT_ABIS.isEmpty()
        isLowEndDevice = profile?.recommendsLiteMode ?: (is32BitOnly || detectedTotalRamMb < 3200L || (am?.isLowRamDevice == true))
    }
    fun applyAppLanguage(tag: String) {
        val locales = if (tag.isBlank() || tag == "system") {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(tag)
        }
        if (AppCompatDelegate.getApplicationLocales() != locales) {
            AppCompatDelegate.setApplicationLocales(locales)
        }
    }
    fun getAppOrientation(): AppOrientation {
        if (!::prefs.isInitialized) return AppOrientation.AUTO
        return AppOrientation.fromPrefValue(coreConfigState.value.appOrientation)
    }

    fun setAppOrientation(orientation: AppOrientation) {
        if (!::prefs.isInitialized) return
        updateCoreConfig { it.copy(appOrientation = orientation.prefValue) }
    }

    fun getEffectiveOptimizationProfile(): Int {
        val p = coreConfigState.value.optimizationProfile
        return if (p in 0..3) p else if (isLowEndDevice) NativeCore.OPT_LITE else NativeCore.OPT_BALANCED
    }

    fun isAutoSkinBezelOrientation(): Boolean = autoSkinBezelState.value

    fun setAutoSkinBezelOrientation(enabled: Boolean) {
        autoSkinBezelState.value = enabled
        if (::prefs.isInitialized) prefs.edit().putBoolean("auto_skin_bezel_orientation", enabled).apply()
        if (!enabled) {
            val bezelEnabled = false
            ConsoleSystem.entries.forEach { sys ->
                val cur = getOverlayProfile(sys)
                if (!cur.bezelStyle.equals("none", ignoreCase = true)) {
                    saveOverlayProfile(sys, cur.copy(bezelStyle = if (bezelEnabled) cur.bezelStyle else "none"))
                }
            }
            updateCoreConfig { it.copy(consoleSkinEnabled = false) }
            return
        }
        ConsoleSystem.entries.forEach { sys ->
            val cur = getOverlayProfile(sys)
            if (cur.bezelStyle.equals("none", ignoreCase = true)) {
                saveOverlayProfile(sys, cur.copy(bezelStyle = "hardware_art"))
            }
        }
        updateCoreConfig {
            it.copy(
                consoleSkinEnabled = true,
                aspectMode = if (it.aspectMode == 2) 0 else it.aspectMode,
                depth3dMode = 0,
            )
        }
    }

    fun setConsoleSkinEnabled(enabled: Boolean) {
        if (enabled) {
            if (!isAutoSkinBezelOrientation()) {
                ConsoleSystem.entries.forEach { sys ->
                    val cur = getOverlayProfile(sys)
                    if (!cur.bezelStyle.equals("none", ignoreCase = true)) {
                        saveOverlayProfile(sys, cur.copy(bezelStyle = "none"))
                    }
                }
            }
            updateCoreConfig {
                it.copy(
                    consoleSkinEnabled = true,
                    aspectMode = if (it.aspectMode == 2) 0 else it.aspectMode,
                    depth3dMode = 0,
                )
            }
        } else {
            updateCoreConfig { it.copy(consoleSkinEnabled = false) }
        }
    }

    private fun loadCoreConfig(): MegaCoreConfig {
        val raw = prefs.getString("core_config_json", null)
        if (!raw.isNullOrBlank()) {
            runCatching {
                val decoded = json.decodeFromString<MegaCoreConfig>(raw)
                val directPlayPref = if (prefs.contains("sgw_direct_play_enabled")) {
                    prefs.getBoolean("sgw_direct_play_enabled", decoded.sgwDirectPlayEnabled)
                } else {
                    decoded.sgwDirectPlayEnabled
                }
                return MegaConfigDefaults.sanitizeCoreConfig(decoded.copy(sgwDirectPlayEnabled = directPlayPref))
            }
        }
        val directPlay = prefs.getBoolean("sgw_direct_play_enabled", false)
        return MegaCoreConfig(sgwDirectPlayEnabled = directPlay)
    }

    fun updateCoreConfig(transform: (MegaCoreConfig) -> MegaCoreConfig) {
        synchronized(coreConfigLock) {
            val next = MegaConfigDefaults.sanitizeCoreConfig(transform(coreConfigState.value))
            coreConfigState.value = next
            _coreConfigFlow.value = next
            if (::prefs.isInitialized) {
                prefs.edit()
                    .putString("core_config_json", json.encodeToString(next))
                    .putBoolean("sgw_direct_play_enabled", next.sgwDirectPlayEnabled)
                    .apply()
            }
        }
    }

    fun skinStateFor(system: ConsoleSystem): MutableState<String> =
        skinStates.computeIfAbsent(system) { sys ->
            val defKey = defaultSkinFor(sys)
            val saved = if (::prefs.isInitialized) prefs.getString("skin_${sys.name.lowercase()}", null) else null
            val resolved = if (saved != null) MegaConfigDefaults.migrateLegacySkinKey(saved, sys) else defKey
            mutableStateOf(resolved)
        }

    fun skinDimmingStateFor(system: ConsoleSystem): MutableIntState =
        skinDimmingStates.computeIfAbsent(system) { sys ->
            val key = "skin_dimming_${sys.name.lowercase()}"
            val legacyKey = "skin_dim_${sys.name.lowercase()}"
            val saved = if (::prefs.isInitialized) {
                if (prefs.contains(key)) prefs.getInt(key, 100) else prefs.getInt(legacyKey, 100)
            } else {
                100
            }
            mutableIntStateOf(saved.coerceIn(30, 100))
        }

    fun overlayStateFor(system: ConsoleSystem): MutableState<SystemOverlayProfile> =
        overlayStates.computeIfAbsent(system) { sys ->
            mutableStateOf(loadOverlayProfile(sys))
        }

    fun getSkinKey(system: ConsoleSystem): String = skinStateFor(system).value

    fun setSkinKey(system: ConsoleSystem, key: String) {
        skinStateFor(system).value = key
        if (::prefs.isInitialized) {
            prefs.edit().putString("skin_${system.name.lowercase()}", key).apply()
        }
    }

    fun getSkinDimming(system: ConsoleSystem): Int = skinDimmingStateFor(system).intValue

    fun setSkinDimming(system: ConsoleSystem, percent: Int) {
        val clamped = percent.coerceIn(30, 100)
        skinDimmingStateFor(system).intValue = clamped
        if (::prefs.isInitialized) {
            prefs.edit().putInt("skin_dimming_${system.name.lowercase()}", clamped).apply()
        }
    }

    private fun overlayPrefKey(system: ConsoleSystem): String =
        "mega_overlay_profile_v14_${system.name.lowercase()}"

    private fun legacyOverlayPrefKey(system: ConsoleSystem): String =
        "mega_overlay_profile_v10_${system.name.lowercase()}"

    fun loadOverlayProfile(system: ConsoleSystem): SystemOverlayProfile {
        if (!::prefs.isInitialized) return defaultOverlayFor(system)
        val raw = prefs.getString(overlayPrefKey(system), null)
            ?: prefs.getString(legacyOverlayPrefKey(system), null)
        if (!raw.isNullOrBlank()) {
            val decoded = runCatching { json.decodeFromString<SystemOverlayProfile>(raw) }.getOrNull()
            if (decoded != null) {
                val migratedBtn = MegaConfigDefaults.migrateLegacyButtonStyle(decoded.buttonStyle, system)
                if (decoded.layoutVersion < 14 || migratedBtn != decoded.buttonStyle) {
                    val isCustom = decoded.layoutPreset.equals(OverlayLayoutPreset.CUSTOM.key, ignoreCase = true)
                    val migrated = decoded.copy(
                        layoutVersion = 14,
                        buttonStyle = migratedBtn,
                        leftControlMode = decoded.effectiveLeftControlMode(system),
                        portraitControls = if (isCustom) decoded.portraitControls else OrientationControlsLayout.defaultPortrait(system),
                        landscapeControls = if (isCustom) decoded.landscapeControls else OrientationControlsLayout.defaultLandscape(system),
                    )
                    prefs.edit().putString(overlayPrefKey(system), json.encodeToString(migrated)).apply()
                    return migrated
                }
                return decoded
            }
        }
        return defaultOverlayFor(system)
    }

    fun getOverlayProfile(system: ConsoleSystem): SystemOverlayProfile = overlayStateFor(system).value

    fun saveOverlayProfile(system: ConsoleSystem, profile: SystemOverlayProfile) {
        overlayStateFor(system).value = profile
        if (::prefs.isInitialized) {
            prefs.edit().putString(overlayPrefKey(system), json.encodeToString(profile)).apply()
        }
    }

    fun updateOverlayProfile(system: ConsoleSystem, transform: (SystemOverlayProfile) -> SystemOverlayProfile) {
        val next = transform(getOverlayProfile(system))
        if (!isAutoSkinBezelOrientation() && !next.bezelStyle.equals("none", ignoreCase = true) && coreConfigState.value.consoleSkinEnabled) {
            updateCoreConfig { it.copy(consoleSkinEnabled = false) }
        }
        saveOverlayProfile(system, next)
    }

    fun resetAllSettings() {
        val biosPath = if (::appCtxRef.isInitialized) MegaBiosManager.bundledBiosDir(appCtxRef).absolutePath else ""
        val defaultCfg = MegaConfigDefaults.sanitizeCoreConfig(
            MegaCoreConfig(
                biosDir = biosPath,
                optimizationProfile = if (isLowEndDevice) NativeCore.OPT_LITE else NativeCore.OPT_BALANCED,
            ),
        )
        synchronized(coreConfigLock) {
            coreConfigState.value = defaultCfg
            _coreConfigFlow.value = defaultCfg
            if (::prefs.isInitialized) {
                prefs.edit().putString("core_config_json", json.encodeToString(defaultCfg)).apply()
            }
        }
        ConsoleSystem.entries.forEach { sys ->
            setSkinKey(sys, defaultSkinFor(sys))
            setSkinDimming(sys, 100)
            saveOverlayProfile(sys, defaultOverlayFor(sys))
        }
        resetKeyMappings()
        setHiddenPauseTiles(emptySet())
        setActiveQuickSlot(1)
        applyAppLanguage(defaultCfg.appLanguage)
    }

    fun getRomFolders(): Set<String> = romFoldersState.value.toSet()
    fun getRomFoldersList(): List<String> = romFoldersState.value

    fun addRomFolder(uriString: String) {
        val trimmed = uriString.trim()
        if (trimmed.isBlank()) return
        val current = romFoldersState.value
        if (trimmed in current) return
        val next = current + trimmed
        if (::prefs.isInitialized) MegaStorageHelper.saveRomFolders(prefs, next)
        romFoldersState.value = next
        romFoldersDirty = true
    }

    fun removeRomFolder(uriString: String) {
        val current = romFoldersState.value
        if (uriString !in current) return
        val next = current.filterNot { it == uriString }
        if (::prefs.isInitialized) MegaStorageHelper.saveRomFolders(prefs, next)
        romFoldersState.value = next
        romFoldersDirty = true
    }

    fun getCachedRoms(): List<RomEntry> =
        if (!::prefs.isInitialized) emptyList() else MegaStorageHelper.getCachedRoms(prefs, _cachedRomsFlow)
    fun saveCachedRoms(roms: List<RomEntry>) {
        if (::prefs.isInitialized) MegaStorageHelper.saveCachedRoms(prefs, _cachedRomsFlow, roms)
    }
    fun pruneMissingCachedRoms(context: Context): List<RomEntry> =
        if (!::prefs.isInitialized) emptyList()
        else MegaStorageHelper.pruneMissingCachedRoms(context, prefs, _cachedRomsFlow, _sgwInstalledMetaFlow)

    fun getCachedRaGameIds(): MutableMap<String, Int> {
        if (!::prefs.isInitialized) return mutableMapOf()
        val raw = prefs.getString("ra_hash_gameid_cache_v1", null) ?: return mutableMapOf()
        return runCatching { json.decodeFromString<Map<String, Int>>(raw).toMutableMap() }.getOrDefault(mutableMapOf())
    }
    fun saveCachedRaGameIds(map: Map<String, Int>) {
        if (::prefs.isInitialized) prefs.edit().putString("ra_hash_gameid_cache_v1", json.encodeToString(map)).apply()
    }

    fun getCheatsForRom(romKey: String): List<CheatItem> =
        if (!::prefs.isInitialized) emptyList() else MegaStorageHelper.getCheatsForRom(prefs, romKey)
    fun saveCheatsForRom(romKey: String, cheats: List<CheatItem>) {
        if (::prefs.isInitialized) MegaStorageHelper.saveCheatsForRom(prefs, romKey, cheats)
    }

    fun getRomFilter(): RomFilter {
        if (!::prefs.isInitialized) return RomFilter.ALL
        val name = prefs.getString("rom_filter", RomFilter.ALL.name) ?: RomFilter.ALL.name
        return runCatching { RomFilter.valueOf(name) }.getOrDefault(RomFilter.ALL)
    }
    fun setRomFilter(filter: RomFilter) {
        if (::prefs.isInitialized) prefs.edit().putString("rom_filter", filter.name).apply()
    }
    fun getRomSortMode(): RomSortMode {
        if (!::prefs.isInitialized) return RomSortMode.TITLE
        val name = prefs.getString("rom_sort_mode", RomSortMode.TITLE.name) ?: RomSortMode.TITLE.name
        return runCatching { RomSortMode.valueOf(name) }.getOrDefault(RomSortMode.TITLE)
    }
    fun setRomSortMode(mode: RomSortMode) {
        if (::prefs.isInitialized) prefs.edit().putString("rom_sort_mode", mode.name).apply()
    }
    fun getRomViewMode(): RomViewMode {
        if (!::prefs.isInitialized) return RomViewMode.LIST
        val name = prefs.getString("rom_view_mode", RomViewMode.LIST.name) ?: RomViewMode.LIST.name
        return runCatching { RomViewMode.valueOf(name) }.getOrDefault(RomViewMode.LIST)
    }
    fun setRomViewMode(mode: RomViewMode) {
        if (::prefs.isInitialized) prefs.edit().putString("rom_view_mode", mode.name).apply()
    }

    fun getKeyCodeForAction(action: PhysicalAction): Int =
        if (!::prefs.isInitialized) action.defaultKeyCode else prefs.getInt("key_map_${action.name}", action.defaultKeyCode)
    fun setKeyCodeForAction(action: PhysicalAction, keyCode: Int) {
        if (::prefs.isInitialized) prefs.edit().putInt("key_map_${action.name}", keyCode).apply()
    }
    fun clearKeyCodeForAction(action: PhysicalAction) {
        if (::prefs.isInitialized) prefs.edit().putInt("key_map_${action.name}", 0).apply()
    }
    fun clearAllKeyMappings() {
        if (!::prefs.isInitialized) return
        val edit = prefs.edit()
        PhysicalAction.entries.forEach { edit.putInt("key_map_${it.name}", 0) }
        edit.apply()
    }
    fun resetKeyMappings() {
        if (!::prefs.isInitialized) return
        val edit = prefs.edit()
        PhysicalAction.entries.forEach { edit.remove("key_map_${it.name}") }
        edit.apply()
    }
    fun getPlayerKeyCodeForAction(playerIndex: Int, action: PhysicalAction): Int {
        if (!::prefs.isInitialized || !::appCtxRef.isInitialized) return action.defaultKeyCode
        return MegaGamepadPortPrefs.getPlayerKeyCodeForAction(appCtxRef, playerIndex, action)
    }
    fun buildFastKeyMap(playerIndex: Int): Map<Int, PhysicalAction> {
        val map = HashMap<Int, PhysicalAction>(PhysicalAction.entries.size)
        for (action in PhysicalAction.entries) {
            val code = getPlayerKeyCodeForAction(playerIndex, action)
            if (code != 0) map[code] = action
        }
        return map
    }

    fun getHiddenPauseTiles(): Set<String> = hiddenPauseTilesState.value
    fun setHiddenPauseTiles(keys: Set<String>) {
        val next = keys.toSet()
        hiddenPauseTilesState.value = next
        if (::prefs.isInitialized) prefs.edit().putStringSet("pause_menu_hidden_tiles", next).apply()
    }
    fun getActiveQuickSlot(): Int =
        if (!::prefs.isInitialized) 1 else prefs.getInt("active_quick_slot", 1).coerceIn(1, 10)
    fun setActiveQuickSlot(slot: Int) {
        if (::prefs.isInitialized) prefs.edit().putInt("active_quick_slot", slot.coerceIn(1, 10)).apply()
    }
    fun getExtendedPauseMenu(): Boolean = extendedPauseMenuState.value
    fun setExtendedPauseMenu(enabled: Boolean) {
        extendedPauseMenuState.value = enabled
        if (::prefs.isInitialized) prefs.edit().putBoolean("extended_pause_menu", enabled).apply()
    }

    fun getRaUsername(): String = if (!::prefs.isInitialized) "" else prefs.getString("ra_username", "") ?: ""
    fun getRaToken(): String = if (!::prefs.isInitialized) "" else prefs.getString("ra_token", "") ?: ""
    fun isRaEnabled(): Boolean = !::prefs.isInitialized || prefs.getBoolean("ra_enabled", true)
    fun isRaHardcore(): Boolean = ::prefs.isInitialized && prefs.getBoolean("ra_hardcore", false)
    fun isRaRichPresence(): Boolean = !::prefs.isInitialized || prefs.getBoolean("ra_rich_presence", true)
    fun isRaEncore(): Boolean = ::prefs.isInitialized && prefs.getBoolean("ra_encore", false)
    fun isRaUnofficial(): Boolean = ::prefs.isInitialized && prefs.getBoolean("ra_unofficial", false)
    fun isRaNotifications(): Boolean = !::prefs.isInitialized || prefs.getBoolean("ra_notifications", true)
    fun isRaOfflineSoftcore(): Boolean = !::prefs.isInitialized || prefs.getBoolean("ra_offline_softcore", true)
    fun isRaChallengeIndicators(): Boolean = !::prefs.isInitialized || prefs.getBoolean("ra_challenge_indicators", true)
    fun isRaProgressIndicators(): Boolean = !::prefs.isInitialized || prefs.getBoolean("ra_progress_indicators", true)
    fun isRaLeaderboardIndicators(): Boolean = !::prefs.isInitialized || prefs.getBoolean("ra_leaderboard_indicators", true)
    fun isLeaderboardPopupsEnabled(): Boolean = isRaLeaderboardIndicators()
    fun getRaNotifPosition(): String = if (!::prefs.isInitialized) "top" else prefs.getString("ra_notif_position", "top") ?: "top"
    fun getRaNotifStyle(): String = if (!::prefs.isInitialized) "detailed" else prefs.getString("ra_notif_style", "detailed") ?: "detailed"
    fun getRaNotifSound(): String = if (!::prefs.isInitialized) "chime" else prefs.getString("ra_notif_sound", "chime") ?: "chime"
    fun getRaPendingQueueCount(): Int = runCatching { JSONArray(getRaPendingQueueJson()).length() }.getOrDefault(0)
    fun getRaPoints(): Int = if (!::prefs.isInitialized) 0 else prefs.getInt("ra_points", 0)
    fun getRaSoftcorePoints(): Int = if (!::prefs.isInitialized) 0 else prefs.getInt("ra_softcore_points", 0)
    fun getRaRank(): Int = if (!::prefs.isInitialized) 0 else prefs.getInt("ra_rank", 0)
    fun getRaMotto(): String = if (!::prefs.isInitialized) "" else prefs.getString("ra_motto", "") ?: ""

    fun setRaCredentials(username: String, token: String) {
        if (::prefs.isInitialized) prefs.edit().putString("ra_username", username).putString("ra_token", token).apply()
        raPrefsRevState.intValue++
    }
    fun setRaProfileStats(points: Int, softcorePoints: Int, rank: Int, motto: String) {
        if (::prefs.isInitialized) {
            prefs.edit().putInt("ra_points", points).putInt("ra_softcore_points", softcorePoints).putInt("ra_rank", rank).putString("ra_motto", motto).apply()
        }
        raPrefsRevState.intValue++
    }
    fun setRaEnabled(v: Boolean) { if (::prefs.isInitialized) prefs.edit().putBoolean("ra_enabled", v).apply(); raPrefsRevState.intValue++ }
    fun setRaHardcore(v: Boolean) { raHardcoreState.value = v; if (::prefs.isInitialized) prefs.edit().putBoolean("ra_hardcore", v).apply(); raPrefsRevState.intValue++ }
    fun setRaRichPresence(v: Boolean) { if (::prefs.isInitialized) prefs.edit().putBoolean("ra_rich_presence", v).apply(); raPrefsRevState.intValue++ }
    fun setRaEncore(v: Boolean) { if (::prefs.isInitialized) prefs.edit().putBoolean("ra_encore", v).apply(); raPrefsRevState.intValue++ }
    fun setRaUnofficial(v: Boolean) { if (::prefs.isInitialized) prefs.edit().putBoolean("ra_unofficial", v).apply(); raPrefsRevState.intValue++ }
    fun setRaNotifications(v: Boolean) { if (::prefs.isInitialized) prefs.edit().putBoolean("ra_notifications", v).apply(); raPrefsRevState.intValue++ }
    fun setRaOfflineSoftcore(v: Boolean) { if (::prefs.isInitialized) prefs.edit().putBoolean("ra_offline_softcore", v).apply(); raPrefsRevState.intValue++ }
    fun setRaChallengeIndicators(v: Boolean) { if (::prefs.isInitialized) prefs.edit().putBoolean("ra_challenge_indicators", v).apply(); raPrefsRevState.intValue++ }
    fun setRaProgressIndicators(v: Boolean) { if (::prefs.isInitialized) prefs.edit().putBoolean("ra_progress_indicators", v).apply(); raPrefsRevState.intValue++ }
    fun setRaLeaderboardIndicators(v: Boolean) { if (::prefs.isInitialized) prefs.edit().putBoolean("ra_leaderboard_indicators", v).apply(); raPrefsRevState.intValue++ }
    fun setLeaderboardPopupsEnabled(v: Boolean) = setRaLeaderboardIndicators(v)
    fun setRaNotifPosition(v: String) { if (::prefs.isInitialized) prefs.edit().putString("ra_notif_position", v).apply(); raPrefsRevState.intValue++ }
    fun setRaNotifStyle(v: String) { if (::prefs.isInitialized) prefs.edit().putString("ra_notif_style", v).apply(); raPrefsRevState.intValue++ }
    fun setRaNotifSound(v: String) { if (::prefs.isInitialized) prefs.edit().putString("ra_notif_sound", v).apply(); raPrefsRevState.intValue++ }
    fun getRaPendingQueueJson(): String = if (!::prefs.isInitialized) "[]" else MegaStorageHelper.getRaPendingQueueJson(prefs)
    fun saveRaPendingQueueJson(jsonArrayStr: String) { if (::prefs.isInitialized) prefs.edit().putString("ra_pending_queue", jsonArrayStr).apply(); raPrefsRevState.intValue++ }
    fun clearRaPendingQueue() { if (::prefs.isInitialized) prefs.edit().remove("ra_pending_queue").apply(); raPrefsRevState.intValue++ }
    fun clearRaAccount() {
        if (::prefs.isInitialized) {
            prefs.edit().remove("ra_username").remove("ra_token").remove("ra_points").remove("ra_softcore_points").remove("ra_rank").remove("ra_motto").apply()
        }
        raPrefsRevState.intValue++
    }
    fun getSkippedUpdateVersion(): String = if (!::prefs.isInitialized) "" else prefs.getString("skipped_update_version", "") ?: ""
    fun setSkippedUpdateVersion(ver: String) { if (::prefs.isInitialized) prefs.edit().putString("skipped_update_version", ver).apply() }
    fun getSgwInstalledMeta(): Map<String, SgwInstalledMeta> = if (!::prefs.isInitialized) emptyMap() else MegaStorageHelper.getSgwInstalledMeta(prefs, _sgwInstalledMetaFlow)
    fun putSgwInstalledMeta(meta: SgwInstalledMeta) = saveSgwInstalledMeta(meta)
    fun saveSgwInstalledMeta(meta: SgwInstalledMeta) { if (::prefs.isInitialized) MegaStorageHelper.saveSgwInstalledMeta(prefs, _sgwInstalledMetaFlow, meta) }
    fun saveSgwInstalledMetaMap(map: Map<String, SgwInstalledMeta>) { if (::prefs.isInitialized) MegaStorageHelper.saveSgwInstalledMetaMap(prefs, _sgwInstalledMetaFlow, map) }
    fun removeSgwInstalledMeta(uriString: String) { if (::prefs.isInitialized) MegaStorageHelper.removeSgwInstalledMeta(prefs, _sgwInstalledMetaFlow, uriString) }

    fun getInstalledVulkanDrivers(): List<InstalledVulkanDriver> =
        if (!::prefs.isInitialized) emptyList() else installedVulkanDriversState.value
    fun saveInstalledVulkanDrivers(drivers: List<InstalledVulkanDriver>) {
        installedVulkanDriversState.value = drivers
        if (::prefs.isInitialized) prefs.edit().putString("installed_vulkan_drivers", json.encodeToString(drivers)).commit()
    }

    fun getCloudFavoriteUris(): Set<String> =
        if (!::prefs.isInitialized) emptySet() else prefs.getStringSet("sgw_cloud_favorites", emptySet())?.toSet().orEmpty()

    fun toggleCloudFavorite(uriString: String): Set<String> {
        if (!::prefs.isInitialized) return emptySet()
        val next = getCloudFavoriteUris().toMutableSet()
        if (!next.add(uriString)) next.remove(uriString)
        prefs.edit().putStringSet("sgw_cloud_favorites", next).apply()
        return next
    }

    fun getFsrSharpness(): Int = coreConfigState.value.fsrSharpness.coerceIn(0, 100)
    fun getFsrQualityMode(): Int = coreConfigState.value.fsrQualityMode.coerceIn(0, 5)
    fun isFrameGenerationEnabled(): Boolean = coreConfigState.value.frameGenerationEnabled

    fun exportAllPrefsJson(): String = buildString {
        appendLine("{")
        ConsoleSystem.entries.forEach { sys ->
            appendLine("  \"skin_${sys.name.lowercase()}\": \"${getSkinKey(sys)}\",")
        }
        appendLine("  \"coreConfig\": ${json.encodeToString(coreConfigState.value)}")
        append("}")
    }
}
