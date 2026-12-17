package com.stormmega.emulator.ui.emulator

import ru.stormgames.mega.NativeCore

/**
 * Real-time Netplay runtime bridge wired directly to Wave 1A's nativeNetplay* APIs (MEGA-052, MEGA-060):
 * - Uses only unified nativeNetplay* transport APIs.
 * - Sends local controller input mask each frame via nativeNetplaySendInput.
 * - Polls remote peer input via nativeNetplayPollInput and feeds Player 2 via nativeSetPlayerKeys.
 * - Performs automatic initial state sync (nativeNetplaySendStateSync / nativeNetplayPollStateSync)
 *   when a remote peer connects so both consoles stay 100% deterministic.
 */
class EmulatorNetplayBridge {

    @Volatile
    var latestStatus: NativeCore.NetplayStatusInfo = NativeCore.NetplayStatusInfo()
        private set

    private var frameCounter: Int = 0
    private var statusPollCounter: Int = 0
    private var initialSyncSent: Boolean = false
    private val lastRemoteMasks = IntArray(4)

    fun reset() {
        frameCounter = 0
        statusPollCounter = 0
        initialSyncSent = false
        lastRemoteMasks.fill(0)
        latestStatus = NativeCore.NetplayStatusInfo()
    }

    fun isActive(): Boolean = latestStatus.active

    fun remoteMaskForPlayer(playerIdx: Int): Int =
        if (playerIdx in 0..3) lastRemoteMasks[playerIdx] else 0

    /**
     * Called once per emulation frame inside emuThread when nativeHandle != 0L.
     */
    fun tickFrame(handle: Long, localPadMask: Int) {
        if (handle == 0L) return

        // Refresh netplay status every 20 frames (~3 Hz) to keep frame loop fast
        if (statusPollCounter++ % 20 == 0) {
            val raw = runCatching { NativeCore.nativeNetplayGetStatus(handle) }.getOrNull()
            latestStatus = NativeCore.parseNetplayStatus(raw)
            if (!latestStatus.active) {
                initialSyncSent = false
                if (lastRemoteMasks.any { it != 0 }) {
                    lastRemoteMasks.fill(0)
                    NativeCore.nativeSetPlayerKeys(handle, 1, 0)
                }
                return
            }
        }

        val st = latestStatus
        if (!st.active) return

        frameCounter++
        val localSlot = st.playerSlot.coerceIn(0, 3)

        // 1. Send initial savestate sync from host when peer first connects
        if (st.connected && !initialSyncSent) {
            val isHost = st.mode == NativeCore.NETPLAY_MODE_LAN_HOST ||
                st.mode == NativeCore.NETPLAY_MODE_INTERNET_HOST ||
                st.mode == NativeCore.NETPLAY_MODE_LOCAL_NET_HOST
            if (isHost) {
                runCatching { NativeCore.nativeNetplaySendStateSync(handle, frameCounter) }
            }
            initialSyncSent = true
        }

        // 2. Client polls incoming state sync packets from host
        if (st.connected) {
            val isClient = st.mode == NativeCore.NETPLAY_MODE_LAN_CLIENT ||
                st.mode == NativeCore.NETPLAY_MODE_INTERNET_CLIENT ||
                st.mode == NativeCore.NETPLAY_MODE_LOCAL_NET_CLIENT
            if (isClient) {
                runCatching { NativeCore.nativeNetplayPollStateSync(handle) }
            }
        }

        // 3. Transmit local player's pad bitmask for this frame
        runCatching {
            NativeCore.nativeNetplaySendInput(handle, frameCounter, localSlot, localPadMask)
        }

        // 4. Drain incoming peer input queue and cache per-slot remote masks
        var polled = 0
        while (polled < 8) {
            val pkt = runCatching { NativeCore.nativeNetplayPollInput(handle) }.getOrNull() ?: break
            if (pkt.size >= 3) {
                val remoteSlot = pkt[1].coerceIn(0, 3)
                val remoteMask = pkt[2]
                if (remoteSlot != localSlot || st.mode == NativeCore.NETPLAY_MODE_LOCAL) {
                    val targetPlayer = if (remoteSlot == localSlot) 1 else remoteSlot
                    lastRemoteMasks[targetPlayer] = remoteMask
                }
            }
            polled++
        }

        // 5. Route P1/P2 ports cleanly for both Host (slot 0) and Client (slot 1)
        if (st.mode != NativeCore.NETPLAY_MODE_LOCAL) {
            if (localSlot == 0) {
                NativeCore.nativeSetKeys(handle, localPadMask)
                NativeCore.nativeSetPlayerKeys(handle, 1, lastRemoteMasks[1])
            } else {
                NativeCore.nativeSetKeys(handle, lastRemoteMasks[0])
                NativeCore.nativeSetPlayerKeys(handle, localSlot, localPadMask)
            }
        }
    }

    fun stop(handle: Long) {
        if (handle != 0L) {
            com.stormmega.emulator.netplay.StormActiveRelayRegistry.release(handle)
            runCatching { NativeCore.nativeNetplayStop(handle) }
            runCatching { NativeCore.nativeSetPlayerKeys(handle, 1, 0) }
        }
        reset()
    }
}
