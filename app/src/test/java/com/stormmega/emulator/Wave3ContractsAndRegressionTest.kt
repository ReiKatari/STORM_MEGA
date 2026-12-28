package com.stormmega.emulator

import com.stormmega.emulator.data.MegaConfigDefaults
import com.stormmega.emulator.model.MegaCoreConfig
import com.stormmega.emulator.ui.emulator.overlay.STORM_FF_SPEED_PRESETS
import com.stormmega.emulator.ui.emulator.overlay.formatFastForwardSpeedLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Wave3ContractsAndRegressionTest {

    private fun resolveRepoRoot(): File {
        var dir = File(System.getProperty("user.dir") ?: ".").canonicalFile
        repeat(6) {
            if (File(dir, "app/build.gradle.kts").isFile && File(dir, "core/CMakeLists.txt").isFile) {
                return dir
            }
            dir = dir.parentFile ?: return@repeat
        }
        return File("""F:\STORM MEGA""")
    }

    @Test
    fun allEightFastForwardSpeedsExposedAndSanitized() {
        assertEquals(listOf(0.5f, 1.0f, 2.0f, 3.0f, 4.0f, 5.0f, 6.0f, 16.0f), STORM_FF_SPEED_PRESETS)
        assertEquals("0.5x", formatFastForwardSpeedLabel(0.5f, "MAX"))
        assertEquals("MAX", formatFastForwardSpeedLabel(16.0f, "MAX"))
        assertEquals(
            0.5f,
            MegaConfigDefaults.sanitizeCoreConfig(MegaCoreConfig(fastForwardMultiplier = 0.5f)).fastForwardMultiplier,
            0.01f,
        )
        assertEquals(
            16.0f,
            MegaConfigDefaults.sanitizeCoreConfig(MegaCoreConfig(fastForwardMultiplier = 16.0f)).fastForwardMultiplier,
            0.01f,
        )
    }

    @Test
    fun audioDspOboeAndJniSafetyContractsHold() {
        val root = resolveRepoRoot()
        val dsp = File(root, "core/src/storm_audio_dsp.cpp").readText(Charsets.UTF_8)
        assertTrue(dsp.contains("0.97f"))
        assertFalse(dsp.contains("mult > 4.0f"))
        val oboe = File(root, "core/jni/storm_oboe_audio.cpp").readText(Charsets.UTF_8)
        assertTrue(oboe.contains("android_audio_poll_xrun_recovery"))
        val coreCpp = File(root, "core/jni/storm_mega_jni.cpp").readText(Charsets.UTF_8)
        assertTrue(coreCpp.contains("android_audio_poll_xrun_recovery"))
        val jni = File(root, "core/jni/storm_mega_jni.cpp").readText(Charsets.UTF_8)
        assertTrue(jni.contains("ExceptionCheck"))
    }

    @Test
    fun megaAntiHangRumbleDockAndBezelContractsHold() {
        val root = resolveRepoRoot()
        val ctrl = File(root, "app/src/main/java/com/stormmega/emulator/ui/emulator/EmulatorController.kt").readText(Charsets.UTF_8)
        assertTrue(ctrl.contains("StormMegaTeardown"))
        val host = File(root, "app/src/main/java/com/stormmega/emulator/ui/emulator/EmulatorSurfaceHost.kt").readText(Charsets.UTF_8)
        assertFalse("UI surface host must not block on CountDownLatch", host.contains("CountDownLatch"))
        val glesPrev = File(root, "app/src/main/java/com/stormmega/emulator/ui/common/OffscreenGlesPreviewEngine.kt").readText(Charsets.UTF_8)
        assertFalse(glesPrev.contains("runBlocking"))
        val editor = File(root, "app/src/main/java/com/stormmega/emulator/ui/emulator/overlay/LayoutEditorActivity.kt").readText(Charsets.UTF_8)
        assertTrue(editor.contains("onResume"))
        assertTrue(editor.contains("applyImmersiveFullscreen"))
        val overlay = File(root, "app/src/main/java/com/stormmega/emulator/ui/emulator/overlay/VirtualGamepadOverlay.kt").readText(Charsets.UTF_8)
        assertTrue(overlay.contains("rumbleEnabled"))
        val bezel = File(root, "app/src/main/assets/bezels/bezel_manifest.json").readText(Charsets.UTF_8)
        assertTrue(bezel.contains("10:9") || bezel.contains("1.111") || bezel.contains("game_gear__hardware_art"))
    }
}
