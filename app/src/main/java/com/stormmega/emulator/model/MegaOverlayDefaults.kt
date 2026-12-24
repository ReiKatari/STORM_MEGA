package com.stormmega.emulator.model

import androidx.annotation.StringRes
import com.stormmega.emulator.R
import kotlinx.serialization.Serializable
import ru.stormgames.mega.NativeCore

enum class OverlayLayoutPreset(val key: String) {
    CLASSIC_HANDHELD("classic_handheld"),
    WIDE_GRIP("wide_grip"),
    COMPACT_MINIMAL("compact_minimal"),
    FLOATING_GLASS("floating_glass"),
    CUSTOM("custom");

    companion object {
        fun fromKey(key: String?): OverlayLayoutPreset =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: CLASSIC_HANDHELD
    }
}

enum class RightStickMapping(val key: String, @StringRes val labelRes: Int) {
    DPAD("dpad", R.string.rstick_map_dpad),
    AB_LR("ab_lr", R.string.rstick_map_ab_lr),
    TURBO_AB("turbo_ab", R.string.rstick_map_turbo),
    HOTKEYS("hotkeys", R.string.rstick_map_hotkeys);

    companion object {
        fun fromKey(key: String?): RightStickMapping =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: AB_LR
    }
}

@Serializable
data class CustomControlPos(
    val xFraction: Float,
    val yFraction: Float,
    val scale: Float = 1.0f,
)

@Serializable
data class OrientationControlsLayout(
    val dpadPos: CustomControlPos,
    val abPos: CustomControlPos,
    val btnAPos: CustomControlPos,
    val btnBPos: CustomControlPos,
    val selectPos: CustomControlPos,
    val startPos: CustomControlPos,
    val lPos: CustomControlPos,
    val rPos: CustomControlPos,
    val menuBtnPos: CustomControlPos,
    val rewindBtnPos: CustomControlPos,
    val fastForwardBtnPos: CustomControlPos,
    val quickSaveBtnPos: CustomControlPos,
    val quickLoadBtnPos: CustomControlPos,
    val screenshotBtnPos: CustomControlPos = CustomControlPos(0.91f, 0.048f, 1.0f),
    val btnCPos: CustomControlPos = CustomControlPos(0.90f, 0.72f, 1.0f),
    val btnXPos: CustomControlPos = CustomControlPos(0.71f, 0.65f, 1.0f),
    val btnYPos: CustomControlPos = CustomControlPos(0.81f, 0.61f, 1.0f),
    val btnZPos: CustomControlPos = CustomControlPos(0.91f, 0.58f, 1.0f),
    val powerPos: CustomControlPos = CustomControlPos(0.28f, 0.92f, 1.0f),
    val shakePos: CustomControlPos = CustomControlPos(0.72f, 0.92f, 1.0f),
    val coinPos: CustomControlPos = CustomControlPos(0.28f, 0.92f, 1.0f),
    val pagePrevPos: CustomControlPos = CustomControlPos(0.14f, 0.57f, 1.0f),
    val pageNextPos: CustomControlPos = CustomControlPos(0.86f, 0.57f, 1.0f),
    val kbdTogglePos: CustomControlPos = CustomControlPos(0.50f, 0.92f, 1.0f),
    val translateBtnPos: CustomControlPos = CustomControlPos(0.92f, 0.14f, 1.0f),
    val turboAPos: CustomControlPos = CustomControlPos(0.71f, 0.52f, 1.0f),
    val turboBPos: CustomControlPos = CustomControlPos(0.84f, 0.52f, 1.0f),
    val rightStickPos: CustomControlPos = CustomControlPos(0.58f, 0.84f, 1.0f),
) {
    companion object {
        fun defaultPortrait(system: ConsoleSystem = ConsoleSystem.MEGA_DRIVE): OrientationControlsLayout {
            val qy = 0.048f
            return when (system) {
                ConsoleSystem.PICO, ConsoleSystem.BEENA -> OrientationControlsLayout(
                    dpadPos = CustomControlPos(0.185f, 0.765f, 1.0f),
                    abPos = CustomControlPos(0.815f, 0.785f, 1.0f),
                    btnAPos = CustomControlPos(0.730f, 0.805f, 1.0f),
                    btnBPos = CustomControlPos(0.895f, 0.745f, 1.0f),
                    selectPos = CustomControlPos(0.320f, 0.925f, 1.0f),
                    startPos = CustomControlPos(0.680f, 0.925f, 1.0f),
                    lPos = CustomControlPos(0.160f, 0.575f, 1.0f),
                    rPos = CustomControlPos(0.840f, 0.575f, 1.0f),
                    rewindBtnPos = CustomControlPos(0.090f, qy, 1.0f),
                    fastForwardBtnPos = CustomControlPos(0.254f, qy, 1.0f),
                    menuBtnPos = CustomControlPos(0.418f, qy, 1.0f),
                    quickSaveBtnPos = CustomControlPos(0.582f, qy, 1.0f),
                    quickLoadBtnPos = CustomControlPos(0.746f, qy, 1.0f),
                    screenshotBtnPos = CustomControlPos(0.910f, qy, 1.0f),
                    pagePrevPos = CustomControlPos(0.165f, 0.585f, 1.0f),
                    pageNextPos = CustomControlPos(0.835f, 0.585f, 1.0f),
                    turboAPos = CustomControlPos(0.730f, 0.460f, 1.0f),
                    turboBPos = CustomControlPos(0.895f, 0.460f, 1.0f),
                )
                ConsoleSystem.SC_3000 -> OrientationControlsLayout(
                    dpadPos = CustomControlPos(0.185f, 0.740f, 1.0f),
                    abPos = CustomControlPos(0.815f, 0.755f, 1.0f),
                    btnAPos = CustomControlPos(0.730f, 0.780f, 1.0f),
                    btnBPos = CustomControlPos(0.895f, 0.720f, 1.0f),
                    selectPos = CustomControlPos(0.260f, 0.920f, 1.0f),
                    startPos = CustomControlPos(0.740f, 0.920f, 1.0f),
                    lPos = CustomControlPos(0.160f, 0.560f, 1.0f),
                    rPos = CustomControlPos(0.840f, 0.560f, 1.0f),
                    rewindBtnPos = CustomControlPos(0.090f, qy, 1.0f),
                    fastForwardBtnPos = CustomControlPos(0.254f, qy, 1.0f),
                    menuBtnPos = CustomControlPos(0.418f, qy, 1.0f),
                    quickSaveBtnPos = CustomControlPos(0.582f, qy, 1.0f),
                    quickLoadBtnPos = CustomControlPos(0.746f, qy, 1.0f),
                    screenshotBtnPos = CustomControlPos(0.910f, qy, 1.0f),
                    kbdTogglePos = CustomControlPos(0.500f, 0.920f, 1.0f),
                    turboAPos = CustomControlPos(0.730f, 0.460f, 1.0f),
                    turboBPos = CustomControlPos(0.895f, 0.460f, 1.0f),
                )
                else -> OrientationControlsLayout(
                    dpadPos = CustomControlPos(0.185f, 0.765f, 1.0f),
                    abPos = CustomControlPos(0.805f, 0.785f, 1.0f),
                    btnAPos = CustomControlPos(0.665f, 0.805f, 1.0f),
                    btnBPos = CustomControlPos(0.790f, 0.725f, 1.0f),
                    btnCPos = CustomControlPos(0.915f, 0.655f, 1.0f),
                    btnXPos = CustomControlPos(0.665f, 0.665f, 1.0f),
                    btnYPos = CustomControlPos(0.790f, 0.595f, 1.0f),
                    btnZPos = CustomControlPos(0.915f, 0.530f, 1.0f),
                    selectPos = CustomControlPos(0.320f, 0.925f, 1.0f),
                    startPos = CustomControlPos(0.680f, 0.925f, 1.0f),
                    lPos = CustomControlPos(0.170f, 0.565f, 1.0f),
                    rPos = CustomControlPos(0.830f, 0.565f, 1.0f),
                    rewindBtnPos = CustomControlPos(0.090f, qy, 1.0f),
                    fastForwardBtnPos = CustomControlPos(0.254f, qy, 1.0f),
                    menuBtnPos = CustomControlPos(0.418f, qy, 1.0f),
                    quickSaveBtnPos = CustomControlPos(0.582f, qy, 1.0f),
                    quickLoadBtnPos = CustomControlPos(0.746f, qy, 1.0f),
                    screenshotBtnPos = CustomControlPos(0.910f, qy, 1.0f),
                    coinPos = CustomControlPos(0.320f, 0.925f, 1.0f),
                    turboAPos = CustomControlPos(0.665f, 0.455f, 1.0f),
                    turboBPos = CustomControlPos(0.790f, 0.455f, 1.0f),
                )
            }
        }

        fun defaultLandscape(system: ConsoleSystem = ConsoleSystem.MEGA_DRIVE): OrientationControlsLayout {
            return when (system) {
                ConsoleSystem.PICO, ConsoleSystem.BEENA -> OrientationControlsLayout(
                    dpadPos = CustomControlPos(0.095f, 0.650f, 1.0f),
                    abPos = CustomControlPos(0.900f, 0.700f, 1.0f),
                    btnAPos = CustomControlPos(0.840f, 0.735f, 1.0f),
                    btnBPos = CustomControlPos(0.935f, 0.665f, 1.0f),
                    selectPos = CustomControlPos(0.095f, 0.910f, 1.0f),
                    startPos = CustomControlPos(0.905f, 0.910f, 1.0f),
                    lPos = CustomControlPos(0.095f, 0.275f, 1.0f),
                    rPos = CustomControlPos(0.905f, 0.275f, 1.0f),
                    menuBtnPos = CustomControlPos(0.046f, 0.105f, 1.0f),
                    rewindBtnPos = CustomControlPos(0.105f, 0.105f, 1.0f),
                    fastForwardBtnPos = CustomControlPos(0.164f, 0.105f, 1.0f),
                    quickSaveBtnPos = CustomControlPos(0.836f, 0.105f, 1.0f),
                    quickLoadBtnPos = CustomControlPos(0.895f, 0.105f, 1.0f),
                    screenshotBtnPos = CustomControlPos(0.954f, 0.105f, 1.0f),
                    pagePrevPos = CustomControlPos(0.095f, 0.305f, 1.0f),
                    pageNextPos = CustomControlPos(0.905f, 0.305f, 1.0f),
                    turboAPos = CustomControlPos(0.840f, 0.435f, 1.0f),
                    turboBPos = CustomControlPos(0.935f, 0.435f, 1.0f),
                )
                else -> OrientationControlsLayout(
                    dpadPos = CustomControlPos(0.095f, 0.655f, 1.0f),
                    abPos = CustomControlPos(0.895f, 0.720f, 1.0f),
                    btnAPos = CustomControlPos(0.815f, 0.745f, 1.0f),
                    btnBPos = CustomControlPos(0.885f, 0.700f, 1.0f),
                    btnCPos = CustomControlPos(0.955f, 0.655f, 1.0f),
                    btnXPos = CustomControlPos(0.815f, 0.560f, 1.0f),
                    btnYPos = CustomControlPos(0.885f, 0.515f, 1.0f),
                    btnZPos = CustomControlPos(0.955f, 0.470f, 1.0f),
                    selectPos = CustomControlPos(0.095f, 0.915f, 1.0f),
                    startPos = CustomControlPos(0.905f, 0.915f, 1.0f),
                    lPos = CustomControlPos(0.095f, 0.275f, 1.0f),
                    rPos = CustomControlPos(0.905f, 0.275f, 1.0f),
                    menuBtnPos = CustomControlPos(0.046f, 0.105f, 1.0f),
                    rewindBtnPos = CustomControlPos(0.105f, 0.105f, 1.0f),
                    fastForwardBtnPos = CustomControlPos(0.164f, 0.105f, 1.0f),
                    quickSaveBtnPos = CustomControlPos(0.836f, 0.105f, 1.0f),
                    quickLoadBtnPos = CustomControlPos(0.895f, 0.105f, 1.0f),
                    screenshotBtnPos = CustomControlPos(0.954f, 0.105f, 1.0f),
                    coinPos = CustomControlPos(0.095f, 0.915f, 1.0f),
                    kbdTogglePos = CustomControlPos(0.500f, 0.915f, 1.0f),
                    turboAPos = CustomControlPos(0.815f, 0.310f, 1.0f),
                    turboBPos = CustomControlPos(0.885f, 0.310f, 1.0f),
                )
            }
        }
    }
}

@Serializable
data class ScreenRectConfig(
    val useCustom: Boolean = false,
    val screenPreset: Int = 0,
    val hideSkinInFullscreen: Boolean = true,
    val centerX: Float = 0.50f,
    val centerY: Float = 0.30f,
    val widthFraction: Float = 0.92f,
    val heightFraction: Float = 0.46f,
    val aspectMode: Int = 0,
    val rotationDeg: Int = 0,
)

@Serializable
data class SystemOverlayProfile(
    val layoutVersion: Int = 16,
    val layoutPreset: String = OverlayLayoutPreset.CLASSIC_HANDHELD.key,
    val buttonStyle: String = "mega_drive_model1",
    val customAccentColorHex: String = "",
    val stickStyle: String = "classic",
    val dpadStyle: String = "sculpted",
    val hotkeyStyle: String = "circle",
    val buttonIconOverrides: Map<String, String> = emptyMap(),
    val uiThemeKey: String = "",
    val shaderOverlay: Int = NativeCore.FILTER_NEAREST,
    val retroArchShaderPath: String = "",
    val bezelStyle: String = "none",
    val customBezelPath: String = "",
    val bezelDimmingPercent: Int = 100,
    val opacityPercent: Int = 78,
    val scalePercent: Int = 100,
    val hapticsEnabled: Boolean = true,
    val showDpad: Boolean = true,
    val showABButtons: Boolean = true,
    val showSixButtons: Boolean = true,
    val showStartSelect: Boolean = true,
    val showShoulders: Boolean = false,
    val showQuickStrip: Boolean = true,
    val showMenuBtn: Boolean = true,
    val showRewindBtn: Boolean = true,
    val showFastForwardBtn: Boolean = true,
    val showQuickSaveBtn: Boolean = true,
    val showQuickLoadBtn: Boolean = true,
    val showScreenshotBtn: Boolean = true,
    val showTranslateButton: Boolean = false,
    val separateABButtons: Boolean = true,
    val abSpacingPercent: Int = 132,
    val useAnalogStick: Boolean = false,
    val leftControlMode: Int = -1, // -1=derive from useAnalogStick, 0=D-Pad, 1=Virtual Stick, 2=Floating Invisible Stick
    val useLeftHandedMode: Boolean = false,
    val swapDpadAndStick: Boolean = false,
    val showRightStick: Boolean = false,
    val rightStickMapping: String = RightStickMapping.AB_LR.key,
    val showTurboButtons: Boolean = false,
    val portraitScreen: ScreenRectConfig = ScreenRectConfig(
        useCustom = false, screenPreset = 0, hideSkinInFullscreen = true, centerX = 0.50f, centerY = 0.28f, widthFraction = 0.94f, heightFraction = 0.40f, aspectMode = 0, rotationDeg = 0,
    ),
    val landscapeScreen: ScreenRectConfig = ScreenRectConfig(
        useCustom = false, screenPreset = 0, hideSkinInFullscreen = true, centerX = 0.50f, centerY = 0.50f, widthFraction = 1.0f, heightFraction = 1.0f, aspectMode = 0, rotationDeg = 0,
    ),
    val portraitControls: OrientationControlsLayout = OrientationControlsLayout.defaultPortrait(),
    val landscapeControls: OrientationControlsLayout = OrientationControlsLayout.defaultLandscape(),
) {
    fun effectiveDpadStyle(): String = when (dpadStyle.trim().lowercase()) {
        "classic" -> "classic"
        "disc" -> "disc"
        else -> "sculpted"
    }

    fun effectiveLeftControlMode(): Int = when {
        leftControlMode in 0..2 -> leftControlMode
        useAnalogStick -> 1
        else -> 0
    }

    fun effectiveLeftControlMode(system: ConsoleSystem): Int = when {
        system.isPicoFamily -> 0
        system.isArcadeSystem -> if (effectiveLeftControlMode() == 2) 2 else 1
        else -> effectiveLeftControlMode()
    }

    companion object {
        fun nextLeftControlMode(system: ConsoleSystem, curMode: Int): Int = when {
            system.isPicoFamily -> 0
            system.isArcadeSystem -> if (curMode == 2) 1 else 2
            else -> (curMode + 1) % 3
        }
    }
}
