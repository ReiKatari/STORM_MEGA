package com.stormmega.emulator.ui

import androidx.compose.ui.unit.dp
import com.stormmega.emulator.ui.common.StormBackButtonBottomPadding
import com.stormmega.emulator.ui.common.StormBackButtonIconSize
import com.stormmega.emulator.ui.common.StormBackButtonLandscapeBottomPadding
import com.stormmega.emulator.ui.common.StormBackButtonLandscapeIconSize
import com.stormmega.emulator.ui.common.StormBackButtonLandscapeSize
import com.stormmega.emulator.ui.common.StormBackButtonLandscapeTopPadding
import com.stormmega.emulator.ui.common.StormBackButtonSize
import com.stormmega.emulator.ui.common.StormBackButtonTopPadding
import com.stormmega.emulator.ui.common.StormModalBackBarLandscapeReservedHeight
import com.stormmega.emulator.ui.common.StormModalBackBarReservedHeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Automated guardrails verifying 100% STORM DS parity for immersive fullscreen windows,
 * popup/dialog system bar suppression, fixed bottom-center Back button alignment,
 * and zero forbidden typography dashes across UI sources.
 */
class ImmersiveUiAndBackBarInvariantTest {

    private fun resolveJavaSourceRoot(): File {
        val candidates = listOf(
            File("src/main/java/com/stormmega/emulator"),
            File("app/src/main/java/com/stormmega/emulator"),
        )
        return candidates.firstOrNull { it.isDirectory }
            ?: error("Could not locate com/stormmega/emulator from ${File(".").absolutePath}")
    }

    private fun collectKotlinFiles(): List<File> {
        val root = resolveJavaSourceRoot()
        return root.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .sortedBy { it.invariantSeparatorsPath }
            .toList()
    }

    @Test
    fun canonicalBackButtonMetricsMatchStormDs() {
        assertEquals(42.dp, StormBackButtonSize)
        assertEquals(38.dp, StormBackButtonLandscapeSize)
        assertEquals(20.dp, StormBackButtonIconSize)
        assertEquals(19.dp, StormBackButtonLandscapeIconSize)
        assertEquals(5.dp, StormBackButtonTopPadding)
        assertEquals(4.dp, StormBackButtonLandscapeTopPadding)
        assertEquals(6.dp, StormBackButtonBottomPadding)
        assertEquals(4.dp, StormBackButtonLandscapeBottomPadding)
        assertEquals(56.dp, StormModalBackBarReservedHeight)
        assertEquals(48.dp, StormModalBackBarLandscapeReservedHeight)
    }

    @Test
    fun noRawAlertDialogsOrDisabledModalBackButtonsRemain() {
        val rawAlertPattern = Regex("""\bAlertDialog\s*\(""")
        val files = collectKotlinFiles()
        assertTrue("Expected Kotlin source files under emulator root", files.isNotEmpty())

        files.forEach { file ->
            val content = file.readText(Charsets.UTF_8)
            assertFalse(
                "Raw AlertDialog found in ${file.name}; use StormModalDialog instead",
                rawAlertPattern.containsMatchIn(content),
            )
            assertFalse(
                "showBottomBackButton = false found in ${file.name}",
                content.contains("showBottomBackButton = false"),
            )
        }
    }

    @Test
    fun everyRawDialogAndDropdownMenuAppliesImmersiveEffect() {
        val rawDialogCall = Regex("""(?<!Modal)\bDialog\s*\(""")
        val dropdownMenuCall = Regex("""\bDropdownMenu\s*\(""")
        val files = collectKotlinFiles()

        files.forEach { file ->
            val content = file.readText(Charsets.UTF_8)
            if (rawDialogCall.containsMatchIn(content)) {
                assertTrue(
                    "Raw Dialog in ${file.name} must invoke StormDialogImmersiveEffect()",
                    content.contains("StormDialogImmersiveEffect()"),
                )
            }
            if (dropdownMenuCall.containsMatchIn(content)) {
                assertTrue(
                    "DropdownMenu in ${file.name} must invoke StormPopupImmersiveEffect()",
                    content.contains("StormPopupImmersiveEffect()"),
                )
            }
        }
    }

    @Test
    fun everyActivityEnforcesImmersiveFullscreenAndNoForbiddenDashesExistInUi() {
        val forbiddenDashes = listOf('\u2014', '\u2013', '\u2012', '\u2015')
        val activityDecl = Regex("""class\s+\w+Activity\b""")
        val files = collectKotlinFiles()

        files.forEach { file ->
            val content = file.readText(Charsets.UTF_8)
            if (activityDecl.containsMatchIn(content)) {
                assertTrue(
                    "Activity in ${file.name} must call AppThemeManager.applyImmersiveFullscreen",
                    content.contains("AppThemeManager.applyImmersiveFullscreen"),
                )
            }
            if (file.invariantSeparatorsPath.contains("/ui/") ||
                file.invariantSeparatorsPath.contains("/update/") ||
                file.invariantSeparatorsPath.contains("/vulkandriver/")
            ) {
                forbiddenDashes.forEach { dash ->
                    assertFalse(
                        "Forbidden dash U+${dash.code.toString(16).uppercase()} found in ${file.name}",
                        content.indexOf(dash) >= 0,
                    )
                }
            }
        }
    }
}
