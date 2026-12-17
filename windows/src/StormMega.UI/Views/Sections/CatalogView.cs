// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Globalization;
using Avalonia;
using Avalonia.Controls;
using Avalonia.Controls.Primitives;
using Avalonia.Input;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Platform.Storage;
using Avalonia.Threading;
using Storm.AuroraFluid.Kit.Controls;
using Storm.AuroraFluid.Kit.Icons;
using Storm.AuroraFluid.Kit.Services;
using StormMega.Core.Configuration;
using StormMega.Core.Library;
using StormMega.Core.Localization;
using StormMega.Core.Native;
using StormMega.Core.Subsystems;
using StormMega.UI.Common;
using StormMega.UI.Views.Bento;

namespace StormMega.UI.Views.Sections;

public sealed class CatalogView : Grid
{
    private enum CatalogFilterKind
    {
        All = 100,
        Genesis = 0,
        MegaDrive = 1,
        Nomad = 11,
        TeraDrive = 16,
        SegaCd = 2,
        MegaCd = 13,
        Sega32X = 3,
        MasterSystem = 4,
        MarkIII = 22,
        GameGear = 5,
        Sg1000 = 8,
        Sg1000II = 14,
        Sc3000 = 9,
        Pico = 10,
        Beena = 15,
        SystemE = 17,
        SystemC = 18,
        SystemC2 = 19,
        MegaTech = 20,
        MegaPlay = 21,
        Translations = 6,
        Updates = 7,
    }

    private readonly Border _headerIconBox;
    private readonly TextBlock _titleText;
    private readonly Border _headerUpdatesBadge;
    private readonly TextBlock _headerUpdatesBadgeText;
    private readonly TextBlock _subtitleText;
    private readonly AuroraSearchBox _searchBox;
    private readonly Border _refreshBtn;
    private readonly TextBlock _refreshLabel;
    private readonly Border _folderBtn;
    private readonly TextBlock _folderLabel;
    private readonly ComboBox _platformCombo;
    private readonly ComboBox _sourceCombo;
    private readonly ComboBox _regionCombo;
    private readonly Border _downloadBanner;
    private readonly TextBlock _dlTitleText;
    private readonly ProgressBar _dlProgressBar;
    private readonly TextBlock _dlStatsText;
    private readonly TextBlock _dlSpeedText;
    private readonly TextBlock _dlPercentText;
    private readonly Border _dlCancelBtn;
    private readonly TextBlock _dlCancelLabel;
    private readonly WrapPanel _cardsWrap;
    private readonly TextBlock _emptyLabel;
    private readonly ScrollViewer _scrollViewer;

    private static readonly CatalogFilterKind[] FilterOrder =
    [
        CatalogFilterKind.All,
        CatalogFilterKind.Genesis,
        CatalogFilterKind.MegaDrive,
        CatalogFilterKind.Nomad,
        CatalogFilterKind.TeraDrive,
        CatalogFilterKind.SegaCd,
        CatalogFilterKind.MegaCd,
        CatalogFilterKind.Sega32X,
        CatalogFilterKind.MasterSystem,
        CatalogFilterKind.MarkIII,
        CatalogFilterKind.GameGear,
        CatalogFilterKind.Sg1000,
        CatalogFilterKind.Sg1000II,
        CatalogFilterKind.Sc3000,
        CatalogFilterKind.Pico,
        CatalogFilterKind.Beena,
        CatalogFilterKind.SystemE,
        CatalogFilterKind.SystemC,
        CatalogFilterKind.SystemC2,
        CatalogFilterKind.MegaTech,
        CatalogFilterKind.MegaPlay,
        CatalogFilterKind.Translations,
        CatalogFilterKind.Updates,
    ];

    private bool _suppressCombo;
    private readonly SemaphoreSlim _coverSemaphore = new(4, 4);
    private CancellationTokenSource? _coverCts;
    private CatalogFilterKind _activeFilter = CatalogFilterKind.All;
    private string _activeSourceKey = "all";
    private string _activeRegionCode = "ALL";
    private readonly List<string> _sourceKeys = ["all", "storm_team", "translations", "installed"];
    private static readonly string[] RegionOrder = ["ALL", "US", "EU", "JP", "WW", "BR", "KR"];
    private string _searchQuery = string.Empty;
    private bool _isLoading;
    private bool _isDownloading;
    private CancellationTokenSource? _downloadCts;

    public CatalogView()
    {
        Margin = new Thickness(16, 0, 16, 0);
        RowDefinitions = new RowDefinitions("Auto,Auto,Auto,*");

        // 1. Top Bar: Icon + Title + Update Badge, Search, Download Folder Picker, Refresh
        var topBar = new Grid
        {
            Margin = new Thickness(0, 8, 0, 8),
            ColumnDefinitions = new ColumnDefinitions("*,Auto,Auto,Auto"),
            ColumnSpacing = 8
        };

        var headerLeft = new StackPanel
        {
            Orientation = Orientation.Horizontal,
            Spacing = 10,
            VerticalAlignment = VerticalAlignment.Center
        };

        _headerIconBox = new Border
        {
            Width = 38,
            Height = 38,
            CornerRadius = new CornerRadius(10),
            BorderThickness = new Thickness(1),
            VerticalAlignment = VerticalAlignment.Center,
            Child = new AuroraVectorIcon
            {
                Kind = AuroraIconKind.WifiGlobe,
                Size = 20,
                HorizontalAlignment = HorizontalAlignment.Center,
                VerticalAlignment = VerticalAlignment.Center
            }
        };
        headerLeft.Children.Add(_headerIconBox);

        var titleCol = new StackPanel { Spacing = 2, VerticalAlignment = VerticalAlignment.Center };
        var titleRow = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 8, VerticalAlignment = VerticalAlignment.Center };
        _titleText = new TextBlock
        {
            Text = MegaLoc.T("CatalogTitle"),
            FontSize = 18,
            FontWeight = FontWeight.Black,
            Foreground = StormThemeBrushes.PrimaryText,
            VerticalAlignment = VerticalAlignment.Center
        };
        titleRow.Children.Add(_titleText);

        _headerUpdatesBadgeText = new TextBlock
        {
            Text = "0",
            FontSize = 10.5,
            FontWeight = FontWeight.Bold,
            Foreground = Brushes.White,
            VerticalAlignment = VerticalAlignment.Center
        };
        _headerUpdatesBadge = new Border
        {
            IsVisible = false,
            Padding = new Thickness(7, 2),
            CornerRadius = new CornerRadius(10),
            Background = new SolidColorBrush(Color.Parse("#10B981")),
            VerticalAlignment = VerticalAlignment.Center,
            Cursor = new Cursor(StandardCursorType.Hand),
            Child = _headerUpdatesBadgeText
        };
        _headerUpdatesBadge.PointerPressed += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            OpenUpdatesTab();
        };
        titleRow.Children.Add(_headerUpdatesBadge);
        titleCol.Children.Add(titleRow);

        _subtitleText = new TextBlock
        {
            Text = MegaLoc.T("CatalogSubtitle"),
            FontSize = 11.5,
            Foreground = StormThemeBrushes.SecondaryText,
            TextTrimming = TextTrimming.CharacterEllipsis
        };
        titleCol.Children.Add(_subtitleText);
        headerLeft.Children.Add(titleCol);
        topBar.Children.Add(headerLeft);

        _searchBox = new AuroraSearchBox
        {
            PlaceholderText = MegaLoc.T("CatalogSearchPlaceholder"),
            Width = 250,
            VerticalAlignment = VerticalAlignment.Center
        };
        _searchBox.TextChanged += (_, _) =>
        {
            _searchQuery = _searchBox.Text ?? string.Empty;
            RebuildCards();
        };
        topBar.Children.Add(_searchBox);
        Grid.SetColumn(_searchBox, 1);

        (_folderBtn, _folderLabel) = CreateHeaderButton(AuroraIconKind.FolderVault, BuildFolderButtonText(), async () => await PickDownloadFolderAsync());
        topBar.Children.Add(_folderBtn);
        Grid.SetColumn(_folderBtn, 2);

        (_refreshBtn, _refreshLabel) = CreateHeaderButton(AuroraIconKind.ResetCycle, MegaLoc.T("CatalogRefreshBtn"), () => _ = LoadCatalogAsync(forceRefresh: true));
        topBar.Children.Add(_refreshBtn);
        Grid.SetColumn(_refreshBtn, 3);

        Children.Add(topBar);

        // 2. Platform, Source/Team & Region Dropdown Selectors with bespoke icons on the left
        _platformCombo = new ComboBox
        {
            ItemTemplate = StormDropdownIcons.ItemTemplate,
            MinWidth = 240,
            MaxWidth = 340,
            Height = 34,
            CornerRadius = new CornerRadius(9),
            Margin = new Thickness(0, 0, 8, 6),
            VerticalAlignment = VerticalAlignment.Center,
        };
        _platformCombo.SelectionChanged += (_, _) =>
        {
            if (_suppressCombo || _platformCombo.SelectedIndex < 0) return;
            int idx = Math.Clamp(_platformCombo.SelectedIndex, 0, FilterOrder.Length - 1);
            AuroraTactileFeedbackService.Instance.PlayClick();
            _activeFilter = FilterOrder[idx];
            RebuildCards();
        };

        _sourceCombo = new ComboBox
        {
            ItemTemplate = StormDropdownIcons.ItemTemplate,
            MinWidth = 175,
            MaxWidth = 260,
            Height = 34,
            CornerRadius = new CornerRadius(9),
            Margin = new Thickness(0, 0, 8, 6),
            VerticalAlignment = VerticalAlignment.Center,
        };
        _sourceCombo.SelectionChanged += (_, _) =>
        {
            if (_suppressCombo || _sourceCombo.SelectedIndex < 0 || _sourceCombo.SelectedIndex >= _sourceKeys.Count) return;
            AuroraTactileFeedbackService.Instance.PlayClick();
            _activeSourceKey = _sourceKeys[_sourceCombo.SelectedIndex];
            RebuildCards();
        };

        _regionCombo = new ComboBox
        {
            ItemTemplate = StormDropdownIcons.ItemTemplate,
            MinWidth = 150,
            MaxWidth = 220,
            Height = 34,
            CornerRadius = new CornerRadius(9),
            Margin = new Thickness(0, 0, 0, 6),
            VerticalAlignment = VerticalAlignment.Center,
        };
        _regionCombo.SelectionChanged += (_, _) =>
        {
            if (_suppressCombo || _regionCombo.SelectedIndex < 0) return;
            int idx = Math.Clamp(_regionCombo.SelectedIndex, 0, RegionOrder.Length - 1);
            AuroraTactileFeedbackService.Instance.PlayClick();
            _activeRegionCode = RegionOrder[idx];
            RebuildCards();
        };

        var filtersBar = new WrapPanel
        {
            Orientation = Orientation.Horizontal,
            Margin = new Thickness(0, 0, 0, 2),
        };
        filtersBar.Children.Add(_platformCombo);
        filtersBar.Children.Add(_sourceCombo);
        filtersBar.Children.Add(_regionCombo);
        Children.Add(filtersBar);
        Grid.SetRow(filtersBar, 1);

        // 3. Active Download Banner
        _downloadBanner = new Border
        {
            IsVisible = false,
            Margin = new Thickness(0, 0, 0, 8),
            Padding = new Thickness(14, 10),
            CornerRadius = new CornerRadius(12),
            BorderThickness = new Thickness(1)
        };
        var dlGrid = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto"), RowDefinitions = new RowDefinitions("Auto,Auto,Auto"), ColumnSpacing = 12, RowSpacing = 6 };
        _dlTitleText = new TextBlock { FontSize = 12.5, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.PrimaryText, TextTrimming = TextTrimming.CharacterEllipsis };
        dlGrid.Children.Add(_dlTitleText);

        (_dlCancelBtn, _dlCancelLabel) = CreateHeaderButton(AuroraIconKind.WindowClose, MegaLoc.T("CatalogCancelBtn"), () => _downloadCts?.Cancel());
        _dlCancelBtn.Height = 28;
        dlGrid.Children.Add(_dlCancelBtn);
        Grid.SetColumn(_dlCancelBtn, 1);
        Grid.SetRowSpan(_dlCancelBtn, 3);

        _dlProgressBar = new ProgressBar { Minimum = 0, Maximum = 100, Value = 0, Height = 7 };
        dlGrid.Children.Add(_dlProgressBar);
        Grid.SetRow(_dlProgressBar, 1);

        var statsRow = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto,Auto"), ColumnSpacing = 10 };
        _dlStatsText = new TextBlock { FontSize = 11, Foreground = StormThemeBrushes.SecondaryText };
        _dlSpeedText = new TextBlock { FontSize = 11, Foreground = StormThemeBrushes.SecondaryText };
        _dlPercentText = new TextBlock { FontSize = 11, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.Accent };
        statsRow.Children.Add(_dlStatsText);
        statsRow.Children.Add(_dlSpeedText);
        Grid.SetColumn(_dlSpeedText, 1);
        statsRow.Children.Add(_dlPercentText);
        Grid.SetColumn(_dlPercentText, 2);
        dlGrid.Children.Add(statsRow);
        Grid.SetRow(statsRow, 2);

        _downloadBanner.Child = dlGrid;
        Children.Add(_downloadBanner);
        Grid.SetRow(_downloadBanner, 2);

        // 4. Responsive Cards Host
        _cardsWrap = new WrapPanel { Orientation = Orientation.Horizontal, HorizontalAlignment = HorizontalAlignment.Left };
        _emptyLabel = new TextBlock
        {
            Text = MegaLoc.T("CatalogEmptyMsg"),
            FontSize = 13,
            Foreground = StormThemeBrushes.SecondaryText,
            Margin = new Thickness(4, 20, 4, 20),
            IsVisible = false
        };
        var bodyStack = new StackPanel { Spacing = 8 };
        bodyStack.Children.Add(_emptyLabel);
        bodyStack.Children.Add(_cardsWrap);

        _scrollViewer = new ScrollViewer
        {
            Padding = new Thickness(0, 0, 18, 16),
            HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled,
            VerticalScrollBarVisibility = ScrollBarVisibility.Auto,
            Content = bodyStack
        };
        Children.Add(_scrollViewer);
        Grid.SetRow(_scrollViewer, 3);

        StormMegaUiState.Instance.RomUpdatesChanged += () => Dispatcher.UIThread.Post(() =>
        {
            UpdateChipLabelsAndStyles();
            RebuildCards();
        });
        StormMegaUiState.Instance.Library.LibraryChanged += () => Dispatcher.UIThread.Post(RebuildCards);
        StormMegaUiState.Instance.SettingsSaved += () => Dispatcher.UIThread.Post(() =>
        {
            _folderLabel.Text = BuildFolderButtonText();
        });
        MegaLoc.LanguageChanged += _ => Dispatcher.UIThread.Post(ApplyLocalization);
        StormThemeBrushes.BindTheme(this, ApplyThemeStyles);

        ApplyLocalization();
        ApplyThemeStyles();
    }

    public void OpenUpdatesTab()
    {
        _activeFilter = CatalogFilterKind.Updates;
        UpdateChipLabelsAndStyles();
        RebuildCards();
        _ = EnsureLoadedAsync();
    }

    public async Task EnsureLoadedAsync(bool forceRefresh = false)
    {
        if (!forceRefresh && StormMegaUiState.Instance.CatalogGames.Count > 0)
        {
            UpdateChipLabelsAndStyles();
            RebuildCards();
            return;
        }
        await LoadCatalogAsync(forceRefresh);
    }

    private async Task LoadCatalogAsync(bool forceRefresh)
    {
        if (_isLoading) return;
        _isLoading = true;
        Dispatcher.UIThread.Post(() =>
        {
            _emptyLabel.Text = MegaLoc.T("CatalogLoadingMsg");
            _emptyLabel.IsVisible = StormMegaUiState.Instance.CatalogGames.Count == 0;
        });

        try
        {
            await StormMegaUiState.Instance.RefreshCatalogAndUpdatesAsync(forceRefresh);
        }
        catch (Exception ex)
        {
            Dispatcher.UIThread.Post(() => StormMegaUiState.Instance.NotifyStatus(ex.Message));
        }
        finally
        {
            _isLoading = false;
            Dispatcher.UIThread.Post(() =>
            {
                UpdateChipLabelsAndStyles();
                RebuildCards();
            });
        }
    }

    private void ApplyLocalization()
    {
        _titleText.Text = MegaLoc.T("CatalogTitle");
        _subtitleText.Text = MegaLoc.T("CatalogSubtitle");
        _searchBox.PlaceholderText = MegaLoc.T("CatalogSearchPlaceholder");
        _refreshLabel.Text = MegaLoc.T("CatalogRefreshBtn");
        _folderLabel.Text = BuildFolderButtonText();
        _dlCancelLabel.Text = MegaLoc.T("CatalogCancelBtn");
        UpdateChipLabelsAndStyles();
        RebuildCards();
    }

    private void ApplyThemeStyles()
    {
        _headerIconBox.Background = StormThemeBrushes.RowSurface;
        _headerIconBox.BorderBrush = StormThemeBrushes.SubtleBorder;
        _titleText.Foreground = StormThemeBrushes.PrimaryText;
        _subtitleText.Foreground = StormThemeBrushes.SecondaryText;
        _emptyLabel.Foreground = StormThemeBrushes.SecondaryText;
        _refreshBtn.Background = StormThemeBrushes.RowSurface;
        _refreshBtn.BorderBrush = StormThemeBrushes.SubtleBorder;
        _refreshLabel.Foreground = StormThemeBrushes.PrimaryText;
        _folderBtn.Background = StormThemeBrushes.RowSurface;
        _folderBtn.BorderBrush = StormThemeBrushes.SubtleBorder;
        _folderLabel.Foreground = StormThemeBrushes.PrimaryText;
        _downloadBanner.Background = StormThemeBrushes.CardSurface;
        _downloadBanner.BorderBrush = new SolidColorBrush(StormThemeBrushes.AccentPrimaryColor);
        _dlProgressBar.Foreground = StormThemeBrushes.Accent;
        _dlTitleText.Foreground = StormThemeBrushes.PrimaryText;
        _dlStatsText.Foreground = StormThemeBrushes.SecondaryText;
        _dlSpeedText.Foreground = StormThemeBrushes.SecondaryText;
        _dlPercentText.Foreground = StormThemeBrushes.Accent;
        _dlCancelBtn.Background = StormThemeBrushes.RowSurface;
        _dlCancelBtn.BorderBrush = StormThemeBrushes.SubtleBorder;
        _dlCancelLabel.Foreground = StormThemeBrushes.PrimaryText;
        UpdateChipLabelsAndStyles();
        RebuildCards();
    }

    private string BuildFolderButtonText()
    {
        string dir = SgwCatalogService.ResolveTargetDirectory(StormMegaUiState.Instance.Settings);
        string leaf = Path.GetFileName(dir.TrimEnd(Path.DirectorySeparatorChar, Path.AltDirectorySeparatorChar));
        if (string.IsNullOrWhiteSpace(leaf)) leaf = dir;
        return $"{MegaLoc.T("CatalogFolderLabel")} {leaf}";
    }

    private async Task PickDownloadFolderAsync()
    {
        var top = TopLevel.GetTopLevel(this);
        if (top?.StorageProvider == null) return;

        var folders = await top.StorageProvider.OpenFolderPickerAsync(new FolderPickerOpenOptions
        {
            Title = MegaLoc.T("MenuScanFolder"),
            AllowMultiple = false
        });
        string? folder = folders.Count > 0 ? folders[0].TryGetLocalPath() : null;
        if (!string.IsNullOrWhiteSpace(folder) && Directory.Exists(folder))
        {
            var s = StormMegaUiState.Instance.Settings;
            s.RomDirectories.RemoveAll(d => string.Equals(d, folder, StringComparison.OrdinalIgnoreCase));
            s.RomDirectories.Insert(0, folder);
            StormMegaUiState.Instance.SaveSettings(notify: true);
            _folderLabel.Text = BuildFolderButtonText();
        }
    }

    private void UpdateChipLabelsAndStyles()
    {
        var allGames = StormMegaUiState.Instance.CatalogGames;
        static StormPlatform? FilterTargetPlatform(CatalogFilterKind k) => k switch
        {
            CatalogFilterKind.Genesis => StormPlatform.Genesis,
            CatalogFilterKind.MegaDrive => StormPlatform.MegaDrive,
            CatalogFilterKind.Nomad => StormPlatform.Nomad,
            CatalogFilterKind.TeraDrive => StormPlatform.TeraDrive,
            CatalogFilterKind.SegaCd => StormPlatform.SegaCd,
            CatalogFilterKind.MegaCd => StormPlatform.MegaCd,
            CatalogFilterKind.Sega32X => StormPlatform.Sega32X,
            CatalogFilterKind.MasterSystem => StormPlatform.MasterSystem,
            CatalogFilterKind.MarkIII => StormPlatform.MarkIII,
            CatalogFilterKind.GameGear => StormPlatform.GameGear,
            CatalogFilterKind.Sg1000 => StormPlatform.Sg1000,
            CatalogFilterKind.Sg1000II => StormPlatform.Sg1000II,
            CatalogFilterKind.Sc3000 => StormPlatform.Sc3000,
            CatalogFilterKind.Pico => StormPlatform.Pico,
            CatalogFilterKind.Beena => StormPlatform.Beena,
            CatalogFilterKind.SystemE => StormPlatform.SystemE,
            CatalogFilterKind.SystemC => StormPlatform.SystemC,
            CatalogFilterKind.SystemC2 => StormPlatform.SystemC2,
            CatalogFilterKind.MegaTech => StormPlatform.MegaTech,
            CatalogFilterKind.MegaPlay => StormPlatform.MegaPlay,
            _ => null,
        };
        int transCount = allGames.Count(g => g.IsTranslationRelease || g.HasTranslation || g.IsRussianTranslation);
        int updateCount = StormMegaUiState.Instance.AvailableRomUpdates.Count;
        _headerUpdatesBadge.IsVisible = updateCount > 0;
        _headerUpdatesBadgeText.Text = updateCount > 99 ? "99+" : updateCount.ToString(CultureInfo.InvariantCulture);

        var items = new List<DropdownOptionItem>(FilterOrder.Length);
        foreach (var kind in FilterOrder)
        {
            var targetPlat = FilterTargetPlatform(kind);
            string label = targetPlat is StormPlatform tp
                ? $"{tp.GetDisplayName()} ({allGames.Count(g => tp.MatchesLinkedGroup(g.Platform))})"
                : kind switch
                {
                    CatalogFilterKind.All => $"{MegaLoc.T("CatalogFilterAll")} ({allGames.Count})",
                    CatalogFilterKind.Translations => $"{MegaLoc.T("CatalogFilterTranslations")} ({transCount})",
                    CatalogFilterKind.Updates => string.Format(CultureInfo.InvariantCulture, MegaLoc.T("CatalogFilterUpdatesFmt"), updateCount),
                    _ => kind.ToString()
                };
            string iconFile = targetPlat is StormPlatform tpIcon
                ? StormDropdownIcons.IconFileForPlatform(tpIcon)
                : kind switch
                {
                    CatalogFilterKind.Translations => "ic_cat_translations.png",
                    _ => "ic_plat_all.png",
                };
            items.Add(new DropdownOptionItem(label, iconFile));
        }

        var otherTeams = allGames
            .Where(g => !g.IsStormTeam && !string.IsNullOrWhiteSpace(g.EffectiveTranslator))
            .Select(g => g.EffectiveTranslator.Trim())
            .Where(t => !string.Equals(t, "STORM TEAM", StringComparison.OrdinalIgnoreCase))
            .Distinct(StringComparer.OrdinalIgnoreCase)
            .OrderBy(t => t, StringComparer.OrdinalIgnoreCase)
            .ToList();

        _sourceKeys.Clear();
        _sourceKeys.Add("all");
        _sourceKeys.Add("storm_team");
        _sourceKeys.Add("translations");
        _sourceKeys.Add("installed");
        var sourceItems = new List<DropdownOptionItem>
        {
            new(MegaLoc.T("CatalogFilterAll"), StormDropdownIcons.IconFileForSource("all")),
            new("STORM TEAM", StormDropdownIcons.IconFileForSource("storm_team")),
            new(MegaLoc.T("CatalogFilterTranslations"), StormDropdownIcons.IconFileForSource("translations")),
            new(MegaLoc.T("CatalogFilterInstalled"), StormDropdownIcons.IconFileForSource("installed")),
        };
        foreach (string team in otherTeams)
        {
            _sourceKeys.Add("team:" + team);
            sourceItems.Add(new DropdownOptionItem(team, StormDropdownIcons.IconFileForSource(team)));
        }

        var regionItems = RegionOrder.Select(code =>
        {
            string rLabel = code switch
            {
                "ALL" => MegaLoc.T("CatalogFilterRegionAll"),
                "US" => MegaLoc.T("RegionUsa"),
                "EU" => MegaLoc.T("RegionEurope"),
                "JP" => MegaLoc.T("RegionJapan"),
                "WW" => MegaLoc.T("RegionWorld"),
                "BR" => "BRA",
                "KR" => "KOR",
                _ => code,
            };
            return new DropdownOptionItem(rLabel, StormDropdownIcons.IconFileForRegion(code));
        }).ToList();

        _suppressCombo = true;
        try
        {
            _platformCombo.ItemsSource = items;
            int selIdx = Array.IndexOf(FilterOrder, _activeFilter);
            _platformCombo.SelectedIndex = selIdx >= 0 ? selIdx : 0;

            _sourceCombo.ItemsSource = sourceItems;
            int srcIdx = _sourceKeys.FindIndex(k => string.Equals(k, _activeSourceKey, StringComparison.OrdinalIgnoreCase));
            if (srcIdx < 0)
            {
                _activeSourceKey = "all";
                srcIdx = 0;
            }
            _sourceCombo.SelectedIndex = srcIdx;

            _regionCombo.ItemsSource = regionItems;
            int regIdx = Array.IndexOf(RegionOrder, _activeRegionCode);
            _regionCombo.SelectedIndex = regIdx >= 0 ? regIdx : 0;
        }
        finally
        {
            _suppressCombo = false;
        }
    }

    private void RebuildCards()
    {
        _coverCts?.Cancel();
        _coverCts?.Dispose();
        _coverCts = new CancellationTokenSource();
        var coverCt = _coverCts.Token;

        _cardsWrap.Children.Clear();

        var state = StormMegaUiState.Instance;
        var allGames = state.CatalogGames;
        var updatesList = state.AvailableRomUpdates.Values.ToList();
        var library = state.Library.AllRoms;

        static bool MatchesUpdate(SgwGameUpdateInfo u, SgwCatalogGame g) =>
            u.RemoteGame.Platform == g.Platform &&
            u.RemoteGame.GameId == g.GameId &&
            u.RemoteGame.IsTranslationRelease == g.IsTranslationRelease &&
            (g.TranslationReleaseId <= 0 || u.RemoteGame.TranslationReleaseId <= 0 || u.RemoteGame.TranslationReleaseId == g.TranslationReleaseId);

        IEnumerable<SgwCatalogGame> filtered = _activeFilter switch
        {
            CatalogFilterKind.All => allGames,
            CatalogFilterKind.Genesis => allGames.Where(g => StormPlatform.Genesis.MatchesLinkedGroup(g.Platform)),
            CatalogFilterKind.MegaDrive => allGames.Where(g => StormPlatform.MegaDrive.MatchesLinkedGroup(g.Platform)),
            CatalogFilterKind.Nomad => allGames.Where(g => StormPlatform.Nomad.MatchesLinkedGroup(g.Platform)),
            CatalogFilterKind.TeraDrive => allGames.Where(g => StormPlatform.TeraDrive.MatchesLinkedGroup(g.Platform)),
            CatalogFilterKind.SegaCd => allGames.Where(g => StormPlatform.SegaCd.MatchesLinkedGroup(g.Platform)),
            CatalogFilterKind.MegaCd => allGames.Where(g => StormPlatform.MegaCd.MatchesLinkedGroup(g.Platform)),
            CatalogFilterKind.Sega32X => allGames.Where(g => g.Platform == StormPlatform.Sega32X),
            CatalogFilterKind.MasterSystem => allGames.Where(g => g.Platform == StormPlatform.MasterSystem),
            CatalogFilterKind.MarkIII => allGames.Where(g => g.Platform == StormPlatform.MarkIII),
            CatalogFilterKind.GameGear => allGames.Where(g => g.Platform == StormPlatform.GameGear),
            CatalogFilterKind.Sg1000 => allGames.Where(g => StormPlatform.Sg1000.MatchesLinkedGroup(g.Platform)),
            CatalogFilterKind.Sg1000II => allGames.Where(g => StormPlatform.Sg1000II.MatchesLinkedGroup(g.Platform)),
            CatalogFilterKind.Sc3000 => allGames.Where(g => g.Platform == StormPlatform.Sc3000),
            CatalogFilterKind.Pico => allGames.Where(g => StormPlatform.Pico.MatchesLinkedGroup(g.Platform)),
            CatalogFilterKind.Beena => allGames.Where(g => StormPlatform.Beena.MatchesLinkedGroup(g.Platform)),
            CatalogFilterKind.SystemE => allGames.Where(g => g.Platform == StormPlatform.SystemE),
            CatalogFilterKind.SystemC => allGames.Where(g => g.Platform == StormPlatform.SystemC),
            CatalogFilterKind.SystemC2 => allGames.Where(g => g.Platform == StormPlatform.SystemC2),
            CatalogFilterKind.MegaTech => allGames.Where(g => g.Platform == StormPlatform.MegaTech),
            CatalogFilterKind.MegaPlay => allGames.Where(g => g.Platform == StormPlatform.MegaPlay),
            CatalogFilterKind.Translations => allGames.Where(g => g.IsTranslationRelease || g.HasTranslation || g.IsRussianTranslation),
            CatalogFilterKind.Updates => updatesList.GroupBy(u => $"{u.RemoteGame.Platform}|{u.RemoteGame.GameId}|{u.RemoteGame.IsTranslationRelease}|{u.RemoteGame.TranslationReleaseId}").Select(g => g.First().RemoteGame),
            _ => allGames
        };

        if (!string.Equals(_activeSourceKey, "all", StringComparison.OrdinalIgnoreCase))
        {
            filtered = _activeSourceKey.ToLowerInvariant() switch
            {
                "storm_team" => filtered.Where(g => g.IsStormTeam),
                "translations" => filtered.Where(g => g.IsTranslationRelease || g.HasTranslation || g.IsRussianTranslation),
                "installed" => filtered.Where(g =>
                {
                    var st = state.CatalogService.EvaluateGameStatus(g, library, updatesList);
                    return st == SgwEntryStatus.Installed || st == SgwEntryStatus.UpdateAvailable;
                }),
                _ when _activeSourceKey.StartsWith("team:", StringComparison.OrdinalIgnoreCase) =>
                    filtered.Where(g => !g.IsStormTeam &&
                        string.Equals(g.EffectiveTranslator.Trim(), _activeSourceKey.Substring(5), StringComparison.OrdinalIgnoreCase)),
                _ => filtered,
            };
        }

        if (!string.Equals(_activeRegionCode, "ALL", StringComparison.OrdinalIgnoreCase))
        {
            filtered = filtered.Where(g => MatchesRegionCode(g, _activeRegionCode));
        }

        if (!string.IsNullOrWhiteSpace(_searchQuery))
        {
            string q = _searchQuery.Trim();
            filtered = filtered.Where(g => MatchesQuery(g, q));
        }

        var list = filtered.Take(240).ToList();
        if (list.Count == 0)
        {
            string? err = state.CatalogService.LastCatalogError;
            _emptyLabel.Text = _isLoading
                ? MegaLoc.T("CatalogLoadingMsg")
                : (!string.IsNullOrWhiteSpace(err) && allGames.Count == 0 ? err : MegaLoc.T("CatalogEmptyMsg"));
            _emptyLabel.IsVisible = true;
            return;
        }

        _emptyLabel.IsVisible = false;

        foreach (var game in list)
        {
            var updateInfo = updatesList.FirstOrDefault(u => MatchesUpdate(u, game));
            var status = state.CatalogService.EvaluateGameStatus(game, library, updatesList);
            if (updateInfo != null && status != SgwEntryStatus.UpdateAvailable)
            {
                status = SgwEntryStatus.UpdateAvailable;
            }
            _cardsWrap.Children.Add(BuildCatalogCard(game, updateInfo, status, coverCt));
        }
    }

    private static bool MatchesRegionCode(SgwCatalogGame g, string targetCode)
    {
        foreach (string raw in SgwCatalogService.SplitRegionStrings(g.Regions))
        {
            string norm = raw.Trim().ToUpperInvariant() switch
            {
                "US" or "USA" or "U" => "US",
                "EU" or "EUR" or "EUROPE" or "E" => "EU",
                "JP" or "JPN" or "JAPAN" or "J" => "JP",
                "WW" or "WORLD" or "W" or "WLD" => "WW",
                "BR" or "BRA" or "BRAZIL" => "BR",
                "KR" or "KOR" or "KOREA" => "KR",
                var x => x,
            };
            if (string.Equals(norm, targetCode, StringComparison.OrdinalIgnoreCase))
            {
                return true;
            }
        }
        return false;
    }

    private static bool MatchesQuery(SgwCatalogGame g, string q)
    {
        return g.Title.Contains(q, StringComparison.OrdinalIgnoreCase) ||
               g.CodeName.Contains(q, StringComparison.OrdinalIgnoreCase) ||
               g.SerialId.Contains(q, StringComparison.OrdinalIgnoreCase) ||
               g.EffectiveTranslator.Contains(q, StringComparison.OrdinalIgnoreCase) ||
               g.OriginalTitle.Contains(q, StringComparison.OrdinalIgnoreCase);
    }

    private Control BuildCatalogCard(SgwCatalogGame game, SgwGameUpdateInfo? updateInfo, SgwEntryStatus status, CancellationToken coverCt)
    {
        Color platColor = BentoRomCard.GetPlatformBadgeColor(game.Platform);
        Color stormGreen = Color.Parse("#10B981");

        var card = new AuroraGlassCard
        {
            Width = 368,
            Margin = new Thickness(0, 0, 12, 12),
            Padding = new Thickness(14),
            SpotlightEnabled = true
        };

        var root = new StackPanel { Spacing = 10 };

        // 1. Header Row: Cover + Title + Badges
        var topRow = new Grid { ColumnDefinitions = new ColumnDefinitions("72,*"), ColumnSpacing = 12 };

        var coverBox = new Border
        {
            Width = 72,
            Height = 86,
            CornerRadius = new CornerRadius(10),
            ClipToBounds = true,
            BorderThickness = new Thickness(1),
            BorderBrush = new SolidColorBrush(Color.FromArgb(140, platColor.R, platColor.G, platColor.B)),
            Background = new LinearGradientBrush
            {
                StartPoint = new RelativePoint(0, 0, RelativeUnit.Relative),
                EndPoint = new RelativePoint(1, 1, RelativeUnit.Relative),
                GradientStops =
                {
                    new GradientStop(Color.FromArgb(80, platColor.R, platColor.G, platColor.B), 0.0),
                    new GradientStop(StormThemeBrushes.IsDark ? Color.FromArgb(180, 12, 16, 28) : Color.FromArgb(225, 241, 245, 249), 1.0)
                }
            }
        };

        var coverLayer = new Grid();
        var placeholderIcon = new AuroraVectorIcon
        {
            Kind = game.HasTranslation ? AuroraIconKind.AiTranslatorSpark : AuroraIconKind.RomCartridge,
            Size = 26,
            CustomColorOverride = new SolidColorBrush(game.IsStormTeam ? stormGreen : platColor),
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Center
        };
        coverLayer.Children.Add(placeholderIcon);
        var coverImg = new Image { Stretch = Stretch.UniformToFill };
        coverLayer.Children.Add(coverImg);
        coverBox.Child = coverLayer;
        topRow.Children.Add(coverBox);

        LoadCoverAsync(game, coverImg, placeholderIcon, coverCt);

        var infoCol = new StackPanel { Spacing = 5, VerticalAlignment = VerticalAlignment.Center };
        infoCol.Children.Add(new TextBlock
        {
            Text = game.Title,
            FontSize = 13.5,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.PrimaryText,
            MaxLines = 2,
            TextWrapping = TextWrapping.Wrap,
            TextTrimming = TextTrimming.CharacterEllipsis
        });

        var badges = new WrapPanel { Orientation = Orientation.Horizontal };
        if (game.IsStormTeam)
        {
            badges.Children.Add(BentoRomCard.CreateTagBadge("STORM TEAM", stormGreen, true));
        }
        else if (game.HasTranslation || game.IsRussianTranslation)
        {
            badges.Children.Add(BentoRomCard.CreateTagBadge("RUS", Color.Parse("#EC4899"), true));
        }
        if (game.HasRetroAchievements)
        {
            badges.Children.Add(BentoRomCard.CreateTagBadge("RetroAchievements", Color.Parse("#F59E0B"), true));
        }
        if (badges.Children.Count > 0)
        {
            infoCol.Children.Add(badges);
        }

        if (updateInfo != null)
        {
            string reasonKey = updateInfo.Kind switch
            {
                SgwUpdateKind.TranslationAvailable => "CatalogReasonRusAvailable",
                SgwUpdateKind.TranslationUpdate => "CatalogReasonTransUpdate",
                _ => game.IsTranslationRelease ? "CatalogReasonTransUpdate" : "CatalogReasonNewVersion",
            };
            infoCol.Children.Add(new TextBlock
            {
                Text = $"{MegaLoc.T(reasonKey)} ({updateInfo.LocalVersion} -> {updateInfo.RemoteVersion})",
                FontSize = 11,
                FontWeight = FontWeight.SemiBold,
                Foreground = new SolidColorBrush(stormGreen),
                TextWrapping = TextWrapping.Wrap
            });
        }

        topRow.Children.Add(infoCol);
        Grid.SetColumn(infoCol, 1);
        root.Children.Add(topRow);

        // 2. Separator
        root.Children.Add(new Border
        {
            Height = 1,
            Background = StormThemeBrushes.SubtleBorder
        });

        // 3. Aligned Metadata Table (Exact 7 SGW Fields, hiding empty rows)
        var metaGrid = new Grid
        {
            ColumnDefinitions = new ColumnDefinitions("142,*"),
            ColumnSpacing = 8,
            RowSpacing = 3
        };

        void AddMetaRow(string label, string? value, IBrush? valueBrush = null)
        {
            if (string.IsNullOrWhiteSpace(value)) return;
            int r = metaGrid.RowDefinitions.Count;
            metaGrid.RowDefinitions.Add(new RowDefinition(GridLength.Auto));

            var lbl = new TextBlock
            {
                Text = label,
                FontSize = 11,
                Foreground = StormThemeBrushes.SecondaryText,
                TextTrimming = TextTrimming.CharacterEllipsis,
                VerticalAlignment = VerticalAlignment.Top
            };
            var val = new TextBlock
            {
                Text = value,
                FontSize = 11,
                FontWeight = FontWeight.SemiBold,
                Foreground = valueBrush ?? StormThemeBrushes.PrimaryText,
                TextWrapping = TextWrapping.Wrap,
                VerticalAlignment = VerticalAlignment.Top
            };
            metaGrid.Children.Add(lbl);
            Grid.SetRow(lbl, r);
            metaGrid.Children.Add(val);
            Grid.SetRow(val, r);
            Grid.SetColumn(val, 1);
        }

        var splitRegions = SgwCatalogService.SplitRegionStrings(game.Regions);
        if (splitRegions.Count > 0)
        {
            AddMetaRow(MegaLoc.T("CatalogMetaRegion"), string.Join(", ", splitRegions.Select(MegaLoc.LocalizeRegion)));
        }
        AddMetaRow(MegaLoc.T("CatalogMetaVersion"), game.CleanVersion);
        AddMetaRow(MegaLoc.T("CatalogMetaCodeName"), game.CodeName);
        AddMetaRow(MegaLoc.T("CatalogMetaTitleId"), game.SerialId);

        string translatorBase = game.EffectiveTranslator;
        if (!string.IsNullOrWhiteSpace(translatorBase))
        {
            string translatorDisplay = translatorBase;
            if (game.IsStormTeam || game.HasTranslation)
            {
                string transType = game.DisplayTranslationType;
                string? pctPart = game.TranslationProgress.HasValue ? $"{game.TranslationProgress.Value}%" : null;
                string coverage = string.Join(" ", new[] { transType, pctPart }.Where(x => !string.IsNullOrWhiteSpace(x)));
                if (!string.IsNullOrWhiteSpace(coverage))
                {
                    translatorDisplay = $"{translatorBase} ({coverage})";
                }
            }
            AddMetaRow(
                MegaLoc.T("CatalogMetaTranslator"),
                translatorDisplay,
                (game.IsStormTeam || game.HasTranslation) ? new SolidColorBrush(stormGreen) : null);
        }

        AddMetaRow(MegaLoc.T("CatalogMetaTranslationVersion"), game.CleanTranslationVersion);
        if (game.FileSizeBytes > 0 || (!string.IsNullOrWhiteSpace(game.SizeText) && game.DisplaySize != "-"))
        {
            AddMetaRow(MegaLoc.T("CatalogMetaSize"), game.DisplaySize);
        }

        root.Children.Add(metaGrid);

        // 4. Expandable Translation Notes / Changelog / Fixes (for STORM TEAM & translated releases)
        string notes = !string.IsNullOrWhiteSpace(game.TranslationNotes)
            ? game.TranslationNotes
            : string.Join("\n", new[] { game.Changelog, game.Fixes }.Where(s => !string.IsNullOrWhiteSpace(s)).Distinct());

        if (!string.IsNullOrWhiteSpace(notes) && (game.IsStormTeam || game.IsTranslationRelease))
        {
            var notesCard = new Border
            {
                CornerRadius = new CornerRadius(8),
                Padding = new Thickness(10, 7),
                Background = StormThemeBrushes.RowSurface,
                BorderBrush = StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1),
                Cursor = new Cursor(StandardCursorType.Hand)
            };
            var notesStack = new StackPanel { Spacing = 6 };
            var notesHeader = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto") };
            var notesToggleLabel = new TextBlock
            {
                Text = MegaLoc.T("CatalogNotesShow"),
                FontSize = 11,
                FontWeight = FontWeight.SemiBold,
                Foreground = new SolidColorBrush(stormGreen),
                VerticalAlignment = VerticalAlignment.Center
            };
            var chevron = new TextBlock
            {
                Text = "+",
                FontSize = 12,
                FontWeight = FontWeight.Bold,
                Foreground = new SolidColorBrush(stormGreen),
                VerticalAlignment = VerticalAlignment.Center
            };
            notesHeader.Children.Add(notesToggleLabel);
            notesHeader.Children.Add(chevron);
            Grid.SetColumn(chevron, 1);

            var notesBody = new TextBlock
            {
                Text = notes,
                FontSize = 11,
                Foreground = StormThemeBrushes.BodyText,
                TextWrapping = TextWrapping.Wrap,
                IsVisible = false
            };

            notesStack.Children.Add(notesHeader);
            notesStack.Children.Add(notesBody);
            notesCard.Child = notesStack;

            notesCard.PointerPressed += (_, _) =>
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                bool expanded = !notesBody.IsVisible;
                notesBody.IsVisible = expanded;
                notesToggleLabel.Text = MegaLoc.T(expanded ? "CatalogNotesHide" : "CatalogNotesShow");
                chevron.Text = expanded ? "-" : "+";
            };
            root.Children.Add(notesCard);
        }

        // 5. Action Button Row (UpdateAvailable: green "Обновить", Installed: green-tinted "Установлена", NotInstalled: red "Скачать")
        bool canDownload = !_isDownloading && (game.FileExists || !string.IsNullOrWhiteSpace(game.DownloadUrl));
        Color stormRed = Color.Parse("#EF4444");

        IBrush btnBg;
        IBrush btnBorder;
        IBrush btnFg;
        string btnLabel;

        switch (status)
        {
            case SgwEntryStatus.UpdateAvailable:
                btnBg = new SolidColorBrush(stormGreen);
                btnBorder = new SolidColorBrush(stormGreen);
                btnFg = Brushes.White;
                btnLabel = MegaLoc.T("CatalogUpdateBtn");
                break;
            case SgwEntryStatus.Installed:
                btnBg = new SolidColorBrush(Color.FromArgb(36, stormGreen.R, stormGreen.G, stormGreen.B));
                btnBorder = new SolidColorBrush(stormGreen);
                btnFg = new SolidColorBrush(stormGreen);
                btnLabel = MegaLoc.T("CatalogInstalledBadge");
                break;
            default:
                btnBg = new SolidColorBrush(stormRed);
                btnBorder = new SolidColorBrush(stormRed);
                btnFg = Brushes.White;
                btnLabel = MegaLoc.T("CatalogDownloadBtn");
                break;
        }

        var actionBtn = new Border
        {
            Height = 36,
            HorizontalAlignment = HorizontalAlignment.Stretch,
            CornerRadius = new CornerRadius(9),
            Background = btnBg,
            BorderBrush = btnBorder,
            BorderThickness = new Thickness(1),
            Opacity = canDownload ? 1.0 : 0.5,
            Cursor = canDownload ? new Cursor(StandardCursorType.Hand) : new Cursor(StandardCursorType.Arrow),
            Child = new TextBlock
            {
                Text = btnLabel,
                FontSize = 12,
                FontWeight = FontWeight.Bold,
                Foreground = btnFg,
                HorizontalAlignment = HorizontalAlignment.Center,
                VerticalAlignment = VerticalAlignment.Center
            }
        };

        if (status == SgwEntryStatus.UpdateAvailable && updateInfo != null)
        {
            ToolTip.SetTip(actionBtn, MegaLoc.T("CatalogUpdateTooltip"));
        }

        if (canDownload)
        {
            actionBtn.PointerPressed += async (_, _) =>
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                await StartCatalogDownloadAsync(game, updateInfo?.LocalRom);
            };
        }

        root.Children.Add(actionBtn);

        card.Content = root;
        return card;
    }

    protected override void OnDetachedFromVisualTree(VisualTreeAttachmentEventArgs e)
    {
        _coverCts?.Cancel();
        _coverCts?.Dispose();
        _coverCts = null;
        _downloadCts?.Cancel();
        base.OnDetachedFromVisualTree(e);
    }

    private void LoadCoverAsync(SgwCatalogGame game, Image targetImage, Control fallback, CancellationToken ct)
    {
        if (game.GameId <= 0 || ct.IsCancellationRequested) return;
        _ = Task.Run(async () =>
        {
            bool acquired = false;
            try
            {
                await _coverSemaphore.WaitAsync(ct).ConfigureAwait(false);
                acquired = true;
                if (ct.IsCancellationRequested) return;
                string? path = await StormMegaUiState.Instance.CatalogService.GetOrDownloadCoverPathAsync(game, ct).ConfigureAwait(false);
                if (ct.IsCancellationRequested || string.IsNullOrWhiteSpace(path)) return;
                await Dispatcher.UIThread.InvokeAsync(() =>
                {
                    if (ct.IsCancellationRequested) return;
                    var bmp = BitmapHelper.LoadBitmapCached(path);
                    if (bmp != null)
                    {
                        targetImage.Source = bmp;
                        fallback.IsVisible = false;
                    }
                });
            }
            catch (OperationCanceledException)
            {
            }
            finally
            {
                if (acquired) _coverSemaphore.Release();
            }
        }, ct);
    }

    private async Task StartCatalogDownloadAsync(SgwCatalogGame game, MegaRomRecord? replacingRom)
    {
        if (_isDownloading) return;
        _isDownloading = true;
        _downloadCts = new CancellationTokenSource();

        _dlTitleText.Text = string.Format(CultureInfo.InvariantCulture, MegaLoc.T("CatalogDownloadingFmt"), game.Title);
        _dlProgressBar.Value = 0;
        _dlProgressBar.IsIndeterminate = game.FileSizeBytes <= 0;
        _dlStatsText.Text = game.DisplaySize;
        _dlSpeedText.Text = string.Empty;
        _dlPercentText.Text = string.Empty;
        _downloadBanner.IsVisible = true;
        RebuildCards();

        var progress = new Progress<SgwDownloadProgress>(p =>
        {
            Dispatcher.UIThread.Post(() =>
            {
                long total = p.TotalBytes > 0 ? p.TotalBytes : game.FileSizeBytes;
                if (total > 1)
                {
                    _dlProgressBar.IsIndeterminate = false;
                    double pct = Math.Clamp((double)p.DownloadedBytes * 100.0 / total, 0.0, 100.0);
                    _dlProgressBar.Value = pct;
                    _dlStatsText.Text = MegaLoc.Format(
                        "ProgressMbOfMbFmt",
                        p.DownloadedBytes / (1024.0 * 1024.0),
                        total / (1024.0 * 1024.0));
                    _dlPercentText.Text = $"{(int)pct}%";
                }
                else if (!string.IsNullOrWhiteSpace(p.StatusText))
                {
                    _dlStatsText.Text = p.StatusText;
                }
                _dlSpeedText.Text = p.SpeedMbPerSec > 0.05
                    ? string.Format(CultureInfo.InvariantCulture, MegaLoc.T("UpdateSpeedMbFmt"), p.SpeedMbPerSec)
                    : string.Empty;
            });
        });

        try
        {
            var res = await StormMegaUiState.Instance.DownloadCatalogGameAsync(game, replacingRom, progress, _downloadCts.Token);
            if (!res.Success)
            {
                string errText = res.HttpStatusCode == 404
                    ? MegaLoc.T("CatalogHttp404Error")
                    : (res.ErrorMessage ?? MegaLoc.T("CommonError"));
                StormMegaUiState.Instance.NotifyStatus(errText);
            }
        }
        catch (OperationCanceledException)
        {
            StormMegaUiState.Instance.NotifyStatus(MegaLoc.T("CatalogCancelBtn"));
        }
        catch (Exception ex)
        {
            StormMegaUiState.Instance.NotifyStatus(ex.Message);
        }
        finally
        {
            _isDownloading = false;
            _downloadBanner.IsVisible = false;
            _downloadCts?.Dispose();
            _downloadCts = null;
            UpdateChipLabelsAndStyles();
            RebuildCards();
        }
    }

    private static (Border Btn, TextBlock Label) CreateHeaderButton(AuroraIconKind icon, string label, Action onClick)
    {
        var btn = new Border
        {
            Height = 32,
            Padding = new Thickness(10, 4),
            CornerRadius = new CornerRadius(8),
            Background = StormThemeBrushes.RowSurface,
            BorderBrush = StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1),
            Cursor = new Cursor(StandardCursorType.Hand)
        };
        var row = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 6, VerticalAlignment = VerticalAlignment.Center };
        row.Children.Add(new AuroraVectorIcon { Kind = icon, Size = 14, VerticalAlignment = VerticalAlignment.Center });
        var tb = new TextBlock
        {
            Text = label,
            FontSize = 11.5,
            FontWeight = FontWeight.Medium,
            Foreground = StormThemeBrushes.PrimaryText,
            VerticalAlignment = VerticalAlignment.Center
        };
        row.Children.Add(tb);
        btn.Child = row;
        btn.PointerPressed += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            onClick();
        };
        return (btn, tb);
    }
}
