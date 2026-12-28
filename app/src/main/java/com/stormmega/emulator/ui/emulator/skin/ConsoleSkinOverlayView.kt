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
import androidx.compose.ui.unit.IntOffset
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

    data class Skin3DCutout(
        val left: Float = 0.0597f,
        val top: Float = 0.1125f,
        val right: Float = 0.9403f,
        val bottom: Float = 0.41f,
    )

    private data class ManifestEntry(
        val portraitAsset: String,
        val landscapeAsset: String,
        val portraitCutout: Skin3DCutout,
        val landscapeCutout: Skin3DCutout,
    )

    private val skinCache = object : LruCache<String, ImageBitmap>(18 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap): Int =
            (value.width * value.height * 4).coerceAtLeast(1)
    }

    @Volatile
    private var manifestEntries: Map<String, ManifestEntry>? = null

    private fun parseCutout(arr: org.json.JSONArray?, dl: Double, dt: Double, dr: Double, db: Double): Skin3DCutout {
        val c0 = if (arr != null && arr.length() > 0) arr.optJSONObject(0) else null
        return Skin3DCutout(
            left = (c0?.optDouble("left", dl) ?: dl).toFloat().coerceIn(0.01f, 0.45f),
            top = (c0?.optDouble("top", dt) ?: dt).toFloat().coerceIn(0.01f, 0.45f),
            right = (c0?.optDouble("right", dr) ?: dr).toFloat().coerceIn(0.55f, 0.99f),
            bottom = (c0?.optDouble("bottom", db) ?: db).toFloat().coerceIn(0.25f, 0.98f),
        )
    }

    private fun getManifestEntries(context: Context): Map<String, ManifestEntry> {
        manifestEntries?.let { return it }
        synchronized(this) {
            manifestEntries?.let { return it }
            val parsed = runCatching {
                val raw = context.assets.open("skins3d/skins3d_manifest.json").bufferedReader().use { it.readText() }
                val root = JSONObject(raw)
                val arr = root.optJSONArray("skins") ?: return@runCatching emptyMap()
                val map = HashMap<String, ManifestEntry>(arr.length())
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val plat = obj.optString("platform").trim().lowercase()
                    val style = obj.optString("style").trim().lowercase()
                    if (plat.isEmpty() || style.isEmpty()) continue
                    val portraitFile = obj.optString("portraitAssetFile", obj.optString("portraitFile", "$plat/$style.webp")).trim()
                    val landscapeFile = obj.optString("landscapeAssetFile", obj.optString("file", "${plat}/${style}_landscape.webp")).trim()
                    map["${plat}__${style}"] = ManifestEntry(
                        portraitAsset = "skins3d/$portraitFile",
                        landscapeAsset = "skins3d/$landscapeFile",
                        portraitCutout = parseCutout(obj.optJSONArray("cutouts"), 0.0597, 0.1125, 0.9403, 0.41),
                        landscapeCutout = parseCutout(obj.optJSONArray("landscapeCutouts"), 0.185, 0.08, 0.815, 0.92),
                    )
                }
                map.toMap()
            }.getOrDefault(emptyMap())
            manifestEntries = parsed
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

    fun getCutout(context: Context, system: ConsoleSystem?, skinId: MegaSkinId, isLandscape: Boolean = false): Skin3DCutout {
        val targetSys = skinId.system ?: system ?: ConsoleSystem.GENESIS
        val entry = getManifestEntries(context)["${targetSys.name.lowercase()}__${resolveStyleKey(skinId)}"]
        return if (isLandscape) {
            entry?.landscapeCutout ?: Skin3DCutout(0.185f, 0.08f, 0.815f, 0.92f)
        } else {
            entry?.portraitCutout ?: Skin3DCutout()
        }
    }

    fun loadPortrait3DSkinBitmap(
        context: Context,
        system: ConsoleSystem?,
        skinId: MegaSkinId,
        maxW: Int,
        maxH: Int,
        isLandscape: Boolean = false,
    ): ImageBitmap? {
        if (skinId == MegaSkinId.NONE) return null
        val targetSys = skinId.system ?: system ?: ConsoleSystem.GENESIS
        val platKey = targetSys.name.lowercase()
        val styleKey = resolveStyleKey(skinId)
        val orient = if (isLandscape) "L" else "P"
        val cacheKey = "${platKey}_${styleKey}_${orient}_${maxW.coerceAtLeast(64)}x${maxH.coerceAtLeast(64)}"
        skinCache.get(cacheKey)?.let { return it }

        val entry = getManifestEntries(context)["${platKey}__${styleKey}"]
        val candidates = if (isLandscape) {
            listOfNotNull(
                entry?.landscapeAsset,
                "skins3d/${platKey}/${styleKey}_landscape.webp",
                entry?.portraitAsset,
                "skins3d/${platKey}/${styleKey}.webp",
            ).distinct()
        } else {
            listOfNotNull(
                entry?.portraitAsset,
                "skins3d/${platKey}/${styleKey}.webp",
            ).distinct()
        }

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
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSkin3DWebpFrame(
    bmp: ImageBitmap,
    cw: Int,
    ch: Int,
    screenRect: Rect,
    cutout: Skin3DRepository.Skin3DCutout,
) {
    val bw = bmp.width.coerceAtLeast(4)
    val bh = bmp.height.coerceAtLeast(4)
    val cutL = cutout.left.coerceIn(0.01f, 0.45f)
    val cutR = cutout.right.coerceIn(0.55f, 0.99f)
    val cutT = cutout.top.coerceIn(0.01f, 0.45f)
    val cutB = cutout.bottom.coerceIn(0.25f, 0.98f)
    val srcCutL = (bw * cutL).roundToInt().coerceIn(4, bw / 2 - 4)
    val srcCutR = (bw * cutR).roundToInt().coerceIn(bw / 2 + 4, bw - 4)
    val srcCutT = (bh * cutT).roundToInt().coerceIn(4, bh / 2)
    val srcCutB = (bh * cutB).roundToInt().coerceIn(srcCutT + 4, bh - 4)
    val dstL = screenRect.left.roundToInt().coerceIn(0, cw)
    val dstR = screenRect.right.roundToInt().coerceIn(dstL, cw)
    val dstT = screenRect.top.roundToInt().coerceIn(0, ch)
    val dstB = screenRect.bottom.roundToInt().coerceIn(dstT, ch)
    val dstRW = (cw - dstR).coerceAtLeast(0)
    val dstBH = (ch - dstB).coerceAtLeast(0)
    val midDW = (dstR - dstL).coerceAtLeast(0)
    val midSW = (srcCutR - srcCutL).coerceAtLeast(1)
    val midDH = (dstB - dstT).coerceAtLeast(0)
    val midSH = (srcCutB - srcCutT).coerceAtLeast(1)
    drawRect(color = Color(0xFF06080E), size = Size(cw.toFloat(), ch.toFloat()))
    if (dstL > 0 && dstT > 0) drawImage(bmp, IntOffset.Zero, IntSize(srcCutL, srcCutT), IntOffset.Zero, IntSize(dstL, dstT))
    if (midDW > 0 && dstT > 0) drawImage(bmp, IntOffset(srcCutL, 0), IntSize(midSW, srcCutT), IntOffset(dstL, 0), IntSize(midDW, dstT))
    if (dstRW > 0 && dstT > 0) drawImage(bmp, IntOffset(srcCutR, 0), IntSize((bw - srcCutR).coerceAtLeast(1), srcCutT), IntOffset(dstR, 0), IntSize(dstRW, dstT))
    if (dstL > 0 && midDH > 0) drawImage(bmp, IntOffset(0, srcCutT), IntSize(srcCutL, midSH), IntOffset(0, dstT), IntSize(dstL, midDH))
    if (dstRW > 0 && midDH > 0) drawImage(bmp, IntOffset(srcCutR, srcCutT), IntSize((bw - srcCutR).coerceAtLeast(1), midSH), IntOffset(dstR, dstT), IntSize(dstRW, midDH))
    if (dstL > 0 && dstBH > 0) drawImage(bmp, IntOffset(0, srcCutB), IntSize(srcCutL, (bh - srcCutB).coerceAtLeast(1)), IntOffset(0, dstB), IntSize(dstL, dstBH))
    if (midDW > 0 && dstBH > 0) drawImage(bmp, IntOffset(srcCutL, srcCutB), IntSize(midSW, (bh - srcCutB).coerceAtLeast(1)), IntOffset(dstL, dstB), IntSize(midDW, dstBH))
    if (dstRW > 0 && dstBH > 0) drawImage(bmp, IntOffset(srcCutR, srcCutB), IntSize((bw - srcCutR).coerceAtLeast(1), (bh - srcCutB).coerceAtLeast(1)), IntOffset(dstR, dstB), IntSize(dstRW, dstBH))
}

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

        val isLandscape = wInt > hInt
        val webpSkin by produceState<Pair<ImageBitmap?, Skin3DRepository.Skin3DCutout>?>(
            initialValue = null,
            key1 = skinId,
            key2 = system,
            key3 = "${isLandscape}_${wInt}x$hInt",
        ) {
            value = withContext(Dispatchers.IO) {
                val bmp = Skin3DRepository.loadPortrait3DSkinBitmap(context, system, skinId, wInt, hInt, isLandscape)
                val cut = Skin3DRepository.getCutout(context, system, skinId, isLandscape)
                bmp to cut
            }
        }

        val activeWebp = webpSkin?.first
        val activeCutout = webpSkin?.second ?: Skin3DRepository.Skin3DCutout()
        if (activeWebp != null) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val holePath = Path().apply {
                    addRoundRect(RoundRect(screenRect, CornerRadius(6f, 6f)))
                }
                clipPath(holePath, clipOp = ClipOp.Difference) {
                    drawSkin3DWebpFrame(activeWebp, wInt, hInt, screenRect, activeCutout)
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
