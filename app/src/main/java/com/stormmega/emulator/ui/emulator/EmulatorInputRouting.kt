package com.stormmega.emulator.ui.emulator

/**
 * Pure helper functions for Rewind fractional accumulator & multi-port P1/P2 input routing.
 */
internal object EmulatorInputRouting {

    fun computeRewindStepBatch(
        accum: Float,
        speedMultiplier: Float,
        rewindInterval: Int = 1,
    ): Pair<Int, Float> {
        val m = speedMultiplier.coerceIn(0.5f, 4.0f)
        var rem = accum + ((when { m <= 0.55f -> 0.10f; m <= 1.05f -> 0.25f; m <= 1.55f -> 0.50f; m <= 2.05f -> 1.00f; m <= 3.05f -> 2.00f; else -> 3.50f }) / rewindInterval.coerceIn(1, 8).toFloat())
        var steps = 0
        while (rem >= 1.0f) {
            steps++
            rem -= 1.0f
        }
        return steps to rem
    }

    fun combinePlayerMasks(
        activeVirtualPort: Int,
        touchKeyMask: Int,
        touchTurboMask: Int,
        touchP2AuxMask: Int,
        physicalKeyMasks: IntArray,
        physicalTurboMasks: IntArray,
        turboOn: Boolean,
        outMasks: IntArray,
    ) {
        val touchCombined = touchKeyMask or (if (turboOn) touchTurboMask else 0)
        val virtPort = activeVirtualPort.coerceIn(0, 1)
        for (p in 0 until outMasks.size) {
            val physBase = if (p < physicalKeyMasks.size) physicalKeyMasks[p] else 0
            val physTurbo = if (turboOn && p < physicalTurboMasks.size) physicalTurboMasks[p] else 0
            var m = physBase or physTurbo
            if (p == virtPort) {
                m = m or touchCombined
            }
            if (p == 1) {
                m = m or touchP2AuxMask
            }
            outMasks[p] = m
        }
    }
}
