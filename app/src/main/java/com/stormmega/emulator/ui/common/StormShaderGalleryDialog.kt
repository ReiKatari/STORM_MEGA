package com.stormmega.emulator.ui.common

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.stormmega.emulator.data.MegaPrefs
import com.stormmega.emulator.data.RetroArchShaderPreset
import com.stormmega.emulator.data.ShaderRepository
import com.stormmega.emulator.model.ConsoleSystem
import com.stormmega.emulator.ui.theme.watermelon
import ru.stormgames.mega.NativeCore

@Composable
fun StormShaderGalleryInlineContent(
    stagedFilter: Int,
    stagedSlangpPath: String,
    isMaxPerformance: Boolean,
    liveFrameBitmap: Bitmap? = null,
    initialCategory: ShaderGalleryCategory = ShaderGalleryCategory.ALL,
    onSelectBuiltinFilter: (Int) -> Unit,
    onSelectSlangpPreset: (RetroArchShaderPreset) -> Unit,
    modifier: Modifier = Modifier,
) {
    val catalog = rememberShaderGalleryCatalogState(
        stagedFilter = stagedFilter,
        stagedSlangpPath = stagedSlangpPath,
        isMaxPerformance = isMaxPerformance,
        initialCategory = initialCategory,
        onSelectSlangpPreset = onSelectSlangpPreset,
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ShaderBeforeAfterPreviewCard(
            filterMode = stagedFilter,
            slangpPath = stagedSlangpPath,
            activeLabel = catalog.activeLabel,
            liveFrameBitmap = liveFrameBitmap,
        )
        ShaderSearchAndImportRow(
            searchQuery = catalog.searchQuery,
            onSearchQueryChange = catalog.onSearchQueryChange,
            onImportFile = catalog.onImportFile,
            onImportFolder = catalog.onImportFolder,
        )
        ShaderCategoryChipStrip(
            activeCategory = catalog.activeCategory,
            onSelectCategory = catalog.onCategoryChange,
        )
        ShaderGalleryEntriesList(
            entries = catalog.filteredEntries,
            stagedFilter = stagedFilter,
            stagedSlangpPath = stagedSlangpPath,
            isMaxPerformance = isMaxPerformance,
            compactCards = false,
            onSelectBuiltinFilter = onSelectBuiltinFilter,
            onSelectSlangpPreset = onSelectSlangpPreset,
            modifier = Modifier.heightIn(min = 120.dp, max = 260.dp),
        )
    }
}

@Composable
fun StormShaderGalleryDialog(
    initialSystem: ConsoleSystem = ConsoleSystem.MEGA_DRIVE,
    showSystemTabs: Boolean = false,
    initialCategory: ShaderGalleryCategory = ShaderGalleryCategory.ALL,
    liveFrameBitmap: Bitmap? = null,
    onApplied: ((ConsoleSystem, Int, String) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val config = LocalConfiguration.current
    val isLandscape = config.screenWidthDp > config.screenHeightDp

    var activeSystem by remember(initialSystem) { mutableStateOf(initialSystem) }
    val coreCfg = MegaPrefs.coreConfigState.value
    val isMaxPerf = MegaPrefs.getEffectiveOptimizationProfile() == NativeCore.OPT_PERFORMANCE ||
        coreCfg.optimizationProfile == NativeCore.OPT_PERFORMANCE

    val initialProfile = remember(activeSystem) { MegaPrefs.getOverlayProfile(activeSystem) }
    var stagedFilter by remember(activeSystem) {
        mutableIntStateOf(
            if (initialProfile.retroArchShaderPath.isBlank()) coreCfg.videoFilter else initialProfile.shaderOverlay,
        )
    }
    var stagedSlangpPath by remember(activeSystem) { mutableStateOf(initialProfile.retroArchShaderPath) }
    var stagedPresetId by remember(activeSystem) { mutableStateOf<String?>(null) }

    val catalog = rememberShaderGalleryCatalogState(
        stagedFilter = stagedFilter,
        stagedSlangpPath = stagedSlangpPath,
        isMaxPerformance = isMaxPerf,
        initialCategory = initialCategory,
        onSelectSlangpPreset = { preset ->
            stagedPresetId = preset.id
            stagedSlangpPath = preset.path
        },
    )

    val applySelection: () -> Unit = {
        MegaPrefs.updateOverlayProfile(activeSystem) {
            it.copy(shaderOverlay = stagedFilter, retroArchShaderPath = stagedSlangpPath)
        }
        if (stagedSlangpPath.isBlank()) {
            MegaPrefs.updateCoreConfig { it.copy(videoFilter = stagedFilter) }
        }
        val playable = ShaderRepository.resolvePlayableSlangpPath(context, stagedSlangpPath)
        runCatching { NativeCore.nativeSetRetroArchShader(playable) }
        onApplied?.invoke(activeSystem, stagedFilter, stagedSlangpPath)
        onDismiss()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        StormDialogImmersiveEffect()
        Box(modifier = Modifier.fillMaxSize().background(colors.bg).stormAllSystemBarsPadding()) {
            if (isLandscape) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            start = 12.dp,
                            end = 12.dp,
                            top = 4.dp,
                            bottom = stormModalBackBarReservedHeight(true),
                        ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(0.44f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).border(1.dp, colors.line, RoundedCornerShape(10.dp))) {
                            ShaderGalleryTopBar(subtitle = activeSystem.label, showCloseButton = false, onDismiss = onDismiss, heightDp = 42)
                        }
                        if (showSystemTabs) ShaderPlatformChipStrip(activeSystem = activeSystem, onSelectSystem = { activeSystem = it })
                        ShaderBeforeAfterPreviewCard(
                            filterMode = stagedFilter, slangpPath = stagedSlangpPath, activeLabel = catalog.activeLabel,
                            liveFrameBitmap = liveFrameBitmap, modifier = Modifier.fillMaxWidth().weight(1f),
                            previewHeight = null, fillPreviewHeight = true, compactHeader = true,
                        )
                        ShaderGalleryActionFooter(onCancel = onDismiss, onApply = applySelection, buttonHeight = 40)
                    }

                    Column(modifier = Modifier.weight(0.56f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ShaderSearchAndImportRow(
                            searchQuery = catalog.searchQuery, onSearchQueryChange = catalog.onSearchQueryChange,
                            onImportFile = catalog.onImportFile, onImportFolder = catalog.onImportFolder,
                        )
                        ShaderCategoryChipStrip(activeCategory = catalog.activeCategory, onSelectCategory = catalog.onCategoryChange)
                        ShaderGalleryEntriesList(
                            entries = catalog.filteredEntries, stagedFilter = stagedFilter, stagedSlangpPath = stagedSlangpPath,
                            stagedPresetId = stagedPresetId, isMaxPerformance = isMaxPerf, compactCards = true,
                            onSelectBuiltinFilter = { mode -> stagedPresetId = null; stagedFilter = mode; stagedSlangpPath = "" },
                            onSelectSlangpPreset = { preset -> stagedPresetId = preset.id; stagedSlangpPath = preset.path },
                            modifier = Modifier.fillMaxWidth().weight(1f),
                        )
                    }
                }
            } else {
                val previewCanvasHeight = (config.screenHeightDp * 0.17f).dp.coerceIn(124.dp, 144.dp)
                Column(modifier = Modifier.fillMaxSize().padding(bottom = stormModalBackBarReservedHeight(false))) {
                    ShaderGalleryTopBar(subtitle = activeSystem.label, showCloseButton = false, onDismiss = onDismiss, heightDp = 46)
                    Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
                    Column(modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        if (showSystemTabs) ShaderPlatformChipStrip(activeSystem = activeSystem, onSelectSystem = { activeSystem = it })
                        ShaderBeforeAfterPreviewCard(
                            filterMode = stagedFilter, slangpPath = stagedSlangpPath, activeLabel = catalog.activeLabel,
                            liveFrameBitmap = liveFrameBitmap, previewHeight = previewCanvasHeight, fillPreviewHeight = false, compactHeader = true,
                        )
                        ShaderSearchAndImportRow(searchQuery = catalog.searchQuery, onSearchQueryChange = catalog.onSearchQueryChange, onImportFile = catalog.onImportFile, onImportFolder = catalog.onImportFolder)
                        ShaderCategoryChipStrip(activeCategory = catalog.activeCategory, onSelectCategory = catalog.onCategoryChange)
                        ShaderGalleryEntriesList(
                            entries = catalog.filteredEntries, stagedFilter = stagedFilter, stagedSlangpPath = stagedSlangpPath,
                            stagedPresetId = stagedPresetId, isMaxPerformance = isMaxPerf, compactCards = true,
                            onSelectBuiltinFilter = { mode -> stagedPresetId = null; stagedFilter = mode; stagedSlangpPath = "" },
                            onSelectSlangpPreset = { preset -> stagedPresetId = preset.id; stagedSlangpPath = preset.path },
                            modifier = Modifier.fillMaxWidth().weight(1f),
                        )
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
                    ShaderGalleryActionFooter(onCancel = onDismiss, onApply = applySelection, buttonHeight = 42, modifier = Modifier.background(colors.surface).padding(horizontal = 12.dp, vertical = 8.dp))
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .stormHorizontalSafePadding()
                    .padding(bottom = stormBackButtonBottomPadding(isLandscape)),
            ) {
                UnifiedBackButton(onClick = onDismiss)
            }
        }
    }
}
