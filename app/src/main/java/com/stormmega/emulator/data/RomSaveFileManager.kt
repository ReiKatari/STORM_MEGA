package com.stormmega.emulator.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.stormmega.emulator.R
import com.stormmega.emulator.model.RomEntry
import com.stormmega.emulator.update.UpdateContentProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object RomSaveFileManager {
    private const val MAX_SAVE_BYTES = 2 * 1024 * 1024 // 2 MiB cap (Sega SRAM + Sega CD BRAM / Cart RAM)

    enum class ImportResult {
        SUCCESS,
        INVALID_FILE,
        FAILED,
    }

    fun getSaveFile(context: Context, rom: RomEntry): File =
        RomRepository.getSramFile(context, rom)

    fun getCdCartBramFile(context: Context, rom: RomEntry): File =
        RomRepository.getCdCartBramFile(context, rom)

    fun hasSaveFile(context: Context, rom: RomEntry): Boolean {
        val main = getSaveFile(context, rom)
        if (main.isFile && main.length() > 0L) return true
        if (rom.consoleSystem.isCdSystem) {
            val cart = getCdCartBramFile(context, rom)
            if (cart.isFile && cart.length() > 0L) return true
        }
        return false
    }

    fun preferredSaveExtension(rom: RomEntry): String =
        if (rom.consoleSystem.isCdSystem) "brm" else "srm"

    fun shareSaveFile(context: Context, rom: RomEntry): Boolean {
        val src = getSaveFile(context, rom).takeIf { it.isFile && it.length() > 0L }
            ?: if (rom.consoleSystem.isCdSystem) {
                getCdCartBramFile(context, rom).takeIf { it.isFile && it.length() > 0L }
            } else {
                null
            }
        if (src == null) {
            Toast.makeText(context, context.getString(R.string.rom_save_file_missing), Toast.LENGTH_SHORT).show()
            return false
        }
        return runCatching {
            val shareDir = File(context.cacheDir, "shared_saves").apply { mkdirs() }
            val safeBase = rom.cleanTitleBeforeYear
                .replace(Regex("""[^\w\-. ]+"""), "_")
                .trim()
                .ifBlank { RomRepository.getRomStorageKey(rom) }
            val ext = preferredSaveExtension(rom)
            val outFile = File(shareDir, "$safeBase.$ext")
            val bytes = src.readBytes()
            if (!StormAtomicFile.writeBytesAtomic(outFile, bytes)) {
                return false
            }

            val uri = UpdateContentProvider.getUpdateFileUri(context, outFile)
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/octet-stream"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, outFile.name)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(
                sendIntent,
                context.getString(R.string.rom_save_file_share_chooser),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrElse {
            Toast.makeText(context, context.getString(R.string.rom_save_file_share_failed), Toast.LENGTH_SHORT).show()
            false
        }
    }

    suspend fun validateAndImportSaveFile(
        context: Context,
        rom: RomEntry,
        sourceUri: Uri,
    ): ImportResult = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = RomArchiveHelper.openUriStream(context, sourceUri)?.use { input ->
                RomArchiveHelper.readBoundedBytes(input, MAX_SAVE_BYTES.toLong())
            } ?: return@withContext ImportResult.INVALID_FILE

            if (bytes.isEmpty() || bytes.size > MAX_SAVE_BYTES) {
                return@withContext ImportResult.INVALID_FILE
            }

            val saveDir = RomRepository.getSaveDir(context)
            val key = RomRepository.getRomStorageKey(rom)
            val dest = File(saveDir, "$key.${preferredSaveExtension(rom)}")
            val ok = StormAtomicFile.writeBytesAtomic(dest, bytes)
            if (ok) ImportResult.SUCCESS else ImportResult.FAILED
        }.getOrElse {
            ImportResult.FAILED
        }
    }
}
