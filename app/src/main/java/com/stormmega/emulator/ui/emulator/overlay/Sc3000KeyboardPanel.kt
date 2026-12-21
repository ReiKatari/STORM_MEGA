@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.stormmega.emulator.ui.emulator.overlay

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.UnfoldLess
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormmega.emulator.R
import com.stormmega.emulator.model.ConsoleSystem
import com.stormmega.emulator.ui.theme.SpaceGrotesk
import com.stormmega.emulator.ui.theme.WatermelonMono
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow

/**
 * Exact libretro RETROK_* scancodes translated by storm_mega_core.cpp
 * for Sega SC-3000 (PicoDrive PEVB_KBD_*) and Sega TeraDrive (x86 PC/AT DOS/V).
 */
object Sc3000Scancodes {
    const val RETROK_BACKSPACE = 8
    const val RETROK_TAB = 9        // GRAPH / TAB
    const val RETROK_RETURN = 13
    const val RETROK_ESCAPE = 27    // BREAK / ESC
    const val RETROK_SPACE = 32
    const val RETROK_QUOTE = 39     // : / *
    const val RETROK_COMMA = 44
    const val RETROK_MINUS = 45     // - / =
    const val RETROK_PERIOD = 46
    const val RETROK_SLASH = 47
    const val RETROK_COLON = 58
    const val RETROK_SEMICOLON = 59 // ; / +
    const val RETROK_EQUALS = 61    // ^ / =
    const val RETROK_AT = 64
    const val RETROK_LEFTBRACKET = 91
    const val RETROK_BACKSLASH = 92 // YEN / \
    const val RETROK_RIGHTBRACKET = 93
    const val RETROK_DELETE = 127
    const val RETROK_UP = 273
    const val RETROK_DOWN = 274
    const val RETROK_RIGHT = 275
    const val RETROK_LEFT = 276
    const val RETROK_INSERT = 277   // INS
    const val RETROK_HOME = 278     // HOME/CLR
    const val RETROK_F1 = 282       // FUNC / F1
    const val RETROK_F2 = 283
    const val RETROK_LSHIFT = 304
    const val RETROK_LCTRL = 306
    const val RETROK_LALT = 308
}

private data class ScKeyDef(
    val label: String,
    val shiftLabel: String = "",
    val scancode: Int,
    val weight: Float = 1f,
    val isStickyMod: Boolean = false,
    val isAccentKey: Boolean = false,
    val autoShift: Boolean = false,
)

private data class MegaKeyboardTheme(
    val chassisTop: Color,
    val chassisBottom: Color,
    val borderCol: Color,
    val keyTop: Color,
    val keyBottom: Color,
    val keyAccentTop: Color,
    val keyAccentBottom: Color,
    val keyText: Color,
    val subLegendText: Color,
    val ribbonColors: List<Color>,
    val quickMacros: List<String>,
)

/**
 * Stylized, hardware-proportioned virtual keyboard modeled on STORM SPECTRUM:
 * - Natural compact keycap height (34-38dp normal, 30dp compact) - NEVER vertically stretched.
 * - Distinct authentic Sega SC-3000 & Sega TeraDrive (IBM PC/AT) chassis themes + sculpted 3D keycaps.
 * - Quick macro bar + Compact fold toggle + sticky modifier indicators + zero overlap over game viewport.
 */
@Composable
fun Sc3000KeyboardPanel(
    deckRect: Rect,
    accentColor: Color,
    onKeyEvent: (scancode: Int, pressed: Boolean) -> Unit,
    onClose: () -> Unit,
    system: ConsoleSystem = ConsoleSystem.SC_3000,
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val isTeraDrive = system == ConsoleSystem.TERADRIVE
    var compactMode by remember { mutableStateOf(false) }
    var shiftSticky by remember { mutableStateOf(false) }
    var ctrlSticky by remember { mutableStateOf(false) }
    var funcSticky by remember { mutableStateOf(false) }
    var graphSticky by remember { mutableStateOf(false) }

    val theme = remember(isTeraDrive, accentColor) {
        if (isTeraDrive) {
            MegaKeyboardTheme(
                chassisTop = Color(0xF5151C2B),
                chassisBottom = Color(0xF80B0F18),
                borderCol = Color(0xFF38BDF8),
                keyTop = Color(0xFF2B3548),
                keyBottom = Color(0xFF1A2232),
                keyAccentTop = Color(0xFF1E3A5F),
                keyAccentBottom = Color(0xFF132640),
                keyText = Color(0xFFF1F5F9),
                subLegendText = Color(0xFF7DD3FC),
                ribbonColors = listOf(Color(0xFF0284C7), Color(0xFF38BDF8), Color(0xFF818CF8), Color(0xFFE2E8F0)),
                quickMacros = listOf("DIR", "MANHOLE", "VER", "F1", "F2", "ESC"),
            )
        } else {
            MegaKeyboardTheme(
                chassisTop = Color(0xF51A1C26),
                chassisBottom = Color(0xF80E1017),
                borderCol = accentColor,
                keyTop = Color(0xFF2D3142),
                keyBottom = Color(0xFF1B1E2B),
                keyAccentTop = Color(0xFF3B2435),
                keyAccentBottom = Color(0xFF241621),
                keyText = Color(0xFFF8FAFC),
                subLegendText = Color(0xFFFBBF24),
                ribbonColors = listOf(Color(0xFFEF4444), Color(0xFFF59E0B), Color(0xFF38BDF8), Color(0xFF94A3B8)),
                quickMacros = listOf("RUN", "LIST", "PRINT ", "CLS", "HOME"),
            )
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            onKeyEvent(Sc3000Scancodes.RETROK_LSHIFT, false)
            onKeyEvent(Sc3000Scancodes.RETROK_LCTRL, false)
            onKeyEvent(Sc3000Scancodes.RETROK_F1, false)
            onKeyEvent(Sc3000Scancodes.RETROK_TAB, false)
            onKeyEvent(Sc3000Scancodes.RETROK_LALT, false)
        }
    }

    fun typeMacro(text: String) {
        scope.launch {
            when (text) {
                "F1" -> { onKeyEvent(Sc3000Scancodes.RETROK_F1, true); delay(45); onKeyEvent(Sc3000Scancodes.RETROK_F1, false) }
                "F2" -> { onKeyEvent(Sc3000Scancodes.RETROK_F2, true); delay(45); onKeyEvent(Sc3000Scancodes.RETROK_F2, false) }
                "ESC" -> { onKeyEvent(Sc3000Scancodes.RETROK_ESCAPE, true); delay(45); onKeyEvent(Sc3000Scancodes.RETROK_ESCAPE, false) }
                "HOME" -> { onKeyEvent(Sc3000Scancodes.RETROK_HOME, true); delay(45); onKeyEvent(Sc3000Scancodes.RETROK_HOME, false) }
                else -> {
                    for (ch in text) {
                        val code = when {
                            ch in 'A'..'Z' -> ch.lowercaseChar().code
                            ch == ' ' -> Sc3000Scancodes.RETROK_SPACE
                            else -> ch.code
                        }
                        onKeyEvent(code, true)
                        delay(30)
                        onKeyEvent(code, false)
                        delay(20)
                    }
                    if (!text.endsWith(" ")) {
                        onKeyEvent(Sc3000Scancodes.RETROK_RETURN, true)
                        delay(45)
                        onKeyEvent(Sc3000Scancodes.RETROK_RETURN, false)
                    }
                }
            }
        }
    }

    val allRows: List<List<ScKeyDef>> = remember(isTeraDrive) {
        if (isTeraDrive) {
            listOf(
                listOf(
                    ScKeyDef("ESC", "", Sc3000Scancodes.RETROK_ESCAPE, weight = 1.2f, isAccentKey = true),
                    ScKeyDef("1", "!", '1'.code),
                    ScKeyDef("2", "@", '2'.code),
                    ScKeyDef("3", "#", '3'.code),
                    ScKeyDef("4", "$", '4'.code),
                    ScKeyDef("5", "%", '5'.code),
                    ScKeyDef("6", "^", '6'.code),
                    ScKeyDef("7", "&", '7'.code),
                    ScKeyDef("8", "*", '8'.code),
                    ScKeyDef("9", "(", '9'.code),
                    ScKeyDef("0", ")", '0'.code),
                    ScKeyDef("-", "_", Sc3000Scancodes.RETROK_MINUS),
                    ScKeyDef("BS", "", Sc3000Scancodes.RETROK_BACKSPACE, weight = 1.45f, isAccentKey = true),
                ),
                listOf(
                    ScKeyDef("TAB", "", Sc3000Scancodes.RETROK_TAB, weight = 1.25f, isAccentKey = true),
                    ScKeyDef("Q", "", 'q'.code),
                    ScKeyDef("W", "", 'w'.code),
                    ScKeyDef("E", "", 'e'.code),
                    ScKeyDef("R", "", 'r'.code),
                    ScKeyDef("T", "", 't'.code),
                    ScKeyDef("Y", "", 'y'.code),
                    ScKeyDef("U", "", 'u'.code),
                    ScKeyDef("I", "", 'i'.code),
                    ScKeyDef("O", "", 'o'.code),
                    ScKeyDef("P", "", 'p'.code),
                    ScKeyDef("\\", "|", Sc3000Scancodes.RETROK_BACKSLASH),
                    ScKeyDef("=", "+", Sc3000Scancodes.RETROK_EQUALS),
                ),
                listOf(
                    ScKeyDef("CTRL", "", Sc3000Scancodes.RETROK_LCTRL, weight = 1.4f, isStickyMod = true, isAccentKey = true),
                    ScKeyDef("A", "", 'a'.code),
                    ScKeyDef("S", "", 's'.code),
                    ScKeyDef("D", "", 'd'.code),
                    ScKeyDef("F", "", 'f'.code),
                    ScKeyDef("G", "", 'g'.code),
                    ScKeyDef("H", "", 'h'.code),
                    ScKeyDef("J", "", 'j'.code),
                    ScKeyDef("K", "", 'k'.code),
                    ScKeyDef("L", "", 'l'.code),
                    ScKeyDef(";", ":", Sc3000Scancodes.RETROK_SEMICOLON),
                    ScKeyDef("ENTER", "", Sc3000Scancodes.RETROK_RETURN, weight = 1.85f, isAccentKey = true),
                ),
                listOf(
                    ScKeyDef("SHIFT", "", Sc3000Scancodes.RETROK_LSHIFT, weight = 1.55f, isStickyMod = true, isAccentKey = true),
                    ScKeyDef("Z", "", 'z'.code),
                    ScKeyDef("X", "", 'x'.code),
                    ScKeyDef("C", "", 'c'.code),
                    ScKeyDef("V", "", 'v'.code),
                    ScKeyDef("B", "", 'b'.code),
                    ScKeyDef("N", "", 'n'.code),
                    ScKeyDef("M", "", 'm'.code),
                    ScKeyDef(",", "<", Sc3000Scancodes.RETROK_COMMA),
                    ScKeyDef(".", ">", Sc3000Scancodes.RETROK_PERIOD),
                    ScKeyDef("/", "?", Sc3000Scancodes.RETROK_SLASH),
                    ScKeyDef("\u25B2", "", Sc3000Scancodes.RETROK_UP, weight = 1.15f, isAccentKey = true),
                ),
                listOf(
                    ScKeyDef("ALT", "", Sc3000Scancodes.RETROK_LALT, weight = 1.3f, isStickyMod = true, isAccentKey = true),
                    ScKeyDef(":", "", Sc3000Scancodes.RETROK_COLON, weight = 0.95f),
                    ScKeyDef("DEL", "", Sc3000Scancodes.RETROK_DELETE, weight = 1.15f, isAccentKey = true),
                    ScKeyDef("SPACE", "", Sc3000Scancodes.RETROK_SPACE, weight = 4.2f),
                    ScKeyDef("\u25C0", "", Sc3000Scancodes.RETROK_LEFT, weight = 1.1f, isAccentKey = true),
                    ScKeyDef("\u25BC", "", Sc3000Scancodes.RETROK_DOWN, weight = 1.1f, isAccentKey = true),
                    ScKeyDef("\u25B6", "", Sc3000Scancodes.RETROK_RIGHT, weight = 1.1f, isAccentKey = true),
                ),
            )
        } else {
            listOf(
                listOf(
                    ScKeyDef("1", "!", '1'.code),
                    ScKeyDef("2", "\"", '2'.code),
                    ScKeyDef("3", "#", '3'.code),
                    ScKeyDef("4", "$", '4'.code),
                    ScKeyDef("5", "%", '5'.code),
                    ScKeyDef("6", "&", '6'.code),
                    ScKeyDef("7", "'", '7'.code),
                    ScKeyDef("8", "(", '8'.code),
                    ScKeyDef("9", ")", '9'.code),
                    ScKeyDef("0", "", '0'.code),
                    ScKeyDef("-", "=", Sc3000Scancodes.RETROK_MINUS),
                    ScKeyDef("^", "~", Sc3000Scancodes.RETROK_EQUALS),
                    ScKeyDef("DEL", "INS", Sc3000Scancodes.RETROK_BACKSPACE, weight = 1.35f, isAccentKey = true),
                ),
                listOf(
                    ScKeyDef("Q", "", 'q'.code),
                    ScKeyDef("W", "", 'w'.code),
                    ScKeyDef("E", "", 'e'.code),
                    ScKeyDef("R", "", 'r'.code),
                    ScKeyDef("T", "", 't'.code),
                    ScKeyDef("Y", "", 'y'.code),
                    ScKeyDef("U", "", 'u'.code),
                    ScKeyDef("I", "", 'i'.code),
                    ScKeyDef("O", "", 'o'.code),
                    ScKeyDef("P", "", 'p'.code),
                    ScKeyDef("@", "", Sc3000Scancodes.RETROK_AT),
                    ScKeyDef("[", "", Sc3000Scancodes.RETROK_LEFTBRACKET),
                    ScKeyDef("CLR", "HOME", Sc3000Scancodes.RETROK_HOME, weight = 1.35f, isAccentKey = true),
                ),
                listOf(
                    ScKeyDef("CTRL", "", Sc3000Scancodes.RETROK_LCTRL, weight = 1.35f, isStickyMod = true, isAccentKey = true),
                    ScKeyDef("A", "", 'a'.code),
                    ScKeyDef("S", "", 's'.code),
                    ScKeyDef("D", "", 'd'.code),
                    ScKeyDef("F", "", 'f'.code),
                    ScKeyDef("G", "", 'g'.code),
                    ScKeyDef("H", "", 'h'.code),
                    ScKeyDef("J", "", 'j'.code),
                    ScKeyDef("K", "", 'k'.code),
                    ScKeyDef("L", "", 'l'.code),
                    ScKeyDef(";", "+", Sc3000Scancodes.RETROK_SEMICOLON),
                    ScKeyDef(":", "*", Sc3000Scancodes.RETROK_COLON),
                    ScKeyDef("RET", "", Sc3000Scancodes.RETROK_RETURN, weight = 1.55f, isAccentKey = true),
                ),
                listOf(
                    ScKeyDef("SHIFT", "", Sc3000Scancodes.RETROK_LSHIFT, weight = 1.5f, isStickyMod = true, isAccentKey = true),
                    ScKeyDef("Z", "", 'z'.code),
                    ScKeyDef("X", "", 'x'.code),
                    ScKeyDef("C", "", 'c'.code),
                    ScKeyDef("V", "", 'v'.code),
                    ScKeyDef("B", "", 'b'.code),
                    ScKeyDef("N", "", 'n'.code),
                    ScKeyDef("M", "", 'm'.code),
                    ScKeyDef(",", "<", Sc3000Scancodes.RETROK_COMMA),
                    ScKeyDef(".", ">", Sc3000Scancodes.RETROK_PERIOD),
                    ScKeyDef("/", "?", Sc3000Scancodes.RETROK_SLASH),
                    ScKeyDef("\u25B2", "", Sc3000Scancodes.RETROK_UP, weight = 1.15f, isAccentKey = true),
                    ScKeyDef("BRK", "", Sc3000Scancodes.RETROK_ESCAPE, weight = 1.25f, isAccentKey = true),
                ),
                listOf(
                    ScKeyDef("FUNC", "", Sc3000Scancodes.RETROK_F1, weight = 1.3f, isStickyMod = true, isAccentKey = true),
                    ScKeyDef("GRPH", "", Sc3000Scancodes.RETROK_TAB, weight = 1.3f, isStickyMod = true, isAccentKey = true),
                    ScKeyDef("\"", "", '2'.code, weight = 0.85f, autoShift = true),
                    ScKeyDef("=", "", Sc3000Scancodes.RETROK_MINUS, weight = 0.85f, autoShift = true),
                    ScKeyDef("+", "", Sc3000Scancodes.RETROK_SEMICOLON, weight = 0.85f, autoShift = true),
                    ScKeyDef("*", "", Sc3000Scancodes.RETROK_COLON, weight = 0.85f, autoShift = true),
                    ScKeyDef("SPACE", "", Sc3000Scancodes.RETROK_SPACE, weight = 3.2f),
                    ScKeyDef("\u25C0", "", Sc3000Scancodes.RETROK_LEFT, weight = 1.05f, isAccentKey = true),
                    ScKeyDef("\u25BC", "", Sc3000Scancodes.RETROK_DOWN, weight = 1.05f, isAccentKey = true),
                    ScKeyDef("\u25B6", "", Sc3000Scancodes.RETROK_RIGHT, weight = 1.05f, isAccentKey = true),
                ),
            )
        }
    }

    val visibleRows = if (compactMode) listOf(allRows[0], allRows[2], allRows[4]) else allRows
    val wDp = with(density) { deckRect.width.coerceAtLeast(240f).toDp() }
    val hDp = with(density) { deckRect.height.coerceAtLeast(180f).toDp() }
    // Authentic natural keycap height matching STORM SPECTRUM (never stretched tall!)
    val keyHeight: Dp = remember(hDp, compactMode) {
        when {
            compactMode -> 32.dp
            hDp >= 300.dp -> 38.dp
            hDp >= 230.dp -> 34.dp
            else -> 29.dp
        }
    }

    // Anchor natural-height keyboard neatly inside deckRect (bottom-aligned, zero game overlap)
    Box(
        contentAlignment = Alignment.BottomCenter,
        modifier = Modifier
            .offset { IntOffset(deckRect.left.roundToInt(), deckRect.top.roundToInt()) }
            .size(wDp, hDp)
            .padding(horizontal = 4.dp, vertical = 4.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.verticalGradient(listOf(theme.chassisTop, theme.chassisBottom)))
                .border(1.2.dp, theme.borderCol.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val ev = awaitPointerEvent()
                            ev.changes.forEach { it.consume() }
                        }
                    }
                }
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            // Hardware Accent Ribbon + Title + Quick Macro Strip + Compact + Close
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .padding(horizontal = 2.dp),
            ) {
                HardwareAccentRibbon(colors = theme.ribbonColors, modifier = Modifier.width(28.dp).height(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(if (isTeraDrive) R.string.teradrive_keyboard_title else R.string.sc3000_keyboard_title),
                    color = theme.borderCol,
                    fontFamily = SpaceGrotesk,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
                    theme.quickMacros.forEach { macro ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(theme.keyTop)
                                .border(0.8.dp, theme.borderCol.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                                .clickable { typeMacro(macro) }
                                .padding(horizontal = 7.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = macro.trim(),
                                color = theme.subLegendText,
                                fontFamily = WatermelonMono,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                        }
                    }
                }
                Spacer(Modifier.width(5.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(theme.keyTop)
                        .border(0.8.dp, theme.borderCol.copy(alpha = 0.4f), RoundedCornerShape(7.dp))
                        .clickable { compactMode = !compactMode },
                ) {
                    Icon(
                        imageVector = if (compactMode) Icons.Filled.UnfoldMore else Icons.Filled.UnfoldLess,
                        contentDescription = stringResource(R.string.kbd_compact_toggle),
                        tint = theme.keyText,
                        modifier = Modifier.size(15.dp),
                    )
                }
                Spacer(Modifier.width(4.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(Color(0xFFEF4444).copy(alpha = 0.28f))
                        .border(0.8.dp, Color(0x88F87171), RoundedCornerShape(7.dp))
                        .clickable(onClick = onClose),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = null,
                        tint = Color(0xFFF87171),
                        modifier = Modifier.size(15.dp),
                    )
                }
            }

            // Sculpted hardware key rows (fixed authentic keycap height)
            visibleRows.forEach { rowKeys ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(keyHeight),
                ) {
                    rowKeys.forEach { keyDef ->
                        val isModActive = when (keyDef.scancode) {
                            Sc3000Scancodes.RETROK_LSHIFT -> shiftSticky
                            Sc3000Scancodes.RETROK_LCTRL -> ctrlSticky
                            Sc3000Scancodes.RETROK_F1 -> funcSticky
                            Sc3000Scancodes.RETROK_TAB, Sc3000Scancodes.RETROK_LALT -> graphSticky
                            else -> false
                        }
                        var pressed by remember(keyDef) { mutableStateOf(false) }
                        val lit = pressed || isModActive
                        val shownLabel = if (shiftSticky && keyDef.shiftLabel.isNotEmpty() && !keyDef.isStickyMod) {
                            keyDef.shiftLabel
                        } else {
                            keyDef.label
                        }
                        val capBrush = when {
                            lit -> Brush.verticalGradient(listOf(theme.borderCol.copy(alpha = 0.42f), theme.borderCol.copy(alpha = 0.20f)))
                            keyDef.isAccentKey -> Brush.verticalGradient(listOf(theme.keyAccentTop, theme.keyAccentBottom))
                            else -> Brush.verticalGradient(listOf(theme.keyTop, theme.keyBottom))
                        }

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(keyDef.weight)
                                .fillMaxSize()
                                .clip(RoundedCornerShape(6.dp))
                                .background(capBrush)
                                .border(
                                    width = if (lit) 1.3.dp else 0.8.dp,
                                    color = if (lit) theme.borderCol else Color(0x4094A3B8),
                                    shape = RoundedCornerShape(6.dp),
                                )
                                .pointerInput(keyDef, shiftSticky, ctrlSticky, funcSticky, graphSticky) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        down.consume()
                                        if (keyDef.isStickyMod) {
                                            when (keyDef.scancode) {
                                                Sc3000Scancodes.RETROK_LSHIFT -> {
                                                    shiftSticky = !shiftSticky
                                                    onKeyEvent(Sc3000Scancodes.RETROK_LSHIFT, shiftSticky)
                                                }
                                                Sc3000Scancodes.RETROK_LCTRL -> {
                                                    ctrlSticky = !ctrlSticky
                                                    onKeyEvent(Sc3000Scancodes.RETROK_LCTRL, ctrlSticky)
                                                }
                                                Sc3000Scancodes.RETROK_F1 -> {
                                                    funcSticky = !funcSticky
                                                    onKeyEvent(Sc3000Scancodes.RETROK_F1, funcSticky)
                                                }
                                                Sc3000Scancodes.RETROK_TAB, Sc3000Scancodes.RETROK_LALT -> {
                                                    graphSticky = !graphSticky
                                                    onKeyEvent(keyDef.scancode, graphSticky)
                                                }
                                            }
                                            return@awaitEachGesture
                                        }

                                        pressed = true
                                        if (keyDef.autoShift && !shiftSticky) {
                                            onKeyEvent(Sc3000Scancodes.RETROK_LSHIFT, true)
                                        }
                                        onKeyEvent(keyDef.scancode, true)
                                        while (true) {
                                            val ev = awaitPointerEvent()
                                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                            if (!ch.pressed) {
                                                ch.consume()
                                                break
                                            }
                                        }
                                        pressed = false
                                        onKeyEvent(keyDef.scancode, false)
                                        if (keyDef.autoShift && !shiftSticky) {
                                            onKeyEvent(Sc3000Scancodes.RETROK_LSHIFT, false)
                                        }
                                    }
                                },
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                if (keyDef.shiftLabel.isNotEmpty() && !shiftSticky && keyDef.label.length == 1) {
                                    Text(
                                        text = keyDef.shiftLabel,
                                        color = theme.subLegendText.copy(alpha = 0.85f),
                                        fontFamily = WatermelonMono,
                                        fontSize = 7.5.sp,
                                        lineHeight = 8.sp,
                                        maxLines = 1,
                                    )
                                }
                                Text(
                                    text = shownLabel,
                                    color = if (lit) Color.White else theme.keyText,
                                    fontFamily = WatermelonMono,
                                    fontSize = if (shownLabel.length <= 2) 11.sp else 8.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Clip,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HardwareAccentRibbon(colors: List<Color>, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val count = colors.size.coerceAtLeast(1)
        val sw = size.width / (count + 0.7f)
        val slant = size.height * 0.40f
        colors.forEachIndexed { idx, col ->
            val x0 = idx * sw
            val p = Path().apply {
                moveTo(x0, size.height)
                lineTo(x0 + sw * 0.86f, size.height)
                lineTo(x0 + sw * 0.86f + slant, 0f)
                lineTo(x0 + slant, 0f)
                close()
            }
            drawPath(p, col)
        }
    }
}
