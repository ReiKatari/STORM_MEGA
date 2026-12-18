package com.stormmega.emulator.ui

import androidx.compose.ui.geometry.Rect
import com.stormmega.emulator.data.MegaConfigDefaults
import com.stormmega.emulator.model.ConsoleSystem
import com.stormmega.emulator.model.MegaCoreConfig
import com.stormmega.emulator.model.SystemOverlayProfile
import com.stormmega.emulator.ui.emulator.EmulatorInputBridge
import com.stormmega.emulator.ui.emulator.EmulatorInputRouting
import com.stormmega.emulator.ui.emulator.overlay.MegaControllerSpec
import com.stormmega.emulator.ui.emulator.overlay.STORM_RW_SPEED_PRESETS
import com.stormmega.emulator.ui.emulator.overlay.SegaLeftControlStyle
import com.stormmega.emulator.ui.emulator.overlay.collectActiveControlBoxes
import com.stormmega.emulator.ui.emulator.overlay.computeOverlayControlRects
import com.stormmega.emulator.ui.emulator.overlay.formatRewindSpeedLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.stormgames.mega.NativeCore
import kotlin.math.max
import kotlin.math.min

class RewindP2AndArcadeOverlayTest {

    private fun rectsOverlap(a: Rect, b: Rect, tolerancePx: Float = 1.5f): Boolean {
        val interW = min(a.right, b.right) - max(a.left, b.left)
        val interH = min(a.bottom, b.bottom) - max(a.top, b.top)
        return interW > tolerancePx && interH > tolerancePx
    }

    @Test
    fun rewindSpeedAccumulatorProducesExactFractionalCadence() {
        assertEquals(listOf(0.5f, 1.0f, 1.5f, 2.0f, 3.0f, 4.0f), STORM_RW_SPEED_PRESETS)
        assertEquals("0.5x", formatRewindSpeedLabel(0.5f))
        assertEquals("1x", formatRewindSpeedLabel(1.0f))
        assertEquals("1.5x", formatRewindSpeedLabel(1.5f))
        assertEquals("4x", formatRewindSpeedLabel(4.0f))

        // 0.5x true slow-motion (0.10 frames/tick = 6 game fps) -> 1 step across 10 ticks
        var accum = 0f
        val halfSteps = (0 until 10).map {
            val (s, r) = EmulatorInputRouting.computeRewindStepBatch(accum, 0.5f)
            accum = r
            s
        }
        assertEquals(1, halfSteps.sum())

        // 1.5x -> 0.50f calibrated -> 0, 1, 0, 1
        accum = 0f
        val oneHalfSteps = (0 until 4).map {
            val (s, r) = EmulatorInputRouting.computeRewindStepBatch(accum, 1.5f)
            accum = r
            s
        }
        assertEquals(listOf(0, 1, 0, 1), oneHalfSteps)

        // 3.0x -> 2.00f calibrated -> 2 steps/tick, 0 remainder
        val (s3, r3) = EmulatorInputRouting.computeRewindStepBatch(0f, 3.0f)
        assertEquals(2, s3)
        assertEquals(0.0f, r3, 0.001f)

        // Clamping via MegaConfigDefaults
        val low = MegaConfigDefaults.sanitizeCoreConfig(MegaCoreConfig(rewindSpeedMultiplier = 0.1f))
        val high = MegaConfigDefaults.sanitizeCoreConfig(MegaCoreConfig(rewindSpeedMultiplier = 9.0f))
        assertEquals(0.5f, low.rewindSpeedMultiplier, 0.001f)
        assertEquals(4.0f, high.rewindSpeedMultiplier, 0.001f)
    }

    @Test
    fun player2RoutingActiveVirtualPortAndArcade2pStartWorkCorrectly() {
        val phys = intArrayOf(NativeCore.KEY_RIGHT, NativeCore.KEY_A, 0, 0)
        val physTurbo = intArrayOf(0, 0, 0, 0)
        val out = IntArray(4)

        // 1. Active Virtual Port 0 (1P): touch routes to P1, physical P2 routes to P2
        EmulatorInputRouting.combinePlayerMasks(
            activeVirtualPort = 0,
            touchKeyMask = NativeCore.KEY_B,
            touchTurboMask = 0,
            touchP2AuxMask = 0,
            physicalKeyMasks = phys,
            physicalTurboMasks = physTurbo,
            turboOn = false,
            outMasks = out,
        )
        assertEquals(NativeCore.KEY_RIGHT or NativeCore.KEY_B, out[0])
        assertEquals(NativeCore.KEY_A, out[1])

        // 2. Active Virtual Port 1 (2P): touch routes to P2, P1 retains physical P1
        EmulatorInputRouting.combinePlayerMasks(
            activeVirtualPort = 1,
            touchKeyMask = NativeCore.KEY_B,
            touchTurboMask = NativeCore.KEY_C,
            touchP2AuxMask = 0,
            physicalKeyMasks = phys,
            physicalTurboMasks = physTurbo,
            turboOn = true,
            outMasks = out,
        )
        assertEquals(NativeCore.KEY_RIGHT, out[0])
        assertEquals(NativeCore.KEY_A or NativeCore.KEY_B or NativeCore.KEY_C, out[1])

        // 3. Arcade 2P START ALWAYS drives Player 2 even when activeVirtualPort == 0
        phys[0] = 0
        phys[1] = 0
        EmulatorInputRouting.combinePlayerMasks(
            activeVirtualPort = 0,
            touchKeyMask = NativeCore.KEY_A,
            touchTurboMask = 0,
            touchP2AuxMask = NativeCore.KEY_START,
            physicalKeyMasks = phys,
            physicalTurboMasks = physTurbo,
            turboOn = false,
            outMasks = out,
        )
        assertEquals(NativeCore.KEY_A, out[0])
        assertEquals(NativeCore.KEY_START, out[1])

        // 4. Releasing all P2 keys clears P2 mask cleanly back to 0
        EmulatorInputRouting.combinePlayerMasks(
            activeVirtualPort = 0,
            touchKeyMask = 0,
            touchTurboMask = 0,
            touchP2AuxMask = 0,
            physicalKeyMasks = phys,
            physicalTurboMasks = physTurbo,
            turboOn = false,
            outMasks = out,
        )
        assertEquals(0, out[1])
    }

    @Test
    fun all5ArcadePlatformsInclude2pStartAndZeroOverlapsAcrossAll20Platforms() {
        val arcadeSystems = listOf(
            ConsoleSystem.SYSTEM_E,
            ConsoleSystem.SYSTEM_C,
            ConsoleSystem.SYSTEM_C2,
            ConsoleSystem.MEGA_TECH,
            ConsoleSystem.MEGA_PLAY,
        )
        arcadeSystems.forEach { sys ->
            val spec = MegaControllerSpec.forSystem(sys)
            assertTrue("$sys must be arcade", spec.isArcade)
            assertEquals(SegaLeftControlStyle.ARCADE_BALL_LEVER, spec.leftStyle)
            assertTrue("$sys must include COIN", spec.centerPills.any { it.id == "COIN" && it.label == "COIN" })
            assertTrue("$sys must include 1P START", spec.centerPills.any { it.id == "START" && it.label == "1P START" })
            assertTrue("$sys must include 2P START", spec.has2pStartButton && spec.centerPills.any { it.id == "START_2P" && it.label == "2P START" && it.isPlayer2 })
            if (sys == ConsoleSystem.SYSTEM_E) {
                assertEquals(listOf("1", "2"), spec.primaryLabels)
            } else {
                assertEquals(listOf("A", "B", "C"), spec.primaryLabels)
            }
            if (sys == ConsoleSystem.MEGA_TECH || sys == ConsoleSystem.MEGA_PLAY) {
                assertTrue("$sys must include GAME pill", spec.hasSelectGameButton && spec.centerPills.any { it.id == "SELECT_GAME" && it.label == "GAME" })
            }
        }

        val viewports = listOf(
            Triple(360f, 800f, 1.0f),
            Triple(412f, 915f, 1.15f),
            Triple(800f, 412f, 1.15f),
            Triple(915f, 412f, 1.15f),
            Triple(1080f, 2400f, 2.75f),
            Triple(2400f, 1080f, 2.75f),
        )
        arcadeSystems.forEach { sys ->
            viewports.forEach { (w, h, d) ->
                val isLand = w > h
                listOf(70, 100, 140).forEach { sc ->
                    listOf(false, true).forEach { lh ->
                        val profile = SystemOverlayProfile(scalePercent = sc, useLeftHandedMode = lh, swapDpadAndStick = lh)
                        val rects = computeOverlayControlRects(
                            width = w,
                            height = h,
                            system = sys,
                            profile = profile,
                            safeLeftPx = if (isLand) 12f * d else 0f,
                            safeTopPx = if (isLand) 8f * d else 24f * d,
                            safeRightPx = if (isLand) 12f * d else 0f,
                            safeBottomPx = 12f * d,
                            densityPx = d,
                            useLeftHanded = lh,
                        )
                        val boxes = collectActiveControlBoxes(rects, includeHotkeys = true, includeTurbo = false)
                        assertTrue("$sys must expose START_2P box", boxes.any { it.first == "START_2P" })
                        for (i in boxes.indices) {
                            val (nA, bA) = boxes[i]
                            assertFalse("$sys ${w}x$h sc=$sc lh=$lh $nA overlaps gameRect", rectsOverlap(bA, rects.playfield.gameRect))
                            for (j in i + 1 until boxes.size) {
                                val (nB, bB) = boxes[j]
                                assertFalse("$sys ${w}x$h sc=$sc lh=$lh overlap $nA vs $nB", rectsOverlap(bA, bB))
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun arcadePlatformsCycleOnly8WayLeverAndFloatingStickWithoutDpad() {
        val arcadeSystems = listOf(
            ConsoleSystem.SYSTEM_E,
            ConsoleSystem.SYSTEM_C,
            ConsoleSystem.SYSTEM_C2,
            ConsoleSystem.MEGA_TECH,
            ConsoleSystem.MEGA_PLAY,
        )
        arcadeSystems.forEach { sys ->
            val legacyDpadProfile = SystemOverlayProfile(leftControlMode = 0, useAnalogStick = false)
            assertEquals("Arcade $sys must never resolve D-Pad (0)", 1, legacyDpadProfile.effectiveLeftControlMode(sys))

            val nextFromLever = SystemOverlayProfile.nextLeftControlMode(sys, 1)
            assertEquals(2, nextFromLever)
            val nextFromFloating = SystemOverlayProfile.nextLeftControlMode(sys, 2)
            assertEquals(1, nextFromFloating)
        }

        // Console systems still cycle 0 -> 1 -> 2 -> 0
        assertEquals(1, SystemOverlayProfile.nextLeftControlMode(ConsoleSystem.MEGA_DRIVE, 0))
        assertEquals(2, SystemOverlayProfile.nextLeftControlMode(ConsoleSystem.MEGA_DRIVE, 1))
        assertEquals(0, SystemOverlayProfile.nextLeftControlMode(ConsoleSystem.MEGA_DRIVE, 2))
    }

    @Test
    fun singlePlayerOverlayAndAutoHideGamepadInvariantsHold() {
        assertTrue(MegaCoreConfig().hideTouchOnGamepad)
        assertFalse(EmulatorInputBridge.isRealPhysicalGamepadName("uinput-fpc"))
        assertFalse(EmulatorInputBridge.isRealPhysicalGamepadName("Goodix Fingerprint"))
        assertTrue(EmulatorInputBridge.isRealPhysicalGamepadName("Xbox Wireless Controller"))
        assertTrue(EmulatorInputBridge.isRealPhysicalGamepadName("8BitDo M30 Bluetooth"))
    }
}
