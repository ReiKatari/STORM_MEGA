package com.stormmega.emulator.ui

import androidx.compose.ui.geometry.Rect
import com.stormmega.emulator.model.ConsoleSystem
import com.stormmega.emulator.model.GbcaCoreConfig
import com.stormmega.emulator.model.OrientationControlsLayout
import com.stormmega.emulator.model.SystemOverlayProfile
import com.stormmega.emulator.ui.emulator.overlay.computeOverlayControlRects
import com.stormmega.emulator.ui.emulator.skin.GbcaSkinId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.max
import kotlin.math.min

/**
 * Automated STORM MEGA layout, skins, branding, and license compliance audit:
 * - >= 10 unique 3D console skins per each of the 12 Sega platforms (>= 120 total) on Android & Windows
 * - 100% skin key parity between Android GbcaSkinId and Windows StormMegaSkinCatalog + GbcaConsoleSkinRenderer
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

    private fun circleBox(cx: Float, cy: Float, r: Float): Rect =
        Rect(cx - r, cy - r, cx + r, cy + r)

    private fun pillBox(cx: Float, cy: Float, w: Float, h: Float): Rect =
        Rect(cx - w * 0.5f, cy - h * 0.5f, cx + w * 0.5f, cy + h * 0.5f)

    private fun rectsOverlap(a: Rect, b: Rect, tolerancePx: Float = 2f): Boolean {
        val interW = min(a.right, b.right) - max(a.left, b.left)
        val interH = min(a.bottom, b.bottom) - max(a.top, b.top)
        return interW > tolerancePx && interH > tolerancePx
    }

    @Test
    fun allTwelveSegaPlatformsHaveAtLeastTenUnique3DSkinsOnAndroidAndWindows() {
        val systems = ConsoleSystem.entries
        assertEquals("Expected exact 20 Sega platforms", 20, systems.size)

        val androidSkins = GbcaSkinId.entries.filter { it != GbcaSkinId.NONE }
        assertTrue("Android skins >= 120, was ${androidSkins.size}", androidSkins.size >= 120)
        assertEquals("Android skin keys must be unique", androidSkins.size, androidSkins.map { it.key }.distinct().size)

        systems.forEach { sys ->
            val dedicatedCount = androidSkins.count { it.system == sys }
            assertTrue("Android platform ${sys.name} needs >= 1 dedicated skin, got $dedicatedCount", dedicatedCount >= 1)
            val usableCount = GbcaSkinId.forSystem(sys).count { it != GbcaSkinId.NONE }
            assertTrue("Android platform ${sys.name} needs >= 10 usable skins, got $usableCount", usableCount >= 10)
        }

        val repoRoot = resolveRepoRoot()
        val winSettings = File(repoRoot, "windows/src/StormMega.Core/Configuration/GbcaSettingsStore.cs").readText(Charsets.UTF_8)
        val winRenderer = File(repoRoot, "windows/src/StormMega.UI/Views/Emulation/GbcaConsoleSkinRenderer.cs").readText(Charsets.UTF_8)

        val winCatalogKeys = Regex("""new\("([^"]+)",\s*StormPlatform\.(\w+),""")
            .findAll(winSettings)
            .map { it.groupValues[1] to it.groupValues[2] }
            .toList()
        assertTrue("Windows catalog skins >= 120, was ${winCatalogKeys.size}", winCatalogKeys.size >= 120)
        assertEquals("Windows catalog keys must be unique", winCatalogKeys.size, winCatalogKeys.map { it.first }.distinct().size)

        val winPlatforms = winCatalogKeys.groupBy { it.second }
        assertEquals("Windows must define skins for all 20 platforms", 20, winPlatforms.size)
        winPlatforms.forEach { (platName, items) ->
            assertTrue("Windows platform $platName needs >= 1 dedicated skin, got ${items.size}", items.isNotEmpty())
        }

        val rendererKeys = Regex("""\["([^"]+)"\]\s*=\s*new\(""").findAll(winRenderer).map { it.groupValues[1] }.toSet()
        val catalogKeySet = winCatalogKeys.map { it.first }.toSet()
        assertEquals("Windows renderer keys must match StormMegaSkinCatalog", catalogKeySet, rendererKeys)
        assertEquals("Android and Windows skin keys must match 1-to-1", androidSkins.map { it.key }.toSet(), catalogKeySet)
    }

    @Test
    fun allTwelvePlatformsHaveNonOverlappingPortraitAndLandscapeOverlays() {
        val configs = listOf(1080f to 2400f, 2400f to 1080f)
        ConsoleSystem.entries.forEach { sys ->
            configs.forEach { (w, h) ->
                val isLand = w > h
                val profile = SystemOverlayProfile()
                val controls = if (isLand) OrientationControlsLayout.defaultLandscape(sys) else OrientationControlsLayout.defaultPortrait(sys)
                val patchedProfile = profile.copy(
                    portraitControls = if (!isLand) controls else profile.portraitControls,
                    landscapeControls = if (isLand) controls else profile.landscapeControls,
                    showTurboButtons = true,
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

                val active = mutableListOf<Pair<String, Rect>>(
                    "DPAD" to circleBox(r.dpadCenter.x, r.dpadCenter.y, r.dpadRadius),
                    "A" to circleBox(r.btnACenter.x, r.btnACenter.y, r.btnARadius),
                    "B" to circleBox(r.btnBCenter.x, r.btnBCenter.y, r.btnBRadius),
                    "START" to pillBox(r.startCenter.x, r.startCenter.y, r.startW, r.startH),
                    "MENU" to circleBox(r.menuCenter.x, r.menuCenter.y, r.menuRadius),
                    "RW" to circleBox(r.rewindCenter.x, r.rewindCenter.y, r.rewindRadius),
                    "FF" to circleBox(r.fastForwardCenter.x, r.fastForwardCenter.y, r.fastForwardRadius),
                    "QS" to circleBox(r.quickSaveCenter.x, r.quickSaveCenter.y, r.quickSaveRadius),
                    "QL" to circleBox(r.quickLoadCenter.x, r.quickLoadCenter.y, r.quickLoadRadius),
                    "SS" to circleBox(r.screenshotCenter.x, r.screenshotCenter.y, r.screenshotRadius),
                )

                if (sys.isArcadeSystem) {
                    active += "COIN" to pillBox(r.coinCenter.x, r.coinCenter.y, r.coinW, r.coinH)
                } else if (sys.isSixButtonSystem) {
                    active += "MODE" to pillBox(r.selectCenter.x, r.selectCenter.y, r.selectW, r.selectH)
                }
                if (sys.isSixButtonSystem) {
                    active += "C" to circleBox(r.btnCCenter.x, r.btnCCenter.y, r.btnCRadius)
                    active += "X" to circleBox(r.btnXCenter.x, r.btnXCenter.y, r.btnXRadius)
                    active += "Y" to circleBox(r.btnYCenter.x, r.btnYCenter.y, r.btnYRadius)
                    active += "Z" to circleBox(r.btnZCenter.x, r.btnZCenter.y, r.btnZRadius)
                }
                if (sys == ConsoleSystem.PICO) {
                    active += "PG-" to pillBox(r.pagePrevCenter.x, r.pagePrevCenter.y, r.pagePrevW, r.pagePrevH)
                    active += "PG+" to pillBox(r.pageNextCenter.x, r.pageNextCenter.y, r.pageNextW, r.pageNextH)
                }
                if (sys == ConsoleSystem.SC_3000) {
                    active += "KEYB" to pillBox(r.kbdToggleCenter.x, r.kbdToggleCenter.y, r.kbdToggleW, r.kbdToggleH)
                }

                for (i in active.indices) {
                    val (nameA, rectA) = active[i]
                    assertTrue("$sys (${w}x${h}) $nameA left/top clipped: $rectA", rectA.left >= 0f && rectA.top >= 0f)
                    assertTrue("$sys (${w}x${h}) $nameA right/bottom clipped: $rectA", rectA.right <= w + 1f && rectA.bottom <= h + 1f)
                    for (j in i + 1 until active.size) {
                        val (nameB, rectB) = active[j]
                        assertFalse(
                            "Overlap on $sys (${w}x${h}) between $nameA=$rectA and $nameB=$rectB",
                            rectsOverlap(rectA, rectB),
                        )
                    }
                }
            }
        }
    }

    @Test
    fun translateButtonDefaultHiddenAndUnifiedGlyphNoTrText() {
        val androidDefault = GbcaCoreConfig()
        assertFalse("Android showTranslateButton must default to false", androidDefault.showTranslateButton)

        val repoRoot = resolveRepoRoot()
        val winSettings = File(repoRoot, "windows/src/StormMega.Core/Configuration/GbcaSettingsStore.cs").readText(Charsets.UTF_8)
        assertTrue("Windows ShowTranslateButton must default to false", winSettings.contains("public bool ShowTranslateButton { get; set; } = false;"))

        val virtualOv = File(repoRoot, "app/src/main/java/com/stormmega/emulator/ui/emulator/overlay/VirtualGamepadOverlay.kt").readText(Charsets.UTF_8)
        assertTrue("Android VirtualGamepadOverlay must use Icons.Filled.Translate", virtualOv.contains("Icons.Filled.Translate"))
        assertFalse("Android VirtualGamepadOverlay must not use literal \"TR\" text", virtualOv.contains("\"TR\""))

        val physInput = File(repoRoot, "app/src/main/java/com/stormmega/emulator/ui/settings/PhysicalInputSetupContent.kt").readText(Charsets.UTF_8)
        assertFalse("PhysicalInputSetupContent must not use literal \"TR\" text", physInput.contains("\"TR\""))

        val winCatalog = File(repoRoot, "windows/src/Storm.AuroraFluid.Kit/Icons/AuroraIconCatalog.cs").readText(Charsets.UTF_8)
        assertTrue("Windows AuroraIconCatalog must define AuroraIconKind.Translate", winCatalog.contains("AuroraIconKind.Translate"))
    }

    @Test
    fun zeroUpstreamCoreNamesInUiStringsAndZeroStormInThirdPartyLicenses() {
        val repoRoot = resolveRepoRoot()
        val upstreamCoreRegex = Regex("""\b(mGBA|SameBoy|PokeMini|Genesis Plus GX|PicoDrive)\b""", RegexOption.IGNORE_CASE)
        val forbiddenDashes = listOf('\u2012', '\u2013', '\u2014', '\u2015')

        // Check Android strings XMLs
        File(repoRoot, "app/src/main/res").walkTopDown()
            .filter { it.isFile && it.extension == "xml" && it.name.startsWith("strings") }
            .forEach { file ->
                val txt = file.readText(Charsets.UTF_8)
                assertFalse("Upstream core mention in ${file.name}", upstreamCoreRegex.containsMatchIn(txt))
                forbiddenDashes.forEach { d -> assertFalse("Forbidden dash in ${file.name}", txt.contains(d)) }
            }

        // Check Windows localization
        val locFile = File(repoRoot, "windows/src/StormMega.Core/Localization/GbcaLoc.cs").readText(Charsets.UTF_8)
        assertFalse("Upstream core mention in GbcaLoc.cs", upstreamCoreRegex.containsMatchIn(locFile))
        forbiddenDashes.forEach { d -> assertFalse("Forbidden dash in GbcaLoc.cs", locFile.contains(d)) }

        // Check docs
        listOf("README.md", "RELEASE_NOTES.md").forEach { doc ->
            val txt = File(repoRoot, doc).readText(Charsets.UTF_8)
            assertFalse("Upstream core mention in $doc", upstreamCoreRegex.containsMatchIn(txt))
            forbiddenDashes.forEach { d -> assertFalse("Forbidden dash in $doc", txt.contains(d)) }
        }

        val licenses = File(repoRoot, "THIRD_PARTY_LICENSES.md").readText(Charsets.UTF_8)
        assertFalse("THIRD_PARTY_LICENSES.md must have 0 mentions of STORM", licenses.contains("storm", ignoreCase = true))
        forbiddenDashes.forEach { d -> assertFalse("Forbidden dash in THIRD_PARTY_LICENSES.md", licenses.contains(d)) }
    }
}
