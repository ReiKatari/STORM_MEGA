package com.stormmega.emulator.ui.emulator.skin

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntSize
import com.stormmega.emulator.model.ConsoleSystem
import com.stormmega.emulator.model.ScreenRectConfig
import com.stormmega.emulator.ui.emulator.overlay.PlayfieldLayoutSolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Computes game viewport Rect using the unified PlayfieldLayoutSolver so 3D skin,
 * bezel cutout, surface renderer, and virtual overlay share pixel-identical geometry.
 */
fun computeGameViewportRect(
    containerW: Int,
    containerH: Int,
    system: ConsoleSystem,
    skinId: MegaSkinId,
    aspectMode: Int,
    nativeW: Int,
    nativeH: Int,
    customScreen: ScreenRectConfig? = null,
    safeLeftPx: Float = 0f,
    safeTopPx: Float = 0f,
    safeRightPx: Float = 0f,
    safeBottomPx: Float = 0f,
    densityPx: Float = 2.75f,
    bezelCutout: BezelCutoutSpec? = null,
): Rect = PlayfieldLayoutSolver.solve(
    containerW = containerW,
    containerH = containerH,
    system = system,
    skinId = skinId,
    aspectMode = aspectMode,
    nativeW = nativeW,
    nativeH = nativeH,
    customScreen = customScreen,
    safeLeftPx = safeLeftPx,
    safeTopPx = safeTopPx,
    safeRightPx = safeRightPx,
    safeBottomPx = safeBottomPx,
    densityPx = densityPx,
    bezelCutout = bezelCutout,
).gameRect

/**
 * Offscreen-cached 3D Sega hardware console skin overlay with transparent screen cutout.
 * Renders asynchronously on Dispatchers.Default so frame delivery stays 60/120 FPS smooth.
 */
@Composable
fun ConsoleSkinOverlayView(
    skinId: MegaSkinId,
    screenRect: Rect,
    dimmingPercent: Int = 100,
    modifier: Modifier = Modifier,
) {
    if (skinId == MegaSkinId.NONE) return
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val dimFactor = dimmingPercent.coerceIn(30, 100) / 100f

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val wInt = constraints.maxWidth.coerceAtLeast(1)
        val hInt = constraints.maxHeight.coerceAtLeast(1)
        val isPortrait = hInt > wInt

        var cachedBitmap by remember { mutableStateOf<ImageBitmap?>(null) }

        LaunchedEffect(skinId, wInt, hInt, screenRect, dimFactor) {
            if (cachedBitmap != null) delay(35L)
            val built = withContext(Dispatchers.Default) {
                runCatching {
                    val bmp = ImageBitmap(wInt, hInt, ImageBitmapConfig.Argb8888)
                    val canvas = ComposeCanvas(bmp)
                    val scope = CanvasDrawScope()
                    val palette = resolveMegaSkinPalette(skinId)
                    val holePath = Path().apply {
                        addRoundRect(RoundRect(screenRect, CornerRadius(4f, 4f)))
                    }
                    scope.draw(density, layoutDirection, canvas, Size(wInt.toFloat(), hInt.toFloat())) {
                        clipPath(holePath, clipOp = ClipOp.Difference) {
                            drawMegaChassisShell(
                                palette = palette,
                                screenRect = screenRect,
                                w = wInt.toFloat(),
                                h = hInt.toFloat(),
                                isPortrait = isPortrait,
                                dimFactor = dimFactor,
                            )
                        }
                    }
                    bmp.prepareToDraw()
                    bmp
                }.getOrNull()
            }
            if (built != null) cachedBitmap = built
        }

        val activeBmp = cachedBitmap
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (activeBmp != null) {
                drawImage(
                    image = activeBmp,
                    dstSize = IntSize(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1)),
                )
            }
        }
    }
}

/**
 * Compact thumbnail preview of a Sega 3D console skin for ConsoleSkinPickerDialog.
 */
@Composable
fun ConsoleSkinMiniPreview(
    skinId: MegaSkinId,
    modifier: Modifier = Modifier,
) {
    val palette = remember(skinId) { resolveMegaSkinPalette(skinId) }
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (skinId == MegaSkinId.NONE) {
            drawRect(Color(0xFF101522))
            drawRect(
                color = Color(0xFF1E293B),
                topLeft = androidx.compose.ui.geometry.Offset(w * 0.14f, h * 0.14f),
                size = Size(w * 0.72f, h * 0.72f),
            )
            return@Canvas
        }
        val screenRect = Rect(w * 0.19f, h * 0.14f, w * 0.81f, h * 0.86f)
        drawMegaChassisShell(
            palette = palette,
            screenRect = screenRect,
            w = w,
            h = h,
            isPortrait = false,
            dimFactor = 1f,
        )
        drawRect(
            color = Color(0xFF0A0F1A),
            topLeft = screenRect.topLeft,
            size = screenRect.size,
        )
    }
}
