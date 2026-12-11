package com.stormmega.emulator.model

import kotlinx.serialization.Serializable
import ru.stormgames.mega.NativeCore

enum class ConsoleSystem(
    val label: String,
    val shortLabel: String,
    val platformId: Int,
    val linkedGroup: String,
) {
    GENESIS("Sega Genesis", "Sega Genesis", NativeCore.PLATFORM_GENESIS, "sega_md_genesis"),
    MEGA_DRIVE("Sega Mega Drive", "Sega Mega Drive", NativeCore.PLATFORM_MEGA_DRIVE, "sega_md_genesis"),
    NOMAD("Sega Nomad", "Sega Nomad", NativeCore.PLATFORM_NOMAD, "sega_md_genesis"),
    TERADRIVE("Sega TeraDrive", "Sega TeraDrive", NativeCore.PLATFORM_TERADRIVE, "sega_md_genesis"),
    SEGA_CD("Sega CD", "Sega CD", NativeCore.PLATFORM_SEGA_CD, "sega_cd_megacd"),
    MEGA_CD("Sega Mega-CD", "Sega Mega-CD", NativeCore.PLATFORM_MEGA_CD, "sega_cd_megacd"),
    SEGA_32X("Sega 32X", "Sega 32X", NativeCore.PLATFORM_SEGA_32X, "sega_32x"),
    MASTER_SYSTEM("Sega Master System", "Sega Master System", NativeCore.PLATFORM_MASTER_SYSTEM, "sega_sms_mk3"),
    MARK_III("Sega Mark III", "Sega Mark III", NativeCore.PLATFORM_MARK_III, "sega_sms_mk3"),
    GAME_GEAR("Sega Game Gear", "Sega Game Gear", NativeCore.PLATFORM_GAME_GEAR, "sega_game_gear"),
    SG_1000("Sega SG-1000", "Sega SG-1000", NativeCore.PLATFORM_SG_1000, "sega_sg1000"),
    SG_1000_II("Sega SG-1000 II", "Sega SG-1000 II", NativeCore.PLATFORM_SG_1000_II, "sega_sg1000_ii"),
    SC_3000("Sega SC-3000", "Sega SC-3000", NativeCore.PLATFORM_SC_3000, "sega_sc3000"),
    PICO("Sega Pico", "Sega Pico", NativeCore.PLATFORM_PICO, "sega_pico"),
    BEENA("Sega Beena", "Sega Beena", NativeCore.PLATFORM_BEENA, "sega_beena"),
    SYSTEM_E("Sega System E", "Sega System E", NativeCore.PLATFORM_SYSTEM_E, "sega_system_e"),
    SYSTEM_C("Sega System C", "Sega System C", NativeCore.PLATFORM_SYSTEM_C, "sega_system_c"),
    SYSTEM_C2("Sega System C2", "Sega System C2", NativeCore.PLATFORM_SYSTEM_C2, "sega_system_c2"),
    MEGA_TECH("Sega Mega-Tech", "Sega Mega-Tech", NativeCore.PLATFORM_MEGA_TECH, "sega_mega_tech"),
    MEGA_PLAY("Sega Mega Play", "Sega Mega Play", NativeCore.PLATFORM_MEGA_PLAY, "sega_mega_play");

    val isArcadeSystem: Boolean
        get() = this == SYSTEM_E || this == SYSTEM_C || this == SYSTEM_C2 ||
            this == MEGA_TECH || this == MEGA_PLAY

    val isSixButtonSystem: Boolean
        get() = this == GENESIS || this == MEGA_DRIVE || this == NOMAD || this == TERADRIVE ||
            this == SEGA_CD || this == MEGA_CD || this == SEGA_32X ||
            this == SYSTEM_C || this == SYSTEM_C2 || this == MEGA_TECH || this == MEGA_PLAY

    val isTwoButtonSystem: Boolean
        get() = this == MASTER_SYSTEM || this == MARK_III || this == SG_1000 ||
            this == SG_1000_II || this == GAME_GEAR || this == SYSTEM_E

    val isPicoFamily: Boolean
        get() = this == PICO || this == BEENA

    val isCdSystem: Boolean
        get() = this == SEGA_CD || this == MEGA_CD

    val nativeWidth: Int
        get() = when (this) {
            GAME_GEAR -> 160
            MASTER_SYSTEM, MARK_III, SG_1000, SG_1000_II, SC_3000, SYSTEM_E -> 256
            else -> 320
        }

    val nativeHeight: Int
        get() = when (this) {
            GAME_GEAR -> 144
            MASTER_SYSTEM, MARK_III, SG_1000, SG_1000_II, SC_3000, SYSTEM_E -> 192
            else -> 224
        }

    fun matchesLinkedGroup(other: ConsoleSystem): Boolean =
        this == other || linkedGroup == other.linkedGroup

    companion object {
        fun fromPlatform(platform: Int): ConsoleSystem = when (platform) {
            NativeCore.PLATFORM_GENESIS -> GENESIS
            NativeCore.PLATFORM_MEGA_DRIVE -> MEGA_DRIVE
            NativeCore.PLATFORM_NOMAD -> NOMAD
            NativeCore.PLATFORM_TERADRIVE -> TERADRIVE
            NativeCore.PLATFORM_SEGA_CD -> SEGA_CD
            NativeCore.PLATFORM_MEGA_CD -> MEGA_CD
            NativeCore.PLATFORM_SEGA_32X -> SEGA_32X
            NativeCore.PLATFORM_MASTER_SYSTEM -> MASTER_SYSTEM
            NativeCore.PLATFORM_MARK_III -> MARK_III
            NativeCore.PLATFORM_GAME_GEAR -> GAME_GEAR
            NativeCore.PLATFORM_SG_1000 -> SG_1000
            NativeCore.PLATFORM_SG_1000_II -> SG_1000_II
            NativeCore.PLATFORM_SC_3000 -> SC_3000
            NativeCore.PLATFORM_PICO -> PICO
            NativeCore.PLATFORM_BEENA -> BEENA
            NativeCore.PLATFORM_SYSTEM_E -> SYSTEM_E
            NativeCore.PLATFORM_SYSTEM_C -> SYSTEM_C
            NativeCore.PLATFORM_SYSTEM_C2 -> SYSTEM_C2
            NativeCore.PLATFORM_MEGA_TECH, NativeCore.PLATFORM_SEGA_ARCADE -> MEGA_TECH
            NativeCore.PLATFORM_MEGA_PLAY -> MEGA_PLAY
            else -> MEGA_DRIVE
        }
    }
}

enum class RomFilter {
    ALL,
    FAVORITES,
    RECENTLY_PLAYED,
    UNPLAYED,
    HAS_SAVES,
    GENESIS,
    MEGA_DRIVE,
    NOMAD,
    TERADRIVE,
    SEGA_CD,
    MEGA_CD,
    SEGA_32X,
    MASTER_SYSTEM,
    MARK_III,
    GAME_GEAR,
    SG_1000,
    SG_1000_II,
    SC_3000,
    PICO,
    BEENA,
    SYSTEM_E,
    SYSTEM_C,
    SYSTEM_C2,
    MEGA_TECH,
    MEGA_PLAY,
    RUS_TRANSLATIONS,
    RETRO_ACHIEVEMENTS;

    val targetSystem: ConsoleSystem?
        get() = when (this) {
            GENESIS -> ConsoleSystem.GENESIS
            MEGA_DRIVE -> ConsoleSystem.MEGA_DRIVE
            NOMAD -> ConsoleSystem.NOMAD
            TERADRIVE -> ConsoleSystem.TERADRIVE
            SEGA_CD -> ConsoleSystem.SEGA_CD
            MEGA_CD -> ConsoleSystem.MEGA_CD
            SEGA_32X -> ConsoleSystem.SEGA_32X
            MASTER_SYSTEM -> ConsoleSystem.MASTER_SYSTEM
            MARK_III -> ConsoleSystem.MARK_III
            GAME_GEAR -> ConsoleSystem.GAME_GEAR
            SG_1000 -> ConsoleSystem.SG_1000
            SG_1000_II -> ConsoleSystem.SG_1000_II
            SC_3000 -> ConsoleSystem.SC_3000
            PICO -> ConsoleSystem.PICO
            BEENA -> ConsoleSystem.BEENA
            SYSTEM_E -> ConsoleSystem.SYSTEM_E
            SYSTEM_C -> ConsoleSystem.SYSTEM_C
            SYSTEM_C2 -> ConsoleSystem.SYSTEM_C2
            MEGA_TECH -> ConsoleSystem.MEGA_TECH
            MEGA_PLAY -> ConsoleSystem.MEGA_PLAY
            else -> null
        }

    val linkedGroup: String?
        get() = targetSystem?.linkedGroup

    fun matchesPlatform(platform: Int): Boolean {
        val group = linkedGroup ?: return true
        return ConsoleSystem.fromPlatform(platform).linkedGroup == group
    }
}

enum class RomSortMode {
    TITLE,
    RECENT,
    PLATFORM,
    PLAY_TIME,
}

enum class RomViewMode {
    GRID,
    LIST,
}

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

enum class RightStickMapping(val key: String) {
    DPAD("dpad"),
    AB_LR("ab_lr"),
    TURBO_AB("turbo_ab"),
    HOTKEYS("hotkeys");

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
    val layoutVersion: Int = 10,
    val layoutPreset: String = OverlayLayoutPreset.CLASSIC_HANDHELD.key,
    val buttonStyle: String = "storm_neon",
    val customAccentColorHex: String = "",
    val stickStyle: String = "classic",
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
)

@Serializable
data class CheatItem(
    val id: String,
    val name: String,
    val code: String,
    val enabled: Boolean = true,
)

private val YEAR_TAG_REGEX = Regex("""\s*[\(\[]\s*(?:19|20)\d{2}\b.*""")
private val BRACKET_TAG_REGEX = Regex("""\s*[\(\[].*""")

@Serializable
data class RomEntry(
    val uriString: String,
    val fileName: String,
    val internalTitle: String,
    val platform: Int,
    val gameCode: String,
    val region: String,
    val crc32: Long,
    val md5: String,
    val romSize: Long,
    val hwFlags: Int,
    val isFavorite: Boolean = false,
    val coreOverride: Int = -1,
    val softPatchUri: String = "",
    val customName: String = "",
    val lastPlayedEpochMs: Long = 0L,
    val totalPlaySeconds: Long = 0L,
) {
    val consoleSystem: ConsoleSystem get() = ConsoleSystem.fromPlatform(platform)

    val platformLabel: String get() = ConsoleSystem.fromPlatform(platform).label

    val fileExtension: String get() {
        val ext = fileName.substringAfterLast('.', "").trim()
        return if (ext.isNotBlank() && ext.length <= 8) ".${ext.uppercase()}" else "-"
    }

    val displayTitle: String get() {
        ArcadeTitleResolver.resolveOrNull(fileName)?.let { return it }
        val base = fileName.substringBeforeLast('.').replace('_', ' ').replace(Regex("""\s+"""), " ").trim()
        return if (base.isNotBlank()) base else internalTitle.ifBlank { fileName.replace('_', ' ') }
    }

    val cleanTitleBeforeYear: String get() {
        val raw = displayTitle
        val yearMatch = YEAR_TAG_REGEX.find(raw)
        val cut = if (yearMatch != null) {
            raw.substring(0, yearMatch.range.first)
        } else {
            raw.replace(BRACKET_TAG_REGEX, "")
        }
        val trimmed = cut.trim().trimEnd('-', '_').trim()
        return trimmed.ifBlank { raw }
    }

    fun formattedTitle(useInternalTitle: Boolean): String =
        customName.trim().ifBlank {
            if (useInternalTitle && internalTitle.isNotBlank()) internalTitle else displayTitle
        }

    val hasSixButton: Boolean get() = (hwFlags and NativeCore.HW_6BTN) != 0
    val hasSram: Boolean get() = (hwFlags and NativeCore.HW_SRAM) != 0
    val hasCd: Boolean get() = (hwFlags and NativeCore.HW_CD) != 0
    val has32x: Boolean get() = (hwFlags and NativeCore.HW_32X) != 0
    val hasYm2413: Boolean get() = (hwFlags and NativeCore.HW_YM2413) != 0
}

@Serializable
data class GbcaCoreConfig(
    val preferredCore: Int = NativeCore.CORE_AUTO,
    val regionOverride: Int = NativeCore.REGION_AUTO,
    val sixButtonPad: Boolean = true,
    val ym2413FmMode: Int = 2, // 0=Off, 1=On, 2=Auto
    val overclockPct: Int = 100,
    val removeSpriteLimit: Boolean = false,
    val colorCorrectionMode: Int = NativeCore.CC_DISABLED,
    val lcdGhosting: Int = 0,
    val videoFilter: Int = NativeCore.FILTER_CRT_SCANLINES,
    val aspectMode: Int = 0,
    val audioHighpassMode: Int = NativeCore.HIGHPASS_REMOVE_DC,
    val audioInterpMode: Int = NativeCore.INTERP_HERMITE,
    val channelVolumes: List<Float> = listOf(1f, 1f, 1f, 1f, 1f, 1f),
    val masterVolume: Float = 1.0f,
    val audioMuted: Boolean = false,
    val runAheadFrames: Int = 0,
    val rewindEnabled: Boolean = true,
    val rewindBufferMb: Int = 16,
    val rewindInterval: Int = 1,
    val biosDir: String = "",
    val skipBiosIntro: Boolean = false,
    val dynamicRateControl: Boolean = true,
    val drcMaxSkew: Float = 0.005f,
    val fastForwardMultiplier: Float = 2.0f,
    val rumbleEnabled: Boolean = true,
    val showBootSplash: Boolean = false,

    val showLibretroCovers: Boolean = true,
    val showRaCovers: Boolean = false,
    val showPlatformBadge: Boolean = true,
    val showRegionBadge: Boolean = true,
    val showHardwareBadges: Boolean = true,
    val showRaBadge: Boolean = true,
    val romDisplayNameMode: Int = 0,

    val graphicsBackend: Int = 1,
    val customVulkanDriverPath: String = "",
    val resolutionScale: Int = 1,
    val upscaleMode: Int = NativeCore.UPSCALE_NONE,
    val fsrSharpness: Int = 65,
    val fsrQualityMode: Int = 1,
    val frameGenerationEnabled: Boolean = false,
    val depth3dMode: Int = 0,
    val depth3dStrength: Int = 50,
    val cpuOverclockPct: Int = 100,
    val frameSkip: Int = 0,
    val optimizationProfile: Int = -1,
    val enableStormCompiler: Boolean = true,
    val stormCompilerMode: Int = NativeCore.COMPILER_AUTO,

    val appLanguage: String = "system",
    val appOrientation: String = "auto",
    val extendedPauseMenu: Boolean = false,
    val autoCheckUpdates: Boolean = true,
    val updateChannel: String = "stable",
    val updateSourcePref: String = "auto",
    val autoCheckGameUpdates: Boolean = true,

    val mpRoomName: String = "STORM MEGA Room",
    val mpPort: Int = 54320,
    val mpLastHostIp: String = "192.168.1.2",

    val showFpsCounter: Boolean = false,
    val fpsCounterPosition: Int = 0,
    val muteAudioOnFastForward: Boolean = false,
    val audioLatencyMs: Int = 48,
    val autoSaveOnExit: Boolean = true,
    val autoLoadOnStart: Boolean = false,
    val periodicAutoSaveMin: Int = 0,
    val consoleSkinEnabled: Boolean = false,
    val showTranslateButton: Boolean = false,
    val turboRateHz: Int = 15,
    val showTouchControls: Boolean = true,
    val hideTouchOnGamepad: Boolean = true,
    val keepHotkeysOnGamepad: Boolean = false,
    val fastForwardMode: String = FastForwardMode.TOGGLE.prefValue,
    val screenViewLocked: Boolean = false,
)

enum class FastForwardMode(val prefValue: String) {
    TOGGLE("toggle"),
    HOLD("hold");

    companion object {
        fun fromPrefValue(value: String?): FastForwardMode =
            entries.firstOrNull { it.prefValue.equals(value?.trim(), ignoreCase = true) } ?: TOGGLE
    }
}

object GamepadAxisBinding {
    const val AXIS_FLAG: Int = 0x40000000
    const val NEGATIVE_FLAG: Int = 0x20000000
    private const val AXIS_MASK: Int = 0x0000FFFF

    fun encode(axis: Int, positive: Boolean): Int {
        val sign = if (positive) 0 else NEGATIVE_FLAG
        return AXIS_FLAG or sign or (axis and AXIS_MASK)
    }

    fun isAxis(code: Int): Boolean = code != 0 && (code and AXIS_FLAG) != 0
    fun axisCode(code: Int): Int = code and AXIS_MASK
    fun isPositive(code: Int): Boolean = (code and NEGATIVE_FLAG) == 0

    fun formatAxisChip(code: Int): String {
        if (!isAxis(code)) return ""
        val axis = axisCode(code)
        val pos = isPositive(code)
        return when (axis) {
            android.view.MotionEvent.AXIS_Z -> if (pos) "RS ->" else "RS <-"
            android.view.MotionEvent.AXIS_RZ -> if (pos) "RS v" else "RS ^"
            android.view.MotionEvent.AXIS_RX -> if (pos) "RX ->" else "RX <-"
            android.view.MotionEvent.AXIS_RY -> if (pos) "RY v" else "RY ^"
            android.view.MotionEvent.AXIS_X -> if (pos) "LS ->" else "LS <-"
            android.view.MotionEvent.AXIS_Y -> if (pos) "LS v" else "LS ^"
            android.view.MotionEvent.AXIS_HAT_X -> if (pos) "HAT ->" else "HAT <-"
            android.view.MotionEvent.AXIS_HAT_Y -> if (pos) "HAT v" else "HAT ^"
            android.view.MotionEvent.AXIS_LTRIGGER,
            android.view.MotionEvent.AXIS_BRAKE -> "LT"
            android.view.MotionEvent.AXIS_RTRIGGER,
            android.view.MotionEvent.AXIS_GAS -> "RT"
            else -> {
                val name = android.view.MotionEvent.axisToString(axis).removePrefix("AXIS_")
                if (pos) "$name +" else "$name -"
            }
        }
    }
}

enum class PhysicalAction(val defaultKeyCode: Int, val coreKeyMask: Int = 0, val isTurbo: Boolean = false) {
    UP(android.view.KeyEvent.KEYCODE_DPAD_UP, NativeCore.KEY_UP),
    DOWN(android.view.KeyEvent.KEYCODE_DPAD_DOWN, NativeCore.KEY_DOWN),
    LEFT(android.view.KeyEvent.KEYCODE_DPAD_LEFT, NativeCore.KEY_LEFT),
    RIGHT(android.view.KeyEvent.KEYCODE_DPAD_RIGHT, NativeCore.KEY_RIGHT),
    A(android.view.KeyEvent.KEYCODE_BUTTON_X, NativeCore.KEY_A),
    B(android.view.KeyEvent.KEYCODE_BUTTON_A, NativeCore.KEY_B),
    C(android.view.KeyEvent.KEYCODE_BUTTON_B, NativeCore.KEY_C),
    X(android.view.KeyEvent.KEYCODE_BUTTON_L1, NativeCore.KEY_X),
    Y(android.view.KeyEvent.KEYCODE_BUTTON_Y, NativeCore.KEY_Y),
    Z(android.view.KeyEvent.KEYCODE_BUTTON_R1, NativeCore.KEY_Z),
    TURBO_A(0, NativeCore.KEY_A, isTurbo = true),
    TURBO_B(0, NativeCore.KEY_B, isTurbo = true),
    TURBO_C(0, NativeCore.KEY_C, isTurbo = true),
    TURBO_X(0, NativeCore.KEY_X, isTurbo = true),
    TURBO_Y(0, NativeCore.KEY_Y, isTurbo = true),
    TURBO_Z(0, NativeCore.KEY_Z, isTurbo = true),
    START(android.view.KeyEvent.KEYCODE_BUTTON_START, NativeCore.KEY_START),
    MODE(android.view.KeyEvent.KEYCODE_BUTTON_SELECT, NativeCore.KEY_MODE),
    PAUSE(0, NativeCore.KEY_PAUSE),
    COIN(0, NativeCore.KEY_COIN),
    PICO_RED(0, NativeCore.KEY_PICO_RED),
    PICO_PEN(0, NativeCore.KEY_PICO_PEN),
    PAGE_PREV(0, NativeCore.KEY_PAGE_PREV),
    PAGE_NEXT(0, NativeCore.KEY_PAGE_NEXT),
    FAST_FORWARD(android.view.KeyEvent.KEYCODE_BUTTON_R2),
    HOLD_FAST_FORWARD(0),
    REWIND(android.view.KeyEvent.KEYCODE_BUTTON_L2),
    SLOW_MOTION(0),
    FRAME_ADVANCE(0),
    QUICK_SAVE(0),
    QUICK_LOAD(0),
    SAVE_SLOT_PREV(0),
    SAVE_SLOT_NEXT(0),
    TAKE_SCREENSHOT(0),
    OPEN_MENU(0),
    PAUSE_TOGGLE(0),
    TOGGLE_SOFT_INPUT(0),
    SCREEN_VIEW_LOCK(0),
    LOCK_ROTATION(0),
    CYCLE_LAYOUT(0),
    RESET_ROM(0),
}
