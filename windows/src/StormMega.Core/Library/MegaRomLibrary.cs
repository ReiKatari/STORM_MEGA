// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Globalization;
using System.IO.Compression;
using System.Security.Cryptography;
using System.Text;
using System.Text.Json;
using System.Text.RegularExpressions;
using StormMega.Core.Configuration;
using StormMega.Core.Native;
using StormMega.Core.Paths;
using StormMega.Core.Subsystems;

namespace StormMega.Core.Library;

public enum MegaPlatformFilter
{
    All = 0,
    Genesis = 1,
    MegaDrive = 2,
    SegaCd = 3,
    Sega32X = 4,
    MasterSystem = 5,
    MarkIII = 6,
    GameGear = 7,
    Sg1000 = 8,
    Sc3000 = 9,
    Pico = 10,
    Nomad = 11,
    SegaArcade = 12,
    Favorites = 13,
    MegaCd = 14,
    Sg1000II = 15,
    Beena = 16,
    TeraDrive = 17,
    SystemE = 18,
    SystemC = 19,
    SystemC2 = 20,
    MegaTech = 21,
    MegaPlay = 22,
}

public enum MegaSortMode
{
    Title = 0,
    RecentlyPlayed = 1,
    MostPlayed = 2,
    FileSize = 3,
    Platform = 4,
}

/// <summary>
/// Scans user ROM folders for Sega ROM/disc files (.md, .gen, .smd, .bin, .32x, .chd, .cue, .iso, .sms, .gg, .sg, .sc, .pico, .zip, .7z) using storm_mega_inspect_rom_file,
/// tracks Favorites and Recently Played, and fetches/caches official boxart via bundled 9,132-title
/// Libretro index (raw.githubusercontent.com + cdn.jsdelivr.net mirror) or RetroAchievements.
/// </summary>
public sealed partial class MegaRomLibrary
{
    private static readonly Regex s_parensTagRegex = new(@"\s*[\(\[][^\)\]]*[\)\]]", RegexOptions.Compiled);
    private static readonly Regex s_nonAlnumRegex = new(@"[^a-z0-9]+", RegexOptions.Compiled);
    private static readonly Regex s_yearRegex = new(@"\b(19\d\d|20\d\d)\b", RegexOptions.Compiled);
    private static readonly Dictionary<string, string[]> s_japanRomajiAliases = new(StringComparer.Ordinal)
    {
        ["streets of rage"] = ["Bare Knuckle - Ikari no Tekken"],
        ["streets of rage 2"] = ["Bare Knuckle II - Shitou e no Requiem"],
        ["streets of rage 3"] = ["Bare Knuckle III"],
    };

    public sealed record LibretroIndexEntry(
        string FileName,
        string NormalizedTitle,
        string[] Tokens,
        IReadOnlyList<string> RegionTags,
        int BaseRegionScore
    );

    public sealed class LibretroSystemIndex
    {
        public List<LibretroIndexEntry> Entries { get; } = [];
        public Dictionary<string, List<LibretroIndexEntry>> ByNormalizedTitle { get; } = new(StringComparer.Ordinal);
    }

    private readonly List<MegaRomRecord> _roms = [];
    private readonly object _syncLock = new();
    private readonly HttpClient _httpClient = new() { Timeout = TimeSpan.FromSeconds(14) };
    private readonly Dictionary<string, List<string>> _indexCache = new(StringComparer.OrdinalIgnoreCase);
    private readonly Dictionary<string, LibretroSystemIndex> _regionalIndexCache = new(StringComparer.OrdinalIgnoreCase);
    private readonly SemaphoreSlim _indexLock = new(1, 1);
    private volatile bool _showLibretroCovers;
    private volatile bool _showRaCovers;
    private string _raUsername = string.Empty;
    private string _raToken = string.Empty;

    public event Action? LibraryChanged;
    public event Action<MegaRomRecord>? CoverArtUpdated;

    public IReadOnlyList<MegaRomRecord> AllRoms
    {
        get
        {
            lock (_syncLock) return _roms.ToList();
        }
    }

    public MegaRomLibrary()
    {
        _httpClient.DefaultRequestHeaders.UserAgent.ParseAdd("STORM-MEGA/1.4.16 (Windows)");
        try
        {
            var initial = MegaSettingsStore.Load();
            ConfigureCoverSources(initial.ShowLibretroCovers, initial.ShowRaCovers, initial.RetroAchievementsUsername, initial.RetroAchievementsToken);
        }
        catch
        {
        }
        LoadCache();
    }

    public void ConfigureCoverSources(bool showLibretroCovers, bool showRaCovers, string? raUsername = null, string? raToken = null)
    {
        _showLibretroCovers = showLibretroCovers;
        _showRaCovers = showRaCovers;
        if (raUsername != null) _raUsername = raUsername;
        if (raToken != null) _raToken = raToken;
    }

    public Task RescanAsync(IEnumerable<string>? userFolders = null, CancellationToken ct = default)
        => ScanDirectoriesAsync(userFolders, ct);

    private void LoadCache()
    {
        try
        {
            string path = StormMegaPaths.LibraryCachePath;
            if (!File.Exists(path)) return;
            string json = File.ReadAllText(path);
            var list = JsonSerializer.Deserialize(json, MegaJsonContext.Default.ListMegaRomRecord);
            if (list != null)
            {
                lock (_syncLock)
                {
                    _roms.Clear();
                    _roms.AddRange(list.Where(r => !r.IsCloudSgw && !string.IsNullOrWhiteSpace(r.FilePath) && IsLocalOrDisconnectedDrivePath(r.FilePath)));
                }
            }
        }
        catch
        {
        }
    }

    public void SaveLibraryCache() => SaveCache();

    private void SaveCache()
    {
        try
        {
            Directory.CreateDirectory(StormMegaPaths.CacheDirectory);
            lock (_syncLock)
            {
                var persistList = _roms.Where(r => !r.IsCloudSgw).ToList();
                string json = JsonSerializer.Serialize(persistList, MegaJsonContext.Default.ListMegaRomRecord);
                File.WriteAllText(StormMegaPaths.LibraryCachePath, json);
            }
        }
        catch
        {
        }
    }

    private static HashSet<string> CollectHiddenDiscTracks(List<string> allFiles)
    {
        var hidden = new HashSet<string>(StringComparer.OrdinalIgnoreCase);
        var cueRx = new Regex(@"^\s*FILE\s+(?:""([^""]+)""|(\S+))", RegexOptions.IgnoreCase);
        foreach (string file in allFiles)
        {
            string ext = Path.GetExtension(file).ToLowerInvariant();
            string? parent = Path.GetDirectoryName(file);
            if (string.IsNullOrEmpty(parent)) continue;
            if (ext is ".cue" or ".gdi" or ".mds")
            {
                try
                {
                    foreach (string line in File.ReadLines(file))
                    {
                        if (ext == ".cue")
                        {
                            var m = cueRx.Match(line);
                            if (!m.Success) continue;
                            string rel = !string.IsNullOrEmpty(m.Groups[1].Value) ? m.Groups[1].Value : m.Groups[2].Value;
                            string leaf = Path.GetFileName(rel.Replace('/', Path.DirectorySeparatorChar).Trim());
                            if (!string.IsNullOrEmpty(leaf)) hidden.Add(Path.GetFullPath(Path.Combine(parent, leaf)));
                        }
                        else if (ext == ".gdi")
                        {
                            var m = Regex.Match(line, @"(?:""([^""]+)""|\s+(\S+\.\w+)\s+\d+\s*$)");
                            if (!m.Success) continue;
                            string rel = !string.IsNullOrEmpty(m.Groups[1].Value) ? m.Groups[1].Value : m.Groups[2].Value;
                            string leaf = Path.GetFileName(rel.Replace('/', Path.DirectorySeparatorChar).Trim());
                            if (!string.IsNullOrEmpty(leaf)) hidden.Add(Path.GetFullPath(Path.Combine(parent, leaf)));
                        }
                    }
                    if (ext == ".mds")
                    {
                        string stem = Path.GetFileNameWithoutExtension(file);
                        hidden.Add(Path.GetFullPath(Path.Combine(parent, stem + ".mdf")));
                    }
                }
                catch { }
            }
            else if (ext == ".ccd")
            {
                string stem = Path.GetFileNameWithoutExtension(file);
                hidden.Add(Path.GetFullPath(Path.Combine(parent, stem + ".img")));
                hidden.Add(Path.GetFullPath(Path.Combine(parent, stem + ".sub")));
                hidden.Add(Path.GetFullPath(Path.Combine(parent, stem + ".cue")));
            }
            else if (ext == ".m3u")
            {
                try
                {
                    foreach (string rawLine in File.ReadLines(file))
                    {
                        string trimmed = rawLine.Trim();
                        if (trimmed.Length == 0 || trimmed.StartsWith('#')) continue;
                        string candidate = Path.GetFullPath(Path.Combine(parent, trimmed.Replace('/', Path.DirectorySeparatorChar)));
                        hidden.Add(candidate);
                    }
                }
                catch { }
            }
        }
        return hidden;
    }

    public static bool IsSupportedRomExtension(string filePath)
    {
        string ext = Path.GetExtension(filePath).ToLowerInvariant();
        return ext is ".md" or ".gen" or ".smd" or ".bin" or ".32x" or ".chd" or ".cue" or ".iso" or ".m3u" or ".sms" or ".gg" or ".sg" or ".sc" or ".pico" or ".bna" or ".zip" or ".7z";
    }

    public async Task ScanDirectoriesAsync(IEnumerable<string>? userFolders, CancellationToken ct = default)
    {
        var dirs = new List<string>();
        foreach (var d in StormMegaPaths.DiscoverRomDirectories())
        {
            if (!dirs.Contains(d, StringComparer.OrdinalIgnoreCase)) dirs.Add(d);
        }
        if (userFolders != null)
        {
            foreach (var d in userFolders)
            {
                if (!string.IsNullOrWhiteSpace(d) && !dirs.Contains(d, StringComparer.OrdinalIgnoreCase))
                {
                    dirs.Add(d);
                }
            }
        }

        var discovered = new List<MegaRomRecord>();
        var unreachableDirs = new List<string>();
        var enumOpts = new EnumerationOptions
        {
            RecurseSubdirectories = true,
            IgnoreInaccessible = true,
            AttributesToSkip = FileAttributes.System | FileAttributes.Hidden
        };
        await Task.Run(() =>
        {
            foreach (string dir in dirs)
            {
                if (ct.IsCancellationRequested) break;
                if (!Directory.Exists(dir))
                {
                    unreachableDirs.Add(dir);
                    continue;
                }

                try
                {
                    var allFiles = Directory.EnumerateFiles(dir, "*.*", enumOpts).ToList();
                    var hiddenTracks = CollectHiddenDiscTracks(allFiles);
                    var seenDiscKeys = new HashSet<string>(StringComparer.OrdinalIgnoreCase);

                    foreach (string file in allFiles)
                    {
                        if (ct.IsCancellationRequested) break;
                        if (!IsSupportedRomExtension(file)) continue;
                        string fullNorm = Path.GetFullPath(file);
                        if (hiddenTracks.Contains(fullNorm)) continue;
                        if (!seenDiscKeys.Add(fullNorm)) continue;
                        var rec = InspectRomFile(file);
                        if (rec != null)
                        {
                            discovered.Add(rec);
                        }
                    }
                }
                catch
                {
                    unreachableDirs.Add(dir);
                }
            }
        }, ct).ConfigureAwait(false);

        lock (_syncLock)
        {
            var existingMap = _roms.ToDictionary(r => r.FilePath, StringComparer.OrdinalIgnoreCase);
            var discoveredPaths = new HashSet<string>(discovered.Select(r => r.FilePath), StringComparer.OrdinalIgnoreCase);
            foreach (var rec in discovered)
            {
                if (existingMap.TryGetValue(rec.FilePath, out var prev))
                {
                    rec.IsFavorite = prev.IsFavorite;
                    rec.PlayCount = prev.PlayCount;
                    rec.LastPlayedUtc = prev.LastPlayedUtc;
                    rec.OverrideVideoFilter = prev.OverrideVideoFilter;
                    rec.OverrideScaleMode = prev.OverrideScaleMode;
                    rec.OverrideFastForwardMultiplier = prev.OverrideFastForwardMultiplier;
                    rec.OverrideRewindEnabled = prev.OverrideRewindEnabled;
                    rec.OverrideRewindSpeedMultiplier = prev.OverrideRewindSpeedMultiplier;
                    if (string.IsNullOrWhiteSpace(rec.CoverLocalPath)) rec.CoverLocalPath = prev.CoverLocalPath;
                    if (string.IsNullOrWhiteSpace(rec.RaHash)) rec.RaHash = prev.RaHash;
                }
            }
            if (unreachableDirs.Count > 0)
            {
                foreach (var prev in _roms)
                {
                    if (!prev.IsCloudSgw && !discoveredPaths.Contains(prev.FilePath) && IsPathUnderAnyDirectory(prev.FilePath, unreachableDirs))
                    {
                        discovered.Add(prev);
                        discoveredPaths.Add(prev.FilePath);
                    }
                }
            }
            _roms.Clear();
            _roms.AddRange(discovered);
        }

        SaveCache();
        LibraryChanged?.Invoke();
    }

    public static bool TryExtractRomFrom7z(string archivePath, out byte[] romBytes, out string innerEntryName)
    {
        romBytes = [];
        innerEntryName = string.Empty;
        if (string.IsNullOrWhiteSpace(archivePath) || !File.Exists(archivePath)) return false;
        string? exe = new[] { @"C:\Program Files\7-Zip\7z.exe", @"C:\Program Files (x86)\7-Zip\7z.exe" }.FirstOrDefault(File.Exists);
        if (exe == null) return false;
        string tmp = Path.Combine(Path.GetTempPath(), "storm_mega_7z_" + Guid.NewGuid().ToString("N"));
        try
        {
            Directory.CreateDirectory(tmp);
            var psi = new System.Diagnostics.ProcessStartInfo(exe, $"x -y \"-o{tmp}\" \"{archivePath}\"") { CreateNoWindow = true, UseShellExecute = false };
            using var proc = System.Diagnostics.Process.Start(psi);
            proc?.WaitForExit(15000);
            foreach (var f in Directory.EnumerateFiles(tmp, "*.*", SearchOption.AllDirectories))
            {
                string ext = Path.GetExtension(f).ToLowerInvariant();
                if (ext is ".md" or ".gen" or ".smd" or ".bin" or ".32x" or ".chd" or ".cue" or ".iso" or ".m3u" or ".sms" or ".gg" or ".sg" or ".sc" or ".pico" or ".bna")
                {
                    romBytes = File.ReadAllBytes(f);
                    innerEntryName = Path.GetFileName(f);
                    return true;
                }
            }
        }
        catch { }
        finally { try { if (Directory.Exists(tmp)) Directory.Delete(tmp, true); } catch { } }
        return false;
    }

    public static bool TryExtractRomFromZip(string zipPath, out byte[] romBytes, out string innerEntryName)
    {
        romBytes = [];
        innerEntryName = string.Empty;
        const long maxRomBytes = 64L * 1024 * 1024;

        if (string.IsNullOrWhiteSpace(zipPath) || !File.Exists(zipPath)) return false;

        try
        {
            using var archive = ZipFile.OpenRead(zipPath);
            ZipArchiveEntry? match = null;
            foreach (var entry in archive.Entries)
            {
                if (string.IsNullOrEmpty(entry.Name) || entry.Length <= 0 || entry.Length > maxRomBytes) continue;
                string ext = Path.GetExtension(entry.Name).ToLowerInvariant();
                if (ext is ".md" or ".gen" or ".smd" or ".bin" or ".32x" or ".chd" or ".cue" or ".iso" or ".m3u" or ".sms" or ".gg" or ".sg" or ".sc" or ".pico" or ".bna")
                {
                    match = entry;
                    break;
                }
            }

            if (match == null) return false;

            using var stream = match.Open();
            using var ms = new MemoryStream((int)Math.Min(match.Length, maxRomBytes));
            byte[] buf = new byte[81920];
            long total = 0;
            int read;
            while ((read = stream.Read(buf, 0, buf.Length)) > 0)
            {
                total += read;
                if (total > maxRomBytes) return false;
                ms.Write(buf, 0, read);
            }

            if (ms.Length == 0) return false;
            romBytes = ms.ToArray();
            innerEntryName = Path.GetFileName(match.Name);
            return true;
        }
        catch
        {
            romBytes = [];
            innerEntryName = string.Empty;
            return false;
        }
    }

    public unsafe MegaRomRecord? InspectRomFile(string filePath)
    {
        if (string.IsNullOrWhiteSpace(filePath) || !File.Exists(filePath)) return null;

        bool isZip = string.Equals(Path.GetExtension(filePath), ".zip", StringComparison.OrdinalIgnoreCase) || string.Equals(Path.GetExtension(filePath), ".7z", StringComparison.OrdinalIgnoreCase);
        StormMegaRomInfo info = default;
        string raHashFromZip = string.Empty;

        if (isZip)
        {
            bool extOk = Path.GetExtension(filePath).Equals(".7z", StringComparison.OrdinalIgnoreCase) ? TryExtractRomFrom7z(filePath, out byte[] romBytes, out string innerName) : TryExtractRomFromZip(filePath, out romBytes, out innerName);
            if (!extOk) return null;

            bool ok = false;
            if (NativeCoreBindings.IsAvailable)
            {
                fixed (byte* p = romBytes)
                {
                    int rc = NativeCoreBindings.storm_mega_inspect_rom_buffer(p, (nuint)romBytes.Length, innerName, &info);
                    ok = rc == 0 && info.platform != (int)StormPlatform.None;
                    if (ok)
                    {
                        byte* hbuf = stackalloc byte[33];
                        if (NativeCoreBindings.storm_mega_compute_ra_hash_buffer(p, (nuint)romBytes.Length, info.platform, hbuf) == 0)
                        {
                            raHashFromZip = StormMegaRomInfo.ReadFixedUtf8(hbuf, 33);
                        }
                    }
                }
            }

            if (!ok && !TryInspectHeaderFallback(romBytes, innerName, out info))
            {
                return null;
            }
        }
        else
        {
            if (!NativeCoreBindings.IsAvailable) return null;
            int rc = NativeCoreBindings.storm_mega_inspect_rom_file(filePath, &info);
            if (rc != 0 || info.platform == (int)StormPlatform.None) return null;
        }

        var rec = new MegaRomRecord
        {
            FilePath = filePath,
            FileName = Path.GetFileName(filePath),
            Platform = (StormPlatform)info.platform,
            Title = info.GetTitle(),
            GameCode = info.GetGameCode(),
            Maker = info.GetMaker(),
            Region = info.GetRegion(),
            Crc32 = info.crc32,
            Md5 = info.GetMd5(),
            RomSize = info.rom_size,
            HardwareFlags = (StormHwFlags)info.hw_flags,
            ActiveCoreHint = info.GetActiveCore(),
            RaHash = raHashFromZip,
        };

        string upperName = rec.FileName.ToUpperInvariant();
        if (upperName.Contains("[RUS]") || upperName.Contains("[M. RUS]") || upperName.Contains("(RU)") || upperName.Contains("[RU]"))
        {
            rec.Region = "RUS";
        }
        else if (string.IsNullOrWhiteSpace(rec.Region) || rec.Region == "World" || rec.Region == "WW" || rec.Region == "WLD")
        {
            if (upperName.Contains("[US]") || upperName.Contains("(USA")) rec.Region = "USA";
            else if (upperName.Contains("[EU]") || upperName.Contains("(EUROPE") || upperName.Contains("(EUR")) rec.Region = "EUR";
            else if (upperName.Contains("[JP]") || upperName.Contains("(JAPAN") || upperName.Contains("(JPN")) rec.Region = "JPN";
            else rec.Region = "WW";
        }

        string cachedCover = GetExpectedCoverCachePath(rec);
        if (File.Exists(cachedCover) && new FileInfo(cachedCover).Length > 512)
        {
            rec.CoverLocalPath = cachedCover;
        }

        return rec;
    }

    private static unsafe bool TryInspectHeaderFallback(byte[] data, string innerName, out StormMegaRomInfo info)
    {
        info = default;
        if (data.Length == 0) return false;

        string ext = Path.GetExtension(innerName).ToLowerInvariant();
        StormPlatform plat = ext switch
        {
            ".gen" => StormPlatform.Genesis,
            ".md" or ".smd" or ".bin" => StormPlatform.MegaDrive,
            ".32x" => StormPlatform.Sega32X,
            ".chd" or ".cue" or ".iso" or ".m3u" => StormPlatform.SegaCd,
            ".sms" => StormPlatform.MasterSystem,
            ".gg" => StormPlatform.GameGear,
            ".sg" => StormPlatform.Sg1000,
            ".sc" => StormPlatform.Sc3000,
            ".pico" => StormPlatform.Pico,
            ".bna" => StormPlatform.Beena,
            _ => StormPlatform.None,
        };

        if (plat == StormPlatform.MegaDrive && data.Length >= 0x200)
        {
            string hdr = Encoding.ASCII.GetString(data, 0x100, 16);
            if (hdr.Contains("32X", StringComparison.OrdinalIgnoreCase)) plat = StormPlatform.Sega32X;
            else if (hdr.Contains("PICO", StringComparison.OrdinalIgnoreCase)) plat = StormPlatform.Pico;
            else if (hdr.Contains("GENESIS", StringComparison.OrdinalIgnoreCase)) plat = StormPlatform.Genesis;
        }
        if (plat == StormPlatform.None) return false;

        info.platform = (int)plat;
        info.rom_size = (uint)data.Length;
        info.crc32 = ComputeCrc32(data);

        byte[] md5 = MD5.HashData(data);
        string md5Hex = Convert.ToHexStringLower(md5);
        byte[] md5Ascii = Encoding.ASCII.GetBytes(md5Hex);
        fixed (byte* md5Dst = info.md5)
        {
            int len = Math.Min(md5Ascii.Length, 32);
            md5Ascii.AsSpan(0, len).CopyTo(new Span<byte>(md5Dst, len));
        }

        if (plat is StormPlatform.Genesis or StormPlatform.MegaDrive or StormPlatform.Sega32X or StormPlatform.Pico or StormPlatform.Nomad && data.Length >= 0x200)
        {
            fixed (byte* tDst = info.title)
            {
                int idx = 0;
                for (int i = 0; i < 48 && idx < 63; i++)
                {
                    byte b = data[0x150 + i];
                    tDst[idx++] = (b >= 0x20 && b < 0x7F) ? b : (byte)' ';
                }
            }
            byte[] regBytes = Encoding.UTF8.GetBytes("WW");
            fixed (byte* rDst = info.region)
            {
                regBytes.AsSpan(0, Math.Min(regBytes.Length, 15)).CopyTo(new Span<byte>(rDst, 15));
            }
        }
        return true;
    }

    private static uint ComputeCrc32(ReadOnlySpan<byte> data)
    {
        uint crc = 0xFFFFFFFFu;
        foreach (byte b in data)
        {
            crc ^= b;
            for (int k = 0; k < 8; k++)
            {
                crc = (crc & 1) != 0 ? (crc >> 1) ^ 0xEDB88320u : (crc >> 1);
            }
        }
        return crc ^ 0xFFFFFFFFu;
    }

    public MegaRomRecord? ImportSingleFile(string filePath)
    {
        var rec = InspectRomFile(filePath);
        if (rec == null) return null;

        bool added = false;
        lock (_syncLock)
        {
            var existing = _roms.FirstOrDefault(r => string.Equals(r.FilePath, filePath, StringComparison.OrdinalIgnoreCase));
            if (existing != null) return existing;
            _roms.Add(rec);
            added = true;
        }
        if (added)
        {
            SaveCache();
            LibraryChanged?.Invoke();
        }
        return rec;
    }

    public MegaRomRecord? ReplaceRomRecord(string oldFilePath, string newFilePath)
    {
        var rec = InspectRomFile(newFilePath);
        if (rec == null) return null;

        lock (_syncLock)
        {
            var old = _roms.FirstOrDefault(r => string.Equals(r.FilePath, oldFilePath, StringComparison.OrdinalIgnoreCase));
            if (old != null)
            {
                rec.IsFavorite = old.IsFavorite;
                rec.PlayCount = old.PlayCount;
                rec.LastPlayedUtc = old.LastPlayedUtc;
                if (string.IsNullOrWhiteSpace(rec.CoverLocalPath) && !string.IsNullOrWhiteSpace(old.CoverLocalPath) && File.Exists(old.CoverLocalPath))
                {
                    rec.CoverLocalPath = old.CoverLocalPath;
                }
                _roms.Remove(old);
            }
            _roms.RemoveAll(r => string.Equals(r.FilePath, newFilePath, StringComparison.OrdinalIgnoreCase));
            _roms.Add(rec);
        }

        SaveCache();
        LibraryChanged?.Invoke();
        return rec;
    }

    public bool DeleteLocalRom(MegaRomRecord rom, MegaAppSettings settings, out string? errorMessage)
    {
        errorMessage = null;
        if (rom.IsCloudSgw || rom.FilePath.StartsWith("sgw://", StringComparison.OrdinalIgnoreCase))
        {
            errorMessage = "Cloud SGW entries cannot be deleted from disk.";
            return false;
        }

        try
        {
            if (File.Exists(rom.FilePath))
            {
                if (string.Equals(Path.GetExtension(rom.FilePath), ".cue", StringComparison.OrdinalIgnoreCase))
                {
                    DeleteUnsharedCueTracksLocal(rom.FilePath);
                }
                File.Delete(rom.FilePath);
            }
        }
        catch (Exception ex)
        {
            errorMessage = ex.Message;
            return false;
        }

        lock (_syncLock)
        {
            _roms.RemoveAll(r => string.Equals(r.FilePath, rom.FilePath, StringComparison.OrdinalIgnoreCase));
        }
        settings.FavoriteRoms.RemoveAll(p => string.Equals(p, rom.FilePath, StringComparison.OrdinalIgnoreCase));
        settings.RecentRoms.RemoveAll(p => string.Equals(p, rom.FilePath, StringComparison.OrdinalIgnoreCase));
        SaveCache();
        MegaSettingsStore.Save(settings);
        LibraryChanged?.Invoke();
        return true;
    }

    private static bool IsLocalOrDisconnectedDrivePath(string filePath)
    {
        if (File.Exists(filePath)) return true;
        string? root = Path.GetPathRoot(filePath);
        return !string.IsNullOrWhiteSpace(root) && !Directory.Exists(root);
    }

    public static bool IsPathUnderAnyDirectory(string filePath, IReadOnlyList<string> directories)
    {
        if (string.IsNullOrWhiteSpace(filePath) || directories.Count == 0) return false;
        string fullFile;
        try { fullFile = Path.GetFullPath(filePath); }
        catch { fullFile = filePath; }

        foreach (string dir in directories)
        {
            if (string.IsNullOrWhiteSpace(dir)) continue;
            string fullDir;
            try { fullDir = Path.GetFullPath(dir); }
            catch { fullDir = dir; }
            string prefix = fullDir.TrimEnd(Path.DirectorySeparatorChar, Path.AltDirectorySeparatorChar) + Path.DirectorySeparatorChar;
            if (fullFile.StartsWith(prefix, StringComparison.OrdinalIgnoreCase) ||
                string.Equals(fullFile, fullDir, StringComparison.OrdinalIgnoreCase))
            {
                return true;
            }
        }
        return false;
    }

    private static void DeleteUnsharedCueTracksLocal(string cuePath)
    {
        try
        {
            string? dir = Path.GetDirectoryName(cuePath);
            if (string.IsNullOrWhiteSpace(dir) || !Directory.Exists(dir)) return;
            var fileRegex = new Regex(@"FILE\s+""([^""]+)""|FILE\s+(\S+)", RegexOptions.IgnoreCase);
            List<string> ParseCueRefs(string text)
            {
                var refs = new List<string>();
                foreach (Match m in fileRegex.Matches(text))
                {
                    string val = m.Groups[1].Success ? m.Groups[1].Value : m.Groups[2].Value;
                    if (!string.IsNullOrWhiteSpace(val)) refs.Add(Path.GetFileName(val.Trim()));
                }
                return refs;
            }

            var targetRefs = ParseCueRefs(File.ReadAllText(cuePath));
            if (targetRefs.Count == 0) return;

            var shared = new HashSet<string>(StringComparer.OrdinalIgnoreCase);
            foreach (string sib in Directory.EnumerateFiles(dir, "*.cue"))
            {
                if (string.Equals(sib, cuePath, StringComparison.OrdinalIgnoreCase)) continue;
                foreach (var r in ParseCueRefs(File.ReadAllText(sib))) shared.Add(r);
            }
            foreach (string tr in targetRefs)
            {
                if (shared.Contains(tr)) continue;
                string trackFull = Path.Combine(dir, tr);
                if (File.Exists(trackFull)) File.Delete(trackFull);
            }
        }
        catch { }
    }

    public IReadOnlyList<MegaRomRecord> Query(
        string searchQuery,
        MegaPlatformFilter filter,
        MegaSortMode sortMode)
    {
        List<MegaRomRecord> snapshot;
        lock (_syncLock) snapshot = _roms.ToList();
        return ApplyQuery(snapshot, searchQuery, filter, sortMode);
    }

    public static IReadOnlyList<MegaRomRecord> ApplyQuery(
        IEnumerable<MegaRomRecord> source,
        string searchQuery,
        MegaPlatformFilter filter,
        MegaSortMode sortMode)
    {
        IEnumerable<MegaRomRecord> q = source;

        q = filter switch
        {
            MegaPlatformFilter.Genesis => q.Where(r => StormPlatform.Genesis.MatchesLinkedGroup(r.Platform)),
            MegaPlatformFilter.MegaDrive => q.Where(r => StormPlatform.MegaDrive.MatchesLinkedGroup(r.Platform)),
            MegaPlatformFilter.Nomad => q.Where(r => StormPlatform.Nomad.MatchesLinkedGroup(r.Platform)),
            MegaPlatformFilter.TeraDrive => q.Where(r => StormPlatform.TeraDrive.MatchesLinkedGroup(r.Platform)),
            MegaPlatformFilter.SegaCd => q.Where(r => StormPlatform.SegaCd.MatchesLinkedGroup(r.Platform)),
            MegaPlatformFilter.MegaCd => q.Where(r => StormPlatform.MegaCd.MatchesLinkedGroup(r.Platform)),
            MegaPlatformFilter.Sega32X => q.Where(r => r.Platform == StormPlatform.Sega32X),
            MegaPlatformFilter.MasterSystem => q.Where(r => StormPlatform.MasterSystem.MatchesLinkedGroup(r.Platform)),
            MegaPlatformFilter.MarkIII => q.Where(r => StormPlatform.MarkIII.MatchesLinkedGroup(r.Platform)),
            MegaPlatformFilter.GameGear => q.Where(r => r.Platform == StormPlatform.GameGear),
            MegaPlatformFilter.Sg1000 => q.Where(r => StormPlatform.Sg1000.MatchesLinkedGroup(r.Platform)),
            MegaPlatformFilter.Sg1000II => q.Where(r => StormPlatform.Sg1000II.MatchesLinkedGroup(r.Platform)),
            MegaPlatformFilter.Sc3000 => q.Where(r => r.Platform == StormPlatform.Sc3000),
            MegaPlatformFilter.Pico => q.Where(r => StormPlatform.Pico.MatchesLinkedGroup(r.Platform)),
            MegaPlatformFilter.Beena => q.Where(r => StormPlatform.Beena.MatchesLinkedGroup(r.Platform)),
            MegaPlatformFilter.SystemE => q.Where(r => r.Platform == StormPlatform.SystemE),
            MegaPlatformFilter.SystemC => q.Where(r => r.Platform == StormPlatform.SystemC),
            MegaPlatformFilter.SystemC2 => q.Where(r => r.Platform == StormPlatform.SystemC2),
            MegaPlatformFilter.MegaTech or MegaPlatformFilter.SegaArcade => q.Where(r => r.Platform is StormPlatform.MegaTech or StormPlatform.SegaArcade),
            MegaPlatformFilter.MegaPlay => q.Where(r => r.Platform == StormPlatform.MegaPlay),
            MegaPlatformFilter.Favorites => q.Where(r => r.IsFavorite),
            _ => q,
        };

        if (!string.IsNullOrWhiteSpace(searchQuery))
        {
            string s = searchQuery.Trim();
            q = q.Where(r =>
                r.GetDisplayTitle().Contains(s, StringComparison.OrdinalIgnoreCase) ||
                r.Title.Contains(s, StringComparison.OrdinalIgnoreCase) ||
                r.GameCode.Contains(s, StringComparison.OrdinalIgnoreCase) ||
                r.Crc32Hex.Contains(s, StringComparison.OrdinalIgnoreCase));
        }

        q = sortMode switch
        {
            MegaSortMode.RecentlyPlayed => q.OrderByDescending(r => r.LastPlayedUtc ?? DateTime.MinValue),
            MegaSortMode.MostPlayed => q.OrderByDescending(r => r.PlayCount),
            MegaSortMode.FileSize => q.OrderByDescending(r => r.RomSize),
            MegaSortMode.Platform => q.OrderBy(r => r.Platform).ThenBy(r => r.GetDisplayTitle(), StringComparer.OrdinalIgnoreCase),
            _ => q.OrderBy(r => r.GetDisplayTitle(), StringComparer.OrdinalIgnoreCase),
        };

        return q.ToList();
    }

    public void SyncFavoritesAndRecents(MegaAppSettings settings)
    {
        lock (_syncLock)
        {
            foreach (var r in _roms)
            {
                r.IsFavorite = settings.FavoriteRoms.Contains(r.FilePath, StringComparer.OrdinalIgnoreCase);
            }
        }
    }

    public void RecordPlay(MegaRomRecord rom, MegaAppSettings settings)
    {
        lock (_syncLock)
        {
            rom.PlayCount++;
            rom.LastPlayedUtc = DateTime.UtcNow;
        }
        settings.RecentRoms.RemoveAll(p => string.Equals(p, rom.FilePath, StringComparison.OrdinalIgnoreCase));
        settings.RecentRoms.Insert(0, rom.FilePath);
        if (settings.RecentRoms.Count > 40) settings.RecentRoms.RemoveAt(settings.RecentRoms.Count - 1);
        SaveCache();
    }

    public void ToggleFavorite(MegaRomRecord rom, MegaAppSettings settings)
    {
        lock (_syncLock)
        {
            rom.IsFavorite = !rom.IsFavorite;
            if (rom.IsFavorite)
            {
                if (!settings.FavoriteRoms.Contains(rom.FilePath, StringComparer.OrdinalIgnoreCase))
                {
                    settings.FavoriteRoms.Add(rom.FilePath);
                }
            }
            else
            {
                settings.FavoriteRoms.RemoveAll(p => string.Equals(p, rom.FilePath, StringComparison.OrdinalIgnoreCase));
            }
        }
        SaveCache();
        LibraryChanged?.Invoke();
    }

    public string GetExpectedCoverCachePath(MegaRomRecord rom)
    {
        string key = rom.IsCloudSgw && rom.SgwGameId > 0
            ? StormMegaPaths.SanitizeFileKey(rom.StorageKey)
            : (!string.IsNullOrWhiteSpace(rom.Crc32Hex) && rom.Crc32 != 0
                ? $"{rom.PlatformShortName}_{rom.Crc32Hex}"
                : StormMegaPaths.SanitizeFileKey($"{rom.PlatformShortName}_{rom.GetDisplayTitle()}"));
        return Path.Combine(StormMegaPaths.CoversDirectory, $"{key}.png");
    }

    public int ClearCoverCache()
    {
        int removed = 0;
        try
        {
            if (Directory.Exists(StormMegaPaths.CoversDirectory))
            {
                foreach (var f in Directory.EnumerateFiles(StormMegaPaths.CoversDirectory, "*.png"))
                {
                    try { File.Delete(f); removed++; } catch { }
                }
            }
            lock (_syncLock)
            {
                foreach (var r in _roms) r.CoverLocalPath = string.Empty;
            }
            SaveCache();
            LibraryChanged?.Invoke();
        }
        catch { }
        return removed;
    }

    /// <summary>
    /// Downloads all missing covers in parallel (up to 4 concurrent workers) when enabled by user.
    /// </summary>
    public Task PreloadAllMissingCoversAsync(CancellationToken ct = default)
        => PreloadAllMissingCoversAsync(null, ct);

    public async Task PreloadAllMissingCoversAsync(MegaAppSettings? settings, CancellationToken ct = default)
    {
        if (settings != null)
        {
            ConfigureCoverSources(settings.ShowLibretroCovers, settings.ShowRaCovers, settings.RetroAchievementsUsername, settings.RetroAchievementsToken);
        }
        if (!_showLibretroCovers && !_showRaCovers) return;

        List<MegaRomRecord> pending;
        lock (_syncLock)
        {
            pending = _roms.Where(r => string.IsNullOrWhiteSpace(r.CoverLocalPath) || !File.Exists(r.CoverLocalPath)).ToList();
        }
        if (pending.Count == 0) return;

        using var sem = new SemaphoreSlim(4, 4);
        var tasks = pending.Select(async rom =>
        {
            await sem.WaitAsync(ct).ConfigureAwait(false);
            try
            {
                await EnsureCoverArtAsync(rom, settings, ct).ConfigureAwait(false);
            }
            catch
            {
            }
            finally
            {
                sem.Release();
            }
        });
        await Task.WhenAll(tasks).ConfigureAwait(false);
    }

    /// <summary>
    /// Downloads and locally caches official boxart using bundled 9,132-title Libretro index
    /// (raw.githubusercontent.com primary + cdn.jsdelivr.net mirror fallback) and/or RetroAchievements.
    /// Strictly performs zero downloads when both ShowLibretroCovers and ShowRaCovers are false.
    /// </summary>
    public Task<string?> EnsureCoverArtAsync(MegaRomRecord rom, CancellationToken ct = default)
        => EnsureCoverArtAsync(rom, null, ct);

    public async Task<string?> EnsureCoverArtAsync(MegaRomRecord rom, MegaAppSettings? settings, CancellationToken ct = default)
    {
        bool useLibretro = settings?.ShowLibretroCovers ?? _showLibretroCovers;
        bool useRa = settings?.ShowRaCovers ?? _showRaCovers;
        string raUser = settings?.RetroAchievementsUsername ?? _raUsername;
        string raToken = settings?.RetroAchievementsToken ?? _raToken;

        string localPath = GetExpectedCoverCachePath(rom);
        if (File.Exists(localPath) && new FileInfo(localPath).Length > 512)
        {
            rom.CoverLocalPath = localPath;
            return localPath;
        }

        if (!useLibretro && !useRa)
        {
            return null;
        }

        Directory.CreateDirectory(StormMegaPaths.CoversDirectory);

        if (rom.IsCloudSgw && !string.IsNullOrWhiteSpace(rom.SgwCoverUrl))
        {
            if (await TryDownloadCoverAsync(rom.SgwCoverUrl, localPath, ct).ConfigureAwait(false))
            {
                rom.CoverLocalPath = localPath;
                CoverArtUpdated?.Invoke(rom);
                return localPath;
            }
        }

        if (useLibretro)
        {
            var systemsToTry = rom.Platform switch
            {
                StormPlatform.SegaCd or StormPlatform.MegaCd => new[] { "scd" },
                StormPlatform.Sega32X => new[] { "32x", "md" },
                StormPlatform.MasterSystem or StormPlatform.MarkIII => new[] { "sms" },
                StormPlatform.SystemE => new[] { "sms", "mame", "fbneo" },
                StormPlatform.SystemC or StormPlatform.SystemC2 or StormPlatform.MegaTech or StormPlatform.MegaPlay or StormPlatform.SegaArcade => new[] { "md", "mame", "fbneo" },
                StormPlatform.GameGear => new[] { "gg" },
                StormPlatform.Sg1000 or StormPlatform.Sg1000II or StormPlatform.Sc3000 => new[] { "sg1000" },
                StormPlatform.Pico or StormPlatform.Beena => new[] { "pico" },
                _ => new[] { "md" },
            };

            string rawName = Path.GetFileNameWithoutExtension(rom.FileName);
            string baseClean = s_parensTagRegex.Replace(rawName, string.Empty).Replace('_', ' ').Trim();
            var preferredRegions = ExtractRegionsFromRom(rom);
            var titleCandidates = new List<string>();
            if (!string.IsNullOrWhiteSpace(baseClean)) titleCandidates.Add(baseClean);
            if (!string.IsNullOrWhiteSpace(rawName)) titleCandidates.Add(rawName);
            if (!string.IsNullOrWhiteSpace(rom.Title) && rom.Title.Length >= 3) titleCandidates.Add(rom.Title);
            AppendJapanRomajiAliases(titleCandidates, preferredRegions);

            foreach (string sysKey in systemsToTry)
            {
                var regionalIndex = await GetOrLoadRegionalIndexAsync(sysKey, ct).ConfigureAwait(false);
                var matchedEntry = FindBestIndexEntry(regionalIndex, titleCandidates, preferredRegions);
                if (matchedEntry != null)
                {
                    foreach (string url in BuildLibretroImageUrls(sysKey, matchedEntry.FileName, "Named_Boxarts"))
                    {
                        if (await TryDownloadCoverAsync(url, localPath, ct).ConfigureAwait(false))
                        {
                            rom.CoverLocalPath = localPath;
                            SaveCache();
                            CoverArtUpdated?.Invoke(rom);
                            return localPath;
                        }
                    }
                    foreach (string url in BuildLibretroImageUrls(sysKey, matchedEntry.FileName, "Named_Titles"))
                    {
                        if (await TryDownloadCoverAsync(url, localPath, ct).ConfigureAwait(false))
                        {
                            rom.CoverLocalPath = localPath;
                            SaveCache();
                            CoverArtUpdated?.Invoke(rom);
                            return localPath;
                        }
                    }
                }
            }

            // Direct fallback probing prioritized by ROM's region across all fallback systems (incl. MAME/FBNeo)
            var candidates = new List<string>();
            if (!string.IsNullOrWhiteSpace(rawName)) candidates.Add(rawName);
            if (!string.IsNullOrWhiteSpace(baseClean))
            {
                AppendRegionalProbeCandidates(
                    candidates,
                    baseClean,
                    GetJapanRomajiAliases(titleCandidates, preferredRegions),
                    preferredRegions,
                    includeAustraliaFallback: true);
                candidates.Add(baseClean);
            }

            foreach (string probeSys in systemsToTry)
            {
                foreach (string nameCandidate in candidates.Distinct(StringComparer.OrdinalIgnoreCase))
                {
                    if (ct.IsCancellationRequested) break;
                    string sanitized = SanitizeLibretroFileName(nameCandidate) + ".png";
                    foreach (string folder in new[] { "Named_Boxarts", "Named_Titles" })
                    {
                        foreach (string url in BuildLibretroImageUrls(probeSys, sanitized, folder))
                        {
                            if (await TryDownloadCoverAsync(url, localPath, ct).ConfigureAwait(false))
                            {
                                rom.CoverLocalPath = localPath;
                                SaveCache();
                                CoverArtUpdated?.Invoke(rom);
                                return localPath;
                            }
                        }
                    }
                }
            }
        }

        if (useRa && await TryFetchRaCoverAsync(rom, localPath, raUser, raToken, ct).ConfigureAwait(false))
        {
            rom.CoverLocalPath = localPath;
            SaveCache();
            CoverArtUpdated?.Invoke(rom);
            return localPath;
        }

        return null;
    }

    private async Task<bool> TryFetchRaCoverAsync(MegaRomRecord rom, string localPath, string raUser, string raToken, CancellationToken ct)
    {
        try
        {
            if (string.IsNullOrWhiteSpace(rom.RaHash))
            {
                rom.RaHash = ComputeRaHashSafe(rom);
            }

            string raUa = RetroAchievementsService.BuildUserAgent();
            if (rom.RaGameId <= 0 && !string.IsNullOrWhiteSpace(rom.RaHash))
            {
                using var idReq = new HttpRequestMessage(HttpMethod.Post, "https://retroachievements.org/dorequest.php");
                idReq.Headers.UserAgent.Clear();
                idReq.Headers.UserAgent.ParseAdd(raUa);
                idReq.Content = new FormUrlEncodedContent(new Dictionary<string, string>
                {
                    ["r"] = "gameid",
                    ["m"] = rom.RaHash,
                });
                using var idResp = await _httpClient.SendAsync(idReq, ct).ConfigureAwait(false);
                if (idResp.IsSuccessStatusCode)
                {
                    string idJson = await idResp.Content.ReadAsStringAsync(ct).ConfigureAwait(false);
                    using var idDoc = JsonDocument.Parse(idJson);
                    if (idDoc.RootElement.TryGetProperty("GameID", out var gidEl) && gidEl.TryGetInt32(out int gid) && gid > 0)
                    {
                        rom.RaGameId = gid;
                    }
                }
            }

            if (rom.RaGameId <= 0 || string.IsNullOrWhiteSpace(raUser) || string.IsNullOrWhiteSpace(raToken))
            {
                return false;
            }

            using var pReq = new HttpRequestMessage(HttpMethod.Post, "https://retroachievements.org/dorequest.php");
            pReq.Headers.UserAgent.Clear();
            pReq.Headers.UserAgent.ParseAdd(raUa);
            pReq.Content = new FormUrlEncodedContent(new Dictionary<string, string>
            {
                ["r"] = "patch",
                ["u"] = raUser,
                ["t"] = raToken,
                ["g"] = rom.RaGameId.ToString(CultureInfo.InvariantCulture),
            });
            using var pResp = await _httpClient.SendAsync(pReq, ct).ConfigureAwait(false);
            if (!pResp.IsSuccessStatusCode) return false;
            string pJson = await pResp.Content.ReadAsStringAsync(ct).ConfigureAwait(false);
            using var pDoc = JsonDocument.Parse(pJson);
            if (pDoc.RootElement.TryGetProperty("Success", out var okEl) && okEl.ValueKind == JsonValueKind.False) return false;
            if (!pDoc.RootElement.TryGetProperty("PatchData", out var patchData)) return false;

            string boxArt = patchData.TryGetProperty("ImageBoxArt", out var baEl) ? (baEl.GetString() ?? string.Empty) : string.Empty;
            string icon = patchData.TryGetProperty("ImageIcon", out var icEl) ? (icEl.GetString() ?? string.Empty) : string.Empty;

            foreach (string relPath in new[] { boxArt, icon })
            {
                if (string.IsNullOrWhiteSpace(relPath)) continue;
                string fullUrl = relPath.StartsWith("http", StringComparison.OrdinalIgnoreCase)
                    ? relPath
                    : $"https://media.retroachievements.org{relPath}";
                if (await TryDownloadCoverAsync(fullUrl, localPath, ct, raUa).ConfigureAwait(false))
                {
                    return true;
                }
            }
        }
        catch
        {
        }
        return false;
    }

    private static unsafe string ComputeRaHashSafe(MegaRomRecord rom)
    {
        if (!NativeCoreBindings.IsAvailable || string.IsNullOrWhiteSpace(rom.FilePath) || !File.Exists(rom.FilePath))
        {
            return string.Empty;
        }

        byte* buf = stackalloc byte[33];
        if (string.Equals(Path.GetExtension(rom.FilePath), ".zip", StringComparison.OrdinalIgnoreCase))
        {
            if (TryExtractRomFromZip(rom.FilePath, out byte[] romBytes, out _))
            {
                fixed (byte* p = romBytes)
                {
                    if (NativeCoreBindings.storm_mega_compute_ra_hash_buffer(p, (nuint)romBytes.Length, (int)rom.Platform, buf) == 0)
                    {
                        return StormMegaRomInfo.ReadFixedUtf8(buf, 33);
                    }
                }
            }
            return string.Empty;
        }

        if (NativeCoreBindings.storm_mega_compute_ra_hash(rom.FilePath, (int)rom.Platform, buf) == 0)
        {
            return StormMegaRomInfo.ReadFixedUtf8(buf, 33);
        }
        return string.Empty;
    }

    private static string RepoNameForKey(string sysKey) => sysKey switch
    {
        "scd" or "mcd" => "Sega_-_Mega-CD_-_Sega_CD",
        "32x" => "Sega_-_32X",
        "sms" => "Sega_-_Master_System_-_Mark_III",
        "gg" => "Sega_-_Game_Gear",
        "sg1000" => "Sega_-_SG-1000",
        "pico" => "Sega_-_PICO",
        "mame" => "MAME",
        "fbneo" => "FBNeo_-_Arcade_Games",
        _ => "Sega_-_Mega_Drive_-_Genesis",
    };

    private static string[] BuildLibretroImageUrls(string sysKey, string fileName, string folder = "Named_Boxarts")
    {
        string repo = RepoNameForKey(sysKey);
        string encoded = Uri.EscapeDataString(fileName);
        return
        [
            $"https://raw.githubusercontent.com/libretro-thumbnails/{repo}/master/{folder}/{encoded}",
            $"https://cdn.jsdelivr.net/gh/libretro-thumbnails/{repo}@master/{folder}/{encoded}",
            $"https://fastly.jsdelivr.net/gh/libretro-thumbnails/{repo}@master/{folder}/{encoded}"
        ];
    }

    private async Task<bool> TryDownloadCoverAsync(string url, string localPath, CancellationToken ct, string? userAgentOverride = null)
    {
        try
        {
            using var req = new HttpRequestMessage(HttpMethod.Get, url);
            if (!string.IsNullOrWhiteSpace(userAgentOverride))
            {
                req.Headers.UserAgent.Clear();
                req.Headers.UserAgent.ParseAdd(userAgentOverride);
            }
            using var resp = await _httpClient.SendAsync(req, HttpCompletionOption.ResponseHeadersRead, ct).ConfigureAwait(false);
            if (!resp.IsSuccessStatusCode) return false;
            byte[] bytes = await resp.Content.ReadAsByteArrayAsync(ct).ConfigureAwait(false);
            if (!IsValidImageBytes(bytes)) return false;
            await File.WriteAllBytesAsync(localPath, bytes, ct).ConfigureAwait(false);
            return true;
        }
        catch
        {
            return false;
        }
    }

    private static bool IsValidImageBytes(byte[] bytes)
    {
        if (bytes.Length < 256) return false;
        bool isPng = bytes[0] == 0x89 && bytes[1] == 0x50 && bytes[2] == 0x4E && bytes[3] == 0x47;
        bool isJpg = bytes[0] == 0xFF && bytes[1] == 0xD8 && bytes[2] == 0xFF;
        bool isWebp = bytes[0] == 0x52 && bytes[1] == 0x49 && bytes[2] == 0x46 && bytes[3] == 0x46;
        return isPng || isJpg || isWebp;
    }

    public async Task<IReadOnlyList<string>> ResolveRegionalLibretroBoxartUrlsAsync(
        StormPlatform platform,
        IEnumerable<string> titleCandidates,
        IEnumerable<string> preferredRegions,
        CancellationToken ct = default)
    {
        var systemsToTry = platform switch
        {
            StormPlatform.SegaCd or StormPlatform.MegaCd => new[] { "scd" },
            StormPlatform.Sega32X => new[] { "32x", "md" },
            StormPlatform.MasterSystem or StormPlatform.MarkIII => new[] { "sms" },
            StormPlatform.SystemE => new[] { "sms", "mame", "fbneo" },
            StormPlatform.SystemC or StormPlatform.SystemC2 or StormPlatform.MegaTech or StormPlatform.MegaPlay or StormPlatform.SegaArcade => new[] { "md", "mame", "fbneo" },
            StormPlatform.GameGear => new[] { "gg" },
            StormPlatform.Sg1000 or StormPlatform.Sg1000II or StormPlatform.Sc3000 => new[] { "sg1000" },
            StormPlatform.Pico or StormPlatform.Beena => new[] { "pico" },
            _ => new[] { "md" },
        };

        var normPreferred = NormalizeRegionList(preferredRegions);
        var cleanCandidates = titleCandidates
            .Where(t => !string.IsNullOrWhiteSpace(t))
            .Select(t => t.Trim())
            .Distinct(StringComparer.OrdinalIgnoreCase)
            .ToList();
        if (cleanCandidates.Count == 0) return [];
        AppendJapanRomajiAliases(cleanCandidates, normPreferred);

        var urls = new List<string>();
        foreach (string sysKey in systemsToTry)
        {
            var idx = await GetOrLoadRegionalIndexAsync(sysKey, ct).ConfigureAwait(false);
            var matched = FindBestIndexEntry(idx, cleanCandidates, normPreferred);
            if (matched != null)
            {
                urls.AddRange(BuildLibretroImageUrls(sysKey, matched.FileName, "Named_Boxarts"));
                urls.AddRange(BuildLibretroImageUrls(sysKey, matched.FileName, "Named_Titles"));
                break;
            }
        }

        if (urls.Count == 0)
        {
            string baseClean = s_parensTagRegex.Replace(cleanCandidates[0], string.Empty).Replace('_', ' ').Trim();
            if (!string.IsNullOrWhiteSpace(baseClean))
            {
                var probes = new List<string>();
                AppendRegionalProbeCandidates(
                    probes,
                    baseClean,
                    GetJapanRomajiAliases(cleanCandidates, normPreferred),
                    normPreferred,
                    includeAustraliaFallback: false);
                probes.Add(baseClean);
                foreach (string probeSys in systemsToTry)
                {
                    foreach (string probe in probes.Distinct(StringComparer.OrdinalIgnoreCase))
                    {
                        string sanitized = SanitizeLibretroFileName(probe) + ".png";
                        urls.AddRange(BuildLibretroImageUrls(probeSys, sanitized, "Named_Boxarts"));
                    }
                }
            }
        }

        return urls.Distinct(StringComparer.OrdinalIgnoreCase).ToList();
    }

    private static List<string> GetJapanRomajiAliases(IEnumerable<string> candidates, IReadOnlyList<string> preferredRegions)
    {
        var aliases = new List<string>();
        if (!preferredRegions.Contains("JP", StringComparer.OrdinalIgnoreCase)) return aliases;

        foreach (string cand in candidates)
        {
            string norm = NormalizeTitle(cand);
            if (string.IsNullOrEmpty(norm)) continue;
            if (s_japanRomajiAliases.TryGetValue(norm, out string[]? mapped))
            {
                foreach (string alias in mapped)
                {
                    if (!aliases.Contains(alias, StringComparer.OrdinalIgnoreCase))
                    {
                        aliases.Add(alias);
                    }
                }
            }
        }
        return aliases;
    }

    private static void AppendJapanRomajiAliases(List<string> candidates, IReadOnlyList<string> preferredRegions)
    {
        foreach (string alias in GetJapanRomajiAliases(candidates, preferredRegions))
        {
            if (!candidates.Contains(alias, StringComparer.OrdinalIgnoreCase))
            {
                candidates.Add(alias);
            }
        }
    }

    private static void AppendRegionalProbeCandidates(
        List<string> target,
        string baseClean,
        IEnumerable<string> jpAliases,
        IReadOnlyList<string> preferredRegions,
        bool includeAustraliaFallback)
    {
        var jpAliasList = jpAliases as IReadOnlyList<string> ?? jpAliases.ToList();
        foreach (string reg in preferredRegions)
        {
            switch (reg)
            {
                case "US":
                    target.Add($"{baseClean} (USA)");
                    target.Add($"{baseClean} (USA, Europe)");
                    break;
                case "EU":
                    target.Add($"{baseClean} (Europe)");
                    target.Add($"{baseClean} (USA, Europe)");
                    break;
                case "JP":
                    foreach (string jpAlias in jpAliasList)
                    {
                        target.Add($"{jpAlias} (Japan)");
                    }
                    target.Add($"{baseClean} (Japan)");
                    break;
                case "AU":
                    target.Add($"{baseClean} (Australia)");
                    break;
                case "WW":
                    target.Add($"{baseClean} (World)");
                    break;
            }
        }
        target.Add($"{baseClean} (USA, Europe)");
        target.Add($"{baseClean} (USA)");
        target.Add($"{baseClean} (Europe)");
        target.Add($"{baseClean} (World)");
        target.Add($"{baseClean} (Japan)");
        if (includeAustraliaFallback)
        {
            target.Add($"{baseClean} (Australia)");
        }
    }

    public unsafe bool VerifyRomPayload(string filePath, string virtualFileName)
    {
        try
        {
            if (string.IsNullOrWhiteSpace(filePath) || !File.Exists(filePath)) return false;
            var fi = new FileInfo(filePath);
            if (fi.Length < 512 || fi.Length > 128L * 1024 * 1024) return false;

            byte[] bytes = File.ReadAllBytes(filePath);
            if (NativeCoreBindings.IsAvailable)
            {
                StormMegaRomInfo info = default;
                fixed (byte* p = bytes)
                {
                    int rc = NativeCoreBindings.storm_mega_inspect_rom_buffer(p, (nuint)bytes.Length, virtualFileName, &info);
                    if (rc == 0 && info.platform != (int)StormPlatform.None)
                    {
                        return true;
                    }
                }
            }

            return TryInspectHeaderFallback(bytes, virtualFileName, out _);
        }
        catch
        {
            return false;
        }
    }

    private async Task<LibretroSystemIndex> GetOrLoadRegionalIndexAsync(string sysKey, CancellationToken ct)
    {
        await _indexLock.WaitAsync(ct).ConfigureAwait(false);
        try
        {
            if (_regionalIndexCache.TryGetValue(sysKey, out var regCached)) return regCached;

            List<string>? lines = _indexCache.TryGetValue(sysKey, out var cached) ? cached : null;
            if (lines == null && sysKey is not ("mame" or "fbneo"))
            {
                string[] bundledCandidates =
                [
                    Path.Combine(AppContext.BaseDirectory, "assets", "boxart_index", $"{sysKey}.txt"),
                    Path.Combine(AppContext.BaseDirectory, "boxart_index", $"{sysKey}.txt"),
                    Path.Combine(StormMegaPaths.CacheDirectory, $"gh_idx_{sysKey}_v2.txt"),
                ];

                foreach (string path in bundledCandidates)
                {
                    if (File.Exists(path) && new FileInfo(path).Length > 128)
                    {
                        var readLines = (await File.ReadAllLinesAsync(path, ct).ConfigureAwait(false))
                            .Select(l => l.Trim())
                            .Where(l => l.Length > 0)
                            .Select(l => l.EndsWith(".png", StringComparison.OrdinalIgnoreCase) ? l : l + ".png")
                            .ToList();
                        if (readLines.Count > 0)
                        {
                            lines = readLines;
                            _indexCache[sysKey] = lines;
                            break;
                        }
                    }
                }
            }

            if (lines == null && sysKey is not ("mame" or "fbneo"))
            {
                string repo = RepoNameForKey(sysKey);
                string apiUrl = $"https://api.github.com/repos/libretro-thumbnails/{repo}/git/trees/master?recursive=1";
                try
                {
                    string json = await _httpClient.GetStringAsync(apiUrl, ct).ConfigureAwait(false);
                    using var doc = JsonDocument.Parse(json);
                    var names = new List<string>(4096);
                    if (doc.RootElement.TryGetProperty("tree", out var tree))
                    {
                        foreach (var item in tree.EnumerateArray())
                        {
                            if (item.TryGetProperty("path", out var pEl))
                            {
                                string p = pEl.GetString() ?? "";
                                if (p.StartsWith("Named_Boxarts/", StringComparison.Ordinal) &&
                                    p.EndsWith(".png", StringComparison.OrdinalIgnoreCase))
                                {
                                    names.Add(p["Named_Boxarts/".Length..]);
                                }
                            }
                        }
                    }
                    if (names.Count > 0)
                    {
                        Directory.CreateDirectory(StormMegaPaths.CacheDirectory);
                        string cacheFile = Path.Combine(StormMegaPaths.CacheDirectory, $"gh_idx_{sysKey}_v2.txt");
                        await File.WriteAllLinesAsync(cacheFile, names, ct).ConfigureAwait(false);
                        lines = names;
                        _indexCache[sysKey] = lines;
                    }
                }
                catch
                {
                }
            }

            var built = BuildRegionalIndex(lines ?? []);
            _regionalIndexCache[sysKey] = built;
            return built;
        }
        finally
        {
            _indexLock.Release();
        }
    }

    private static LibretroSystemIndex BuildRegionalIndex(List<string> lines)
    {
        var idx = new LibretroSystemIndex();
        foreach (string line in lines)
        {
            string trimmed = line.Trim();
            if (trimmed.Length == 0) continue;
            string fileName = trimmed.EndsWith(".png", StringComparison.OrdinalIgnoreCase) ? trimmed : trimmed + ".png";

            string stem = Path.GetFileNameWithoutExtension(fileName);
            string stemBase = s_parensTagRegex.Replace(stem, string.Empty).Trim();
            string norm = NormalizeTitle(stemBase);
            if (string.IsNullOrEmpty(norm)) continue;

            string[] tokens = norm.Split(' ', StringSplitOptions.RemoveEmptyEntries);
            if (tokens.Length == 0) continue;

            var regionTags = ExtractRegionTagsFromLibretroStem(stem);
            int baseScore = ComputeBaseRegionScore(stem);
            var entry = new LibretroIndexEntry(fileName, norm, tokens, regionTags, baseScore);
            idx.Entries.Add(entry);
            if (!idx.ByNormalizedTitle.TryGetValue(norm, out var list))
            {
                list = [];
                idx.ByNormalizedTitle[norm] = list;
            }
            list.Add(entry);
        }
        return idx;
    }

    private static List<string> ExtractRegionTagsFromLibretroStem(string stem)
    {
        var tags = new List<string>();
        if (stem.Contains("USA", StringComparison.OrdinalIgnoreCase)) tags.Add("US");
        if (stem.Contains("Europe", StringComparison.OrdinalIgnoreCase)) tags.Add("EU");
        if (stem.Contains("Japan", StringComparison.OrdinalIgnoreCase)) tags.Add("JP");
        if (stem.Contains("Australia", StringComparison.OrdinalIgnoreCase)) tags.Add("AU");
        if (stem.Contains("World", StringComparison.OrdinalIgnoreCase)) tags.Add("WW");
        if (stem.Contains("Russia", StringComparison.OrdinalIgnoreCase)) tags.Add("RU");
        return tags;
    }

    private static int ComputeBaseRegionScore(string stem)
    {
        if (stem.Contains("(USA, Europe", StringComparison.OrdinalIgnoreCase)) return 50;
        if (stem.Contains("(USA", StringComparison.OrdinalIgnoreCase)) return 40;
        if (stem.Contains("(World", StringComparison.OrdinalIgnoreCase)) return 30;
        if (stem.Contains("(Europe", StringComparison.OrdinalIgnoreCase)) return 20;
        if (stem.Contains("(Japan", StringComparison.OrdinalIgnoreCase)) return 10;
        if (stem.Contains("(Australia", StringComparison.OrdinalIgnoreCase)) return 5;
        return 0;
    }

    private static int ComputeRegionMatchRank(IReadOnlyList<string> entryRegions, IReadOnlyList<string> preferredRegions)
    {
        if (preferredRegions.Count == 0) return 0;
        string primary = preferredRegions[0];
        bool hasPrimary = entryRegions.Contains(primary, StringComparer.OrdinalIgnoreCase);
        if (hasPrimary)
        {
            return entryRegions.Count == 1 ? 100 : 90;
        }
        for (int i = 1; i < preferredRegions.Count; i++)
        {
            if (entryRegions.Contains(preferredRegions[i], StringComparer.OrdinalIgnoreCase))
            {
                return 75 - i;
            }
        }
        if (entryRegions.Contains("WW", StringComparer.OrdinalIgnoreCase)) return 40;
        if (entryRegions.Count == 0) return 20;
        return 0;
    }

    private static List<string> NormalizeRegionList(IEnumerable<string> rawRegions)
    {
        var result = new List<string>();
        foreach (string item in rawRegions)
        {
            if (string.IsNullOrWhiteSpace(item)) continue;
            foreach (string part in item.Split([',', '/', '|'], StringSplitOptions.RemoveEmptyEntries | StringSplitOptions.TrimEntries))
            {
                string norm = NormalizeRegionTag(part);
                if (!string.IsNullOrEmpty(norm) && norm != "RU" && !result.Contains(norm, StringComparer.OrdinalIgnoreCase))
                {
                    result.Add(norm);
                }
            }
        }
        return result;
    }

    private static List<string> ExtractRegionsFromRom(MegaRomRecord rom)
    {
        var regs = new List<string>();
        void AddReg(string r)
        {
            if (!string.IsNullOrEmpty(r) && r != "RU" && !regs.Contains(r, StringComparer.OrdinalIgnoreCase))
            {
                regs.Add(r);
            }
        }

        string upper = (rom.FileName ?? string.Empty).ToUpperInvariant();
        if (upper.Contains("[US]") || upper.Contains("(USA") || upper.Contains("(U)") || upper.Contains("[U]")) AddReg("US");
        if (upper.Contains("[EU]") || upper.Contains("(EUROPE") || upper.Contains("(EUR") || upper.Contains("(E)") || upper.Contains("[E]")) AddReg("EU");
        if (upper.Contains("[JP]") || upper.Contains("(JAPAN") || upper.Contains("(JPN") || upper.Contains("(J)") || upper.Contains("[J]")) AddReg("JP");
        if (upper.Contains("[AU]") || upper.Contains("(AUSTRALIA")) AddReg("AU");
        if (upper.Contains("[WW]") || upper.Contains("(WORLD")) AddReg("WW");

        string romReg = NormalizeRegionTag(rom.Region);
        if (!string.IsNullOrEmpty(romReg) && romReg != "WW" && romReg != "RU") AddReg(romReg);

        string code = (rom.GameCode ?? string.Empty).Trim().ToUpperInvariant();
        if (code.Length == 4)
        {
            switch (code[3])
            {
                case 'E': AddReg("US"); break;
                case 'P':
                case 'D':
                case 'F':
                case 'I':
                case 'S': AddReg("EU"); break;
                case 'J': AddReg("JP"); break;
                case 'U': AddReg("AU"); break;
            }
        }

        if (regs.Count == 0 && !string.IsNullOrEmpty(romReg)) AddReg(romReg);
        return regs;
    }

    private static string NormalizeRegionTag(string? raw)
    {
        if (string.IsNullOrWhiteSpace(raw)) return string.Empty;
        string u = raw.Trim().ToUpperInvariant();
        if (u is "USA" or "US" or "U") return "US";
        if (u is "EUROPE" or "EU" or "EUR" or "E") return "EU";
        if (u is "JAPAN" or "JP" or "JPN" or "J") return "JP";
        if (u is "AUSTRALIA" or "AU" or "AUS") return "AU";
        if (u is "WORLD" or "WW" or "W") return "WW";
        if (u is "RUSSIA" or "RU" or "RUS" or "R") return "RU";
        return u;
    }

    private static LibretroIndexEntry? FindBestIndexEntry(
        LibretroSystemIndex index,
        IEnumerable<string> candidates,
        IReadOnlyList<string> preferredRegions)
    {
        if (index.Entries.Count == 0) return null;

        // Pass 1: Multi-entry exact normalized title lookup, ranked strictly by regionMatchRank FIRST!
        var exactMatches = new List<LibretroIndexEntry>();
        foreach (string cand in candidates)
        {
            string targetNorm = NormalizeTitle(cand);
            if (string.IsNullOrEmpty(targetNorm)) continue;
            if (index.ByNormalizedTitle.TryGetValue(targetNorm, out var variants))
            {
                exactMatches.AddRange(variants);
            }
        }
        if (exactMatches.Count > 0)
        {
            return exactMatches
                .OrderByDescending(e => ComputeRegionMatchRank(e.RegionTags, preferredRegions))
                .ThenByDescending(e => e.BaseRegionScore)
                .First();
        }

        // Pass 2: Fuzzy token Jaccard + containment, ranking high-confidence matches by regionMatchRank FIRST
        LibretroIndexEntry? bestMatch = null;
        int bestTier = 0;
        int bestRegRank = -1;
        double bestScore = 0.0;
        int bestBaseReg = -1;

        foreach (string cand in candidates)
        {
            string targetNorm = NormalizeTitle(cand);
            if (string.IsNullOrEmpty(targetNorm)) continue;

            string[] targetTokens = targetNorm.Split(' ', StringSplitOptions.RemoveEmptyEntries);
            if (targetTokens.Length == 0) continue;

            foreach (var entry in index.Entries)
            {
                int intersect = 0;
                foreach (string tt in targetTokens)
                {
                    if (entry.Tokens.Contains(tt)) intersect++;
                }
                if (intersect == 0) continue;

                double union = targetTokens.Length + entry.Tokens.Length - intersect;
                double jaccard = intersect / union;
                double contain = (double)intersect / Math.Min(targetTokens.Length, entry.Tokens.Length);
                double score = jaccard * 0.72 + contain * 0.28;
                if (entry.NormalizedTitle.StartsWith(targetNorm, StringComparison.Ordinal) ||
                    targetNorm.StartsWith(entry.NormalizedTitle, StringComparison.Ordinal))
                {
                    score += 0.08;
                }
                if (score < 0.58) continue;

                int tier = score >= 0.88 ? 3 : (score >= 0.74 ? 2 : 1);
                int regRank = ComputeRegionMatchRank(entry.RegionTags, preferredRegions);

                bool better = tier > bestTier
                    || (tier == bestTier && regRank > bestRegRank)
                    || (tier == bestTier && regRank == bestRegRank && score > bestScore + 0.001)
                    || (tier == bestTier && regRank == bestRegRank && Math.Abs(score - bestScore) <= 0.001 && entry.BaseRegionScore > bestBaseReg);

                if (better)
                {
                    bestTier = tier;
                    bestRegRank = regRank;
                    bestScore = score;
                    bestBaseReg = entry.BaseRegionScore;
                    bestMatch = entry;
                }
            }
        }

        return bestMatch;
    }

    private static string NormalizeTitle(string input)
    {
        if (string.IsNullOrWhiteSpace(input)) return string.Empty;
        string decomposed = input.Normalize(NormalizationForm.FormD);
        var sb = new StringBuilder(decomposed.Length);
        foreach (char c in decomposed)
        {
            if (CharUnicodeInfo.GetUnicodeCategory(c) != UnicodeCategory.NonSpacingMark)
                sb.Append(c);
        }
        string s = s_parensTagRegex.Replace(sb.ToString(), " ").ToLowerInvariant();
        s = s_yearRegex.Replace(s, " ");
        s = s.Replace("&", " and ").Replace("'", "").Replace("_", " ");
        s = Regex.Replace(s, @"\biii\b", "3");
        s = Regex.Replace(s, @"\bii\b", "2");
        s = Regex.Replace(s, @"\biv\b", "4");
        s = Regex.Replace(s, @"\bvi\b", "6");
        s = s_nonAlnumRegex.Replace(s, " ").Trim();
        return s;
    }

    private static string SanitizeLibretroFileName(string name)
    {
        var sb = new StringBuilder(name.Length);
        foreach (char c in name)
        {
            sb.Append(c is '&' or '*' or '/' or ':' or '`' or '<' or '>' or '?' or '\\' or '|' ? '_' : c);
        }
        return sb.ToString().Trim();
    }
}
