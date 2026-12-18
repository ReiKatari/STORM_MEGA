package com.stormmega.emulator.ui.emulator.skin

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntSize
import com.stormmega.emulator.model.ConsoleSystem
import com.stormmega.emulator.model.ScreenRectConfig
import com.stormmega.emulator.ui.emulator.overlay.PlayfieldLayoutSolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import kotlin.math.roundToInt

/**
 * LRU-cached loader for photorealistic 3D Portrait WebP console skins under assets/skins3d/.
 * Falls back cleanly to null when an asset is missing so procedural shells render seamlessly.
 */
internal object Skin3DRepository {
    private val STYLES = listOf(
        "classic_3d",
        "pearl_white_3d",
        "cobalt_matte_3d",
        "obsidian_3d",
        "atomic_smoke_3d",
    )

    private val skinCache = object : LruCache<String, ImageBitmap>(18 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap): Int =
            (value.width * value.height * 4).coerceAtLeast(1)
    }

    @Volatile
    private var manifestPaths: Map<String, String>? = null

    private fun getManifestPaths(context: Context): Map<String, String> {
        manifestPaths?.let { return it }
        synchronized(this) {
            manifestPaths?.let { return it }
            val parsed = runCatching {
                val raw = context.assets.open("skins3d/skins3d_manifest.json").bufferedReader().use { it.readText() }
                val root = JSONObject(raw)
                val arr = root.optJSONArray("skins") ?: return@runCatching emptyMap()
                val map = HashMap<String, String>(arr.length())
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val plat = obj.optString("platform").trim().lowercase()
                    val style = obj.optString("style").trim().lowercase()
                    val assetFile = obj.optString("assetFile").trim()
                    if (plat.isNotEmpty() && style.isNotEmpty() && assetFile.isNotEmpty()) {
                        map["${plat}__${style}"] = "skins3d/$assetFile"
                    }
                }
                map.toMap()
            }.getOrDefault(emptyMap())
            manifestPaths = parsed
            return parsed
        }
    }

    fun resolveStyleKey(skinId: MegaSkinId): String {
        val k = skinId.key.lowercase()
        return when {
            k.contains("pearl") || k.contains("white") || k.contains("ivory") || k.contains("silver") -> "pearl_white_3d"
            k.contains("cobalt") || k.contains("blue") || k.contains("cyan") || k.contains("teal") || k.contains("aurora") -> "cobalt_matte_3d"
            k.contains("obsidian") || k.contains("black") || k.contains("carbon") || k.contains("charcoal") || k.contains("matte") -> "obsidian_3d"
            k.contains("smoke") || k.contains("clear") || k.contains("ice") || k.contains("purple") || k.contains("amber") || k.contains("neon") -> "atomic_smoke_3d"
            k.contains("classic") || k.contains("model1") || k.contains("gold") -> "classic_3d"
            else -> {
                val list = skinId.system?.let { MegaSkinId.forSystem(it) }.orEmpty()
                val idx = list.indexOf(skinId).coerceAtLeast(0)
                STYLES[idx % STYLES.size]
            }
        }
    }

    fun loadPortrait3DSkinBitmap(
        context: Context,
        system: ConsoleSystem?,
        skinId: MegaSkinId,
        maxW: Int,
        maxH: Int,
    ): ImageBitmap? {
        if (skinId == MegaSkinId.NONE) return null
        val targetSys = skinId.system ?: system ?: ConsoleSystem.GENESIS
        val platKey = targetSys.name.lowercase()
        val styleKey = resolveStyleKey(skinId)
        val cacheKey = "${platKey}_${styleKey}_${maxW.coerceAtLeast(64)}x${maxH.coerceAtLeast(64)}"
        skinCache.get(cacheKey)?.let { return it }

        val manifest = getManifestPaths(context)
        val candidates = listOfNotNull(
            manifest["${platKey}__${styleKey}"],
            "skins3d/${platKey}/${styleKey}.webp",
        ).distinct()

        for (rel in candidates) {
            val bmp = runCatching {
                context.assets.open(rel).use { stream ->
                    val bytes = stream.readBytes()
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                    val targetMax = maxOf(maxW, maxH).coerceIn(256, 2400)
                    var sample = 1
                    while ((bounds.outWidth / sample) > targetMax || (bounds.outHeight / sample) > targetMax) {
                        sample *= 2
                    }
                    val opts = BitmapFactory.Options().apply {
                        inSampleSize = sample
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap()
                }
            }.getOrNull()
            if (bmp != null) {
                skinCache.put(cacheKey, bmp)
                return bmp
            }
        }
        return null
    }
}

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
 * Prefers photorealistic 3D Portrait WebP from assets/skins3d/ when present and falls back
 * gracefully to procedural 3D hardware chassis rendering.
 */
@Composable
fun ConsoleSkinOverlayView(
    skinId: MegaSkinId,
    screenRect: Rect,
    dimmingPercent: Int = 100,
    modifier: Modifier = Modifier,
    system: ConsoleSystem? = skinId.system,
) {
    if (skinId == MegaSkinId.NONE) return
    val context = LocalContext.current
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val dimFactor = dimmingPercent.coerceIn(30, 100) / 100f
    val dimAlpha = (1f - dimFactor).coerceIn(0f, 0.70f)

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val wInt = constraints.maxWidth.coerceAtLeast(1)
        val hInt = constraints.maxHeight.coerceAtLeast(1)
        val isPortrait = hInt > wInt

        val webpSkin by produceState<ImageBitmap?>(
            initialValue = null,
            key1 = skinId,
            key2 = system,
            key3 = "${isPortrait}_${wInt}x$hInt",
        ) {
            value = if (isPortrait) {
                withContext(Dispatchers.IO) {
                    Skin3DRepository.loadPortrait3DSkinBitmap(context, system, skinId, wInt, hInt)
                }
            } else {
                null
            }
        }

        val activeWebp = webpSkin
        if (activeWebp != null) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val holePath = Path().apply {
                    addRoundRect(RoundRect(screenRect, CornerRadius(6f, 6f)))
                }
                clipPath(holePath, clipOp = ClipOp.Difference) {
                    drawImage(
                        image = activeWebp,
                        dstSize = IntSize(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1)),
                    )
                    if (dimAlpha > 0.01f) {
                        drawRect(Color.Black.copy(alpha = dimAlpha * 0.72f))
                    }
                }
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.85f),
                    topLeft = Offset(screenRect.left - 2.5f, screenRect.top - 2.5f),
                    size = Size(screenRect.width + 5f, screenRect.height + 5f),
                    cornerRadius = CornerRadius(8f, 8f),
                    style = Stroke(width = 3.5f),
                )
            }
            return@BoxWithConstraints
        }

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
 * Shows real 3D WebP preview when present and falls back cleanly to procedural rendering.
 */
@Composable
fun ConsoleSkinMiniPreview(
    skinId: MegaSkinId,
    modifier: Modifier = Modifier,
    system: ConsoleSystem? = skinId.system,
) {
    val context = LocalContext.current
    val palette = remember(skinId) { resolveMegaSkinPalette(skinId) }
    val webpPreview by produceState<ImageBitmap?>(initialValue = null, skinId, system) {
        value = if (skinId == MegaSkinId.NONE) null else withContext(Dispatchers.IO) {
            Skin3DRepository.loadPortrait3DSkinBitmap(context, system, skinId, 320, 480)
        }
    }
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (skinId == MegaSkinId.NONE) {
            drawRect(Color(0xFF101522))
            drawRect(
                color = Color(0xFF1E293B),
                topLeft = Offset(w * 0.14f, h * 0.14f),
                size = Size(w * 0.72f, h * 0.72f),
            )
            return@Canvas
        }
        val bmp = webpPreview
        if (bmp != null) {
            val screenRect = Rect(w * 0.08f, h * 0.12f, w * 0.92f, h * 0.42f)
            val holePath = Path().apply { addRoundRect(RoundRect(screenRect, CornerRadius(4f, 4f))) }
            clipPath(holePath, clipOp = ClipOp.Difference) {
                drawImage(bmp, dstSize = IntSize(w.roundToInt().coerceAtLeast(1), h.roundToInt().coerceAtLeast(1)))
            }
            drawRect(
                color = Color(0xFF0A0F1A),
                topLeft = screenRect.topLeft,
                size = screenRect.size,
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
