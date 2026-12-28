package com.stormmega.emulator.data

import android.content.Context
import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.documentfile.provider.DocumentFile
import com.stormmega.emulator.BuildConfig
import com.stormmega.emulator.R
import com.stormmega.emulator.StormMegaApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.zip.ZipInputStream

data class RetroArchShaderPreset(
    val id: String,
    val name: String,
    val description: String,
    val path: String,
    val isBuiltIn: Boolean = true,
    @StringRes val displayNameRes: Int = 0,
    @StringRes val descriptionRes: Int = 0,
    val category: String = "pixel",
    val featured: Boolean = false,
) {
    val displayName: String
        get() = if (displayNameRes != 0) StormMegaApplication.appString(displayNameRes) else name

    fun localizedName(@Suppress("UNUSED_PARAMETER") context: Context): String =
        if (displayNameRes != 0) StormMegaApplication.appString(displayNameRes) else name

    @Composable
    fun localizedName(): String =
        if (displayNameRes != 0) stringResource(displayNameRes) else name

    @Composable
    fun localizedDescription(): String =
        if (descriptionRes != 0) stringResource(descriptionRes) else description
}

object ShaderRepository {
    private data class BuiltInDef(
        val file: String,
        @StringRes val displayNameRes: Int,
        @StringRes val descRes: Int,
    )

    private val BUILT_INS = listOf(
        BuiltInDef("handheld/dot.slangp", R.string.shader_name_dot_glsl, R.string.shader_desc_dot_glsl),
        BuiltInDef("handheld/lcd-grid-v2.slangp", R.string.shader_name_lcd_grid_v2, R.string.shader_desc_lcd_grid_v2),
        BuiltInDef("zfast-lcd.slangp", R.string.shader_name_zfast_lcd, R.string.shader_desc_zfast_lcd),
        BuiltInDef("lcd-gba-grid.slangp", R.string.shader_name_lcd_gba, R.string.shader_desc_lcd_gba),
        BuiltInDef("lcd-dmg-olive.slangp", R.string.shader_name_lcd_dmg, R.string.shader_desc_lcd_dmg),
        BuiltInDef("handheld/lcd3x.slangp", R.string.shader_name_lcd3x, R.string.shader_desc_lcd3x),
        BuiltInDef("gba-color-ags101.slangp", R.string.shader_name_ags101, R.string.shader_desc_ags101),
        BuiltInDef("gbc-color-accurate.slangp", R.string.shader_name_gbc_color, R.string.shader_desc_gbc_color),
        BuiltInDef("pixellate.slangp", R.string.shader_name_pixellate, R.string.shader_desc_pixellate),
        BuiltInDef("sabr-v3.slangp", R.string.shader_name_sabr, R.string.shader_desc_sabr),
        BuiltInDef("edge-smoothing/xbrz/xbrz-freescale.slangp", R.string.shader_name_xbrz, R.string.shader_desc_xbrz),
        BuiltInDef("crt/crt-geom.slangp", R.string.shader_name_crt_geom, R.string.shader_desc_crt_geom),
        BuiltInDef("crt/crt-lottes.slangp", R.string.shader_name_crt_lottes, R.string.shader_desc_crt_lottes),
        BuiltInDef("vibrant-hd.slangp", R.string.shader_name_vibrant, R.string.shader_desc_vibrant),
        BuiltInDef("grayscale-pocket.slangp", R.string.shader_name_pocket, R.string.shader_desc_pocket),
    )

    private val BUILTIN_NATIVE_MIRROR_STEMS = setOf(
        "nearest",
        "bilinear",
        "crt-scanlines",
        "sharp-bilinear",
        "fsr1-easu-rcas",
        "fsr3-temporal-rcas",
        "xbrz-smooth",
        "lcd3x-sharp",
    )

    fun normalizeShaderPath(path: String?): String {
        if (path.isNullOrBlank()) return ""
        val trimmed = path.trim()
        val f = File(trimmed)
        val raw = runCatching { if (f.exists()) f.canonicalPath else trimmed }.getOrDefault(trimmed)
        return raw.replace('\\', '/').replace(Regex("/+"), "/").lowercase(Locale.ROOT)
    }

    fun canonicalEffectKey(pathOrId: String): String {
        val stem = pathOrId.trim().replace('\\', '/')
            .substringAfterLast('/')
            .substringBeforeLast('.')
            .lowercase(Locale.ROOT)
        return when (stem) {
            "dot_glsl", "dot_matrix_slang", "dot" -> "dot"
            "ra_lcd3x", "lcd3x", "lcd3x-sharp", "storm_lcd3x_sharp" -> "lcd3x"
            "ra_lcd_grid_v2", "ds_builtin_lcd", "lcd-grid-v2" -> "lcd-grid-v2"
            "ra_hq2x", "ds_builtin_hq4x", "hq2x", "hq4x" -> "hqx"
            "ra_xbrz_freescale", "xbrz-freescale", "xbrz-smooth", "storm_xbrz_smooth" -> "xbrz"
            "ra_sabr", "sabr", "sabr-v3" -> "sabr"
            "ra_vhs", "vhs", "vhs-retro" -> "vhs"
            "ds_builtin_scanlines", "storm_crt_scanlines", "crt-scanlines" -> "crt-scanlines"
            "ds_builtin_ai_upscale", "ra_adaptive_sharpen", "adaptive-sharpen" -> "adaptive-sharpen"
            else -> stem
        }
    }

    fun deduplicatePresets(presets: List<RetroArchShaderPreset>): List<RetroArchShaderPreset> {
        val seenIds = HashSet<String>()
        val seenPaths = HashSet<String>()
        val seenEffects = HashSet<String>()
        val out = ArrayList<RetroArchShaderPreset>(presets.size)
        for (preset in presets) {
            if (preset.id.isBlank() && preset.path.isBlank()) {
                if (seenIds.add("")) out.add(preset)
                continue
            }
            val normId = preset.id.trim().lowercase(Locale.ROOT)
            val normPath = normalizeShaderPath(preset.path)
            val effectKey = if (preset.isBuiltIn) canonicalEffectKey(preset.path.ifBlank { preset.id }) else ""
            if (normId.isNotBlank() && !seenIds.add(normId)) continue
            if (normPath.isNotBlank() && !seenPaths.add(normPath)) continue
            if (effectKey.isNotBlank() && !seenEffects.add(effectKey)) continue
            out.add(preset)
        }
        return out
    }

    private val extractLock = Any()
    private val extractMutex = Mutex()

    private const val SHADER_EXTRACT_REV = "r2"

    @Volatile
    private var extractedVersion: String = ""

    fun shadersDir(context: Context): File = StormUserStorage.resolveSubdir(context, "shaders")
    fun customShadersDir(context: Context): File = File(shadersDir(context), "custom").apply { mkdirs() }

    suspend fun ensureExtractedAsync(context: Context) = withContext(Dispatchers.IO) {
        val targetMarker = "${BuildConfig.VERSION_CODE}_$SHADER_EXTRACT_REV"
        if (extractedVersion == targetMarker) return@withContext
        extractMutex.withLock {
            ensureExtracted(context)
        }
    }

    fun ensureExtracted(context: Context) {
        val curVer = "${BuildConfig.VERSION_CODE}_$SHADER_EXTRACT_REV"
        if (extractedVersion == curVer) return
        synchronized(extractLock) {
            if (extractedVersion == curVer) return
            val dir = shadersDir(context)
            val res = runCatching {
                val verFile = File(dir, ".extracted_ver")
                val forceRefresh = !verFile.isFile || verFile.readText().trim() != curVer
                fun copyShaderAssetTree(assetRelDir: String, dstDir: File) {
                    val entries = context.assets.list(assetRelDir) ?: emptyArray()
                    for (name in entries) {
                        val childRel = "$assetRelDir/$name"
                        val childDst = File(dstDir, name)
                        val subEntries = context.assets.list(childRel)
                        if (!subEntries.isNullOrEmpty()) {
                            childDst.mkdirs()
                            copyShaderAssetTree(childRel, childDst)
                        } else if (forceRefresh || !childDst.exists() || childDst.length() == 0L) {
                            StormAtomicFile.writeAtomic(childDst) { out ->
                                context.assets.open(childRel).use { input -> input.copyTo(out) }
                            }
                        }
                    }
                }
                copyShaderAssetTree("shaders", dir)
                StormAtomicFile.writeBytesAtomic(verFile, curVer.toByteArray(Charsets.UTF_8))
            }
            if (res.isSuccess) {
                extractedVersion = curVer
            }
        }
    }

    /**
     * Resolves any legacy or imported .glsl / .glslp / .slang path into a playable librashader .slangp path.
     */
    fun resolvePlayableSlangpPath(context: Context, path: String): String {
        if (path.isBlank()) return ""
        val f = File(path)
        if (!f.isFile) return path
        val lower = f.name.lowercase(Locale.ROOT)
        val parent = f.parentFile ?: customShadersDir(context)
        return when {
            lower.endsWith(".slangp") -> path
            lower.endsWith(".glslp") -> {
                val target = File(parent, "${f.nameWithoutExtension}.slangp")
                if (target.isFile) target.absolutePath
                else RetroArchGlslToSlangConverter.convertGlslpPreset(f, parent).absolutePath
            }
            lower.endsWith(".glsl") -> {
                val target = File(parent, "${f.nameWithoutExtension}.slangp")
                if (target.isFile) target.absolutePath
                else RetroArchGlslToSlangConverter.convertGlslFile(f, parent).absolutePath
            }
            lower.endsWith(".slang") -> {
                val wrapper = File(parent, "${f.nameWithoutExtension}.slangp")
                if (!wrapper.isFile) {
                    wrapper.writeText("shaders = \"1\"\nshader0 = \"${f.name}\"\nfilter_linear0 = \"false\"\nscale_type0 = \"viewport\"\n")
                }
                wrapper.absolutePath
            }
            else -> path
        }
    }

    fun listPresets(context: Context): List<RetroArchShaderPreset> {
        ensureExtracted(context)
        val dir = shadersDir(context)
        val result = ArrayList<RetroArchShaderPreset>()
        result.add(
            RetroArchShaderPreset(
                id = "",
                name = StormMegaApplication.appString(R.string.shader_off_name),
                description = StormMegaApplication.appString(R.string.shader_off_desc),
                path = "",
                isBuiltIn = true,
                displayNameRes = R.string.shader_off_name,
                descriptionRes = R.string.shader_off_desc,
            ),
        )
        val builtInByFile = BUILT_INS.associateBy { it.file }
        val builtInByStem = BUILT_INS.associateBy { canonicalEffectKey(it.file) }
        val addedPaths = HashSet<String>()
        val addedIds = HashSet<String>()
        val addedEffects = HashSet<String>()
        runCatching {
            val catJson = context.assets.open("shaders/shaders_catalog.json").bufferedReader().use { it.readText() }
            val arr = org.json.JSONArray(catJson)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val rel = obj.optString("slangpFallback").ifBlank { obj.optString("presetPath") }
                if (rel.isBlank()) continue
                val f = File(dir, rel)
                if (!f.isFile) continue
                val stem = f.nameWithoutExtension.lowercase(Locale.ROOT)
                if (stem in BUILTIN_NATIVE_MIRROR_STEMS) continue
                val canonPath = normalizeShaderPath(f.absolutePath)
                val entryId = obj.optString("id").ifBlank { rel }
                val effectKey = canonicalEffectKey(rel)
                if (!addedIds.add(entryId.lowercase(Locale.ROOT)) ||
                    !addedPaths.add(canonPath) ||
                    !addedEffects.add(effectKey)
                ) {
                    continue
                }
                val match = builtInByFile[rel] ?: builtInByFile[f.name] ?: builtInByStem[effectKey]
                val grp = obj.optString("group", obj.optString("category", "pixel")).ifBlank { "pixel" }
                val featured = obj.optBoolean("featured", false)
                result.add(
                    RetroArchShaderPreset(
                        id = entryId,
                        name = if (match != null) StormMegaApplication.appString(match.displayNameRes) else obj.optString("name", f.nameWithoutExtension),
                        description = if (match != null) StormMegaApplication.appString(match.descRes) else "",
                        path = f.absolutePath,
                        isBuiltIn = true,
                        displayNameRes = match?.displayNameRes ?: 0,
                        descriptionRes = match?.descRes ?: 0,
                        category = grp,
                        featured = featured,
                    ),
                )
            }
        }
        for (def in BUILT_INS) {
            val f = File(dir, def.file)
            val canonPath = normalizeShaderPath(f.absolutePath)
            val effectKey = canonicalEffectKey(def.file)
            if (f.exists() &&
                f.nameWithoutExtension.lowercase(Locale.ROOT) !in BUILTIN_NATIVE_MIRROR_STEMS &&
                addedEffects.add(effectKey) &&
                addedPaths.add(canonPath) &&
                addedIds.add(def.file.lowercase(Locale.ROOT))
            ) {
                result.add(
                    RetroArchShaderPreset(
                        id = def.file,
                        name = StormMegaApplication.appString(def.displayNameRes),
                        description = StormMegaApplication.appString(def.descRes),
                        path = f.absolutePath,
                        isBuiltIn = true,
                        displayNameRes = def.displayNameRes,
                        descriptionRes = def.descRes,
                        category = "handheld",
                    ),
                )
            }
        }
        val customRoot = customShadersDir(context)
        customRoot.walkTopDown().maxDepth(3)
            .filter { it.isFile && it.name.endsWith(".slangp", ignoreCase = true) }
            .sortedBy { it.name.lowercase(Locale.ROOT) }
            .forEach { f ->
                val canonPath = normalizeShaderPath(f.absolutePath)
                if (!addedPaths.add(canonPath)) return@forEach
                result.add(
                    RetroArchShaderPreset(
                        id = "custom/${f.relativeTo(customRoot).path.replace('\\', '/')}",
                        name = f.nameWithoutExtension,
                        description = StormMegaApplication.appString(R.string.shader_custom_desc),
                        path = f.absolutePath,
                        isBuiltIn = false,
                        displayNameRes = 0,
                        descriptionRes = R.string.shader_custom_desc,
                        category = "custom",
                    ),
                )
            }
        return deduplicatePresets(result)
    }

    suspend fun importCustomShader(context: Context, uri: Uri, displayName: String?): RetroArchShaderPreset? =
        withContext(Dispatchers.IO) {
            val safe = (displayName ?: "custom_${System.currentTimeMillis()}.slangp")
                .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val customRoot = customShadersDir(context)
            val lower = safe.lowercase(Locale.ROOT)

            runCatching {
                when {
                    lower.endsWith(".zip") -> {
                        val packDir = File(customRoot, File(safe).nameWithoutExtension.ifBlank { "pack_${System.currentTimeMillis()}" }).apply { mkdirs() }
                        val canonicalRootPrefix = packDir.canonicalPath.trimEnd(File.separatorChar) + File.separator
                        RomArchiveHelper.openUriStream(context, uri)?.use { rawIn ->
                            ZipInputStream(rawIn).use { zis ->
                                var entry = zis.nextEntry
                                while (entry != null) {
                                    if (!entry.isDirectory) {
                                        val dst = File(packDir, entry.name)
                                        val dstCanon = dst.canonicalPath
                                        // Strict File.separator ZIP Slip boundary guard
                                        if (dstCanon.startsWith(canonicalRootPrefix)) {
                                            dst.parentFile?.mkdirs()
                                            FileOutputStream(dst).use { zis.copyTo(it) }
                                        }
                                    }
                                    zis.closeEntry()
                                    entry = zis.nextEntry
                                }
                            }
                        }
                        var firstPreset: File? = null
                        packDir.walkTopDown().forEach { f ->
                            if (f.isFile && f.name.endsWith(".glslp", ignoreCase = true)) {
                                val converted = RetroArchGlslToSlangConverter.convertGlslpPreset(f, f.parentFile ?: packDir)
                                if (firstPreset == null) firstPreset = converted
                            } else if (f.isFile && f.name.endsWith(".slangp", ignoreCase = true)) {
                                if (firstPreset == null) firstPreset = f
                            }
                        }
                        if (firstPreset == null) {
                            packDir.walkTopDown().firstOrNull { it.isFile && it.name.endsWith(".glsl", ignoreCase = true) }?.let { g ->
                                firstPreset = RetroArchGlslToSlangConverter.convertGlslFile(g, g.parentFile ?: packDir)
                            }
                        }
                        if (firstPreset == null) {
                            packDir.walkTopDown().firstOrNull { it.isFile && it.name.endsWith(".slang", ignoreCase = true) }?.let { s ->
                                val w = File(s.parentFile ?: packDir, "${s.nameWithoutExtension}.slangp")
                                w.writeText("shaders = \"1\"\nshader0 = \"${s.name}\"\nfilter_linear0 = \"false\"\nscale_type0 = \"viewport\"\n")
                                firstPreset = w
                            }
                        }
                        val chosen = firstPreset ?: return@runCatching null
                        RetroArchShaderPreset(
                            id = "custom/${chosen.relativeTo(customRoot).path.replace('\\', '/')}",
                            name = chosen.nameWithoutExtension,
                            description = StormMegaApplication.appString(R.string.shader_imported_preset),
                            path = chosen.absolutePath,
                            isBuiltIn = false,
                            displayNameRes = 0,
                            descriptionRes = R.string.shader_imported_preset,
                        )
                    }

                    lower.endsWith(".glsl") -> {
                        val dst = File(customRoot, safe)
                        RomArchiveHelper.openUriStream(context, uri)?.use { input ->
                            FileOutputStream(dst).use { output -> input.copyTo(output) }
                        }
                        val preset = RetroArchGlslToSlangConverter.convertGlslFile(dst, customRoot)
                        RetroArchShaderPreset(
                            id = "custom/${preset.name}",
                            name = preset.nameWithoutExtension,
                            description = StormMegaApplication.appString(R.string.shader_imported_shader),
                            path = preset.absolutePath,
                            isBuiltIn = false,
                            displayNameRes = 0,
                            descriptionRes = R.string.shader_imported_shader,
                        )
                    }

                    lower.endsWith(".glslp") -> {
                        val dst = File(customRoot, safe)
                        RomArchiveHelper.openUriStream(context, uri)?.use { input ->
                            FileOutputStream(dst).use { output -> input.copyTo(output) }
                        }
                        val preset = RetroArchGlslToSlangConverter.convertGlslpPreset(dst, customRoot)
                        RetroArchShaderPreset(
                            id = "custom/${preset.name}",
                            name = preset.nameWithoutExtension,
                            description = StormMegaApplication.appString(R.string.shader_imported_preset),
                            path = preset.absolutePath,
                            isBuiltIn = false,
                            displayNameRes = 0,
                            descriptionRes = R.string.shader_imported_preset,
                        )
                    }

                    lower.endsWith(".slang") -> {
                        val dst = File(customRoot, safe)
                        RomArchiveHelper.openUriStream(context, uri)?.use { input ->
                            FileOutputStream(dst).use { output -> input.copyTo(output) }
                        }
                        val wrapper = File(customRoot, "${dst.nameWithoutExtension}.slangp")
                        wrapper.writeText(
                            "shaders = \"1\"\nshader0 = \"${dst.name}\"\nfilter_linear0 = \"false\"\nscale_type0 = \"viewport\"\n",
                        )
                        RetroArchShaderPreset(
                            id = "custom/${wrapper.name}",
                            name = wrapper.nameWithoutExtension,
                            description = StormMegaApplication.appString(R.string.shader_imported_shader),
                            path = wrapper.absolutePath,
                            isBuiltIn = false,
                            displayNameRes = 0,
                            descriptionRes = R.string.shader_imported_shader,
                        )
                    }

                    else -> {
                        val fileName = if (lower.endsWith(".slangp")) safe else "$safe.slangp"
                        val dst = File(customRoot, fileName)
                        RomArchiveHelper.openUriStream(context, uri)?.use { input ->
                            FileOutputStream(dst).use { output -> input.copyTo(output) }
                        }
                        RetroArchShaderPreset(
                            id = "custom/${dst.name}",
                            name = dst.nameWithoutExtension,
                            description = StormMegaApplication.appString(R.string.shader_imported_preset),
                            path = dst.absolutePath,
                            isBuiltIn = false,
                            displayNameRes = 0,
                            descriptionRes = R.string.shader_imported_preset,
                            category = "custom",
                        )
                    }
                }
            }.getOrNull()
        }

    suspend fun importCustomShaderFolder(
        context: Context,
        treeUri: Uri,
    ): List<RetroArchShaderPreset> = withContext(Dispatchers.IO) {
        ensureExtracted(context)
        val rootDoc = if (treeUri.scheme == "file") {
            treeUri.path?.let { File(it) }?.takeIf { it.isDirectory }?.let { DocumentFile.fromFile(it) }
        } else {
            DocumentFile.fromTreeUri(context, treeUri)
        } ?: return@withContext emptyList()
        val customRoot = customShadersDir(context)
        val folderName = (rootDoc.name ?: "folder").replace(Regex("[^A-Za-z0-9._-]"), "_")
        val targetBase = File(customRoot, folderName).apply { mkdirs() }
        val imported = ArrayList<RetroArchShaderPreset>()

        fun copyTree(doc: DocumentFile, dstDir: File, depth: Int) {
            if (depth > 4) return
            for (child in doc.listFiles()) {
                val rawName = child.name ?: continue
                val safeName = rawName.replace(Regex("[^A-Za-z0-9._-]"), "_")
                if (child.isDirectory) {
                    val subDir = File(dstDir, safeName).apply { mkdirs() }
                    copyTree(child, subDir, depth + 1)
                } else if (child.isFile) {
                    val lower = rawName.lowercase(Locale.ROOT)
                    val allowed = lower.endsWith(".slangp") || lower.endsWith(".slang") ||
                        lower.endsWith(".glslp") || lower.endsWith(".glsl") ||
                        lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".lut")
                    if (!allowed) continue
                    val dst = File(dstDir, safeName)
                    runCatching {
                        context.contentResolver.openInputStream(child.uri)?.use { input ->
                            FileOutputStream(dst).use { output -> input.copyTo(output) }
                        }
                    }
                    if (dst.isFile && lower.endsWith(".slangp")) {
                        val rel = dst.relativeTo(customRoot).path.replace('\\', '/')
                        imported.add(
                            RetroArchShaderPreset(
                                id = "custom/$rel",
                                name = dst.nameWithoutExtension,
                                description = StormMegaApplication.appString(R.string.shader_custom_desc),
                                path = dst.absolutePath,
                                isBuiltIn = false,
                                displayNameRes = 0,
                                descriptionRes = R.string.shader_custom_desc,
                                category = "custom",
                            ),
                        )
                    }
                }
            }
        }

        copyTree(rootDoc, targetBase, 0)
        imported
    }

    internal fun readSlangpPresetText(slangpPath: String): String {
        if (slangpPath.isBlank()) return ""
        return runCatching {
            File(slangpPath).takeIf { it.isFile && it.length() < 65536L }?.readText()
        }.getOrNull().orEmpty()
    }
}
