package com.stormmega.emulator.ui.emulator

import android.os.Build
import android.view.Choreographer
import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.LockSupport
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/**
 * Symmetric lag-clamped high-precision FramePacer (MEGA-028, MEGA-029):
 * - Dynamically tracks authentic Sega NTSC (~59.9227 Hz) and PAL (~49.7014 Hz) timing
 *   from NativeCore.nativeGetVideoInfo (zero hardcoded 59.7275 Hz GBA timings!).
 * - Syncs to Choreographer VSync on 58..62 Hz displays when running NTSC @ 1x.
 * - Uses hybrid LockSupport.parkNanos + short spin-wait (ZERO Thread.sleep!).
 */
class EmulatorFramePacer {

    companion object {
        const val DEFAULT_NTSC_FPS = 59.9227f
        const val DEFAULT_PAL_FPS = 49.7014f
        private const val NS_PER_SEC = 1_000_000_000.0
    }

    @Volatile
    var nativeFps: Float = DEFAULT_NTSC_FPS
        private set

    @Volatile
    var stepNs: Long = fpsToStepNs(DEFAULT_NTSC_FPS)
        private set

    @Volatile
    var displayRefreshHz: Float = 60f

    @Volatile
    var resumed: Boolean = false

    @Volatile
    private var lastVblankNs: Long = 0L

    private var nextTickNs: Long = 0L
    private val vsyncLock = ReentrantLock()
    private val vsyncCond = vsyncLock.newCondition()
    private var vsyncArrived = false

    private val frameCallback = Choreographer.FrameCallback { frameTimeNanos ->
        lastVblankNs = frameTimeNanos
        vsyncLock.withLock {
            vsyncArrived = true
            vsyncCond.signalAll()
        }
    }

    fun fpsToStepNs(fps: Float): Long {
        val safeFps = fps.coerceIn(24f, 120f)
        return (NS_PER_SEC / safeFps.toDouble()).toLong().coerceIn(8_000_000L, 42_000_000L)
    }

    fun updateNativeTimingFromFps(reportedFps: Float) {
        if (reportedFps <= 15f || reportedFps > 125f || reportedFps.isNaN()) return
        if (kotlin.math.abs(reportedFps - nativeFps) >= 0.05f) {
            nativeFps = reportedFps
            stepNs = fpsToStepNs(reportedFps)
        }
    }

    fun resetClock() {
        nextTickNs = 0L
    }

    fun postChoreographerTick(choreographer: Choreographer?) {
        choreographer?.postFrameCallback(frameCallback)
    }

    /**
     * Symmetric lag-clamped next tick calculation with gentle VBlank phase pull.
     */
    fun computePacedTickNs(prevTickNs: Long, nowNs: Long, step: Long): Long {
        if (prevTickNs <= 0L) return nowNs + step
        val maxLagNs = step * 2L
        var candidate = (prevTickNs + step).coerceIn(nowNs - maxLagNs, nowNs + maxLagNs)
        val vblank = lastVblankNs
        if (vblank > 0L && step in 16_000_000L..17_500_000L) {
            val phaseDiff = ((candidate - vblank) % step + step) % step
            if (phaseDiff in 1L..(step / 6L)) {
                candidate -= phaseDiff / 2L
            }
        }
        return candidate
    }

    /**
     * Sleeps cleanly until the next emulation frame deadline using Choreographer on 60Hz NTSC
     * or hybrid LockSupport.parkNanos + spin-wait on PAL / high-refresh / slow-motion / thermal modes.
     */
    fun paceFrame(
        speedMultiplier: Float,
        slowMotion: Boolean,
        thermalThrottle: Boolean,
        frameGenEnabled: Boolean,
        choreographer: Choreographer?,
        useVulkan: Boolean = false,
    ) {
        val effMult = when {
            slowMotion -> 0.5f
            speedMultiplier <= 0f || speedMultiplier >= 15.5f -> return // Unlimited MAX FF
            else -> speedMultiplier.coerceIn(0.25f, 12f)
        }
        val targetStep = (stepNs.toDouble() / effMult.toDouble()).toLong().coerceIn(1_500_000L, 60_000_000L)
        val canUseVsync = !useVulkan && !slowMotion &&
            !thermalThrottle &&
            !frameGenEnabled &&
            effMult in 0.98f..1.02f &&
            resumed &&
            choreographer != null &&
            displayRefreshHz in 58f..62f &&
            targetStep in 16_000_000L..17_500_000L

        if (canUseVsync) {
            vsyncLock.withLock { vsyncArrived = false }
            choreographer.postFrameCallback(frameCallback)
            vsyncLock.withLock {
                if (!vsyncArrived) {
                    runCatching { vsyncCond.await(22L, TimeUnit.MILLISECONDS) }
                }
            }
            nextTickNs = System.nanoTime()
            return
        }

        val now = System.nanoTime()
        val deadline = computePacedTickNs(nextTickNs, now, targetStep)
        nextTickNs = deadline
        sleepUntilNs(deadline, thermalThrottle)
    }

    private fun sleepUntilNs(deadlineNs: Long, thermalThrottle: Boolean) {
        while (true) {
            val remaining = deadlineNs - System.nanoTime()
            if (remaining <= 0L) return
            if (thermalThrottle) {
                LockSupport.parkNanos(remaining)
                return
            }
            if (remaining > 2_000_000L) {
                LockSupport.parkNanos(remaining - 1_500_000L)
            } else if (remaining <= 400_000L) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Thread.onSpinWait()
                }
            } else {
                Thread.yield()
            }
        }
    }
}
