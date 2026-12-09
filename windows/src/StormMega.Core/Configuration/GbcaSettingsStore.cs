// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Text.Json;
using System.Text.Json.Serialization;
using System.Text.RegularExpressions;
using StormMega.Core.Native;
using StormMega.Core.Paths;

namespace StormMega.Core.Configuration;

public sealed record StormMegaSkinDef(string Key, StormPlatform Platform, string DisplayName);

public static class StormMegaSkinCatalog
{
    public static readonly IReadOnlyList<StormPlatform> AllPlatforms =
    [
        StormPlatform.Genesis,
        StormPlatform.MegaDrive,
        StormPlatform.SegaCd,
        StormPlatform.Sega32X,
        StormPlatform.MasterSystem,
        StormPlatform.MarkIII,
        StormPlatform.GameGear,
        StormPlatform.Sg1000,
        StormPlatform.Sc3000,
        StormPlatform.Pico,
        StormPlatform.Nomad,
        StormPlatform.SegaArcade,
    ];

    public static readonly IReadOnlyList<StormMegaSkinDef> AllSkins =
    [
        // 1. Sega Genesis (10)
        new("gen_model1_hd", StormPlatform.Genesis, "Genesis Model 1 HD Graphics"),
        new("gen_model1_va6", StormPlatform.Genesis, "Genesis Model 1 Classic"),
        new("gen_model2_mk1631", StormPlatform.Genesis, "Genesis Model 2"),
        new("gen_model3", StormPlatform.Genesis, "Genesis 3 Compact"),
        new("gen_xeye", StormPlatform.Genesis, "JVC X'Eye Studio"),
        new("gen_majesco", StormPlatform.Genesis, "Genesis Majesco Matte"),
        new("gen_clear_smoke", StormPlatform.Genesis, "Genesis Smoke Translucent"),
        new("gen_storm_aurora", StormPlatform.Genesis, "STORM Genesis Aurora"),
        new("gen_storm_obsidian", StormPlatform.Genesis, "STORM Genesis Obsidian Gold"),
        new("gen_storm_cobalt", StormPlatform.Genesis, "STORM Genesis Cobalt Neon"),

        // 2. Sega Mega Drive (10)
        new("md_jp_model1", StormPlatform.MegaDrive, "Mega Drive Model 1 JP"),
        new("md_eu_pal", StormPlatform.MegaDrive, "Mega Drive Model 1 PAL"),
        new("md_model2_jp", StormPlatform.MegaDrive, "Mega Drive 2 JP"),
        new("md_model2_eu", StormPlatform.MegaDrive, "Mega Drive 2 EU"),
        new("md_asian_silver", StormPlatform.MegaDrive, "Mega Drive Asian Ring"),
        new("md_sonic_blue", StormPlatform.MegaDrive, "Mega Drive Sonic Cobalt"),
        new("md_clear_ice", StormPlatform.MegaDrive, "Mega Drive Clear Ice"),
        new("md_storm_aurora", StormPlatform.MegaDrive, "STORM Mega Drive Aurora"),
        new("md_storm_cyber", StormPlatform.MegaDrive, "STORM Mega Drive Cyber"),
        new("md_storm_crimson", StormPlatform.MegaDrive, "STORM Mega Drive Crimson"),

        // 3. Sega CD / Mega-CD (10)
        new("scd_model1", StormPlatform.SegaCd, "Sega CD Model 1 Front-Loader"),
        new("scd_model2", StormPlatform.SegaCd, "Sega CD Model 2 Sidecar"),
        new("mcd_model1_jp", StormPlatform.SegaCd, "Mega-CD Model 1 JP"),
        new("mcd_model2_pal", StormPlatform.SegaCd, "Mega-CD 2 PAL"),
        new("scd_cdx", StormPlatform.SegaCd, "Sega CDX / Multi-Mega"),
        new("scd_wondermega_m1", StormPlatform.SegaCd, "WonderMega RG-M1"),
        new("scd_wondermega_m2", StormPlatform.SegaCd, "WonderMega RG-M2"),
        new("scd_laseractive", StormPlatform.SegaCd, "LaserActive PAC-S1"),
        new("scd_storm_aurora", StormPlatform.SegaCd, "STORM Sega CD Aurora"),
        new("scd_storm_titanium", StormPlatform.SegaCd, "STORM Sega CD Titanium"),

        // 4. Sega 32X (10)
        new("s32x_mushroom", StormPlatform.Sega32X, "Sega 32X Super 32X"),
        new("s32x_neptune", StormPlatform.Sega32X, "Sega Neptune Prototype"),
        new("s32x_gen1_tower", StormPlatform.Sega32X, "Tower of Power M1+CD+32X"),
        new("s32x_gen2_tower", StormPlatform.Sega32X, "Tower of Power M2+32X"),
        new("s32x_super_jp", StormPlatform.Sega32X, "Super 32X Japan"),
        new("s32x_arcade_red", StormPlatform.Sega32X, "Sega 32X Arcade Red"),
        new("s32x_smoke_clear", StormPlatform.Sega32X, "Sega 32X Clear Smoke"),
        new("s32x_storm_aurora", StormPlatform.Sega32X, "STORM 32X Aurora"),
        new("s32x_storm_plasma", StormPlatform.Sega32X, "STORM 32X Plasma"),
        new("s32x_storm_gold", StormPlatform.Sega32X, "STORM 32X Obsidian Gold"),

        // 5. Sega Master System (10)
        new("sms_model1", StormPlatform.MasterSystem, "Master System Model 1 Grid"),
        new("sms_model2_grey", StormPlatform.MasterSystem, "Master System II Grey"),
        new("sms_model2_white", StormPlatform.MasterSystem, "Master System II TecToy White"),
        new("sms_brasil_blue", StormPlatform.MasterSystem, "Master System Super Compact"),
        new("sms_girl_pink", StormPlatform.MasterSystem, "Master System Girl Edition"),
        new("sms_power_base", StormPlatform.MasterSystem, "Power Base Converter"),
        new("sms_clear_graphite", StormPlatform.MasterSystem, "Master System Clear Graphite"),
        new("sms_storm_aurora", StormPlatform.MasterSystem, "STORM Master System Aurora"),
        new("sms_storm_red", StormPlatform.MasterSystem, "STORM Master System Redline"),
        new("sms_storm_neon", StormPlatform.MasterSystem, "STORM Master System Neon"),

        // 6. Sega Mark III (10)
        new("mk3_white", StormPlatform.MarkIII, "Sega Mark III Ivory White"),
        new("mk3_fm_unit", StormPlatform.MarkIII, "Mark III + FM Sound Unit"),
        new("mk3_telecon", StormPlatform.MarkIII, "Mark III Telecon Pack"),
        new("mk3_charcoal", StormPlatform.MarkIII, "Mark III Charcoal Matte"),
        new("mk3_gold_trim", StormPlatform.MarkIII, "Mark III Gold Crest"),
        new("mk3_cyber_blue", StormPlatform.MarkIII, "Mark III Electric Blue"),
        new("mk3_clear_amber", StormPlatform.MarkIII, "Mark III Clear Amber"),
        new("mk3_storm_aurora", StormPlatform.MarkIII, "STORM Mark III Aurora"),
        new("mk3_storm_carbon", StormPlatform.MarkIII, "STORM Mark III Carbon"),
        new("mk3_storm_crimson", StormPlatform.MarkIII, "STORM Mark III Crimson"),

        // 7. Sega Game Gear (10)
        new("gg_black", StormPlatform.GameGear, "Game Gear Classic Black"),
        new("gg_blue", StormPlatform.GameGear, "Game Gear Sports Blue"),
        new("gg_red", StormPlatform.GameGear, "Game Gear Crimson Red"),
        new("gg_yellow", StormPlatform.GameGear, "Game Gear Canary Yellow"),
        new("gg_white", StormPlatform.GameGear, "Game Gear Pearl White"),
        new("gg_smoke", StormPlatform.GameGear, "Game Gear Smoke Translucent"),
        new("gg_kids", StormPlatform.GameGear, "Kids Gear Pink & Cyan"),
        new("gg_rayearth", StormPlatform.GameGear, "Magic Knight Red Chrome"),
        new("gg_storm_aurora", StormPlatform.GameGear, "STORM Game Gear Aurora"),
        new("gg_storm_obsidian", StormPlatform.GameGear, "STORM Game Gear Obsidian"),

        // 8. Sega SG-1000 / II (10)
        new("sg1000_i", StormPlatform.Sg1000, "SG-1000 Model I Cream & Maroon"),
        new("sg1000_ii", StormPlatform.Sg1000, "SG-1000 II Black & Red"),
        new("sg1000_ii_white", StormPlatform.Sg1000, "SG-1000 II Pearl Ivory"),
        new("sg1000_multivision", StormPlatform.Sg1000, "Othello Multivision FG-1000"),
        new("sg1000_fg2000", StormPlatform.Sg1000, "Othello Multivision FG-2000"),
        new("sg1000_card", StormPlatform.Sg1000, "SG-1000 Card Catcher Steel"),
        new("sg1000_clear", StormPlatform.Sg1000, "SG-1000 Clear Onyx"),
        new("sg1000_storm_aurora", StormPlatform.Sg1000, "STORM SG-1000 Aurora"),
        new("sg1000_storm_gold", StormPlatform.Sg1000, "STORM SG-1000 Gold"),
        new("sg1000_storm_blue", StormPlatform.Sg1000, "STORM SG-1000 Cobalt"),

        // 9. Sega SC-3000 (10)
        new("sc3000_black", StormPlatform.Sc3000, "SC-3000 Classic Black"),
        new("sc3000_red", StormPlatform.Sc3000, "SC-3000 Cardinal Red"),
        new("sc3000_white", StormPlatform.Sc3000, "SC-3000 Cream White"),
        new("sc3000h_blk", StormPlatform.Sc3000, "SC-3000H Mechanical Dark"),
        new("sc3000h_slv", StormPlatform.Sc3000, "SC-3000H Silver Studio"),
        new("sc3000_sf7000", StormPlatform.Sc3000, "SF-7000 Super Control"),
        new("sc3000_clear", StormPlatform.Sc3000, "SC-3000 Clear Carbon"),
        new("sc3000_storm_aurora", StormPlatform.Sc3000, "STORM SC-3000 Aurora"),
        new("sc3000_storm_matrix", StormPlatform.Sc3000, "STORM SC-3000 Matrix"),
        new("sc3000_storm_gold", StormPlatform.Sc3000, "STORM SC-3000 Amber Gold"),

        // 10. Sega Pico / Beena (10)
        new("pico_classic", StormPlatform.Pico, "Sega Pico Blue & Yellow"),
        new("pico_pink", StormPlatform.Pico, "Sega Pico Pastel Pink"),
        new("pico_red_jp", StormPlatform.Pico, "Kids Computer Pico Red"),
        new("pico_teal", StormPlatform.Pico, "Sega Pico Sonic Teal"),
        new("pico_beena_white", StormPlatform.Pico, "Advanced Pico Beena White"),
        new("pico_beena_blue", StormPlatform.Pico, "Advanced Pico Beena Sky Blue"),
        new("pico_amber", StormPlatform.Pico, "Pico Sunny Orange"),
        new("pico_storm_aurora", StormPlatform.Pico, "STORM Pico Aurora"),
        new("pico_storm_candy", StormPlatform.Pico, "STORM Pico Bubblegum"),
        new("pico_storm_cyber", StormPlatform.Pico, "STORM Pico Cyber Mint"),

        // 11. Sega Nomad / TeraDrive (10)
        new("nomad_black", StormPlatform.Nomad, "Sega Nomad Classic Black"),
        new("nomad_smoke", StormPlatform.Nomad, "Sega Nomad Translucent Smoke"),
        new("nomad_blue", StormPlatform.Nomad, "Sega Nomad Genesis Blue"),
        new("nomad_teradrive_blk", StormPlatform.Nomad, "Sega TeraDrive Charcoal"),
        new("nomad_teradrive_wht", StormPlatform.Nomad, "Sega TeraDrive Ivory"),
        new("nomad_megajet", StormPlatform.Nomad, "Sega Mega Jet"),
        new("nomad_clear_purple", StormPlatform.Nomad, "Sega Nomad Clear Violet"),
        new("nomad_storm_aurora", StormPlatform.Nomad, "STORM Nomad Aurora"),
        new("nomad_storm_gold", StormPlatform.Nomad, "STORM Nomad Obsidian Gold"),
        new("nomad_storm_neon", StormPlatform.Nomad, "STORM Nomad Neon Pulse"),

        // 12. Sega Arcade (10)
        new("arc_megatech", StormPlatform.SegaArcade, "Mega-Tech Arcade Cabinet"),
        new("arc_megaplay", StormPlatform.SegaArcade, "Mega Play Arcade"),
        new("arc_system_c2", StormPlatform.SegaArcade, "Sega System C / C2"),
        new("arc_system_e", StormPlatform.SegaArcade, "Sega System E Candy"),
        new("arc_astro_city", StormPlatform.SegaArcade, "Astro City White & Green"),
        new("arc_new_astro", StormPlatform.SegaArcade, "New Astro City Pink"),
        new("arc_blast_city", StormPlatform.SegaArcade, "Blast City Cobalt"),
        new("arc_storm_aurora", StormPlatform.SegaArcade, "STORM Arcade Aurora"),
        new("arc_storm_amber", StormPlatform.SegaArcade, "STORM Arcade Amber CRT"),
        new("arc_storm_crimson", StormPlatform.SegaArcade, "STORM Arcade Crimson"),
    ];

    public static IReadOnlyList<StormMegaSkinDef> ForPlatform(StormPlatform platform) =>
        AllSkins.Where(s => s.Platform == platform).ToList();

    public static string DefaultKeyFor(StormPlatform platform) => platform switch
    {
        StormPlatform.Genesis => "gen_model1_hd",
        StormPlatform.MegaDrive => "md_jp_model1",
        StormPlatform.SegaCd => "scd_model1",
        StormPlatform.Sega32X => "s32x_mushroom",
        StormPlatform.MasterSystem => "sms_model1",
        StormPlatform.MarkIII => "mk3_white",
        StormPlatform.GameGear => "gg_black",
        StormPlatform.Sg1000 => "sg1000_ii",
        StormPlatform.Sc3000 => "sc3000_black",
        StormPlatform.Pico => "pico_classic",
        StormPlatform.Nomad => "nomad_black",
        StormPlatform.SegaArcade => "arc_megatech",
        _ => "md_jp_model1",
    };

    public static StormMegaSkinDef? FindByKey(string? key)
    {
        if (string.IsNullOrWhiteSpace(key) || string.Equals(key, "none", StringComparison.OrdinalIgnoreCase))
            return null;
        return AllSkins.FirstOrDefault(s => string.Equals(s.Key, key, StringComparison.OrdinalIgnoreCase));
    }

    public static string GetDisplayName(string? key) =>
        FindByKey(key)?.DisplayName ?? "Off (No 3D Shell)";

    public static string PlatformTitle(StormPlatform platform) => platform switch
    {
        StormPlatform.Genesis => "Sega Genesis",
        StormPlatform.MegaDrive => "Sega Mega Drive",
        StormPlatform.SegaCd => "Sega CD / Mega-CD",
        StormPlatform.Sega32X => "Sega 32X",
        StormPlatform.MasterSystem => "Sega Master System",
        StormPlatform.MarkIII => "Sega Mark III",
        StormPlatform.GameGear => "Sega Game Gear",
        StormPlatform.Sg1000 => "Sega SG-1000 / II",
        StormPlatform.Sc3000 => "Sega SC-3000",
        StormPlatform.Pico => "Sega Pico / Beena",
        StormPlatform.Nomad => "Sega Nomad / TeraDrive",
        StormPlatform.SegaArcade => "Sega Arcade",
        _ => "Sega Mega Drive",
    };
}

public enum OverlayBezelStyle
{
    None = 0,
    MinimalFrame = 1,
    ClassicBezel = 2,
    GlassDeck = 3,
    RetroPlastic = 4,
    StormNeonDeck = 5,
    CyberGrid = 6,
    PocketMono = 7,
}

public enum SystemBezelTheme
{
    None = 0,
    HardwareArt = 1,
    ClassicCartridge = 2,
    SuperBorder = 3,
    CyberArcade = 4,
    MuseumDark = 5,
    RetroMagazine = 6,
    CustomPng = 7,
}

public enum OverlayButtonStyle
{
    StormNeon = 0,
    GenesisBlackRed = 1,
    MegaDriveBlue = 2,
    SegaCdTitanium = 3,
    Sega32xAmber = 4,
    MasterCrimson = 5,
    MarkIIIWhite = 6,
    GameGearCobalt = 7,
    Sg1000Steel = 8,
    Sc3000Matrix = 9,
    PicoBubblegum = 10,
    NomadGold = 11,
    ArcadeCandy = 12,
    MatteDark = 13,
    CrystalGlass = 14,
    Cyberpunk = 15,
}

public enum GbcaScaleMode
{
    AspectFit = 0,
    IntegerPixelPerfect = 1,
    StretchFill = 2,
}

public sealed class ScreenRectSettings
{
    public bool UseCustom { get; set; } = false;
    public int ScreenPreset { get; set; } = 0;
    public bool HideSkinInFullscreen { get; set; } = true;
    public float CenterX { get; set; } = 0.50f;
    public float CenterY { get; set; } = 0.46f;
    public float WidthFraction { get; set; } = 0.84f;
    public float HeightFraction { get; set; } = 0.80f;
    public int RotationDeg { get; set; } = 0;
}

public sealed class SystemOverlayProfile
{
    public OverlayBezelStyle OverlayLayout { get; set; } = OverlayBezelStyle.GlassDeck;
    public OverlayButtonStyle ButtonStyle { get; set; } = OverlayButtonStyle.StormNeon;
    public StormVideoFilter LcdFilter { get; set; } = StormVideoFilter.CrtScanlines;
    public string RetroArchShaderPath { get; set; } = string.Empty;
    public float Opacity { get; set; } = 0.88f;
    public float Scale { get; set; } = 1.0f;
    public bool ShowControlsDeck { get; set; } = true;
    public bool ShowSixButtons { get; set; } = true;
    public bool ShowLR { get; set; } = false;
    public bool SeparateABButtons { get; set; } = false;
    public int AbSpacingPercent { get; set; } = 128;
    public bool ShowTurboButtons { get; set; } = false;
    public bool ShowTranslateButton { get; set; } = false;
    public SystemBezelTheme BezelTheme { get; set; } = SystemBezelTheme.None;
    public string CustomBezelPath { get; set; } = string.Empty;
    public int BezelDimmingPercent { get; set; } = 100;
    public ScreenRectSettings ScreenRect { get; set; } = new();
}

public sealed class GbcaAppSettings
{
    public string Theme { get; set; } = "STORM MIDNIGHT";
    public string AccentName { get; set; } = "DefaultThemeAccent";
    public string TypographyName { get; set; } = "Inter";
    public string Language { get; set; } = "ru";
    public double UiScaleFactor { get; set; } = 0.0;
    public double WindowWidth { get; set; } = 1320;
    public double WindowHeight { get; set; } = 840;
    public bool WindowMaximized { get; set; } = false;
    public bool UiTactileAudioEnabled { get; set; } = true;
    public bool MinimizeToTrayOnClose { get; set; } = true;
    public bool AutoCheckUpdates { get; set; } = true;
    public string DefaultUpdateSource { get; set; } = "ask";
    [JsonIgnore]
    public int DefaultUpdateSourceSetting
    {
        get => string.Equals(DefaultUpdateSource, "github", StringComparison.OrdinalIgnoreCase)
            ? 2
            : (string.Equals(DefaultUpdateSource, "ask", StringComparison.OrdinalIgnoreCase) ? 0 : 1);
        set => DefaultUpdateSource = value switch
        {
            0 => "ask",
            2 => "github",
            _ => "storm",
        };
    }
    public bool AutoCheckGameUpdates { get; set; } = true;
    public string SkippedUpdateVersion { get; set; } = string.Empty;
    public bool Show3DBootSplash { get; set; } = false;
    public bool AutoFetchCovers { get; set; } = false;

    public bool ShowLibretroCovers { get; set; } = false;
    public bool ShowRaCovers { get; set; } = false;
    public bool ShowPlatformBadge { get; set; } = true;
    public bool ShowRegionBadge { get; set; } = true;
    public bool ShowHardwareBadges { get; set; } = true;
    public bool ShowRaBadge { get; set; } = true;
    public int UiBadgeDefaultsVersion { get; set; } = 0;

    public StormOptimizationProfile OptimizationProfile { get; set; } = StormOptimizationProfile.Balanced;

    public string MultiplayerRoomName { get; set; } = "STORM MEGA Room";
    public int MultiplayerPort { get; set; } = 54320;
    public string MultiplayerLastHostIp { get; set; } = "192.168.1.2";

    public bool EnableStormCompiler { get; set; } = true;
    public int StormCompilerMode { get; set; } = 4;
    public StormCoreBackend PreferredCore { get; set; } = StormCoreBackend.Auto;
    public StormRegionOverride RegionOverride { get; set; } = StormRegionOverride.Auto;
    public bool SixButtonPad { get; set; } = true;
    public int Ym2413FmMode { get; set; } = 2; // 0=Off, 1=On, 2=Auto
    public bool RemoveSpriteLimit { get; set; } = false;
    public bool SkipBiosIntro { get; set; } = true;
    public int RunAheadFrames { get; set; } = 0;
    public bool RewindEnabled { get; set; } = true;
    public int RewindBufferMb { get; set; } = 16;
    public int RewindInterval { get; set; } = 1;
    public float FastForwardMultiplier { get; set; } = 3.0f;
    public bool ShowTouchControls { get; set; } = true;
    public bool HideTouchOnGamepad { get; set; } = true;
    public bool ShowTranslateButton { get; set; } = false;
    public string FastForwardMode { get; set; } = "toggle";
    public bool ScreenViewLocked { get; set; } = false;

    public string BiosDir { get; set; } = string.Empty;
    public string BiosScdUsPath { get; set; } = string.Empty;
    public string BiosScdEuPath { get; set; } = string.Empty;
    public string BiosScdJpPath { get; set; } = string.Empty;
    public string BiosSmsPath { get; set; } = string.Empty;
    public string BiosGgPath { get; set; } = string.Empty;

    public int GraphicsBackend { get; set; } = 1;
    public StormColorCorrectionMode ColorCorrectionMode { get; set; } = StormColorCorrectionMode.Disabled;
    public int LcdGhosting { get; set; } = 0;
    public StormVideoFilter VideoFilter { get; set; } = StormVideoFilter.CrtScanlines;
    public int FsrSharpness { get; set; } = 65;
    public int FsrQualityMode { get; set; } = 0;
    public bool FrameGeneration { get; set; } = false;
    public int Depth3dMode { get; set; } = 0;
    public int Depth3dStrength { get; set; } = 50;
    public GbcaScaleMode ScaleMode { get; set; } = GbcaScaleMode.AspectFit;
    public int ResolutionScale { get; set; } = 1;
    public StormUpscaleMode UpscaleMode { get; set; } = StormUpscaleMode.None;
    public int CpuOverclockPct { get; set; } = 100;
    public int FrameSkip { get; set; } = 0;
    public bool ShowFpsOverlay { get; set; } = false;

    public StormAudioHighpassMode AudioHighpassMode { get; set; } = StormAudioHighpassMode.RemoveDc;
    public StormAudioInterpMode AudioInterpMode { get; set; } = StormAudioInterpMode.Hermite;
    public float MasterVolume { get; set; } = 1.0f;
    public float[] ChannelVolumes { get; set; } = [1.0f, 1.0f, 1.0f, 1.0f, 1.0f, 1.0f];
    public bool DynamicRateControl { get; set; } = true;
    public float DrcMaxSkew { get; set; } = 0.005f;
    public bool AudioMuted { get; set; } = false;
    public bool MuteAudioOnFastForward { get; set; } = false;

    // Independent Per-System 3D Console Skins across all 12 platforms (OFF by default)
    public bool ConsoleSkinEnabled { get; set; } = false;
    public bool SkinNightDimming { get; set; } = false;
    public Dictionary<string, string> PlatformSkins { get; set; } = new();
    public Dictionary<string, SystemOverlayProfile> PlatformOverlays { get; set; } = new();

    public bool RumbleToXInput { get; set; } = true;
    public int TurboRateHz { get; set; } = 15;
    public bool XInputXYAsTurbo { get; set; } = false;
    public string RightStickLeftAction { get; set; } = "Rewind";
    public string RightStickRightAction { get; set; } = "FastForward";
    public string RightStickUpAction { get; set; } = "None";
    public string RightStickDownAction { get; set; } = "None";

    public Dictionary<string, string> KeyBindings { get; set; } = new()
    {
        ["Up"] = "Up",
        ["Down"] = "Down",
        ["Left"] = "Left",
        ["Right"] = "Right",
        ["A"] = "Z",
        ["B"] = "X",
        ["C"] = "C",
        ["X"] = "A",
        ["Y"] = "S",
        ["Z"] = "D",
        ["Start"] = "Return",
        ["Mode"] = "Back",
        ["Pause"] = "P",
        ["Coin"] = "RightShift",
        ["TurboA"] = "V",
        ["TurboB"] = "B",
        ["TurboC"] = "N",
        ["FastForward"] = "Space",
        ["HoldFastForward"] = "Tab",
        ["OpenMenu"] = "F1",
        ["ToggleTouchControls"] = "F2",
        ["LockScreenView"] = "F3",
        ["Rewind"] = "R",
        ["QuickSave"] = "F5",
        ["QuickLoad"] = "F8",
    };

    public string RetroAchievementsUsername { get; set; } = string.Empty;
    public string RetroAchievementsToken { get; set; } = string.Empty;
    public bool RetroAchievementsHardcoreMode { get; set; } = false;
    public bool RetroAchievementsEnabled { get; set; } = true;
    public bool RetroAchievementsRichPresence { get; set; } = true;
    public bool RetroAchievementsEncoreMode { get; set; } = false;
    public bool RetroAchievementsUnofficial { get; set; } = false;
    public bool RetroAchievementsNotifications { get; set; } = true;
    public bool RetroAchievementsLeaderboards { get; set; } = true;
    public bool RetroAchievementsShowLeaderboardPopups { get; set; } = true;
    public bool RetroAchievementsProgressIndicators { get; set; } = true;
    public bool RetroAchievementsChallengeIndicators { get; set; } = true;
    public int RetroAchievementsPoints { get; set; } = 0;
    public int RetroAchievementsSoftcorePoints { get; set; } = 0;
    public int RetroAchievementsRank { get; set; } = 0;

    public List<string> RomDirectories { get; set; } = [];
    public List<string> FavoriteRoms { get; set; } = [];
    public List<string> RecentRoms { get; set; } = [];

    public string GetSkinKey(StormPlatform platform)
    {
        PlatformSkins ??= new();
        if (PlatformSkins.TryGetValue(platform.ToString(), out string? val) && !string.IsNullOrWhiteSpace(val))
            return val;
        return StormMegaSkinCatalog.DefaultKeyFor(platform);
    }

    public void SetSkinKey(StormPlatform platform, string? key)
    {
        PlatformSkins ??= new();
        PlatformSkins[platform.ToString()] = string.IsNullOrWhiteSpace(key) ? "none" : key;
    }

    public SystemOverlayProfile GetOverlayProfileForPlatform(StormPlatform platform)
    {
        PlatformOverlays ??= new();
        string pKey = platform == StormPlatform.None ? StormPlatform.MegaDrive.ToString() : platform.ToString();
        if (!PlatformOverlays.TryGetValue(pKey, out var prof) || prof == null)
        {
            prof = new SystemOverlayProfile
            {
                ShowTranslateButton = false,
                ShowSixButtons = platform is StormPlatform.Genesis or StormPlatform.MegaDrive or StormPlatform.SegaCd or StormPlatform.Sega32X or StormPlatform.Nomad or StormPlatform.SegaArcade,
                LcdFilter = platform is StormPlatform.GameGear or StormPlatform.Nomad ? StormVideoFilter.LcdGrid : StormVideoFilter.CrtScanlines,
            };
            PlatformOverlays[pKey] = prof;
        }
        prof.ScreenRect ??= new ScreenRectSettings();
        return prof;
    }
}

public sealed class GbcaRomRecord
{
    public string FilePath { get; set; } = string.Empty;
    public string FileName { get; set; } = string.Empty;
    public StormPlatform Platform { get; set; } = StormPlatform.MegaDrive;
    public string Title { get; set; } = string.Empty;
    public string GameCode { get; set; } = string.Empty;
    public string Maker { get; set; } = string.Empty;
    public string Region { get; set; } = "WW";
    public uint Crc32 { get; set; }
    public string Md5 { get; set; } = string.Empty;
    public uint RomSize { get; set; }
    public StormHwFlags HardwareFlags { get; set; } = StormHwFlags.None;
    public string ActiveCoreHint { get; set; } = string.Empty;
    public string RaHash { get; set; } = string.Empty;
    public int RaGameId { get; set; }
    public string? CoverLocalPath { get; set; }
    public bool IsFavorite { get; set; }
    public int PlayCount { get; set; }
    public long PlayTimeSeconds { get; set; }
    public DateTime? LastPlayedUtc { get; set; }

    [JsonIgnore]
    public string Crc32Hex => $"{Crc32:X8}";

    [JsonIgnore]
    public string PlatformShortName => ShortCodeFor(Platform);

    public static string ShortCodeFor(StormPlatform platform) => platform switch
    {
        StormPlatform.Genesis => "GEN",
        StormPlatform.MegaDrive => "MD",
        StormPlatform.SegaCd => "SCD",
        StormPlatform.Sega32X => "32X",
        StormPlatform.MasterSystem => "SMS",
        StormPlatform.MarkIII => "MK3",
        StormPlatform.GameGear => "GG",
        StormPlatform.Sg1000 => "SG",
        StormPlatform.Sc3000 => "SC",
        StormPlatform.Pico => "PICO",
        StormPlatform.Nomad => "NMD",
        StormPlatform.SegaArcade => "ARC",
        _ => "MD",
    };

    [JsonIgnore]
    public string RegionBadgeCode => (Region ?? string.Empty).Trim().ToUpperInvariant() switch
    {
        "USA" or "US" or "U" => "USA",
        "EUROPE" or "EUR" or "EU" or "E" => "EUR",
        "JAPAN" or "JPN" or "JP" or "J" => "JPN",
        "RUSSIA" or "RUS" or "RU" or "R" => "RUS",
        "KOREA" or "KOR" or "KR" => "KOR",
        "CHINA" or "CHN" or "CN" => "CHN",
        "GERMANY" or "GER" or "DE" => "GER",
        "FRANCE" or "FRA" or "FR" => "FRA",
        "ITALY" or "ITA" or "IT" => "ITA",
        "SPAIN" or "SPA" or "ES" => "SPA",
        "AUSTRALIA" or "AUS" or "AU" => "AUS",
        "TAIWAN" or "TWN" or "TW" => "TWN",
        _ => "WW",
    };

    private static readonly Regex s_yearTagRegex = new(@"\s*[\(\[]\s*(?:19|20)\d{2}\b.*", RegexOptions.Compiled);
    private static readonly Regex s_metaTagRegex = new(@"\s*[\(\[].*", RegexOptions.Compiled);

    public string GetDisplayTitle()
    {
        string fileTitle = Path.GetFileNameWithoutExtension(FileName);
        if (!string.IsNullOrWhiteSpace(fileTitle)) return fileTitle;
        return !string.IsNullOrWhiteSpace(Title) ? Title : GameCode;
    }

    public string GetCleanTitleBeforeYear()
    {
        string raw = GetDisplayTitle();
        if (string.IsNullOrWhiteSpace(raw)) return raw;

        string cleaned = s_yearTagRegex.IsMatch(raw)
            ? s_yearTagRegex.Replace(raw, string.Empty)
            : s_metaTagRegex.Replace(raw, string.Empty);

        cleaned = cleaned.Trim().TrimEnd('-', '_').Trim();
        return string.IsNullOrWhiteSpace(cleaned) ? raw : cleaned;
    }
}

public sealed class GbcaCheatEntry
{
    public string Name { get; set; } = string.Empty;
    public string Code { get; set; } = string.Empty;
    public bool Enabled { get; set; } = true;
}

public sealed class RetroAchievementsQueueItem
{
    public string ItemType { get; set; } = "achievement";
    public int AchievementId { get; set; }
    public int LeaderboardId { get; set; }
    public int Score { get; set; }
    public bool Hardcore { get; set; }
    public string GameHash { get; set; } = string.Empty;
    public string Username { get; set; } = string.Empty;
    public DateTime TimestampUtc { get; set; } = DateTime.UtcNow;
}

[JsonSourceGenerationOptions(WriteIndented = true)]
[JsonSerializable(typeof(GbcaAppSettings))]
[JsonSerializable(typeof(SystemOverlayProfile))]
[JsonSerializable(typeof(ScreenRectSettings))]
[JsonSerializable(typeof(OverlayButtonStyle))]
[JsonSerializable(typeof(List<GbcaRomRecord>))]
[JsonSerializable(typeof(List<GbcaCheatEntry>))]
[JsonSerializable(typeof(List<RetroAchievementsQueueItem>))]
internal partial class GbcaJsonContext : JsonSerializerContext
{
}

public static class GbcaSettingsStore
{
    public static GbcaAppSettings Load()
    {
        StormMegaPaths.EnsureDirectories();
        string path = StormMegaPaths.SettingsFilePath;
        if (File.Exists(path))
        {
            try
            {
                string json = File.ReadAllText(path);
                var loaded = JsonSerializer.Deserialize(json, GbcaJsonContext.Default.GbcaAppSettings);
                if (loaded != null)
                {
                    Normalize(loaded);
                    MigrateBadgeDefaultsIfNeeded(loaded);
                    return loaded;
                }
            }
            catch (Exception ex)
            {
                Console.Error.WriteLine($"[GbcaSettingsStore] Notice: Failed reading settings.json: {ex.Message}");
            }
        }

        var fresh = new GbcaAppSettings();
        Normalize(fresh);
        MigrateBadgeDefaultsIfNeeded(fresh);
        return fresh;
    }

    private static void MigrateBadgeDefaultsIfNeeded(GbcaAppSettings settings)
    {
        if (settings.UiBadgeDefaultsVersion < 1)
        {
            settings.ShowPlatformBadge = true;
            settings.ShowRegionBadge = true;
            settings.ShowHardwareBadges = true;
            settings.ShowRaBadge = true;
            settings.UiBadgeDefaultsVersion = 1;
            Save(settings);
        }
    }

    public static void Save(GbcaAppSettings settings)
    {
        try
        {
            Normalize(settings);
            StormMegaPaths.EnsureDirectories();
            string json = JsonSerializer.Serialize(settings, GbcaJsonContext.Default.GbcaAppSettings);
            File.WriteAllText(StormMegaPaths.SettingsFilePath, json);
        }
        catch (Exception ex)
        {
            Console.Error.WriteLine($"[GbcaSettingsStore] Warning: Failed saving settings.json: {ex.Message}");
        }
    }

    private static void Normalize(GbcaAppSettings s)
    {
        if (s.ChannelVolumes == null || s.ChannelVolumes.Length != 6)
        {
            s.ChannelVolumes = [1.0f, 1.0f, 1.0f, 1.0f, 1.0f, 1.0f];
        }
        s.PlatformSkins ??= new();
        s.PlatformOverlays ??= new();
        foreach (var plat in StormMegaSkinCatalog.AllPlatforms)
        {
            if (!s.PlatformSkins.ContainsKey(plat.ToString()))
                s.PlatformSkins[plat.ToString()] = StormMegaSkinCatalog.DefaultKeyFor(plat);
            _ = s.GetOverlayProfileForPlatform(plat);
        }
        s.GraphicsBackend = Math.Clamp(s.GraphicsBackend, 0, 1);
        s.ResolutionScale = Math.Clamp(s.ResolutionScale, 1, 4);
        s.FsrSharpness = Math.Clamp(s.FsrSharpness, 0, 100);
        s.FsrQualityMode = Math.Clamp(s.FsrQualityMode, 0, 3);
        s.Depth3dMode = Math.Clamp(s.Depth3dMode, 0, 3);
        s.Depth3dStrength = s.Depth3dStrength <= 37 ? 25 : s.Depth3dStrength <= 62 ? 50 : s.Depth3dStrength <= 87 ? 75 : 100;
        s.CpuOverclockPct = Math.Clamp(s.CpuOverclockPct, 50, 400);
        s.FrameSkip = Math.Clamp(s.FrameSkip, 0, 4);
        s.StormCompilerMode = s.EnableStormCompiler ? Math.Clamp(s.StormCompilerMode, 0, 4) : 0;
        s.KeyBindings ??= new Dictionary<string, string>();
        s.KeyBindings.TryAdd("C", "C");
        s.KeyBindings.TryAdd("X", "A");
        s.KeyBindings.TryAdd("Y", "S");
        s.KeyBindings.TryAdd("Z", "D");
        s.KeyBindings.TryAdd("Pause", "P");
        s.KeyBindings.TryAdd("Coin", "RightShift");
        s.KeyBindings.TryAdd("TurboA", "V");
        s.KeyBindings.TryAdd("TurboB", "B");
        s.KeyBindings.TryAdd("TurboC", "N");
        s.TurboRateHz = Math.Clamp(s.TurboRateHz, 5, 30);
        if (string.IsNullOrWhiteSpace(s.RightStickLeftAction)) s.RightStickLeftAction = "Rewind";
        if (string.IsNullOrWhiteSpace(s.RightStickRightAction)) s.RightStickRightAction = "FastForward";
        if (string.IsNullOrWhiteSpace(s.RightStickUpAction)) s.RightStickUpAction = "None";
        if (string.IsNullOrWhiteSpace(s.RightStickDownAction)) s.RightStickDownAction = "None";
        s.RomDirectories ??= [];
        s.FavoriteRoms ??= [];
        s.RecentRoms ??= [];
        s.DefaultUpdateSource = string.Equals(s.DefaultUpdateSource, "github", StringComparison.OrdinalIgnoreCase)
            ? "github"
            : (string.Equals(s.DefaultUpdateSource, "ask", StringComparison.OrdinalIgnoreCase) ? "ask" : "storm");
    }
}
