package com.stormmega.emulator.ui.emulator

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.stormmega.emulator.data.RomRepository
import com.stormmega.emulator.data.StormAtomicFile
import com.stormmega.emulator.model.RomEntry
import ru.stormgames.mega.NativeCore
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SaveSlotInfo(
    val slot: Int,
    val exists: Boolean,
    val timestampMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val thumbFile: File? = null,
)

/**
 * Crash-safe Save State, Auto-Save (slot 0), SRAM/BRAM, Sega CD Disc Index Persistence (MEGA-070),
 * and Zero-GC Direct ByteBuffer Frame Capture (MEGA-030).
 */
class EmulatorSaveStateManager(
    private val context: Context,
    private val rom: RomEntry,
) {
    companion object {
        const val AUTO_SAVE_SLOT = 0
        private const val DISC_PREFS_NAME = "storm_mega_cd_disc_state"
    }

    // Reusable direct ByteBuffer + pixel staging array for Zero-GC screenshots & thumbnails (MEGA-030)
    private var captureBufW: Int = 0
    private var captureBufH: Int = 0
    private var reusablePixels: IntArray = IntArray(0)
    private var reusableDirectBuf: ByteBuffer? = null

    fun getAutoSaveFile(): File = RomRepository.getStateFile(context, rom, AUTO_SAVE_SLOT)
    fun getSlotFile(slot: Int): File = RomRepository.getStateFile(context, rom, slot)
    fun getSlotThumbFile(slot: Int): File = RomRepository.getStateThumbFile(context, rom, slot)
    fun getSramFile(): File = RomRepository.getSramFile(context, rom)

    fun listSaveSlots(): List<SaveSlotInfo> = (1..10).map { slot ->
        val f = getSlotFile(slot)
        val thumb = getSlotThumbFile(slot)
        SaveSlotInfo(
            slot = slot,
            exists = f.isFile && f.length() > 0L,
            timestampMs = if (f.isFile) f.lastModified() else 0L,
            sizeBytes = if (f.isFile) f.length() else 0L,
            thumbFile = if (thumb.isFile) thumb else null,
        )
    }

    /**
     * Crash-safe atomic save state writer using temp file + fsync + atomic rename (MEGA-017).
     */
    fun saveStateAtomic(handle: Long, slot: Int): Boolean {
        if (handle == 0L) return false
        val dst = getSlotFile(slot)
        dst.parentFile?.mkdirs()
        val tmp = File(dst.parentFile, "${dst.name}.staging")
        val rc = runCatching { NativeCore.nativeSaveStateFile(handle, tmp.absolutePath) }.getOrDefault(-1)
        if (rc != 0 || !tmp.isFile || tmp.length() <= 0L) {
            tmp.delete()
            return false
        }
        val bytes = runCatching { tmp.readBytes() }.getOrNull()
        tmp.delete()
        if (bytes == null || bytes.isEmpty()) return false
        val ok = StormAtomicFile.writeBytesAtomic(dst, bytes)
        if (ok && slot > 0) {
            saveThumbnail(handle, slot)
        }
        return ok
    }

    fun loadState(handle: Long, slot: Int): Boolean {
        if (handle == 0L) return false
        val src = getSlotFile(slot)
        if (!src.isFile || src.length() <= 0L) return false
        return runCatching { NativeCore.nativeLoadStateFile(handle, src.absolutePath) == 0 }.getOrDefault(false)
    }

    fun deleteSlot(slot: Int): Boolean {
        val f = getSlotFile(slot)
        val t = getSlotThumbFile(slot)
        t.delete()
        return f.delete()
    }

    fun loadSram(handle: Long) {
        if (handle == 0L) return
        val sram = getSramFile()
        if (sram.isFile && sram.length() > 0L) {
            runCatching { NativeCore.nativeLoadSramFile(handle, sram.absolutePath) }
        }
    }

    fun saveSramAtomic(handle: Long, onlyIfDirty: Boolean): Boolean {
        if (handle == 0L) return false
        if (onlyIfDirty && !runCatching { NativeCore.nativeIsSramDirty(handle) }.getOrDefault(false)) {
            return false
        }
        val dst = getSramFile()
        dst.parentFile?.mkdirs()
        val tmp = File(dst.parentFile, "${dst.name}.staging")
        val rc = runCatching { NativeCore.nativeSaveSramFile(handle, tmp.absolutePath) }.getOrDefault(-1)
        if (rc != 0 || !tmp.isFile || tmp.length() <= 0L) {
            tmp.delete()
            return false
        }
        val bytes = runCatching { tmp.readBytes() }.getOrNull()
        tmp.delete()
        if (bytes == null || bytes.isEmpty()) return false
        return StormAtomicFile.writeBytesAtomic(dst, bytes)
    }

    /**
     * Zero-GC live frame capture using reusable direct ByteBuffer + Bitmap.copyPixelsFromBuffer (MEGA-030).
     */
    @Synchronized
    fun captureLiveFrameBitmap(handle: Long): Bitmap? {
        if (handle == 0L) return null
        val wh = IntArray(2)
        val fps = runCatching { NativeCore.nativeGetVideoInfo(handle, wh) }.getOrDefault(-1f)
        if (fps <= 0f || wh[0] <= 0 || wh[1] <= 0) return null
        val w = wh[0].coerceIn(64, 1024)
        val h = wh[1].coerceIn(64, 1024)
        val pixelCount = w * h

        if (captureBufW != w || captureBufH != h || reusablePixels.size < pixelCount) {
            captureBufW = w
            captureBufH = h
            reusablePixels = IntArray(pixelCount)
            reusableDirectBuf = ByteBuffer.allocateDirect(pixelCount * 4).order(ByteOrder.nativeOrder())
        }
        val directBuf = reusableDirectBuf ?: return null
        val rc = runCatching {
            NativeCore.nativeCopyFrame(handle, reusablePixels, w, NativeCore.PIXEL_FORMAT_RGBA8888)
        }.getOrDefault(-1)
        if (rc != 0) return null

        directBuf.clear()
        directBuf.asIntBuffer().put(reusablePixels, 0, pixelCount)
        directBuf.rewind()
        return runCatching {
            Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
                copyPixelsFromBuffer(directBuf)
            }
        }.getOrNull()
    }

    private fun saveThumbnail(handle: Long, slot: Int) {
        val bmp = captureLiveFrameBitmap(handle) ?: return
        val thumbFile = getSlotThumbFile(slot)
        runCatching {
            StormAtomicFile.writeAtomic(thumbFile) { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 90, out)
            }
        }
        bmp.recycle()
    }

    fun captureAndSaveScreenshot(handle: Long): String? {
        val bmp = captureLiveFrameBitmap(handle) ?: return null
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val safeTitle = rom.displayTitle.replace(Regex("[^A-Za-z0-9._-]"), "_").take(36).ifBlank { "sega" }
        val fileName = "STORM_MEGA_${safeTitle}_$stamp.png"
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/STORM MEGA")
                }
                val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                    }
                    fileName
                } else {
                    null
                }
            } else {
                val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "STORM MEGA").apply { mkdirs() }
                val outFile = File(dir, fileName)
                FileOutputStream(outFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                fileName
            }
        } catch (_: Throwable) {
            null
        } finally {
            bmp.recycle()
        }
    }

    // Sega CD Multi-Disc index persistence (MEGA-070)
    fun saveLastDiscPath(discPath: String, discIndex: Int) {
        val prefs = context.getSharedPreferences(DISC_PREFS_NAME, Context.MODE_PRIVATE)
        val key = RomRepository.getRomStorageKey(rom)
        prefs.edit()
            .putString("disc_path_$key", discPath)
            .putInt("disc_idx_$key", discIndex.coerceAtLeast(0))
            .apply()
    }

    fun getLastDiscPath(): String? {
        val prefs = context.getSharedPreferences(DISC_PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString("disc_path_${RomRepository.getRomStorageKey(rom)}", null)
    }

    fun getLastDiscIndex(): Int {
        val prefs = context.getSharedPreferences(DISC_PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt("disc_idx_${RomRepository.getRomStorageKey(rom)}", 0)
    }
}
