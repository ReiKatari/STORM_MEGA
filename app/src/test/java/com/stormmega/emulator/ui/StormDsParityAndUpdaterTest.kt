package com.stormmega.emulator.ui

import com.stormmega.emulator.model.ConsoleSystem
import com.stormmega.emulator.model.MegaCoreConfig
import com.stormmega.emulator.model.OrientationControlsLayout
import com.stormmega.emulator.model.PhysicalAction
import com.stormmega.emulator.model.ScreenRectConfig
import com.stormmega.emulator.ui.emulator.overlay.ButtonThemeManager
import com.stormmega.emulator.ui.emulator.skin.MegaSkinId
import com.stormmega.emulator.ui.emulator.skin.SystemBezelStyle
import com.stormmega.emulator.ui.emulator.skin.computeGameViewportRect
import com.stormmega.emulator.update.StormUpdateMirrorClient
import com.stormmega.emulator.vulkandriver.DriverRepoCategory
import com.stormmega.emulator.vulkandriver.VulkanDriverRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.stormgames.mega.NativeCore
import java.io.File

/**
 * Verifies STORM MEGA 1.4.0 parity invariants across Vulkan driver repositories,
 * STORM GAMES WORLD mirror sanitization, 12 Android locale resources, 20 Sega platforms,
 * 120+ 3D skins, 20 Sega button themes, STORM CORE / COMPILER, and viewport geometry.
 */
class StormDsParityAndUpdaterTest {

    private val forbiddenDashes = listOf('\u2014', '\u2013', '\u2012', '\u2015')

    private fun resolveRepoRoot(): File {
        var cur: File? = File(".").canonicalFile
        while (cur != null) {
            if (File(cur, "app/src/main/res/values/strings.xml").isFile) {
                return cur
            }
            cur = cur.parentFile
        }
        error("Could not locate STORM MEGA repository root from ${File(".").canonicalPath}")
    }

    @Test
    fun vulkanRepositoriesMatchStormDs15Catalog() {
        val repos = VulkanDriverRepository.ALL_REPOSITORIES
        assertEquals(15, repos.size)
        val ids = repos.map { it.id }.toSet()
        listOf(
            "storm_driver", "kimchi", "balemuni", "mrpurple", "weabchan",
            "whitebelyash", "crueter_8elite", "amaral", "winnative", "ak_turnip",
            "stevenmx_ci", "the412banner", "vauzi_710", "stevenmx_tools", "malisx2",
        ).forEach { expectedId ->
            assertTrue("Missing repository $expectedId", expectedId in ids)
        }
        assertEquals(
            setOf(
                DriverRepoCategory.ALL,
                DriverRepoCategory.STORM,
                DriverRepoCategory.TURNIP,
                DriverRepoCategory.QUALCOMM_8XX,
                DriverRepoCategory.ADRENO_710,
            ),
            DriverRepoCategory.entries.toSet(),
        )
    }

    @Test
    fun stormUpdateMirrorSanitizesUrlsCorrectly() {
        assertEquals(
            "https://stormgamesworld.ru/uploads/programs/storm_mega/STORM_MEGA_1.4.0.apk",
            StormUpdateMirrorClient.sanitizeSgwUrl("/uploads/programs/storm_mega/STORM_MEGA_1.4.0.apk"),
        )
        assertEquals(
            "https://stormgamesworld.ru/uploads/programs/storm_mega/STORM_MEGA_1.4.0.apk",
            StormUpdateMirrorClient.sanitizeSgwUrl("https://0.0.0.0:4000/uploads/programs/storm_mega/STORM_MEGA_1.4.0.apk"),
        )
        assertEquals(
            "https://stormgamesworld.ru/api/programs/releases?repo=STORM_MEGA",
            StormUpdateMirrorClient.sanitizeSgwUrl("https://stormgamesworld.ru/api/programs/releases?repo=STORM_MEGA"),
        )
        assertEquals("", StormUpdateMirrorClient.sanitizeSgwUrl(""))
        assertEquals("", StormUpdateMirrorClient.sanitizeSgwUrl("null"))
    }

    @Test
    fun androidLocaleStringsContainCanonicalLabelsWithoutForbiddenDashes() {
        val repoRoot = resolveRepoRoot()
        val resRoot = File(repoRoot, "app/src/main/res")
        val valueDirs = resRoot.listFiles { f -> f.isDirectory && f.name.startsWith("values") }
            ?.sortedBy { it.name }
            ?: emptyList()
        assertEquals("Expected 12 Android locale values directories", 12, valueDirs.size)

        valueDirs.forEach { dir ->
            dir.listFiles { f -> f.isFile && f.name.startsWith("strings") && f.extension == "xml" }?.forEach { xmlFile ->
                val xml = xmlFile.readText(Charsets.UTF_8)
                forbiddenDashes.forEach { ch ->
                    assertFalse("Forbidden dash U+${ch.code.toString(16)} in ${dir.name}/${xmlFile.name}", xml.contains(ch))
                }
            }
        }

        val ruXml = File(resRoot, "values-b+ru/strings.xml").readText(Charsets.UTF_8)
        listOf(
            "Пресет качества FSR",
            "Режим 3D-глубины",
            "Центр драйверов Vulkan",
            "Система и BIOS",
            "Видео и графика",
            "Звуковые настройки",
            "Управление и геймпады",
            "Сохранения",
        ).forEach { expected ->
            assertTrue("Missing canonical Russian string '$expected' in values-b+ru", ruXml.contains(expected))
        }
    }

    @Test
    fun all20ConsolesSkinsButtonStylesAndNativeKeysPresent() {
        val systems = ConsoleSystem.entries
        assertEquals(20, systems.size)
        systems.forEach { sys ->
            val skins = MegaSkinId.forSystem(sys)
            assertTrue("Expected >= 10 skins for $sys", skins.size >= 10)
        }
        assertTrue(MegaSkinId.entries.size >= 120)
        assertTrue(ButtonThemeManager.STYLES.size >= 16)
        assertTrue(NativeCore.KEY_C != 0)
        assertTrue(NativeCore.KEY_COIN != 0)
        assertTrue(NativeCore.KEY_PICO_PEN != 0)
    }

    @Test
    fun stormDsUiComponentsAndModularMultiplayerDialogExist() {
        val repoRoot = resolveRepoRoot()
        val components = File(repoRoot, "app/src/main/java/com/stormmega/emulator/ui/common/WatermelonComponents.kt")
            .readText(Charsets.UTF_8)
        listOf(
            "fun StormDsSwitch(",
            "fun StormDsPreferenceCard(",
        ).forEach { sig ->
            assertTrue("Missing $sig in WatermelonComponents.kt", components.contains(sig))
        }

        val dialogs = File(repoRoot, "app/src/main/java/com/stormmega/emulator/ui/common/WatermelonDialogs.kt")
            .readText(Charsets.UTF_8)
        assertTrue(dialogs.contains("fun StormDsDialogScaffold("))
        assertTrue(dialogs.contains("fun StormDsCompactConfirmDialog("))

        val mpUi = File(repoRoot, "app/src/main/java/com/stormmega/emulator/ui/emulator/MultiplayerDialog.kt")
            .readText(Charsets.UTF_8)
        assertTrue("Missing fun MultiplayerHubOverlay( in MultiplayerDialog.kt", mpUi.contains("fun MultiplayerHubOverlay("))
        assertTrue("Missing fun MultiplayerPanelContent( in MultiplayerDialog.kt", mpUi.contains("fun MultiplayerPanelContent("))

        val pauseSrc = File(repoRoot, "app/src/main/java/com/stormmega/emulator/ui/emulator/PauseMenuOverlay.kt")
            .readText(Charsets.UTF_8)
        assertFalse(pauseSrc.contains("CoreEngineDialog"))
        assertTrue(pauseSrc.contains("StormDsCompactConfirmDialog("))
    }

    @Test
    fun stormMega140CoreDefaultsCompilerViewportAndOptimizationsPresent() {
        val repoRoot = resolveRepoRoot()

        val defaultCfg = MegaCoreConfig()
        assertEquals("Vulkan (1) must be the default graphics backend", 1, defaultCfg.graphicsBackend)
        assertTrue("STORM COMPILER must be enabled by default", defaultCfg.enableStormCompiler)
        assertEquals(NativeCore.COMPILER_AUTO, defaultCfg.stormCompilerMode)
        assertFalse("Android 3D console shell must be OFF by default", defaultCfg.consoleSkinEnabled)
        assertTrue("Auto-hide touch overlay on gamepad connect must be ON by default", defaultCfg.hideTouchOnGamepad)
        assertEquals(15, defaultCfg.turboRateHz)
        assertEquals("STORM CORE", NativeCore.CORE_BRAND_NAME)

        val phys = PhysicalAction.entries
        assertTrue(phys.contains(PhysicalAction.TURBO_A))
        assertTrue(phys.contains(PhysicalAction.TURBO_B))
        assertTrue(phys.contains(PhysicalAction.TURBO_C))
        assertTrue(phys.contains(PhysicalAction.TURBO_X))

        val gradle = File(repoRoot, "app/build.gradle.kts").readText(Charsets.UTF_8)
        assertTrue(gradle.contains("versionCode = 161"))
        assertTrue(gradle.contains("versionName = \"1.4.21\""))

        val coreHeader = File(repoRoot, "core/include/storm_mega_core.h").readText(Charsets.UTF_8)
        assertTrue(coreHeader.contains("#define STORM_MEGA_VERSION_STRING \"1.4.21\""))

        val cargoToml = File(repoRoot, "windows/Cargo.toml").readText(Charsets.UTF_8)
        assertTrue(cargoToml.contains("version = \"1.4.21\""))
        assertTrue(coreHeader.contains("STORM_CORE_BRAND_NAME"))

        val syncKt = File(repoRoot, "app/src/main/java/com/stormmega/emulator/ui/emulator/EmulatorCoreConfigSync.kt").readText(Charsets.UTF_8)
        assertTrue(syncKt.contains("NativeCore.nativeSetCompilerConfig"))
        assertTrue(syncKt.contains("resolvePlayableSlangpPath"))

        val ctrlKt = File(repoRoot, "app/src/main/java/com/stormmega/emulator/ui/emulator/EmulatorController.kt").readText(Charsets.UTF_8)
        assertTrue(ctrlKt.contains("nativeSetRewindActive"))
        assertTrue(ctrlKt.contains("nativeFlushRewindAudio"))

        val inputKt = File(repoRoot, "app/src/main/java/com/stormmega/emulator/ui/emulator/EmulatorInputBridge.kt").readText(Charsets.UTF_8)
        assertTrue(inputKt.contains("GamepadAxisBinding.isAxis("))

        val landscapeVp = computeGameViewportRect(
            containerW = 2400,
            containerH = 1080,
            system = ConsoleSystem.MEGA_DRIVE,
            skinId = MegaSkinId.NONE,
            aspectMode = 0,
            nativeW = 320,
            nativeH = 224,
            customScreen = ScreenRectConfig(screenPreset = 0),
        )
        assertTrue("Landscape viewport without 3D skin should leave room for overlays", landscapeVp.height <= 1080f)
        assertTrue("Landscape viewport must leave spacious side wings", landscapeVp.left >= 400f)

        val portraitVp = computeGameViewportRect(
            containerW = 1080,
            containerH = 2400,
            system = ConsoleSystem.MEGA_DRIVE,
            skinId = MegaSkinId.NONE,
            aspectMode = 0,
            nativeW = 320,
            nativeH = 224,
            customScreen = ScreenRectConfig(screenPreset = 0),
        )
        assertTrue("Portrait default viewport must sit in upper area clear of controls", portraitVp.top < 2400f * 0.25f && portraitVp.bottom < 2400f * 0.65f)

        assertTrue(SystemBezelStyle.entries.size >= 8)

        val landscape = OrientationControlsLayout.defaultLandscape()
        assertTrue(landscape.turboBPos.yFraction < landscape.btnBPos.yFraction)
        val portrait = OrientationControlsLayout.defaultPortrait()
        assertTrue(portrait.turboBPos.yFraction < portrait.btnBPos.yFraction)

        listOf("dot.glsl", "dot.slang", "dot.slangp", "lcd-grid-v2.slangp", "zfast-lcd.slangp", "crt-geom.slangp", "crt-lottes.slangp", "pixellate.slangp", "sabr-v3.slangp").forEach { f ->
            assertTrue("Android shader asset missing: $f", File(repoRoot, "app/src/main/assets/shaders/$f").isFile)
        }

        val coreBiosKt = File(repoRoot, "app/src/main/java/com/stormmega/emulator/ui/settings/SettingsCoreBiosSection.kt").readText(Charsets.UTF_8)
        val settingsDialogsKt = File(repoRoot, "app/src/main/java/com/stormmega/emulator/ui/settings/SettingsDialogs.kt").readText(Charsets.UTF_8)
        assertFalse(coreBiosKt.contains("PREFERRED_CORE"))
        assertFalse(settingsDialogsKt.contains("PREFERRED_CORE"))
        assertFalse(settingsDialogsKt.contains("Genesis Plus GX"))
        assertFalse(settingsDialogsKt.contains("PicoDrive"))

        val overlayDialogKt = File(repoRoot, "app/src/main/java/com/stormmega/emulator/ui/emulator/overlay/OverlayPickerDialog.kt").readText(Charsets.UTF_8)
        val bezelDialogKt = File(repoRoot, "app/src/main/java/com/stormmega/emulator/ui/emulator/skin/BezelPickerDialog.kt").readText(Charsets.UTF_8)
        val unifiedDialogKt = File(repoRoot, "app/src/main/java/com/stormmega/emulator/ui/emulator/skin/UnifiedSkinBezelDialog.kt").readText(Charsets.UTF_8)
        assertTrue(overlayDialogKt.contains("fullScreen = true"))
        assertTrue(bezelDialogKt.contains("UnifiedSkinBezelDialog(") || bezelDialogKt.contains("fullScreen = true") || unifiedDialogKt.contains("fullScreen = true"))
    }
}
