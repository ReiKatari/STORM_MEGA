package com.stormmega.emulator.ui

import com.stormmega.emulator.data.RetroArchShaderPreset
import com.stormmega.emulator.data.ShaderRepository
import com.stormmega.emulator.sgw.SgwVersionMatcher
import com.stormmega.emulator.ui.common.BUILTIN_DISPLAY_FILTERS
import com.stormmega.emulator.ui.common.GalleryEntry
import com.stormmega.emulator.ui.common.deduplicateGalleryEntries
import com.stormmega.emulator.ui.common.resolveSelectedGalleryStableKey
import com.stormmega.emulator.ui.emulator.overlay.SPEED_DOUBLE_TAP_WINDOW_MS
import com.stormmega.emulator.ui.emulator.overlay.SPEED_HOLD_THRESHOLD_MS
import com.stormmega.emulator.ui.emulator.overlay.STORM_FF_SPEED_PRESETS
import com.stormmega.emulator.ui.emulator.overlay.STORM_RW_SPEED_PRESETS
import com.stormmega.emulator.ui.emulator.overlay.SpeedHotkeyGestureController
import com.stormmega.emulator.ui.sgw.SgwPlatformIcons
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.stormgames.mega.NativeCore
import java.io.File

class Rules25To27ParityTest {

    private fun resolveRepoRoot(): File {
        var cur: File? = File(".").canonicalFile
        while (cur != null) {
            if (File(cur, "app/src/main/res/values/strings.xml").isFile) return cur
            cur = cur.parentFile
        }
        error("Unable to locate STORM MEGA repo root")
    }

    @Test
    fun rule25All11IconsExistAndMapCorrectlyAcrossAndroidAndWindows() {
        val root = resolveRepoRoot()
        val requiredIcons = listOf(
            "ic_reg_all.png", "ic_reg_usa.png", "ic_reg_eur.png", "ic_reg_jpn.png",
            "ic_reg_ww.png", "ic_reg_bra.png", "ic_reg_kor.png",
            "ic_src_all.png", "ic_src_storm_team.png", "ic_src_installed.png",
            "ic_src_other_team.png", "ic_cat_translations.png",
        )
        requiredIcons.forEach { name ->
            assertTrue("Missing Android icon $name", File(root, "app/src/main/res/drawable-nodpi/$name").isFile)
        }
        assertTrue("Missing Windows icon.png", File(root, "windows/assets/icon.png").isFile)

        assertEquals("ic_reg_all", SgwPlatformIcons.iconNameForRegion(null))
        assertEquals("ic_reg_usa", SgwPlatformIcons.iconNameForRegion("US"))
        assertEquals("ic_reg_eur", SgwPlatformIcons.iconNameForRegion("EU"))
        assertEquals("ic_reg_jpn", SgwPlatformIcons.iconNameForRegion("JP"))
        assertEquals("ic_reg_ww", SgwPlatformIcons.iconNameForRegion("WW"))
        assertEquals("ic_reg_bra", SgwPlatformIcons.iconNameForRegion("BR"))
        assertEquals("ic_reg_kor", SgwPlatformIcons.iconNameForRegion("KR"))
        assertEquals("ic_reg_ww", SgwPlatformIcons.iconNameForRegion("UNKNOWN"))

        assertEquals("ic_src_all", SgwPlatformIcons.iconNameForSourceKey("all"))
        assertEquals("ic_src_storm_team", SgwPlatformIcons.iconNameForSourceKey("STORM TEAM"))
        assertEquals("ic_cat_translations", SgwPlatformIcons.iconNameForSourceKey("translations"))
        assertEquals("ic_src_installed", SgwPlatformIcons.iconNameForSourceKey("installed"))
        assertEquals("ic_src_other_team", SgwPlatformIcons.iconNameForSourceKey("Shedevr"))
        assertEquals("ic_src_other_team", SgwPlatformIcons.iconNameForSourceKey("Chief-NET"))

        assertEquals(listOf("BR", "KR"), SgwVersionMatcher.normalizeRegions(listOf("BRA", "KOR")))

        val androidFilters = File(root, "app/src/main/java/com/stormmega/emulator/ui/sgw/SgwHeaderAndFilters.kt").readText()
        assertFalse(androidFilters.contains("Icons.Filled.Public"))
        assertTrue(androidFilters.contains("iconResForRegion"))
        assertTrue(androidFilters.contains("iconResForSource"))

        val winAppJs = File(root, "windows/ui/app.js").readText(Charsets.UTF_8)
        assertTrue(winAppJs.contains("const ICON = {"))
        assertTrue(winAppJs.contains("sgwPlatform"))
        assertTrue(winAppJs.contains("sgwLang"))
        val winSgw = File(root, "windows/src/sgw.rs").readText(Charsets.UTF_8)
        assertTrue(winSgw.contains("https://stormgamesworld.ru"))
    }

    @Test
    fun rule26ShaderCatalogHasZeroDuplicatesAndStrictSingleSelection() {
        val root = resolveRepoRoot()
        val androidJson = File(root, "app/src/main/assets/shaders/shaders_catalog.json").readText()
        val winJson = File(root, "windows/assets/shaders/shaders_catalog.json").readText()
        assertEquals("Android and Windows shaders_catalog.json must match", androidJson, winJson)

        val arr = Json.parseToJsonElement(androidJson).jsonArray
        val ids = HashSet<String>()
        val relPaths = HashSet<String>()
        val effects = HashSet<String>()
        for (el in arr) {
            val obj = el.jsonObject
            val id = obj["id"]?.jsonPrimitive?.content ?: ""
            val fb = obj["slangpFallback"]?.jsonPrimitive?.content ?: ""
            val rel = fb.ifBlank { obj["presetPath"]?.jsonPrimitive?.content ?: "" }
            assertTrue("Duplicate shader id: $id", ids.add(id))
            assertTrue("Duplicate shader path: $rel", relPaths.add(rel.lowercase()))
            assertTrue("Duplicate canonical effect for $id ($rel)", effects.add(ShaderRepository.canonicalEffectKey(rel)))
        }
        listOf("dot_glsl", "ds_builtin_lcd", "storm_lcd3x_sharp", "ds_builtin_scanlines", "ds_builtin_hq4x", "ds_builtin_ai_upscale").forEach {
            assertFalse("Alias $it must be removed", ids.contains(it))
        }

        val presets = listOf(
            RetroArchShaderPreset("dot_matrix_slang", "Dot Matrix", "", "/shaders/handheld/dot.slangp"),
            RetroArchShaderPreset("dot_glsl", "Dot Matrix (dot.glsl)", "", "/shaders/dot.slangp"),
            RetroArchShaderPreset("ra_lcd3x", "LCD3x", "", "/shaders/handheld/lcd3x.slangp"),
            RetroArchShaderPreset("storm_lcd3x_sharp", "LCD3x Sharp", "", "/shaders/lcd3x-sharp.slangp"),
            RetroArchShaderPreset("ra_crt_lottes", "CRT Lottes", "", "/shaders/crt/crt-lottes.slangp"),
        )
        val deduped = ShaderRepository.deduplicatePresets(presets)
        assertEquals(listOf("dot_matrix_slang", "ra_lcd3x", "ra_crt_lottes"), deduped.map { it.id })

        val entries = deduplicateGalleryEntries(
            BUILTIN_DISPLAY_FILTERS.map { GalleryEntry.BuiltinFilter(it) } +
                deduped.map { GalleryEntry.SlangpPreset(it) },
        )
        val selectedSlangKey = resolveSelectedGalleryStableKey(
            entries = entries,
            stagedFilter = NativeCore.FILTER_CRT_SCANLINES,
            stagedSlangpPath = "/shaders/handheld/dot.slangp",
            stagedPresetId = "dot_matrix_slang",
        )
        assertEquals(1, entries.count { it.stableKey == selectedSlangKey })

        val selectedBuiltinKey = resolveSelectedGalleryStableKey(
            entries = entries,
            stagedFilter = NativeCore.FILTER_CRT_SCANLINES,
            stagedSlangpPath = "",
            stagedPresetId = null,
        )
        assertEquals(1, entries.count { it.stableKey == selectedBuiltinKey })
    }

    @Test
    fun rule27UnifiedSpeedGestureControllerHandlesTapHoldAndDoubleTap() {
        assertEquals(260L, SPEED_HOLD_THRESHOLD_MS)
        assertEquals(450L, SPEED_DOUBLE_TAP_WINDOW_MS)
        assertEquals(listOf(0.5f, 1.0f, 2.0f, 3.0f, 4.0f, 5.0f, 6.0f, 16.0f), STORM_FF_SPEED_PRESETS)
        assertEquals(listOf(0.5f, 1.0f, 1.5f, 2.0f, 3.0f, 4.0f), STORM_RW_SPEED_PRESETS)

        val ctrl = SpeedHotkeyGestureController()
        var active = false
        var radialOpens = 0
        var radialDragEnds = 0

        // 1. Short tap (< 260ms) toggles OFF -> ON
        ctrl.onPointerDown(0L, active, { active = it }, { radialOpens++ })
        ctrl.onPointerUp(100L, { active = it }, { radialDragEnds++ })
        assertTrue(active)
        assertEquals(0, radialOpens)

        // 2. Second tap after > 450ms toggles ON -> OFF (not double-tap)
        ctrl.onPointerDown(700L, active, { active = it }, { radialOpens++ })
        ctrl.onPointerUp(770L, { active = it }, { radialDragEnds++ })
        assertFalse(active)
        assertEquals(0, radialOpens)

        // 3. Hold (>= 260ms) activates momentarily and turns OFF on release without opening radial
        ctrl.onPointerDown(1300L, active, { active = it }, { radialOpens++ })
        assertTrue(ctrl.onHoldThresholdElapsed { active = it })
        assertTrue(active)
        assertEquals(0, radialOpens)
        ctrl.onPointerUp(1800L, { active = it }, { radialDragEnds++ })
        assertFalse(active)
        assertEquals(0, radialOpens)

        // 4. Fast Double-Tap (<= 280ms) when OFF restores OFF state and opens radial wheel
        ctrl.onPointerDown(2000L, active, { active = it }, { radialOpens++ })
        ctrl.onPointerUp(2080L, { active = it }, { radialDragEnds++ })
        assertTrue(active) // toggled on first tap
        val out1 = ctrl.onPointerDown(2240L, active, { active = it }, { radialOpens++ })
        assertEquals(SpeedHotkeyGestureController.DownOutcome.DOUBLE_TAP_RADIAL, out1)
        assertFalse("Pre-tap OFF state must be restored on double-tap", active)
        assertEquals(1, radialOpens)
        ctrl.onPointerUp(2350L, { active = it }, { radialDragEnds++ })
        assertEquals(1, radialDragEnds)

        // 5. Fast Double-Tap when pre-tap was ON restores ON state cleanly
        active = true
        ctrl.onPointerDown(3000L, active, { active = it }, { radialOpens++ })
        ctrl.onPointerUp(3060L, { active = it }, { radialDragEnds++ })
        assertFalse(active)
        val out2 = ctrl.onPointerDown(3200L, active, { active = it }, { radialOpens++ })
        assertEquals(SpeedHotkeyGestureController.DownOutcome.DOUBLE_TAP_RADIAL, out2)
        assertTrue("Pre-tap ON state must be restored on double-tap", active)
        assertEquals(2, radialOpens)
        ctrl.onPointerUp(3300L, { active = it }, { radialDragEnds++ })
        assertEquals(2, radialDragEnds)
    }
}
