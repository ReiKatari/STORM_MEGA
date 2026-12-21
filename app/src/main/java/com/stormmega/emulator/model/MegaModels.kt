package com.stormmega.emulator.model

import kotlinx.serialization.Serializable
import com.stormmega.emulator.data.RomRepository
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
    MASTER_SYSTEM("Sega Master System", "Sega Master System", NativeCore.PLATFORM_MASTER_SYSTEM, "sega_sms"),
    MARK_III("Sega Mark III", "Sega Mark III", NativeCore.PLATFORM_MARK_III, "sega_mark_iii"),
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
        val target = targetSystem ?: return true
        return ConsoleSystem.fromPlatform(platform) == target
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
    val chdSha1: String = "",
    val romSize: Long,
    val hwFlags: Int,
    val isFavorite: Boolean = false,
    val coreOverride: Int = -1,
    val softPatchUri: String = "",
    val customName: String = "",
    val lastPlayedEpochMs: Long = 0L,
    val totalPlaySeconds: Long = 0L,
    val isCloudSgw: Boolean = false,
    val sgwGameId: Int = 0,
    val sgwReleaseId: Int = 0,
    val sgwDownloadUrl: String = "",
    val sgwFallbackUrls: List<String> = emptyList(),
    val sgwCoverUrl: String? = null,
    val sgwIsStormTeam: Boolean = false,
    val sgwTranslator: String = "",
    val sgwVersion: String = "",
) {
    val isLocalRom: Boolean get() = !isCloudSgw && !uriString.startsWith("sgw://")
    val consoleSystem: ConsoleSystem get() = ConsoleSystem.fromPlatform(platform)
    val platformLabel: String get() = ConsoleSystem.fromPlatform(platform).label

    val fileExtension: String get() {
        val ext = fileName.substringAfterLast('.', "").trim()
        return if (ext.isNotBlank() && ext.length <= 8) ".${ext.uppercase()}" else "-"
    }

    val displayTitle: String get() {
        ArcadeTitleResolver.resolveOrNull(fileName)?.let { return it }
        val base = fileName.substringBeforeLast('.').replace('_', ' ').replace(Regex("""\s+"""), " ").trim()
        if (RomRepository.isGenericRomTitle(base) && internalTitle.isNotBlank() && !RomRepository.isGenericRomTitle(internalTitle)) {
            return internalTitle
        }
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
data class MegaCoreConfig(
    val preferredCore: Int = NativeCore.CORE_AUTO,
    val regionOverride: Int = NativeCore.REGION_AUTO,
    val sixButtonPad: Boolean = true,
    val ym2413FmMode: Int = 2, // 0=Off, 1=On, 2=Auto
    val fmCore: Int = 0, // 0=MAME YM2612, 1=Nuked YM2612, 2=Nuked YM3438
    val blarggNtscMode: Int = 0, // 0=Off, 1=Composite, 2=S-Video, 3=RGB
    val interlacedMode: Int = 0, // 0=Bob/Auto, 1=Weave, 2=Progressive
    val lockOnMode: Int = 0, // 0=Off, 1=Sonic & Knuckles, 2=Game Genie, 3=Action Replay
    val port1Device: Int = 0, // 0=Auto/6-Btn, 1=3-Btn, 2=Lightgun, 3=Mouse, 4=Team Player
    val port2Device: Int = 0,
    val overclockPct: Int = 100,
    val removeSpriteLimit: Boolean = false,
    val colorCorrectionMode: Int = NativeCore.CC_DISABLED,
    val lcdGhosting: Int = 0,
    val videoFilter: Int = NativeCore.FILTER_NEAREST,
    val aspectMode: Int = 0,
    val audioHighpassMode: Int = NativeCore.HIGHPASS_REMOVE_DC,
    val audioInterpMode: Int = NativeCore.INTERP_HERMITE,
    val channelVolumes: List<Float> = listOf(1f, 1f, 1f, 1f, 1f, 1f),
    val cddaVolume: Float = 1.0f,
    val pcmVolume: Float = 1.0f,
    val fmVolume: Float = 1.0f,
    val psgVolume: Float = 1.0f,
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
    val fastForwardMultiplier: Float = 2.0f, // 1.5, 2, 3, 4, 6, 0/MAX
    val rewindSpeedMultiplier: Float = 1.0f, // 0.5, 1, 1.5, 2, 3, 4
    val rumbleEnabled: Boolean = true,
    val showBootSplash: Boolean = false,

    val showLibretroCovers: Boolean = true,
    val showRaCovers: Boolean = false,
    val showPlatformBadge: Boolean = false,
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
    val useLeftHandedMode: Boolean = false,
    val leftControlMode: Int = 0, // 0=D-Pad, 1=Virtual Stick, 2=Floating Invisible Stick
    val fastForwardMode: String = FastForwardMode.TOGGLE.prefValue,
    val screenViewLocked: Boolean = false,
    val sgwDirectPlayEnabled: Boolean = false,
    val audioStereoPanorama: Int = 0,
    val tvCalibrationMode: String = "off",
    val tvCalibrationAsBackground: Boolean = false,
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
    const val PRESS_THRESHOLD: Float = 0.45f
    const val RELEASE_THRESHOLD: Float = 0.30f
    const val CAPTURE_THRESHOLD: Float = 0.50f

    fun encode(axis: Int, positive: Boolean): Int {
        val sign = if (positive) 0 else NEGATIVE_FLAG
        return AXIS_FLAG or sign or (axis and AXIS_MASK)
    }

    fun isAxis(code: Int): Boolean = code != 0 && (code and AXIS_FLAG) != 0
    fun axisCode(code: Int): Int = code and AXIS_MASK
    fun isPositive(code: Int): Boolean = (code and NEGATIVE_FLAG) == 0

    fun isTriggerAxis(axis: Int): Boolean =
        axis == android.view.MotionEvent.AXIS_LTRIGGER ||
            axis == android.view.MotionEvent.AXIS_RTRIGGER ||
            axis == android.view.MotionEvent.AXIS_BRAKE ||
            axis == android.view.MotionEvent.AXIS_GAS

    fun normalizeAxisValue(axis: Int, rawValue: Float, rangeMin: Float = 0f): Float =
        if (isTriggerAxis(axis) && rangeMin < -0.5f) {
            ((rawValue + 1.0f) * 0.5f).coerceIn(0.0f, 1.0f)
        } else {
            rawValue
        }

    fun computeCaptureBaseline(axis: Int, rawValue: Float, rangeMin: Float = 0f): Float {
        val resting = if (isTriggerAxis(axis) && rangeMin < -0.5f) rangeMin else 0.0f
        return if (kotlin.math.abs(rawValue - resting) < 0.35f) rawValue else resting
    }

    fun resolveCapturedAxis(
        axis: Int,
        rawValue: Float,
        baseline: Float,
        threshold: Float = CAPTURE_THRESHOLD,
    ): Int? {
        val delta = rawValue - baseline
        val trigger = isTriggerAxis(axis)
        val deflected = if (trigger) delta >= threshold else kotlin.math.abs(delta) >= threshold
        return if (deflected) encode(axis, trigger || delta >= 0.0f) else null
    }

    fun isAxisActive(
        encoded: Int,
        rawValue: Float,
        wasActive: Boolean,
        rangeMin: Float = 0f,
        pressThreshold: Float = PRESS_THRESHOLD,
        releaseThreshold: Float = RELEASE_THRESHOLD,
    ): Boolean {
        if (!isAxis(encoded)) return false
        val axis = axisCode(encoded)
        val threshold = if (wasActive) releaseThreshold else pressThreshold
        val norm = normalizeAxisValue(axis, rawValue, rangeMin)
        if (isTriggerAxis(axis)) {
            return norm >= threshold
        }
        return if (isPositive(encoded)) norm >= threshold else norm <= -threshold
    }

    fun label(code: Int): String = formatAxisChip(code)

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
