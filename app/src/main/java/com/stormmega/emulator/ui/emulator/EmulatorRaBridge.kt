package com.stormmega.emulator.ui.emulator

import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import com.stormmega.emulator.data.MegaPrefs
import com.stormmega.emulator.data.RaAchievementBadge
import com.stormmega.emulator.data.RaGameSession
import com.stormmega.emulator.data.RetroAchievementsClient
import com.stormmega.emulator.ui.ra.RaActiveLeaderboardData
import com.stormmega.emulator.ui.ra.RaMeasuredProgress
import com.stormmega.emulator.ui.ra.RaUnlockToastData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.stormgames.mega.NativeCore

/**
 * Manages RetroAchievements runtime session lifecycle, hardcore/casual switching,
 * event polling (unlocks, primed challenges, measured progress, leaderboards), and rich presence.
 */
class EmulatorRaBridge(
    private val scope: CoroutineScope,
    private val handleProvider: () -> Long,
    private val coreLock: Any,
    private val onToast: (String) -> Unit,
) {
    val sessionState = mutableStateOf<RaGameSession?>(null)
    val isLoadingState = mutableStateOf(false)
    val hardcoreActiveState = mutableStateOf(false)
    val richPresenceState = mutableStateOf("")
    val startupBannerState = mutableStateOf<Pair<RaGameSession, Boolean>?>(null)
    val unlockToastState = mutableStateOf<RaUnlockToastData?>(null)
    val measuredPillState = mutableStateOf<String?>(null)
    val primedIdsState = mutableStateOf<Set<Int>>(emptySet())
    val activeLeaderboardState = mutableStateOf<RaActiveLeaderboardData?>(null)
    val measuredMap = mutableStateMapOf<Int, RaMeasuredProgress>()

    private var pollJob: Job? = null
    private var pingJob: Job? = null
    private var loadedHash: String = ""

    fun startSessionForLoadedRom(romPath: String, platformId: Int) {
        if (!MegaPrefs.isRaEnabled() || !RetroAchievementsClient.isLoggedIn()) {
            hardcoreActiveState.value = false
            return
        }
        val wantHardcore = MegaPrefs.isRaHardcore()
        hardcoreActiveState.value = wantHardcore
        isLoadingState.value = true

        scope.launch(Dispatchers.IO) {
            val h = handleProvider()
            val hash = runCatching {
                NativeCore.raGetLoadedRomHash(h)?.takeIf { it.isNotBlank() }
                    ?: NativeCore.nativeComputeRaHash(romPath, platformId)
            }.getOrNull().orEmpty()
            loadedHash = hash
            if (hash.isBlank()) {
                withContext(Dispatchers.Main) { isLoadingState.value = false }
                return@launch
            }
            val session = runCatching { RetroAchievementsClient.lookupGameSession(hash) }.getOrNull()
            withContext(Dispatchers.Main) { isLoadingState.value = false }
            if (session == null) return@launch

            withContext(Dispatchers.Main) { sessionState.value = session }
            activateRuntime(session, wantHardcore)
            runCatching { RetroAchievementsClient.startSession(session.gameId, hash, wantHardcore) }
            showStartupBanner(session, wantHardcore)
            startLoops(session)
        }
    }

    private fun activateRuntime(session: RaGameSession, hardcore: Boolean) {
        val h = handleProvider()
        if (h == 0L) return
        synchronized(coreLock) {
            NativeCore.raClearAll(h)
            NativeCore.setHardcoreMode(h, hardcore)
            val includeUnofficial = MegaPrefs.isRaUnofficial()
            val encore = MegaPrefs.isRaEncore()
            session.achievements.forEach { ach ->
                if (ach.memAddr.isBlank()) return@forEach
                if (ach.isUnofficial && !includeUnofficial) return@forEach
                val alreadyDone = if (hardcore) ach.unlockedHardcore else (ach.unlocked || ach.unlockedCasual)
                if (!alreadyDone || encore) {
                    NativeCore.raActivateAchievement(h, ach.id, ach.memAddr)
                }
            }
            if (hardcore) {
                session.leaderboards.forEach { lb ->
                    if (lb.mem.isNotBlank()) {
                        NativeCore.raActivateLeaderboard(h, lb.id, lb.mem, lb.format)
                    }
                }
            }
            if (session.richPresencePatch.isNotBlank() && MegaPrefs.isRaRichPresence()) {
                NativeCore.raActivateRichPresence(h, session.richPresencePatch)
            }
        }
    }

    private fun startLoops(session: RaGameSession) {
        pollJob?.cancel()
        pingJob?.cancel()

        pollJob = scope.launch(Dispatchers.IO) {
            val events = ArrayList<String>(12)
            while (isActive) {
                runCatching {
                    val h = handleProvider()
                    if (h != 0L) {
                        events.clear()
                        var count = 0
                        while (count++ < 12) {
                            val evt = synchronized(coreLock) { NativeCore.raPollEvent(h) } ?: break
                            events.add(evt)
                        }
                        val rp = if (MegaPrefs.isRaRichPresence()) synchronized(coreLock) { NativeCore.raGetRichPresence(h) } else ""
                        if (events.isNotEmpty() || rp.isNotBlank()) {
                            val snapshot = events.toList()
                            withContext(Dispatchers.Main) {
                                for (e in snapshot) handleEvent(e, session)
                                if (rp.isNotBlank() && rp != richPresenceState.value) richPresenceState.value = rp
                            }
                        }
                    }
                }
                delay(250L)
            }
        }

        pingJob = scope.launch(Dispatchers.IO) {
            while (isActive) {
                delay(120_000L)
                runCatching {
                    val (hc, rp) = withContext(Dispatchers.Main) { hardcoreActiveState.value to richPresenceState.value }
                    RetroAchievementsClient.sendPing(
                        gameId = session.gameId,
                        richPresence = rp,
                        gameHash = loadedHash,
                        hardcore = hc,
                    )
                }
            }
        }
    }

    private fun handleEvent(raw: String, session: RaGameSession) {
        val parts = raw.split('|')
        val type = parts.getOrNull(0)?.toIntOrNull() ?: return
        val id = parts.getOrNull(1)?.toIntOrNull() ?: 0
        val extra = parts.getOrNull(2).orEmpty()

        when (type) {
            NativeCore.RA_EVT_ACH_TRIGGERED -> {
                val ach = session.achievements.firstOrNull { it.id == id } ?: return
                val hc = hardcoreActiveState.value
                primedIdsState.value = primedIdsState.value - id
                val updatedList = session.achievements.map {
                    if (it.id == id) it.copy(unlocked = true, unlockedCasual = true, unlockedHardcore = it.unlockedHardcore || hc) else it
                }
                sessionState.value = session.copy(achievements = updatedList)
                if (MegaPrefs.isRaNotifications()) {
                    showUnlockToast(ach, hc)
                }
                scope.launch(Dispatchers.IO) {
                    runCatching { RetroAchievementsClient.awardAchievement(id, hc, loadedHash) }
                }
            }
            NativeCore.RA_EVT_ACH_PRIMED -> {
                if (MegaPrefs.isRaChallengeIndicators()) {
                    primedIdsState.value = primedIdsState.value + id
                }
            }
            NativeCore.RA_EVT_ACH_UNPRIMED, NativeCore.RA_EVT_ACH_RESET -> {
                primedIdsState.value = primedIdsState.value - id
            }
            NativeCore.RA_EVT_ACH_MEASURED -> {
                if (MegaPrefs.isRaProgressIndicators() && extra.isNotBlank()) {
                    val nums = extra.split('/')
                    val v = nums.getOrNull(0)?.toLongOrNull() ?: 0L
                    val t = nums.getOrNull(1)?.toLongOrNull() ?: 0L
                    measuredMap[id] = RaMeasuredProgress(v, t, extra)
                    showMeasuredPill(extra)
                }
            }
            NativeCore.RA_EVT_LBOARD_STARTED, NativeCore.RA_EVT_LBOARD_UPDATED -> {
                if (MegaPrefs.isRaLeaderboardIndicators()) {
                    val lb = session.leaderboards.firstOrNull { it.id == id }
                    activeLeaderboardState.value = RaActiveLeaderboardData(id, lb?.title ?: "Leaderboard", extra)
                }
            }
            NativeCore.RA_EVT_LBOARD_CANCELED -> {
                if (activeLeaderboardState.value?.id == id) activeLeaderboardState.value = null
            }
            NativeCore.RA_EVT_LBOARD_TRIGGERED -> {
                val score = extra.toIntOrNull() ?: 0
                val hc = hardcoreActiveState.value
                if (activeLeaderboardState.value?.id == id) activeLeaderboardState.value = null
                scope.launch(Dispatchers.IO) {
                    runCatching { RetroAchievementsClient.submitLeaderboard(id, score, loadedHash, hc) }
                }
            }
        }
    }

    fun switchMode(targetHardcore: Boolean, onRequireCoreReset: () -> Unit) {
        MegaPrefs.setRaHardcore(targetHardcore)
        hardcoreActiveState.value = targetHardcore
        val session = sessionState.value
        if (targetHardcore) {
            onRequireCoreReset()
        }
        if (session != null) {
            activateRuntime(session, targetHardcore)
        } else {
            val h = handleProvider()
            if (h != 0L) synchronized(coreLock) { NativeCore.setHardcoreMode(h, targetHardcore) }
        }
    }

    private fun showStartupBanner(session: RaGameSession, hardcore: Boolean) {
        if (!MegaPrefs.isRaNotifications()) return
        scope.launch {
            startupBannerState.value = session to hardcore
            delay(4200L)
            startupBannerState.value = null
        }
    }

    private fun showUnlockToast(ach: RaAchievementBadge, hardcore: Boolean) {
        scope.launch {
            unlockToastState.value = RaUnlockToastData(ach, hardcore)
            delay(4800L)
            unlockToastState.value = null
        }
    }

    private fun showMeasuredPill(text: String) {
        scope.launch {
            measuredPillState.value = text
            delay(2800L)
            if (measuredPillState.value == text) measuredPillState.value = null
        }
    }

    fun stop() {
        pollJob?.cancel()
        pingJob?.cancel()
        pollJob = null
        pingJob = null
    }
}
