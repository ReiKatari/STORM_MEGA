// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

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
using StormMega.Core.Localization;
using StormMega.Core.Native;
using StormMega.UI.Common;
using StormMega.UI.Views.Emulation;

namespace StormMega.UI.Views.Skins;

/// <summary>
/// Dedicated 12-system Sega 3D Skin and Overlay customization studio
/// with live SkiaSharp mini-renders for every chassis skin and button/bezel overlay profile.
/// </summary>
public class MegaSkinAndOverlayViews : Grid
{
    private readonly ComboBox _platformCombo;
    private readonly StackPanel _bodyStack;
    private readonly TextBlock _titleText;
    private readonly TextBlock _subtitleText;
    private Image? _overlayLivePreview;
    private Grid? _ovGrid;
    private Border? _previewFrame;
    private int _selectedSystemTab;
    private bool _suppressPlatformChange;

    public MegaSkinAndOverlayViews()
    {
        Margin = new Thickness(16, 8, 16, 12);
        RowDefinitions = new RowDefinitions("Auto,*");

        var headerCard = new AuroraGlassCard { Padding = new Thickness(16, 12), Margin = new Thickness(0, 0, 0, 10), SpotlightEnabled = true };
        var hGrid = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto"), ColumnSpacing = 12, RowSpacing = 8 };
        var titleCol = new StackPanel { Spacing = 3 };
        _titleText = new TextBlock { Text = MegaLoc.T("StudioTitle"), FontSize = 14.5, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.Accent, TextWrapping = TextWrapping.Wrap };
        _subtitleText = new TextBlock { Text = MegaLoc.T("StudioSubtitle"), FontSize = 11.5, Foreground = StormThemeBrushes.SecondaryText, TextWrapping = TextWrapping.Wrap };
        titleCol.Children.Add(_titleText);
        titleCol.Children.Add(_subtitleText);
        hGrid.Children.Add(titleCol);

        var platOptions = StormMegaSkinCatalog.AllPlatforms
            .Select(tp => new DropdownOptionItem(tp.GetDisplayName(), StormDropdownIcons.IconFileForPlatform(tp)))
            .ToArray();
        _platformCombo = new ComboBox
        {
            ItemTemplate = StormDropdownIcons.ItemTemplate,
            ItemsSource = platOptions,
            SelectedIndex = 0,
            MinWidth = 230,
            MaxWidth = 310,
            Height = 36,
            CornerRadius = new CornerRadius(9),
            VerticalAlignment = VerticalAlignment.Center
        };
        _platformCombo.SelectionChanged += (_, _) =>
        {
            if (_suppressPlatformChange || _platformCombo.SelectedIndex < 0) return;
            AuroraTactileFeedbackService.Instance.PlayClick();
            _selectedSystemTab = _platformCombo.SelectedIndex;
            RefreshBody();
        };
        hGrid.Children.Add(_platformCombo);
        Grid.SetColumn(_platformCombo, 1);

        headerCard.Content = hGrid;
        Children.Add(headerCard);

        var scroll = new ScrollViewer
        {
            Padding = new Thickness(0, 0, 14, 0),
            HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled
        };
        _bodyStack = new StackPanel { Spacing = 14 };
        scroll.Content = _bodyStack;
        Children.Add(scroll);
        Grid.SetRow(scroll, 1);

        PropertyChanged += (_, ch) =>
        {
            if (ch.Property == BoundsProperty && Bounds.Width > 0)
            {
                bool narrowHeader = Bounds.Width < 700;
                if (narrowHeader)
                {
                    hGrid.ColumnDefinitions = new ColumnDefinitions("*");
                    hGrid.RowDefinitions = new RowDefinitions("Auto,Auto");
                    Grid.SetColumn(_platformCombo, 0);
                    Grid.SetRow(_platformCombo, 1);
                }
                else
                {
                    hGrid.ColumnDefinitions = new ColumnDefinitions("*,Auto");
                    hGrid.RowDefinitions = new RowDefinitions("Auto");
                    Grid.SetColumn(_platformCombo, 1);
                    Grid.SetRow(_platformCombo, 0);
                }
                ApplyOvGridLayout();
            }
        };

        MegaLoc.LanguageChanged += _ => Dispatcher.UIThread.Post(() =>
        {
            _titleText.Text = MegaLoc.T("StudioTitle");
            _subtitleText.Text = MegaLoc.T("StudioSubtitle");
            RefreshBody();
        });
        StormThemeBrushes.BindTheme(this, RefreshBody);
        RefreshBody();
    }

    private void ApplyOvGridLayout()
    {
        if (_ovGrid == null || _previewFrame == null) return;
        bool stackVert = Bounds.Width > 0 && Bounds.Width < 860;
        if (stackVert)
        {
            _ovGrid.ColumnDefinitions = new ColumnDefinitions("*");
            _ovGrid.RowDefinitions = new RowDefinitions("Auto,Auto");
            Grid.SetColumn(_previewFrame, 0);
            Grid.SetRow(_previewFrame, 1);
        }
        else
        {
            _ovGrid.ColumnDefinitions = new ColumnDefinitions("*,300");
            _ovGrid.RowDefinitions = new RowDefinitions("Auto");
            Grid.SetColumn(_previewFrame, 1);
            Grid.SetRow(_previewFrame, 0);
        }
    }

    public void RefreshBody()
    {
        _titleText.Foreground = StormThemeBrushes.Accent;
        _subtitleText.Foreground = StormThemeBrushes.SecondaryText;
        _suppressPlatformChange = true;
        try
        {
            _platformCombo.SelectedIndex = Math.Clamp(_selectedSystemTab, 0, StormMegaSkinCatalog.AllPlatforms.Count - 1);
        }
        finally
        {
            _suppressPlatformChange = false;
        }

        _bodyStack.Children.Clear();
        var s = StormMegaUiState.Instance.Settings;
        var platList = StormMegaSkinCatalog.AllPlatforms;
        StormPlatform plat = platList[Math.Clamp(_selectedSystemTab, 0, platList.Count - 1)];

        // 1. 3D Console Skins Catalog with Live SkiaSharp Mini-Renders
        var skinCard = new AuroraGlassCard { Padding = new Thickness(16), SpotlightEnabled = true };
        var skinStack = new StackPanel { Spacing = 10 };
        skinStack.Children.Add(new TextBlock
        {
            Text = MegaLoc.Format("StudioPickSkinFmt", plat),
            FontSize = 11.5,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.Accent
        });

        var enable3dCheck = new AuroraNeonCheckBox { Label = MegaLoc.T("SetSkinEnable3d"), IsChecked = s.ConsoleSkinEnabled };
        enable3dCheck.IsCheckedChanged += (_, v) =>
        {
            s.ConsoleSkinEnabled = v;
            StormMegaUiState.Instance.NotifySkinOrOverlayChanged();
            RefreshBody();
        };
        skinStack.Children.Add(enable3dCheck);

        var skinsWrap = new WrapPanel { Orientation = Orientation.Horizontal };
        string currentKey = s.GetSkinKey(plat);
        bool noneActive = !s.ConsoleSkinEnabled || string.Equals(currentKey, "none", StringComparison.OrdinalIgnoreCase);
        skinsWrap.Children.Add(CreateSkinTile(plat, MegaConsoleSkinRenderer.GetPaletteByKey("none"), noneActive, () =>
        {
            s.SetSkinKey(plat, "none");
            s.ConsoleSkinEnabled = false;
            StormMegaUiState.Instance.NotifySkinOrOverlayChanged();
            RefreshBody();
        }));
        foreach (var skinDef in StormMegaSkinCatalog.ForPlatform(plat))
        {
            var pal = MegaConsoleSkinRenderer.GetPaletteByKey(skinDef.Key);
            bool active = s.ConsoleSkinEnabled && string.Equals(currentKey, skinDef.Key, StringComparison.OrdinalIgnoreCase);
            skinsWrap.Children.Add(CreateSkinTile(plat, pal, active, () =>
            {
                s.SetSkinKey(plat, skinDef.Key);
                s.ConsoleSkinEnabled = true;
                StormMegaUiState.Instance.NotifySkinOrOverlayChanged();
                RefreshBody();
            }));
        }
        skinStack.Children.Add(skinsWrap);

        var nightCheck = new AuroraNeonCheckBox { Label = MegaLoc.T("StudioSkinDimmingLong"), IsChecked = s.SkinNightDimming };
        nightCheck.IsCheckedChanged += (_, v) =>
        {
            s.SkinNightDimming = v;
            StormMegaUiState.Instance.NotifySkinOrOverlayChanged();
        };
        skinStack.Children.Add(nightCheck);
        skinCard.Content = skinStack;
        _bodyStack.Children.Add(skinCard);

        // 1b. Per-System Auto-Adapting Bezels & Custom PNG Import
        var prof = s.GetOverlayProfileForPlatform(plat);
        var bezelCard = new AuroraGlassCard { Padding = new Thickness(16), SpotlightEnabled = true };
        var bezelStack = new StackPanel { Spacing = 10 };
        var bezelHeader = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto") };
        bezelHeader.Children.Add(new TextBlock
        {
            Text = MegaLoc.Format("StudioPickBezelFmt", plat),
            FontSize = 11.5,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.Accent,
            VerticalAlignment = VerticalAlignment.Center
        });
        var importBezelBtn = new AuroraVolumetricButton { Height = 30, Padding = new Thickness(12, 0) };
        importBezelBtn.Content = new TextBlock { Text = MegaLoc.T("BezelImportPngBtn"), FontSize = 11, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.PrimaryText };
        importBezelBtn.Click += async (_, _) =>
        {
            var top = TopLevel.GetTopLevel(this);
            if (top?.StorageProvider == null) return;
            var picked = await top.StorageProvider.OpenFilePickerAsync(new Avalonia.Platform.Storage.FilePickerOpenOptions
            {
                AllowMultiple = false,
                Title = MegaLoc.T("BezelImportPngBtn"),
                FileTypeFilter = [new Avalonia.Platform.Storage.FilePickerFileType("PNG / Image") { Patterns = ["*.png", "*.jpg", "*.jpeg", "*.webp"] }]
            });
            if (picked.Count > 0)
            {
                string? localPath = picked[0].TryGetLocalPath();
                string? imported = localPath != null ? MegaBezelRenderer.ImportCustomBezelPng(localPath, plat) : null;
                if (imported != null)
                {
                    prof.CustomBezelPath = imported;
                    prof.BezelTheme = SystemBezelTheme.CustomPng;
                    StormMegaUiState.Instance.NotifySkinOrOverlayChanged();
                    RefreshBody();
                }
            }
        };
        bezelHeader.Children.Add(importBezelBtn);
        Grid.SetColumn(importBezelBtn, 1);
        bezelStack.Children.Add(bezelHeader);

        var bezelWrap = new WrapPanel { Orientation = Orientation.Horizontal };
        foreach (var bTheme in Enum.GetValues<SystemBezelTheme>())
        {
            if (bTheme == SystemBezelTheme.CustomPng && string.IsNullOrWhiteSpace(prof.CustomBezelPath)) continue;
            bool bActive = prof.BezelTheme == bTheme;
            bezelWrap.Children.Add(CreateBezelTile(plat, bTheme, prof.CustomBezelPath, bActive, () =>
            {
                prof.BezelTheme = bTheme;
                StormMegaUiState.Instance.NotifySkinOrOverlayChanged();
                RefreshBody();
            }));
        }
        bezelStack.Children.Add(bezelWrap);
        bezelStack.Children.Add(CreateSlider(MegaLoc.T("BezelDimmingSlider"), 30, 100, prof.BezelDimmingPercent, "%", v =>
        {
            prof.BezelDimmingPercent = (int)Math.Round(v);
            StormMegaUiState.Instance.NotifySkinOrOverlayChanged();
        }));
        bezelCard.Content = bezelStack;
        _bodyStack.Children.Add(bezelCard);

        // 2. Per-System Overlay Profile & Live SkiaSharp Preview
        var overlayCard = new AuroraGlassCard { Padding = new Thickness(16), SpotlightEnabled = true };
        _ovGrid = new Grid { ColumnDefinitions = new ColumnDefinitions("*,300"), ColumnSpacing = 16, RowSpacing = 12 };

        var controlsCol = new StackPanel { Spacing = 8 };
        controlsCol.Children.Add(new TextBlock
        {
            Text = MegaLoc.Format("StudioOverlayProfileFmt", plat),
            FontSize = 11.5,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.Accent
        });

        string[] layoutLabels =
        [
            MegaLoc.T("OverlayLayoutNone"),
            MegaLoc.T("OverlayLayoutMinimalFrame"),
            MegaLoc.T("OverlayLayoutClassicBezel"),
            MegaLoc.T("OverlayLayoutGlassDeck"),
            MegaLoc.T("OverlayLayoutRetroPlastic"),
            MegaLoc.T("OverlayLayoutStormNeonDeck"),
            MegaLoc.T("OverlayLayoutCyberGrid"),
            MegaLoc.T("OverlayLayoutPocketMono")
        ];
        controlsCol.Children.Add(CreateCombo(MegaLoc.T("StudioOverlayLayoutLabel"), layoutLabels, (int)prof.OverlayLayout, idx =>
        {
            prof.OverlayLayout = (OverlayBezelStyle)idx;
            StormMegaUiState.Instance.NotifySkinOrOverlayChanged();
            UpdateOverlayPreview(plat, prof);
        }));

        string[] btnStyleLabels =
        [
            MegaLoc.T("OverlayBtnStormNeon"),
            MegaLoc.T("OverlayBtnGenesisBlackRed"),
            MegaLoc.T("OverlayBtnMegaDriveBlue"),
            MegaLoc.T("OverlayBtnSegaCdTitanium"),
            MegaLoc.T("OverlayBtnSega32xAmber"),
            MegaLoc.T("OverlayBtnMasterCrimson"),
            MegaLoc.T("OverlayBtnMarkIIIWhite"),
            MegaLoc.T("OverlayBtnGameGearCobalt"),
            MegaLoc.T("OverlayBtnSg1000Steel"),
            MegaLoc.T("OverlayBtnSc3000Matrix"),
            MegaLoc.T("OverlayBtnPicoBubblegum"),
            MegaLoc.T("OverlayBtnNomadGold"),
            MegaLoc.T("OverlayBtnArcadeCandy"),
            MegaLoc.T("OverlayBtnMatteDark"),
            MegaLoc.T("OverlayBtnCrystalGlass"),
            MegaLoc.T("OverlayBtnCyberpunk")
        ];
        controlsCol.Children.Add(CreateCombo(MegaLoc.T("StudioBtnStyleLabel"), btnStyleLabels, (int)prof.ButtonStyle, idx =>
        {
            prof.ButtonStyle = (OverlayButtonStyle)idx;
            StormMegaUiState.Instance.NotifySkinOrOverlayChanged();
            UpdateOverlayPreview(plat, prof);
        }));

        controlsCol.Children.Add(CreateCombo(MegaLoc.T("SystemLcdFilterLabel"),
        [
            MegaLoc.T("FilterNearest"),
            MegaLoc.T("FilterBilinear"),
            MegaLoc.T("FilterLcdGrid"),
            MegaLoc.T("FilterRgbSubpixel"),
            MegaLoc.T("FilterXbrzLite"),
            MegaLoc.T("FilterCrtScanlines"),
            MegaLoc.T("FilterSharpBilinear"),
            MegaLoc.T("FilterFsr1"),
            MegaLoc.T("FilterFsr3")
        ], (int)prof.LcdFilter, idx =>
        {
            prof.LcdFilter = (StormVideoFilter)idx;
            s.VideoFilter = prof.LcdFilter;
            StormMegaUiState.Instance.NotifySkinOrOverlayChanged();
        }));

        controlsCol.Children.Add(CreateSlider(MegaLoc.T("StudioOverlayOpacityLabel"), 0.15, 1.0, prof.Opacity, "", v =>
        {
            prof.Opacity = (float)v;
            StormMegaUiState.Instance.NotifySkinOrOverlayChanged();
            UpdateOverlayPreview(plat, prof);
        }));

        controlsCol.Children.Add(CreateSlider(MegaLoc.T("StudioOverlayScaleLabel"), 0.6, 1.6, prof.Scale, "x", v =>
        {
            prof.Scale = (float)v;
            StormMegaUiState.Instance.NotifySkinOrOverlayChanged();
            UpdateOverlayPreview(plat, prof);
        }));

        var deckCheck = new AuroraNeonCheckBox { Label = MegaLoc.T("StudioShowButtonsChk"), IsChecked = prof.ShowControlsDeck };
        deckCheck.IsCheckedChanged += (_, v) =>
        {
            prof.ShowControlsDeck = v;
            StormMegaUiState.Instance.NotifySkinOrOverlayChanged();
            UpdateOverlayPreview(plat, prof);
        };
        controlsCol.Children.Add(deckCheck);

        var lrCheck = new AuroraNeonCheckBox { Label = MegaLoc.T("StudioShowSixButtonsChk"), IsChecked = prof.ShowSixButtons };
        lrCheck.IsCheckedChanged += (_, v) =>
        {
            prof.ShowSixButtons = v;
            StormMegaUiState.Instance.NotifySkinOrOverlayChanged();
            UpdateOverlayPreview(plat, prof);
        };
        controlsCol.Children.Add(lrCheck);

        var turboCheck = new AuroraNeonCheckBox { Label = MegaLoc.T("StudioShowTurboChk"), IsChecked = prof.ShowTurboButtons };
        turboCheck.IsCheckedChanged += (_, v) =>
        {
            prof.ShowTurboButtons = v;
            StormMegaUiState.Instance.NotifySkinOrOverlayChanged();
            UpdateOverlayPreview(plat, prof);
        };
        controlsCol.Children.Add(turboCheck);

        var sepAbCheck = new AuroraNeonCheckBox { Label = MegaLoc.T("StudioSeparateABChk"), IsChecked = prof.SeparateABButtons };
        sepAbCheck.IsCheckedChanged += (_, v) =>
        {
            prof.SeparateABButtons = v;
            StormMegaUiState.Instance.NotifySkinOrOverlayChanged();
            UpdateOverlayPreview(plat, prof);
        };
        controlsCol.Children.Add(sepAbCheck);

        controlsCol.Children.Add(CreateSlider(MegaLoc.T("StudioAbSpacingLabel"), 95, 200, prof.AbSpacingPercent, "%", v =>
        {
            prof.AbSpacingPercent = (int)Math.Round(v);
            StormMegaUiState.Instance.NotifySkinOrOverlayChanged();
            UpdateOverlayPreview(plat, prof);
        }));

        _ovGrid.Children.Add(controlsCol);

        _overlayLivePreview = new Image { Width = 280, Height = 165, Stretch = Stretch.Uniform };
        _previewFrame = new Border
        {
            CornerRadius = new CornerRadius(12),
            Background = StormThemeBrushes.RowSurface,
            BorderBrush = StormThemeBrushes.StrongBorder,
            BorderThickness = new Thickness(1),
            Padding = new Thickness(10),
            VerticalAlignment = VerticalAlignment.Center,
            Child = new StackPanel
            {
                Spacing = 8,
                HorizontalAlignment = HorizontalAlignment.Center,
                Children =
                {
                    new TextBlock { Text = MegaLoc.T("StudioOverlayPreviewHdr"), FontSize = 10, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.SecondaryText, HorizontalAlignment = HorizontalAlignment.Center },
                    _overlayLivePreview
                }
            }
        };
        _ovGrid.Children.Add(_previewFrame);
        Grid.SetColumn(_previewFrame, 1);
        ApplyOvGridLayout();

        overlayCard.Content = _ovGrid;
        _bodyStack.Children.Add(overlayCard);
        UpdateOverlayPreview(plat, prof);

        // 3. Per-System Screen Size, Position, Rotation & RetroArch Shader Preset
        var scr = prof.ScreenRect ?? new ScreenRectSettings();
        prof.ScreenRect = scr;

        var screenCard = new AuroraGlassCard { Padding = new Thickness(16), SpotlightEnabled = true };
        var screenStack = new StackPanel { Spacing = 8 };
        screenStack.Children.Add(new TextBlock
        {
            Text = MegaLoc.Format("StudioScreenShaderHdrFmt", plat),
            FontSize = 11.5,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.Accent
        });

        var presetRow = new WrapPanel { Orientation = Orientation.Horizontal, Margin = new Thickness(0, 2, 0, 4) };
        (int Id, string Label)[] screenPresets =
        [
            (0, MegaLoc.T("StudioPresetInsideSkin")),
            (1, MegaLoc.T("StudioPresetMaxAspect")),
            (2, MegaLoc.T("StudioPresetFullscreen")),
            (3, MegaLoc.T("StudioPresetPixelPerfect"))
        ];
        foreach (var pr in screenPresets)
        {
            bool activePreset = !scr.UseCustom && scr.ScreenPreset == pr.Id;
            var pBtn = new AuroraVolumetricButton { IsHero = activePreset, Height = 30, Margin = new Thickness(0, 0, 8, 6), Padding = new Thickness(12, 0) };
            pBtn.Content = new TextBlock
            {
                Text = pr.Label,
                FontSize = 11,
                FontWeight = activePreset ? FontWeight.Bold : FontWeight.SemiBold,
                Foreground = activePreset ? Brushes.White : StormThemeBrushes.PrimaryText,
                VerticalAlignment = VerticalAlignment.Center
            };
            pBtn.Click += (_, _) =>
            {
                scr.UseCustom = false;
                scr.ScreenPreset = pr.Id;
                StormMegaUiState.Instance.NotifySkinOrOverlayChanged();
                RefreshBody();
            };
            presetRow.Children.Add(pBtn);
        }
        screenStack.Children.Add(presetRow);

        var hideSkinFs = new AuroraNeonCheckBox { Label = MegaLoc.T("StudioAutoHideSkinFs"), IsChecked = scr.HideSkinInFullscreen };
        hideSkinFs.IsCheckedChanged += (_, v) =>
        {
            scr.HideSkinInFullscreen = v;
            StormMegaUiState.Instance.NotifySkinOrOverlayChanged();
        };
        screenStack.Children.Add(hideSkinFs);

        var customCheck = new AuroraNeonCheckBox { Label = MegaLoc.T("StudioCustomRectChk"), IsChecked = scr.UseCustom };
        customCheck.IsCheckedChanged += (_, v) =>
        {
            scr.UseCustom = v;
            if (v) scr.ScreenPreset = 4;
            StormMegaUiState.Instance.NotifySkinOrOverlayChanged();
        };
        screenStack.Children.Add(customCheck);

        screenStack.Children.Add(CreateSlider(MegaLoc.T("StudioScreenW"), 25, 100, Math.Round(scr.WidthFraction * 100), "%", v =>
        {
            scr.UseCustom = true;
            scr.WidthFraction = (float)(v / 100.0);
            StormMegaUiState.Instance.NotifySkinOrOverlayChanged();
        }));
        screenStack.Children.Add(CreateSlider(MegaLoc.T("StudioScreenH"), 20, 100, Math.Round(scr.HeightFraction * 100), "%", v =>
        {
            scr.UseCustom = true;
            scr.HeightFraction = (float)(v / 100.0);
            StormMegaUiState.Instance.NotifySkinOrOverlayChanged();
        }));
        screenStack.Children.Add(CreateSlider(MegaLoc.T("StudioScreenPosX"), 10, 90, Math.Round(scr.CenterX * 100), "%", v =>
        {
            scr.UseCustom = true;
            scr.CenterX = (float)(v / 100.0);
            StormMegaUiState.Instance.NotifySkinOrOverlayChanged();
        }));
        screenStack.Children.Add(CreateSlider(MegaLoc.T("StudioScreenPosY"), 10, 90, Math.Round(scr.CenterY * 100), "%", v =>
        {
            scr.UseCustom = true;
            scr.CenterY = (float)(v / 100.0);
            StormMegaUiState.Instance.NotifySkinOrOverlayChanged();
        }));

        int[] rotAngles = [0, 90, 180, 270];
        int rotIdx = Math.Max(0, Array.IndexOf(rotAngles, scr.RotationDeg));
        screenStack.Children.Add(CreateCombo(MegaLoc.T("StudioScreenRotLabel"), [MegaLoc.T("StudioDeg0"), MegaLoc.T("StudioDeg90"), MegaLoc.T("StudioDeg180"), MegaLoc.T("StudioDeg270")], rotIdx, idx =>
        {
            scr.RotationDeg = rotAngles[Math.Clamp(idx, 0, rotAngles.Length - 1)];
            StormMegaUiState.Instance.NotifySkinOrOverlayChanged();
        }));

        // RetroArch shaders (.slangp / .glslp / .slang / .glsl + dot.glsl + custom packs)
        var shaderFiles = DiscoverRetroArchShaders();
        var shaderLabels = new List<string> { MegaLoc.T("StudioShaderOffBuiltin") };
        shaderLabels.AddRange(shaderFiles.Select(f =>
        {
            string fn = Path.GetFileName(f);
            return fn.Equals("dot.slangp", StringComparison.OrdinalIgnoreCase)
                ? "dot.glsl (Dot Matrix LCD)"
                : Path.GetFileNameWithoutExtension(f);
        }));
        int shaderIdx = 0;
        if (!string.IsNullOrWhiteSpace(prof.RetroArchShaderPath))
        {
            int found = shaderFiles.FindIndex(f => string.Equals(f, prof.RetroArchShaderPath, StringComparison.OrdinalIgnoreCase)
                || string.Equals(Path.GetFileName(f), Path.GetFileName(prof.RetroArchShaderPath), StringComparison.OrdinalIgnoreCase));
            if (found >= 0) shaderIdx = found + 1;
        }
        screenStack.Children.Add(CreateCombo(MegaLoc.T("StudioShaderLabel"), shaderLabels.ToArray(), shaderIdx, idx =>
        {
            prof.RetroArchShaderPath = idx == 0 ? string.Empty : shaderFiles[idx - 1];
            StormMegaUiState.Instance.NotifySkinOrOverlayChanged();
        }));

        var importShaderBtn = new AuroraVolumetricButton { Height = 32, Padding = new Thickness(14, 0), HorizontalAlignment = HorizontalAlignment.Left };
        importShaderBtn.Content = new TextBlock { Text = MegaLoc.T("StudioImportShaderBtn"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        importShaderBtn.Click += async (_, _) =>
        {
            var top = TopLevel.GetTopLevel(this);
            if (top?.StorageProvider == null) return;
            var picked = await top.StorageProvider.OpenFilePickerAsync(new FilePickerOpenOptions
            {
                AllowMultiple = false,
                Title = MegaLoc.T("StudioImportShaderBtn"),
                FileTypeFilter = [new FilePickerFileType("RetroArch Shader") { Patterns = ["*.glsl", "*.glslp", "*.slang", "*.slangp", "*.zip"] }]
            });
            if (picked.Count > 0)
            {
                string? localPath = picked[0].TryGetLocalPath();
                string? imported = localPath != null ? RetroArchSkslShaderEngine.ImportCustomShader(localPath) : null;
                if (imported != null)
                {
                    prof.RetroArchShaderPath = imported;
                    StormMegaUiState.Instance.NotifySkinOrOverlayChanged();
                    RefreshBody();
                }
            }
        };
        screenStack.Children.Add(importShaderBtn);

        var resetBtn = new AuroraVolumetricButton { Height = 32, Width = 240, HorizontalAlignment = HorizontalAlignment.Left };
        resetBtn.Content = new TextBlock { Text = MegaLoc.T("StudioResetGeoBtn"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        resetBtn.Click += (_, _) =>
        {
            prof.ScreenRect = new ScreenRectSettings();
            StormMegaUiState.Instance.NotifySkinOrOverlayChanged();
            RefreshBody();
        };
        screenStack.Children.Add(resetBtn);

        screenCard.Content = screenStack;
        _bodyStack.Children.Add(screenCard);
    }

    private static List<string> DiscoverRetroArchShaders() => RetroArchSkslShaderEngine.DiscoverAllShaders();

    private void UpdateOverlayPreview(StormPlatform plat, SystemOverlayProfile prof)
    {
        if (_overlayLivePreview != null)
        {
            _overlayLivePreview.Source = MegaOverlayRenderer.RenderPreviewBitmap(280, 165, plat, prof);
        }
    }

    private static Border CreateSkinTile(StormPlatform plat, ConsoleSkinPalette pal, bool isSelected, Action onSelect)
    {
        var accent = StormThemeBrushes.AccentPrimaryColor;
        var tile = new Border
        {
            Width = 176,
            Margin = new Thickness(0, 0, 10, 10),
            Padding = new Thickness(8),
            CornerRadius = new CornerRadius(12),
            Background = isSelected ? StormThemeBrushes.HoverSurface : StormThemeBrushes.RowSurface,
            BorderBrush = isSelected ? new SolidColorBrush(accent) : StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(isSelected ? 2 : 1),
            Cursor = new Cursor(StandardCursorType.Hand)
        };

        var stack = new StackPanel { Spacing = 6 };
        var imgBorder = new Border
        {
            Width = 158,
            Height = 108,
            CornerRadius = new CornerRadius(8),
            ClipToBounds = true,
            Child = new Image
            {
                Width = 158,
                Height = 108,
                Stretch = Stretch.UniformToFill,
                Source = MegaConsoleSkinRenderer.RenderPreviewBitmap(158, 108, plat, pal)
            }
        };
        stack.Children.Add(imgBorder);
        stack.Children.Add(new TextBlock
        {
            Text = pal.DisplayName == "None" ? MegaLoc.T("SkinNoneLabel") : pal.DisplayName,
            FontSize = 11.5,
            FontWeight = isSelected ? FontWeight.Bold : FontWeight.SemiBold,
            Foreground = StormThemeBrushes.PrimaryText,
            HorizontalAlignment = HorizontalAlignment.Center,
            TextTrimming = TextTrimming.CharacterEllipsis
        });

        tile.Child = stack;
        tile.PointerPressed += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            onSelect();
        };
        return tile;
    }

    private static Border CreateBezelTile(StormPlatform plat, SystemBezelTheme bTheme, string customPath, bool isSelected, Action onSelect)
    {
        var accent = StormThemeBrushes.AccentPrimaryColor;
        var tile = new Border
        {
            Width = 176,
            Margin = new Thickness(0, 0, 10, 10),
            Padding = new Thickness(8),
            CornerRadius = new CornerRadius(12),
            Background = isSelected ? StormThemeBrushes.HoverSurface : StormThemeBrushes.RowSurface,
            BorderBrush = isSelected ? new SolidColorBrush(accent) : StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(isSelected ? 2 : 1),
            Cursor = new Cursor(StandardCursorType.Hand)
        };
        var stack = new StackPanel { Spacing = 6 };
        stack.Children.Add(new Border
        {
            Width = 158,
            Height = 96,
            CornerRadius = new CornerRadius(8),
            ClipToBounds = true,
            Child = new Image
            {
                Width = 158,
                Height = 96,
                Stretch = Stretch.UniformToFill,
                Source = MegaBezelRenderer.RenderPreviewBitmap(158, 96, plat, bTheme, customPath)
            }
        });
        string bLabel = bTheme switch
        {
            SystemBezelTheme.None => MegaLoc.T("BezelStyleNone"),
            SystemBezelTheme.HardwareArt => MegaLoc.T("BezelStyleHardwareArt"),
            SystemBezelTheme.ClassicCartridge => MegaLoc.T("BezelStyleCartridge"),
            SystemBezelTheme.SuperBorder => MegaLoc.T("BezelStyleSuperBorder"),
            SystemBezelTheme.CyberArcade => MegaLoc.T("BezelStyleCyberArcade"),
            SystemBezelTheme.MuseumDark => MegaLoc.T("BezelStyleMuseumDark"),
            SystemBezelTheme.RetroMagazine => MegaLoc.T("BezelStyleRetroMagazine"),
            _ => MegaLoc.T("BezelStyleCustom"),
        };
        stack.Children.Add(new TextBlock
        {
            Text = bLabel,
            FontSize = 11.5,
            FontWeight = isSelected ? FontWeight.Bold : FontWeight.SemiBold,
            Foreground = StormThemeBrushes.PrimaryText,
            HorizontalAlignment = HorizontalAlignment.Center,
            TextTrimming = TextTrimming.CharacterEllipsis
        });
        tile.Child = stack;
        tile.PointerPressed += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            onSelect();
        };
        return tile;
    }

    private static Grid CreateCombo(string label, string[] options, int selectedIdx, Action<int> onChanged)
    {
        var g = new Grid { ColumnDefinitions = new ColumnDefinitions("*,220"), Margin = new Thickness(0, 2) };
        g.Children.Add(new TextBlock { Text = label, FontSize = 11.5, Foreground = StormThemeBrushes.BodyText, VerticalAlignment = VerticalAlignment.Center });
        var combo = new ComboBox { ItemsSource = options, SelectedIndex = Math.Clamp(selectedIdx, 0, Math.Max(0, options.Length - 1)), HorizontalAlignment = HorizontalAlignment.Stretch };
        combo.SelectionChanged += (_, _) =>
        {
            if (combo.SelectedIndex >= 0) onChanged(combo.SelectedIndex);
        };
        g.Children.Add(combo);
        Grid.SetColumn(combo, 1);
        return g;
    }

    private static Grid CreateSlider(string label, double min, double max, double val, string unit, Action<double> onChanged)
    {
        var g = new Grid { RowDefinitions = new RowDefinitions("Auto,Auto"), Margin = new Thickness(0, 2) };
        var lbl = new TextBlock { Text = $"{label} {val:0.00} {unit}".Trim(), FontSize = 11, Foreground = StormThemeBrushes.BodyText };
        g.Children.Add(lbl);
        var sld = new AuroraVolumetricSlider { Minimum = min, Maximum = max, Value = Math.Clamp(val, min, max), Height = 22 };
        sld.ValueChanged += (_, v) =>
        {
            lbl.Text = $"{label} {v:0.00} {unit}".Trim();
            onChanged(v);
        };
        g.Children.Add(sld);
        Grid.SetRow(sld, 1);
        return g;
    }
}

