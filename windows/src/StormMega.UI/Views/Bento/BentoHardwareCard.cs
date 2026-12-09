// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Controls;
using Avalonia.Controls.Primitives;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Threading;
using Storm.AuroraFluid.Kit.Controls;
using Storm.AuroraFluid.Kit.Icons;
using StormMega.Core.Configuration;
using StormMega.Core.Localization;
using StormMega.Core.Native;
using StormMega.UI.Common;

namespace StormMega.UI.Views.Bento;

public class BentoHardwareCard : AuroraGlassCard
{
    private readonly TextBlock _gbSkinVal;
    private readonly TextBlock _gbcSkinVal;
    private readonly TextBlock _gbaSkinVal;
    private readonly TextBlock _coreVal;
    private readonly TextBlock _headerTitle;
    private readonly TextBlock _verLine;
    private readonly TextBlock _skinsBtnText;
    private readonly List<TextBlock> _statLabels = [];

    public BentoHardwareCard()
    {
        Height = 175;
        Margin = new Thickness(0, 0, 0, 8);
        SpotlightEnabled = true;

        var stack = new StackPanel { Margin = new Thickness(14), Spacing = 8 };

        var headerRow = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 8, VerticalAlignment = VerticalAlignment.Center };
        headerRow.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.ShaderPrism, Size = 18, VerticalAlignment = VerticalAlignment.Center });
        _headerTitle = new TextBlock
        {
            Text = GbcaLoc.T("BentoHardwareHeader"),
            FontSize = 10.5,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.Accent,
            VerticalAlignment = VerticalAlignment.Center
        };
        headerRow.Children.Add(_headerTitle);
        stack.Children.Add(headerRow);

        _verLine = new TextBlock
        {
            Text = NativeCoreBindings.IsAvailable
                ? $"STORM CORE {NativeCoreBindings.GetVersionString()}"
                : GbcaLoc.T("BentoCoreNotLoaded"),
            FontSize = 12.5,
            FontWeight = FontWeight.SemiBold,
            Foreground = StormThemeBrushes.PrimaryText,
            TextTrimming = TextTrimming.CharacterEllipsis
        };
        stack.Children.Add(_verLine);

        var grid = new UniformGrid { Columns = 2, Rows = 2 };
        grid.Children.Add(CreateStat(GbcaLoc.T("BentoCompilerPrefix"), out _coreVal, "#10B981"));
        grid.Children.Add(CreateStat("GEN:", out _gbSkinVal, "#DC2626"));
        grid.Children.Add(CreateStat("MD:", out _gbcSkinVal, "#2563EB"));
        grid.Children.Add(CreateStat("CD/32X:", out _gbaSkinVal, "#06B6D4"));
        stack.Children.Add(grid);

        var skinsBtn = new AuroraVolumetricButton { Height = 32, HorizontalAlignment = HorizontalAlignment.Stretch, Padding = new Thickness(8, 2) };
        var bStack = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 6, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        bStack.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.ThemePalette, Size = 14, VerticalAlignment = VerticalAlignment.Center });
        _skinsBtnText = new TextBlock { Text = GbcaLoc.T("BentoConfigureSkinsBtn"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center };
        bStack.Children.Add(_skinsBtnText);
        skinsBtn.Content = bStack;
        skinsBtn.Click += (_, _) => StormMegaUiState.Instance.SetNavSection(NavSectionKind.SkinsAndOverlays);
        stack.Children.Add(skinsBtn);

        Content = stack;

        void OnLanguageChanged(string _) => ApplyLocalization();
        AttachedToVisualTree += (_, _) =>
        {
            GbcaLoc.LanguageChanged -= OnLanguageChanged;
            GbcaLoc.LanguageChanged += OnLanguageChanged;
            ApplyLocalization();
        };
        DetachedFromVisualTree += (_, _) => GbcaLoc.LanguageChanged -= OnLanguageChanged;

        StormMegaUiState.Instance.SkinOrOverlayChanged += RefreshStats;
        StormMegaUiState.Instance.SettingsSaved += RefreshStats;
        StormThemeBrushes.BindTheme(this, () =>
        {
            _headerTitle.Foreground = StormThemeBrushes.Accent;
            _verLine.Foreground = StormThemeBrushes.PrimaryText;
            _skinsBtnText.Foreground = StormThemeBrushes.PrimaryText;
            foreach (var lbl in _statLabels) lbl.Foreground = StormThemeBrushes.SecondaryText;
            RefreshStats();
        });
        RefreshStats();
    }

    public void ApplyLocalization()
    {
        if (!Dispatcher.UIThread.CheckAccess())
        {
            Dispatcher.UIThread.Post(ApplyLocalization);
            return;
        }
        _headerTitle.Text = GbcaLoc.T("BentoHardwareHeader");
        _verLine.Text = NativeCoreBindings.IsAvailable
            ? $"STORM CORE {NativeCoreBindings.GetVersionString()}"
            : GbcaLoc.T("BentoCoreNotLoaded");
        if (_statLabels.Count > 0)
        {
            _statLabels[0].Text = GbcaLoc.T("BentoCompilerPrefix");
        }
        _skinsBtnText.Text = GbcaLoc.T("BentoConfigureSkinsBtn");
        RefreshStats();
    }

    private void RefreshStats()
    {
        var s = StormMegaUiState.Instance.Settings;
        _coreVal.Text = !s.EnableStormCompiler
            ? GbcaLoc.T("StormCompilerModeCompatibility")
            : Math.Clamp(s.StormCompilerMode, 0, 4) switch
            {
                4 => GbcaLoc.T("StormCompilerModeAuto"),
                0 => GbcaLoc.T("StormCompilerModeCompatibility"),
                1 => GbcaLoc.T("StormCompilerModeBalanced"),
                2 => GbcaLoc.T("StormCompilerModePerformance"),
                _ => GbcaLoc.T("StormCompilerModeUltra"),
            };
        _gbSkinVal.Text = StormMegaSkinCatalog.GetDisplayName(s.GetSkinKey(StormPlatform.Genesis));
        _gbcSkinVal.Text = StormMegaSkinCatalog.GetDisplayName(s.GetSkinKey(StormPlatform.MegaDrive));
        _gbaSkinVal.Text = StormMegaSkinCatalog.GetDisplayName(s.GetSkinKey(StormPlatform.SegaCd));
    }

    private static string FormatSkinShortName(string raw)
    {
        if (string.IsNullOrWhiteSpace(raw) || string.Equals(raw, "None", StringComparison.OrdinalIgnoreCase))
        {
            return GbcaLoc.T("SkinNoneLabel");
        }
        return raw switch
        {
            "DmgClassicGray" => "DMG-01 Classic",
            "PocketSilver" => "Pocket Silver",
            "PocketRed" => "Pocket Red",
            "LightGold" => "Light Gold",
            "AtomicPurple" => "Atomic Purple",
            "Teal" => "GBC Teal",
            "Berry" => "GBC Berry",
            "Kiwi" => "GBC Kiwi",
            "Dandelion" => "GBC Dandelion",
            "GbaIndigo" => "AGB-001 Indigo",
            "GbaGlacier" => "AGB Glacier",
            "GbaSpOnyx" => "SP Onyx",
            "GbaSpCobalt" => "SP Cobalt",
            "GbaSpFamicom" => "SP Famicom",
            "GameBoyMicro" => "Micro Famicom",
            "WooperBlue" => "Wooper Blue",
            "ChikoritaGreen" => "Chikorita Green",
            "SmoochumPurple" => "Smoochum Purple",
            "SmoochumPink" => "Smoochum Pink",
            "PichuGold" => "Pichu Gold",
            "TogepiPearl" => "Togepi Pearl",
            "ClearIndigo" => "Clear Indigo",
            "MidnightCarbon" => "Midnight Carbon",
            "StormAurora" => "STORM Aurora",
            "StormCyberNeon" => "STORM Cyber Neon",
            "StormObsidianGold" => "STORM Obsidian",
            _ => raw
        };
    }

    private Grid CreateStat(string label, out TextBlock valBlock, string hexColor)
    {
        var row = new Grid
        {
            ColumnDefinitions = new ColumnDefinitions("Auto,*"),
            ColumnSpacing = 4,
            Margin = new Thickness(0, 2, 6, 2)
        };
        var lbl = new TextBlock { Text = label, FontSize = 10.5, Foreground = StormThemeBrushes.SecondaryText, VerticalAlignment = VerticalAlignment.Center };
        _statLabels.Add(lbl);
        row.Children.Add(lbl);

        valBlock = new TextBlock
        {
            Text = "-",
            FontSize = 10.5,
            FontWeight = FontWeight.SemiBold,
            Foreground = new SolidColorBrush(Color.Parse(hexColor)),
            TextTrimming = TextTrimming.CharacterEllipsis,
            VerticalAlignment = VerticalAlignment.Center
        };
        row.Children.Add(valBlock);
        Grid.SetColumn(valBlock, 1);
        return row;
    }
}
