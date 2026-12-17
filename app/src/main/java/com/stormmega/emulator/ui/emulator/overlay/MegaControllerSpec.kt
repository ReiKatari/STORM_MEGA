package com.stormmega.emulator.ui.emulator.overlay

import androidx.compose.ui.graphics.Color
import com.stormmega.emulator.model.ConsoleSystem
import ru.stormgames.mega.NativeCore

enum class SegaLeftControlStyle {
    DPAD_CIRCULAR_WELL,   // Genesis / Mega Drive / CD / 32X / Nomad / TeraDrive 8-way circular well
    DPAD_SQUARE_CLASSIC,  // Master System / Mark III / SG-1000 / SC-3000
    DPAD_ROUND_HANDHELD,  // Game Gear
    PICO_COLOR_ARROWS,    // Sega Pico / Beena 4-color directional buttons
    ARCADE_BALL_LEVER,    // System E / System C / C2 / Mega-Tech / Mega Play 8-way ball-top lever
}

enum class SegaFaceLayoutKind {
    THREE_BTN_ARC,        // Genesis/MD/CD/TeraDrive 3-btn & System C/C2/Mega-Tech/Mega Play: A, B, C
    SIX_BTN_DUAL_ARC,     // 6-btn Genesis/MD/CD/TeraDrive/32X/Nomad: A, B, C + upper X, Y, Z
    TWO_BTN_HORIZONTAL,   // Master System / Mark III / SG-1000 / SG-1000 II / SC-3000 / System E: 1, 2
    TWO_BTN_DIAGONAL,     // Game Gear: diagonal 1 (lower-left) & 2 (upper-right)
    PICO_STORYBOOK,       // Pico / Beena: Big Red Action + PEN + PAGE-/PAGE+ + PAD/TV
}

data class SegaFaceButtonSpec(
    val id: String,
    val label: String,
    val keyMask: Int,
    val isUpperRow: Boolean = false,
    val isBigAction: Boolean = false,
    val customTopColor: Color? = null,
    val customBottomColor: Color? = null,
)

data class SegaPillSpec(
    val id: String,
    val label: String,
    val keyMask: Int,
    val accentBlue: Boolean = false,
    val isPlayer2: Boolean = false,
    val isKeyboardToggle: Boolean = false,
    val isPicoPagePrev: Boolean = false,
    val isPicoPageNext: Boolean = false,
    val isPicoPadTvToggle: Boolean = false,
)

/**
 * Single source of truth for all 20 authentic real-hardware Sega controllers.
 * Shared by VirtualGamepadOverlay AND LayoutEditorActivity (MEGA-077).
 *
 * Guarantees:
 * - MEGA-074: 3-button Genesis/MD/Sega CD/Mega-CD/TeraDrive ALWAYS include A, B, AND C + START.
 * - MEGA-075: Arcade systems (checked BEFORE 2-button!) ALWAYS include Arcade Lever + COIN + 1P START.
 * - MEGA-076: Master System / Mark III / Game Gear / SG-1000 / SC-3000 label buttons "1" & "2",
 *             and SC-3000 has KEYB instead of PAUSE.
 * - MEGA-063/067: Pico & Beena share unified storybook controls with PAD/TV toggle & P1..P6 pages.
 */
data class MegaControllerSpec(
    val system: ConsoleSystem,
    val leftStyle: SegaLeftControlStyle,
    val faceKind: SegaFaceLayoutKind,
    val faceButtons: List<SegaFaceButtonSpec>,
    val centerPills: List<SegaPillSpec>,
    val shoulderPills: List<SegaPillSpec>,
    val isArcade: Boolean,
    val isPicoOrBeena: Boolean,
    val hasKeyboard: Boolean,
    val hasSixButtons: Boolean,
    val hasThreeButtons: Boolean,
    val hasPauseButton: Boolean,
    val hasModeButton: Boolean,
    val hasCoinButton: Boolean,
    val has2pStartButton: Boolean,
    val hasSelectGameButton: Boolean,
    val hasBlueStartButton: Boolean,
    val defaultUseArcadeStick: Boolean,
) {
    val hasCButton: Boolean get() = faceButtons.any { it.id == "C" }
    val hasXyzButtons: Boolean get() = faceButtons.any { it.id == "X" }
    val primaryLabels: List<String> get() = faceButtons.map { it.label }

    companion object {
        fun forSystem(
            system: ConsoleSystem,
            sixButtonPad: Boolean = true,
        ): MegaControllerSpec {
            // 1. Sega Pico & Sega Beena unified storybook controller (MEGA-063, 067)
            if (system.isPicoFamily) {
                return MegaControllerSpec(
                    system = system,
                    leftStyle = SegaLeftControlStyle.PICO_COLOR_ARROWS,
                    faceKind = SegaFaceLayoutKind.PICO_STORYBOOK,
                    faceButtons = listOf(
                        SegaFaceButtonSpec(
                            id = "PICO_RED",
                            label = "RED",
                            keyMask = NativeCore.KEY_PICO_RED,
                            isBigAction = true,
                            customTopColor = Color(0xFFEF4444),
                            customBottomColor = Color(0xFF991B1B),
                        ),
                        SegaFaceButtonSpec(
                            id = "PICO_PEN",
                            label = "PEN",
                            keyMask = NativeCore.KEY_PICO_PEN,
                            customTopColor = Color(0xFFFACC15),
                            customBottomColor = Color(0xFFCA8A04),
                        ),
                    ),
                    centerPills = listOf(
                        SegaPillSpec("PAD_TV", "PAD/TV", 0, isPicoPadTvToggle = true),
                    ),
                    shoulderPills = listOf(
                        SegaPillSpec("PAGE_PREV", "PAGE-", NativeCore.KEY_PAGE_PREV, isPicoPagePrev = true),
                        SegaPillSpec("PAGE_NEXT", "PAGE+", NativeCore.KEY_PAGE_NEXT, isPicoPageNext = true),
                    ),
                    isArcade = false,
                    isPicoOrBeena = true,
                    hasKeyboard = false,
                    hasSixButtons = false,
                    hasThreeButtons = false,
                    hasPauseButton = false,
                    hasModeButton = false,
                    hasCoinButton = false,
                    has2pStartButton = false,
                    hasSelectGameButton = false,
                    hasBlueStartButton = false,
                    defaultUseArcadeStick = false,
                )
            }

            // 2. All 5 Sega Arcade systems checked BEFORE 2-button consoles! (MEGA-075, MEGA-065)
            if (system.isArcadeSystem) {
                val isSystemE = system == ConsoleSystem.SYSTEM_E
                val hasSelectGame = system == ConsoleSystem.MEGA_TECH || system == ConsoleSystem.MEGA_PLAY
                val faces = if (isSystemE) {
                    listOf(
                        SegaFaceButtonSpec("A", "1", NativeCore.KEY_A),
                        SegaFaceButtonSpec("B", "2", NativeCore.KEY_B),
                    )
                } else {
                    listOf(
                        SegaFaceButtonSpec("A", "A", NativeCore.KEY_A),
                        SegaFaceButtonSpec("B", "B", NativeCore.KEY_B),
                        SegaFaceButtonSpec("C", "C", NativeCore.KEY_C),
                    )
                }
                val pills = buildList {
                    add(SegaPillSpec("COIN", "COIN", NativeCore.KEY_COIN))
                    add(SegaPillSpec("START", "1P START", NativeCore.KEY_START))
                    add(SegaPillSpec("START_2P", "2P START", NativeCore.KEY_START, isPlayer2 = true))
                    if (hasSelectGame) {
                        add(SegaPillSpec("SELECT_GAME", "GAME", NativeCore.KEY_MODE))
                    }
                }
                return MegaControllerSpec(
                    system = system,
                    leftStyle = SegaLeftControlStyle.ARCADE_BALL_LEVER,
                    faceKind = if (isSystemE) SegaFaceLayoutKind.TWO_BTN_HORIZONTAL else SegaFaceLayoutKind.THREE_BTN_ARC,
                    faceButtons = faces,
                    centerPills = pills,
                    shoulderPills = emptyList(),
                    isArcade = true,
                    isPicoOrBeena = false,
                    hasKeyboard = false,
                    hasSixButtons = false,
                    hasThreeButtons = !isSystemE,
                    hasPauseButton = false,
                    hasModeButton = hasSelectGame,
                    hasCoinButton = true,
                    has2pStartButton = true,
                    hasSelectGameButton = hasSelectGame,
                    hasBlueStartButton = false,
                    defaultUseArcadeStick = true,
                )
            }

            // 3. Sega SC-3000 Home Computer: 1 & 2 + KEYB, NO PAUSE (MEGA-066, MEGA-076)
            if (system == ConsoleSystem.SC_3000) {
                return MegaControllerSpec(
                    system = system,
                    leftStyle = SegaLeftControlStyle.DPAD_SQUARE_CLASSIC,
                    faceKind = SegaFaceLayoutKind.TWO_BTN_HORIZONTAL,
                    faceButtons = listOf(
                        SegaFaceButtonSpec("A", "1", NativeCore.KEY_A),
                        SegaFaceButtonSpec("B", "2", NativeCore.KEY_B),
                    ),
                    centerPills = listOf(
                        SegaPillSpec("KEYB", "KEYB", 0, isKeyboardToggle = true),
                    ),
                    shoulderPills = emptyList(),
                    isArcade = false,
                    isPicoOrBeena = false,
                    hasKeyboard = true,
                    hasSixButtons = false,
                    hasThreeButtons = false,
                    hasPauseButton = false,
                    hasModeButton = false,
                    hasCoinButton = false,
                    has2pStartButton = false,
                    hasSelectGameButton = false,
                    hasBlueStartButton = false,
                    defaultUseArcadeStick = false,
                )
            }

            // 4. Sega Game Gear: Round 8-way D-Pad + diagonal 1/2 + iconic blue START (MEGA-076)
            if (system == ConsoleSystem.GAME_GEAR) {
                return MegaControllerSpec(
                    system = system,
                    leftStyle = SegaLeftControlStyle.DPAD_ROUND_HANDHELD,
                    faceKind = SegaFaceLayoutKind.TWO_BTN_DIAGONAL,
                    faceButtons = listOf(
                        SegaFaceButtonSpec("A", "1", NativeCore.KEY_A),
                        SegaFaceButtonSpec("B", "2", NativeCore.KEY_B),
                    ),
                    centerPills = listOf(
                        SegaPillSpec("START", "START", NativeCore.KEY_START, accentBlue = true),
                    ),
                    shoulderPills = emptyList(),
                    isArcade = false,
                    isPicoOrBeena = false,
                    hasKeyboard = false,
                    hasSixButtons = false,
                    hasThreeButtons = false,
                    hasPauseButton = false,
                    hasModeButton = false,
                    hasCoinButton = false,
                    has2pStartButton = false,
                    hasSelectGameButton = false,
                    hasBlueStartButton = true,
                    defaultUseArcadeStick = false,
                )
            }

            // 5. 8-bit 2-button consoles: Master System, Mark III, SG-1000, SG-1000 II (MEGA-076)
            if (system == ConsoleSystem.MASTER_SYSTEM ||
                system == ConsoleSystem.MARK_III ||
                system == ConsoleSystem.SG_1000 ||
                system == ConsoleSystem.SG_1000_II
            ) {
                return MegaControllerSpec(
                    system = system,
                    leftStyle = SegaLeftControlStyle.DPAD_SQUARE_CLASSIC,
                    faceKind = SegaFaceLayoutKind.TWO_BTN_HORIZONTAL,
                    faceButtons = listOf(
                        SegaFaceButtonSpec("A", "1", NativeCore.KEY_A),
                        SegaFaceButtonSpec("B", "2", NativeCore.KEY_B),
                    ),
                    centerPills = listOf(
                        SegaPillSpec("PAUSE", "PAUSE", NativeCore.KEY_PAUSE),
                    ),
                    shoulderPills = emptyList(),
                    isArcade = false,
                    isPicoOrBeena = false,
                    hasKeyboard = false,
                    hasSixButtons = false,
                    hasThreeButtons = false,
                    hasPauseButton = true,
                    hasModeButton = false,
                    hasCoinButton = false,
                    has2pStartButton = false,
                    hasSelectGameButton = false,
                    hasBlueStartButton = false,
                    defaultUseArcadeStick = false,
                )
            }

            // 6. 16-bit / 32-bit Sega family: Genesis, Mega Drive, Sega CD, Mega-CD, 32X, Nomad, TeraDrive
            // 32X and Nomad always default to 6-button fighting layout.
            // 3-button mode ALWAYS preserves A, B, AND C + START (MEGA-074).
            val forceSix = system == ConsoleSystem.SEGA_32X || system == ConsoleSystem.NOMAD
            val useSix = forceSix || sixButtonPad
            val isTeraDrive = system == ConsoleSystem.TERADRIVE

            val faces = if (useSix) {
                listOf(
                    SegaFaceButtonSpec("A", "A", NativeCore.KEY_A),
                    SegaFaceButtonSpec("B", "B", NativeCore.KEY_B),
                    SegaFaceButtonSpec("C", "C", NativeCore.KEY_C),
                    SegaFaceButtonSpec("X", "X", NativeCore.KEY_X, isUpperRow = true),
                    SegaFaceButtonSpec("Y", "Y", NativeCore.KEY_Y, isUpperRow = true),
                    SegaFaceButtonSpec("Z", "Z", NativeCore.KEY_Z, isUpperRow = true),
                )
            } else {
                listOf(
                    SegaFaceButtonSpec("A", "A", NativeCore.KEY_A),
                    SegaFaceButtonSpec("B", "B", NativeCore.KEY_B),
                    SegaFaceButtonSpec("C", "C", NativeCore.KEY_C),
                )
            }

            val pills = buildList {
                if (useSix) {
                    add(SegaPillSpec("MODE", "MODE", NativeCore.KEY_MODE))
                }
                add(SegaPillSpec("START", "START", NativeCore.KEY_START))
                if (isTeraDrive) {
                    add(SegaPillSpec("KEYB", "KEYB", 0, isKeyboardToggle = true))
                }
            }

            return MegaControllerSpec(
                system = system,
                leftStyle = SegaLeftControlStyle.DPAD_CIRCULAR_WELL,
                faceKind = if (useSix) SegaFaceLayoutKind.SIX_BTN_DUAL_ARC else SegaFaceLayoutKind.THREE_BTN_ARC,
                faceButtons = faces,
                centerPills = pills,
                shoulderPills = emptyList(),
                isArcade = false,
                isPicoOrBeena = false,
                hasKeyboard = isTeraDrive,
                hasSixButtons = useSix,
                hasThreeButtons = !useSix,
                hasPauseButton = false,
                hasModeButton = useSix,
                hasCoinButton = false,
                has2pStartButton = false,
                hasSelectGameButton = false,
                hasBlueStartButton = false,
                defaultUseArcadeStick = false,
            )
        }
    }
}
