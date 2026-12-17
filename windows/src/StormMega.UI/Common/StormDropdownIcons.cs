// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Controls;
using Avalonia.Controls.Templates;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Media.Imaging;
using Avalonia.Platform;
using StormMega.Core.Native;

namespace StormMega.UI.Common;

public sealed record DropdownOptionItem(string Label, string IconFile)
{
    public override string ToString() => Label;
}

public static class StormDropdownIcons
{
    private static readonly Dictionary<string, Bitmap?> Cache = new(StringComparer.OrdinalIgnoreCase);

    public static string IconFileForPlatform(StormPlatform platform) => platform switch
    {
        StormPlatform.Genesis => "ic_plat_genesis.png",
        StormPlatform.MegaDrive => "ic_plat_mega_drive.png",
        StormPlatform.Nomad => "ic_plat_nomad.png",
        StormPlatform.TeraDrive => "ic_plat_teradrive.png",
        StormPlatform.SegaCd => "ic_plat_sega_cd.png",
        StormPlatform.MegaCd => "ic_plat_mega_cd.png",
        StormPlatform.Sega32X => "ic_plat_sega_32x.png",
        StormPlatform.MasterSystem => "ic_plat_master_system.png",
        StormPlatform.MarkIII => "ic_plat_mark_iii.png",
        StormPlatform.GameGear => "ic_plat_game_gear.png",
        StormPlatform.Sg1000 => "ic_plat_sg1000.png",
        StormPlatform.Sg1000II => "ic_plat_sg1000_ii.png",
        StormPlatform.Sc3000 => "ic_plat_sc3000.png",
        StormPlatform.Pico => "ic_plat_pico.png",
        StormPlatform.Beena => "ic_plat_beena.png",
        StormPlatform.SystemE => "ic_plat_system_e.png",
        StormPlatform.SystemC => "ic_plat_system_c.png",
        StormPlatform.SystemC2 => "ic_plat_system_c2.png",
        StormPlatform.MegaTech => "ic_plat_mega_tech.png",
        StormPlatform.MegaPlay => "ic_plat_mega_play.png",
        _ => "ic_plat_all.png",
    };

    public static string IconFileForRegion(string? regionCode)
    {
        string norm = (regionCode ?? string.Empty).Trim().ToUpperInvariant();
        return norm switch
        {
            "" or "ALL" => "ic_reg_all.png",
            "US" or "USA" => "ic_reg_usa.png",
            "EU" or "EUR" or "EUROPE" => "ic_reg_eur.png",
            "JP" or "JPN" or "JAPAN" => "ic_reg_jpn.png",
            "WW" or "WORLD" => "ic_reg_ww.png",
            "BR" or "BRA" or "BRAZIL" => "ic_reg_bra.png",
            "KR" or "KOR" or "KOREA" => "ic_reg_kor.png",
            _ => "ic_reg_ww.png",
        };
    }

    public static string IconFileForSource(string? sourceKey)
    {
        string norm = (sourceKey ?? string.Empty).Trim().ToLowerInvariant();
        return norm switch
        {
            "" or "all" => "ic_src_all.png",
            "storm_team" or "storm team" => "ic_src_storm_team.png",
            "translations" => "ic_cat_translations.png",
            "installed" => "ic_src_installed.png",
            _ => "ic_src_other_team.png",
        };
    }

    public static Bitmap? Load(string iconFile)
    {
        if (string.IsNullOrWhiteSpace(iconFile)) return null;
        if (Cache.TryGetValue(iconFile, out var cached)) return cached;
        try
        {
            var uri = new Uri($"avares://StormMega.UI/Assets/Icons/Dropdowns/{iconFile}");
            if (AssetLoader.Exists(uri))
            {
                using var stream = AssetLoader.Open(uri);
                var bmp = new Bitmap(stream);
                Cache[iconFile] = bmp;
                return bmp;
            }
        }
        catch { }
        Cache[iconFile] = null;
        return null;
    }

    public static readonly IDataTemplate ItemTemplate = new FuncDataTemplate<DropdownOptionItem>((item, _) =>
    {
        var row = new StackPanel
        {
            Orientation = Orientation.Horizontal,
            Spacing = 8,
            VerticalAlignment = VerticalAlignment.Center
        };
        if (item != null)
        {
            var bmp = Load(item.IconFile);
            if (bmp != null)
            {
                row.Children.Add(new Image
                {
                    Source = bmp,
                    Width = 18,
                    Height = 18,
                    Stretch = Stretch.Uniform,
                    VerticalAlignment = VerticalAlignment.Center
                });
            }
            row.Children.Add(new TextBlock
            {
                Text = item.Label,
                VerticalAlignment = VerticalAlignment.Center,
                TextTrimming = TextTrimming.CharacterEllipsis
            });
        }
        return row;
    }, supportsRecycling: false);
}
