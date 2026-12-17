package com.stormmega.emulator.ui.emulator.overlay

import androidx.compose.ui.geometry.Rect
import com.stormmega.emulator.model.CustomControlPos
import com.stormmega.emulator.model.OrientationControlsLayout
import com.stormmega.emulator.model.SystemOverlayProfile
import kotlin.math.abs
import kotlin.math.round

/**
 * Clean Sega-native Layout Editor elements (MEGA-077: zero GBA POWER/SHAKE relics!).
 * Active elements for each of the 20 Sega platforms are derived from MegaControllerSpec.
 */
enum class EditorElement(val shortLabel: String) {
    DPAD("D-PAD"),
    BTN_A("A"),
    BTN_B("B"),
    BTN_C("C"),
    BTN_X("X"),
    BTN_Y("Y"),
    BTN_Z("Z"),
    MODE("MODE"),
    START("START"),
    COIN("COIN"),
    PAGE_PREV("PAGE-"),
    PAGE_NEXT("PAGE+"),
    KBD_TOGGLE("KEYB"),
    TURBO_A("TA"),
    TURBO_B("TB"),
    RIGHT_STICK("R-STICK"),
    MENU("MENU"),
    REWIND("RW"),
    FAST_FORWARD("FF"),
    QUICK_SAVE("QS"),
    QUICK_LOAD("QL"),
    SCREENSHOT("SHOT"),
}

enum class GridSnapMode(val stepFraction: Float, val label: String) {
    OFF(0f, "Off"),
    PCT_2(0.02f, "2%"),
    PCT_4(0.04f, "4%"),
    PCT_5(0.05f, "5%"),
    PCT_8(0.08f, "8%");

    fun next(): GridSnapMode = entries[(ordinal + 1) % entries.size]
}

enum class SnapGuideKind {
    CENTER_SYMMETRY,
    WING_CENTER,
    EDGE_MAGNET,
    SIBLING_ALIGN,
    MIRROR_SYMMETRY,
}

data class ActiveSnapGuide(
    val isVertical: Boolean,
    val fraction: Float,
    val kind: SnapGuideKind,
)

data class SnapResult(
    val xFraction: Float,
    val yFraction: Float,
    val guides: List<ActiveSnapGuide>,
)

object LayoutEditorSnapEngine {

    fun activeElementsFor(spec: MegaControllerSpec, profile: SystemOverlayProfile): List<EditorElement> = buildList {
        if (profile.showDpad) add(EditorElement.DPAD)
        if (profile.showABButtons) {
            add(EditorElement.BTN_A)
            add(EditorElement.BTN_B)
            if (spec.hasCButton) add(EditorElement.BTN_C)
            if (spec.hasXyzButtons) {
                add(EditorElement.BTN_X)
                add(EditorElement.BTN_Y)
                add(EditorElement.BTN_Z)
            }
        }
        if (profile.showStartSelect) {
            if (spec.isArcade) {
                add(EditorElement.COIN)
                add(EditorElement.START)
                if (spec.hasSelectGameButton) add(EditorElement.MODE)
            } else if (spec.isPicoOrBeena) {
                add(EditorElement.PAGE_PREV)
                add(EditorElement.PAGE_NEXT)
                add(EditorElement.KBD_TOGGLE)
            } else {
                if (spec.hasModeButton) add(EditorElement.MODE)
                if (spec.hasPauseButton || spec.hasBlueStartButton || spec.hasCButton) add(EditorElement.START)
                if (spec.hasKeyboard) add(EditorElement.KBD_TOGGLE)
            }
        }
        if (profile.showTurboButtons) {
            add(EditorElement.TURBO_A)
            add(EditorElement.TURBO_B)
        }
        if (profile.showRightStick) add(EditorElement.RIGHT_STICK)
        if (profile.showQuickStrip) {
            if (profile.showMenuBtn) add(EditorElement.MENU)
            if (profile.showRewindBtn) add(EditorElement.REWIND)
            if (profile.showFastForwardBtn) add(EditorElement.FAST_FORWARD)
            if (profile.showQuickSaveBtn) add(EditorElement.QUICK_SAVE)
            if (profile.showQuickLoadBtn) add(EditorElement.QUICK_LOAD)
            if (profile.showScreenshotBtn) add(EditorElement.SCREENSHOT)
        }
    }

    fun labelForElement(elem: EditorElement, spec: MegaControllerSpec): String = when (elem) {
        EditorElement.DPAD -> when (spec.leftStyle) {
            SegaLeftControlStyle.ARCADE_BALL_LEVER -> "STICK"
            SegaLeftControlStyle.PICO_COLOR_ARROWS -> "ARROWS"
            else -> "D-PAD"
        }
        EditorElement.BTN_A -> spec.faceButtons.getOrNull(0)?.label ?: "A"
        EditorElement.BTN_B -> spec.faceButtons.getOrNull(1)?.label ?: "B"
        EditorElement.START -> when {
            spec.isArcade -> "1P"
            spec.hasPauseButton -> "PAUSE"
            else -> "START"
        }
        EditorElement.MODE -> if (spec.hasSelectGameButton) "GAME" else "MODE"
        EditorElement.KBD_TOGGLE -> if (spec.isPicoOrBeena) "PAD/TV" else "KEYB"
        else -> elem.shortLabel
    }

    fun getPosition(lay: OrientationControlsLayout, elem: EditorElement): CustomControlPos = when (elem) {
        EditorElement.DPAD -> lay.dpadPos
        EditorElement.BTN_A -> lay.btnAPos
        EditorElement.BTN_B -> lay.btnBPos
        EditorElement.BTN_C -> lay.btnCPos
        EditorElement.BTN_X -> lay.btnXPos
        EditorElement.BTN_Y -> lay.btnYPos
        EditorElement.BTN_Z -> lay.btnZPos
        EditorElement.MODE -> lay.selectPos
        EditorElement.START -> lay.startPos
        EditorElement.COIN -> lay.coinPos
        EditorElement.PAGE_PREV -> lay.pagePrevPos
        EditorElement.PAGE_NEXT -> lay.pageNextPos
        EditorElement.KBD_TOGGLE -> lay.kbdTogglePos
        EditorElement.TURBO_A -> lay.turboAPos
        EditorElement.TURBO_B -> lay.turboBPos
        EditorElement.RIGHT_STICK -> lay.rightStickPos
        EditorElement.MENU -> lay.menuBtnPos
        EditorElement.REWIND -> lay.rewindBtnPos
        EditorElement.FAST_FORWARD -> lay.fastForwardBtnPos
        EditorElement.QUICK_SAVE -> lay.quickSaveBtnPos
        EditorElement.QUICK_LOAD -> lay.quickLoadBtnPos
        EditorElement.SCREENSHOT -> lay.screenshotBtnPos
    }

    fun withPosition(lay: OrientationControlsLayout, elem: EditorElement, pos: CustomControlPos): OrientationControlsLayout {
        val clamped = pos.copy(
            xFraction = pos.xFraction.coerceIn(0.03f, 0.97f),
            yFraction = pos.yFraction.coerceIn(0.03f, 0.97f),
            scale = pos.scale.coerceIn(0.60f, 1.60f),
        )
        return when (elem) {
            EditorElement.DPAD -> lay.copy(dpadPos = clamped)
            EditorElement.BTN_A -> lay.copy(btnAPos = clamped)
            EditorElement.BTN_B -> lay.copy(btnBPos = clamped)
            EditorElement.BTN_C -> lay.copy(btnCPos = clamped)
            EditorElement.BTN_X -> lay.copy(btnXPos = clamped)
            EditorElement.BTN_Y -> lay.copy(btnYPos = clamped)
            EditorElement.BTN_Z -> lay.copy(btnZPos = clamped)
            EditorElement.MODE -> lay.copy(selectPos = clamped)
            EditorElement.START -> lay.copy(startPos = clamped)
            EditorElement.COIN -> lay.copy(coinPos = clamped)
            EditorElement.PAGE_PREV -> lay.copy(pagePrevPos = clamped)
            EditorElement.PAGE_NEXT -> lay.copy(pageNextPos = clamped)
            EditorElement.KBD_TOGGLE -> lay.copy(kbdTogglePos = clamped)
            EditorElement.TURBO_A -> lay.copy(turboAPos = clamped)
            EditorElement.TURBO_B -> lay.copy(turboBPos = clamped)
            EditorElement.RIGHT_STICK -> lay.copy(rightStickPos = clamped)
            EditorElement.MENU -> lay.copy(menuBtnPos = clamped)
            EditorElement.REWIND -> lay.copy(rewindBtnPos = clamped)
            EditorElement.FAST_FORWARD -> lay.copy(fastForwardBtnPos = clamped)
            EditorElement.QUICK_SAVE -> lay.copy(quickSaveBtnPos = clamped)
            EditorElement.QUICK_LOAD -> lay.copy(quickLoadBtnPos = clamped)
            EditorElement.SCREENSHOT -> lay.copy(screenshotBtnPos = clamped)
        }
    }

    fun mirrorPartner(elem: EditorElement): EditorElement? = when (elem) {
        EditorElement.MODE -> EditorElement.START
        EditorElement.START -> EditorElement.MODE
        EditorElement.COIN -> EditorElement.START
        EditorElement.PAGE_PREV -> EditorElement.PAGE_NEXT
        EditorElement.PAGE_NEXT -> EditorElement.PAGE_PREV
        EditorElement.TURBO_A -> EditorElement.TURBO_B
        EditorElement.TURBO_B -> EditorElement.TURBO_A
        EditorElement.REWIND -> EditorElement.FAST_FORWARD
        EditorElement.FAST_FORWARD -> EditorElement.REWIND
        EditorElement.QUICK_SAVE -> EditorElement.QUICK_LOAD
        EditorElement.QUICK_LOAD -> EditorElement.QUICK_SAVE
        EditorElement.MENU -> EditorElement.SCREENSHOT
        EditorElement.SCREENSHOT -> EditorElement.MENU
        else -> null
    }

    fun applyMirrorSymmetry(
        lay: OrientationControlsLayout,
        elem: EditorElement,
        newPos: CustomControlPos,
    ): OrientationControlsLayout {
        val partner = mirrorPartner(elem) ?: return lay
        val mirrored = CustomControlPos(
            xFraction = (1f - newPos.xFraction).coerceIn(0.03f, 0.97f),
            yFraction = newPos.yFraction.coerceIn(0.03f, 0.97f),
            scale = newPos.scale.coerceIn(0.60f, 1.60f),
        )
        return withPosition(lay, partner, mirrored)
    }

    fun snapToGrid(value: Float, gridMode: GridSnapMode): Float {
        if (gridMode == GridSnapMode.OFF || gridMode.stepFraction <= 0f) return value
        return (round(value / gridMode.stepFraction) * gridMode.stepFraction).coerceIn(0.03f, 0.97f)
    }

    fun computeMagneticSnap(
        elem: EditorElement,
        rawX: Float,
        rawY: Float,
        lay: OrientationControlsLayout,
        activeElements: List<EditorElement>,
        gameRectFrac: Rect,
        gridMode: GridSnapMode,
        densityPx: Float,
        safeW: Float,
        safeH: Float,
    ): SnapResult {
        val threshX = ((8f * densityPx) / safeW.coerceAtLeast(100f)).coerceIn(0.008f, 0.045f)
        val threshY = ((8f * densityPx) / safeH.coerceAtLeast(100f)).coerceIn(0.008f, 0.045f)

        var bestX = rawX.coerceIn(0.03f, 0.97f)
        var bestXDist = threshX
        var guideX: ActiveSnapGuide? = null

        var bestY = rawY.coerceIn(0.03f, 0.97f)
        var bestYDist = threshY
        var guideY: ActiveSnapGuide? = null

        fun testX(target: Float, kind: SnapGuideKind) {
            val d = abs(rawX - target)
            if (d < bestXDist) {
                bestXDist = d
                bestX = target
                guideX = ActiveSnapGuide(isVertical = true, fraction = target, kind = kind)
            }
        }

        fun testY(target: Float, kind: SnapGuideKind) {
            val d = abs(rawY - target)
            if (d < bestYDist) {
                bestYDist = d
                bestY = target
                guideY = ActiveSnapGuide(isVertical = false, fraction = target, kind = kind)
            }
        }

        // Center symmetry & wing centers
        testX(0.50f, SnapGuideKind.CENTER_SYMMETRY)
        testY(0.50f, SnapGuideKind.CENTER_SYMMETRY)
        if (gameRectFrac.left > 0.08f) testX(gameRectFrac.left * 0.5f, SnapGuideKind.WING_CENTER)
        if (gameRectFrac.right < 0.92f) testX((gameRectFrac.right + 1f) * 0.5f, SnapGuideKind.WING_CENTER)

        // Viewport edge magnets
        testX(gameRectFrac.left, SnapGuideKind.EDGE_MAGNET)
        testX(gameRectFrac.right, SnapGuideKind.EDGE_MAGNET)
        testY(gameRectFrac.top, SnapGuideKind.EDGE_MAGNET)
        testY(gameRectFrac.bottom, SnapGuideKind.EDGE_MAGNET)

        // Sibling alignment & mirror symmetry
        activeElements.forEach { sib ->
            if (sib == elem) return@forEach
            val sp = getPosition(lay, sib)
            testX(sp.xFraction, SnapGuideKind.SIBLING_ALIGN)
            testY(sp.yFraction, SnapGuideKind.SIBLING_ALIGN)
            testX(1f - sp.xFraction, SnapGuideKind.MIRROR_SYMMETRY)
        }

        if (guideX == null) bestX = snapToGrid(bestX, gridMode)
        if (guideY == null) bestY = snapToGrid(bestY, gridMode)

        val guides = listOfNotNull(guideX, guideY)
        return SnapResult(bestX, bestY, guides)
    }

    fun hideElement(profile: SystemOverlayProfile, elem: EditorElement): SystemOverlayProfile = when (elem) {
        EditorElement.DPAD -> profile.copy(showDpad = false)
        EditorElement.BTN_A, EditorElement.BTN_B, EditorElement.BTN_C,
        EditorElement.BTN_X, EditorElement.BTN_Y, EditorElement.BTN_Z -> profile.copy(showABButtons = false)
        EditorElement.MODE, EditorElement.START, EditorElement.COIN -> profile.copy(showStartSelect = false)
        EditorElement.TURBO_A, EditorElement.TURBO_B -> profile.copy(showTurboButtons = false)
        EditorElement.RIGHT_STICK -> profile.copy(showRightStick = false)
        EditorElement.MENU -> profile.copy(showMenuBtn = false)
        EditorElement.REWIND -> profile.copy(showRewindBtn = false)
        EditorElement.FAST_FORWARD -> profile.copy(showFastForwardBtn = false)
        EditorElement.QUICK_SAVE -> profile.copy(showQuickSaveBtn = false)
        EditorElement.QUICK_LOAD -> profile.copy(showQuickLoadBtn = false)
        EditorElement.SCREENSHOT -> profile.copy(showScreenshotBtn = false)
        else -> profile
    }
}
