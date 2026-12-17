package com.stormmega.emulator.ui.emulator.skin

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntSize
import com.stormmega.emulator.model.ConsoleSystem
import com.stormmega.emulator.model.SystemOverlayProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private data class LoadedBezelBundle(
    val bitmap: ImageBitmap? = null,
    val cutout: BezelCutoutSpec? = null,
    val ready: Boolean = false,
)

/**
 * Async-decoded 4K screen bezel overlay (MEGA-045):
 * - Decodes WebP/PNG on Dispatchers.IO via produceState with inSampleSize + LruCache.
 * - Composes into a single offscreen ImageBitmap on Dispatchers.Default with ClipOp.Difference
 *   so there is zero main-thread I/O and zero double overdraw over the game viewport.
 */
@Composable
fun ConsoleBezelOverlayView(
    system: ConsoleSystem,
    profile: SystemOverlayProfile,
    screenRect: Rect,
    modifier: Modifier = Modifier,
) {
    val style = SystemBezelStyle.fromKey(profile.bezelStyle)
    if (style == SystemBezelStyle.NONE) return

    val context = LocalContext.current
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val dimFactor = profile.bezelDimmingPercent.coerceIn(30, 100) / 100f

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val wInt = constraints.maxWidth.coerceAtLeast(1)
        val hInt = constraints.maxHeight.coerceAtLeast(1)
        val isPortrait = hInt > wInt

        val loaded by produceState(
            initialValue = LoadedBezelBundle(),
            key1 = system,
            key2 = style,
            key3 = "${isPortrait}_${profile.customBezelPath}_${wInt}x$hInt",
        ) {
            value = withContext(Dispatchers.IO) {
                if (style == SystemBezelStyle.CUSTOM) {
                    val bmp = BezelRepository.loadScaledBitmap(profile.customBezelPath, wInt, hInt)
                    LoadedBezelBundle(bitmap = bmp, cutout = null, ready = true)
                } else {
                    val bmp = BezelRepository.loadStudioBezelBitmap(context, style.key, isPortrait, wInt, hInt, system = system)
                    val cutout = BezelRepository.getCutoutSpec(context, style.key)
                    LoadedBezelBundle(bitmap = bmp, cutout = cutout, ready = true)
                }
            }
        }

        var composedBitmap by remember { mutableStateOf<ImageBitmap?>(null) }

        LaunchedEffect(loaded, system, style, wInt, hInt, screenRect) {
            if (!loaded.ready) return@LaunchedEffect
            if (composedBitmap != null) delay(45L)
            val built = withContext(Dispatchers.Default) {
                runCatching {
                    val outBmp = ImageBitmap(wInt, hInt, ImageBitmapConfig.Argb8888)
                    val canvas = ComposeCanvas(outBmp)
                    val scope = CanvasDrawScope()
                    val holePath = Path().apply {
                        addRoundRect(RoundRect(screenRect, CornerRadius(6f, 6f)))
                    }
                    scope.draw(density, layoutDirection, canvas, Size(wInt.toFloat(), hInt.toFloat())) {
                        clipPath(holePath, clipOp = ClipOp.Difference) {
                            val srcBmp = loaded.bitmap
                            if (srcBmp != null) {
                                drawStudioImageBezelFrame(
                                    bmp = srcBmp,
                                    screenRect = screenRect,
                                    cw = wInt,
                                    ch = hInt,
                                    cutout = loaded.cutout,
                                )
                            } else {
                                val fallback = if (style == SystemBezelStyle.CUSTOM) SystemBezelStyle.HARDWARE_ART else style
                                drawProceduralBezelArtwork(system, fallback, screenRect, wInt.toFloat(), hInt.toFloat())
                            }
                            drawBezelInnerFrame(screenRect)
                        }
                    }
                    outBmp.prepareToDraw()
                    outBmp
                }.getOrNull()
            }
            if (built != null) composedBitmap = built
        }

        val activeBmp = composedBitmap
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (activeBmp != null) {
                drawImage(
                    image = activeBmp,
                    dstSize = IntSize(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1)),
                    alpha = dimFactor,
                )
            }
        }
    }
}

/**
 * Async-decoded compact thumbnail preview for BezelPickerDialog (zero main-thread decoding).
 */
@Composable
fun BezelMiniPreview(
    system: ConsoleSystem,
    style: SystemBezelStyle,
    customPath: String = "",
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current

    BoxWithConstraints(modifier = modifier) {
        val wPx = with(density) { maxWidth.toPx() }.roundToInt().coerceAtLeast(96)
        val hPx = with(density) { maxHeight.toPx() }.roundToInt().coerceAtLeast(54)

        val thumb by produceState<ImageBitmap?>(
            initialValue = null,
            key1 = system,
            key2 = style,
            key3 = "${customPath}_${wPx}x$hPx",
        ) {
            value = withContext(Dispatchers.IO) {
                if (style == SystemBezelStyle.NONE) return@withContext null
                val src = if (style == SystemBezelStyle.CUSTOM) {
                    BezelRepository.loadScaledBitmap(customPath, wPx * 2, hPx * 2)
                } else {
                    BezelRepository.loadStudioBezelBitmap(context, style.key, false, wPx * 2, hPx * 2, system = system)
                }
                val cutout = BezelRepository.getCutoutSpec(context, style.key)
                runCatching {
                    val bmp = ImageBitmap(wPx, hPx, ImageBitmapConfig.Argb8888)
                    val canvas = ComposeCanvas(bmp)
                    val scope = CanvasDrawScope()
                    val rect = Rect(wPx * 0.20f, hPx * 0.08f, wPx * 0.80f, hPx * 0.92f)
                    val hole = Path().apply { addRoundRect(RoundRect(rect, CornerRadius(4f, 4f))) }
                    scope.draw(density, layoutDirection, canvas, Size(wPx.toFloat(), hPx.toFloat())) {
                        drawRect(Color(0xFF0A0F1A))
                        clipPath(hole, clipOp = ClipOp.Difference) {
                            if (src != null) {
                                drawStudioImageBezelFrame(src, rect, wPx, hPx, cutout)
                            } else {
                                drawProceduralBezelArtwork(system, style, rect, wPx.toFloat(), hPx.toFloat())
                            }
                            drawBezelInnerFrame(rect)
                        }
                    }
                    bmp.prepareToDraw()
                    bmp
                }.getOrNull()
            }
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val active = thumb
            if (active != null) {
                drawImage(
                    image = active,
                    dstSize = IntSize(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1)),
                )
            } else {
                drawRect(Color(0xFF101522))
                val r = Rect(size.width * 0.16f, size.height * 0.12f, size.width * 0.84f, size.height * 0.88f)
                drawRect(Color(0xFF1E293B), topLeft = r.topLeft, size = r.size)
            }
        }
    }
}
