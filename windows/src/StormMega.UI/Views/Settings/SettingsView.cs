// Copyright (c) 2026 STORM TEAM. All rights reserved.

// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Diagnostics;
using Avalonia;
using Avalonia.Controls;
using Avalonia.Controls.Primitives;
using Avalonia.Input;
using Avalonia.Input.Platform;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Platform.Storage;
using Avalonia.Threading;
using Storm.AuroraFluid.Kit.Controls;
using Storm.AuroraFluid.Kit.Icons;
using Storm.AuroraFluid.Kit.Services;
using Storm.AuroraFluid.Kit.Themes;
using StormMega.Core.Configuration;
using StormMega.Core.Engine;
using StormMega.Core.Input;
using StormMega.Core.Localization;
using StormMega.Core.Native;
using StormMega.Core.Paths;
using StormMega.UI.Common;
using StormMega.UI.Views.Emulation;
using StormMega.UI.Views.Modals;

namespace StormMega.UI.Views.Settings;

/// <summary>
/// Full Settings View covering Unified Core (BIOS + ROM Folders + Run-Ahead + Rewind),
/// Video (CRT NTSC & 7-mode Color Correction + LCD Ghosting + RetroArch Shaders + FSR),
/// Audio (48kHz + High-Pass + Hermite + DRC + 6-Channel Mixer),
/// Per-System 3D Skins & Overlays, Input (Keyboard with theme-aware 3D keycaps + XInput),
/// RetroAchievements, and 9 STORM Themes / 13 Accents / 10 Fonts / 11 Languages / Dual-Mirror Updater.
/// </summary>
public class SettingsView : Grid
{
    private readonly AuroraSearchBox _searchBox;
    private readonly ScrollViewer _tabsScroll;
    private readonly StackPanel _tabsRail;
    private readonly AuroraGlassCard _glassCard;
    private readonly ContentControl _contentPresenter;
    private readonly TextBlock _savedFeedbackText;
    private readonly TextBlock _savePillLabel;
    private readonly DispatcherTimer _saveDebounceTimer;
    private readonly List<(int Index, AuroraIconKind Icon, string Title, Border Button)> _tabButtons = [];

    private int _activeTabIndex;
    private string _filterQuery = string.Empty;
    private string? _listeningActionKey;
    private string? _listeningGamepadActionKey;
    private bool _listeningGamepadIsButtonBind;
    private DispatcherTimer? _gamepadCaptureTimer;
    private bool _pendingDebouncedBanner;
    private bool _isCompactLayout;
    private bool _isWideInputCols = true;
    private string _lastRefreshSignature = string.Empty;
    private UniformGrid? _inputBindingsGrid;

    private StormLinkMode _mpSelectedMode = StormLinkMode.LanHost;
    private readonly List<MegaLanRoomInfo> _discoveredRooms = [];
    private string _mpFeedback = string.Empty;
    private bool _pendingHardcoreConfirm;
    private bool _fsr3BlockedNotice;
    private TextBlock? _videoRendererTitle;
    private ScrollViewer? _activeTabScroll;
    private StormPlatform _selectedSkinPlatform = StormPlatform.MegaDrive;
    private int _selectedInputPlayer; // 0 = Player 1, 1 = Player 2

    public void FocusSearchBox() => _searchBox.Focus();
    public void RefreshAllContent() => RefreshTabLabelsAndContent(force: true);

    public SettingsView()
    {
        Focusable = true;
        Margin = new Thickness(16, 8, 16, 12);
        RowDefinitions = new RowDefinitions("Auto,*");
        ColumnDefinitions = new ColumnDefinitions("268,*");

        _saveDebounceTimer = new DispatcherTimer { Interval = TimeSpan.FromMilliseconds(250) };
        _saveDebounceTimer.Tick += (_, _) =>
        {
            _saveDebounceTimer.Stop();
            CommitSave(_pendingDebouncedBanner);
            _pendingDebouncedBanner = false;
        };

        var topHeader = new Grid
        {
            ColumnDefinitions = new ColumnDefinitions("*,Auto"),
            ColumnSpacing = 14,
            Margin = new Thickness(0, 0, 0, 10)
        };

        _searchBox = new AuroraSearchBox
        {
            PlaceholderText = MegaLoc.T("SearchSettingsPlaceholder"),
            HotkeyHint = "Ctrl+F",
            Height = 36,
            HorizontalAlignment = HorizontalAlignment.Stretch
        };
        _searchBox.TextChanged += (_, _) =>
        {
            _filterQuery = _searchBox.Text ?? string.Empty;
            LoadTab(_activeTabIndex);
        };
        topHeader.Children.Add(_searchBox);

        var topRight = new StackPanel
        {
            Orientation = Orientation.Horizontal,
            Spacing = 12,
            HorizontalAlignment = HorizontalAlignment.Right,
            VerticalAlignment = VerticalAlignment.Center
        };
        _savedFeedbackText = new TextBlock
        {
            Text = string.Empty,
            FontSize = 11.5,
            FontWeight = FontWeight.SemiBold,
            Foreground = GetSuccessTextBrush(),
            VerticalAlignment = VerticalAlignment.Center,
            IsVisible = false
        };
        topRight.Children.Add(_savedFeedbackText);

        var savePill = new Border
        {
            Height = 36,
            CornerRadius = new CornerRadius(8),
            Background = new SolidColorBrush(Color.FromArgb(40, 16, 185, 129)),
            BorderBrush = new SolidColorBrush(Color.Parse("#10B981")),
            BorderThickness = new Thickness(1),
            Padding = new Thickness(14, 0),
            Cursor = new Cursor(StandardCursorType.Hand)
        };
        var spStack = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 6, VerticalAlignment = VerticalAlignment.Center };
        spStack.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.CheckSuccess, Size = 14, VerticalAlignment = VerticalAlignment.Center });
        _savePillLabel = new TextBlock
        {
            Text = MegaLoc.T("SaveSettingsBtn"),
            FontSize = 11.5,
            FontWeight = FontWeight.Bold,
            Foreground = GetSuccessTextBrush(),
            VerticalAlignment = VerticalAlignment.Center
        };
        spStack.Children.Add(_savePillLabel);
        savePill.Child = spStack;
        savePill.PointerPressed += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayAchievementChime();
            CommitSave(showBanner: true);
        };
        StormTooltipHelper.SetTip(savePill, MegaLoc.T("SaveSettingsBtn"));
        topRight.Children.Add(savePill);
        topHeader.Children.Add(topRight);
        Grid.SetColumn(topRight, 1);

        Children.Add(topHeader);

        Grid.SetColumnSpan(topHeader, 2);

        _tabsScroll = new ScrollViewer
        {
            Padding = new Thickness(0, 0, 10, 0),
            HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled,
            VerticalScrollBarVisibility = ScrollBarVisibility.Auto
        };
        _tabsRail = new StackPanel { Spacing = 4, Orientation = Orientation.Vertical };
        AddTabHeader(0, AuroraIconKind.VulkanFlame, "TabVideo");
        AddTabHeader(1, AuroraIconKind.AudioWaveDsp, "TabAudio");
        AddTabHeader(2, AuroraIconKind.GamepadController, "TabInput");
        AddTabHeader(3, AuroraIconKind.DualScreenLayout, "TabSkins");
        AddTabHeader(4, AuroraIconKind.SettingsCore, "TabCoreOpt");
        AddTabHeader(5, AuroraIconKind.LanMesh, "TabMultiplayer");
        AddTabHeader(6, AuroraIconKind.TrophyCrown, "TabRA");
        AddTabHeader(7, AuroraIconKind.ThemePalette, "TabThemes");
        _tabsScroll.Content = _tabsRail;
        Children.Add(_tabsScroll);
        Grid.SetRow(_tabsScroll, 1);

        _glassCard = new AuroraGlassCard { SpotlightEnabled = true, Margin = new Thickness(6, 0, 0, 0) };
        _contentPresenter = new ContentControl();
        _glassCard.Content = _contentPresenter;
        Children.Add(_glassCard);
        Grid.SetRow(_glassCard, 1);
        Grid.SetColumn(_glassCard, 1);

        KeyDown += OnKeyCaptureKeyDown;
        DetachedFromVisualTree += (_, _) => StopGamepadCaptureTimer();
        SizeChanged += (_, e) => UpdateResponsiveLayout(e.NewSize.Width);
        MegaLoc.LanguageChanged += _ => Dispatcher.UIThread.Post(() => RefreshTabLabelsAndContent(force: false));
        StormThemeBrushes.BindTheme(this, () => RefreshTabLabelsAndContent(force: false));
        SkiaLcdViewportControl.RendererInfoDetected += info =>
        {
            if (_videoRendererTitle != null)
            {
                _videoRendererTitle.Text = $"{MegaLoc.T("GpuRendererLabel")} {info}";
            }
        };
    }

    private static IBrush GetSuccessTextBrush()

        => new SolidColorBrush(StormThemeBrushes.IsDark ? Color.Parse("#34D399") : Color.Parse("#047857"));

    private static IBrush GetDangerTextBrush()

        => new SolidColorBrush(StormThemeBrushes.IsDark ? Color.Parse("#F87171") : Color.Parse("#DC2626"));

    private static IBrush GetWarningTextBrush()

        => new SolidColorBrush(StormThemeBrushes.IsDark ? Color.Parse("#FBBF24") : Color.Parse("#B45309"));

    private void UpdateResponsiveLayout(double width)
    {
        if (width <= 0) return;

        bool compact = width < 640;
        string railCols = width < 780 ? "230,*" : "268,*";
        if (compact != _isCompactLayout)
        {
            _isCompactLayout = compact;
            if (compact)
            {
                RowDefinitions = new RowDefinitions("Auto,Auto,*");
                ColumnDefinitions = new ColumnDefinitions("*,Auto");
                _tabsRail.Orientation = Orientation.Vertical;
                _tabsRail.Spacing = 4;
                _tabsScroll.Padding = new Thickness(0, 0, 0, 8);
                _tabsScroll.MaxHeight = 160;
                _tabsScroll.HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled;
                _tabsScroll.VerticalScrollBarVisibility = ScrollBarVisibility.Auto;
                Grid.SetRow(_tabsScroll, 1);
                Grid.SetColumn(_tabsScroll, 0);
                Grid.SetColumnSpan(_tabsScroll, 2);

                _glassCard.Margin = new Thickness(0, 4, 0, 0);
                Grid.SetRow(_glassCard, 2);
                Grid.SetColumn(_glassCard, 0);
                Grid.SetColumnSpan(_glassCard, 2);
            }
            else
            {
                RowDefinitions = new RowDefinitions("Auto,*");
                ColumnDefinitions = new ColumnDefinitions(railCols);
                _tabsRail.Orientation = Orientation.Vertical;
                _tabsRail.Spacing = 4;
                _tabsScroll.MaxHeight = double.PositiveInfinity;
                _tabsScroll.Padding = new Thickness(0, 0, 10, 0);
                _tabsScroll.HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled;
                _tabsScroll.VerticalScrollBarVisibility = ScrollBarVisibility.Auto;
                Grid.SetRow(_tabsScroll, 1);
                Grid.SetColumn(_tabsScroll, 0);
                Grid.SetColumnSpan(_tabsScroll, 1);

                _glassCard.Margin = new Thickness(6, 0, 0, 0);
                Grid.SetRow(_glassCard, 1);
                Grid.SetColumn(_glassCard, 1);
                Grid.SetColumnSpan(_glassCard, 1);
            }
        }
        else if (!compact)
        {
            ColumnDefinitions = new ColumnDefinitions(railCols);
        }

        bool wideInput = width >= 900;
        if (wideInput != _isWideInputCols)
        {
            _isWideInputCols = wideInput;
            if (_inputBindingsGrid != null)
            {
                _inputBindingsGrid.Columns = wideInput ? 2 : 1;
            }
        }
    }

    private void CommitSave(bool showBanner = false)
    {
        _saveDebounceTimer.Stop();
        _pendingDebouncedBanner = false;
        StormMegaUiState.Instance.SaveSettings(showBanner);
        _savedFeedbackText.Foreground = GetSuccessTextBrush();
        _savedFeedbackText.Text = MegaLoc.T("SettingsSavedMsg");
        _savedFeedbackText.IsVisible = true;
        DispatcherTimer.RunOnce(() => _savedFeedbackText.IsVisible = false, TimeSpan.FromSeconds(2));
    }

    private void ScheduleDebouncedSave(bool showBanner = false)
    {
        _pendingDebouncedBanner = _pendingDebouncedBanner || showBanner;
        _saveDebounceTimer.Stop();
        _saveDebounceTimer.Start();
    }

    private void RefreshTabLabelsAndContent(bool force)
    {
        var theme = AuroraThemeManager.Instance.CurrentTheme;
        string signature = $"{theme.Id}|{AuroraThemeManager.Instance.CurrentAccentOverride}|{AuroraThemeManager.Instance.CurrentTypography}|{MegaLoc.CurrentLanguage}";
        if (!force && string.Equals(_lastRefreshSignature, signature, StringComparison.Ordinal))
        {
            return;
        }
        _lastRefreshSignature = signature;

        _searchBox.PlaceholderText = MegaLoc.T("SearchSettingsPlaceholder");
        _savePillLabel.Text = MegaLoc.T("SaveSettingsBtn");
        _savePillLabel.Foreground = GetSuccessTextBrush();
        _savedFeedbackText.Foreground = GetSuccessTextBrush();

        foreach (var item in _tabButtons)
        {
            if (item.Button.Child is Grid g && g.Children.Count > 1 && g.Children[1] is TextBlock tb)
            {
                tb.Text = MegaLoc.T(item.Title);
            }
        }
        LoadTab(_activeTabIndex, preserveScroll: true);
    }

    public void OpenTab(int index)
    {
        if (index is < 0 or > 7) return;
        _fsr3BlockedNotice = false;
        LoadTab(index, preserveScroll: false);
    }

    private void ReloadActiveTabPreservingScroll()
    {
        LoadTab(_activeTabIndex, preserveScroll: true);
    }

    private void AddTabHeader(int idx, AuroraIconKind icon, string title)
    {
        var btn = new Border
        {
            Height = 44,
            CornerRadius = new CornerRadius(10),
            Padding = new Thickness(10, 0),
            Background = Brushes.Transparent,
            Cursor = new Cursor(StandardCursorType.Hand)
        };
        var row = new Grid { ColumnDefinitions = new ColumnDefinitions("Auto,*") };
        row.Children.Add(new AuroraVectorIcon { Kind = icon, Size = 18, VerticalAlignment = VerticalAlignment.Center, Margin = new Thickness(0, 0, 10, 0) });
        var tb = new TextBlock { Text = MegaLoc.T(title), FontSize = 12, FontWeight = FontWeight.Medium, VerticalAlignment = VerticalAlignment.Center };
        row.Children.Add(tb);
        Grid.SetColumn(tb, 1);
        btn.Child = row;
        btn.PointerPressed += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            if (_saveDebounceTimer.IsEnabled)
            {
                CommitSave(false);
            }
            LoadTab(idx);
        };
        _tabsRail.Children.Add(btn);
        _tabButtons.Add((idx, icon, title, btn));
    }

    private void LoadTab(int index, bool preserveScroll = false)
    {
        Vector savedOffset = preserveScroll && _activeTabScroll != null ? _activeTabScroll.Offset : default;
        _activeTabIndex = index;
        _inputBindingsGrid = null;
        var primary = StormThemeBrushes.AccentPrimaryColor;

        foreach (var item in _tabButtons)
        {
            bool sel = item.Index == index;
            item.Button.Background = sel ? new SolidColorBrush(Color.FromArgb(50, primary.R, primary.G, primary.B)) : Brushes.Transparent;
            item.Button.BorderBrush = sel ? new SolidColorBrush(primary) : Brushes.Transparent;
            item.Button.BorderThickness = new Thickness(sel ? 1 : 0);
            if (item.Button.Child is Grid g && g.Children.Count > 1 && g.Children[1] is TextBlock tb)
            {
                tb.Foreground = sel ? StormThemeBrushes.PrimaryText : StormThemeBrushes.SecondaryText;
            }
        }

        var scroll = new ScrollViewer { Padding = new Thickness(18, 16, 22, 16), HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled };
        _activeTabScroll = scroll;
        var container = new StackPanel { Spacing = 12 };
        string q = _filterQuery.Trim();

        if (q.Length >= 2)
        {
            var all = new StackPanel { Spacing = 12 };
            BuildVideoTab(all);
            BuildAudioTab(all);
            BuildInputTab(all);
            BuildSkinsSummaryTab(all);
            BuildCoreTab(all);
            BuildCoversBadgesTab(all);
            BuildMultiplayerTab(all);
            BuildRaTab(all);
            BuildThemesTab(all);
            foreach (var c in all.Children.ToList())
            {
                if (ControlContainsText(c, q))
                {
                    all.Children.Remove(c);
                    container.Children.Add(c);
                }
            }
            if (container.Children.Count == 0)
            {
                container.Children.Add(new TextBlock { Text = MegaLoc.Format("SetSearchNotFoundFmt", q), FontSize = 12, Foreground = StormThemeBrushes.SecondaryText });
            }
        }
        else
        {
            switch (index)
            {
                case 0: BuildVideoTab(container); break;
                case 1: BuildAudioTab(container); break;
                case 2: BuildInputTab(container); break;
                case 3: BuildSkinsSummaryTab(container); break;
                case 4:
                    BuildCoreTab(container);
                    BuildCoversBadgesTab(container);
                    break;
                case 5: BuildMultiplayerTab(container); break;
                case 6: BuildRaTab(container); break;
                case 7: BuildThemesTab(container); break;
            }
        }

        scroll.Content = container;
        _contentPresenter.Content = scroll;
        if (preserveScroll && savedOffset != default)
        {
            Dispatcher.UIThread.Post(() =>
            {
                if (_activeTabScroll == scroll)
                {
                    scroll.Offset = savedOffset;
                }
            }, DispatcherPriority.Loaded);
        }
    }

    private static bool ControlContainsText(Control control, string query)
    {
        if (control is TextBlock tb && tb.Text?.Contains(query, StringComparison.OrdinalIgnoreCase) == true) return true;
        if (control is AuroraNeonCheckBox cb && cb.Label?.Contains(query, StringComparison.OrdinalIgnoreCase) == true) return true;
        if (control is Panel p) return p.Children.Any(c => ControlContainsText(c, query));
        if (control is Border b && b.Child is Control bc) return ControlContainsText(bc, query);
        if (control is ContentControl cc && cc.Content is Control c2) return ControlContainsText(c2, query);
        return false;
    }

    private void BuildCoreTab(StackPanel p)
    {
        var s = StormMegaUiState.Instance.Settings;
        var caps = NativeCoreBindings.GetCompilerStats(StormMegaUiState.Instance.Emulator.NativeContext);
        string coreBrand = string.IsNullOrWhiteSpace(caps.GetCoreName()) ? "STORM CORE" : caps.GetCoreName();
        string compBrand = string.IsNullOrWhiteSpace(caps.GetCompilerName()) ? "STORM COMPILER" : caps.GetCompilerName();
        string simdBackend = string.IsNullOrWhiteSpace(caps.GetSimdBackend()) ? "SSE2" : caps.GetSimdBackend();

        p.Children.Add(CreateSectionTitle(MegaLoc.T("SetSecStormCoreCompiler")));
        var coreStatusCard = new Border
        {
            Padding = new Thickness(12, 9),
            Margin = new Thickness(0, 0, 0, 8),
            CornerRadius = new CornerRadius(10),
            Background = StormThemeBrushes.RowSurface,
            BorderBrush = StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1)
        };
        var coreStatusStack = new StackPanel { Spacing = 3 };
        coreStatusStack.Children.Add(new TextBlock
        {
            Text = $"{coreBrand} | {compBrand} ({simdBackend})",
            FontSize = 12,
            FontWeight = FontWeight.SemiBold,
            Foreground = StormThemeBrushes.Accent,
            TextWrapping = TextWrapping.Wrap
        });
        coreStatusStack.Children.Add(new TextBlock
        {
            Text = caps.fastmem_hits > 0
                ? $"FastMem: {caps.fastmem_hits} | Zero-Copy: {caps.zero_copy_frames} | Frame: {caps.avg_frame_time_us:0.1} us"
                : MegaLoc.Format("SetCpuCoresInfoFmt", Environment.ProcessorCount, Environment.Is64BitOperatingSystem, Environment.ProcessorCount <= 4 ? MegaLoc.T("OptLite") : MegaLoc.T("OptBalanced")),
            FontSize = 11,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap
        });
        coreStatusCard.Child = coreStatusStack;
        p.Children.Add(coreStatusCard);

        Grid? compilerCombo = null;
        p.Children.Add(CreateCheck(MegaLoc.T("SetEnableStormCompiler"), s.EnableStormCompiler, v =>
        {
            s.EnableStormCompiler = v;
            if (v && s.StormCompilerMode == 0) s.StormCompilerMode = 4;
            if (compilerCombo != null)
            {
                compilerCombo.IsEnabled = v;
                compilerCombo.Opacity = v ? 1.0 : 0.5;
            }
        }));
        int[] compilerProfileValues = [4, 0, 1, 2, 3];
        int initialCompilerIdx = !s.EnableStormCompiler
            ? 1
            : Array.IndexOf(compilerProfileValues, Math.Clamp(s.StormCompilerMode, 0, 4));
        if (initialCompilerIdx < 0) initialCompilerIdx = 0;
        compilerCombo = CreateComboWithDesc(
            MegaLoc.T("SetStormCompilerModeLabel"),
            [
                MegaLoc.T("StormCompilerModeAuto"),
                MegaLoc.T("StormCompilerModeCompatibility"),
                MegaLoc.T("StormCompilerModeBalanced"),
                MegaLoc.T("StormCompilerModePerformance"),
                MegaLoc.T("StormCompilerModeUltra")
            ],
            [
                MegaLoc.T("StormCompilerModeAutoDesc"),
                MegaLoc.T("StormCompilerModeCompatibilityDesc"),
                MegaLoc.T("StormCompilerModeBalancedDesc"),
                MegaLoc.T("StormCompilerModePerformanceDesc"),
                MegaLoc.T("StormCompilerModeUltraDesc")
            ],
            initialCompilerIdx,
            i =>
            {
                int chosen = compilerProfileValues[Math.Clamp(i, 0, compilerProfileValues.Length - 1)];
                s.EnableStormCompiler = chosen != 0;
                s.StormCompilerMode = chosen;
            });
        compilerCombo.IsEnabled = s.EnableStormCompiler;
        compilerCombo.Opacity = s.EnableStormCompiler ? 1.0 : 0.5;
        p.Children.Add(compilerCombo);

        p.Children.Add(CreateSectionTitle(MegaLoc.T("OptProfileTitle")));
        p.Children.Add(CreateComboWithDesc(MegaLoc.T("OptProfileTitle") + ":",
        [
            MegaLoc.T("OptLite"),
            MegaLoc.T("OptBalanced"),
            MegaLoc.T("OptPerformance"),
            MegaLoc.T("OptAccuracy")
        ],
        [
            MegaLoc.T("OptLiteDesc"),
            MegaLoc.T("OptBalancedDesc"),
            MegaLoc.T("OptPerformanceDesc"),
            MegaLoc.T("OptAccuracyDesc")
        ],
        (int)s.OptimizationProfile, i =>
        {
            s.OptimizationProfile = (StormOptimizationProfile)i;
            if (s.OptimizationProfile != StormOptimizationProfile.Lite) _fsr3BlockedNotice = false;
            if (s.OptimizationProfile == StormOptimizationProfile.Lite)
            {
                s.ResolutionScale = 1;
                s.UpscaleMode = StormUpscaleMode.None;
                s.RewindEnabled = false;
                s.RunAheadFrames = 0;
                s.FrameGeneration = false;
                if (s.VideoFilter == StormVideoFilter.Fsr3) s.VideoFilter = StormVideoFilter.Bilinear;
                foreach (var pItem in StormMegaSkinCatalog.AllPlatforms)
                {
                    var ov = s.GetOverlayProfileForPlatform(pItem);
                    if (ov.LcdFilter == StormVideoFilter.Fsr3) ov.LcdFilter = StormVideoFilter.Bilinear;
                }
            }
            else if (s.OptimizationProfile == StormOptimizationProfile.Balanced)
            {
                s.RewindEnabled = true;
            }
            else if (s.OptimizationProfile == StormOptimizationProfile.Performance)
            {
                s.RewindEnabled = true;
                s.RunAheadFrames = Math.Max(s.RunAheadFrames, 1);
            }
            else if (s.OptimizationProfile == StormOptimizationProfile.HighAccuracy)
            {
                s.AudioInterpMode = StormAudioInterpMode.Hermite;
                s.AudioHighpassMode = StormAudioHighpassMode.Accurate;
                s.RewindBufferMb = Math.Max(s.RewindBufferMb, 24);
            }
        }, reloadAfter: true));

        p.Children.Add(CreateSectionTitle(MegaLoc.T("SetSecPerformanceTiming")));
        bool hcCore = StormMegaUiState.Instance.IsEmulationActive && StormMegaUiState.Instance.Emulator.IsHardcoreMode;
        var ocSlider = CreateSlider(hcCore ? MegaLoc.T("SetCpuOverclockHardcore") : MegaLoc.T("SetCpuOverclockLabel"), 50, 400, hcCore ? 100 : s.CpuOverclockPct, "%", v =>
        {
            if (!hcCore) s.CpuOverclockPct = Math.Clamp((int)v, 50, 400);
        }, v => Math.Clamp(Math.Round(v / 25.0) * 25.0, 50, 400));
        if (hcCore)
        {
            ocSlider.IsEnabled = false;
            ocSlider.Opacity = 0.5;
        }
        p.Children.Add(ocSlider);
        p.Children.Add(CreateCombo(MegaLoc.T("SetFrameSkipLabel"), [MegaLoc.T("SetFrameSkip0"), MegaLoc.T("SetFrameSkip1"), MegaLoc.T("SetFrameSkip2"), MegaLoc.T("SetFrameSkip3"), MegaLoc.T("SetFrameSkip4")], Math.Clamp(s.FrameSkip, 0, 4), i => s.FrameSkip = i));
        p.Children.Add(CreateSlider(MegaLoc.T("SetRunAheadLabel"), 0, 2, s.RunAheadFrames, MegaLoc.T("UnitFrames"), v => s.RunAheadFrames = (int)v));
        var rwCheck = CreateCheck(hcCore ? MegaLoc.T("SetRewindBlocked") : MegaLoc.T("SetRewindEnable"), hcCore ? false : s.RewindEnabled, v => { if (!hcCore) s.RewindEnabled = v; });
        if (hcCore)
        {
            rwCheck.IsEnabled = false;
            rwCheck.Opacity = 0.5;
        }
        p.Children.Add(rwCheck);
        p.Children.Add(CreateSlider(MegaLoc.T("SetRewindBufLabel"), 8, 64, s.RewindBufferMb, MegaLoc.T("UnitMb"), v => s.RewindBufferMb = (int)v));
        p.Children.Add(CreateSlider(MegaLoc.T("SetRewindSpeedLabel"), 0.5, 4.0, s.RewindSpeedMultiplier, "x", v => s.RewindSpeedMultiplier = (float)(Math.Round(v * 2.0) / 2.0)));
        p.Children.Add(CreateSlider(MegaLoc.T("SetFastForwardLabel"), 1, 8, s.FastForwardMultiplier, "x", v => s.FastForwardMultiplier = (float)v));
        p.Children.Add(CreateCombo(MegaLoc.T("SetFfModeLabel"), [MegaLoc.T("FfModeToggle"), MegaLoc.T("FfModeHold")], string.Equals(s.FastForwardMode, "hold", StringComparison.OrdinalIgnoreCase) ? 1 : 0, i => s.FastForwardMode = i == 1 ? "hold" : "toggle"));
        p.Children.Add(CreateCheck(MegaLoc.T("SetShowTouchTitle"), s.ShowTouchControls, v => { s.ShowTouchControls = v; StormMegaUiState.Instance.NotifySkinOrOverlayChanged(); }));
        p.Children.Add(CreateCheck(MegaLoc.T("SetHideTouchGamepadTitle"), s.HideTouchOnGamepad, v => { s.HideTouchOnGamepad = v; StormMegaUiState.Instance.NotifySkinOrOverlayChanged(); }));
        p.Children.Add(CreateCheck(MegaLoc.T("SetShowTranslateBtn"), s.ShowTranslateButton, v => { s.ShowTranslateButton = v; StormMegaUiState.Instance.NotifySkinOrOverlayChanged(); }));
        p.Children.Add(CreateCheck(MegaLoc.T("KeyLockScreenView"), s.ScreenViewLocked, v => { s.ScreenViewLocked = v; StormMegaUiState.Instance.NotifySkinOrOverlayChanged(); }));
        p.Children.Add(CreateSectionTitle(MegaLoc.T("SetSecCoreBios")));
        p.Children.Add(CreateCombo(MegaLoc.T("SetRegionLabel"), [MegaLoc.T("SetHwAuto"), MegaLoc.T("SetRegionUsaNtsc"), MegaLoc.T("SetRegionJapanNtscJ"), MegaLoc.T("SetRegionEuropePal")], (int)s.RegionOverride, i => s.RegionOverride = (StormRegionOverride)i));
        p.Children.Add(CreateCheck(MegaLoc.T("SetSixButtonPad"), s.SixButtonPad, v => s.SixButtonPad = v));
        p.Children.Add(CreateCombo(MegaLoc.T("SetYm2413Label"), [MegaLoc.T("SetColorOff"), MegaLoc.T("SetYm2413On"), MegaLoc.T("SetHwAuto")], Math.Clamp(s.Ym2413FmMode, 0, 2), i => s.Ym2413FmMode = i));
        p.Children.Add(CreateCheck(MegaLoc.T("SetRemoveSpriteLimit"), s.RemoveSpriteLimit, v => s.RemoveSpriteLimit = v));
        p.Children.Add(CreateCheck(MegaLoc.T("SetSkipBios"), s.SkipBiosIntro, v => s.SkipBiosIntro = v));
        p.Children.Add(CreateSectionTitle(MegaLoc.T("SetSecBiosFiles")));
        p.Children.Add(CreatePathRow("Sega CD BIOS (US)", s.BiosScdUsPath, ["*.bin", "*.rom"], t => { s.BiosScdUsPath = t; ScheduleDebouncedSave(); }, tImmediate => { s.BiosScdUsPath = tImmediate; CommitSave(); }));
        p.Children.Add(CreatePathRow("Mega-CD BIOS (EU)", s.BiosScdEuPath, ["*.bin", "*.rom"], t => { s.BiosScdEuPath = t; ScheduleDebouncedSave(); }, tImmediate => { s.BiosScdEuPath = tImmediate; CommitSave(); }));
        p.Children.Add(CreatePathRow("Mega-CD BIOS (JP)", s.BiosScdJpPath, ["*.bin", "*.rom"], t => { s.BiosScdJpPath = t; ScheduleDebouncedSave(); }, tImmediate => { s.BiosScdJpPath = tImmediate; CommitSave(); }));
        p.Children.Add(CreatePathRow("Master System BIOS", s.BiosSmsPath, ["*.bin", "*.sms", "*.rom"], t => { s.BiosSmsPath = t; ScheduleDebouncedSave(); }, tImmediate => { s.BiosSmsPath = tImmediate; CommitSave(); }));
        p.Children.Add(CreatePathRow("Game Gear BIOS", s.BiosGgPath, ["*.bin", "*.gg", "*.rom"], t => { s.BiosGgPath = t; ScheduleDebouncedSave(); }, tImmediate => { s.BiosGgPath = tImmediate; CommitSave(); }));
    }

    private Border BuildRomFoldersCard(MegaAppSettings s)
    {
        var card = new Border
        {
            Padding = new Thickness(12, 10),
            CornerRadius = new CornerRadius(10),
            Background = StormThemeBrushes.CardSurface,
            BorderBrush = StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1)
        };
        var col = new StackPanel { Spacing = 8 };
        col.Children.Add(new TextBlock
        {
            Text = $"{MegaLoc.T("RomFoldersDesc")} ({StormMegaPaths.RomsDirectory})",
            FontSize = 11,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap
        });

        if (s.RomDirectories.Count == 0)
        {
            col.Children.Add(new TextBlock
            {
                Text = MegaLoc.T("RomFoldersEmpty"),
                FontSize = 11.5,
                Foreground = StormThemeBrushes.SecondaryText
            });
        }
        else
        {
            foreach (string dir in s.RomDirectories.ToList())
            {
                string captured = dir;
                var row = new Border
                {
                    Padding = new Thickness(10, 6),
                    CornerRadius = new CornerRadius(8),
                    Background = StormThemeBrushes.RowSurface,
                    BorderBrush = StormThemeBrushes.SubtleBorder,
                    BorderThickness = new Thickness(1)
                };
                var rg = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto") };
                rg.Children.Add(new TextBlock
                {
                    Text = captured,
                    FontSize = 11.5,
                    Foreground = StormThemeBrushes.PrimaryText,
                    VerticalAlignment = VerticalAlignment.Center,
                    TextTrimming = TextTrimming.CharacterEllipsis,
                    Margin = new Thickness(0, 0, 10, 0)
                });
                var removeBtn = new AuroraVolumetricButton
                {
                    Height = 28,
                    Padding = new Thickness(10, 0)
                };
                removeBtn.Content = new TextBlock
                {
                    Text = MegaLoc.T("BtnRemoveFolder"),
                    FontSize = 11,
                    FontWeight = FontWeight.SemiBold,
                    Foreground = StormThemeBrushes.PrimaryText,
                    VerticalAlignment = VerticalAlignment.Center
                };
                removeBtn.Click += (_, _) =>
                {
                    s.RomDirectories.RemoveAll(d => string.Equals(d, captured, StringComparison.OrdinalIgnoreCase));
                    CommitSave();
                    _ = StormMegaUiState.Instance.Library.RescanAsync(s.RomDirectories);
                    LoadTab(_activeTabIndex);
                };
                rg.Children.Add(removeBtn);
                Grid.SetColumn(removeBtn, 1);
                row.Child = rg;
                col.Children.Add(row);
            }
        }

        var actions = new WrapPanel { Orientation = Orientation.Horizontal, Margin = new Thickness(0, 2, 0, 0) };
        var addBtn = new AuroraVolumetricButton
        {
            Height = 32,
            Padding = new Thickness(12, 0),
            Margin = new Thickness(0, 0, 8, 4)
        };
        addBtn.Content = new TextBlock
        {
            Text = MegaLoc.T("BtnAddFolder"),
            FontSize = 11.5,
            FontWeight = FontWeight.SemiBold,
            Foreground = StormThemeBrushes.PrimaryText,
            VerticalAlignment = VerticalAlignment.Center
        };
        addBtn.Click += async (_, _) =>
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
                if (!s.RomDirectories.Contains(folder, StringComparer.OrdinalIgnoreCase))
                {
                    s.RomDirectories.Add(folder);
                    CommitSave();
                    _ = StormMegaUiState.Instance.Library.RescanAsync(s.RomDirectories);
                    LoadTab(_activeTabIndex);
                }
            }
        };
        actions.Children.Add(addBtn);

        var rescanBtn = new AuroraVolumetricButton
        {
            Height = 32,
            Padding = new Thickness(12, 0),
            Margin = new Thickness(0, 0, 0, 4)
        };
        rescanBtn.Content = new TextBlock
        {
            Text = MegaLoc.T("MenuRescanLibrary"),
            FontSize = 11.5,
            FontWeight = FontWeight.SemiBold,
            Foreground = StormThemeBrushes.PrimaryText,
            VerticalAlignment = VerticalAlignment.Center
        };
        rescanBtn.Click += (_, _) =>
        {
            _ = StormMegaUiState.Instance.Library.RescanAsync(s.RomDirectories);
            StormMegaUiState.Instance.NotifyStatus(MegaLoc.T("MenuRescanLibrary"));
        };
        actions.Children.Add(rescanBtn);
        col.Children.Add(actions);

        card.Child = col;
        return card;
    }

    private void BuildVideoTab(StackPanel p)
    {
        var s = StormMegaUiState.Instance.Settings;

        var gpuCard = new Border
        {
            Padding = new Thickness(12, 9),
            Margin = new Thickness(0, 0, 0, 8),
            CornerRadius = new CornerRadius(10),
            Background = StormThemeBrushes.RowSurface,
            BorderBrush = StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1)
        };
        var gpuRow = new StackPanel { Spacing = 3 };
        var rendererTitle = new TextBlock
        {
            Text = $"{MegaLoc.T("GpuRendererLabel")} {SkiaLcdViewportControl.ActiveRendererInfo}",
            FontSize = 12,
            FontWeight = FontWeight.SemiBold,
            Foreground = StormThemeBrushes.Accent,
            TextWrapping = TextWrapping.Wrap
        };
        _videoRendererTitle = rendererTitle;
        var (vkVer, glVer) = SkiaLcdViewportControl.ProbeGraphicsApiVersions();
        var probe = new SkiaRendererProbeControl();
        gpuRow.Children.Add(rendererTitle);
        gpuRow.Children.Add(new TextBlock
        {
            Text = string.Format(MegaLoc.T("RendererApiInfoFormat"), vkVer, glVer),
            FontSize = 11,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap
        });
        gpuRow.Children.Add(probe);
        gpuCard.Child = gpuRow;
        p.Children.Add(gpuCard);

        p.Children.Add(CreateComboWithDesc(
            MegaLoc.T("GpuRendererLabel"),
            ["OpenGL", "Vulkan"],
            [MegaLoc.T("RendererOpenGlDesc"), MegaLoc.T("RendererVulkanDesc")],
            Math.Clamp(s.GraphicsBackend, 0, 1),
            i => s.GraphicsBackend = Math.Clamp(i, 0, 1)));

        p.Children.Add(CreateSectionTitle(MegaLoc.T("SetSecVidScale")));
        p.Children.Add(CreateCombo(MegaLoc.T("SetVidInternalScale"),
        [
            MegaLoc.T("SetScale1xLong"),
            MegaLoc.T("SetScale2xLong"),
            MegaLoc.T("SetScale3xLong"),
            MegaLoc.T("SetScale4xLong")
        ], Math.Clamp(s.ResolutionScale - 1, 0, 3), i =>
        {
            s.ResolutionScale = i + 1;
            if (s.ResolutionScale > 1 && s.UpscaleMode == StormUpscaleMode.None)
            {
                s.UpscaleMode = StormUpscaleMode.Xbrz;
            }
        }, reloadAfter: true));

        p.Children.Add(CreateCombo(MegaLoc.T("UpscalingAlgorithmLabel"),
        [
            MegaLoc.T("SetUpscalerNearestDesc"),
            MegaLoc.T("SetUpscalerXbrzDesc"),
            MegaLoc.T("SetUpscalerScale2xDesc"),
            MegaLoc.T("SetUpscalerMmpxDesc"),
            MegaLoc.T("SetUpscalerLcdDesc"),
            MegaLoc.T("SetUpscalerCrtDesc")
        ], (int)s.UpscaleMode, i =>
        {
            s.UpscaleMode = (StormUpscaleMode)i;
            if (s.UpscaleMode == StormUpscaleMode.None)
            {
                s.ResolutionScale = 1;
            }
            else if (s.ResolutionScale < 2)
            {
                s.ResolutionScale = 2;
            }
        }, reloadAfter: true));
        p.Children.Add(CreateSectionTitle(MegaLoc.T("SetSecVidColor")));
        p.Children.Add(CreateCombo(MegaLoc.T("SetColorModesLabel"),
        [
            MegaLoc.T("SetColorOff"),
            MegaLoc.T("SetColorCurves"),
            MegaLoc.T("SetColorModBal"),
            MegaLoc.T("SetColorModBoost"),
            MegaLoc.T("SetColorReduce"),
            MegaLoc.T("SetColorLow"),
            MegaLoc.T("SetColorModAcc"),
            MegaLoc.T("SetColorCrtNtsc")
        ], (int)s.ColorCorrectionMode, i => s.ColorCorrectionMode = (StormColorCorrectionMode)i));

        bool isLiteProfile = s.OptimizationProfile == StormOptimizationProfile.Lite;
        if (isLiteProfile)
        {
            s.FrameGeneration = false;
            if (s.VideoFilter == StormVideoFilter.Fsr3)
            {
                s.VideoFilter = StormVideoFilter.Bilinear;
                foreach (var pItem in StormMegaSkinCatalog.AllPlatforms)
                    s.GetOverlayProfileForPlatform(pItem).LcdFilter = StormVideoFilter.Bilinear;
            }
        }
        string activeShaderPath = GetActiveRetroArchShaderPath(s);
        bool hasCustomShader = !string.IsNullOrWhiteSpace(activeShaderPath);
        bool isFsrFilter = s.VideoFilter is StormVideoFilter.Fsr1 or StormVideoFilter.Fsr3;
        bool canTuneFsr = isFsrFilter && !hasCustomShader;

        p.Children.Add(BuildVideoInterlockBanner(s, isLiteProfile, activeShaderPath, canTuneFsr, out var interlockBannerText));

        string fsr3OptionLabel = isLiteProfile
            ? $"{MegaLoc.T("FilterFsr3")} [{MegaLoc.T("FsrInterlockLockedTag")}]"
            : MegaLoc.T("FilterFsr3");

        p.Children.Add(CreateComboWithDesc(MegaLoc.T("SetVideoFilterLabel"),
        [
            MegaLoc.T("FilterNearest"),
            MegaLoc.T("FilterBilinear"),
            MegaLoc.T("FilterLcdGrid"),
            MegaLoc.T("FilterRgbSubpixel"),
            MegaLoc.T("FilterXbrzLite"),
            MegaLoc.T("FilterCrtScanlines"),
            MegaLoc.T("FilterSharpBilinear"),
            MegaLoc.T("FilterFsr1"),
            fsr3OptionLabel
        ],
        [
            MegaLoc.T("FilterNearestDesc"),
            MegaLoc.T("FilterBilinearDesc"),
            MegaLoc.T("FilterLcdGridDesc"),
            MegaLoc.T("FilterRgbSubpixelDesc"),
            MegaLoc.T("FilterXbrzLiteDesc"),
            MegaLoc.T("FilterCrtScanlinesDesc"),
            MegaLoc.T("FilterSharpBilinearDesc"),
            MegaLoc.T("FilterFsr1Desc"),
            MegaLoc.T("FilterFsr3Desc")
        ],
        (int)s.VideoFilter, i =>
        {
            var filter = (StormVideoFilter)i;
            if (s.OptimizationProfile == StormOptimizationProfile.Lite && filter == StormVideoFilter.Fsr3)
            {
                filter = StormVideoFilter.Bilinear;
                _fsr3BlockedNotice = true;
            }
            else
            {
                _fsr3BlockedNotice = false;
            }
            s.VideoFilter = filter;
            foreach (var pItem in StormMegaSkinCatalog.AllPlatforms)
                s.GetOverlayProfileForPlatform(pItem).LcdFilter = filter;
            StormMegaUiState.Instance.NotifySkinOrOverlayChanged();
        }, reloadAfter: true));

        if (isLiteProfile)
        {
            p.Children.Add(new TextBlock
            {
                Text = _fsr3BlockedNotice ? MegaLoc.T("FsrInterlockFsr3RejectedMsg") : MegaLoc.T("FsrInterlockFsr3LockHint"),
                FontSize = 10.5,
                FontWeight = _fsr3BlockedNotice ? FontWeight.SemiBold : FontWeight.Normal,
                Foreground = GetWarningTextBrush(),
                TextWrapping = TextWrapping.Wrap,
                Margin = new Thickness(4, 0, 0, 4)
            });
        }

        var fsrQualityRow = CreateComboWithDesc(MegaLoc.T("FsrQualityLabel"),
        [
            MegaLoc.T("FsrQuality0"),
            MegaLoc.T("FsrQuality1"),
            MegaLoc.T("FsrQuality2"),
            MegaLoc.T("FsrQuality3"),
            MegaLoc.T("FsrQuality4"),
            MegaLoc.T("FsrQuality5")
        ],
        [
            MegaLoc.T("FsrQuality0Desc"),
            MegaLoc.T("FsrQuality1Desc"),
            MegaLoc.T("FsrQuality2Desc"),
            MegaLoc.T("FsrQuality3Desc"),
            MegaLoc.T("FsrQuality4Desc"),
            MegaLoc.T("FsrQuality5Desc")
        ],
        Math.Clamp(s.FsrQualityMode, 0, 5), i =>
        {
            s.FsrQualityMode = i;
            if (canTuneFsr && interlockBannerText != null)
            {
                interlockBannerText.Text = FormatActiveFsrBanner(s);
            }
        });
        fsrQualityRow.IsEnabled = canTuneFsr;
        fsrQualityRow.Opacity = canTuneFsr ? 1.0 : 0.48;
        p.Children.Add(fsrQualityRow);

        var fsrSharpnessRow = CreateSlider(MegaLoc.T("FsrSharpnessLabel"), 0, 100, s.FsrSharpness, "%", v =>
        {
            s.FsrSharpness = Math.Clamp((int)Math.Round(v), 0, 100);
            if (canTuneFsr && interlockBannerText != null)
            {
                interlockBannerText.Text = FormatActiveFsrBanner(s);
            }
        });
        fsrSharpnessRow.IsEnabled = canTuneFsr;
        fsrSharpnessRow.Opacity = canTuneFsr ? 1.0 : 0.48;
        p.Children.Add(fsrSharpnessRow);

        if (!canTuneFsr)
        {
            p.Children.Add(new TextBlock
            {
                Text = hasCustomShader ? MegaLoc.T("FsrInterlockControlsShaderDisabled") : MegaLoc.T("FsrInterlockRequiresFsrHint"),
                FontSize = 10.5,
                Foreground = hasCustomShader ? GetWarningTextBrush() : StormThemeBrushes.SecondaryText,
                TextWrapping = TextWrapping.Wrap,
                Margin = new Thickness(4, 0, 0, 4)
            });
        }

        var fgCheck = CreateCheck(MegaLoc.T("FrameGenToggle"), !isLiteProfile && s.FrameGeneration, v =>
        {
            if (s.OptimizationProfile == StormOptimizationProfile.Lite)
            {
                s.FrameGeneration = false;
                return;
            }
            s.FrameGeneration = v;
            StormMegaUiState.Instance.NotifySkinOrOverlayChanged();
            Dispatcher.UIThread.Post(ReloadActiveTabPreservingScroll);
        }, MegaLoc.T("FrameGenNote"));
        fgCheck.IsEnabled = !isLiteProfile;
        fgCheck.Opacity = isLiteProfile ? 0.5 : 1.0;
        p.Children.Add(fgCheck);
        if (isLiteProfile)
        {
            p.Children.Add(new TextBlock
            {
                Text = MegaLoc.T("FsrInterlockFrameGenLockReason"),
                FontSize = 10.5,
                FontWeight = FontWeight.SemiBold,
                Foreground = GetWarningTextBrush(),
                TextWrapping = TextWrapping.Wrap,
                Margin = new Thickness(24, 0, 0, 2)
            });
        }
        p.Children.Add(new TextBlock
        {
            Text = MegaLoc.T("FrameGenNote"),
            FontSize = 10.5,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap,
            Margin = new Thickness(24, 0, 0, 6)
        });
        p.Children.Add(CreateSectionTitle(MegaLoc.T("Depth3dSection")));
        p.Children.Add(CreateComboWithDesc(
            MegaLoc.T("Depth3dModeLabel"),
            [
                MegaLoc.T("Depth3dMode0"),
                MegaLoc.T("Depth3dMode1"),
                MegaLoc.T("Depth3dMode2"),
                MegaLoc.T("Depth3dMode3")
            ],
            [
                MegaLoc.T("Depth3dMode0Desc"),
                MegaLoc.T("Depth3dMode1Desc"),
                MegaLoc.T("Depth3dMode2Desc"),
                MegaLoc.T("Depth3dMode3Desc")
            ],
            Math.Clamp(s.Depth3dMode, 0, 3),
            i =>
            {
                s.Depth3dMode = Math.Clamp(i, 0, 3);
                StormMegaUiState.Instance.NotifySkinOrOverlayChanged();
                CommitSave();
            },
            reloadAfter: true));

        var depthStrengthValues = new[] { 25, 50, 75, 100 };
        int curDepthStrengthIdx = Array.IndexOf(depthStrengthValues, s.Depth3dStrength);
        if (curDepthStrengthIdx < 0) curDepthStrengthIdx = 1;
        var depthStrengthRow = CreateCombo(
            MegaLoc.T("Depth3dStrengthLabel"),
            ["25%", "50%", "75%", "100%"],
            curDepthStrengthIdx,
            i =>
            {
                s.Depth3dStrength = depthStrengthValues[Math.Clamp(i, 0, 3)];
                StormMegaUiState.Instance.NotifySkinOrOverlayChanged();
                CommitSave();
            });
        depthStrengthRow.IsEnabled = s.Depth3dMode != 0;
        depthStrengthRow.Opacity = s.Depth3dMode != 0 ? 1.0 : 0.48;
        p.Children.Add(depthStrengthRow);

        p.Children.Add(CreateComboWithDesc(
            MegaLoc.T("SetAspectModeLabel"),
            [MegaLoc.T("SetAspectKeep"), MegaLoc.T("SetAspectInt"), MegaLoc.T("SetAspectStretch")],
            [MegaLoc.T("SetAspectKeepDesc"), MegaLoc.T("SetAspectIntDesc"), MegaLoc.T("SetAspectStretchDesc")],
            (int)s.ScaleMode,
            i =>
            {
                s.ScaleMode = (MegaScaleMode)i;
                StormMegaUiState.Instance.NotifySkinOrOverlayChanged();
            }));

        p.Children.Add(CreateSlider(MegaLoc.T("SetGhostingCheck"), 0, 100, s.LcdGhosting, "%", v => s.LcdGhosting = (int)v));
        p.Children.Add(CreateCheck(MegaLoc.T("SetBoot3dCheck"), s.Show3DBootSplash, v => s.Show3DBootSplash = v));
        p.Children.Add(CreateCheck(MegaLoc.T("SetShowFpsOverlayChk"), s.ShowFpsOverlay, v =>
        {
            s.ShowFpsOverlay = v;
            StormMegaUiState.Instance.NotifySkinOrOverlayChanged();
        }));

        // Interactive Shader Gallery + Categories + Search + Before/After Live Skia Preview + Apply/Cancel
        p.Children.Add(CreateSectionTitle(MegaLoc.T("ShaderGalleryTitle")));
        var shaderPanel = new StackPanel { Spacing = 8 };
        var shaderAccent = StormThemeBrushes.AccentPrimaryColor;
        StormVideoFilter stagedFilter = s.VideoFilter;
        string stagedCustomShader = activeShaderPath;
        string? stagedEntryId = null;
        string activeCategory = "all";
        string shaderQuery = string.Empty;

        var previewControl = new StormShaderPreviewControl
        {
            Height = 165,
            HorizontalAlignment = HorizontalAlignment.Stretch
        };
        var previewOverlayGrid = new Grid { Height = 165, HorizontalAlignment = HorizontalAlignment.Stretch };
        previewOverlayGrid.Children.Add(previewControl);
        static Border BuildPreviewTag(string text, HorizontalAlignment align) => new()
        {
            HorizontalAlignment = align,
            VerticalAlignment = VerticalAlignment.Top,
            Margin = new Thickness(8),
            Padding = new Thickness(7, 3),
            CornerRadius = new CornerRadius(6),
            IsHitTestVisible = false,
            Background = new SolidColorBrush(Color.FromArgb(195, 7, 10, 18)),
            BorderBrush = new SolidColorBrush(Color.FromArgb(90, 255, 255, 255)),
            BorderThickness = new Thickness(1),
            Child = new TextBlock { Text = text, FontSize = 10, FontWeight = FontWeight.Bold, Foreground = Brushes.White }
        };
        previewOverlayGrid.Children.Add(BuildPreviewTag(MegaLoc.T("ShaderPreviewBefore"), HorizontalAlignment.Left));
        previewOverlayGrid.Children.Add(BuildPreviewTag(MegaLoc.T("ShaderPreviewAfter"), HorizontalAlignment.Right));
        var previewBox = new Border
        {
            CornerRadius = new CornerRadius(12),
            ClipToBounds = true,
            BorderBrush = StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1),
            Background = Brushes.Black,
            Child = previewOverlayGrid
        };

        var activeShaderLabel = new TextBlock { FontSize = 11, Foreground = StormThemeBrushes.SecondaryText, TextWrapping = TextWrapping.Wrap };
        var applyShaderBtn = new AuroraVolumetricButton { IsHero = true, Height = 32, Padding = new Thickness(14, 0) };
        applyShaderBtn.Content = new TextBlock { Text = MegaLoc.T("ShaderApplyBtn"), FontSize = 11.5, FontWeight = FontWeight.Bold, Foreground = Brushes.White, VerticalAlignment = VerticalAlignment.Center };
        var cancelShaderBtn = new AuroraVolumetricButton { Height = 32, Padding = new Thickness(14, 0) };
        cancelShaderBtn.Content = new TextBlock { Text = MegaLoc.T("ActionCancel"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center };

        var catRow = new WrapPanel { Orientation = Orientation.Horizontal };
        var shaderSearchBox = new AuroraSearchBox { PlaceholderText = MegaLoc.T("ShaderSearchHint"), HorizontalAlignment = HorizontalAlignment.Stretch };
        var shaderCardsHost = new StackPanel { Spacing = 4 };
        var shaderScroll = new ScrollViewer { MaxHeight = 160, Content = shaderCardsHost };

        var catalogEntries = new List<(string Id, string Category, string Title, string Desc, StormVideoFilter Filter, string CustomPath)>
        {
            ("nearest", "pixel", MegaLoc.T("FilterNearest"), MegaLoc.T("FilterNearestDesc"), StormVideoFilter.Nearest, string.Empty),
            ("bilinear", "upscale", MegaLoc.T("FilterBilinear"), MegaLoc.T("FilterBilinearDesc"), StormVideoFilter.Bilinear, string.Empty),
            ("lcd_grid", "handheld", MegaLoc.T("FilterLcdGrid"), MegaLoc.T("FilterLcdGridDesc"), StormVideoFilter.LcdGrid, string.Empty),
            ("rgb_subpixel", "handheld", MegaLoc.T("FilterRgbSubpixel"), MegaLoc.T("FilterRgbSubpixelDesc"), StormVideoFilter.RgbSubpixel, string.Empty),
            ("xbrz_lite", "upscale", MegaLoc.T("FilterXbrzLite"), MegaLoc.T("FilterXbrzLiteDesc"), StormVideoFilter.XbrzLite, string.Empty),
            ("crt_scanlines", "crt", MegaLoc.T("FilterCrtScanlines"), MegaLoc.T("FilterCrtScanlinesDesc"), StormVideoFilter.CrtScanlines, string.Empty),
            ("sharp_bilinear", "pixel", MegaLoc.T("FilterSharpBilinear"), MegaLoc.T("FilterSharpBilinearDesc"), StormVideoFilter.SharpBilinear, string.Empty),
            ("fsr1", "upscale", MegaLoc.T("FilterFsr1"), MegaLoc.T("FilterFsr1Desc"), StormVideoFilter.Fsr1, string.Empty),
            ("fsr3", "upscale", MegaLoc.T("FilterFsr3"), MegaLoc.T("FilterFsr3Desc"), StormVideoFilter.Fsr3, string.Empty),
        };
        var seenEntryIds = new HashSet<string>(StringComparer.OrdinalIgnoreCase);
        var seenEntryPaths = new HashSet<string>(StringComparer.OrdinalIgnoreCase);
        foreach (var sh in RetroArchSkslShaderEngine.DiscoverCatalogShaderEntries())
        {
            string normPath = RetroArchSkslShaderEngine.NormalizeShaderPath(sh.FullPath);
            if (!seenEntryIds.Add(sh.Id) || !seenEntryPaths.Add(normPath)) continue;
            catalogEntries.Add((
                sh.Id,
                sh.Category,
                sh.Name,
                Path.GetFileName(sh.FullPath),
                StormVideoFilter.Nearest,
                sh.FullPath));
        }

        static string? ResolveSelectedShaderEntryId(
            List<(string Id, string Category, string Title, string Desc, StormVideoFilter Filter, string CustomPath)> items,
            StormVideoFilter curFilter,
            string curCustomPath,
            string? explicitEntryId)
        {
            string normCur = RetroArchSkslShaderEngine.NormalizeShaderPath(curCustomPath);
            if (string.IsNullOrWhiteSpace(normCur))
            {
                var builtin = items.FirstOrDefault(e => string.IsNullOrEmpty(e.CustomPath) && e.Filter == curFilter);
                return string.IsNullOrEmpty(builtin.Id) ? null : builtin.Id;
            }
            if (!string.IsNullOrWhiteSpace(explicitEntryId))
            {
                var byId = items.FirstOrDefault(e => string.Equals(e.Id, explicitEntryId, StringComparison.Ordinal));
                if (!string.IsNullOrEmpty(byId.Id)) return byId.Id;
            }
            var byPath = items.FirstOrDefault(e =>
                !string.IsNullOrWhiteSpace(e.CustomPath) &&
                string.Equals(RetroArchSkslShaderEngine.NormalizeShaderPath(e.CustomPath), normCur, StringComparison.Ordinal));
            return string.IsNullOrEmpty(byPath.Id) ? null : byPath.Id;
        }

        void RefreshShaderGalleryUi()
        {
            string modeKey = StormShaderPreviewControl.ResolveModeFromPath(stagedCustomShader, stagedFilter.ToString());
            previewControl.SetPreviewState(modeKey, stagedCustomShader, shaderAccent);
            bool hasPending = stagedFilter != s.VideoFilter || !string.Equals(stagedCustomShader, activeShaderPath, StringComparison.OrdinalIgnoreCase);
            applyShaderBtn.IsEnabled = hasPending;
            applyShaderBtn.Opacity = hasPending ? 1.0 : 0.48;
            cancelShaderBtn.IsEnabled = hasPending;
            cancelShaderBtn.Opacity = hasPending ? 1.0 : 0.48;

            string stagedName = !string.IsNullOrWhiteSpace(stagedCustomShader)
                ? Path.GetFileName(stagedCustomShader)
                : (catalogEntries.FirstOrDefault(e => string.IsNullOrEmpty(e.CustomPath) && e.Filter == stagedFilter).Title ?? stagedFilter.ToString());
            activeShaderLabel.Text = $"{MegaLoc.T("SetVideoFilterLabel")} {stagedName}";

            catRow.Children.Clear();
            (string Key, string Label)[] cats =
            [
                ("all", MegaLoc.T("ShaderCatAll")),
                ("handheld", MegaLoc.T("ShaderCatHandheld")),
                ("crt", MegaLoc.T("ShaderCatCrt")),
                ("pixel", MegaLoc.T("ShaderCatPixel")),
                ("upscale", MegaLoc.T("ShaderCatUpscale")),
                ("custom", MegaLoc.T("ShaderCatCustom")),
            ];
            foreach (var (catKey, catLabel) in cats)
            {
                bool sel = string.Equals(activeCategory, catKey, StringComparison.Ordinal);
                var pill = new Border
                {
                    Margin = new Thickness(0, 0, 6, 6),
                    Padding = new Thickness(10, 4),
                    CornerRadius = new CornerRadius(14),
                    Cursor = new Cursor(StandardCursorType.Hand),
                    Background = sel ? new SolidColorBrush(Color.FromArgb(48, shaderAccent.R, shaderAccent.G, shaderAccent.B)) : StormThemeBrushes.RowSurface,
                    BorderBrush = sel ? new SolidColorBrush(shaderAccent) : StormThemeBrushes.SubtleBorder,
                    BorderThickness = new Thickness(1),
                    Child = new TextBlock { Text = catLabel, FontSize = 11, FontWeight = sel ? FontWeight.Bold : FontWeight.Medium, Foreground = sel ? StormThemeBrushes.PrimaryText : StormThemeBrushes.SecondaryText }
                };
                pill.PointerPressed += (_, _) => { activeCategory = catKey; RefreshShaderGalleryUi(); };
                catRow.Children.Add(pill);
            }

            shaderCardsHost.Children.Clear();
            string q = shaderQuery.Trim();
            string? selectedEntryId = ResolveSelectedShaderEntryId(catalogEntries, stagedFilter, stagedCustomShader, stagedEntryId);
            foreach (var entry in catalogEntries)
            {
                if (activeCategory != "all" && !string.Equals(entry.Category, activeCategory, StringComparison.Ordinal)) continue;
                if (!string.IsNullOrEmpty(q) && !entry.Title.Contains(q, StringComparison.OrdinalIgnoreCase) && !entry.Desc.Contains(q, StringComparison.OrdinalIgnoreCase)) continue;
                bool selected = string.Equals(entry.Id, selectedEntryId, StringComparison.Ordinal);
                var card = new Border
                {
                    Padding = new Thickness(10, 6),
                    CornerRadius = new CornerRadius(8),
                    Cursor = new Cursor(StandardCursorType.Hand),
                    Background = selected ? new SolidColorBrush(Color.FromArgb(36, shaderAccent.R, shaderAccent.G, shaderAccent.B)) : StormThemeBrushes.RowSurface,
                    BorderBrush = selected ? new SolidColorBrush(shaderAccent) : StormThemeBrushes.SubtleBorder,
                    BorderThickness = new Thickness(1),
                    Child = new StackPanel
                    {
                        Spacing = 2,
                        Children =
                        {
                            new TextBlock { Text = entry.Title, FontSize = 11.5, FontWeight = FontWeight.Bold, Foreground = selected ? new SolidColorBrush(shaderAccent) : StormThemeBrushes.PrimaryText },
                            new TextBlock { Text = entry.Desc, FontSize = 10.5, Foreground = StormThemeBrushes.SecondaryText, TextTrimming = TextTrimming.CharacterEllipsis }
                        }
                    }
                };
                card.PointerPressed += (_, _) =>
                {
                    stagedEntryId = entry.Id;
                    stagedCustomShader = entry.CustomPath;
                    stagedFilter = entry.Filter;
                    RefreshShaderGalleryUi();
                };
                shaderCardsHost.Children.Add(card);
            }
        }

        applyShaderBtn.Click += (_, _) =>
        {
            if (!applyShaderBtn.IsEnabled) return;
            var filterToApply = stagedFilter;
            if (s.OptimizationProfile == StormOptimizationProfile.Lite && filterToApply == StormVideoFilter.Fsr3)
            {
                filterToApply = StormVideoFilter.Bilinear;
                _fsr3BlockedNotice = true;
            }
            else
            {
                _fsr3BlockedNotice = false;
            }
            s.VideoFilter = filterToApply;
            foreach (var pItem in StormMegaSkinCatalog.AllPlatforms)
            {
                var ov = s.GetOverlayProfileForPlatform(pItem);
                ov.LcdFilter = filterToApply;
                ov.RetroArchShaderPath = stagedCustomShader;
            }
            StormMegaUiState.Instance.NotifySkinOrOverlayChanged();
            CommitSave();
            Dispatcher.UIThread.Post(ReloadActiveTabPreservingScroll);
        };
        cancelShaderBtn.Click += (_, _) =>
        {
            if (!cancelShaderBtn.IsEnabled) return;
            stagedEntryId = null;
            stagedFilter = s.VideoFilter;
            stagedCustomShader = activeShaderPath;
            RefreshShaderGalleryUi();
        };
        shaderSearchBox.TextChanged += (_, _) =>
        {
            shaderQuery = shaderSearchBox.Text ?? string.Empty;
            RefreshShaderGalleryUi();
        };

        var applyRow = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 8 };
        applyRow.Children.Add(applyShaderBtn);
        applyRow.Children.Add(cancelShaderBtn);
        shaderPanel.Children.Add(catRow);
        shaderPanel.Children.Add(shaderSearchBox);
        shaderPanel.Children.Add(shaderScroll);
        shaderPanel.Children.Add(previewBox);
        shaderPanel.Children.Add(activeShaderLabel);
        shaderPanel.Children.Add(applyRow);
        RefreshShaderGalleryUi();
        p.Children.Add(shaderPanel);

        p.Children.Add(CreateSectionTitle(MegaLoc.T("TvCalibrationTitle")));
        var activeTvMode = TvCalibrationModeExtensions.FromId(s.TvCalibrationMode);
        var tvModes = TvCalibrationModeExtensions.SelectableModes;
        int tvIdx = Array.IndexOf(tvModes, activeTvMode);
        if (tvIdx < 0) tvIdx = 0;
        p.Children.Add(CreateComboWithDesc(
            MegaLoc.T("TvCalibrationTitle") + ":",
            tvModes.Select(TvCalibrationModeExtensions.GetLabel).ToArray(),
            tvModes.Select(_ => MegaLoc.T("TvCalibrationDesc")).ToArray(),
            tvIdx,
            i =>
            {
                s.TvCalibrationMode = tvModes[Math.Clamp(i, 0, tvModes.Length - 1)].ToId();
                StormMegaUiState.Instance.NotifySkinOrOverlayChanged();
                CommitSave();
            }));
        p.Children.Add(CreateCheck(MegaLoc.T("TvCalibrationBgToggle"), s.TvCalibrationAsBackground, v =>
        {
            if (v && TvCalibrationModeExtensions.FromId(s.TvCalibrationMode) == TvCalibrationMode.Off)
            {
                s.TvCalibrationMode = TvCalibrationMode.WhiteSnow.ToId();
            }
            s.TvCalibrationAsBackground = v;
            StormMegaUiState.Instance.NotifySkinOrOverlayChanged();
            CommitSave();
        }));
        var openViewerBtn = new AuroraVolumetricButton { Height = 34, Padding = new Thickness(14, 0), HorizontalAlignment = HorizontalAlignment.Left };
        openViewerBtn.Content = new TextBlock { Text = MegaLoc.T("TvCalibrationOpenViewer"), FontSize = 11.5, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center };
        openViewerBtn.Click += (_, _) =>
        {
            var viewerWin = new Window
            {
                Title = MegaLoc.T("TvCalibrationTitle"),
                WindowState = WindowState.FullScreen,
                WindowDecorations = WindowDecorations.None,
                Background = Brushes.Black,
            };
            var modal = new StormTvCalibrationViewerModal();
            modal.CloseRequested += () => viewerWin.Close();
            viewerWin.Content = modal;
            var owner = TopLevel.GetTopLevel(this) as Window;
            if (owner != null) viewerWin.Show(owner); else viewerWin.Show();
        };
        p.Children.Add(openViewerBtn);
    }

    private static string GetActiveRetroArchShaderPath(MegaAppSettings s)
    {
        if (StormMegaUiState.Instance.IsEmulationActive)
        {
            return s.GetOverlayProfileForPlatform(StormMegaUiState.Instance.Emulator.ActivePlatform).RetroArchShaderPath ?? string.Empty;
        }
        foreach (var pItem in StormMegaSkinCatalog.AllPlatforms)
        {
            var sh = s.GetOverlayProfileForPlatform(pItem).RetroArchShaderPath;
            if (!string.IsNullOrWhiteSpace(sh)) return sh;
        }
        return string.Empty;
    }

    private static string FormatStereoPanoramaLabel(int level)
    {
        int clamped = Math.Clamp(level, 0, 12);
        string val = clamped == 0 ? MegaLoc.T("AudStereoPanoramaOff") : MegaLoc.Format("AudStereoPanoramaLevelFmt", clamped);
        return $"{MegaLoc.T("AudStereoPanoramaLabel")} {val}";
    }

    private static string FormatActiveFsrBanner(MegaAppSettings s)
    {
        string baseText = s.VideoFilter == StormVideoFilter.Fsr3
            ? MegaLoc.T("FsrInterlockActiveFsr3")
            : MegaLoc.T("FsrInterlockActiveFsr1");
        string qualityLabel = MegaLoc.T($"FsrQuality{Math.Clamp(s.FsrQualityMode, 0, 5)}");
        string summary = $"{baseText} | {qualityLabel} | {s.FsrSharpness}%";
        return s.FrameGeneration
            ? $"{summary} + {MegaLoc.T("FsrInterlockFrameGenActive")}"
            : summary;
    }

    private Border BuildVideoInterlockBanner(MegaAppSettings s, bool isLiteProfile, string activeShaderPath, bool canTuneFsr, out TextBlock? bannerText)
    {
        bannerText = null;
        bool hasCustomShader = !string.IsNullOrWhiteSpace(activeShaderPath);
        Color borderColor;
        Color bgColor;
        IBrush textBrush;
        string message;
        string? actionLabel = null;
        Action? actionCallback = null;

        if (isLiteProfile)
        {
            borderColor = Color.Parse("#F59E0B");
            bgColor = Color.FromArgb(42, 245, 158, 11);
            textBrush = GetWarningTextBrush();
            message = MegaLoc.T("FsrInterlockLiteBanner");
            actionLabel = MegaLoc.T("FsrInterlockSwitchBalancedBtn");
            actionCallback = () =>
            {
                s.OptimizationProfile = StormOptimizationProfile.Balanced;
                s.RewindEnabled = true;
                _fsr3BlockedNotice = false;
                StormMegaUiState.Instance.NotifySkinOrOverlayChanged();
                CommitSave();
                Dispatcher.UIThread.Post(ReloadActiveTabPreservingScroll);
            };
        }
        else if (hasCustomShader)
        {
            borderColor = Color.Parse("#F59E0B");
            bgColor = Color.FromArgb(42, 245, 158, 11);
            textBrush = GetWarningTextBrush();
            message = string.Format(MegaLoc.T("FsrInterlockShaderBanner"), Path.GetFileName(activeShaderPath));
            actionLabel = MegaLoc.T("FsrInterlockResetShaderBtn");
            actionCallback = () =>
            {
                if (StormMegaUiState.Instance.IsEmulationActive)
                {
                    s.GetOverlayProfileForPlatform(StormMegaUiState.Instance.Emulator.ActivePlatform).RetroArchShaderPath = string.Empty;
                }
                else
                {
                    foreach (var pItem in StormMegaSkinCatalog.AllPlatforms)
                        s.GetOverlayProfileForPlatform(pItem).RetroArchShaderPath = string.Empty;
                }
                StormMegaUiState.Instance.NotifySkinOrOverlayChanged();
                CommitSave();
                Dispatcher.UIThread.Post(ReloadActiveTabPreservingScroll);
            };
        }
        else if (canTuneFsr)
        {
            borderColor = Color.Parse("#10B981");
            bgColor = Color.FromArgb(40, 16, 185, 129);
            textBrush = GetSuccessTextBrush();
            message = FormatActiveFsrBanner(s);
        }
        else
        {
            return new Border
            {
                Padding = new Thickness(12, 8),
                Margin = new Thickness(0, 2, 0, 4),
                CornerRadius = new CornerRadius(8),
                Background = StormThemeBrushes.RowSurface,
                BorderBrush = StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1),
                Child = new TextBlock
                {
                    Text = MegaLoc.T("FsrInterlockSelectFsrHint"),
                    FontSize = 11,
                    Foreground = StormThemeBrushes.SecondaryText,
                    TextWrapping = TextWrapping.Wrap
                }
            };
        }

        var rowPanel = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto"), ColumnSpacing = 12 };
        bannerText = new TextBlock
        {
            Text = message,
            FontSize = 11.5,
            FontWeight = FontWeight.SemiBold,
            Foreground = textBrush,
            TextWrapping = TextWrapping.Wrap,
            VerticalAlignment = VerticalAlignment.Center
        };
        rowPanel.Children.Add(bannerText);
        if (!string.IsNullOrEmpty(actionLabel) && actionCallback != null)
        {
            var btn = new AuroraVolumetricButton
            {
                Height = 30,
                Padding = new Thickness(12, 0),
                VerticalAlignment = VerticalAlignment.Center
            };
            btn.Content = new TextBlock
            {
                Text = actionLabel,
                FontSize = 11,
                FontWeight = FontWeight.SemiBold,
                Foreground = StormThemeBrushes.PrimaryText,
                VerticalAlignment = VerticalAlignment.Center
            };
            btn.Click += (_, _) => actionCallback();
            rowPanel.Children.Add(btn);
            Grid.SetColumn(btn, 1);
        }

        return new Border
        {
            Padding = new Thickness(12, 8),
            Margin = new Thickness(0, 2, 0, 4),
            CornerRadius = new CornerRadius(10),
            Background = new SolidColorBrush(bgColor),
            BorderBrush = new SolidColorBrush(borderColor),
            BorderThickness = new Thickness(1),
            Child = rowPanel
        };
    }

    private void BuildCoversBadgesTab(StackPanel p)
    {
        var s = StormMegaUiState.Instance.Settings;
        var lib = StormMegaUiState.Instance.Library;
        p.Children.Add(CreateSectionTitle(MegaLoc.T("RomFoldersTitle")));
        p.Children.Add(BuildRomFoldersCard(s));
        p.Children.Add(CreateCheck(MegaLoc.T("OptSgwDirectPlay"), s.SgwDirectPlayEnabled, v => StormMegaUiState.Instance.SetSgwDirectPlayEnabled(v)));
        p.Children.Add(CreateSectionTitle(MegaLoc.T("SecCoversTitle")));
        p.Children.Add(CreateCheck(MegaLoc.T("OptLibretroCovers"), s.ShowLibretroCovers, v =>
        {
            s.ShowLibretroCovers = v;
            s.AutoFetchCovers = v;
            lib.ConfigureCoverSources(s.ShowLibretroCovers, s.ShowRaCovers, s.RetroAchievementsUsername, s.RetroAchievementsToken);
            if (v) _ = lib.PreloadAllMissingCoversAsync(s);
        }));
        p.Children.Add(CreateCheck(MegaLoc.T("OptRaCovers"), s.ShowRaCovers, v =>
        {
            s.ShowRaCovers = v;
            lib.ConfigureCoverSources(s.ShowLibretroCovers, s.ShowRaCovers, s.RetroAchievementsUsername, s.RetroAchievementsToken);
            if (v) _ = lib.PreloadAllMissingCoversAsync(s);
        }));

        var covActions = new WrapPanel { Orientation = Orientation.Horizontal, Margin = new Thickness(0, 6, 0, 4) };
        var fetchBtn = new AuroraVolumetricButton { IsHero = true, Height = 34, Padding = new Thickness(14, 0), Margin = new Thickness(0, 0, 10, 4) };
        fetchBtn.Content = new TextBlock { Text = MegaLoc.T("BtnFetchCoversNow"), FontSize = 11.5, FontWeight = FontWeight.Bold, Foreground = Brushes.White, VerticalAlignment = VerticalAlignment.Center };
        fetchBtn.Click += (_, _) =>
        {
            if (!s.ShowLibretroCovers && !s.ShowRaCovers)
            {
                s.ShowLibretroCovers = true;
                s.AutoFetchCovers = true;
            }
            lib.ConfigureCoverSources(s.ShowLibretroCovers, s.ShowRaCovers, s.RetroAchievementsUsername, s.RetroAchievementsToken);
            CommitSave();
            _ = lib.PreloadAllMissingCoversAsync(s);
            StormMegaUiState.Instance.NotifyStatus(MegaLoc.T("SetDownloadingCovers"));
            LoadTab(_activeTabIndex);
        };
        covActions.Children.Add(fetchBtn);

        var clearBtn = new AuroraVolumetricButton { Height = 34, Padding = new Thickness(14, 0), Margin = new Thickness(0, 0, 0, 4) };
        clearBtn.Content = new TextBlock { Text = MegaLoc.T("BtnClearCoverCache"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center };
        clearBtn.Click += (_, _) =>
        {
            int removed = lib.ClearCoverCache();
            StormMegaUiState.Instance.NotifyStatus(MegaLoc.Format("SetCoverCacheClearedFmt", removed));
            CommitSave();
        };
        covActions.Children.Add(clearBtn);
        p.Children.Add(covActions);

        p.Children.Add(CreateSectionTitle(MegaLoc.T("SecBadgesTitle")));
        p.Children.Add(CreateCheck(MegaLoc.T("OptRegionBadge"), s.ShowRegionBadge, v => s.ShowRegionBadge = v));
        p.Children.Add(CreateCheck(MegaLoc.T("OptHardwareBadges"), s.ShowHardwareBadges, v => s.ShowHardwareBadges = v));
        p.Children.Add(CreateCheck(MegaLoc.T("OptRaBadge"), s.ShowRaBadge, v => s.ShowRaBadge = v));
    }

    private void BuildMultiplayerTab(StackPanel p)
    {
        var s = StormMegaUiState.Instance.Settings;
        var emu = StormMegaUiState.Instance.Emulator;
        var status = emu.GetLinkStatus();

        p.Children.Add(CreateSectionTitle(MegaLoc.T("MpSectionTitle")));

        var stBanner = new Border
        {
            Padding = new Thickness(12, 9),
            CornerRadius = new CornerRadius(10),
            Background = status.Connected ? new SolidColorBrush(Color.FromArgb(45, 16, 185, 129)) : StormThemeBrushes.RowSurface,
            BorderBrush = status.Connected ? new SolidColorBrush(Color.Parse("#10B981")) : StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1)
        };
        var stCol = new StackPanel { Spacing = 2 };
        stCol.Children.Add(new TextBlock
        {
            Text = status.Mode == StormLinkMode.None
                ? MegaLoc.Format("MpUiStatusFmt", MegaLoc.T("MpDisconnected"))
                : MegaLoc.Format("MpUiActiveLineFmt", status.Mode, status.PlayerCount, status.Port, status.PingMs),
            FontSize = 12.5,
            FontWeight = FontWeight.Bold,
            Foreground = status.Connected ? GetSuccessTextBrush() : StormThemeBrushes.PrimaryText,
            TextWrapping = TextWrapping.Wrap
        });
        stCol.Children.Add(new TextBlock
        {
            Text = string.IsNullOrWhiteSpace(status.StatusText) ? MegaLoc.T("MpUiBannerDesc") : status.StatusText,
            FontSize = 11,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap
        });
        stBanner.Child = stCol;
        p.Children.Add(stBanner);

        StormLinkMode[] modes = [StormLinkMode.LanHost, StormLinkMode.LanClient, StormLinkMode.LocalLoopback];
        string[] modeLabels = [MegaLoc.T("MpModeLanHost"), MegaLoc.T("MpModeLanClient"), MegaLoc.T("MpModeLoopback")];
        int mIdx = Math.Max(0, Array.IndexOf(modes, _mpSelectedMode));
        p.Children.Add(CreateCombo(MegaLoc.T("MpUiLinkModeLabel"), modeLabels, mIdx, i => { _mpSelectedMode = modes[i]; LoadTab(_activeTabIndex); }));
        p.Children.Add(CreateTextRow(MegaLoc.T("MpUiRoomNameLabel"), s.MultiplayerRoomName, t => s.MultiplayerRoomName = t));
        p.Children.Add(CreateTextRow(MegaLoc.T("MpUiHostIpLabel"), false ? s.MultiplayerLastHostIp : s.MultiplayerLastHostIp, t =>
        {
            if (false) s.MultiplayerLastHostIp = t;
            else s.MultiplayerLastHostIp = t;
        }));
        p.Children.Add(CreateTextRow(MegaLoc.T("MpUiPortLabel"), s.MultiplayerPort.ToString(), t =>
        {
            if (int.TryParse(t, out int pv) && pv is >= 1024 and <= 65535)
            {
                s.MultiplayerPort = pv;
            }
        }));

        var btnWrap = new WrapPanel { Orientation = Orientation.Horizontal, Margin = new Thickness(0, 6, 0, 2) };
        var startBtn = new AuroraVolumetricButton { IsHero = true, Height = 34, Padding = new Thickness(14, 0), Margin = new Thickness(0, 0, 8, 6) };
        startBtn.Content = new TextBlock { Text = MegaLoc.T("MpBtnConnect"), FontSize = 11.5, FontWeight = FontWeight.Bold, Foreground = Brushes.White, VerticalAlignment = VerticalAlignment.Center };
        startBtn.Click += async (_, _) =>
        {
            CommitSave();
            string ip = false ? s.MultiplayerLastHostIp : s.MultiplayerLastHostIp;
            int port = false ? s.MultiplayerPort : s.MultiplayerPort;
            int clk = false ? 0 : 0;
            _mpFeedback = MegaLoc.Format("MpUiConnectingFmt", _mpSelectedMode);
            LoadTab(_activeTabIndex);
            bool ok = await emu.StartLinkAsync(_mpSelectedMode, ip, port, clk, s.MultiplayerRoomName);
            await Dispatcher.UIThread.InvokeAsync(() =>
            {
                _mpFeedback = ok ? MegaLoc.Format("MpUiStartedFmt", _mpSelectedMode) : MegaLoc.T("MpUiStartHint");
                LoadTab(_activeTabIndex);
            });
        };
        btnWrap.Children.Add(startBtn);

        var stopBtn = new AuroraVolumetricButton { Height = 34, Padding = new Thickness(14, 0), Margin = new Thickness(0, 0, 8, 6) };
        stopBtn.Content = new TextBlock { Text = MegaLoc.T("MpBtnDisconnect"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center };
        stopBtn.Click += (_, _) =>
        {
            emu.StopLink();
            _mpFeedback = MegaLoc.T("MpDisconnected");
            LoadTab(_activeTabIndex);
        };
        btnWrap.Children.Add(stopBtn);

        var scanBtn = new AuroraVolumetricButton { Height = 34, Padding = new Thickness(14, 0), Margin = new Thickness(0, 0, 0, 6) };
        scanBtn.Content = new TextBlock { Text = MegaLoc.T("MpBtnScanLan"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center };
        scanBtn.Click += async (_, _) =>
        {
            _mpFeedback = MegaLoc.T("MpUiScanningLan");
            LoadTab(_activeTabIndex);
            var found = await Task.Run(() => emu.DiscoverLanRooms(1200));
            await Dispatcher.UIThread.InvokeAsync(() =>
            {
                _discoveredRooms.Clear();
                _discoveredRooms.AddRange(found);
                _mpFeedback = found.Count > 0 ? MegaLoc.Format("MpUiFoundRoomsFmt", found.Count) : MegaLoc.T("MpUiNoRooms");
                LoadTab(_activeTabIndex);
            });
        };
        btnWrap.Children.Add(scanBtn);
        p.Children.Add(btnWrap);

        if (!string.IsNullOrWhiteSpace(_mpFeedback))
        {
            p.Children.Add(new TextBlock { Text = _mpFeedback, FontSize = 11.5, Foreground = StormThemeBrushes.AccentSecondary, TextWrapping = TextWrapping.Wrap });
        }

        foreach (var room in _discoveredRooms)
        {
            var rBorder = new Border
            {
                Padding = new Thickness(10, 7),
                CornerRadius = new CornerRadius(8),
                Background = StormThemeBrushes.RowSurface,
                BorderBrush = StormThemeBrushes.Accent,
                BorderThickness = new Thickness(1),
                Cursor = new Cursor(StandardCursorType.Hand)
            };
            var rg = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto") };
            rg.Children.Add(new TextBlock
            {
                Text = $"{room.RoomName} ({room.HostIp}:{room.Port}) - {room.GameTitle} [{room.PlayerCount}/{room.MaxPlayers}]",
                FontSize = 11.5,
                Foreground = StormThemeBrushes.PrimaryText,
                VerticalAlignment = VerticalAlignment.Center,
                TextWrapping = TextWrapping.Wrap
            });
            var joinLbl = new TextBlock { Text = MegaLoc.T("MpUiJoinArrow"), FontSize = 11, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.Accent, VerticalAlignment = VerticalAlignment.Center };
            rg.Children.Add(joinLbl);
            Grid.SetColumn(joinLbl, 1);
            rBorder.Child = rg;
            rBorder.PointerPressed += async (_, _) =>
            {
                s.MultiplayerLastHostIp = room.HostIp;
                s.MultiplayerPort = room.Port;
                _mpSelectedMode = StormLinkMode.LanClient;
                CommitSave();
                await emu.StartLinkAsync(_mpSelectedMode, room.HostIp, room.Port, 0, room.RoomName);
                await Dispatcher.UIThread.InvokeAsync(() => LoadTab(_activeTabIndex));
            };
            p.Children.Add(rBorder);
        }
    }

    private void BuildAudioTab(StackPanel p)
    {
        var s = StormMegaUiState.Instance.Settings;
        p.Children.Add(CreateSectionTitle(MegaLoc.T("AudSecDsp")));
        p.Children.Add(CreateCombo(MegaLoc.T("AudHpLabel"), [MegaLoc.T("AudHpOff"), MegaLoc.T("AudHpAcc"), MegaLoc.T("AudHpDc")], (int)s.AudioHighpassMode, i => s.AudioHighpassMode = (StormAudioHighpassMode)i));
        p.Children.Add(CreateCombo(MegaLoc.T("AudInterpLabel"), [MegaLoc.T("AudInterpNear"), MegaLoc.T("AudInterpLin"), MegaLoc.T("AudInterpHerm")], (int)s.AudioInterpMode, i => s.AudioInterpMode = (StormAudioInterpMode)i));
        p.Children.Add(CreateCheck(MegaLoc.T("AudDrcLabel"), s.DynamicRateControl, v => s.DynamicRateControl = v));
        var panoLabel = new TextBlock
        {
            Text = FormatStereoPanoramaLabel(s.AudioStereoPanorama),
            FontSize = 11,
            Foreground = StormThemeBrushes.BodyText,
            TextWrapping = TextWrapping.Wrap,
        };
        var panoSlider = new Slider
        {
            Minimum = 0,
            Maximum = 12,
            Value = Math.Clamp(s.AudioStereoPanorama, 0, 12),
            TickFrequency = 1,
            IsSnapToTickEnabled = true,
        };
        panoSlider.ValueChanged += (_, e) =>
        {
            int lvl = Math.Clamp((int)Math.Round(e.NewValue), 0, 12);
            s.AudioStereoPanorama = lvl;
            panoLabel.Text = FormatStereoPanoramaLabel(lvl);
            StormMegaUiState.Instance.Emulator.SetStereoPanorama(lvl);
            ScheduleDebouncedSave();
        };
        p.Children.Add(new StackPanel { Spacing = 4, Margin = new Thickness(0, 2, 0, 4), Children = { panoLabel, panoSlider } });
        p.Children.Add(CreateCheck(MegaLoc.T("AudMuteLabel"), s.AudioMuted, v => s.AudioMuted = v));
        p.Children.Add(CreateCheck(MegaLoc.T("AudMuteFfLabel"), s.MuteAudioOnFastForward, v => s.MuteAudioOnFastForward = v));
        p.Children.Add(CreateSlider(MegaLoc.T("AudMasterVolLabel"), 0.0, 2.0, s.MasterVolume, "x", v => s.MasterVolume = (float)v));

        string[] chLabels = [MegaLoc.T("AudCh1"), MegaLoc.T("AudCh2"), MegaLoc.T("AudCh3"), MegaLoc.T("AudCh4"), MegaLoc.T("AudCh5"), MegaLoc.T("AudCh6")];
        for (int i = 0; i < 6; i++)
        {
            int idx = i;
            p.Children.Add(CreateSlider(chLabels[idx], 0.0, 1.5, s.ChannelVolumes[idx], "x", v => s.ChannelVolumes[idx] = (float)v));
        }

        p.Children.Add(CreateCheck(MegaLoc.T("AudUiSoundsLabel"), s.UiTactileAudioEnabled, v =>
        {
            s.UiTactileAudioEnabled = v;
            AuroraTactileFeedbackService.Instance.Enabled = v;
        }));
    }

    private void BuildSkinsSummaryTab(StackPanel p)
    {
        var s = StormMegaUiState.Instance.Settings;
        p.Children.Add(CreateSectionTitle(MegaLoc.T("SetSecSkins")));
        p.Children.Add(CreateCheck(MegaLoc.T("SetSkinEnable3d"), s.ConsoleSkinEnabled, v => { s.ConsoleSkinEnabled = v; if (v) { s.GetOverlayProfileForPlatform(StormPlatform.None).BezelTheme = SystemBezelTheme.None; } StormMegaUiState.Instance.NotifySkinOrOverlayChanged(); }));
        var platList = StormMegaSkinCatalog.AllPlatforms;
        int selectedPlatIdx = 0;
        for (int idx = 0; idx < platList.Count; idx++)
        {
            if (platList[idx] == _selectedSkinPlatform) { selectedPlatIdx = idx; break; }
        }
        var platGrid = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto"), Margin = new Thickness(0, 4) };
        platGrid.Children.Add(new TextBlock
        {
            Text = MegaLoc.T("CatalogPlatformLabel"),
            FontSize = 11.5,
            Foreground = StormThemeBrushes.BodyText,
            VerticalAlignment = VerticalAlignment.Center,
            Margin = new Thickness(0, 0, 12, 0)
        });
        var platCombo = new ComboBox
        {
            ItemTemplate = StormDropdownIcons.ItemTemplate,
            ItemsSource = platList.Select(tp => new DropdownOptionItem(tp.GetDisplayName(), StormDropdownIcons.IconFileForPlatform(tp))).ToArray(),
            SelectedIndex = selectedPlatIdx,
            HorizontalAlignment = HorizontalAlignment.Right,
            MinWidth = 220,
            MaxWidth = 280,
            Width = 250
        };
        platCombo.SelectionChanged += (_, _) =>
        {
            if (platCombo.SelectedIndex >= 0 && platCombo.SelectedIndex < platList.Count)
            {
                _selectedSkinPlatform = platList[platCombo.SelectedIndex];
                Dispatcher.UIThread.Post(ReloadActiveTabPreservingScroll);
            }
        };
        platGrid.Children.Add(platCombo);
        Grid.SetColumn(platCombo, 1);
        p.Children.Add(platGrid);

        var activeSkinPlat = _selectedSkinPlatform;
        var pSkins = StormMegaSkinCatalog.ForPlatform(activeSkinPlat);
        var labels = new List<string> { MegaLoc.T("SkinNoneLabel") };
        labels.AddRange(pSkins.Select(x => x.DisplayName));
        string curKey = s.GetSkinKey(activeSkinPlat);
        int curIdx = !s.ConsoleSkinEnabled || string.Equals(curKey, "none", StringComparison.OrdinalIgnoreCase)
            ? 0
            : Math.Max(0, pSkins.ToList().FindIndex(x => string.Equals(x.Key, curKey, StringComparison.OrdinalIgnoreCase)) + 1);
        p.Children.Add(CreateCombo(MegaLoc.Format("SetSkinPlatformFmt", MegaRomRecord.ShortCodeFor(activeSkinPlat)), labels.ToArray(), curIdx, i =>
        {
            if (i <= 0) { s.SetSkinKey(activeSkinPlat, "none"); s.ConsoleSkinEnabled = false; }
            else { s.SetSkinKey(activeSkinPlat, pSkins[i - 1].Key); s.ConsoleSkinEnabled = true; }
            StormMegaUiState.Instance.NotifySkinOrOverlayChanged();
        }));
        p.Children.Add(CreateCheck(MegaLoc.T("SetSkinDimLabel"), s.SkinNightDimming, v => { s.SkinNightDimming = v; StormMegaUiState.Instance.NotifySkinOrOverlayChanged(); }));

        p.Children.Add(CreateSectionTitle(MegaLoc.T("BezelSectionTitle")));
        string[] bezelNames =
        [
            MegaLoc.T("BezelStyleNone"),
            MegaLoc.T("BezelStyleHardwareArt"),
            MegaLoc.T("BezelStyleCartridge"),
            MegaLoc.T("BezelStyleSuperBorder"),
            MegaLoc.T("BezelStyleCyberArcade"),
            MegaLoc.T("BezelStyleMuseumDark"),
            MegaLoc.T("BezelStyleRetroMagazine"),
            MegaLoc.T("BezelStyleCustom")
        ];
        var activeProf = s.GetOverlayProfileForPlatform(StormMegaUiState.Instance.Emulator.ActivePlatform == StormPlatform.None ? StormPlatform.MegaDrive : StormMegaUiState.Instance.Emulator.ActivePlatform);
        p.Children.Add(CreateCombo(MegaLoc.T("BezelThemeLabel"), bezelNames, (int)activeProf.BezelTheme, i =>
        {
            var theme = (SystemBezelTheme)i;
            if (theme != SystemBezelTheme.None) { s.ConsoleSkinEnabled = false; }
            foreach (var plat in StormMegaSkinCatalog.AllPlatforms)
            {
                s.GetOverlayProfileForPlatform(plat).BezelTheme = theme;
            }
            StormMegaUiState.Instance.NotifySkinOrOverlayChanged();
        }));

        var openStudioBtn = new AuroraVolumetricButton { IsHero = true, Height = 38, Padding = new Thickness(18, 0), HorizontalAlignment = HorizontalAlignment.Left, Margin = new Thickness(0, 6, 0, 0) };
        openStudioBtn.Content = new TextBlock { Text = MegaLoc.T("SetOpenStudioBtn"), FontSize = 12, FontWeight = FontWeight.Bold, Foreground = Brushes.White, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        openStudioBtn.Click += (_, _) => StormMegaUiState.Instance.SetNavSection(NavSectionKind.SkinsAndOverlays);
        p.Children.Add(openStudioBtn);
    }

    private void BuildInputTab(StackPanel p)
    {
        var s = StormMegaUiState.Instance.Settings;
        p.Children.Add(CreateSectionTitle(MegaLoc.T("SetSecKeyboard")));

        var grid = new UniformGrid { Columns = _isWideInputCols ? 2 : 1 };
        _inputBindingsGrid = grid;
        (string Key, string Label)[] bindings =
        [
            ("Up", MegaLoc.T("KeyUpLabel")),
            ("Down", MegaLoc.T("KeyDownLabel")),
            ("Left", MegaLoc.T("KeyLeftLabel")),
            ("Right", MegaLoc.T("KeyRightLabel")),
            ("A", MegaLoc.T("KeyALabel")),
            ("B", MegaLoc.T("KeyBLabel")),
            ("C", MegaLoc.T("KeyCLabel")),
            ("X", MegaLoc.T("KeyXLabel")),
            ("Y", MegaLoc.T("KeyYLabel")),
            ("Z", MegaLoc.T("KeyZLabel")),
            ("Start", MegaLoc.T("KeyStartLabel")),
            ("Mode", MegaLoc.T("KeyModeLabel")),
            ("Pause", MegaLoc.T("KeyPauseLabel")),
            ("Coin", MegaLoc.T("KeyCoinLabel")),
            ("TurboA", MegaLoc.T("KeyTurboALabel")),
            ("TurboB", MegaLoc.T("KeyTurboBLabel")),
            ("TurboC", MegaLoc.T("KeyTurboCLabel")),
            ("OpenMenu", MegaLoc.T("KeyOpenMenu")),
            ("FastForward", MegaLoc.T("KeyFfLabel")),
            ("HoldFastForward", MegaLoc.T("KeyHoldFastForward")),
            ("ToggleTouchControls", MegaLoc.T("KeyToggleTouch")),
            ("LockScreenView", MegaLoc.T("KeyLockScreenView")),
            ("Rewind", MegaLoc.T("KeyRewindLabel")),
            ("QuickSave", MegaLoc.T("MenuQuickSave")),
            ("QuickLoad", MegaLoc.T("MenuQuickLoad"))
        ];

        foreach (var b in bindings)
        {
            string currentKey = s.KeyBindings.TryGetValue(b.Key, out string? k) ? k : "-";
            bool listening = _listeningActionKey == b.Key;

            var row = new Border
            {
                Margin = new Thickness(0, 3, 8, 3),
                Padding = new Thickness(10, 6),
                CornerRadius = new CornerRadius(10),
                Background = StormThemeBrushes.RowSurface,
                BorderBrush = listening ? StormThemeBrushes.Accent : StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1),
                Cursor = new Cursor(StandardCursorType.Hand)
            };
            var rg = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto") };
            rg.Children.Add(new TextBlock
            {
                Text = b.Label,
                FontSize = 11.5,
                Foreground = StormThemeBrushes.BodyText,
                VerticalAlignment = VerticalAlignment.Center,
                TextWrapping = TextWrapping.Wrap,
                Margin = new Thickness(0, 0, 8, 0)
            });

            var keyCap = Create3DPhysicalKeyBadge(listening ? MegaLoc.T("SetPressKeyWait") : currentKey, listening);
            rg.Children.Add(keyCap);
            Grid.SetColumn(keyCap, 1);

            row.Child = rg;
            row.PointerPressed += (_, _) =>
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                _listeningActionKey = b.Key;
                Focus();
                ReloadActiveTabPreservingScroll();
            };
            grid.Children.Add(row);
        }
        p.Children.Add(grid);

        var resetKeysBtn = new AuroraVolumetricButton { Height = 32, Width = 240, HorizontalAlignment = HorizontalAlignment.Left, Margin = new Thickness(0, 6, 0, 4) };
        resetKeysBtn.Content = new TextBlock { Text = MegaLoc.T("SetResetKeysDefaultBtn"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        resetKeysBtn.Click += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            var defaults = new MegaAppSettings().KeyBindings;
            s.KeyBindings.Clear();
            foreach (var kv in defaults) s.KeyBindings[kv.Key] = kv.Value;
            _listeningActionKey = null;
            CommitSave(showBanner: true);
            ReloadActiveTabPreservingScroll();
        };
        p.Children.Add(resetKeysBtn);

        p.Children.Add(CreateSectionTitle(MegaLoc.T("SetSecXinput")));
        var gpSvc = StormMegaUiState.Instance.Emulator.Gamepad;
        _ = gpSvc.PollFullState(s.XInputXYAsTurbo, (uint)Math.Clamp(s.XInputSlotP1, 0, 3));
        _ = gpSvc.PollFullState(s.XInputXYAsTurbo, (uint)Math.Clamp(s.XInputSlotP2, 0, 3));

        var p1p2Grid = new Grid { ColumnDefinitions = new ColumnDefinitions("*,*"), ColumnSpacing = 10, Margin = new Thickness(0, 4, 0, 6) };
        Border BuildPlayerPortCard(int slot, string title, bool connected, Color accent)
        {
            bool sel = _selectedInputPlayer == slot;
            var card = new Border
            {
                Padding = new Thickness(12, 10),
                CornerRadius = new CornerRadius(10),
                Background = sel ? new SolidColorBrush(Color.FromArgb(42, accent.R, accent.G, accent.B)) : StormThemeBrushes.RowSurface,
                BorderBrush = sel ? new SolidColorBrush(accent) : StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(sel ? 1.5 : 1),
                Cursor = new Cursor(StandardCursorType.Hand)
            };
            var stack = new StackPanel { Spacing = 3 };
            stack.Children.Add(new TextBlock
            {
                Text = title,
                FontSize = 12.5,
                FontWeight = FontWeight.Bold,
                Foreground = sel ? new SolidColorBrush(accent) : StormThemeBrushes.PrimaryText
            });
            stack.Children.Add(new TextBlock
            {
                Text = connected ? MegaLoc.T("SetXinputConnected") : MegaLoc.T("SetXinputDisconnected"),
                FontSize = 11,
                Foreground = connected ? new SolidColorBrush(Color.Parse("#22C55E")) : StormThemeBrushes.SecondaryText
            });
            card.Child = stack;
            card.PointerPressed += (_, _) =>
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                _selectedInputPlayer = slot;
                _listeningGamepadActionKey = null;
                StopGamepadCaptureTimer();
                ReloadActiveTabPreservingScroll();
            };
            return card;
        }
        bool p1Conn = s.XInputSlotP1 == 0 ? gpSvc.IsConnected : gpSvc.IsConnectedP2;
        bool p2Conn = s.XInputSlotP2 == 1 ? gpSvc.IsConnectedP2 : gpSvc.IsConnected;
        var p1Card = BuildPlayerPortCard(0, $"{MegaLoc.T("SetXinputP1Label")} (XInput #{s.XInputSlotP1 + 1})", p1Conn, Color.Parse("#00E5FF"));
        var p2Card = BuildPlayerPortCard(1, $"{MegaLoc.T("SetXinputP2Label")} (XInput #{s.XInputSlotP2 + 1})", p2Conn, Color.Parse("#22C55E"));
        p1p2Grid.Children.Add(p1Card);
        p1p2Grid.Children.Add(p2Card);
        Grid.SetColumn(p2Card, 1);
        p.Children.Add(p1p2Grid);

        var swapBtn = new AuroraVolumetricButton { Height = 30, Padding = new Thickness(14, 0), HorizontalAlignment = HorizontalAlignment.Left, Margin = new Thickness(0, 0, 0, 6) };
        swapBtn.Content = new TextBlock { Text = "1P <-> 2P", FontSize = 11.5, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.PrimaryText, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        swapBtn.Click += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            MegaSettingsStore.SwapPlayer1AndPlayer2XInput(s);
            StormMegaUiState.Instance.Emulator.ApplySettings(s);
            CommitSave(showBanner: true);
            ReloadActiveTabPreservingScroll();
        };
        p.Children.Add(swapBtn);

        int activeDz = _selectedInputPlayer == 1 ? s.XInputDeadzoneP2 : s.XInputDeadzoneP1;
        p.Children.Add(CreateSlider($"Deadzone ({_selectedInputPlayer + 1}P)", 5, 70, activeDz, "%", v =>
        {
            int pct = Math.Clamp((int)Math.Round(v), 5, 70);
            if (_selectedInputPlayer == 1) s.XInputDeadzoneP2 = pct;
            else s.XInputDeadzoneP1 = pct;
            StormMegaUiState.Instance.Emulator.ApplySettings(s);
        }));

        s.XInputButtonBindingsP1 ??= MegaAppSettings.CreateDefaultXInputButtonBindings();
        s.XInputButtonBindingsP2 ??= MegaAppSettings.CreateDefaultXInputButtonBindings();
        var activeGpBtnMap = _selectedInputPlayer == 1 ? s.XInputButtonBindingsP2 : s.XInputButtonBindingsP1;
        (string Key, string Label)[] gpBtnList =
        [
            ("Up", MegaLoc.T("KeyUpLabel")),
            ("Down", MegaLoc.T("KeyDownLabel")),
            ("Left", MegaLoc.T("KeyLeftLabel")),
            ("Right", MegaLoc.T("KeyRightLabel")),
            ("A", MegaLoc.T("KeyALabel")),
            ("B", MegaLoc.T("KeyBLabel")),
            ("C", MegaLoc.T("KeyCLabel")),
            ("X", MegaLoc.T("KeyXLabel")),
            ("Y", MegaLoc.T("KeyYLabel")),
            ("Z", MegaLoc.T("KeyZLabel")),
            ("Start", MegaLoc.T("KeyStartLabel")),
            ("Mode", MegaLoc.T("KeyModeLabel")),
            ("Pause", MegaLoc.T("KeyPauseLabel")),
            ("Coin", MegaLoc.T("KeyCoinLabel")),
            ("TurboA", MegaLoc.T("KeyTurboALabel")),
            ("TurboB", MegaLoc.T("KeyTurboBLabel")),
            ("TurboC", MegaLoc.T("KeyTurboCLabel")),
        ];
        var gpBtnGrid = new UniformGrid { Columns = _isWideInputCols ? 2 : 1 };
        foreach (var b in gpBtnList)
        {
            activeGpBtnMap.TryGetValue(b.Key, out string? tok);
            string currentLabel = XInputGamepadService.FormatTokenLabel(tok);
            bool listeningGp = _listeningGamepadIsButtonBind && _listeningGamepadActionKey == b.Key;
            var gpRow = new Border
            {
                Margin = new Thickness(0, 3, 8, 3),
                Padding = new Thickness(10, 6),
                CornerRadius = new CornerRadius(10),
                Background = StormThemeBrushes.RowSurface,
                BorderBrush = listeningGp ? StormThemeBrushes.Accent : StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1),
                Cursor = new Cursor(StandardCursorType.Hand)
            };
            var rg = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto") };
            rg.Children.Add(new TextBlock
            {
                Text = $"{_selectedInputPlayer + 1}P: {b.Label}",
                FontSize = 11.5,
                Foreground = StormThemeBrushes.BodyText,
                VerticalAlignment = VerticalAlignment.Center,
                TextWrapping = TextWrapping.Wrap,
                Margin = new Thickness(0, 0, 8, 0)
            });
            var gpBadge = Create3DPhysicalKeyBadge(listeningGp ? "..." : currentLabel, listeningGp);
            rg.Children.Add(gpBadge);
            Grid.SetColumn(gpBadge, 1);
            gpRow.Child = rg;
            gpRow.PointerPressed += (_, args) =>
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                if (args.GetCurrentPoint(gpRow).Properties.IsRightButtonPressed)
                {
                    activeGpBtnMap[b.Key] = string.Empty;
                    StormMegaUiState.Instance.Emulator.ApplySettings(s);
                    StopGamepadCaptureTimer();
                    _listeningGamepadActionKey = null;
                    CommitSave();
                    ReloadActiveTabPreservingScroll();
                    return;
                }
                _listeningActionKey = null;
                _listeningGamepadIsButtonBind = true;
                _listeningGamepadActionKey = b.Key;
                StartGamepadCaptureTimer();
                Focus();
                ReloadActiveTabPreservingScroll();
            };
            gpBtnGrid.Children.Add(gpRow);
        }
        p.Children.Add(gpBtnGrid);

        p.Children.Add(new TextBlock
        {
            Text = $"{MegaLoc.T("SetXinputStatusLabel")} {(gpSvc.IsSupported ? MegaLoc.T("SetXinputActive") : MegaLoc.T("SetXinputUnavail"))}",
            FontSize = 11.5,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap
        });
        p.Children.Add(CreateCheck(MegaLoc.T("SetXinputRumble"), s.RumbleToXInput, v => s.RumbleToXInput = v));
        p.Children.Add(CreateCheck(MegaLoc.T("SetXinputXyTurbo"), s.XInputXYAsTurbo, v => { s.XInputXYAsTurbo = v; StormMegaUiState.Instance.Emulator.ApplySettings(s); }));
        p.Children.Add(CreateSlider(MegaLoc.T("SetTurboRateLabel"), 5, 30, s.TurboRateHz, "Hz", v => { s.TurboRateHz = (int)Math.Round(v); StormMegaUiState.Instance.Emulator.ApplySettings(s); }));

        p.Children.Add(CreateSectionTitle(MegaLoc.T("SetRightStickSection")));
        string[] rsActionKeys = ["None", "Rewind", "FastForward", "QuickSave", "QuickLoad", "TurboA", "TurboB", "A", "B", "C", "X"];
        string[] rsActionLabels =
        [
            MegaLoc.T("RsActNone"),
            MegaLoc.T("KeyRewindLabel"),
            MegaLoc.T("KeyFfLabel"),
            MegaLoc.T("MenuQuickSave"),
            MegaLoc.T("MenuQuickLoad"),
            MegaLoc.T("KeyTurboALabel"),
            MegaLoc.T("KeyTurboBLabel"),
            MegaLoc.T("KeyALabel"),
            MegaLoc.T("KeyBLabel"),
            MegaLoc.T("KeyCLabel"),
            MegaLoc.T("KeyXLabel")
        ];
        void OnRightStickChanged()
        {
            MegaSettingsStore.SyncRightStickAndXInputHotkeys(s, fromRightStickCombos: true);
            StormMegaUiState.Instance.Emulator.ApplySettings(s);
            ReloadActiveTabPreservingScroll();
        }
        p.Children.Add(CreateCombo(MegaLoc.T("SetRsLeft"), rsActionLabels, Math.Max(0, Array.IndexOf(rsActionKeys, s.RightStickLeftAction)), i => { s.RightStickLeftAction = rsActionKeys[i]; OnRightStickChanged(); }));
        p.Children.Add(CreateCombo(MegaLoc.T("SetRsRight"), rsActionLabels, Math.Max(0, Array.IndexOf(rsActionKeys, s.RightStickRightAction)), i => { s.RightStickRightAction = rsActionKeys[i]; OnRightStickChanged(); }));
        p.Children.Add(CreateCombo(MegaLoc.T("SetRsUp"), rsActionLabels, Math.Max(0, Array.IndexOf(rsActionKeys, s.RightStickUpAction)), i => { s.RightStickUpAction = rsActionKeys[i]; OnRightStickChanged(); }));
        p.Children.Add(CreateCombo(MegaLoc.T("SetRsDown"), rsActionLabels, Math.Max(0, Array.IndexOf(rsActionKeys, s.RightStickDownAction)), i => { s.RightStickDownAction = rsActionKeys[i]; OnRightStickChanged(); }));

        p.Children.Add(CreateSectionTitle($"{MegaLoc.T("SetSecXinput")} - Hotkeys"));
        s.XInputHotkeyBindings ??= MegaAppSettings.CreateDefaultXInputHotkeyBindings();
        (string Key, string Label)[] gpHotkeys =
        [
            ("Rewind", MegaLoc.T("KeyRewindLabel")),
            ("FastForward", MegaLoc.T("KeyFfLabel")),
            ("HoldFastForward", MegaLoc.T("KeyHoldFastForward")),
            ("OpenMenu", MegaLoc.T("KeyOpenMenu")),
            ("QuickSave", MegaLoc.T("MenuQuickSave")),
            ("QuickLoad", MegaLoc.T("MenuQuickLoad")),
            ("SlotPrev", $"{MegaLoc.T("SlotNumberFmt").Replace("{0}", "").Trim()} -"),
            ("SlotNext", $"{MegaLoc.T("SlotNumberFmt").Replace("{0}", "").Trim()} +"),
            ("Screenshot", MegaLoc.T("HudScreenshotBtn")),
            ("Reset", MegaLoc.T("MenuReset")),
            ("Mute", MegaLoc.T("HudAudioMuted")),
            ("VolumeUp", "Volume +"),
            ("VolumeDown", "Volume -"),
            ("ToggleTouchControls", MegaLoc.T("KeyToggleTouch")),
            ("LockScreenView", MegaLoc.T("KeyLockScreenView"))
        ];

        var gpGrid = new UniformGrid { Columns = _isWideInputCols ? 2 : 1 };
        foreach (var b in gpHotkeys)
        {
            s.XInputHotkeyBindings.TryGetValue(b.Key, out string? tok);
            string currentLabel = XInputGamepadService.FormatTokenLabel(tok);
            bool listeningGp = !_listeningGamepadIsButtonBind && _listeningGamepadActionKey == b.Key;

            var gpRow = new Border
            {
                Margin = new Thickness(0, 3, 8, 3),
                Padding = new Thickness(10, 6),
                CornerRadius = new CornerRadius(10),
                Background = StormThemeBrushes.RowSurface,
                BorderBrush = listeningGp ? StormThemeBrushes.Accent : StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1),
                Cursor = new Cursor(StandardCursorType.Hand)
            };
            var rg = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto") };
            rg.Children.Add(new TextBlock
            {
                Text = b.Label,
                FontSize = 11.5,
                Foreground = StormThemeBrushes.BodyText,
                VerticalAlignment = VerticalAlignment.Center,
                TextWrapping = TextWrapping.Wrap,
                Margin = new Thickness(0, 0, 8, 0)
            });
            var gpBadge = Create3DPhysicalKeyBadge(listeningGp ? "..." : currentLabel, listeningGp);
            rg.Children.Add(gpBadge);
            Grid.SetColumn(gpBadge, 1);
            gpRow.Child = rg;
            gpRow.PointerPressed += (_, args) =>
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                if (args.GetCurrentPoint(gpRow).Properties.IsRightButtonPressed)
                {
                    s.XInputHotkeyBindings[b.Key] = string.Empty;
                    MegaSettingsStore.SyncRightStickAndXInputHotkeys(s, fromRightStickCombos: false);
                    StormMegaUiState.Instance.Emulator.ApplySettings(s);
                    StopGamepadCaptureTimer();
                    _listeningGamepadActionKey = null;
                    CommitSave();
                    ReloadActiveTabPreservingScroll();
                    return;
                }
                _listeningActionKey = null;
                _listeningGamepadIsButtonBind = false;
                _listeningGamepadActionKey = b.Key;
                StartGamepadCaptureTimer();
                Focus();
                ReloadActiveTabPreservingScroll();
            };
            gpGrid.Children.Add(gpRow);
        }
        p.Children.Add(gpGrid);

        var resetGpBtn = new AuroraVolumetricButton { Height = 32, Width = 260, HorizontalAlignment = HorizontalAlignment.Left, Margin = new Thickness(0, 6, 0, 4) };
        resetGpBtn.Content = new TextBlock { Text = MegaLoc.T("SetResetKeysDefaultBtn"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        resetGpBtn.Click += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            s.XInputHotkeyBindings = MegaAppSettings.CreateDefaultXInputHotkeyBindings();
            s.XInputButtonBindingsP1 = MegaAppSettings.CreateDefaultXInputButtonBindings();
            s.XInputButtonBindingsP2 = MegaAppSettings.CreateDefaultXInputButtonBindings();
            s.XInputDeadzoneP1 = 24;
            s.XInputDeadzoneP2 = 24;
            MegaSettingsStore.SyncRightStickAndXInputHotkeys(s, fromRightStickCombos: false);
            StormMegaUiState.Instance.Emulator.ApplySettings(s);
            StopGamepadCaptureTimer();
            _listeningGamepadActionKey = null;
            CommitSave(showBanner: true);
            ReloadActiveTabPreservingScroll();
        };
        p.Children.Add(resetGpBtn);

    }

    private static Border Create3DPhysicalKeyBadge(string keyName, bool highlighted)
    {
        var accent = StormThemeBrushes.AccentPrimaryColor;
        bool isDark = StormThemeBrushes.IsDark;

        Color topColor = highlighted
            ? accent
            : (isDark ? Color.Parse("#334155") : Color.Parse("#F8FAFC"));
        Color bottomColor = highlighted
            ? Color.FromArgb(200, accent.R, accent.G, accent.B)
            : (isDark ? Color.Parse("#1E293B") : Color.Parse("#E2E8F0"));
        IBrush borderBrush = highlighted
            ? new SolidColorBrush(Colors.White)
            : (isDark
                ? new SolidColorBrush(Color.FromArgb(140, 255, 255, 255))
                : new SolidColorBrush(Color.Parse("#94A3B8")));
        IBrush textBrush = (highlighted || isDark)
            ? Brushes.White
            : new SolidColorBrush(Color.Parse("#0F172A"));
        Color shadowColor = isDark
            ? Color.FromArgb(120, 0, 0, 0)
            : Color.FromArgb(45, 15, 23, 42);

        return new Border
        {
            MinWidth = 68,
            Height = 28,
            Padding = new Thickness(10, 2),
            CornerRadius = new CornerRadius(7),
            Background = new LinearGradientBrush
            {
                StartPoint = new RelativePoint(0, 0, RelativeUnit.Relative),
                EndPoint = new RelativePoint(0, 1, RelativeUnit.Relative),
                GradientStops =
                {
                    new GradientStop(topColor, 0.0),
                    new GradientStop(bottomColor, 1.0)
                }
            },
            BorderBrush = borderBrush,
            BorderThickness = new Thickness(1, 1, 1, 3),
            BoxShadow = new BoxShadows(new BoxShadow { OffsetX = 0, OffsetY = 2, Blur = 5, Color = shadowColor }),
            Child = new TextBlock
            {
                Text = keyName,
                FontSize = 11,
                FontWeight = FontWeight.Bold,
                FontFamily = new FontFamily("Consolas, Cascadia Mono, monospace"),
                Foreground = textBrush,
                HorizontalAlignment = HorizontalAlignment.Center,
                VerticalAlignment = VerticalAlignment.Center
            }
        };
    }

    private void StartGamepadCaptureTimer()
    {
        StopGamepadCaptureTimer();
        _gamepadCaptureTimer = new DispatcherTimer { Interval = TimeSpan.FromMilliseconds(25) };
        _gamepadCaptureTimer.Tick += (_, _) =>
        {
            if (string.IsNullOrWhiteSpace(_listeningGamepadActionKey))
            {
                StopGamepadCaptureTimer();
                return;
            }
            var s = StormMegaUiState.Instance.Settings;
            uint slotIdx = (uint)Math.Clamp(_selectedInputPlayer == 1 ? s.XInputSlotP2 : s.XInputSlotP1, 0, 3);
            string? token = StormMegaUiState.Instance.Emulator.Gamepad.DetectActiveToken(playerIndex: slotIdx);
            if (string.IsNullOrWhiteSpace(token)) return;

            if (_listeningGamepadIsButtonBind)
            {
                if (_selectedInputPlayer == 1)
                {
                    s.XInputButtonBindingsP2 ??= MegaAppSettings.CreateDefaultXInputButtonBindings();
                    s.XInputButtonBindingsP2[_listeningGamepadActionKey] = token;
                }
                else
                {
                    s.XInputButtonBindingsP1 ??= MegaAppSettings.CreateDefaultXInputButtonBindings();
                    s.XInputButtonBindingsP1[_listeningGamepadActionKey] = token;
                }
            }
            else
            {
                s.XInputHotkeyBindings ??= MegaAppSettings.CreateDefaultXInputHotkeyBindings();
                s.XInputHotkeyBindings[_listeningGamepadActionKey] = token;
                MegaSettingsStore.SyncRightStickAndXInputHotkeys(s, fromRightStickCombos: false);
            }
            StormMegaUiState.Instance.Emulator.ApplySettings(s);
            _listeningGamepadActionKey = null;
            _listeningGamepadIsButtonBind = false;
            StopGamepadCaptureTimer();
            CommitSave(showBanner: true);
            ReloadActiveTabPreservingScroll();
        };
        _gamepadCaptureTimer.Start();
    }

    private void StopGamepadCaptureTimer()
    {
        _gamepadCaptureTimer?.Stop();
        _gamepadCaptureTimer = null;
    }

    private void OnKeyCaptureKeyDown(object? sender, KeyEventArgs e)
    {
        if (!string.IsNullOrWhiteSpace(_listeningGamepadActionKey) && e.Key == Key.Escape)
        {
            _listeningGamepadActionKey = null;
            StopGamepadCaptureTimer();
            e.Handled = true;
            ReloadActiveTabPreservingScroll();
            return;
        }
        if (string.IsNullOrWhiteSpace(_listeningActionKey)) return;
        if (e.Key != Key.Escape)
        {
            StormMegaUiState.Instance.Settings.KeyBindings[_listeningActionKey] = e.Key.ToString();
            CommitSave();
        }
        _listeningActionKey = null;
        e.Handled = true;
        LoadTab(_activeTabIndex, preserveScroll: true);
    }

    private void BuildRaTab(StackPanel p)
    {
        var s = StormMegaUiState.Instance.Settings;
        var ra = StormMegaUiState.Instance.RetroAchievements;
        p.Children.Add(CreateSectionTitle(MegaLoc.T("SetSecRaAccount")));

        var statusBanner = new Border
        {
            Padding = new Thickness(14, 10),
            CornerRadius = new CornerRadius(10),
            Background = ra.IsLoggedIn
                ? new SolidColorBrush(Color.FromArgb(40, 16, 185, 129))
                : StormThemeBrushes.RowSurface,
            BorderBrush = ra.IsLoggedIn ? new SolidColorBrush(Color.Parse("#10B981")) : StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1)
        };
        var statusCol = new StackPanel { Spacing = 4 };
        var statusTitle = new TextBlock
        {
            Text = ra.IsLoggedIn ? MegaLoc.Format("RaUiConnectedFmt", ra.Username) : MegaLoc.T("SetRaNotLinked"),
            FontSize = 13.5,
            FontWeight = FontWeight.Bold,
            Foreground = ra.IsLoggedIn ? GetSuccessTextBrush() : StormThemeBrushes.PrimaryText,
            TextWrapping = TextWrapping.Wrap
        };
        var statusSub = new TextBlock
        {
            Text = ra.IsLoggedIn
                ? $"Hardcore: {ra.Points} {MegaLoc.T("UnitPts")}  |  Casual: {ra.SoftcorePoints} {MegaLoc.T("UnitPts")}{(ra.Rank > 0 ? $"  |  {MegaLoc.T("SetRaRankWord")} #{ra.Rank}" : "")}"
                : MegaLoc.T("SetRaLoginDesc"),
            FontSize = 11.5,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap
        };
        statusCol.Children.Add(statusTitle);
        statusCol.Children.Add(statusSub);
        statusBanner.Child = statusCol;
        p.Children.Add(statusBanner);

        p.Children.Add(CreateTextRow(MegaLoc.T("SetRaUserLabel"), s.RetroAchievementsUsername, t => s.RetroAchievementsUsername = t));

        var passGrid = new Grid { ColumnDefinitions = new ColumnDefinitions("*,210"), Margin = new Thickness(0, 4) };
        passGrid.Children.Add(new TextBlock
        {
            Text = MegaLoc.T("SetRaPassLabel"),
            FontSize = 11.5,
            Foreground = StormThemeBrushes.BodyText,
            VerticalAlignment = VerticalAlignment.Center,
            TextWrapping = TextWrapping.Wrap,
            Margin = new Thickness(0, 0, 12, 0)
        });
        var passBox = new TextBox { PlaceholderText = MegaLoc.T("SetRaPassHint"), PasswordChar = '*', Height = 32, MinWidth = 0 };
        passGrid.Children.Add(passBox);
        Grid.SetColumn(passBox, 1);
        p.Children.Add(passGrid);

        var statusTxt = new TextBlock { Text = ra.LastStatusMessage, FontSize = 11.5, Foreground = StormThemeBrushes.AccentSecondary, TextWrapping = TextWrapping.Wrap };

        var btnRow = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 10, Margin = new Thickness(0, 4) };

        var loginBtn = new AuroraVolumetricButton { IsHero = true, Height = 34, Padding = new Thickness(16, 0) };
        loginBtn.Content = new TextBlock { Text = MegaLoc.T("SetRaBtnSignIn"), FontSize = 12, FontWeight = FontWeight.Bold, Foreground = Brushes.White, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        loginBtn.Click += async (_, _) =>
        {
            statusTxt.Text = MegaLoc.T("SetRaAuthorizing");
            var res = await ra.LoginAsync(s.RetroAchievementsUsername, passBox.Text ?? string.Empty);
            await Dispatcher.UIThread.InvokeAsync(() =>
            {
                if (res.Success)
                {
                    s.RetroAchievementsUsername = ra.Username;
                    s.RetroAchievementsToken = ra.Token;
                    s.RetroAchievementsPoints = ra.Points;
                    s.RetroAchievementsSoftcorePoints = ra.SoftcorePoints;
                    s.RetroAchievementsRank = ra.Rank;
                    StormMegaUiState.Instance.Library.ConfigureCoverSources(s.ShowLibretroCovers, s.ShowRaCovers, s.RetroAchievementsUsername, s.RetroAchievementsToken);
                    CommitSave(true);
                    LoadTab(_activeTabIndex);
                }
                else
                {
                    statusTxt.Text = res.Message;
                }
            });
        };
        btnRow.Children.Add(loginBtn);

        if (ra.IsLoggedIn)
        {
            var logoutBtn = new AuroraVolumetricButton { Height = 34, Padding = new Thickness(14, 0) };
            logoutBtn.Content = new TextBlock { Text = MegaLoc.T("SetRaBtnSignOut"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = GetDangerTextBrush(), HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
            logoutBtn.Click += (_, _) =>
            {
                ra.Logout();
                s.RetroAchievementsUsername = string.Empty;
                s.RetroAchievementsToken = string.Empty;
                s.RetroAchievementsPoints = 0;
                s.RetroAchievementsSoftcorePoints = 0;
                s.RetroAchievementsRank = 0;
                StormMegaUiState.Instance.Library.ConfigureCoverSources(s.ShowLibretroCovers, s.ShowRaCovers, string.Empty, string.Empty);
                CommitSave(true);
                LoadTab(_activeTabIndex);
            };
            btnRow.Children.Add(logoutBtn);
        }

        p.Children.Add(btnRow);

        p.Children.Add(statusTxt);

        var hcCheck = new AuroraNeonCheckBox
        {
            Label = MegaLoc.T("SetRaHardcoreLong"),
            IsChecked = s.RetroAchievementsHardcoreMode,
            Margin = new Thickness(0, 2)
        };
        hcCheck.IsCheckedChanged += (_, v) =>
        {
            if (StormMegaUiState.Instance.IsEmulationActive && v && !StormMegaUiState.Instance.Emulator.IsHardcoreMode)
            {
                _pendingHardcoreConfirm = true;
                LoadTab(_activeTabIndex);
                return;
            }
            _pendingHardcoreConfirm = false;
            StormMegaUiState.Instance.SetHardcoreModeFromUi(v);
            LoadTab(_activeTabIndex);
        };
        p.Children.Add(hcCheck);

        if (_pendingHardcoreConfirm && StormMegaUiState.Instance.IsEmulationActive)
        {
            var confirmCard = new Border
            {
                Padding = new Thickness(12, 9),
                CornerRadius = new CornerRadius(10),
                Background = new SolidColorBrush(Color.FromArgb(45, 245, 158, 11)),
                BorderBrush = new SolidColorBrush(Color.Parse("#F59E0B")),
                BorderThickness = new Thickness(1)
            };
            var cCol = new StackPanel { Spacing = 8 };
            cCol.Children.Add(new TextBlock
            {
                Text = MegaLoc.T("SetRaConfirmTitleMsg"),
                FontSize = 11.5,
                FontWeight = FontWeight.SemiBold,
                Foreground = StormThemeBrushes.PrimaryText,
                TextWrapping = TextWrapping.Wrap
            });
            var cBtns = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 8 };
            var okBtn = new AuroraVolumetricButton { IsHero = true, Height = 30, Padding = new Thickness(12, 0) };
            okBtn.Content = new TextBlock { Text = MegaLoc.T("SetBtnConfirmRestart"), FontSize = 11, FontWeight = FontWeight.Bold, Foreground = Brushes.White, VerticalAlignment = VerticalAlignment.Center };
            okBtn.Click += (_, _) =>
            {
                _pendingHardcoreConfirm = false;
                StormMegaUiState.Instance.SetHardcoreModeFromUi(true);
                LoadTab(_activeTabIndex);
            };
            var cancelBtn = new AuroraVolumetricButton { Height = 30, Padding = new Thickness(12, 0) };
            cancelBtn.Content = new TextBlock { Text = MegaLoc.T("ActionCancel"), FontSize = 11, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center };
            cancelBtn.Click += (_, _) =>
            {
                _pendingHardcoreConfirm = false;
                LoadTab(_activeTabIndex);
            };
            cBtns.Children.Add(okBtn);
            cBtns.Children.Add(cancelBtn);
            cCol.Children.Add(cBtns);
            confirmCard.Child = cCol;
            p.Children.Add(confirmCard);
        }

        bool isHardcore = s.RetroAchievementsHardcoreMode;
        var rpCheck = CreateCheck(MegaLoc.T("SetRaRichPres"), isHardcore || s.RetroAchievementsRichPresence, v => s.RetroAchievementsRichPresence = v);
        rpCheck.IsEnabled = !isHardcore;
        rpCheck.Opacity = isHardcore ? 0.55 : 1.0;
        p.Children.Add(rpCheck);
        p.Children.Add(CreateCheck(MegaLoc.T("SetRaEnableChk"), s.RetroAchievementsEnabled, v => s.RetroAchievementsEnabled = v));
        p.Children.Add(CreateCheck(MegaLoc.T("SetRaEncoreChk"), s.RetroAchievementsEncoreMode, v => s.RetroAchievementsEncoreMode = v));
        var unoffCheck = CreateCheck(MegaLoc.T("SetRaUnofficialChk"), !isHardcore && s.RetroAchievementsUnofficial, v => s.RetroAchievementsUnofficial = v);
        unoffCheck.IsEnabled = !isHardcore;
        unoffCheck.Opacity = isHardcore ? 0.55 : 1.0;
        p.Children.Add(unoffCheck);
        p.Children.Add(CreateCheck(MegaLoc.T("SetRaNotifPopupsChk"), s.RetroAchievementsNotifications, v => s.RetroAchievementsNotifications = v));
        var lbCheck = CreateCheck(MegaLoc.T("SetRaLbEvalChk"), isHardcore || s.RetroAchievementsLeaderboards, v => s.RetroAchievementsLeaderboards = v);
        lbCheck.IsEnabled = !isHardcore;
        lbCheck.Opacity = isHardcore ? 0.55 : 1.0;
        p.Children.Add(lbCheck);
        p.Children.Add(CreateCheck(MegaLoc.T("SetRaLbPopupsChk"), s.RetroAchievementsShowLeaderboardPopups, v => s.RetroAchievementsShowLeaderboardPopups = v));
        p.Children.Add(CreateCheck(MegaLoc.T("SetRaChallengeIndChk"), s.RetroAchievementsProgressIndicators, v => { s.RetroAchievementsProgressIndicators = v; s.RetroAchievementsChallengeIndicators = v; }));

        var testBtn = new AuroraVolumetricButton { Height = 34, Padding = new Thickness(16, 0), HorizontalAlignment = HorizontalAlignment.Left, Margin = new Thickness(0, 6, 0, 0) };
        testBtn.Content = new TextBlock { Text = MegaLoc.T("RaTestConn"), FontSize = 11.5, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.PrimaryText, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        testBtn.Click += async (_, _) =>
        {
            statusTxt.Text = MegaLoc.T("RaUiTestingServer");
            var (ok, _, details) = await ra.TestConnectionAsync();
            await Dispatcher.UIThread.InvokeAsync(() => statusTxt.Text = (ok ? "[OK] " : "[FAIL] ") + details);
        };
        p.Children.Add(testBtn);
    }

    private void BuildThemesTab(StackPanel p)
    {
        var s = StormMegaUiState.Instance.Settings;
        p.Children.Add(CreateSectionTitle(MegaLoc.T("SetSecThemes9")));

        (string Id, string Title, string Sub)[] themes =
        [
            ("MIDNIGHT", "STORM MIDNIGHT", MegaLoc.T("ThemeSubMidnight")),
            ("NIGHT", "STORM NIGHT", MegaLoc.T("ThemeSubNight")),
            ("DARK", "STORM DARK", MegaLoc.T("ThemeSubDark")),
            ("DAY", "STORM DAY", MegaLoc.T("ThemeSubDay")),
            ("FANTASY", "STORM FANTASY", MegaLoc.T("ThemeSubFantasy")),
            ("CYBERPUNK", "STORM CYBERPUNK", MegaLoc.T("ThemeSubCyberpunk")),
            ("WARHAMMER 40K", "STORM WARHAMMER 40K", MegaLoc.T("ThemeSubWh40k")),
            ("ELEMENTAL", "STORM ELEMENTAL", MegaLoc.T("ThemeSubElemental")),
            ("STORM", "STORM AURORA", MegaLoc.T("ThemeSubStorm"))
        ];

        var themesGrid = new UniformGrid { Columns = 3 };
        foreach (var t in themes)
        {
            bool sel = string.Equals(AuroraThemeManager.Instance.CurrentTheme.Id, t.Id, StringComparison.OrdinalIgnoreCase);
            var btn = new Button
            {
                Margin = new Thickness(4),
                Padding = new Thickness(8, 6),
                Background = sel ? StormThemeBrushes.HoverSurface : StormThemeBrushes.CardSurface,
                BorderBrush = sel ? StormThemeBrushes.Accent : StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1),
                CornerRadius = new CornerRadius(8),
                Cursor = new Cursor(StandardCursorType.Hand),
                HorizontalContentAlignment = HorizontalAlignment.Center
            };
            var st = new StackPanel { Spacing = 2, HorizontalAlignment = HorizontalAlignment.Center };
            st.Children.Add(new TextBlock { Text = t.Title, FontSize = 11, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.PrimaryText, HorizontalAlignment = HorizontalAlignment.Center, TextTrimming = TextTrimming.CharacterEllipsis });
            st.Children.Add(new TextBlock { Text = t.Sub, FontSize = 9.5, Foreground = StormThemeBrushes.SecondaryText, HorizontalAlignment = HorizontalAlignment.Center, TextTrimming = TextTrimming.CharacterEllipsis });
            btn.Content = st;
            btn.Click += (_, _) =>
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                s.Theme = t.Id;
                CommitSave();
                AuroraThemeManager.Instance.ApplyTheme(t.Id);
            };
            themesGrid.Children.Add(btn);
        }
        p.Children.Add(themesGrid);

        p.Children.Add(CreateSectionTitle(MegaLoc.T("SetSecAccents13")));
        var accentsWrap = new WrapPanel { Orientation = Orientation.Horizontal };
        foreach (var kind in Enum.GetValues<AuroraAccentKind>())
        {
            var (swatchColor, _) = AuroraThemeManager.ResolveAccentColors(AuroraThemeManager.Instance.CurrentTheme, kind);
            bool activeAccent = AuroraThemeManager.Instance.CurrentAccentOverride == kind;
            var swatchBtn = new Button
            {
                Margin = new Thickness(0, 0, 6, 6),
                Padding = new Thickness(8, 5),
                CornerRadius = new CornerRadius(8),
                Background = activeAccent ? StormThemeBrushes.HoverSurface : StormThemeBrushes.CardSurface,
                BorderBrush = activeAccent ? new SolidColorBrush(swatchColor) : StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1),
                Cursor = new Cursor(StandardCursorType.Hand)
            };
            var row = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 6, VerticalAlignment = VerticalAlignment.Center };
            row.Children.Add(new Border { Width = 12, Height = 12, CornerRadius = new CornerRadius(6), Background = new SolidColorBrush(swatchColor) });
            row.Children.Add(new TextBlock { Text = kind == AuroraAccentKind.DefaultThemeAccent ? MegaLoc.T("SetAccentByTheme") : kind.ToString(), FontSize = 10.5, Foreground = StormThemeBrushes.PrimaryText });
            swatchBtn.Content = row;
            swatchBtn.Click += (_, _) =>
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                s.AccentName = kind.ToString();
                CommitSave();
                AuroraThemeManager.Instance.ApplyTheme(AuroraThemeManager.Instance.CurrentTheme.Id, kind);
            };
            accentsWrap.Children.Add(swatchBtn);
        }
        p.Children.Add(accentsWrap);

        p.Children.Add(CreateSectionTitle(MegaLoc.T("SetSecFonts10")));
        var fontsGrid = new UniformGrid { Columns = 2 };
        foreach (var preset in Enum.GetValues<AuroraTypographyPreset>())
        {
            bool activeFont = AuroraThemeManager.Instance.CurrentTypography == preset;
            var fBtn = new Button
            {
                Margin = new Thickness(3),
                Padding = new Thickness(8, 5),
                CornerRadius = new CornerRadius(6),
                Background = activeFont ? StormThemeBrushes.HoverSurface : StormThemeBrushes.CardSurface,
                BorderBrush = activeFont ? StormThemeBrushes.Accent : StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1),
                Cursor = new Cursor(StandardCursorType.Hand),
                HorizontalContentAlignment = HorizontalAlignment.Center,
                Content = new TextBlock { Text = preset.ToString(), FontSize = 11, FontFamily = AuroraThemeManager.ResolveFontFamily(preset), Foreground = StormThemeBrushes.PrimaryText }
            };
            fBtn.Click += (_, _) =>
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                s.TypographyName = preset.ToString();
                CommitSave();
                AuroraThemeManager.Instance.ApplyTheme(AuroraThemeManager.Instance.CurrentTheme.Id, null, preset);
            };
            fontsGrid.Children.Add(fBtn);
        }
        p.Children.Add(fontsGrid);

        p.Children.Add(CreateSectionTitle(MegaLoc.T("SetSecLangUpdater")));
        var langGrid = new UniformGrid { Columns = 4 };
        foreach (var l in MegaLoc.SupportedLanguages)
        {
            bool activeLang = string.Equals(MegaLoc.CurrentLanguage, l.Code, StringComparison.OrdinalIgnoreCase);
            var lBtn = new Button
            {
                Margin = new Thickness(3),
                Padding = new Thickness(6, 5),
                Background = activeLang ? StormThemeBrushes.HoverSurface : StormThemeBrushes.CardSurface,
                BorderBrush = activeLang ? StormThemeBrushes.Accent : StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1),
                CornerRadius = new CornerRadius(6),
                Cursor = new Cursor(StandardCursorType.Hand),
                HorizontalContentAlignment = HorizontalAlignment.Center
            };
            lBtn.Content = new TextBlock
            {
                Text = l.NativeName,
                FontSize = 11,
                FontWeight = activeLang ? FontWeight.Bold : FontWeight.Medium,
                HorizontalAlignment = HorizontalAlignment.Center,
                Foreground = StormThemeBrushes.PrimaryText
            };
            lBtn.Click += (_, _) =>
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                MegaLoc.CurrentLanguage = l.Code;
                s.Language = l.Code;
                CommitSave();
                LoadTab(_activeTabIndex);
            };
            langGrid.Children.Add(lBtn);
        }
        p.Children.Add(langGrid);

        var updateCard = new Border
        {
            Padding = new Thickness(14, 12),
            CornerRadius = new CornerRadius(10),
            Background = StormThemeBrushes.RowSurface,
            BorderBrush = StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1)
        };
        var uStack = new StackPanel { Spacing = 8 };
        uStack.Children.Add(new TextBlock
        {
            Text = MegaLoc.Format("SetUpdateMirrorStatusFmt", MegaLoc.AppVersion),
            FontSize = 11.5,
            Foreground = StormThemeBrushes.BodyText,
            TextWrapping = TextWrapping.Wrap
        });
        uStack.Children.Add(CreateCheck(MegaLoc.T("SetAutoCheckUpdatesChk"), s.AutoCheckUpdates, v => s.AutoCheckUpdates = v));
        uStack.Children.Add(CreateCombo(
            MegaLoc.T("DefaultUpdateSourceSetting"),
            [MegaLoc.T("UpdateSourceAsk"), "STORM GAMES WORLD", "GitHub"],
            Math.Clamp(s.DefaultUpdateSourceSetting, 0, 2),
            idx => s.DefaultUpdateSourceSetting = Math.Clamp(idx, 0, 2)));
        uStack.Children.Add(CreateCheck(MegaLoc.T("AutoCheckGameUpdatesSetting"), s.AutoCheckGameUpdates, v =>
        {
            s.AutoCheckGameUpdates = v;
            if (v) _ = StormMegaUiState.Instance.RefreshCatalogAndUpdatesAsync(forceRefresh: false);
        }));
        uStack.Children.Add(CreateCheck(MegaLoc.T("SetCloseToTrayChk"), s.MinimizeToTrayOnClose, v => s.MinimizeToTrayOnClose = v));

        var updBtn = new AuroraVolumetricButton { Height = 32, Padding = new Thickness(16, 0), HorizontalAlignment = HorizontalAlignment.Left };
        var updStack = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 6, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        updStack.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.UpdateRocket, Size = 14, VerticalAlignment = VerticalAlignment.Center });
        updStack.Children.Add(new TextBlock { Text = MegaLoc.T("SetBtnCheckUpdatesNow"), FontSize = 11.5, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center });
        updBtn.Content = updStack;
        updBtn.Click += (_, _) => StormMegaUiState.Instance.RequestUpdateCheck(true);
        uStack.Children.Add(updBtn);
        updateCard.Child = uStack;
        p.Children.Add(updateCard);

        p.Children.Add(CreateSectionTitle(MegaLoc.T("SetSecAboutOpenSource")));
        var aboutCard = new Border
        {
            Padding = new Thickness(14, 10),
            CornerRadius = new CornerRadius(10),
            Background = StormThemeBrushes.RowSurface,
            BorderBrush = StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1)
        };
        var aboutCol = new StackPanel { Spacing = 8 };
        aboutCol.Children.Add(new TextBlock
        {
            Text = MegaLoc.Format("SetAboutMplDescFmt", MegaLoc.AppVersion),
            FontSize = 11.5,
            Foreground = StormThemeBrushes.BodyText,
            TextWrapping = TextWrapping.Wrap
        });
        var (aboutVkVer, aboutGlVer) = SkiaLcdViewportControl.ProbeGraphicsApiVersions();
        aboutCol.Children.Add(new TextBlock
        {
            Text = $"{SkiaLcdViewportControl.ActiveRendererInfo} | {string.Format(MegaLoc.T("RendererApiInfoFormat"), aboutVkVer, aboutGlVer)}",
            FontSize = 11,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap
        });
        var copyDiagBtn = new AuroraVolumetricButton { Height = 30, Padding = new Thickness(12, 0), HorizontalAlignment = HorizontalAlignment.Left };
        var copyDiagLbl = new TextBlock
        {
            Text = MegaLoc.T("AboutDiagnosticsCopyBtn"),
            FontSize = 11,
            FontWeight = FontWeight.SemiBold,
            Foreground = StormThemeBrushes.PrimaryText,
            VerticalAlignment = VerticalAlignment.Center
        };
        copyDiagBtn.Content = copyDiagLbl;
        copyDiagBtn.Click += async (_, _) =>
        {
            string diag = string.Join("\n",
                $"App: STORM MEGA {MegaLoc.AppVersion}",
                $"OS: {Environment.OSVersion}",
                $"CPU Cores: {Environment.ProcessorCount} (64-bit: {Environment.Is64BitOperatingSystem})",
                $"Active Backend: {SkiaLcdViewportControl.ActiveRendererInfo}",
                $"Preferred Renderer: {(s.GraphicsBackend == 1 ? "Vulkan" : "OpenGL")}",
                $"Vulkan: {aboutVkVer} (min 1.1)",
                $"OpenGL: {aboutGlVer} (min 3.0)");
            var clip = TopLevel.GetTopLevel(this)?.Clipboard;
            if (clip != null)
            {
                await clip.SetTextAsync(diag);
                StormMegaUiState.Instance.NotifyStatus(MegaLoc.T("AboutDiagnosticsCopied"));
            }
        };
        aboutCol.Children.Add(copyDiagBtn);
        var linksWrap = new WrapPanel { Orientation = Orientation.Horizontal };
        linksWrap.Children.Add(CreateExternalLinkBtn($"{MegaLoc.T("PrivacyPolicyLink")} (PRIVACY_POLICY.md)", "https://github.com/ReiKatari/STORM_MEGA/blob/main/PRIVACY_POLICY.md"));
        linksWrap.Children.Add(CreateExternalLinkBtn($"{MegaLoc.T("ThirdPartyLicensesLink")} (THIRD_PARTY_LICENSES.md)", "https://github.com/ReiKatari/STORM_MEGA/blob/main/THIRD_PARTY_LICENSES.md"));
        linksWrap.Children.Add(CreateExternalLinkBtn(MegaLoc.T("SetGithubSourceBtn"), "https://github.com/ReiKatari/STORM_MEGA"));
        linksWrap.Children.Add(CreateExternalLinkBtn("STORM GAMES WORLD", "https://stormgamesworld.ru/programs?repo=STORM_MEGA"));
        aboutCol.Children.Add(linksWrap);
        aboutCard.Child = aboutCol;
        p.Children.Add(aboutCard);
    }

    private static AuroraVolumetricButton CreateExternalLinkBtn(string label, string url)
    {
        var btn = new AuroraVolumetricButton { Height = 30, Padding = new Thickness(12, 0), Margin = new Thickness(0, 0, 8, 6) };
        btn.Content = new TextBlock
        {
            Text = label,
            FontSize = 11,
            FontWeight = FontWeight.SemiBold,
            Foreground = StormThemeBrushes.Accent,
            VerticalAlignment = VerticalAlignment.Center
        };
        btn.Click += (_, _) =>
        {
            try
            {
                Process.Start(new ProcessStartInfo(url) { UseShellExecute = true });
            }
            catch { }
        };
        StormTooltipHelper.SetTip(btn, url);
        return btn;
    }

    private static TextBlock CreateSectionTitle(string title) => new()
    {
        Text = title.ToUpperInvariant(),
        FontSize = 11,
        FontWeight = FontWeight.Bold,
        Foreground = StormThemeBrushes.Accent,
        Margin = new Thickness(0, 6, 0, 2),
        TextWrapping = TextWrapping.Wrap
    };

    private Control CreateCheck(string label, bool initial, Action<bool> onChange, string? tooltip = null)
    {
        var cb = new AuroraNeonCheckBox { Label = label, IsChecked = initial, Margin = new Thickness(0, 2) };
        cb.IsCheckedChanged += (_, chk) =>
        {
            onChange(chk);
            CommitSave();
        };
        StormTooltipHelper.SetTip(cb, string.IsNullOrWhiteSpace(tooltip) ? label : tooltip);
        return cb;
    }

    private static string FormatSliderLabel(string label, double value, string unit) =>
        unit == "%" ? $"{label} {value:0.##}%" : (string.IsNullOrEmpty(unit) ? $"{label} {value:0.##}" : $"{label} {value:0.##} {unit}");

    private Grid CreateSlider(string label, double min, double max, double initial, string unit, Action<double> onChange, Func<double, double>? quantize = null, string? tooltip = null)
    {
        double initVal = quantize != null ? quantize(initial) : initial;
        var g = new Grid { Margin = new Thickness(0, 4), RowDefinitions = new RowDefinitions("Auto,Auto") };
        var lbl = new TextBlock { Text = FormatSliderLabel(label, initVal, unit), FontSize = 11, Foreground = StormThemeBrushes.BodyText, TextWrapping = TextWrapping.Wrap };
        g.Children.Add(lbl);
        var slider = new AuroraVolumetricSlider { Minimum = min, Maximum = max, Value = Math.Clamp(initVal, min, max), Height = 24 };
        slider.ValueChanged += (_, val) =>
        {
            double qv = quantize != null ? quantize(val) : val;
            lbl.Text = FormatSliderLabel(label, qv, unit);
            onChange(qv);
            ScheduleDebouncedSave();
        };
        string tip = string.IsNullOrWhiteSpace(tooltip) ? label.TrimEnd(':') : tooltip;
        StormTooltipHelper.SetTip(g, tip);
        StormTooltipHelper.SetTip(slider, tip);
        g.Children.Add(slider);
        Grid.SetRow(slider, 1);
        return g;
    }

    private Grid CreateComboWithDesc(string label, string[] options, string[] descriptions, int selectedIndex, Action<int> onSelect, bool reloadAfter = false)
    {
        int clamped = Math.Clamp(selectedIndex, 0, Math.Max(0, options.Length - 1));
        var g = new Grid
        {
            ColumnDefinitions = new ColumnDefinitions("*,Auto"),
            RowDefinitions = new RowDefinitions("Auto,Auto"),
            Margin = new Thickness(0, 4)
        };
        g.Children.Add(new TextBlock
        {
            Text = label,
            FontSize = 11.5,
            Foreground = StormThemeBrushes.BodyText,
            VerticalAlignment = VerticalAlignment.Center,
            TextWrapping = TextWrapping.Wrap,
            Margin = new Thickness(0, 0, 12, 0)
        });
        var descText = new TextBlock
        {
            Text = clamped < descriptions.Length ? descriptions[clamped] : string.Empty,
            FontSize = 10.5,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap,
            Margin = new Thickness(0, 2, 12, 2)
        };
        g.Children.Add(descText);
        Grid.SetRow(descText, 1);
        Grid.SetColumnSpan(descText, 2);

        var combo = new ComboBox
        {
            HorizontalAlignment = HorizontalAlignment.Right,
            MinWidth = 200,
            MaxWidth = 260,
            Width = 240,
            ItemsSource = options,
            SelectedIndex = clamped
        };
        string FormatComboTip(int idx)
        {
            string baseLabel = label.TrimEnd(':');
            string desc = idx >= 0 && idx < descriptions.Length ? descriptions[idx] : string.Empty;
            return string.IsNullOrWhiteSpace(desc) ? baseLabel : $"{baseLabel} - {desc}";
        }
        StormTooltipHelper.SetTip(g, FormatComboTip(clamped));
        StormTooltipHelper.SetTip(combo, FormatComboTip(clamped));
        combo.SelectionChanged += (_, _) =>
        {
            if (combo.SelectedIndex >= 0)
            {
                int idx = combo.SelectedIndex;
                descText.Text = idx < descriptions.Length ? descriptions[idx] : string.Empty;
                StormTooltipHelper.SetTip(g, FormatComboTip(idx));
                StormTooltipHelper.SetTip(combo, FormatComboTip(idx));
                onSelect(idx);
                CommitSave();
                if (reloadAfter)
                {
                    Dispatcher.UIThread.Post(ReloadActiveTabPreservingScroll);
                }
            }
        };
        g.Children.Add(combo);
        Grid.SetColumn(combo, 1);
        return g;
    }

    private Grid CreateCombo(string label, string[] options, int selectedIndex, Action<int> onSelect, bool reloadAfter = false, string? tooltip = null)
    {
        var g = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto"), Margin = new Thickness(0, 4) };
        g.Children.Add(new TextBlock
        {
            Text = label,
            FontSize = 11.5,
            Foreground = StormThemeBrushes.BodyText,
            VerticalAlignment = VerticalAlignment.Center,
            TextWrapping = TextWrapping.Wrap,
            Margin = new Thickness(0, 0, 12, 0)
        });
        var combo = new ComboBox
        {
            HorizontalAlignment = HorizontalAlignment.Right,
            MinWidth = 200,
            MaxWidth = 260,
            Width = 240,
            ItemsSource = options,
            SelectedIndex = Math.Clamp(selectedIndex, 0, Math.Max(0, options.Length - 1))
        };
        string tip = string.IsNullOrWhiteSpace(tooltip) ? label.TrimEnd(':') : tooltip;
        StormTooltipHelper.SetTip(g, tip);
        StormTooltipHelper.SetTip(combo, tip);
        combo.SelectionChanged += (_, _) =>
        {
            if (combo.SelectedIndex >= 0)
            {
                onSelect(combo.SelectedIndex);
                CommitSave();
                if (reloadAfter)
                {
                    Dispatcher.UIThread.Post(ReloadActiveTabPreservingScroll);
                }
            }
        };
        g.Children.Add(combo);
        Grid.SetColumn(combo, 1);
        return g;
    }

    private Grid CreateTextRow(string label, string initial, Action<string> onChange, string? tooltip = null)
    {
        var g = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto"), Margin = new Thickness(0, 4) };
        g.Children.Add(new TextBlock
        {
            Text = label,
            FontSize = 11.5,
            Foreground = StormThemeBrushes.BodyText,
            VerticalAlignment = VerticalAlignment.Center,
            TextWrapping = TextWrapping.Wrap,
            Margin = new Thickness(0, 0, 12, 0)
        });
        var tb = new TextBox { Text = initial, HorizontalAlignment = HorizontalAlignment.Right, MinWidth = 200, MaxWidth = 260, Width = 240, Height = 30 };
        tb.TextChanged += (_, _) =>
        {
            onChange(tb.Text ?? string.Empty);
            ScheduleDebouncedSave();
        };
        string tip = string.IsNullOrWhiteSpace(tooltip) ? label.TrimEnd(':') : tooltip;
        StormTooltipHelper.SetTip(g, tip);
        StormTooltipHelper.SetTip(tb, tip);
        g.Children.Add(tb);
        Grid.SetColumn(tb, 1);
        return g;
    }

    private Grid CreatePathRow(string label, string initial, string[] patterns, Action<string> onTextChange, Action<string> onPicked, string? tooltip = null)
    {
        var g = new Grid { ColumnDefinitions = new ColumnDefinitions("*,210,Auto"), Margin = new Thickness(0, 4) };
        g.Children.Add(new TextBlock
        {
            Text = label,
            FontSize = 11.5,
            Foreground = StormThemeBrushes.BodyText,
            VerticalAlignment = VerticalAlignment.Center,
            TextWrapping = TextWrapping.Wrap,
            Margin = new Thickness(0, 0, 12, 0)
        });
        var tb = new TextBox { Text = initial, Height = 30, MinWidth = 0 };
        tb.TextChanged += (_, _) => onTextChange(tb.Text ?? string.Empty);
        g.Children.Add(tb);
        Grid.SetColumn(tb, 1);
        var btn = new Button
        {
            Content = "...",
            Foreground = StormThemeBrushes.PrimaryText,
            Width = 34,
            Height = 30,
            Margin = new Thickness(6, 0, 0, 0),
            Cursor = new Cursor(StandardCursorType.Hand),
            HorizontalContentAlignment = HorizontalAlignment.Center,
            VerticalContentAlignment = VerticalAlignment.Center
        };
        btn.Click += async (_, _) =>
        {
            var top = TopLevel.GetTopLevel(this);
            if (top?.StorageProvider == null) return;
            var files = await top.StorageProvider.OpenFilePickerAsync(new FilePickerOpenOptions
            {
                Title = label,
                AllowMultiple = false,
                FileTypeFilter = [new FilePickerFileType(label) { Patterns = patterns }, FilePickerFileTypes.All]
            });
            string? path = files.Count > 0 ? files[0].TryGetLocalPath() : null;
            if (!string.IsNullOrWhiteSpace(path))
            {
                tb.Text = path;
                onPicked(path);
            }
        };
        string tip = string.IsNullOrWhiteSpace(tooltip) ? label.TrimEnd(':') : tooltip;
        StormTooltipHelper.SetTip(g, tip);
        StormTooltipHelper.SetTip(tb, tip);
        StormTooltipHelper.SetTip(btn, MegaLoc.T("BtnBrowse"));
        g.Children.Add(btn);
        Grid.SetColumn(btn, 2);
        return g;
    }
}
