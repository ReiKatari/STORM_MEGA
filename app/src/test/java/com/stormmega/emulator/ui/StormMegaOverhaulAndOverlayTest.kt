package com.stormmega.emulator.ui

import androidx.compose.ui.geometry.Rect
import com.stormmega.emulator.model.ConsoleSystem
import com.stormmega.emulator.model.MegaCoreConfig
import com.stormmega.emulator.model.SystemOverlayProfile
import com.stormmega.emulator.ui.emulator.overlay.MegaControllerSpec
import com.stormmega.emulator.ui.emulator.overlay.SegaLeftControlStyle
import com.stormmega.emulator.ui.emulator.overlay.collectActiveControlBoxes
import com.stormmega.emulator.ui.emulator.overlay.computeOverlayControlRects
import com.stormmega.emulator.ui.emulator.skin.MegaSkinId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.max
import kotlin.math.min

/**
 * Comprehensive Wave 2B verification suite for STORM MEGA:
 * - Zero pairwise control overlaps & zero gameRect overlaps across ALL 20 Sega platforms,
 *   Portrait & Landscape viewports (360x800, 412x915, 800x412, 915x412), 70%-140% scale,
 *   AND Left-Handed Mode.
 * - MEGA-074 regression: 3-button Genesis/MD/Sega CD/Mega-CD/TeraDrive ALWAYS include A, B, AND C.
 * - MEGA-075 regression: SYSTEM_E ALWAYS includes COIN + 1P START + 1 + 2 + Arcade Ball-Top Lever.
 * - MEGA-076 regression: MASTER_SYSTEM / MARK_III / GAME_GEAR / SG_1000 / SG_1000_II / SC_3000
 *   label buttons "1" & "2" and SC_3000 has NO PAUSE button.
 * - Codebase quality invariants: every .kt under app/src/main/java has <= 650 LOC,
 *   0 `!!`, 0 forbidden dashes (U+2012..U+2015), 0 `Gbca`/`GBCA` references.
 */
class StormMegaOverhaulAndOverlayTest {

    private fun resolveRepoRoot(): File {
        var cur: File? = File(".").canonicalFile
        while (cur != null) {
            if (File(cur, "app/src/main/java/com/stormmega/emulator").isDirectory) {
                return cur
            }
            cur = cur.parentFile
        }
        error("Could not locate STORM MEGA repository root from ${File(".").canonicalPath}")
    }

    private fun rectsOverlap(a: Rect, b: Rect, tolerancePx: Float = 1.5f): Boolean {
        val interW = min(a.right, b.right) - max(a.left, b.left)
        val interH = min(a.bottom, b.bottom) - max(a.top, b.top)
        return interW > tolerancePx && interH > tolerancePx
    }

    @Test
    fun all20SegaPlatformsHaveZeroControlAndGameRectOverlapsAcrossScalesAndLeftHanded() {
        val viewports = listOf(
            Triple(360f, 800f, 1.0f),
            Triple(412f, 915f, 1.15f),
            Triple(800f, 412f, 1.15f),
            Triple(915f, 412f, 1.15f),
            Triple(1080f, 2400f, 2.75f),
            Triple(2400f, 1080f, 2.75f),
        )
        val scales = listOf(70, 100, 120, 140)
        val handedModes = listOf(false, true)

        assertEquals(20, ConsoleSystem.entries.size)

        ConsoleSystem.entries.forEach { system ->
            viewports.forEach { (w, h, density) ->
                val isLand = w > h
                scales.forEach { scalePct ->
                    handedModes.forEach { leftHanded ->
                        val profile = SystemOverlayProfile(
                            scalePercent = scalePct,
                            useLeftHandedMode = leftHanded,
                            swapDpadAndStick = leftHanded,
                            showSixButtons = system.isSixButtonSystem,
                        )
                        val rects = computeOverlayControlRects(
                            width = w,
                            height = h,
                            system = system,
                            profile = profile,
                            safeLeftPx = if (isLand) 12f * density else 0f,
                            safeTopPx = if (isLand) 8f * density else 24f * density,
                            safeRightPx = if (isLand) 12f * density else 0f,
                            safeBottomPx = 12f * density,
                            densityPx = density,
                            sixButtonPad = system.isSixButtonSystem,
                            useLeftHanded = leftHanded,
                        )

                        val gameRect = rects.playfield.gameRect
                        val active = collectActiveControlBoxes(rects, includeHotkeys = true, includeTurbo = false)
                        assertTrue("Expected controls for $system", active.isNotEmpty())

                        for (i in active.indices) {
                            val (nameA, boxA) = active[i]
                            assertTrue(
                                "$system (${w}x${h}, scale=$scalePct, LH=$leftHanded) $nameA clipped out of bounds: $boxA",
                                boxA.left >= -1.5f && boxA.top >= -1.5f && boxA.right <= w + 1.5f && boxA.bottom <= h + 1.5f,
                            )
                            assertFalse(
                                "$system (${w}x${h}, scale=$scalePct, LH=$leftHanded) $nameA=$boxA overlaps gameRect=$gameRect",
                                rectsOverlap(boxA, gameRect),
                            )
                            for (j in i + 1 until active.size) {
                                val (nameB, boxB) = active[j]
                                assertFalse(
                                    "$system (${w}x${h}, scale=$scalePct, LH=$leftHanded) overlap between $nameA=$boxA and $nameB=$boxB",
                                    rectsOverlap(boxA, boxB),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun mega074ThreeButtonModeAlwaysPreservesAAndBAndC() {
        val sixteenBitSystems = listOf(
            ConsoleSystem.GENESIS,
            ConsoleSystem.MEGA_DRIVE,
            ConsoleSystem.SEGA_CD,
            ConsoleSystem.MEGA_CD,
            ConsoleSystem.TERADRIVE,
        )
        sixteenBitSystems.forEach { sys ->
            val spec3 = MegaControllerSpec.forSystem(sys, sixButtonPad = false)
            assertTrue("$sys 3-btn must include A", spec3.faceButtons.any { it.id == "A" && it.label == "A" })
            assertTrue("$sys 3-btn must include B", spec3.faceButtons.any { it.id == "B" && it.label == "B" })
            assertTrue("$sys 3-btn must ALWAYS include C (MEGA-074)", spec3.faceButtons.any { it.id == "C" && it.label == "C" })
            assertFalse("$sys 3-btn must NOT include X/Y/Z", spec3.hasXyzButtons)
            assertFalse("$sys 3-btn must NOT include MODE", spec3.hasModeButton)
            assertTrue("$sys 3-btn must include START", spec3.centerPills.any { it.id == "START" })
        }

        // 32X and Nomad always retain 6-button layout even if global 6-btn toggle is off
        listOf(ConsoleSystem.SEGA_32X, ConsoleSystem.NOMAD).forEach { sys ->
            val spec = MegaControllerSpec.forSystem(sys, sixButtonPad = false)
            assertTrue("$sys must always have 6 buttons", spec.hasSixButtons && spec.hasXyzButtons && spec.hasModeButton)
        }
    }

    @Test
    fun mega075SystemEAndAllArcadeSystemsHaveArcadeLeverCoinAnd1pStart() {
        val sysE = MegaControllerSpec.forSystem(ConsoleSystem.SYSTEM_E)
        assertTrue("SYSTEM_E must be arcade", sysE.isArcade)
        assertEquals(SegaLeftControlStyle.ARCADE_BALL_LEVER, sysE.leftStyle)
        assertEquals(listOf("1", "2"), sysE.primaryLabels)
        assertTrue("SYSTEM_E must include COIN", sysE.centerPills.any { it.id == "COIN" && it.label == "COIN" })
        assertTrue("SYSTEM_E must include 1P START", sysE.centerPills.any { it.id == "START" && it.label == "1P START" })

        listOf(ConsoleSystem.SYSTEM_C, ConsoleSystem.SYSTEM_C2, ConsoleSystem.MEGA_TECH, ConsoleSystem.MEGA_PLAY).forEach { sys ->
            val spec = MegaControllerSpec.forSystem(sys)
            assertTrue("$sys must be arcade", spec.isArcade)
            assertEquals(SegaLeftControlStyle.ARCADE_BALL_LEVER, spec.leftStyle)
            assertEquals(listOf("A", "B", "C"), spec.primaryLabels)
            assertTrue("$sys must include COIN", spec.hasCoinButton)
            assertTrue("$sys must include 1P START", spec.centerPills.any { it.label == "1P START" })
        }

        listOf(ConsoleSystem.MEGA_TECH, ConsoleSystem.MEGA_PLAY).forEach { sys ->
            val spec = MegaControllerSpec.forSystem(sys)
            assertTrue("$sys must include SELECT GAME", spec.hasSelectGameButton)
        }
    }

    @Test
    fun mega076EightBitConsolesUseNumeric12LabelsAndSc3000HasNoPauseButton() {
        val eightBit = listOf(
            ConsoleSystem.MASTER_SYSTEM,
            ConsoleSystem.MARK_III,
            ConsoleSystem.GAME_GEAR,
            ConsoleSystem.SG_1000,
            ConsoleSystem.SG_1000_II,
            ConsoleSystem.SC_3000,
        )
        eightBit.forEach { sys ->
            val spec = MegaControllerSpec.forSystem(sys)
            assertEquals("$sys must label face buttons 1 and 2 (MEGA-076)", listOf("1", "2"), spec.primaryLabels)
        }

        val sc3000 = MegaControllerSpec.forSystem(ConsoleSystem.SC_3000)
        assertFalse("SC-3000 must NOT have a PAUSE button (MEGA-076)", sc3000.hasPauseButton)
        assertTrue("SC-3000 must expose KEYB keyboard toggle", sc3000.hasKeyboard)
        assertTrue("Game Gear must have blue START button", MegaControllerSpec.forSystem(ConsoleSystem.GAME_GEAR).hasBlueStartButton)
        assertTrue("Pico & Beena must share unified Pico controller", MegaControllerSpec.forSystem(ConsoleSystem.PICO).isPicoOrBeena && MegaControllerSpec.forSystem(ConsoleSystem.BEENA).isPicoOrBeena)
    }

    @Test
    fun megaCoreDefaultsAndSkinsAreClean() {
        val cfg = MegaCoreConfig()
        assertFalse("showFpsCounter must default to false", cfg.showFpsCounter)
        assertFalse("showTranslateButton must default to false", cfg.showTranslateButton)
        val defOv = SystemOverlayProfile()
        assertFalse("showTurboButtons must default to false on MEGA", defOv.showTurboButtons)
        assertEquals("layoutVersion must be 16", 16, defOv.layoutVersion)
        assertTrue("autoSaveOnExit must default to true", cfg.autoSaveOnExit)
        assertTrue("MegaSkinId catalog must contain >= 120 skins", MegaSkinId.entries.count { it != MegaSkinId.NONE } >= 120)
        ConsoleSystem.entries.forEach { sys ->
            assertTrue("Each system needs >= 10 skins", MegaSkinId.forSystem(sys).count { it != MegaSkinId.NONE } >= 10)
        }
    }

    @Test
    fun allMainKotlinFilesSatisfyLocZeroNotNullZeroForbiddenDashesZeroGbca() {
        val repoRoot = resolveRepoRoot()
        val mainJava = File(repoRoot, "app/src/main/java")
        val forbiddenDashes = listOf('\u2012', '\u2013', '\u2014', '\u2015')
        val notNullRegex = Regex("""!!""")
        val gbcaRegex = Regex("""gbca""", RegexOption.IGNORE_CASE)

        val ktFiles = mainJava.walkTopDown().filter { it.isFile && it.extension == "kt" }.sortedBy { it.path }.toList()
        assertTrue("Expected Kotlin source files under app/src/main/java", ktFiles.isNotEmpty())

        val violations = mutableListOf<String>()
        ktFiles.forEach { f ->
            val rel = f.relativeTo(mainJava).invariantSeparatorsPath
            val lines = f.readLines(Charsets.UTF_8)
            val txt = lines.joinToString("\n")
            if (lines.size > 650) {
                violations += "$rel exceeds 650 LOC (${lines.size})"
            }
            if (notNullRegex.containsMatchIn(txt)) {
                violations += "$rel contains !! operator"
            }
            if (gbcaRegex.containsMatchIn(txt)) {
                violations += "$rel contains legacy Gbca/GBCA reference"
            }
            forbiddenDashes.forEach { dash ->
                if (txt.contains(dash)) {
                    violations += "$rel contains forbidden dash U+${dash.code.toString(16).uppercase()}"
                }
            }
        }
        assertTrue("Static invariant violations:\n${violations.joinToString("\n")}", violations.isEmpty())
    }
}
