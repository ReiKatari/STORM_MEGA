package com.stormmega.emulator.ui.emulator.overlay

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormmega.emulator.R
import com.stormmega.emulator.ui.theme.SpaceGrotesk
import com.stormmega.emulator.ui.theme.WatermelonMono
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

val STORM_FF_SPEED_PRESETS: List<Float> = listOf(0.5f, 1.0f, 2.0f, 3.0f, 4.0f, 5.0f, 6.0f, 16.0f)
val STORM_FF_WHEEL_RADIUS_DP = 104.dp
const val STORM_FF_HUB_RATIO = 0.36f
const val STORM_FF_LONG_PRESS_MS = SPEED_HOLD_THRESHOLD_MS

fun formatFastForwardSpeedLabel(speed: Float, unlimitedLabel: String): String = when {
    speed <= 0f || speed >= 15.5f -> unlimitedLabel
    kotlin.math.abs(speed - 0.5f) < 0.08f -> "0.5x"
    speed % 1f == 0f -> "${speed.roundToInt()}x"
    else -> "${String.format(java.util.Locale.US, "%.1f", speed)}x"
}

fun findClosestFastForwardPresetIndex(speed: Float): Int {
    if (speed <= 0f || speed >= 15.5f) return STORM_FF_SPEED_PRESETS.lastIndex
    var bestIdx = 1
    var bestDiff = Float.MAX_VALUE
    STORM_FF_SPEED_PRESETS.forEachIndexed { idx, preset ->
        val d = kotlin.math.abs(preset - speed)
        if (d < bestDiff) {
            bestDiff = d
            bestIdx = idx
        }
    }
    return bestIdx
}

fun computeClampedRadialCenter(
    anchor: Offset,
    viewportW: Float,
    viewportH: Float,
    wheelRadiusPx: Float,
    safeLeftPx: Float,
    safeTopPx: Float,
    safeRightPx: Float,
    safeBottomPx: Float,
    marginPx: Float,
): Offset {
    val margin = wheelRadiusPx + marginPx
    val minX = (safeLeftPx + margin).coerceAtMost(viewportW * 0.5f)
    val maxX = (viewportW - safeRightPx - margin).coerceAtLeast(minX)
    val minY = (safeTopPx + margin).coerceAtMost(viewportH * 0.5f)
    val maxY = (viewportH - safeBottomPx - margin).coerceAtLeast(minY)
    return Offset(anchor.x.coerceIn(minX, maxX), anchor.y.coerceIn(minY, maxY))
}

fun resolveRadialSectorIndex(
    pointerInRoot: Offset,
    wheelCenterInRoot: Offset,
    wheelRadiusPx: Float,
): Int? {
    val dx = pointerInRoot.x - wheelCenterInRoot.x
    val dy = pointerInRoot.y - wheelCenterInRoot.y
    val dist = hypot(dx, dy)
    if (dist < wheelRadiusPx * STORM_FF_HUB_RATIO || dist > wheelRadiusPx * 1.45f) return null
    val sectorDeg = 360f / STORM_FF_SPEED_PRESETS.size.coerceAtLeast(1)
    val deg = ((atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI).toFloat() + 360f) % 360f
    // Sector 0 centered at -90 deg (270 deg), starts at -90 - sectorDeg/2 clockwise
    val shifted = (deg - (270f - sectorDeg * 0.5f) + 360f) % 360f
    return ((shifted / sectorDeg).toInt()).coerceIn(0, STORM_FF_SPEED_PRESETS.lastIndex)
}

@Stable
class StormFastForwardRadialState {
    var visible by mutableStateOf(false)
        private set
    var anchorCenter by mutableStateOf(Offset.Zero)
        private set
    var clampedCenter by mutableStateOf(Offset.Zero)
    var hoveredSector by mutableStateOf<Int?>(null)
        private set
    var dragModeActive by mutableStateOf(false)
        private set

    fun openFromLongPress(anchor: Offset) = openFromAnchor(anchor)

    fun openFromDoubleTap(anchor: Offset) = openFromAnchor(anchor)

    private fun openFromAnchor(anchor: Offset) {
        anchorCenter = anchor
        clampedCenter = anchor
        hoveredSector = null
        dragModeActive = true
        visible = true
    }

    fun updateDragPointer(pointerInRoot: Offset, wheelRadiusPx: Float, onTickHaptic: () -> Unit) {
        if (!visible) return
        val next = resolveRadialSectorIndex(pointerInRoot, clampedCenter, wheelRadiusPx)
        if (next != hoveredSector) {
            hoveredSector = next
            if (next != null) onTickHaptic()
        }
    }

    fun finishDragRelease(onSelectSpeed: (Float) -> Unit) {
        if (!visible) return
        val chosen = hoveredSector
        if (chosen != null && chosen in STORM_FF_SPEED_PRESETS.indices) {
            onSelectSpeed(STORM_FF_SPEED_PRESETS[chosen])
            dismiss()
        } else {
            // Keep open for tap-selection when user lifted finger inside hub
            dragModeActive = false
        }
    }

    fun dismiss() {
        visible = false
        hoveredSector = null
        dragModeActive = false
    }
}

/**
 * Gold-standard circular Fast-Forward speed pie wheel (1.5x, 2x, 3x, 4x, 6x, MAX).
 * Supports both press-hold-drag-release AND long-press-then-tap workflows with smart viewport clamping.
 */
@Composable
fun StormFastForwardRadialMenu(
    state: StormFastForwardRadialState,
    currentSpeed: Float,
    accentColor: Color,
    viewportW: Float,
    viewportH: Float,
    safeLeftPx: Float,
    safeTopPx: Float,
    safeRightPx: Float,
    safeBottomPx: Float,
    onSelectSpeed: (Float) -> Unit,
) {
    if (!state.visible) return
    val density = LocalDensity.current
    val wheelRadiusPx = with(density) { STORM_FF_WHEEL_RADIUS_DP.toPx() }
    val marginPx = with(density) { 16.dp.toPx() }
    val wheelCenter = computeClampedRadialCenter(
        anchor = state.anchorCenter,
        viewportW = viewportW,
        viewportH = viewportH,
        wheelRadiusPx = wheelRadiusPx,
        safeLeftPx = safeLeftPx,
        safeTopPx = safeTopPx,
        safeRightPx = safeRightPx,
        safeBottomPx = safeBottomPx,
        marginPx = marginPx,
    )
    state.clampedCenter = wheelCenter

    val unlimitedLabel = stringResource(R.string.ff_speed_unlimited)
    val menuTitle = stringResource(R.string.ff_speed_menu_title)
    val activePresetIdx = findClosestFastForwardPresetIndex(currentSpeed)

    val scaleAnim = remember { Animatable(0.55f) }
    val alphaAnim = remember { Animatable(0f) }
    LaunchedEffect(state.visible) {
        scaleAnim.snapTo(0.55f)
        alphaAnim.snapTo(0f)
        launch {
            scaleAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMedium),
            )
        }
        launch {
            alphaAnim.animateTo(1f, animationSpec = tween(160))
        }
    }

    val wheelDiameterDp = with(density) { (wheelRadiusPx * 2.16f).toDp() }
    val wheelHalfPx = wheelRadiusPx * 1.08f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(wheelCenter, wheelRadiusPx) {
                detectTapGestures { tapOffset ->
                    val hit = resolveRadialSectorIndex(tapOffset, wheelCenter, wheelRadiusPx)
                    if (hit != null) {
                        onSelectSpeed(STORM_FF_SPEED_PRESETS[hit])
                    }
                    state.dismiss()
                }
            },
    ) {
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        (wheelCenter.x - wheelHalfPx).roundToInt(),
                        (wheelCenter.y - wheelHalfPx).roundToInt(),
                    )
                }
                .size(wheelDiameterDp)
                .graphicsLayer {
                    scaleX = scaleAnim.value
                    scaleY = scaleAnim.value
                    alpha = alphaAnim.value
                },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width * 0.5f
                val cy = size.height * 0.5f
                val r = wheelRadiusPx
                val hubR = r * STORM_FF_HUB_RATIO
                val arcRectTopLeft = Offset(cx - r, cy - r)
                val arcRectSize = Size(r * 2f, r * 2f)

                // Dark translucent outer wheel shell
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0xF00B1120), Color(0xE8070B14)),
                        center = Offset(cx, cy),
                        radius = r,
                    ),
                    radius = r,
                    center = Offset(cx, cy),
                )

                // Uniform sectors across all FF presets
                val sectorDeg = 360f / STORM_FF_SPEED_PRESETS.size.coerceAtLeast(1)
                for (i in STORM_FF_SPEED_PRESETS.indices) {
                    val startAngle = -90f - sectorDeg * 0.5f + i * sectorDeg
                    val isHovered = state.hoveredSector == i
                    val isActive = activePresetIdx == i
                    if (isHovered || isActive) {
                        drawArc(
                            color = accentColor.copy(alpha = if (isHovered) 0.36f else 0.14f),
                            startAngle = startAngle,
                            sweepAngle = sectorDeg,
                            useCenter = true,
                            topLeft = arcRectTopLeft,
                            size = arcRectSize,
                        )
                    }
                    if (isHovered) {
                        drawArc(
                            color = accentColor,
                            startAngle = startAngle + 2f,
                            sweepAngle = sectorDeg - 4f,
                            useCenter = false,
                            topLeft = arcRectTopLeft,
                            size = arcRectSize,
                            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                        )
                    }
                    // Sector spoke divider
                    val rad = Math.toRadians(startAngle.toDouble())
                    drawLine(
                        color = Color.White.copy(alpha = 0.14f),
                        start = Offset(cx + hubR * cos(rad).toFloat(), cy + hubR * sin(rad).toFloat()),
                        end = Offset(cx + r * cos(rad).toFloat(), cy + r * sin(rad).toFloat()),
                        strokeWidth = 1.dp.toPx(),
                    )
                }

                // Wheel outer border
                drawCircle(
                    color = accentColor.copy(alpha = 0.52f),
                    radius = r,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.5.dp.toPx()),
                )

                // Center hub
                drawCircle(color = Color(0xFA0E1525), radius = hubR, center = Offset(cx, cy))
                drawCircle(
                    color = accentColor.copy(alpha = 0.72f),
                    radius = hubR,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.6.dp.toPx()),
                )
            }

            // Sector speed labels around 67% ring
            val labelSectorDeg = 360f / STORM_FF_SPEED_PRESETS.size.coerceAtLeast(1)
            STORM_FF_SPEED_PRESETS.forEachIndexed { i, preset ->
                val midDeg = -90f + i * labelSectorDeg
                val rad = Math.toRadians(midDeg.toDouble())
                val ringR = wheelRadiusPx * 0.67f
                val lx = wheelHalfPx + ringR * cos(rad).toFloat()
                val ly = wheelHalfPx + ringR * sin(rad).toFloat()
                val highlighted = state.hoveredSector == i || activePresetIdx == i
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .offset { IntOffset((lx - 26.dp.toPx()).roundToInt(), (ly - 14.dp.toPx()).roundToInt()) }
                        .size(52.dp, 28.dp),
                ) {
                    Text(
                        text = formatFastForwardSpeedLabel(preset, unlimitedLabel),
                        color = if (highlighted) Color.White else Color(0xFFCBD5E1),
                        fontFamily = WatermelonMono,
                        fontSize = if (state.hoveredSector == i) 14.sp else 12.5.sp,
                        fontWeight = if (highlighted) FontWeight.ExtraBold else FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }

            // Center hub title + live speed label (full localized word, zero abbreviations)
            val shownSpeed = state.hoveredSector?.let { STORM_FF_SPEED_PRESETS[it] } ?: currentSpeed
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.align(Alignment.Center),
            ) {
                androidx.compose.foundation.layout.Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = menuTitle,
                        color = accentColor,
                        fontFamily = SpaceGrotesk,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                    Text(
                        text = formatFastForwardSpeedLabel(shownSpeed, unlimitedLabel),
                        color = Color.White,
                        fontFamily = WatermelonMono,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
