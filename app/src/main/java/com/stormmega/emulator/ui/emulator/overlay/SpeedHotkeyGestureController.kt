package com.stormmega.emulator.ui.emulator.overlay

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.withTimeoutOrNull

const val SPEED_HOLD_THRESHOLD_MS = 260L
const val SPEED_DOUBLE_TAP_WINDOW_MS = 450L

/**
 * Unified 3-gesture state machine for Fast-Forward & Rewind speed hotkeys (Rule 27):
 * - Single short tap (< 260ms): toggles ON / OFF immediately on release.
 * - Press-and-hold (>= 260ms): momentary active while held, turns OFF on release (never opens radial wheel).
 * - Fast double-tap (2nd down <= 280ms after 1st short tap up): restores pre-tap state and opens radial speed wheel.
 */
class SpeedHotkeyGestureController(
    private val holdThresholdMs: Long = SPEED_HOLD_THRESHOLD_MS,
    private val doubleTapWindowMs: Long = SPEED_DOUBLE_TAP_WINDOW_MS,
) {
    enum class DownOutcome {
        PENDING_TAP_OR_HOLD,
        DOUBLE_TAP_RADIAL,
    }

    private var lastShortTapUpMs: Long = -1L
    private var preFirstTapActive: Boolean = false
    private var activeGestureDownMs: Long = -1L
    private var gesturePreTapActive: Boolean = false
    private var momentaryHoldActive: Boolean = false
    private var doubleTapRadialActive: Boolean = false

    val isMomentaryHeld: Boolean
        get() = momentaryHoldActive

    val isDoubleTapRadialActive: Boolean
        get() = doubleTapRadialActive

    fun onPointerDown(
        nowMs: Long,
        currentActive: Boolean,
        onSetActive: (Boolean) -> Unit,
        onOpenRadial: () -> Unit,
    ): DownOutcome {
        if (lastShortTapUpMs >= 0L && (nowMs - lastShortTapUpMs) in 0L..doubleTapWindowMs) {
            lastShortTapUpMs = -1L
            doubleTapRadialActive = true
            momentaryHoldActive = false
            activeGestureDownMs = nowMs
            onSetActive(preFirstTapActive)
            onOpenRadial()
            return DownOutcome.DOUBLE_TAP_RADIAL
        }
        lastShortTapUpMs = -1L
        activeGestureDownMs = nowMs
        gesturePreTapActive = currentActive
        momentaryHoldActive = false
        doubleTapRadialActive = false
        return DownOutcome.PENDING_TAP_OR_HOLD
    }

    fun onHoldThresholdElapsed(onSetActive: (Boolean) -> Unit): Boolean {
        if (doubleTapRadialActive || activeGestureDownMs < 0L || momentaryHoldActive) return false
        momentaryHoldActive = true
        lastShortTapUpMs = -1L
        onSetActive(true)
        return true
    }

    fun onPointerUp(
        nowMs: Long,
        onSetActive: (Boolean) -> Unit,
        onRadialDragEnd: () -> Unit,
    ) {
        if (doubleTapRadialActive) {
            doubleTapRadialActive = false
            activeGestureDownMs = -1L
            onRadialDragEnd()
            return
        }
        val downMs = activeGestureDownMs
        activeGestureDownMs = -1L
        if (momentaryHoldActive || (downMs >= 0L && (nowMs - downMs) >= holdThresholdMs)) {
            momentaryHoldActive = false
            lastShortTapUpMs = -1L
            onSetActive(false)
            return
        }
        preFirstTapActive = gesturePreTapActive
        lastShortTapUpMs = nowMs
        onSetActive(!gesturePreTapActive)
    }

    fun onPointerCancel(
        onSetActive: (Boolean) -> Unit,
        onRadialDragEnd: () -> Unit,
    ) {
        activeGestureDownMs = -1L
        if (doubleTapRadialActive) {
            doubleTapRadialActive = false
            onRadialDragEnd()
        } else if (momentaryHoldActive) {
            momentaryHoldActive = false
            onSetActive(false)
        }
    }

    fun reset() {
        lastShortTapUpMs = -1L
        preFirstTapActive = false
        activeGestureDownMs = -1L
        gesturePreTapActive = false
        momentaryHoldActive = false
        doubleTapRadialActive = false
    }
}

internal fun Modifier.speedHotkeyPointerGestures(
    enabled: Boolean,
    isActiveProvider: () -> Boolean,
    anchorCenterProvider: () -> Offset,
    boundsTopLeftProvider: () -> Offset,
    onPressedChanged: (Boolean) -> Unit,
    onSetActive: (Boolean) -> Unit,
    onOpenRadial: (Offset) -> Unit,
    onRadialMove: (Offset) -> Unit,
    onRadialEnd: () -> Unit,
): Modifier = composed {
    if (!enabled) return@composed this
    val controller = remember { SpeedHotkeyGestureController() }
    this.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            down.consume()
            onPressedChanged(true)
            val outcome = controller.onPointerDown(
                nowMs = down.uptimeMillis,
                currentActive = isActiveProvider(),
                onSetActive = onSetActive,
                onOpenRadial = { onOpenRadial(anchorCenterProvider()) },
            )
            if (outcome == SpeedHotkeyGestureController.DownOutcome.DOUBLE_TAP_RADIAL) {
                var lastUpMs = down.uptimeMillis
                while (true) {
                    val ev = awaitPointerEvent()
                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                    ch.consume()
                    lastUpMs = ch.uptimeMillis
                    if (ch.pressed) {
                        onRadialMove(boundsTopLeftProvider() + ch.position)
                    } else {
                        break
                    }
                }
                onPressedChanged(false)
                controller.onPointerUp(lastUpMs, onSetActive, onRadialEnd)
                return@awaitEachGesture
            }

            var releasedUptimeMs: Long? = null
            val earlyUp = withTimeoutOrNull(SPEED_HOLD_THRESHOLD_MS) {
                while (true) {
                    val ev = awaitPointerEvent()
                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                    if (!ch.pressed) {
                        ch.consume()
                        releasedUptimeMs = ch.uptimeMillis
                        return@withTimeoutOrNull true
                    }
                }
                false
            }
            if (earlyUp == true) {
                onPressedChanged(false)
                controller.onPointerUp(
                    nowMs = releasedUptimeMs ?: down.uptimeMillis,
                    onSetActive = onSetActive,
                    onRadialDragEnd = onRadialEnd,
                )
            } else {
                controller.onHoldThresholdElapsed(onSetActive)
                var holdUpMs = down.uptimeMillis + SPEED_HOLD_THRESHOLD_MS
                while (true) {
                    val ev = awaitPointerEvent()
                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                    ch.consume()
                    holdUpMs = ch.uptimeMillis
                    if (!ch.pressed) break
                }
                onPressedChanged(false)
                controller.onPointerUp(
                    nowMs = holdUpMs,
                    onSetActive = onSetActive,
                    onRadialDragEnd = onRadialEnd,
                )
            }
        }
    }
}
