// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Media.Imaging;
using Avalonia.Platform;
using SkiaSharp;
using StormMega.Core.Configuration;
using StormMega.Core.Localization;
using StormMega.Core.Native;
using StormMega.UI.Common;

namespace StormMega.UI.Views.Emulation;

public enum HardwareShellForm
{
    GenesisModel1 = 0,
    GenesisModel2 = 1,
    MegaDriveRing = 2,
    SegaCdFront = 3,
    SegaCdX = 4,
    WonderMega = 5,
    Sega32X = 6,
    MasterSystem = 7,
    MarkIII = 8,
    GameGear = 9,
    Sg1000 = 10,
    Sc3000 = 11,
    Pico = 12,
    Nomad = 13,
    MegaTech = 14,
    Aurora = 15,
}

public sealed record ConsoleSkinPalette(
    string DisplayName,
    SKColor BodyTop,
    SKColor BodyBottom,
    SKColor BezelOuter,
    SKColor BezelInner,
    SKColor AccentColor,
    SKColor SecondaryTrim,
    SKColor TextColor,
    SKColor PowerLedColor,
    HardwareShellForm Form,
    bool IsTranslucent,
    bool IsMetallic,
    string BrandTitle
)
{
    public bool IsNeon => Form == HardwareShellForm.Aurora;
    public bool IsHandheld => Form is HardwareShellForm.GameGear or HardwareShellForm.Nomad;
}

/// <summary>
/// SkiaSharp photorealistic 3D console chassis renderer for all 12 Sega platforms (120 unique skins + None).
/// Renders Genesis Model 1/2/3/X'Eye, Mega Drive gold ring, Sega CD Model 1/2/CDX/WonderMega/LaserActive,
/// 32X Mushroom/Neptune/Tower of Power, Master System Grid/II, Mark III FM, Game Gear classic/Kids,
/// SG-1000/II/Othello, SC-3000/H/SF-7000, Pico/Beena, Nomad/TeraDrive/Mega Jet, Arcade CRT, and STORM editions.
/// </summary>
public static class GbcaConsoleSkinRenderer
{
    private static readonly ConsoleSkinPalette s_nonePalette = new(
        "None", SKColors.Transparent, SKColors.Transparent,
        SKColor.Parse("#11131A"), SKColor.Parse("#11131A"),
        SKColor.Parse("#38BDF8"), SKColor.Parse("#38BDF8"),
        SKColors.White, SKColor.Parse("#EF4444"),
        HardwareShellForm.GenesisModel1, false, false, "STORM MEGA");

    private static readonly Dictionary<string, ConsoleSkinPalette> s_palettes =
        new(StringComparer.OrdinalIgnoreCase)
        {
            // 1. Sega Genesis (10)
            ["gen_model1_hd"]      = new("Genesis Model 1 HD Graphics", SKColor.Parse("#1C1E26"), SKColor.Parse("#0C0D12"), SKColor.Parse("#4B5563"), SKColor.Parse("#111318"), SKColor.Parse("#D4AF37"), SKColor.Parse("#E11D48"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#FF2442"), HardwareShellForm.GenesisModel1, false, true,  "HIGH DEFINITION GRAPHICS"),
            ["gen_model1_va6"]     = new("Genesis Model 1 Classic",     SKColor.Parse("#1F222A"), SKColor.Parse("#0E1015"), SKColor.Parse("#374151"), SKColor.Parse("#12141A"), SKColor.Parse("#E5E7EB"), SKColor.Parse("#DC2626"), SKColor.Parse("#F1F5F9"), SKColor.Parse("#EF4444"), HardwareShellForm.GenesisModel1, false, false, "SEGA GENESIS 16-BIT"),
            ["gen_model2_mk1631"]  = new("Genesis Model 2",             SKColor.Parse("#23252E"), SKColor.Parse("#111319"), SKColor.Parse("#525866"), SKColor.Parse("#14161D"), SKColor.Parse("#DC2626"), SKColor.Parse("#64748B"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#EF4444"), HardwareShellForm.GenesisModel2, false, false, "GENESIS 2"),
            ["gen_model3"]         = new("Genesis 3 Compact",           SKColor.Parse("#2B2E38"), SKColor.Parse("#16181F"), SKColor.Parse("#475569"), SKColor.Parse("#14161C"), SKColor.Parse("#EF4444"), SKColor.Parse("#94A3B8"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#EF4444"), HardwareShellForm.GenesisModel2, false, false, "GENESIS 3"),
            ["gen_xeye"]           = new("JVC X'Eye Studio",            SKColor.Parse("#22242C"), SKColor.Parse("#101117"), SKColor.Parse("#10B981"), SKColor.Parse("#11151B"), SKColor.Parse("#34D399"), SKColor.Parse("#6366F1"), SKColor.Parse("#ECFDF5"), SKColor.Parse("#10B981"), HardwareShellForm.WonderMega,    false, true,  "JVC X'EYE"),
            ["gen_majesco"]        = new("Genesis Majesco Matte",       SKColor.Parse("#262933"), SKColor.Parse("#14161D"), SKColor.Parse("#64748B"), SKColor.Parse("#14161C"), SKColor.Parse("#94A3B8"), SKColor.Parse("#DC2626"), SKColor.Parse("#E2E8F0"), SKColor.Parse("#EF4444"), HardwareShellForm.GenesisModel2, false, false, "GENESIS"),
            ["gen_clear_smoke"]    = new("Genesis Smoke Translucent",   SKColor.Parse("#383E4D"), SKColor.Parse("#181C24"), SKColor.Parse("#94A3B8"), SKColor.Parse("#12151C"), SKColor.Parse("#38BDF8"), SKColor.Parse("#EF4444"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#38BDF8"), HardwareShellForm.GenesisModel1, true,  false, "GENESIS SMOKE"),
            ["gen_storm_aurora"]   = new("STORM Genesis Aurora",        SKColor.Parse("#0D1526"), SKColor.Parse("#050812"), SKColor.Parse("#00E5FF"), SKColor.Parse("#070B16"), SKColor.Parse("#00E5FF"), SKColor.Parse("#38BDF8"), SKColor.Parse("#E0F2FE"), SKColor.Parse("#00E5FF"), HardwareShellForm.Aurora,        false, false, "STORM GENESIS AURORA"),
            ["gen_storm_obsidian"] = new("STORM Genesis Obsidian Gold", SKColor.Parse("#1B1917"), SKColor.Parse("#0A0908"), SKColor.Parse("#F59E0B"), SKColor.Parse("#120F0A"), SKColor.Parse("#FBBF24"), SKColor.Parse("#D97706"), SKColor.Parse("#FEF3C7"), SKColor.Parse("#FBBF24"), HardwareShellForm.Aurora,        false, true,  "STORM GENESIS OBSIDIAN"),
            ["gen_storm_cobalt"]   = new("STORM Genesis Cobalt Neon",   SKColor.Parse("#0E1D42"), SKColor.Parse("#060D21"), SKColor.Parse("#3B82F6"), SKColor.Parse("#0A1329"), SKColor.Parse("#60A5FA"), SKColor.Parse("#22D3EE"), SKColor.Parse("#EFF6FF"), SKColor.Parse("#60A5FA"), HardwareShellForm.Aurora,        false, false, "STORM GENESIS COBALT"),

            // 2. Sega Mega Drive (10)
            ["md_jp_model1"]       = new("Mega Drive Model 1 JP",       SKColor.Parse("#1A1C24"), SKColor.Parse("#0B0C10"), SKColor.Parse("#D4AF37"), SKColor.Parse("#101218"), SKColor.Parse("#2563EB"), SKColor.Parse("#DC2626"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#EF4444"), HardwareShellForm.MegaDriveRing, false, true,  "16-BIT MEGA DRIVE"),
            ["md_eu_pal"]          = new("Mega Drive Model 1 PAL",      SKColor.Parse("#1F222A"), SKColor.Parse("#0D0F14"), SKColor.Parse("#94A3B8"), SKColor.Parse("#111319"), SKColor.Parse("#CBD5E1"), SKColor.Parse("#E11D48"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#EF4444"), HardwareShellForm.MegaDriveRing, false, false, "MEGA DRIVE PAL"),
            ["md_model2_jp"]       = new("Mega Drive 2 JP",             SKColor.Parse("#242730"), SKColor.Parse("#12141B"), SKColor.Parse("#DC2626"), SKColor.Parse("#12141A"), SKColor.Parse("#EF4444"), SKColor.Parse("#3B82F6"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#EF4444"), HardwareShellForm.GenesisModel2, false, false, "MEGA DRIVE 2"),
            ["md_model2_eu"]       = new("Mega Drive 2 EU",             SKColor.Parse("#23262F"), SKColor.Parse("#111319"), SKColor.Parse("#94A3B8"), SKColor.Parse("#12141B"), SKColor.Parse("#F43F5E"), SKColor.Parse("#CBD5E1"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#EF4444"), HardwareShellForm.GenesisModel2, false, false, "MEGA DRIVE II"),
            ["md_asian_silver"]    = new("Mega Drive Asian Ring",       SKColor.Parse("#D4D8DF"), SKColor.Parse("#8A92A1"), SKColor.Parse("#D4AF37"), SKColor.Parse("#1C2029"), SKColor.Parse("#2563EB"), SKColor.Parse("#D4AF37"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#3B82F6"), HardwareShellForm.MegaDriveRing, false, true,  "MEGA DRIVE ASIAN"),
            ["md_sonic_blue"]      = new("Mega Drive Sonic Cobalt",     SKColor.Parse("#1D4ED8"), SKColor.Parse("#172554"), SKColor.Parse("#FACC15"), SKColor.Parse("#0F172A"), SKColor.Parse("#FACC15"), SKColor.Parse("#EF4444"), SKColor.Parse("#EFF6FF"), SKColor.Parse("#38BDF8"), HardwareShellForm.MegaDriveRing, false, true,  "SONIC MEGA DRIVE"),
            ["md_clear_ice"]       = new("Mega Drive Clear Ice",        SKColor.Parse("#67D4F5"), SKColor.Parse("#0369A1"), SKColor.Parse("#E0F2FE"), SKColor.Parse("#0C1826"), SKColor.Parse("#38BDF8"), SKColor.Parse("#FACC15"), SKColor.Parse("#F0F9FF"), SKColor.Parse("#22D3EE"), HardwareShellForm.MegaDriveRing, true,  false, "MEGA DRIVE ICE"),
            ["md_storm_aurora"]    = new("STORM Mega Drive Aurora",     SKColor.Parse("#0E1526"), SKColor.Parse("#050810"), SKColor.Parse("#2563EB"), SKColor.Parse("#070B16"), SKColor.Parse("#38BDF8"), SKColor.Parse("#A855F7"), SKColor.Parse("#E0F2FE"), SKColor.Parse("#38BDF8"), HardwareShellForm.Aurora,        false, false, "STORM MD AURORA"),
            ["md_storm_cyber"]     = new("STORM Mega Drive Cyber",      SKColor.Parse("#180D2B"), SKColor.Parse("#080412"), SKColor.Parse("#FF2E93"), SKColor.Parse("#0B0616"), SKColor.Parse("#00F5D4"), SKColor.Parse("#FF2E93"), SKColor.Parse("#FCE7F3"), SKColor.Parse("#00F5D4"), HardwareShellForm.Aurora,        false, false, "STORM MD CYBER"),
            ["md_storm_crimson"]   = new("STORM Mega Drive Crimson",    SKColor.Parse("#2B0D14"), SKColor.Parse("#100508"), SKColor.Parse("#EF4444"), SKColor.Parse("#14080B"), SKColor.Parse("#F87171"), SKColor.Parse("#D4AF37"), SKColor.Parse("#FEF2F2"), SKColor.Parse("#EF4444"), HardwareShellForm.Aurora,        false, true,  "STORM MD CRIMSON"),

            // 3. Sega CD / Mega-CD (10)
            ["scd_model1"]         = new("Sega CD Model 1 Front-Loader", SKColor.Parse("#1C1F28"), SKColor.Parse("#0D0E14"), SKColor.Parse("#06B6D4"), SKColor.Parse("#10131C"), SKColor.Parse("#22D3EE"), SKColor.Parse("#EF4444"), SKColor.Parse("#ECFEFF"), SKColor.Parse("#22C55E"), HardwareShellForm.SegaCdFront, false, true,  "SEGA CD"),
            ["scd_model2"]         = new("Sega CD Model 2 Sidecar",      SKColor.Parse("#22252E"), SKColor.Parse("#101218"), SKColor.Parse("#DC2626"), SKColor.Parse("#12141A"), SKColor.Parse("#38BDF8"), SKColor.Parse("#EF4444"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#22C55E"), HardwareShellForm.SegaCdFront, false, false, "SEGA CD 2"),
            ["mcd_model1_jp"]      = new("Mega-CD Model 1 JP",           SKColor.Parse("#191C26"), SKColor.Parse("#0A0C12"), SKColor.Parse("#3B82F6"), SKColor.Parse("#0F131E"), SKColor.Parse("#60A5FA"), SKColor.Parse("#D4AF37"), SKColor.Parse("#DBEAFE"), SKColor.Parse("#22C55E"), HardwareShellForm.SegaCdFront, false, true,  "MEGA-CD"),
            ["mcd_model2_pal"]     = new("Mega-CD 2 PAL",                SKColor.Parse("#22252F"), SKColor.Parse("#101219"), SKColor.Parse("#94A3B8"), SKColor.Parse("#12151C"), SKColor.Parse("#EF4444"), SKColor.Parse("#38BDF8"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#22C55E"), HardwareShellForm.SegaCdFront, false, false, "MEGA-CD II"),
            ["scd_cdx"]            = new("Sega CDX / Multi-Mega",        SKColor.Parse("#272A34"), SKColor.Parse("#11131A"), SKColor.Parse("#38BDF8"), SKColor.Parse("#141720"), SKColor.Parse("#06B6D4"), SKColor.Parse("#F43F5E"), SKColor.Parse("#F0F9FF"), SKColor.Parse("#22C55E"), HardwareShellForm.SegaCdX,     false, true,  "SEGA CDX"),
            ["scd_wondermega_m1"]  = new("WonderMega RG-M1",             SKColor.Parse("#262430"), SKColor.Parse("#12101A"), SKColor.Parse("#A855F7"), SKColor.Parse("#14121D"), SKColor.Parse("#C084FC"), SKColor.Parse("#22D3EE"), SKColor.Parse("#FAF5FF"), SKColor.Parse("#22D3EE"), HardwareShellForm.WonderMega,  false, true,  "WONDERMEGA M1"),
            ["scd_wondermega_m2"]  = new("WonderMega RG-M2",             SKColor.Parse("#1E2430"), SKColor.Parse("#0D1017"), SKColor.Parse("#10B981"), SKColor.Parse("#10141B"), SKColor.Parse("#34D399"), SKColor.Parse("#60A5FA"), SKColor.Parse("#ECFDF5"), SKColor.Parse("#10B981"), HardwareShellForm.WonderMega,  false, true,  "WONDERMEGA M2"),
            ["scd_laseractive"]    = new("LaserActive PAC-S1",           SKColor.Parse("#323642"), SKColor.Parse("#181A22"), SKColor.Parse("#F59E0B"), SKColor.Parse("#14161D"), SKColor.Parse("#FBBF24"), SKColor.Parse("#38BDF8"), SKColor.Parse("#FEF3C7"), SKColor.Parse("#F59E0B"), HardwareShellForm.SegaCdFront, false, true,  "LASERACTIVE PAC-S1"),
            ["scd_storm_aurora"]   = new("STORM Sega CD Aurora",         SKColor.Parse("#0D1528"), SKColor.Parse("#050814"), SKColor.Parse("#06B6D4"), SKColor.Parse("#070B16"), SKColor.Parse("#22D3EE"), SKColor.Parse("#A855F7"), SKColor.Parse("#ECFEFF"), SKColor.Parse("#22D3EE"), HardwareShellForm.Aurora,      false, false, "STORM SEGA CD"),
            ["scd_storm_titanium"] = new("STORM Sega CD Titanium",       SKColor.Parse("#4B5563"), SKColor.Parse("#1F2937"), SKColor.Parse("#38BDF8"), SKColor.Parse("#111827"), SKColor.Parse("#7DD3FC"), SKColor.Parse("#E5E7EB"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#38BDF8"), HardwareShellForm.SegaCdX,     false, true,  "STORM CD TITANIUM"),

            // 4. Sega 32X (10)
            ["s32x_mushroom"]      = new("Sega 32X Super 32X",           SKColor.Parse("#262830"), SKColor.Parse("#101218"), SKColor.Parse("#DC2626"), SKColor.Parse("#12141B"), SKColor.Parse("#EF4444"), SKColor.Parse("#FACC15"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#EF4444"), HardwareShellForm.Sega32X, false, false, "SEGA 32X"),
            ["s32x_neptune"]       = new("Sega Neptune Prototype",       SKColor.Parse("#1F222C"), SKColor.Parse("#0D0F16"), SKColor.Parse("#EF4444"), SKColor.Parse("#11131A"), SKColor.Parse("#F97316"), SKColor.Parse("#D4AF37"), SKColor.Parse("#FFF7ED"), SKColor.Parse("#EF4444"), HardwareShellForm.Sega32X, false, true,  "SEGA NEPTUNE"),
            ["s32x_gen1_tower"]    = new("Tower of Power M1+CD+32X",     SKColor.Parse("#1A1C24"), SKColor.Parse("#0A0B0F"), SKColor.Parse("#D4AF37"), SKColor.Parse("#0F1118"), SKColor.Parse("#EF4444"), SKColor.Parse("#06B6D4"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#22C55E"), HardwareShellForm.Sega32X, false, true,  "TOWER OF POWER M1"),
            ["s32x_gen2_tower"]    = new("Tower of Power M2+32X",        SKColor.Parse("#24262F"), SKColor.Parse("#12131A"), SKColor.Parse("#EF4444"), SKColor.Parse("#12141A"), SKColor.Parse("#F87171"), SKColor.Parse("#38BDF8"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#EF4444"), HardwareShellForm.Sega32X, false, false, "TOWER OF POWER M2"),
            ["s32x_super_jp"]      = new("Super 32X Japan",              SKColor.Parse("#20242E"), SKColor.Parse("#0E1016"), SKColor.Parse("#FACC15"), SKColor.Parse("#12151E"), SKColor.Parse("#FDE047"), SKColor.Parse("#2563EB"), SKColor.Parse("#FEFCE8"), SKColor.Parse("#3B82F6"), HardwareShellForm.Sega32X, false, false, "SUPER 32X"),
            ["s32x_arcade_red"]    = new("Sega 32X Arcade Red",          SKColor.Parse("#991B1B"), SKColor.Parse("#450A0A"), SKColor.Parse("#FACC15"), SKColor.Parse("#1A080A"), SKColor.Parse("#FDE047"), SKColor.Parse("#FCA5A5"), SKColor.Parse("#FEF2F2"), SKColor.Parse("#FACC15"), HardwareShellForm.Sega32X, false, true,  "32X ARCADE RED"),
            ["s32x_smoke_clear"]   = new("Sega 32X Clear Smoke",         SKColor.Parse("#3F4454"), SKColor.Parse("#1A1D26"), SKColor.Parse("#F87171"), SKColor.Parse("#13161E"), SKColor.Parse("#FCA5A5"), SKColor.Parse("#38BDF8"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#EF4444"), HardwareShellForm.Sega32X, true,  false, "32X CLEAR SMOKE"),
            ["s32x_storm_aurora"]  = new("STORM 32X Aurora",             SKColor.Parse("#140B29"), SKColor.Parse("#060412"), SKColor.Parse("#EF4444"), SKColor.Parse("#0A0614"), SKColor.Parse("#F97316"), SKColor.Parse("#00E5FF"), SKColor.Parse("#FFF7ED"), SKColor.Parse("#F97316"), HardwareShellForm.Aurora,  false, false, "STORM 32X AURORA"),
            ["s32x_storm_plasma"]  = new("STORM 32X Plasma",             SKColor.Parse("#1E1233"), SKColor.Parse("#0B0618"), SKColor.Parse("#E879F9"), SKColor.Parse("#0E081A"), SKColor.Parse("#F472B6"), SKColor.Parse("#38BDF8"), SKColor.Parse("#FDF4FF"), SKColor.Parse("#E879F9"), HardwareShellForm.Aurora,  false, false, "STORM 32X PLASMA"),
            ["s32x_storm_gold"]    = new("STORM 32X Obsidian Gold",      SKColor.Parse("#1D1A14"), SKColor.Parse("#0B0906"), SKColor.Parse("#F59E0B"), SKColor.Parse("#120F0A"), SKColor.Parse("#FBBF24"), SKColor.Parse("#EF4444"), SKColor.Parse("#FEF3C7"), SKColor.Parse("#FBBF24"), HardwareShellForm.Aurora,  false, true,  "STORM 32X GOLD"),

            // 5. Sega Master System (10)
            ["sms_model1"]         = new("Master System Model 1 Grid",   SKColor.Parse("#1D2028"), SKColor.Parse("#0E1015"), SKColor.Parse("#DC2626"), SKColor.Parse("#12151C"), SKColor.Parse("#EF4444"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#EF4444"), HardwareShellForm.MasterSystem, false, false, "MASTER SYSTEM"),
            ["sms_model2_grey"]    = new("Master System II Grey",        SKColor.Parse("#373B46"), SKColor.Parse("#1E2129"), SKColor.Parse("#2563EB"), SKColor.Parse("#151820"), SKColor.Parse("#60A5FA"), SKColor.Parse("#CBD5E1"), SKColor.Parse("#F1F5F9"), SKColor.Parse("#3B82F6"), HardwareShellForm.MasterSystem, false, false, "MASTER SYSTEM II"),
            ["sms_model2_white"]   = new("Master System II TecToy White", SKColor.Parse("#F1F5F9"), SKColor.Parse("#CBD5E1"), SKColor.Parse("#2563EB"), SKColor.Parse("#1E293B"), SKColor.Parse("#2563EB"), SKColor.Parse("#EF4444"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#22C55E"), HardwareShellForm.MasterSystem, false, false, "MASTER SYSTEM II"),
            ["sms_brasil_blue"]    = new("Master System Super Compact",  SKColor.Parse("#1D4ED8"), SKColor.Parse("#1E3A8A"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#0F172A"), SKColor.Parse("#FACC15"), SKColor.Parse("#93C5FD"), SKColor.Parse("#EFF6FF"), SKColor.Parse("#38BDF8"), HardwareShellForm.MasterSystem, false, false, "MASTER SYSTEM COMPACT"),
            ["sms_girl_pink"]      = new("Master System Girl Edition",   SKColor.Parse("#F472B6"), SKColor.Parse("#BE185D"), SKColor.Parse("#FBCFE8"), SKColor.Parse("#2A1020"), SKColor.Parse("#FDF2F8"), SKColor.Parse("#F9A8D4"), SKColor.Parse("#FDF2F8"), SKColor.Parse("#F472B6"), HardwareShellForm.MasterSystem, false, false, "MASTER SYSTEM GIRL"),
            ["sms_power_base"]     = new("Power Base Converter",         SKColor.Parse("#232732"), SKColor.Parse("#111319"), SKColor.Parse("#E11D48"), SKColor.Parse("#13161F"), SKColor.Parse("#F43F5E"), SKColor.Parse("#94A3B8"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#EF4444"), HardwareShellForm.MasterSystem, false, true,  "POWER BASE CONVERTER"),
            ["sms_clear_graphite"] = new("Master System Clear Graphite", SKColor.Parse("#475569"), SKColor.Parse("#1E293B"), SKColor.Parse("#94A3B8"), SKColor.Parse("#0F172A"), SKColor.Parse("#CBD5E1"), SKColor.Parse("#EF4444"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#38BDF8"), HardwareShellForm.MasterSystem, true,  false, "MASTER SYSTEM CLEAR"),
            ["sms_storm_aurora"]   = new("STORM Master System Aurora",   SKColor.Parse("#0E1526"), SKColor.Parse("#050810"), SKColor.Parse("#EF4444"), SKColor.Parse("#070B16"), SKColor.Parse("#F87171"), SKColor.Parse("#38BDF8"), SKColor.Parse("#FEF2F2"), SKColor.Parse("#EF4444"), HardwareShellForm.Aurora,       false, false, "STORM SMS AURORA"),
            ["sms_storm_red"]      = new("STORM Master System Redline",  SKColor.Parse("#7F1D1D"), SKColor.Parse("#2B0909"), SKColor.Parse("#F87171"), SKColor.Parse("#140808"), SKColor.Parse("#FCA5A5"), SKColor.Parse("#FACC15"), SKColor.Parse("#FEF2F2"), SKColor.Parse("#EF4444"), HardwareShellForm.Aurora,       false, true,  "STORM SMS REDLINE"),
            ["sms_storm_neon"]     = new("STORM Master System Neon",     SKColor.Parse("#0B1E2E"), SKColor.Parse("#050D17"), SKColor.Parse("#00E5FF"), SKColor.Parse("#071019"), SKColor.Parse("#00E5FF"), SKColor.Parse("#22C55E"), SKColor.Parse("#E0F2FE"), SKColor.Parse("#00E5FF"), HardwareShellForm.Aurora,       false, false, "STORM SMS NEON"),

            // 6. Sega Mark III (10)
            ["mk3_white"]          = new("Sega Mark III Ivory White",    SKColor.Parse("#ECEAE2"), SKColor.Parse("#C9C4B5"), SKColor.Parse("#DC2626"), SKColor.Parse("#1C1E26"), SKColor.Parse("#EF4444"), SKColor.Parse("#2563EB"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#EF4444"), HardwareShellForm.MarkIII, false, false, "SEGA MARK III"),
            ["mk3_fm_unit"]        = new("Mark III + FM Sound Unit",     SKColor.Parse("#E2E0D6"), SKColor.Parse("#B5B1A3"), SKColor.Parse("#2563EB"), SKColor.Parse("#191B24"), SKColor.Parse("#D4AF37"), SKColor.Parse("#DC2626"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#22C55E"), HardwareShellForm.MarkIII, false, true,  "MARK III FM SOUND"),
            ["mk3_telecon"]        = new("Mark III Telecon Pack",        SKColor.Parse("#DFDDD4"), SKColor.Parse("#AEACA2"), SKColor.Parse("#10B981"), SKColor.Parse("#181A22"), SKColor.Parse("#34D399"), SKColor.Parse("#DC2626"), SKColor.Parse("#ECFDF5"), SKColor.Parse("#10B981"), HardwareShellForm.MarkIII, false, false, "MARK III TELECON"),
            ["mk3_charcoal"]       = new("Mark III Charcoal Matte",      SKColor.Parse("#2B2F3A"), SKColor.Parse("#14171F"), SKColor.Parse("#94A3B8"), SKColor.Parse("#101218"), SKColor.Parse("#CBD5E1"), SKColor.Parse("#EF4444"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#EF4444"), HardwareShellForm.MarkIII, false, false, "MARK III CHARCOAL"),
            ["mk3_gold_trim"]      = new("Mark III Gold Crest",          SKColor.Parse("#ECEAE2"), SKColor.Parse("#C5BEAA"), SKColor.Parse("#D4AF37"), SKColor.Parse("#1A1710"), SKColor.Parse("#F59E0B"), SKColor.Parse("#B45309"), SKColor.Parse("#FEF3C7"), SKColor.Parse("#F59E0B"), HardwareShellForm.MarkIII, false, true,  "MARK III GOLD"),
            ["mk3_cyber_blue"]     = new("Mark III Electric Blue",       SKColor.Parse("#1D4ED8"), SKColor.Parse("#172554"), SKColor.Parse("#60A5FA"), SKColor.Parse("#0F172A"), SKColor.Parse("#93C5FD"), SKColor.Parse("#EF4444"), SKColor.Parse("#EFF6FF"), SKColor.Parse("#38BDF8"), HardwareShellForm.MarkIII, false, false, "MARK III BLUE"),
            ["mk3_clear_amber"]    = new("Mark III Clear Amber",         SKColor.Parse("#D97706"), SKColor.Parse("#78350F"), SKColor.Parse("#FCD34D"), SKColor.Parse("#1A1208"), SKColor.Parse("#FDE68A"), SKColor.Parse("#F59E0B"), SKColor.Parse("#FEF3C7"), SKColor.Parse("#F59E0B"), HardwareShellForm.MarkIII, true,  false, "MARK III AMBER"),
            ["mk3_storm_aurora"]   = new("STORM Mark III Aurora",        SKColor.Parse("#0E1526"), SKColor.Parse("#050810"), SKColor.Parse("#F59E0B"), SKColor.Parse("#070B16"), SKColor.Parse("#FBBF24"), SKColor.Parse("#38BDF8"), SKColor.Parse("#FEF3C7"), SKColor.Parse("#FBBF24"), HardwareShellForm.Aurora,  false, false, "STORM MARK III"),
            ["mk3_storm_carbon"]   = new("STORM Mark III Carbon",        SKColor.Parse("#22252E"), SKColor.Parse("#0E1015"), SKColor.Parse("#64748B"), SKColor.Parse("#0A0C10"), SKColor.Parse("#94A3B8"), SKColor.Parse("#EF4444"), SKColor.Parse("#F1F5F9"), SKColor.Parse("#EF4444"), HardwareShellForm.Aurora,  false, true,  "STORM MK3 CARBON"),
            ["mk3_storm_crimson"]  = new("STORM Mark III Crimson",       SKColor.Parse("#881337"), SKColor.Parse("#380614"), SKColor.Parse("#FB7185"), SKColor.Parse("#1A080E"), SKColor.Parse("#FDA4AF"), SKColor.Parse("#FDE047"), SKColor.Parse("#FFF1F2"), SKColor.Parse("#FB7185"), HardwareShellForm.Aurora,  false, false, "STORM MK3 CRIMSON"),

            // 7. Sega Game Gear (10)
            ["gg_black"]           = new("Game Gear Classic Black",     SKColor.Parse("#252830"), SKColor.Parse("#111318"), SKColor.Parse("#4B5563"), SKColor.Parse("#12141B"), SKColor.Parse("#EF4444"), SKColor.Parse("#2563EB"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#EF4444"), HardwareShellForm.GameGear, false, false, "GAME GEAR"),
            ["gg_blue"]            = new("Game Gear Sports Blue",       SKColor.Parse("#2563EB"), SKColor.Parse("#1E3A8A"), SKColor.Parse("#93C5FD"), SKColor.Parse("#101829"), SKColor.Parse("#DBEAFE"), SKColor.Parse("#EF4444"), SKColor.Parse("#EFF6FF"), SKColor.Parse("#38BDF8"), HardwareShellForm.GameGear, false, false, "GAME GEAR"),
            ["gg_red"]             = new("Game Gear Crimson Red",       SKColor.Parse("#DC2626"), SKColor.Parse("#7F1D1D"), SKColor.Parse("#FCA5A5"), SKColor.Parse("#1A0E12"), SKColor.Parse("#FEE2E2"), SKColor.Parse("#3B82F6"), SKColor.Parse("#FEF2F2"), SKColor.Parse("#FACC15"), HardwareShellForm.GameGear, false, false, "GAME GEAR"),
            ["gg_yellow"]          = new("Game Gear Canary Yellow",     SKColor.Parse("#FACC15"), SKColor.Parse("#CA8A04"), SKColor.Parse("#475569"), SKColor.Parse("#18181B"), SKColor.Parse("#FEF08A"), SKColor.Parse("#EF4444"), SKColor.Parse("#FEFCE8"), SKColor.Parse("#EF4444"), HardwareShellForm.GameGear, false, false, "GAME GEAR"),
            ["gg_white"]           = new("Game Gear Pearl White",       SKColor.Parse("#F4F6F9"), SKColor.Parse("#CBD5E1"), SKColor.Parse("#64748B"), SKColor.Parse("#1E293B"), SKColor.Parse("#38BDF8"), SKColor.Parse("#EF4444"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#22C55E"), HardwareShellForm.GameGear, false, true,  "GAME GEAR"),
            ["gg_smoke"]           = new("Game Gear Smoke Translucent", SKColor.Parse("#475569"), SKColor.Parse("#1E293B"), SKColor.Parse("#CBD5E1"), SKColor.Parse("#0F172A"), SKColor.Parse("#38BDF8"), SKColor.Parse("#22C55E"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#38BDF8"), HardwareShellForm.GameGear, true,  false, "GAME GEAR"),
            ["gg_kids"]            = new("Kids Gear Pink & Cyan",       SKColor.Parse("#F472B6"), SKColor.Parse("#DB2777"), SKColor.Parse("#22D3EE"), SKColor.Parse("#1F1224"), SKColor.Parse("#A5F3FC"), SKColor.Parse("#FDE047"), SKColor.Parse("#FDF2F8"), SKColor.Parse("#22D3EE"), HardwareShellForm.GameGear, false, false, "KIDS GEAR"),
            ["gg_rayearth"]        = new("Magic Knight Red Chrome",     SKColor.Parse("#E11D48"), SKColor.Parse("#881337"), SKColor.Parse("#FDE047"), SKColor.Parse("#1C0B14"), SKColor.Parse("#FEF08A"), SKColor.Parse("#F43F5E"), SKColor.Parse("#FFF1F2"), SKColor.Parse("#FACC15"), HardwareShellForm.GameGear, false, true,  "GAME GEAR SPECIAL"),
            ["gg_storm_aurora"]    = new("STORM Game Gear Aurora",      SKColor.Parse("#0E1526"), SKColor.Parse("#050810"), SKColor.Parse("#00E5FF"), SKColor.Parse("#070B16"), SKColor.Parse("#00E5FF"), SKColor.Parse("#A855F7"), SKColor.Parse("#E0F2FE"), SKColor.Parse("#00E5FF"), HardwareShellForm.Aurora,   false, false, "STORM GG AURORA"),
            ["gg_storm_obsidian"]  = new("STORM Game Gear Obsidian",    SKColor.Parse("#1B1917"), SKColor.Parse("#0A0908"), SKColor.Parse("#F59E0B"), SKColor.Parse("#110E09"), SKColor.Parse("#FBBF24"), SKColor.Parse("#EF4444"), SKColor.Parse("#FEF3C7"), SKColor.Parse("#FBBF24"), HardwareShellForm.Aurora,   false, true,  "STORM GG OBSIDIAN"),

            // 8. Sega SG-1000 / II (10)
            ["sg1000_i"]           = new("SG-1000 Model I Cream & Maroon", SKColor.Parse("#EAE6DC"), SKColor.Parse("#C4BFB2"), SKColor.Parse("#881337"), SKColor.Parse("#1A1318"), SKColor.Parse("#BE123C"), SKColor.Parse("#2563EB"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#EF4444"), HardwareShellForm.Sg1000, false, false, "SG-1000"),
            ["sg1000_ii"]          = new("SG-1000 II Black & Red",        SKColor.Parse("#23252D"), SKColor.Parse("#111319"), SKColor.Parse("#DC2626"), SKColor.Parse("#14151C"), SKColor.Parse("#EF4444"), SKColor.Parse("#94A3B8"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#EF4444"), HardwareShellForm.Sg1000, false, false, "SG-1000 II"),
            ["sg1000_ii_white"]    = new("SG-1000 II Pearl Ivory",        SKColor.Parse("#F4F2EC"), SKColor.Parse("#CFCBC0"), SKColor.Parse("#2563EB"), SKColor.Parse("#1B1E28"), SKColor.Parse("#3B82F6"), SKColor.Parse("#DC2626"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#3B82F6"), HardwareShellForm.Sg1000, false, false, "SG-1000 II"),
            ["sg1000_multivision"] = new("Othello Multivision FG-1000",  SKColor.Parse("#E5E7EB"), SKColor.Parse("#9CA3AF"), SKColor.Parse("#DC2626"), SKColor.Parse("#18181B"), SKColor.Parse("#EF4444"), SKColor.Parse("#374151"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#EF4444"), HardwareShellForm.Sg1000, false, true,  "OTHELLO MULTIVISION"),
            ["sg1000_fg2000"]      = new("Othello Multivision FG-2000",  SKColor.Parse("#374151"), SKColor.Parse("#1F2937"), SKColor.Parse("#F59E0B"), SKColor.Parse("#111827"), SKColor.Parse("#FBBF24"), SKColor.Parse("#EF4444"), SKColor.Parse("#FEF3C7"), SKColor.Parse("#F59E0B"), HardwareShellForm.Sg1000, false, true,  "MULTIVISION FG-2000"),
            ["sg1000_card"]        = new("SG-1000 Card Catcher Steel",  SKColor.Parse("#64748B"), SKColor.Parse("#334155"), SKColor.Parse("#CBD5E1"), SKColor.Parse("#0F172A"), SKColor.Parse("#38BDF8"), SKColor.Parse("#E2E8F0"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#38BDF8"), HardwareShellForm.Sg1000, false, true,  "SG-1000 CARD"),
            ["sg1000_clear"]       = new("SG-1000 Clear Onyx",           SKColor.Parse("#334155"), SKColor.Parse("#0F172A"), SKColor.Parse("#94A3B8"), SKColor.Parse("#090D16"), SKColor.Parse("#38BDF8"), SKColor.Parse("#EF4444"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#38BDF8"), HardwareShellForm.Sg1000, true,  false, "SG-1000 CLEAR"),
            ["sg1000_storm_aurora"] = new("STORM SG-1000 Aurora",        SKColor.Parse("#0E1526"), SKColor.Parse("#050810"), SKColor.Parse("#22C55E"), SKColor.Parse("#070B16"), SKColor.Parse("#4ADE80"), SKColor.Parse("#00E5FF"), SKColor.Parse("#ECFDF5"), SKColor.Parse("#22C55E"), HardwareShellForm.Aurora, false, false, "STORM SG-1000"),
            ["sg1000_storm_gold"]  = new("STORM SG-1000 Gold",           SKColor.Parse("#1B1917"), SKColor.Parse("#0A0908"), SKColor.Parse("#D4AF37"), SKColor.Parse("#110E09"), SKColor.Parse("#FBBF24"), SKColor.Parse("#F59E0B"), SKColor.Parse("#FEF3C7"), SKColor.Parse("#FBBF24"), HardwareShellForm.Aurora, false, true,  "STORM SG GOLD"),
            ["sg1000_storm_blue"]  = new("STORM SG-1000 Cobalt",         SKColor.Parse("#101D3B"), SKColor.Parse("#060C1D"), SKColor.Parse("#3B82F6"), SKColor.Parse("#0A1226"), SKColor.Parse("#60A5FA"), SKColor.Parse("#06B6D4"), SKColor.Parse("#EFF6FF"), SKColor.Parse("#60A5FA"), HardwareShellForm.Aurora, false, false, "STORM SG COBALT"),

            // 9. Sega SC-3000 (10)
            ["sc3000_black"]       = new("SC-3000 Classic Black",        SKColor.Parse("#22252E"), SKColor.Parse("#101218"), SKColor.Parse("#DC2626"), SKColor.Parse("#13151D"), SKColor.Parse("#EF4444"), SKColor.Parse("#64748B"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#EF4444"), HardwareShellForm.Sc3000, false, false, "SEGA SC-3000"),
            ["sc3000_red"]         = new("SC-3000 Cardinal Red",         SKColor.Parse("#B91C1C"), SKColor.Parse("#5C0B0B"), SKColor.Parse("#1E293B"), SKColor.Parse("#140B0C"), SKColor.Parse("#FCA5A5"), SKColor.Parse("#FACC15"), SKColor.Parse("#FEF2F2"), SKColor.Parse("#FACC15"), HardwareShellForm.Sc3000, false, false, "SEGA SC-3000"),
            ["sc3000_white"]       = new("SC-3000 Cream White",          SKColor.Parse("#F2EFE9"), SKColor.Parse("#CFCAC0"), SKColor.Parse("#DC2626"), SKColor.Parse("#1E2028"), SKColor.Parse("#EF4444"), SKColor.Parse("#2563EB"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#EF4444"), HardwareShellForm.Sc3000, false, false, "SEGA SC-3000"),
            ["sc3000h_blk"]        = new("SC-3000H Mechanical Dark",     SKColor.Parse("#1C1F26"), SKColor.Parse("#0C0E13"), SKColor.Parse("#38BDF8"), SKColor.Parse("#11131A"), SKColor.Parse("#38BDF8"), SKColor.Parse("#94A3B8"), SKColor.Parse("#E0F2FE"), SKColor.Parse("#38BDF8"), HardwareShellForm.Sc3000, false, true,  "SC-3000H"),
            ["sc3000h_slv"]        = new("SC-3000H Silver Studio",       SKColor.Parse("#CBD5E1"), SKColor.Parse("#7E8A9C"), SKColor.Parse("#334155"), SKColor.Parse("#171C26"), SKColor.Parse("#38BDF8"), SKColor.Parse("#1E293B"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#22C55E"), HardwareShellForm.Sc3000, false, true,  "SC-3000H STUDIO"),
            ["sc3000_sf7000"]      = new("SF-7000 Super Control",        SKColor.Parse("#334155"), SKColor.Parse("#1E293B"), SKColor.Parse("#F59E0B"), SKColor.Parse("#0F172A"), SKColor.Parse("#FBBF24"), SKColor.Parse("#94A3B8"), SKColor.Parse("#FEF3C7"), SKColor.Parse("#22C55E"), HardwareShellForm.Sc3000, false, true,  "SF-7000 DECK"),
            ["sc3000_clear"]       = new("SC-3000 Clear Carbon",         SKColor.Parse("#3B4252"), SKColor.Parse("#181C24"), SKColor.Parse("#94A3B8"), SKColor.Parse("#0F131A"), SKColor.Parse("#38BDF8"), SKColor.Parse("#22C55E"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#38BDF8"), HardwareShellForm.Sc3000, true,  false, "SC-3000 CLEAR"),
            ["sc3000_storm_aurora"] = new("STORM SC-3000 Aurora",        SKColor.Parse("#0E1526"), SKColor.Parse("#050810"), SKColor.Parse("#06B6D4"), SKColor.Parse("#070B16"), SKColor.Parse("#22D3EE"), SKColor.Parse("#38BDF8"), SKColor.Parse("#ECFEFF"), SKColor.Parse("#22D3EE"), HardwareShellForm.Aurora, false, false, "STORM SC-3000"),
            ["sc3000_storm_matrix"] = new("STORM SC-3000 Matrix",        SKColor.Parse("#091E12"), SKColor.Parse("#040D08"), SKColor.Parse("#22C55E"), SKColor.Parse("#051009"), SKColor.Parse("#4ADE80"), SKColor.Parse("#10B981"), SKColor.Parse("#ECFDF5"), SKColor.Parse("#22C55E"), HardwareShellForm.Aurora, false, false, "STORM SC MATRIX"),
            ["sc3000_storm_gold"]  = new("STORM SC-3000 Amber Gold",     SKColor.Parse("#1F180D"), SKColor.Parse("#0C0904"), SKColor.Parse("#F59E0B"), SKColor.Parse("#120E08"), SKColor.Parse("#FBBF24"), SKColor.Parse("#D97706"), SKColor.Parse("#FEF3C7"), SKColor.Parse("#FBBF24"), HardwareShellForm.Aurora, false, true,  "STORM SC AMBER"),

            // 10. Sega Pico / Beena (10)
            ["pico_classic"]       = new("Sega Pico Blue & Yellow",      SKColor.Parse("#2563EB"), SKColor.Parse("#1E3A8A"), SKColor.Parse("#FACC15"), SKColor.Parse("#141B2E"), SKColor.Parse("#FDE047"), SKColor.Parse("#EF4444"), SKColor.Parse("#FEFCE8"), SKColor.Parse("#22C55E"), HardwareShellForm.Pico,   false, false, "SEGA PICO"),
            ["pico_pink"]          = new("Sega Pico Pastel Pink",        SKColor.Parse("#F472B6"), SKColor.Parse("#DB2777"), SKColor.Parse("#FDE047"), SKColor.Parse("#241120"), SKColor.Parse("#FEF08A"), SKColor.Parse("#38BDF8"), SKColor.Parse("#FDF2F8"), SKColor.Parse("#F472B6"), HardwareShellForm.Pico,   false, false, "SEGA PICO"),
            ["pico_red_jp"]        = new("Kids Computer Pico Red",       SKColor.Parse("#DC2626"), SKColor.Parse("#991B1B"), SKColor.Parse("#FACC15"), SKColor.Parse("#1C0E10"), SKColor.Parse("#FDE047"), SKColor.Parse("#2563EB"), SKColor.Parse("#FEF2F2"), SKColor.Parse("#FACC15"), HardwareShellForm.Pico,   false, false, "KIDS PICO JP"),
            ["pico_teal"]          = new("Sega Pico Sonic Teal",         SKColor.Parse("#0D9488"), SKColor.Parse("#115E59"), SKColor.Parse("#5EEAD4"), SKColor.Parse("#0E1D1D"), SKColor.Parse("#99F6E4"), SKColor.Parse("#FACC15"), SKColor.Parse("#F0FDFA"), SKColor.Parse("#2DD4BF"), HardwareShellForm.Pico,   false, false, "PICO SONIC TEAL"),
            ["pico_beena_white"]   = new("Advanced Pico Beena White",    SKColor.Parse("#F8FAFC"), SKColor.Parse("#CBD5E1"), SKColor.Parse("#38BDF8"), SKColor.Parse("#1E293B"), SKColor.Parse("#38BDF8"), SKColor.Parse("#F472B6"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#22C55E"), HardwareShellForm.Pico,   false, true,  "PICO BEENA"),
            ["pico_beena_blue"]    = new("Advanced Pico Beena Sky Blue", SKColor.Parse("#38BDF8"), SKColor.Parse("#0284C7"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#0F172A"), SKColor.Parse("#BAE6FD"), SKColor.Parse("#F472B6"), SKColor.Parse("#F0F9FF"), SKColor.Parse("#38BDF8"), HardwareShellForm.Pico,   false, false, "PICO BEENA SKY"),
            ["pico_amber"]         = new("Pico Sunny Orange",            SKColor.Parse("#FB923C"), SKColor.Parse("#C2410C"), SKColor.Parse("#FEF08A"), SKColor.Parse("#1E140B"), SKColor.Parse("#FDE047"), SKColor.Parse("#2563EB"), SKColor.Parse("#FFF7ED"), SKColor.Parse("#FACC15"), HardwareShellForm.Pico,   false, false, "PICO SUNNY"),
            ["pico_storm_aurora"]  = new("STORM Pico Aurora",            SKColor.Parse("#0E1526"), SKColor.Parse("#050810"), SKColor.Parse("#A855F7"), SKColor.Parse("#070B16"), SKColor.Parse("#C084FC"), SKColor.Parse("#00E5FF"), SKColor.Parse("#FAF5FF"), SKColor.Parse("#A855F7"), HardwareShellForm.Aurora, false, false, "STORM PICO AURORA"),
            ["pico_storm_candy"]   = new("STORM Pico Bubblegum",         SKColor.Parse("#4A1438"), SKColor.Parse("#1C0615"), SKColor.Parse("#F472B6"), SKColor.Parse("#170813"), SKColor.Parse("#38BDF8"), SKColor.Parse("#F472B6"), SKColor.Parse("#FDF2F8"), SKColor.Parse("#F472B6"), HardwareShellForm.Aurora, false, false, "STORM PICO CANDY"),
            ["pico_storm_cyber"]   = new("STORM Pico Cyber Mint",        SKColor.Parse("#092226"), SKColor.Parse("#040E10"), SKColor.Parse("#2DD4BF"), SKColor.Parse("#061316"), SKColor.Parse("#5EEAD4"), SKColor.Parse("#F59E0B"), SKColor.Parse("#F0FDFA"), SKColor.Parse("#2DD4BF"), HardwareShellForm.Aurora, false, false, "STORM PICO MINT"),

            // 11. Sega Nomad / TeraDrive (10)
            ["nomad_black"]         = new("Sega Nomad Classic Black",      SKColor.Parse("#23252D"), SKColor.Parse("#101218"), SKColor.Parse("#3B82F6"), SKColor.Parse("#11131B"), SKColor.Parse("#60A5FA"), SKColor.Parse("#EF4444"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#22C55E"), HardwareShellForm.Nomad,  false, false, "SEGA NOMAD"),
            ["nomad_smoke"]         = new("Sega Nomad Translucent Smoke", SKColor.Parse("#475569"), SKColor.Parse("#1E293B"), SKColor.Parse("#94A3B8"), SKColor.Parse("#0F172A"), SKColor.Parse("#38BDF8"), SKColor.Parse("#F59E0B"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#38BDF8"), HardwareShellForm.Nomad,  true,  false, "NOMAD SMOKE"),
            ["nomad_blue"]          = new("Sega Nomad Genesis Blue",       SKColor.Parse("#1D4ED8"), SKColor.Parse("#172554"), SKColor.Parse("#93C5FD"), SKColor.Parse("#0F172A"), SKColor.Parse("#DBEAFE"), SKColor.Parse("#EF4444"), SKColor.Parse("#EFF6FF"), SKColor.Parse("#38BDF8"), HardwareShellForm.Nomad,  false, true,  "NOMAD BLUE"),
            ["nomad_teradrive_blk"] = new("Sega TeraDrive Charcoal",       SKColor.Parse("#27272A"), SKColor.Parse("#121215"), SKColor.Parse("#D4AF37"), SKColor.Parse("#0F1014"), SKColor.Parse("#F59E0B"), SKColor.Parse("#3B82F6"), SKColor.Parse("#F4F4F5"), SKColor.Parse("#22C55E"), HardwareShellForm.GenesisModel1, false, true, "TERADRIVE"),
            ["nomad_teradrive_wht"] = new("Sega TeraDrive Ivory",          SKColor.Parse("#F1F5F9"), SKColor.Parse("#CBD5E1"), SKColor.Parse("#334155"), SKColor.Parse("#1E293B"), SKColor.Parse("#2563EB"), SKColor.Parse("#EF4444"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#22C55E"), HardwareShellForm.GenesisModel1, false, false, "TERADRIVE IVORY"),
            ["nomad_megajet"]       = new("Sega Mega Jet",                 SKColor.Parse("#1F232D"), SKColor.Parse("#0D0F14"), SKColor.Parse("#EF4444"), SKColor.Parse("#11131A"), SKColor.Parse("#F87171"), SKColor.Parse("#3B82F6"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#EF4444"), HardwareShellForm.Nomad,  false, false, "SEGA MEGA JET"),
            ["nomad_clear_purple"]  = new("Sega Nomad Clear Violet",       SKColor.Parse("#7C3AED"), SKColor.Parse("#3B0764"), SKColor.Parse("#C4B5FD"), SKColor.Parse("#140B24"), SKColor.Parse("#DDD6FE"), SKColor.Parse("#00E5FF"), SKColor.Parse("#FAF5FF"), SKColor.Parse("#A855F7"), HardwareShellForm.Nomad,  true,  false, "NOMAD VIOLET"),
            ["nomad_storm_aurora"]  = new("STORM Nomad Aurora",            SKColor.Parse("#0E1526"), SKColor.Parse("#050810"), SKColor.Parse("#00E5FF"), SKColor.Parse("#070B16"), SKColor.Parse("#00E5FF"), SKColor.Parse("#22C55E"), SKColor.Parse("#E0F2FE"), SKColor.Parse("#00E5FF"), HardwareShellForm.Aurora, false, false, "STORM NOMAD"),
            ["nomad_storm_gold"]    = new("STORM Nomad Obsidian Gold",     SKColor.Parse("#1B1917"), SKColor.Parse("#0A0908"), SKColor.Parse("#F59E0B"), SKColor.Parse("#110E09"), SKColor.Parse("#FBBF24"), SKColor.Parse("#D97706"), SKColor.Parse("#FEF3C7"), SKColor.Parse("#FBBF24"), HardwareShellForm.Aurora, false, true,  "STORM NOMAD GOLD"),
            ["nomad_storm_neon"]    = new("STORM Nomad Neon Pulse",           SKColor.Parse("#064E3B"), SKColor.Parse("#022C22"), SKColor.Parse("#34D399"), SKColor.Parse("#041914"), SKColor.Parse("#6EE7B7"), SKColor.Parse("#38BDF8"), SKColor.Parse("#ECFDF5"), SKColor.Parse("#34D399"), HardwareShellForm.Aurora, false, false, "STORM NOMAD EMERALD"),

            // 12. Sega Arcade (10)
            ["arc_megatech"]       = new("Sega Mega-Tech Cabinet",         SKColor.Parse("#1E222E"), SKColor.Parse("#0D1017"), SKColor.Parse("#FACC15"), SKColor.Parse("#10131C"), SKColor.Parse("#FACC15"), SKColor.Parse("#EF4444"), SKColor.Parse("#FEFCE8"), SKColor.Parse("#22C55E"), HardwareShellForm.MegaTech, false, true,  "MEGA-TECH"),
            ["arc_megaplay"]       = new("Sega Mega Play Cabinet",         SKColor.Parse("#1D4ED8"), SKColor.Parse("#172554"), SKColor.Parse("#38BDF8"), SKColor.Parse("#0F172A"), SKColor.Parse("#7DD3FC"), SKColor.Parse("#FACC15"), SKColor.Parse("#EFF6FF"), SKColor.Parse("#38BDF8"), HardwareShellForm.MegaTech, false, true,  "MEGA PLAY"),
            ["arc_system_e"]       = new("Sega System E Arcade",           SKColor.Parse("#334155"), SKColor.Parse("#1E293B"), SKColor.Parse("#EF4444"), SKColor.Parse("#0F172A"), SKColor.Parse("#F87171"), SKColor.Parse("#CBD5E1"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#EF4444"), HardwareShellForm.MegaTech, false, false, "SYSTEM E"),
            ["arc_system_c2"]      = new("Sega System C-2 Cabinet",        SKColor.Parse("#27272A"), SKColor.Parse("#121215"), SKColor.Parse("#10B981"), SKColor.Parse("#0F1512"), SKColor.Parse("#34D399"), SKColor.Parse("#FACC15"), SKColor.Parse("#ECFDF5"), SKColor.Parse("#10B981"), HardwareShellForm.MegaTech, false, false, "SYSTEM C-2"),
            ["arc_astro_city"]     = new("Sega Astro City Candy",          SKColor.Parse("#F1F5F9"), SKColor.Parse("#CBD5E1"), SKColor.Parse("#22C55E"), SKColor.Parse("#1E293B"), SKColor.Parse("#4ADE80"), SKColor.Parse("#EC4899"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#22C55E"), HardwareShellForm.MegaTech, false, true,  "ASTRO CITY"),
            ["arc_blast_city"]     = new("Sega Blast City White",          SKColor.Parse("#E2E8F0"), SKColor.Parse("#94A3B8"), SKColor.Parse("#2563EB"), SKColor.Parse("#1E293B"), SKColor.Parse("#3B82F6"), SKColor.Parse("#FACC15"), SKColor.Parse("#EFF6FF"), SKColor.Parse("#3B82F6"), HardwareShellForm.MegaTech, false, true,  "BLAST CITY"),
            ["arc_new_astro"]      = new("New Astro City Pink",             SKColor.Parse("#475569"), SKColor.Parse("#1E293B"), SKColor.Parse("#F59E0B"), SKColor.Parse("#0F172A"), SKColor.Parse("#FBBF24"), SKColor.Parse("#38BDF8"), SKColor.Parse("#FEF3C7"), SKColor.Parse("#F59E0B"), HardwareShellForm.MegaTech, true,  false, "ARCADE SMOKE"),
            ["arc_storm_aurora"]   = new("STORM Arcade Aurora",            SKColor.Parse("#0E1526"), SKColor.Parse("#050810"), SKColor.Parse("#FACC15"), SKColor.Parse("#070B16"), SKColor.Parse("#FDE047"), SKColor.Parse("#EF4444"), SKColor.Parse("#FEFCE8"), SKColor.Parse("#FACC15"), HardwareShellForm.Aurora,   false, false, "STORM ARCADE AURORA"),
            ["arc_storm_amber"]    = new("STORM Arcade Amber CRT",             SKColor.Parse("#180D2B"), SKColor.Parse("#080412"), SKColor.Parse("#FF2E93"), SKColor.Parse("#0B0616"), SKColor.Parse("#00F5D4"), SKColor.Parse("#FF2E93"), SKColor.Parse("#FCE7F3"), SKColor.Parse("#00F5D4"), HardwareShellForm.Aurora,   false, false, "STORM ARCADE CYBER"),
            ["arc_storm_crimson"]  = new("STORM Arcade Crimson",           SKColor.Parse("#7F1D1D"), SKColor.Parse("#2B0909"), SKColor.Parse("#F87171"), SKColor.Parse("#140808"), SKColor.Parse("#FCA5A5"), SKColor.Parse("#D4AF37"), SKColor.Parse("#FEF2F2"), SKColor.Parse("#EF4444"), HardwareShellForm.Aurora,   false, true,  "STORM ARCADE RED"),
        };

    public static ConsoleSkinPalette GetPaletteByKey(string? key)
    {
        if (string.IsNullOrWhiteSpace(key) || string.Equals(key, "none", StringComparison.OrdinalIgnoreCase))
            return s_nonePalette;
        return s_palettes.TryGetValue(key.Trim(), out var pal) ? pal : s_nonePalette;
    }

    public static bool IsSkinNone(StormPlatform platform, GbcaAppSettings settings)
    {
        if (!settings.ConsoleSkinEnabled) return true;
        string key = settings.GetSkinKey(platform);
        return string.IsNullOrWhiteSpace(key) || string.Equals(key, "none", StringComparison.OrdinalIgnoreCase);
    }

    public static bool ShouldHideSkinForScreen(StormPlatform platform, GbcaAppSettings settings)
    {
        if (IsSkinNone(platform, settings)) return true;
        var sr = settings.GetOverlayProfileForPlatform(platform).ScreenRect;
        if (sr == null) return false;
        if (sr.ScreenPreset == 2) return true;
        if (!sr.HideSkinInFullscreen) return false;
        if (StormMegaUiState.Instance.IsFullscreen) return true;
        if (sr.UseCustom && (sr.WidthFraction >= 0.94f || sr.HeightFraction >= 0.92f)) return true;
        return false;
    }

    public static ConsoleSkinPalette ResolvePalette(StormPlatform platform, GbcaAppSettings settings)
    {
        if (!settings.ConsoleSkinEnabled) return s_nonePalette;
        return GetPaletteByKey(settings.GetSkinKey(platform));
    }

    public static Rect ComputeScreenViewport(
        double width,
        double height,
        int nativeW,
        int nativeH,
        StormPlatform platform,
        GbcaAppSettings settings)
    {
        var overlay = settings.GetOverlayProfileForPlatform(platform);
        var custom = overlay.ScreenRect;
        bool rotated = custom != null && (custom.RotationDeg == 90 || custom.RotationDeg == 270);
        double srcW = Math.Max(1, rotated ? nativeH : nativeW);
        double srcH = Math.Max(1, rotated ? nativeW : nativeH);
        double aspect = srcW / srcH;

        int preset = custom?.ScreenPreset ?? 0;

        if (custom != null && (custom.UseCustom || preset == 4))
        {
            double boxW = Math.Max(80, width * Math.Clamp(custom.WidthFraction, 0.25f, 1.0f));
            double boxH = Math.Max(64, height * Math.Clamp(custom.HeightFraction, 0.20f, 1.0f));
            double cDrawW, cDrawH;
            if (settings.ScaleMode == GbcaScaleMode.StretchFill)
            {
                cDrawW = boxW; cDrawH = boxH;
            }
            else if (settings.ScaleMode == GbcaScaleMode.IntegerPixelPerfect)
            {
                int k = Math.Max(1, (int)Math.Floor(Math.Min(boxW / srcW, boxH / srcH)));
                cDrawW = Math.Min(boxW, srcW * k);
                cDrawH = Math.Min(boxH, srcH * k);
            }
            else if (boxW / boxH > aspect)
            {
                cDrawH = boxH; cDrawW = cDrawH * aspect;
            }
            else
            {
                cDrawW = boxW; cDrawH = cDrawW / aspect;
            }
            double cx = width * Math.Clamp(custom.CenterX, 0.10f, 0.90f);
            double cy = height * Math.Clamp(custom.CenterY, 0.10f, 0.90f);
            double left = Math.Clamp(cx - cDrawW * 0.5, 0, Math.Max(0, width - cDrawW));
            double top = Math.Clamp(cy - cDrawH * 0.5, 0, Math.Max(0, height - cDrawH));
            return new Rect(Math.Round(left), Math.Round(top), Math.Round(cDrawW), Math.Round(cDrawH));
        }

        if (preset == 2) return new Rect(0, 0, Math.Round(width), Math.Round(height));

        if (preset == 1)
        {
            double mW, mH;
            if (width / height > aspect) { mH = height; mW = mH * aspect; }
            else { mW = width; mH = mW / aspect; }
            return new Rect(Math.Round((width - mW) * 0.5), Math.Round((height - mH) * 0.5), Math.Round(mW), Math.Round(mH));
        }

        if (preset == 3)
        {
            int k = Math.Max(1, (int)Math.Floor(Math.Min(width / srcW, height / srcH)));
            double pW = Math.Min(width, srcW * k);
            double pH = Math.Min(height, srcH * k);
            return new Rect(Math.Round((width - pW) * 0.5), Math.Round((height - pH) * 0.5), Math.Round(pW), Math.Round(pH));
        }

        bool none = IsSkinNone(platform, settings);
        bool hasBezel = overlay.BezelTheme != SystemBezelTheme.None;
        double deckReserve = overlay.ShowControlsDeck ? Math.Clamp(height * 0.25 * Math.Clamp(overlay.Scale, 0.7f, 1.4f), 104, 195) : 14;

        double padX = !none
            ? Math.Clamp(width * 0.08, 28, 120)
            : (hasBezel ? Math.Clamp(width * 0.14, 72, 220) : Math.Clamp(width * 0.06, 28, 110));
        double padTop = !none
            ? Math.Clamp(height * 0.055, 22, 54)
            : (hasBezel && width <= height ? Math.Clamp(height * 0.085, 36, 72) : 14);
        double padBottom = none ? (overlay.ShowControlsDeck ? deckReserve : (hasBezel ? Math.Clamp(height * 0.04, 14, 36) : 12)) : Math.Max(deckReserve, 46);

        double availW = Math.Max(80, width - padX * 2);
        double availH = Math.Max(64, height - padTop - padBottom);

        double drawW, drawH;
        if (settings.ScaleMode == GbcaScaleMode.StretchFill && none)
        {
            drawW = availW; drawH = availH;
        }
        else if (settings.ScaleMode == GbcaScaleMode.IntegerPixelPerfect)
        {
            int k = Math.Max(1, (int)Math.Floor(Math.Min(availW / srcW, availH / srcH)));
            drawW = Math.Min(availW, srcW * k);
            drawH = Math.Min(availH, srcH * k);
        }
        else if (availW / availH > aspect)
        {
            drawH = availH; drawW = drawH * aspect;
        }
        else
        {
            drawW = availW; drawH = drawW / aspect;
        }

        double x = Math.Round((width - drawW) * 0.5);
        double y = Math.Round(padTop + (availH - drawH) * 0.5);
        return new Rect(x, y, Math.Round(drawW), Math.Round(drawH));
    }

    public static WriteableBitmap RenderChassisBitmap(
        int width,
        int height,
        Rect screenRect,
        StormPlatform platform,
        ConsoleSkinPalette palette,
        bool nightDimming)
    {
        int w = Math.Max(64, width);
        int h = Math.Max(64, height);
        var wb = new WriteableBitmap(new PixelSize(w, h), new Vector(96, 96), PixelFormat.Bgra8888, AlphaFormat.Premul);

        using var locked = wb.Lock();
        var info = new SKImageInfo(w, h, SKColorType.Bgra8888, SKAlphaType.Premul);
        using var surface = SKSurface.Create(info, locked.Address, locked.RowBytes);
        var canvas = surface.Canvas;
        canvas.Clear(SKColors.Transparent);

        DrawChassis(canvas, w, h, screenRect, platform, palette, nightDimming, isPreview: false);
        canvas.Flush();
        return wb;
    }

    public static WriteableBitmap RenderPreviewBitmap(
        int width,
        int height,
        StormPlatform platform,
        ConsoleSkinPalette palette)
    {
        var wb = new WriteableBitmap(new PixelSize(width, height), new Vector(96, 96), PixelFormat.Bgra8888, AlphaFormat.Premul);
        using var locked = wb.Lock();
        var info = new SKImageInfo(width, height, SKColorType.Bgra8888, SKAlphaType.Premul);
        using var surface = SKSurface.Create(info, locked.Address, locked.RowBytes);
        var canvas = surface.Canvas;
        canvas.Clear(SKColor.Parse("#0B0D16"));

        bool isWide = palette.Form is HardwareShellForm.GameGear or HardwareShellForm.Nomad or HardwareShellForm.Sc3000;
        double padX = isWide ? width * 0.16 : width * 0.20;
        double padY = height * 0.16;
        var screenRect = new Rect(padX, padY, width - padX * 2, height - padY * 2.35);
        DrawChassis(canvas, width, height, screenRect, platform, palette, nightDimming: false, isPreview: true);
        canvas.Flush();
        return wb;
    }

    private static void DrawChassis(
        SKCanvas canvas,
        int w,
        int h,
        Rect screenRect,
        StormPlatform platform,
        ConsoleSkinPalette p,
        bool nightDimming,
        bool isPreview)
    {
        if (p.DisplayName == "None")
        {
            if (isPreview)
            {
                using var nonePaint = new SKPaint { Color = SKColor.Parse("#334155"), Style = SKPaintStyle.Stroke, StrokeWidth = 2, IsAntialias = true };
                canvas.DrawRoundRect(new SKRoundRect(new SKRect(12, 12, w - 12, h - 12), 10), nonePaint);
                using var txtFont = new SKFont(SKTypeface.Default, 11.5f);
                using var txtPaint = new SKPaint { Color = SKColor.Parse("#E2E8F0"), IsAntialias = true };
                canvas.DrawText(GbcaLoc.T("SkinNoneUpper"), w * 0.5f, h * 0.54f, SKTextAlign.Center, txtFont, txtPaint);
            }
            return;
        }

        float sx = (float)screenRect.X;
        float sy = (float)screenRect.Y;
        float sw = (float)screenRect.Width;
        float sh = (float)screenRect.Height;

        float margin = isPreview ? 6f : 12f;
        float bezelPadX = isPreview ? 11f : Math.Clamp(sw * 0.082f, 18f, 48f);
        float bezelPadTop = isPreview ? 9f : Math.Clamp(sh * 0.072f, 14f, 34f);
        float bezelPadBottom = isPreview ? 13f : Math.Clamp(sh * 0.105f, 22f, 42f);

        float extraSide = p.Form switch
        {
            HardwareShellForm.GameGear or HardwareShellForm.Nomad => isPreview ? 15f : 44f,
            HardwareShellForm.Sc3000 or HardwareShellForm.WonderMega => isPreview ? 13f : 36f,
            HardwareShellForm.MegaTech => isPreview ? 10f : 30f,
            _ => isPreview ? 8f : 26f,
        };
        float shellLeft = Math.Max(margin, sx - bezelPadX - extraSide);
        float shellTop = Math.Max(margin, sy - bezelPadTop - (isPreview ? 5f : 16f));
        float shellRight = Math.Min(w - margin, sx + sw + bezelPadX + extraSide);
        float shellBottom = Math.Min(h - margin, sy + sh + bezelPadBottom + (isPreview ? 16f : 28f));

        float rCorner = p.Form switch
        {
            HardwareShellForm.GameGear or HardwareShellForm.Nomad => 28f,
            HardwareShellForm.Pico or HardwareShellForm.WonderMega => 22f,
            HardwareShellForm.Sega32X => 24f,
            HardwareShellForm.MasterSystem or HardwareShellForm.Sc3000 => 12f,
            _ => 18f,
        };

        var shellRect = new SKRect(shellLeft, shellTop, shellRight, shellBottom);
        var shellRr = new SKRoundRect(shellRect, rCorner, rCorner);

        // 1. 3D Drop Shadow
        using (var shadowPaint = new SKPaint
        {
            Color = new SKColor(0, 0, 0, 155),
            MaskFilter = SKMaskFilter.CreateBlur(SKBlurStyle.Normal, isPreview ? 4f : 14f),
            IsAntialias = true
        })
        {
            var shRect = shellRect;
            shRect.Offset(0, isPreview ? 2.5f : 8f);
            canvas.DrawRoundRect(new SKRoundRect(shRect, rCorner, rCorner), shadowPaint);
        }

        // 2. Main 3D Metallic / Molded Plastic Shell Body
        using (var bodyPaint = new SKPaint
        {
            IsAntialias = true,
            Shader = SKShader.CreateLinearGradient(
                new SKPoint(shellLeft, shellTop),
                new SKPoint(shellRight, shellBottom),
                p.IsMetallic ? new SKColor[] { p.BodyTop, MixColor(p.BodyTop, SKColors.White, 0.20f), p.BodyBottom } : new SKColor[] { p.BodyTop, p.BodyBottom },
                null,
                SKShaderTileMode.Clamp)
        })
        {
            canvas.DrawRoundRect(shellRr, bodyPaint);
        }

        // 3. Translucent shell PCB internals
        if (p.IsTranslucent)
        {
            canvas.Save();
            canvas.ClipRoundRect(shellRr, SKClipOperation.Intersect, true);
            using var pcbFill = new SKPaint { Color = new SKColor(18, 88, 60, 72), IsAntialias = true };
            canvas.DrawRect(new SKRect(shellLeft + 6, shellTop + 6, shellRight - 6, shellBottom - 6), pcbFill);
            using var tracePaint = new SKPaint { Color = new SKColor(235, 198, 92, 85), Style = SKPaintStyle.Stroke, StrokeWidth = isPreview ? 0.9f : 1.5f, IsAntialias = true };
            float step = isPreview ? 12f : 24f;
            for (float tx = shellLeft + 10; tx < shellRight - 10; tx += step)
            {
                canvas.DrawLine(tx, shellTop + 5, tx + 6, shellTop + (isPreview ? 14 : 26), tracePaint);
                canvas.DrawLine(tx, shellBottom - 5, tx - 5, shellBottom - (isPreview ? 12 : 22), tracePaint);
            }
            using var chipPaint = new SKPaint { Color = new SKColor(12, 16, 22, 105), IsAntialias = true };
            float chipSz = isPreview ? 11f : 24f;
            canvas.DrawRoundRect(new SKRoundRect(new SKRect(shellLeft + 10, shellBottom - chipSz - 6, shellLeft + 10 + chipSz, shellBottom - 6), 2f), chipPaint);
            canvas.Restore();
        }

        // 4. Form-Factor Authentic Sega Hardware Details
        if (p.Form is HardwareShellForm.GenesisModel1 or HardwareShellForm.MegaDriveRing)
        {
            // Signature circular ring groove around screen deck
            float ringR = Math.Min(shellRect.Width, shellRect.Height) * 0.46f;
            using var ringPaint = new SKPaint { Color = p.BezelOuter.WithAlpha(105), Style = SKPaintStyle.Stroke, StrokeWidth = isPreview ? 1.5f : 3.2f, IsAntialias = true };
            canvas.DrawCircle(shellRect.MidX, shellRect.MidY, ringR, ringPaint);
            // Volume slider channel on left
            float slX = shellLeft + (isPreview ? 6f : 14f);
            using var slPaint = new SKPaint { Color = p.AccentColor.WithAlpha(160), StrokeWidth = isPreview ? 1.4f : 2.6f, IsAntialias = true };
            canvas.DrawLine(slX, shellTop + 18, slX, shellBottom - 18, slPaint);
        }
        else if (p.Form is HardwareShellForm.SegaCdFront or HardwareShellForm.SegaCdX or HardwareShellForm.WonderMega)
        {
            // CD disc tray / lid seam line + access LED
            float discY = shellBottom - (isPreview ? 8f : 15f);
            using var seamPaint = new SKPaint { Color = p.AccentColor.WithAlpha(135), StrokeWidth = isPreview ? 1.2f : 2.2f, IsAntialias = true };
            canvas.DrawLine(shellLeft + 14, discY, shellRight - 14, discY, seamPaint);
        }
        else if (p.Form == HardwareShellForm.Sega32X)
        {
            // Dual mushroom top ribs
            using var ribPaint = new SKPaint { Color = p.AccentColor.WithAlpha(115), StrokeWidth = isPreview ? 1.4f : 2.8f, IsAntialias = true };
            canvas.DrawLine(shellLeft + 16, shellTop + (isPreview ? 4 : 8), shellRight - 16, shellTop + (isPreview ? 4 : 8), ribPaint);
        }
        else if (p.Form is HardwareShellForm.MasterSystem or HardwareShellForm.MarkIII)
        {
            // Red/blue grid stripes across top bezel deck
            using var gPaint = new SKPaint { Color = p.AccentColor.WithAlpha(140), StrokeWidth = isPreview ? 1.1f : 2.0f, IsAntialias = true };
            float gy = shellTop + (isPreview ? 4f : 9f);
            canvas.DrawLine(shellLeft + 12, gy, shellRight - 12, gy, gPaint);
            canvas.DrawLine(shellLeft + 12, gy + (isPreview ? 2.5f : 5f), shellRight - 12, gy + (isPreview ? 2.5f : 5f), gPaint);
        }
        else if (p.Form == HardwareShellForm.MegaTech)
        {
            // Arcade marquee strip across top
            using var mq = new SKPaint { Color = p.AccentColor.WithAlpha(180), IsAntialias = true };
            canvas.DrawRoundRect(new SKRoundRect(new SKRect(shellLeft + 14, shellTop + 3, shellRight - 14, shellTop + (isPreview ? 7 : 14)), 4f), mq);
        }

        // 5. Outer 3D Bevel Rim
        using (var rimPaint = new SKPaint
        {
            Style = SKPaintStyle.Stroke,
            StrokeWidth = p.IsNeon ? 2.2f : 1.5f,
            IsAntialias = true,
            Color = p.IsNeon ? p.AccentColor : new SKColor(255, 255, 255, 115)
        })
        {
            var inset = shellRect;
            inset.Inflate(-1.5f, -1.5f);
            canvas.DrawRoundRect(new SKRoundRect(inset, Math.Max(4, rCorner - 1), Math.Max(4, rCorner - 1)), rimPaint);
        }

        // 6. Recessed Screen Lens Bezel
        var bezelRect = new SKRect(sx - bezelPadX, sy - bezelPadTop, sx + sw + bezelPadX, sy + sh + bezelPadBottom);
        var bezelRr = new SKRoundRect(bezelRect, 12f, 12f);

        using (var bezelPaint = new SKPaint { Color = p.BezelInner, IsAntialias = true })
            canvas.DrawRoundRect(bezelRr, bezelPaint);
        using (var bezelRim = new SKPaint
        {
            Color = p.IsNeon ? p.AccentColor : p.BezelOuter,
            Style = SKPaintStyle.Stroke,
            StrokeWidth = p.IsNeon ? 2.2f : 1.6f,
            IsAntialias = true
        })
            canvas.DrawRoundRect(bezelRr, bezelRim);

        // 7. Power LED (+ Access LED on Sega CD)
        float ledX = bezelRect.Left + (isPreview ? 6f : 14f);
        float ledY = bezelRect.Top + bezelRect.Height * 0.34f;
        SKColor ledCol = nightDimming ? p.PowerLedColor.WithAlpha(110) : p.PowerLedColor;
        using (var glowPaint = new SKPaint
        {
            Color = ledCol.WithAlpha(nightDimming ? (byte)55 : (byte)165),
            MaskFilter = SKMaskFilter.CreateBlur(SKBlurStyle.Normal, isPreview ? 2.5f : 6.5f),
            IsAntialias = true
        })
            canvas.DrawCircle(ledX, ledY, isPreview ? 3.2f : 6.5f, glowPaint);
        using (var ledCore = new SKPaint { Color = ledCol, IsAntialias = true })
            canvas.DrawCircle(ledX, ledY, isPreview ? 1.6f : 3.1f, ledCore);

        if (p.Form is HardwareShellForm.SegaCdFront or HardwareShellForm.SegaCdX or HardwareShellForm.WonderMega)
        {
            using var accessLed = new SKPaint { Color = SKColor.Parse("#EF4444").WithAlpha(185), IsAntialias = true };
            canvas.DrawCircle(ledX, ledY + (isPreview ? 5.5f : 11f), isPreview ? 1.4f : 2.6f, accessLed);
        }

        // 8. Brand Title inside Bottom Bezel
        float brandSize = isPreview ? 6.6f : Math.Clamp(bezelPadBottom * 0.42f, 10.5f, 15.5f);
        float brandY = bezelRect.Bottom - (isPreview ? 3.5f : bezelPadBottom * 0.28f);
        using (var brandTypeface = SKTypeface.FromFamilyName("Segoe UI", SKFontStyleWeight.Bold, SKFontStyleWidth.Normal, SKFontStyleSlant.Italic))
        using (var brandFont = new SKFont(brandTypeface, brandSize))
        using (var brandPaint = new SKPaint { Color = p.TextColor, IsAntialias = true })
        {
            canvas.DrawText(p.BrandTitle, bezelRect.MidX, brandY, SKTextAlign.Center, brandFont, brandPaint);
        }

        // 9. LCD Viewport Cutout / Preview Screen
        var lcdRect = new SKRect(sx, sy, sx + sw, sy + sh);
        if (isPreview)
        {
            using var lcdFill = new SKPaint
            {
                Shader = SKShader.CreateLinearGradient(
                    new SKPoint(lcdRect.Left, lcdRect.Top),
                    new SKPoint(lcdRect.Right, lcdRect.Bottom),
                    [SKColor.Parse("#162A4A"), SKColor.Parse("#0B1220")],
                    null,
                    SKShaderTileMode.Clamp),
                IsAntialias = true
            };
            canvas.DrawRect(lcdRect, lcdFill);
            using var dotFont = new SKFont(SKTypeface.Default, 8.2f);
            using var dotPaint = new SKPaint { Color = p.AccentColor, IsAntialias = true };
            string platCode = platform switch
            {
                StormPlatform.Genesis => "GENESIS",
                StormPlatform.MegaDrive => "MD",
                StormPlatform.SegaCd => "SEGA CD",
                StormPlatform.Sega32X => "32X",
                StormPlatform.MasterSystem => "SMS",
                StormPlatform.MarkIII => "MK-III",
                StormPlatform.GameGear => "GG",
                StormPlatform.Sg1000 => "SG-1000",
                StormPlatform.Sc3000 => "SC-3000",
                StormPlatform.Pico => "PICO",
                StormPlatform.Nomad => "NOMAD",
                StormPlatform.SegaArcade => "ARCADE",
                _ => "MEGA",
            };
            canvas.DrawText(platCode, lcdRect.MidX, lcdRect.MidY + 3f, SKTextAlign.Center, dotFont, dotPaint);
        }
        else
        {
            using var lcdCutout = new SKPaint { Color = SKColor.Parse("#05060A"), IsAntialias = false };
            canvas.DrawRect(lcdRect, lcdCutout);
        }

        // 10. Cooling / Speaker Grille Vents
        if (!isPreview)
        {
            using var spPaint = new SKPaint { Color = new SKColor(0, 0, 0, 145), StrokeWidth = 2.6f, StrokeCap = SKStrokeCap.Round, IsAntialias = true };
            float spX = shellRight - 54f;
            float spY = shellBottom - 22f;
            for (int i = 0; i < 6; i++)
            {
                float ox = i * 7.2f;
                canvas.DrawLine(spX + ox, spY, spX + ox + 5f, spY + 12f, spPaint);
            }
        }

        // 11. Night Dimming Veil
        if (nightDimming && !isPreview)
        {
            using var dimPaint = new SKPaint { Color = new SKColor(4, 6, 12, 105), IsAntialias = true };
            canvas.DrawRoundRect(shellRr, dimPaint);
        }
    }

    private static SKColor MixColor(SKColor a, SKColor b, float t) => new(
        (byte)(a.Red + (b.Red - a.Red) * t),
        (byte)(a.Green + (b.Green - a.Green) * t),
        (byte)(a.Blue + (b.Blue - a.Blue) * t),
        a.Alpha);
}
