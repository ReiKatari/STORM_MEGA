package com.stormmega.emulator.ui.sgw

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.remember
import com.stormmega.emulator.ui.common.stormTvFocusRing
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SystemUpdateAlt
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormmega.emulator.R
import com.stormmega.emulator.sgw.SgwCatalogSnapshot
import com.stormmega.emulator.sgw.SgwPlatform
import com.stormmega.emulator.sgw.SgwDownloadProgress
import com.stormmega.emulator.sgw.SgwEntryStatus
import com.stormmega.emulator.sgw.SgwGameEntry
import com.stormmega.emulator.sgw.SgwUpdateCandidate
import com.stormmega.emulator.ui.common.StormBottomBackBar
import com.stormmega.emulator.ui.common.StormDropdownOption
import com.stormmega.emulator.ui.common.StormIconDropdown
import com.stormmega.emulator.ui.common.StormPillPalette
import com.stormmega.emulator.ui.common.WatermelonRowSeparator
import com.stormmega.emulator.ui.common.bouncingClickable
import com.stormmega.emulator.ui.common.stormHorizontalSafePadding
import com.stormmega.emulator.ui.common.stormTopSystemBarPadding
import com.stormmega.emulator.ui.theme.Manrope
import com.stormmega.emulator.ui.theme.WatermelonMono
import com.stormmega.emulator.ui.theme.watermelon

internal sealed interface SgwStatusFilter {
    data object All : SgwStatusFilter
    data object StormTeam : SgwStatusFilter
    data object Translations : SgwStatusFilter
    data object Installed : SgwStatusFilter
    data class Team(val teamName: String) : SgwStatusFilter
}

internal enum class SgwRegionFilter(val code: String?, val labelRes: Int?, val fixedLabel: String? = null) {
    ALL(null, R.string.sgw_filter_region_all),
    US("US", R.string.region_usa),
    EU("EU", R.string.region_europe),
    JP("JP", R.string.region_japan),
    WW("WW", R.string.region_world),
    BR("BR", null, "BRA"),
    KR("KR", null, "KOR"),
}

internal enum class SgwSortMode(val labelRes: Int) {
    NAME_ASC(R.string.sgw_sort_name_asc),
    NAME_DESC(R.string.sgw_sort_name_desc),
    UPDATES_FIRST(R.string.sgw_sort_updates_first),
    INSTALLED_FIRST(R.string.sgw_sort_installed_first),
    TRANSLATIONS_FIRST(R.string.sgw_sort_translations_first),
    SIZE_DESC(R.string.sgw_sort_size_desc),
    SIZE_ASC(R.string.sgw_sort_size_asc),
}

internal data class SgwDisplayItem(
    val key: String,
    val entry: SgwGameEntry,
    val installStatus: SgwEntryStatus,
    val updateCandidate: SgwUpdateCandidate?,
)


@Composable
internal fun SgwFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    @DrawableRes iconRes: Int? = null,
) {
    val colors = watermelon
    val chipSrc = remember(label) { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) colors.greenDim else colors.surface)
            .border(
                1.dp,
                if (selected) colors.green else colors.line,
                RoundedCornerShape(16.dp),
            )
            .stormTvFocusRing(chipSrc, shape = RoundedCornerShape(16.dp))
            .clickable(interactionSource = chipSrc, indication = LocalIndication.current, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (iconRes != null) {
                Image(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(16.dp)
                        .clip(RoundedCornerShape(4.dp)),
                )
            }
            Text(
                text = label,
                color = if (selected) colors.green else colors.text2,
                fontFamily = Manrope,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 11.5.sp,
                maxLines = 1,
            )
        }
    }
}


@Composable
internal fun SgwTopHeaderBar(
    snapshot: SgwCatalogSnapshot,
    totalCatalogCount: Int,
    downloadProgress: SgwDownloadProgress?,
    isLoading: Boolean,
    refreshRotation: Float,
    onRefresh: () -> Unit,
    tvBgActive: Boolean = false,
) {
    val colors = watermelon
    Column(
    modifier = Modifier
        .fillMaxWidth()
        .background(if (tvBgActive) Color.Transparent else colors.surface)
        .stormTopSystemBarPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .stormHorizontalSafePadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surface2)
                    .border(1.dp, colors.line, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.CloudDownload,
                    contentDescription = null,
                    tint = colors.green,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.sgw_store_title),
                    color = colors.text,
                    fontFamily = Manrope,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitleText = when {
                    downloadProgress != null -> {
                        val pct = if (downloadProgress.totalBytes > 0L) {
                            ((downloadProgress.downloadedBytes * 100L) / downloadProgress.totalBytes)
                                .toInt().coerceIn(0, 100)
                        } else null
                        if (pct != null) {
                            "${downloadProgress.statusText}: $pct% (${downloadProgress.title})"
                        } else {
                            "${downloadProgress.statusText}: ${downloadProgress.title}"
                        }
                    }
                    totalCatalogCount > 0 -> stringResource(
                        R.string.sgw_catalog_count_summary,
                        totalCatalogCount,
                        snapshot.gamesFor(SgwPlatform.GENESIS).size + snapshot.gamesFor(SgwPlatform.MEGA_DRIVE).size,
                        snapshot.gamesFor(SgwPlatform.SEGA_CD).size + snapshot.gamesFor(SgwPlatform.SEGA_32X).size,
                        snapshot.gamesFor(SgwPlatform.MASTER_SYSTEM).size + snapshot.gamesFor(SgwPlatform.GAME_GEAR).size,
                        snapshot.gamesFor(SgwPlatform.SG_1000).size + snapshot.gamesFor(SgwPlatform.PICO).size,
                    )
                    else -> stringResource(R.string.sgw_store_subtitle)
                }
                Text(
                    text = subtitleText,
                    color = if (downloadProgress != null) colors.green else colors.text2,
                    fontFamily = Manrope,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            val refreshSrc = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surface2)
                    .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                    .stormTvFocusRing(refreshSrc, shape = RoundedCornerShape(10.dp))
                    .bouncingClickable(interactionSource = refreshSrc, enabled = !isLoading, onClick = onRefresh),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = stringResource(R.string.retry),
                    tint = if (isLoading) colors.green else colors.text,
                    modifier = Modifier
                        .size(18.dp)
                        .graphicsLayer { rotationZ = if (isLoading) refreshRotation else 0f },
                )
            }
        }
        WatermelonRowSeparator()
    }

}

@Composable
internal fun SgwSearchAndFilterSection(
    snapshot: SgwCatalogSnapshot,
    allCatalogCount: Int,
    selectedTab: SgwStoreTab,
    searchQuery: String,
    statusFilter: SgwStatusFilter,
    regionFilter: SgwRegionFilter,
    pills: StormPillPalette,
    onSearchChange: (String) -> Unit,
    onSelectTab: (SgwStoreTab) -> Unit,
    onSelectStatus: (SgwStatusFilter) -> Unit,
    onSelectRegion: (SgwRegionFilter) -> Unit,
) {
    val colors = watermelon
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 7.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surface)
            .border(1.dp, colors.line, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Filled.Search,
            contentDescription = null,
            tint = colors.green,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (searchQuery.isEmpty()) {
                Text(
                    text = stringResource(R.string.sgw_search_hint),
                    color = colors.text3,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                singleLine = true,
                textStyle = TextStyle(color = colors.text, fontSize = 13.sp),
                cursorBrush = SolidColor(colors.green),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (searchQuery.isNotEmpty()) {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = null,
                tint = colors.text3,
                modifier = Modifier
                    .size(18.dp)
                    .clickable { onSearchChange("") },
            )
        }
    }

    // Platform & Section Dropdown with bespoke ic_plat_*.png icons on the LEFT + live count badge
    val allLabel = stringResource(R.string.sgw_filter_all)
    val translationsLabel = stringResource(R.string.sgw_tab_translations)
    val updatesLabel = stringResource(R.string.sgw_tab_updates, snapshot.updates.size)
    val tabOptions = buildList {
        add(
            StormDropdownOption(
                value = SgwStoreTab.ALL,
                label = allLabel,
                iconRes = SgwPlatformIcons.iconResForTab(SgwStoreTab.ALL),
                count = allCatalogCount,
            ),
        )
        SgwStoreTab.entries.forEach { tab ->
            val plat = tab.platform ?: return@forEach
            val count = snapshot.gamesFor(plat).size
            if (count > 0 || selectedTab == tab) {
                add(
                    StormDropdownOption(
                        value = tab,
                        label = plat.label,
                        iconRes = SgwPlatformIcons.iconResForTab(tab),
                        count = count,
                    ),
                )
            }
        }
        add(
            StormDropdownOption(
                value = SgwStoreTab.TRANSLATIONS,
                label = translationsLabel,
                iconRes = SgwPlatformIcons.iconResForTab(SgwStoreTab.TRANSLATIONS),
                count = snapshot.translations.size,
            ),
        )
        add(
            StormDropdownOption(
                value = SgwStoreTab.UPDATES,
                label = updatesLabel,
                vectorIcon = Icons.Filled.SystemUpdateAlt,
                count = snapshot.updates.size,
            ),
        )
    }

    val otherTeams = remember(snapshot) {
        (snapshot.allMainGames + snapshot.translations)
            .asSequence()
            .filter { !it.isStormTeam }
            .mapNotNull { it.translatorTeam?.trim()?.takeIf { t -> t.isNotBlank() && !t.equals("STORM TEAM", ignoreCase = true) } }
            .distinctBy { it.lowercase(java.util.Locale.ROOT) }
            .sortedBy { it.lowercase(java.util.Locale.ROOT) }
            .toList()
    }

    val statusOptions: List<StormDropdownOption<SgwStatusFilter>> = buildList {
        add(StormDropdownOption<SgwStatusFilter>(value = SgwStatusFilter.All, label = allLabel, iconRes = SgwPlatformIcons.iconResForSource(SgwStatusFilter.All)))
        add(StormDropdownOption<SgwStatusFilter>(value = SgwStatusFilter.StormTeam, label = "STORM TEAM", iconRes = SgwPlatformIcons.iconResForSource(SgwStatusFilter.StormTeam)))
        add(StormDropdownOption<SgwStatusFilter>(value = SgwStatusFilter.Translations, label = stringResource(R.string.sgw_filter_translations), iconRes = SgwPlatformIcons.iconResForSource(SgwStatusFilter.Translations)))
        add(StormDropdownOption<SgwStatusFilter>(value = SgwStatusFilter.Installed, label = stringResource(R.string.sgw_filter_installed), iconRes = SgwPlatformIcons.iconResForSource(SgwStatusFilter.Installed)))
        otherTeams.forEach { team ->
            val flt: SgwStatusFilter = SgwStatusFilter.Team(team)
            add(StormDropdownOption(value = flt, label = team, iconRes = SgwPlatformIcons.iconResForSource(flt)))
        }
    }

    val regionOptions = SgwRegionFilter.entries.map { reg ->
        val label = reg.fixedLabel ?: reg.labelRes?.let { stringResource(it) } ?: reg.name
        StormDropdownOption(value = reg, label = label, iconRes = SgwPlatformIcons.iconResForRegion(reg.code))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        StormIconDropdown(
            selected = selectedTab,
            options = tabOptions,
            onSelect = onSelectTab,
            compact = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StormIconDropdown(
                selected = statusFilter,
                options = statusOptions,
                onSelect = onSelectStatus,
                compact = true,
                modifier = Modifier.weight(1f),
            )
            StormIconDropdown(
                selected = regionFilter,
                options = regionOptions,
                onSelect = onSelectRegion,
                compact = true,
                modifier = Modifier.weight(1f),
            )
        }
    }

}

@Composable
internal fun SgwBottomSortBar(
    sortMode: SgwSortMode,
    hasActiveFilter: Boolean,
    shownCount: Int,
    totalCount: Int,
    onOpenSortDialog: () -> Unit,
    onResetFilters: () -> Unit,
    onBack: () -> Unit,
    tvBgActive: Boolean = false,
) {
    val colors = watermelon
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (tvBgActive) Color.Transparent else colors.surface),
    ) {
        WatermelonRowSeparator()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .stormHorizontalSafePadding()
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val sortSrc = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .height(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.surface2)
                    .border(1.dp, colors.line, RoundedCornerShape(8.dp))
                    .stormTvFocusRing(sortSrc, shape = RoundedCornerShape(8.dp))
                    .clickable(interactionSource = sortSrc, indication = LocalIndication.current) { onOpenSortDialog() }
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.FilterList,
                    contentDescription = null,
                    tint = colors.green,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = stringResource(sortMode.labelRes),
                    color = colors.green,
                    fontFamily = Manrope,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }

            if (hasActiveFilter) {
                val resetSrc = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.surface2)
                        .border(1.dp, colors.line, RoundedCornerShape(8.dp))
                        .stormTvFocusRing(resetSrc, shape = RoundedCornerShape(8.dp))
                        .clickable(interactionSource = resetSrc, indication = LocalIndication.current, onClick = onResetFilters)
                        .padding(horizontal = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.sgw_reset_filters),
                        color = colors.text2,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            Text(
                text = stringResource(
                    R.string.sgw_shown_count_fmt,
                    shownCount,
                    totalCount,
                ),
                color = colors.text2,
                fontFamily = WatermelonMono,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        StormBottomBackBar(
            onBack = onBack,
            backgroundColor = if (tvBgActive) Color.Transparent else colors.bg,
            showDivider = true,
            applyNavigationBarPadding = true,
        )
    }

}
