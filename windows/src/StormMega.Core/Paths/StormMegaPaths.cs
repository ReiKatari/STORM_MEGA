// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

namespace StormMega.Core.Paths;

/// <summary>
/// Resolves user data directories for STORM MEGA (%APPDATA%\STORM_MEGA or portable mode).
/// </summary>
public static class StormMegaPaths
{
    private const string AppFolderName = "STORM_MEGA";
    private const string PortableMarkerFileName = "portable.txt";

    private static readonly Lazy<string> s_rootDirectory = new(ResolveRootDirectory);

    public static string RootDirectory => s_rootDirectory.Value;
    public static string SettingsFilePath => Path.Combine(RootDirectory, "settings.json");

    public static string RomsDirectory => Path.Combine(RootDirectory, "roms");
    public static string SavesDirectory => Path.Combine(RootDirectory, "saves");
    public static string StatesDirectory => Path.Combine(RootDirectory, "states");
    public static string BiosDirectory => Path.Combine(RootDirectory, "bios");
    public static string PatchesDirectory => Path.Combine(RootDirectory, "patches");
    public static string CheatsDirectory => Path.Combine(RootDirectory, "cheats");
    public static string ConfigDirectory => Path.Combine(RootDirectory, "config");
    public static string CacheDirectory => Path.Combine(RootDirectory, "cache");
    public static string CoversDirectory => Path.Combine(CacheDirectory, "covers");
    public static string ScreenshotsDirectory => Path.Combine(RootDirectory, "screenshots");
    public static string LogsDirectory => Path.Combine(RootDirectory, "logs");

    public static string RetroAchievementsQueuePath => Path.Combine(ConfigDirectory, "ra_offline_queue.json");
    public static string LibraryCachePath => Path.Combine(CacheDirectory, "rom_library.json");

    public static void EnsureDirectories()
    {
        try
        {
            Directory.CreateDirectory(RootDirectory);
            Directory.CreateDirectory(RomsDirectory);
            Directory.CreateDirectory(SavesDirectory);
            Directory.CreateDirectory(StatesDirectory);
            Directory.CreateDirectory(BiosDirectory);
            Directory.CreateDirectory(PatchesDirectory);
            Directory.CreateDirectory(CheatsDirectory);
            Directory.CreateDirectory(ConfigDirectory);
            Directory.CreateDirectory(CacheDirectory);
            Directory.CreateDirectory(CoversDirectory);
            Directory.CreateDirectory(ScreenshotsDirectory);
            Directory.CreateDirectory(LogsDirectory);
            EnsureBundledBiosCopied();
        }
        catch (Exception ex)
        {
            Console.Error.WriteLine($"[StormMegaPaths] Warning: Failed to create directories: {ex.Message}");
        }
    }

    public static void EnsureBundledBiosCopied()
    {
        try
        {
            Directory.CreateDirectory(BiosDirectory);
            string bundledDir = Path.Combine(AppContext.BaseDirectory, "assets", "bios");
            if (!Directory.Exists(bundledDir)) return;
            foreach (string srcFile in Directory.EnumerateFiles(bundledDir, "*", SearchOption.AllDirectories))
            {
                string relPath = Path.GetRelativePath(bundledDir, srcFile);
                string dstFile = Path.Combine(BiosDirectory, relPath);
                string? dstParent = Path.GetDirectoryName(dstFile);
                if (!string.IsNullOrWhiteSpace(dstParent)) Directory.CreateDirectory(dstParent);
                if (!File.Exists(dstFile) || new FileInfo(dstFile).Length == 0)
                {
                    File.Copy(srcFile, dstFile, overwrite: true);
                }
            }
        }
        catch (Exception ex)
        {
            Console.Error.WriteLine($"[StormMegaPaths] Warning: Failed copying bundled BIOS files: {ex.Message}");
        }
    }

    public static string GetSaveFilePath(string romPathOrKey)
    {
        string safe = SanitizeFileKey(Path.GetFileNameWithoutExtension(romPathOrKey));
        return Path.Combine(SavesDirectory, $"{safe}.sav");
    }

    public static string GetSaveStateFilePath(string romPathOrKey, int slotIndex)
    {
        string safe = SanitizeFileKey(Path.GetFileNameWithoutExtension(romPathOrKey));
        return Path.Combine(StatesDirectory, $"{safe}.st{slotIndex}");
    }

    public static string GetSaveStateThumbnailPath(string romPathOrKey, int slotIndex)
    {
        string safe = SanitizeFileKey(Path.GetFileNameWithoutExtension(romPathOrKey));
        return Path.Combine(StatesDirectory, $"{safe}.st{slotIndex}.png");
    }

    public static string GetCheatsFilePath(string romKey)
    {
        string safe = SanitizeFileKey(romKey);
        return Path.Combine(CheatsDirectory, $"{safe}.json");
    }

    public static string SanitizeFileKey(string raw)
    {
        if (string.IsNullOrWhiteSpace(raw)) return "STORM_ROM";
        char[] invalid = Path.GetInvalidFileNameChars();
        var chars = raw.Trim().ToCharArray();
        for (int i = 0; i < chars.Length; i++)
        {
            if (Array.IndexOf(invalid, chars[i]) >= 0) chars[i] = '_';
        }
        return new string(chars);
    }

    public static IReadOnlyList<string> DiscoverRomDirectories()
    {
        var discovered = new List<string> { RomsDirectory };

        if (OperatingSystem.IsWindows())
        {
            string userProfile = Environment.GetFolderPath(Environment.SpecialFolder.UserProfile);
            string documents = Environment.GetFolderPath(Environment.SpecialFolder.MyDocuments);
            string downloads = Path.Combine(userProfile, "Downloads");

            string[] candidates =
            [
                Path.Combine(downloads, "Sega Genesis"),
                Path.Combine(downloads, "Sega Mega Drive"),
                Path.Combine(downloads, "Sega CD"),
                Path.Combine(downloads, "Sega 32X"),
                Path.Combine(downloads, "Sega Master System"),
                Path.Combine(downloads, "Sega Mark III"),
                Path.Combine(downloads, "Sega Game Gear"),
                Path.Combine(downloads, "Sega SG-1000"),
                Path.Combine(downloads, "Sega SC-3000"),
                Path.Combine(downloads, "Sega Pico"),
                Path.Combine(downloads, "Sega Nomad"),
                Path.Combine(downloads, "Sega Arcade"),
                Path.Combine(documents, "ROMs", "Genesis"),
                Path.Combine(documents, "ROMs", "MegaDrive"),
                Path.Combine(documents, "ROMs", "SegaCD"),
                Path.Combine(documents, "ROMs", "MasterSystem"),
                Path.Combine(documents, "ROMs", "GameGear"),
                Path.Combine(userProfile, "Emulation", "roms", "genesis"),
                Path.Combine(userProfile, "Emulation", "roms", "megadrive"),
                Path.Combine(userProfile, "Emulation", "roms", "segacd"),
                Path.Combine(userProfile, "Emulation", "roms", "sega32x"),
                Path.Combine(userProfile, "Emulation", "roms", "mastersystem"),
                Path.Combine(userProfile, "Emulation", "roms", "gamegear"),
                @"D:\ROMs\Genesis",
                @"D:\ROMs\MegaDrive",
                @"D:\ROMs\SegaCD",
                @"E:\ROMs\Genesis",
                @"F:\ROMs\Genesis"
            ];

            foreach (string candidate in candidates)
            {
                if (Directory.Exists(candidate) && !discovered.Contains(candidate, StringComparer.OrdinalIgnoreCase))
                {
                    discovered.Add(candidate);
                }
            }
        }

        return discovered;
    }

    private static string ResolveRootDirectory()
    {
        string baseDirectory = AppContext.BaseDirectory;
        string dotPortableMarker = Path.Combine(baseDirectory, ".portable");
        if (File.Exists(dotPortableMarker))
        {
            return Path.Combine(baseDirectory, "data");
        }

        string portableMarker = Path.Combine(baseDirectory, PortableMarkerFileName);
        if (File.Exists(portableMarker))
        {
            return baseDirectory;
        }

        if (OperatingSystem.IsWindows())
        {
            string appData = Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData);
            return Path.Combine(appData, AppFolderName);
        }

        string home = Environment.GetFolderPath(Environment.SpecialFolder.UserProfile);
        return Path.Combine(home, ".config", AppFolderName);
    }
}
