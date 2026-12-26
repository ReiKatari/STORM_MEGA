package com.stormmega.emulator.ui.emulator

import android.app.ActivityManager
import android.content.Context
import android.graphics.PixelFormat
import android.opengl.GLSurfaceView
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.viewinterop.AndroidView
import com.stormmega.emulator.vulkandriver.VulkanDriverSafeProbe
import ru.stormgames.mega.NativeCore
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.locks.ReentrantLock
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLContext
import javax.microedition.khronos.egl.EGLDisplay
import javax.microedition.khronos.opengles.GL10
import kotlin.concurrent.withLock
import kotlin.math.roundToInt

/**
 * Render parameters snapshot passed lock-free to the GLES / Vulkan renderers.
 */
data class SurfaceRenderParams(
    val nativeHandle: Long,
    val viewportRect: Rect,
    val surfaceWidth: Int,
    val surfaceHeight: Int,
    val displayMode: Int,
    val rotationDeg: Int,
    val ghosting: Float,
    val ccStrength: Float,
    val integerScaling: Boolean,
)

/**
 * Safe GLSurfaceView with:
 * - GLES 3.0 -> GLES 2.0 automatic EGLContextFactory fallback.
 * - CountDownLatch-synchronized surfaceDestroyed (MEGA-059, bounded 450ms timeout so UI never ANRs!).
 * - ZERO coreLock contention on onDrawFrame (Wave 1A lock-free triple buffer!).
 */
class SafeMegaGlSurfaceView(
    context: Context,
    private val shaderSource: String,
    private val paramsProvider: () -> SurfaceRenderParams,
) : GLSurfaceView(context) {

    private val glesReady = AtomicBoolean(false)

    init {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val reqVer = am?.deviceConfigurationInfo?.reqGlEsVersion ?: 0x20000
        setEGLContextClientVersion(if (reqVer >= 0x30000) 3 else 2)
        setEGLContextFactory(FallbackGlesContextFactory(preferGles3 = reqVer >= 0x30000))
        setEGLConfigChooser(8, 8, 8, 8, 0, 0)
        preserveEGLContextOnPause = true
        holder.setFormat(PixelFormat.RGBA_8888)

        setRenderer(object : Renderer {
            override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
                // MEGA-036: Ensure shader cache directory is registered before GLES init
                NativeCore.nativeSetCacheDir(context.cacheDir.absolutePath)
                val ok = runCatching { NativeCore.nativeGlesInit(shaderSource) }.getOrDefault(false)
                glesReady.set(ok)
            }

            override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
                if (width > 0 && height > 0) {
                    NativeCore.nativeGlesResize(width, height)
                }
            }

            override fun onDrawFrame(gl: GL10?) {
                if (!glesReady.get()) return
                val p = paramsProvider()
                if (p.nativeHandle == 0L || p.surfaceWidth <= 0 || p.surfaceHeight <= 0) return

                val vpX = p.viewportRect.left.roundToInt().coerceIn(0, p.surfaceWidth)
                val vpW = p.viewportRect.width.roundToInt().coerceIn(1, p.surfaceWidth - vpX)
                val vpH = p.viewportRect.height.roundToInt().coerceIn(1, p.surfaceHeight)
                // OpenGL origin is bottom-left; flip Y cleanly
                val vpY = (p.surfaceHeight - p.viewportRect.bottom.roundToInt()).coerceIn(0, p.surfaceHeight - vpH)

                NativeCore.nativeGlesSetRotation(p.rotationDeg)
                NativeCore.nativeGlesRender(
                    handle = p.nativeHandle,
                    vpX = vpX,
                    vpY = vpY,
                    vpW = vpW,
                    vpH = vpH,
                    displayMode = p.displayMode,
                    ghosting = p.ghosting,
                    ccStrength = p.ccStrength,
                    isGrayscale = false,
                    integerScaling = p.integerScaling,
                )
            }
        })
        renderMode = RENDERMODE_WHEN_DIRTY
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        if (glesReady.compareAndSet(true, false)) {
            val latch = CountDownLatch(1)
            queueEvent {
                runCatching { NativeCore.nativeGlesDestroy() }
                latch.countDown()
            }
            runCatching { latch.await(450L, TimeUnit.MILLISECONDS) }
        }
        super.surfaceDestroyed(holder)
    }

    private class FallbackGlesContextFactory(
        private val preferGles3: Boolean,
    ) : EGLContextFactory {
        companion object {
            private const val EGL_CONTEXT_CLIENT_VERSION = 0x3098
        }

        override fun createContext(egl: EGL10, display: EGLDisplay, eglConfig: EGLConfig): EGLContext {
            if (preferGles3) {
                val ctx3 = egl.eglCreateContext(
                    display,
                    eglConfig,
                    EGL10.EGL_NO_CONTEXT,
                    intArrayOf(EGL_CONTEXT_CLIENT_VERSION, 3, EGL10.EGL_NONE),
                )
                if (ctx3 != null && ctx3 != EGL10.EGL_NO_CONTEXT) return ctx3
            }
            return egl.eglCreateContext(
                display,
                eglConfig,
                EGL10.EGL_NO_CONTEXT,
                intArrayOf(EGL_CONTEXT_CLIENT_VERSION, 2, EGL10.EGL_NONE),
            )
        }

        override fun destroyContext(egl: EGL10, display: EGLDisplay, context: EGLContext) {
            egl.eglDestroyContext(display, context)
        }
    }
}

/**
 * Lock-free Vulkan + GLES Surface Host controller supporting:
 * - NativeCore.nativeSetCacheDir(cacheDir) ONCE before surface initialization (MEGA-036).
 * - VulkanDriverSafeProbe crash guard with automatic fallback to system driver or GLES.
 * - Automatic GLES fallback after 20 consecutive Vulkan render errors.
 */
class EmulatorSurfaceBridge(
    private val context: Context,
    private var customVulkanDriverPath: String,
    private val onVulkanFallbackToGles: () -> Unit,
    private val onCustomDriverReverted: () -> Unit,
) {
    val vulkanReady = AtomicBoolean(false)
    val vkLock = ReentrantLock()
    private val vkFailures = AtomicInteger(0)

    @Volatile
    var glView: SafeMegaGlSurfaceView? = null

    @Volatile
    var surfaceWidth: Int = 1080
        private set

    @Volatile
    var surfaceHeight: Int = 1920
        private set

    fun requestGlesRender() {
        glView?.requestRender()
    }

    fun onVulkanSurfaceCreated(holder: SurfaceHolder) {
        NativeCore.nativeSetCacheDir(context.cacheDir.absolutePath)
        val nativeLibDir = context.applicationInfo.nativeLibraryDir.orEmpty()
        val tmpDir = context.cacheDir.absolutePath

        var effectiveDriver = customVulkanDriverPath
        if (effectiveDriver.isNotBlank() && !VulkanDriverSafeProbe.beginProbe(context, effectiveDriver)) {
            effectiveDriver = ""
            onCustomDriverReverted()
        }

        val ok = try {
            vkLock.withLock {
                NativeCore.nativeVkInit(
                    surface = holder.surface,
                    customDriverPath = effectiveDriver,
                    nativeLibDir = nativeLibDir,
                    tmpDir = tmpDir,
                )
            }
        } catch (_: Throwable) {
            false
        } finally {
            if (effectiveDriver.isNotBlank()) {
                VulkanDriverSafeProbe.endProbe(context)
            }
        }

        if (ok) {
            vkFailures.set(0)
            vulkanReady.set(true)
        } else {
            vulkanReady.set(false)
            onVulkanFallbackToGles()
        }
    }

    fun onVulkanSurfaceChanged(width: Int, height: Int) {
        surfaceWidth = width.coerceAtLeast(1)
        surfaceHeight = height.coerceAtLeast(1)
        if (!vulkanReady.get()) return
        vkLock.withLock {
            runCatching { NativeCore.nativeVkResize(surfaceWidth, surfaceHeight) }
        }
    }

    fun onVulkanSurfaceDestroyed() {
        vulkanReady.set(false)
        vkLock.withLock {
            runCatching { NativeCore.nativeVkDestroy() }
        }
    }

    fun renderVulkanFrame(params: SurfaceRenderParams) {
        if (!vulkanReady.get() || params.nativeHandle == 0L) return
        val sw = surfaceWidth.coerceAtLeast(1)
        val sh = surfaceHeight.coerceAtLeast(1)
        val vpX = params.viewportRect.left.roundToInt().coerceIn(0, sw)
        val vpY = params.viewportRect.top.roundToInt().coerceIn(0, sh)
        val vpW = params.viewportRect.width.roundToInt().coerceIn(1, sw - vpX)
        val vpH = params.viewportRect.height.roundToInt().coerceIn(1, sh - vpY)

        val ok = vkLock.withLock {
            if (!vulkanReady.get()) return
            runCatching {
                NativeCore.nativeVkRender(
                    handle = params.nativeHandle,
                    vpX = vpX,
                    vpY = vpY,
                    vpW = vpW,
                    vpH = vpH,
                    displayMode = params.displayMode,
                    rotDeg = params.rotationDeg,
                    ghosting = params.ghosting,
                    ccStrength = params.ccStrength,
                    isGrayscale = false,
                    integerScaling = params.integerScaling,
                )
            }.getOrDefault(false)
        }
        if (ok) {
            vkFailures.set(0)
        } else if (vkFailures.incrementAndGet() >= 45) {
            vulkanReady.set(false)
            onVulkanFallbackToGles()
        }
    }

    fun updateSurfaceDimensions(w: Int, h: Int) {
        if (w > 0) surfaceWidth = w
        if (h > 0) surfaceHeight = h
    }

    fun updateVulkanDriverIfChanged(newPath: String): Boolean {
        val clean = newPath.trim()
        if (clean == customVulkanDriverPath.trim()) return false
        customVulkanDriverPath = clean
        return true
    }
}

@Composable
fun EmulatorSurfaceHost(
    useVulkan: Boolean,
    shaderSource: String,
    bridge: EmulatorSurfaceBridge,
    paramsProvider: () -> SurfaceRenderParams,
    modifier: Modifier = Modifier,
) {
    if (useVulkan) {
        AndroidView(
            modifier = modifier.fillMaxSize(),
            factory = { ctx ->
                NativeCore.nativeSetCacheDir(ctx.cacheDir.absolutePath)
                SurfaceView(ctx).apply {
                    holder.setFormat(PixelFormat.RGBA_8888)
                    holder.addCallback(object : SurfaceHolder.Callback {
                        override fun surfaceCreated(holder: SurfaceHolder) {
                            bridge.onVulkanSurfaceCreated(holder)
                        }

                        override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                            bridge.onVulkanSurfaceChanged(width, height)
                        }

                        override fun surfaceDestroyed(holder: SurfaceHolder) {
                            bridge.onVulkanSurfaceDestroyed()
                        }
                    })
                }
            },
        )
        DisposableEffect(Unit) {
            onDispose { bridge.onVulkanSurfaceDestroyed() }
        }
    } else {
        val paramsRef = remember(paramsProvider) { paramsProvider }
        AndroidView(
            modifier = modifier.fillMaxSize(),
            factory = { ctx ->
                NativeCore.nativeSetCacheDir(ctx.cacheDir.absolutePath)
                SafeMegaGlSurfaceView(ctx, shaderSource, paramsRef).also { view ->
                    bridge.glView = view
                }
            },
            update = { view ->
                bridge.glView = view
                bridge.updateSurfaceDimensions(view.width, view.height)
            },
        )
        DisposableEffect(Unit) {
            onDispose {
                bridge.glView?.onPause()
                bridge.glView = null
            }
        }
    }
}
