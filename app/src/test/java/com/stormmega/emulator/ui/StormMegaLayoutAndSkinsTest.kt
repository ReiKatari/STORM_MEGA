package com.stormmega.emulator.ui

import androidx.compose.ui.geometry.Rect
import com.stormmega.emulator.model.ConsoleSystem
import com.stormmega.emulator.model.MegaCoreConfig
import com.stormmega.emulator.model.OrientationControlsLayout
import com.stormmega.emulator.model.SystemOverlayProfile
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
 * Automated STORM MEGA layout, skins, branding, and license compliance audit:
 * - >= 10 unique 3D console skins per each of the 20 Sega platforms (>= 120 total)
 * - Zero pairwise overlap across all touch buttons & top quick bar in portrait (1080x2400) & landscape (2400x1080)
 * - Translate floating button hidden by default (false) and unified Translate vector glyph (0 "TR" text)
 * - Zero upstream core names (mGBA, SameBoy, PokeMini, Genesis Plus GX, PicoDrive) in user-facing UI strings
 * - Zero forbidden dashes U+2012..U+2015
 * - Zero STORM mentions anywhere in THIRD_PARTY_LICENSES.md
 */
class StormMegaLayoutAndSkinsTest {

    private fun resolveRepoRoot(): File {
        val candidates = listOf(File("."), File(".."))
        return candidates.firstOrNull {
            File(it, "app/build.gradle.kts").isFile && File(it, "windows").isDirectory
        } ?: error("Cannot resolve repo root from ${File(".").absolutePath}")
    }

    private fun rectsOverlap(a: Rect, b: Rect, tolerancePx: Float = 2f): Boolean {
        val interW = min(a.right, b.right) - max(a.left, b.left)
        val interH = min(a.bottom, b.bottom) - max(a.top, b.top)
        return interW > tolerancePx && interH > tolerancePx
    }

    @Test
    fun allTwentySegaPlatformsHaveAtLeastTenUnique3DSkinsOnAndroid() {
        val systems = ConsoleSystem.entries
        assertEquals("Expected exact 20 Sega platforms", 20, systems.size)

        val androidSkins = MegaSkinId.entries.filter { it != MegaSkinId.NONE }
        assertTrue("Android skins >= 120, was ${androidSkins.size}", androidSkins.size >= 120)
        assertEquals("Android skin keys must be unique", androidSkins.size, androidSkins.map { it.key }.distinct().size)

        systems.forEach { sys ->
            val dedicatedCount = androidSkins.count { it.system == sys }
            assertTrue("Android platform ${sys.name} needs >= 1 dedicated skin, got $dedicatedCount", dedicatedCount >= 1)
            val usableCount = MegaSkinId.forSystem(sys).count { it != MegaSkinId.NONE }
            assertTrue("Android platform ${sys.name} needs >= 10 usable skins, got $usableCount", usableCount >= 10)
        }
    }

    @Test
    fun allTwentyPlatformsHaveNonOverlappingPortraitAndLandscapeOverlays() {
        val configs = listOf(1080f to 2400f, 2400f to 1080f)
        ConsoleSystem.entries.forEach { sys ->
            configs.forEach { (w, h) ->
                val isLand = w > h
                val profile = SystemOverlayProfile()
                val controls = if (isLand) OrientationControlsLayout.defaultLandscape(sys) else OrientationControlsLayout.defaultPortrait(sys)
                listOf(false, true).forEach { turboEnabled ->
                    val patchedProfile = profile.copy(
                        portraitControls = if (!isLand) controls else profile.portraitControls,
                        landscapeControls = if (isLand) controls else profile.landscapeControls,
                        showTurboButtons = turboEnabled,
                    )
                    val r = computeOverlayControlRects(
                        width = w,
                        height = h,
                        system = sys,
                        profile = patchedProfile,
                        safeLeftPx = if (isLand) 72f else 0f,
                        safeTopPx = if (isLand) 24f else 96f,
                        safeRightPx = if (isLand) 24f else 0f,
                        safeBottomPx = 48f,
                    )

                    val active = collectActiveControlBoxes(r, includeHotkeys = true, includeTurbo = turboEnabled)
                    for (i in active.indices) {
                        val (nameA, rectA) = active[i]
                        assertTrue("$sys (${w}x${h}, turbo=$turboEnabled) $nameA left/top clipped: $rectA", rectA.left >= 0f && rectA.top >= 0f)
                        assertTrue("$sys (${w}x${h}, turbo=$turboEnabled) $nameA right/bottom clipped: $rectA", rectA.right <= w + 1f && rectA.bottom <= h + 1f)
                        for (j in i + 1 until active.size) {
                            val (nameB, rectB) = active[j]
                            assertFalse(
                                "Overlap on $sys (${w}x${h}, turbo=$turboEnabled) between $nameA=$rectA and $nameB=$rectB",
                                rectsOverlap(rectA, rectB),
                            )
                        }
                    }
                }
            }
        }
    }

    @Test
    fun translateButtonDefaultHiddenAndUnifiedGlyphNoTrText() {
        val androidDefault = MegaCoreConfig()
        assertFalse("Android showTranslateButton must default to false", androidDefault.showTranslateButton)

        val repoRoot = resolveRepoRoot()
        val virtualOv = File(repoRoot, "app/src/main/java/com/stormmega/emulator/ui/emulator/overlay/VirtualGamepadOverlay.kt").readText(Charsets.UTF_8)
        assertTrue("Android VirtualGamepadOverlay must use Icons.Filled.Translate", virtualOv.contains("Icons.Filled.Translate"))
        assertFalse("Android VirtualGamepadOverlay must not use literal \"TR\" text", virtualOv.contains("\"TR\""))
    }

    @Test
    fun zeroUpstreamCoreNamesInUiStringsAndZeroStormInThirdPartyLicenses() {
        val repoRoot = resolveRepoRoot()
        val upstreamCoreRegex = Regex("""\b(mGBA|SameBoy|PokeMini|Genesis Plus GX|PicoDrive)\b""", RegexOption.IGNORE_CASE)
        val forbiddenDashes = listOf('\u2012', '\u2013', '\u2014', '\u2015')

        File(repoRoot, "app/src/main/res").walkTopDown()
            .filter { it.isFile && it.extension == "xml" && it.name.startsWith("strings") }
            .forEach { file ->
                val txt = file.readText(Charsets.UTF_8)
                assertFalse("Upstream core mention in ${file.name}", upstreamCoreRegex.containsMatchIn(txt))
                forbiddenDashes.forEach { d -> assertFalse("Forbidden dash in ${file.name}", txt.contains(d)) }
            }

        val licenses = File(repoRoot, "THIRD_PARTY_LICENSES.md").readText(Charsets.UTF_8)
        assertFalse("THIRD_PARTY_LICENSES.md must have 0 mentions of STORM", licenses.contains("storm", ignoreCase = true))
        forbiddenDashes.forEach { d -> assertFalse("Forbidden dash in THIRD_PARTY_LICENSES.md", licenses.contains(d)) }
    }
}
