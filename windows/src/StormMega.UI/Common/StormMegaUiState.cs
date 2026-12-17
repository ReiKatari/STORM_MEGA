// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia.Media;
using StormMega.Core.Configuration;
using StormMega.Core.Engine;
using StormMega.Core.Library;
using StormMega.Core.Localization;
using StormMega.Core.Native;
using StormMega.Core.Subsystems;

namespace StormMega.UI.Common;

public enum NavSectionKind
{
    Library = 0,
    Favorites = 1,
    Recent = 2,
    SkinsAndOverlays = 3,
    Achievements = 4,
    Settings = 5,
    Catalog = 6,
    Netplay = 7,
    Stats = 8,
}

public enum MegaViewMode
{
    BentoCards = 0,
    CollectorTable = 1,
}

public sealed class StormMegaUiState
{
    private static readonly Lazy<StormMegaUiState> s_instance = new(() => new StormMegaUiState());
    public static StormMegaUiState Instance => s_instance.Value;

    public MegaAppSettings Settings { get; }
    public MegaRomLibrary Library { get; }
    public MegaEmulatorSession Emulator { get; }
    public MegaCheatService Cheats { get; }
    public RetroAchievementsService RetroAchievements { get; }
    public SgwCatalogService CatalogService { get; }

    public IReadOnlyList<SgwCatalogGame> CatalogGames { get; private set; } = [];
    public IReadOnlyDictionary<string, SgwGameUpdateInfo> AvailableRomUpdates { get; private set; } =
        new Dictionary<string, SgwGameUpdateInfo>(StringComparer.OrdinalIgnoreCase);

    public NavSectionKind ActiveNavSection { get; private set; } = NavSectionKind.Library;
    public MegaPlatformFilter ActiveFilter { get; private set; } = MegaPlatformFilter.All;
    public string? ActiveModFilter { get; private set; }
    public MegaSortMode ActiveSort { get; private set; } = MegaSortMode.Title;
    public MegaViewMode ActiveViewMode { get; private set; } = MegaViewMode.BentoCards;
    public string SearchQuery { get; private set; } = string.Empty;

    private readonly object _metricsLock = new();
    private MegaFrameMetrics _lastMetrics;

    public MegaRomRecord? SelectedRom { get; private set; }
    public bool IsEmulationActive { get; private set; }
    public bool IsPaused { get; private set; }
    public bool IsHiddenToTray { get; private set; }
    public bool IsFullscreen { get; private set; }
    public MegaFrameMetrics LastMetrics
    {
        get { lock (_metricsLock) return _lastMetrics; }
        set { lock (_metricsLock) _lastMetrics = value; }
    }

    public event Action? StateChanged;
    public event Action<MegaRomRecord?>? RomSelected;
    public event Action<MegaRomRecord>? EmulationStarted;
    public event Action? EmulationStopped;
    public event Action<NavSectionKind>? NavSectionChanged;
    public event Action? FilterChanged;
    public event Action? SkinOrOverlayChanged;
    public event Action? UiScaleChanged;
    public event Action? FullscreenToggled;
    public event Action<bool>? FullscreenChanged;
    public event Action<bool>? UpdateCheckRequested;
    public event Action<MegaRomRecord, int>? RomModalRequested;
    public event Action<MegaRomRecord>? CoverViewerRequested;
    public event Action<bool>? HiddenToTrayChanged;
    public event Action? SettingsSaved;
    public event Action<string>? StatusNotification;
    public event Action? RomUpdatesChanged;
    public event Action<int>? SettingsTabRequested;
    public event Action<int?>? OpenSettingsWindowRequested;
    public void RequestOpenSettingsWindow(int? tabIndex = null) => OpenSettingsWindowRequested?.Invoke(tabIndex);
    public event Action? CatalogUpdatesRequested;
    public event Action<MegaRomRecord>? DeleteRomRequested;
    public event Action<MegaRomRecord>? CloudLaunchRequested;

    public void RequestDeleteRom(MegaRomRecord rom) => DeleteRomRequested?.Invoke(rom);
    public void RequestCloudLaunch(MegaRomRecord rom) => CloudLaunchRequested?.Invoke(rom);

    public void SetSgwDirectPlayEnabled(bool enabled)
    {
        Settings.SgwDirectPlayEnabled = enabled;
        MegaSettingsStore.Save(Settings);
        if (enabled && CatalogGames.Count == 0)
        {
            _ = RefreshCatalogAndUpdatesAsync(forceRefresh: false);
        }
        FilterChanged?.Invoke();
        StateChanged?.Invoke();
    }

    private StormMegaUiState()
    {
        Settings = MegaSettingsStore.Load();
        Library = new MegaRomLibrary();
        Emulator = new MegaEmulatorSession();
        Cheats = new MegaCheatService();
        RetroAchievements = new RetroAchievementsService();
        CatalogService = new SgwCatalogService();

        Library.SyncFavoritesAndRecents(Settings);
        SyncServicesFromSettings();

        Library.LibraryChanged += () =>
        {
            Library.SyncFavoritesAndRecents(Settings);
            if (Settings.ShowLibretroCovers)
            {
                _ = Library.PreloadAllMissingCoversAsync();
            }
            void NotifyOnUi()
            {
                if (SelectedRom == null && Library.AllRoms.Count > 0)
                {
                    var continueRom = Library.AllRoms
                        .Where(r => r.LastPlayedUtc.HasValue)
                        .OrderByDescending(r => r.LastPlayedUtc!.Value)
                        .FirstOrDefault() ?? Library.AllRoms[0];
                    SelectRom(continueRom);
                }
                RecomputeLibraryUpdates();
                StateChanged?.Invoke();
            }
            if (Avalonia.Threading.Dispatcher.UIThread.CheckAccess())
            {
                NotifyOnUi();
            }
            else
            {
                Avalonia.Threading.Dispatcher.UIThread.Post(NotifyOnUi);
            }
        };

        Emulator.FrameCompleted += metrics => LastMetrics = metrics;
        Emulator.StatusMessage += msg => NotifyStatus(msg);
    }

    public void SyncServicesFromSettings()
    {
        RetroAchievements.Username = Settings.RetroAchievementsUsername;
        RetroAchievements.Token = Settings.RetroAchievementsToken;
        RetroAchievements.IsHardcoreMode = Settings.RetroAchievementsHardcoreMode;
        RetroAchievements.IsRichPresenceEnabled = Settings.RetroAchievementsRichPresence;
        RetroAchievements.Points = Settings.RetroAchievementsPoints;
        RetroAchievements.SoftcorePoints = Settings.RetroAchievementsSoftcorePoints;
        RetroAchievements.Rank = Settings.RetroAchievementsRank;
        RetroAchievements.IsEnabled = Settings.RetroAchievementsEnabled;
        RetroAchievements.IsEncoreMode = Settings.RetroAchievementsEncoreMode;
        RetroAchievements.IsUnofficialEnabled = Settings.RetroAchievementsUnofficial;
        RetroAchievements.NotificationsEnabled = Settings.RetroAchievementsNotifications;
        RetroAchievements.LeaderboardsEnabled = Settings.RetroAchievementsLeaderboards;
        RetroAchievements.ShowLeaderboardPopups = Settings.RetroAchievementsShowLeaderboardPopups;
    }

    public void SetHardcoreModeFromUi(bool enabled)
    {
        Settings.RetroAchievementsHardcoreMode = enabled;
        if (enabled)
        {
            Settings.RetroAchievementsRichPresence = true;
            Settings.RetroAchievementsLeaderboards = true;
            Settings.RetroAchievementsUnofficial = false;
        }
        SyncServicesFromSettings();
        MegaSettingsStore.Save(Settings);
        if (IsEmulationActive)
        {
            Emulator.SetHardcoreMode(enabled, Settings, Cheats, RetroAchievements);
        }
        SettingsSaved?.Invoke();
        StateChanged?.Invoke();
    }

    public void SaveSettings(bool notify = false)
    {
        MegaSettingsStore.Save(Settings);
        SyncServicesFromSettings();
        if (IsEmulationActive)
        {
            Emulator.ApplySettings(Settings, RetroAchievements.IsHardcoreMode);
        }
        SettingsSaved?.Invoke();
        SkinOrOverlayChanged?.Invoke();
        if (notify) NotifyStatus(MegaLoc.T("UiConfigSaved"));
    }

    public void NotifyStatus(string message) => StatusNotification?.Invoke(message ?? string.Empty);

    public void SelectRom(MegaRomRecord? rom)
    {
        SelectedRom = rom;
        if (Avalonia.Threading.Dispatcher.UIThread.CheckAccess())
        {
            RomSelected?.Invoke(rom);
        }
        else
        {
            Avalonia.Threading.Dispatcher.UIThread.Post(() => RomSelected?.Invoke(rom));
        }
        if (rom != null && Settings.ShowLibretroCovers && string.IsNullOrWhiteSpace(rom.CoverLocalPath))
        {
            _ = Library.EnsureCoverArtAsync(rom);
        }
    }

    public void RequestSettingsTab(int tabIndex)
    {
        if (Avalonia.Threading.Dispatcher.UIThread.CheckAccess())
        {
            SettingsTabRequested?.Invoke(tabIndex);
        }
        else
        {
            Avalonia.Threading.Dispatcher.UIThread.Post(() => SettingsTabRequested?.Invoke(tabIndex));
        }
    }

    public void SetNavSection(NavSectionKind section)
    {
        ActiveNavSection = section;
        if (section == NavSectionKind.Favorites)
        {
            ActiveFilter = MegaPlatformFilter.Favorites;
            FilterChanged?.Invoke();
        }
        else if (section is NavSectionKind.Library or NavSectionKind.Recent && ActiveFilter == MegaPlatformFilter.Favorites)
        {
            ActiveFilter = MegaPlatformFilter.All;
            FilterChanged?.Invoke();
        }
        NavSectionChanged?.Invoke(section);
        StateChanged?.Invoke();
    }

    public void SetFilter(MegaPlatformFilter filter)
    {
        ActiveFilter = filter;
        if (filter == MegaPlatformFilter.All)
        {
            ActiveModFilter = null;
        }
        FilterChanged?.Invoke();
        StateChanged?.Invoke();
    }

    public void SetModFilter(string? modFilter)
    {
        ActiveModFilter = string.Equals(ActiveModFilter, modFilter, StringComparison.OrdinalIgnoreCase)
            ? null
            : (string.IsNullOrWhiteSpace(modFilter) ? null : modFilter);
        FilterChanged?.Invoke();
        StateChanged?.Invoke();
    }

    public void SetSort(MegaSortMode sort)
    {
        ActiveSort = sort;
        FilterChanged?.Invoke();
        StateChanged?.Invoke();
    }

    public void SetViewMode(MegaViewMode mode)
    {
        ActiveViewMode = mode;
        StateChanged?.Invoke();
    }

    public void SetSearchQuery(string query)
    {
        SearchQuery = query ?? string.Empty;
        FilterChanged?.Invoke();
        StateChanged?.Invoke();
    }

    public void ToggleFavorite(MegaRomRecord rom)
    {
        if (rom.IsCloudSgw)
        {
            bool next = !rom.IsFavorite;
            rom.IsFavorite = next;
            Settings.CloudFavoriteKeys.RemoveAll(k => string.Equals(k, rom.FilePath, StringComparison.OrdinalIgnoreCase));
            if (next) Settings.CloudFavoriteKeys.Add(rom.FilePath);
            MegaSettingsStore.Save(Settings);
            StateChanged?.Invoke();
            return;
        }
        Library.ToggleFavorite(rom, Settings);
        MegaSettingsStore.Save(Settings);
        StateChanged?.Invoke();
    }

    public bool DeleteLocalRom(MegaRomRecord rom)
    {
        if (rom.IsCloudSgw || rom.FilePath.StartsWith("sgw://", StringComparison.OrdinalIgnoreCase))
        {
            NotifyStatus(MegaLoc.T("ErrDeleteCloudBlocked"));
            return false;
        }
        if (IsEmulationActive && string.Equals(Emulator.ActiveRomKey, rom.StorageKey, StringComparison.OrdinalIgnoreCase))
        {
            StopEmulation();
        }
        string title = rom.GetDisplayTitle();
        bool wasSelected = SelectedRom != null && string.Equals(SelectedRom.FilePath, rom.FilePath, StringComparison.OrdinalIgnoreCase);
        if (!Library.DeleteLocalRom(rom, Settings, out var err))
        {
            NotifyStatus(string.IsNullOrWhiteSpace(err) ? MegaLoc.T("ErrDeleteCloudBlocked") : err);
            return false;
        }
        if (wasSelected)
        {
            SelectRom(Library.AllRoms.FirstOrDefault());
        }
        RecomputeLibraryUpdates();
        NotifyStatus(MegaLoc.Format("ToastGameDeletedFmt", title));
        StateChanged?.Invoke();
        return true;
    }

    public bool StartEmulation(MegaRomRecord? rom = null)
    {
        var target = rom ?? SelectedRom;
        if (target == null)
        {
            NotifyStatus(MegaLoc.T("UiSelectOrDropRom"));
            return false;
        }

        if (target.IsCloudSgw || target.FilePath.StartsWith("sgw://", StringComparison.OrdinalIgnoreCase))
        {
            SelectRom(target);
            if (CloudLaunchRequested != null)
            {
                CloudLaunchRequested.Invoke(target);
                return true;
            }
            return false;
        }

        return StartEmulationInternal(target, overrideRomPath: null);
    }

    public bool StartStreamedEmulation(MegaRomRecord cloudRom, string streamedLocalPath)
    {
        SelectRom(cloudRom);
        return StartEmulationInternal(cloudRom, overrideRomPath: streamedLocalPath);
    }

    private bool StartEmulationInternal(MegaRomRecord target, string? overrideRomPath)
    {
        SelectRom(target);
        bool ok = Emulator.LoadAndStartRom(target, Settings, Cheats, RetroAchievements, overrideRomPath);
        if (!ok)
        {
            NotifyStatus(MegaLoc.Format("UiLaunchFailedFmt", target.FileName));
            return false;
        }

        if (!target.IsCloudSgw)
        {
            Library.RecordPlay(target, Settings);
        }
        string hashPath = !string.IsNullOrWhiteSpace(overrideRomPath) ? overrideRomPath : target.FilePath;
        string raHash = !string.IsNullOrWhiteSpace(Emulator.LoadedRaHash)
            ? Emulator.LoadedRaHash
            : target.RaHash;
        if (string.IsNullOrWhiteSpace(raHash) && File.Exists(hashPath))
        {
            raHash = RetroAchievements.ComputeRomHash(hashPath, target.Platform);
        }
        if (!string.IsNullOrWhiteSpace(raHash))
        {
            target.RaHash = raHash;
        }
        if (RetroAchievements.IsEnabled && RetroAchievements.IsLoggedIn && !string.IsNullOrWhiteSpace(raHash))
        {
            _ = Task.Run(async () =>
            {
                var session = await RetroAchievements.FetchGameSessionAsync(raHash).ConfigureAwait(false);
                if (session != null && IsEmulationActive)
                {
                    await Emulator.ActivateRaSessionAsync(session, raHash).ConfigureAwait(false);
                    NotifyStatus(MegaLoc.Format("UiRaSummaryFmt", session.GameTitle, session.UnlockedCount, session.TotalCount, session.EarnedPoints));
                }
            });
        }

        MegaSettingsStore.Save(Settings);
        IsEmulationActive = true;
        IsPaused = false;
        EmulationStarted?.Invoke(target);
        StateChanged?.Invoke();
        return true;
    }

    public void StartRomFromPath(string romPath)
    {
        var rec = Library.ImportSingleFile(romPath);
        if (rec != null)
        {
            StartEmulation(rec);
        }
        else
        {
            NotifyStatus(MegaLoc.Format("UiUnsupportedFileFmt", Path.GetFileName(romPath)));
        }
    }

    public void StopEmulation()
    {
        Emulator.Stop();
        IsEmulationActive = false;
        IsPaused = false;
        EmulationStopped?.Invoke();
        StateChanged?.Invoke();
    }

    public void TogglePause()
    {
        if (!IsEmulationActive) return;
        IsPaused = !IsPaused;
        Emulator.SetPaused(IsPaused);
        StateChanged?.Invoke();
    }

    public void SetPaused(bool paused)
    {
        if (!IsEmulationActive) return;
        IsPaused = paused;
        Emulator.SetPaused(paused);
        StateChanged?.Invoke();
    }

    public void SetHiddenToTray(bool hidden)
    {
        if (IsHiddenToTray == hidden) return;
        IsHiddenToTray = hidden;
        if (IsEmulationActive)
        {
            Emulator.SetPaused(hidden || IsPaused);
        }
        HiddenToTrayChanged?.Invoke(hidden);
        StateChanged?.Invoke();
    }

    public void ApplyLiveCheats()
    {
        if (!IsEmulationActive || Emulator.NativeContext == nint.Zero) return;
        bool allowed = !Emulator.IsHardcoreMode && RetroAchievements.IsFeatureAllowedInCurrentMode("cheats");
        Cheats.ApplyToNative(Emulator.NativeContext, allowed);
    }

    public void NotifySkinOrOverlayChanged()
    {
        MegaSettingsStore.Save(Settings);
        if (IsEmulationActive)
        {
            Emulator.ApplySettings(Settings, RetroAchievements.IsHardcoreMode);
        }
        SkinOrOverlayChanged?.Invoke();
        StateChanged?.Invoke();
    }

    public void NotifyUiScaleChanged() => UiScaleChanged?.Invoke();
    public void RequestToggleFullscreen() => FullscreenToggled?.Invoke();

    public void SetFullscreen(bool active)
    {
        IsFullscreen = active;
        FullscreenChanged?.Invoke(active);
    }

    public void RequestUpdateCheck(bool manual = true) => UpdateCheckRequested?.Invoke(manual);
    public void RequestCatalogUpdates()
    {
        SetNavSection(NavSectionKind.Catalog);
        CatalogUpdatesRequested?.Invoke();
    }
    public void RequestRomModal(MegaRomRecord rom, int tabIndex = 0) => RomModalRequested?.Invoke(rom, tabIndex);
    public void RequestCoverViewer(MegaRomRecord rom) => CoverViewerRequested?.Invoke(rom);

    public SgwGameUpdateInfo? GetUpdateForRom(MegaRomRecord? rom)
    {
        if (rom == null || rom.IsCloudSgw || string.IsNullOrWhiteSpace(rom.FilePath)) return null;
        return AvailableRomUpdates.TryGetValue(rom.FilePath, out var info) ? info : null;
    }

    public void RecomputeLibraryUpdates()
    {
        if (CatalogGames.Count == 0)
        {
            AvailableRomUpdates = new Dictionary<string, SgwGameUpdateInfo>(StringComparer.OrdinalIgnoreCase);
            RomUpdatesChanged?.Invoke();
            return;
        }
        AvailableRomUpdates = CatalogService.FindUpdatesForLibrary(Library.AllRoms, CatalogGames);
        RomUpdatesChanged?.Invoke();
    }

    public async Task RefreshCatalogAndUpdatesAsync(bool forceRefresh = false, CancellationToken ct = default)
    {
        var games = await CatalogService.GetCatalogAsync(forceRefresh, ct).ConfigureAwait(false);
        CatalogGames = games;
        var updates = CatalogService.FindUpdatesForLibrary(Library.AllRoms, games);
        AvailableRomUpdates = updates;
        await Avalonia.Threading.Dispatcher.UIThread.InvokeAsync(() =>
        {
            RomUpdatesChanged?.Invoke();
            StateChanged?.Invoke();
        });
    }

    public async Task<SgwDownloadResult> DownloadCatalogGameAsync(
        SgwCatalogGame game,
        MegaRomRecord? replacingRom = null,
        IProgress<SgwDownloadProgress>? progress = null,
        CancellationToken ct = default)
    {
        if (replacingRom != null && IsEmulationActive &&
            string.Equals(Emulator.ActiveRomKey, replacingRom.FileName, StringComparison.OrdinalIgnoreCase))
        {
            await Avalonia.Threading.Dispatcher.UIThread.InvokeAsync(StopEmulation);
        }

        bool wasSelected = replacingRom != null && SelectedRom != null &&
                           string.Equals(SelectedRom.FilePath, replacingRom.FilePath, StringComparison.OrdinalIgnoreCase);

        var res = await CatalogService.DownloadOrUpdateRomAsync(game, Settings, Library, replacingRom, progress, ct).ConfigureAwait(false);
        if (res.Success)
        {
            var refreshedUpdates = CatalogGames.Count > 0
                ? CatalogService.FindUpdatesForLibrary(Library.AllRoms, CatalogGames)
                : new Dictionary<string, SgwGameUpdateInfo>(StringComparer.OrdinalIgnoreCase);
            AvailableRomUpdates = refreshedUpdates;

            await Avalonia.Threading.Dispatcher.UIThread.InvokeAsync(() =>
            {
                if (wasSelected && res.NewRecord != null)
                {
                    SelectRom(res.NewRecord);
                }
                RomUpdatesChanged?.Invoke();
                StateChanged?.Invoke();
                NotifyStatus(string.Format(System.Globalization.CultureInfo.InvariantCulture,
                    StormMega.Core.Localization.MegaLoc.T("CatalogDoneMsgFmt"),
                    res.NewRecord?.GetDisplayTitle() ?? game.Title));
            });
        }
        return res;
    }

    public (int TotalModCount, List<(string Tag, int Count)> Options) GetAvailableModOptions()
        => RomModTagExtractor.CollectAvailableModOptions(Library.AllRoms);

    public IReadOnlyList<MegaRomRecord> GetFilteredRoms()
    {
        var source = SgwDirectPlayService.MergeCatalogWithLocalRoms(Library.AllRoms, CatalogGames, CatalogService, Settings);
        var list = MegaRomLibrary.ApplyQuery(source, SearchQuery, ActiveFilter, ActiveSort);
        if (!string.IsNullOrWhiteSpace(ActiveModFilter))
        {
            list = list.Where(r => RomModTagExtractor.MatchesFilter(r.FileName, r.Title, ActiveModFilter)).ToList();
        }
        if (ActiveNavSection == NavSectionKind.Favorites)
        {
            return list.Where(r => r.IsFavorite).ToList();
        }
        if (ActiveNavSection == NavSectionKind.Recent)
        {
            return list.Where(r => r.PlayCount > 0).OrderByDescending(r => r.LastPlayedUtc).ToList();
        }
        return list;
    }

    public static Color GetPlatformBadgeColor(StormPlatform platform) => platform switch
    {
        StormPlatform.Genesis => Color.Parse("#DC2626"),
        StormPlatform.MegaDrive => Color.Parse("#2563EB"),
        StormPlatform.SegaCd => Color.Parse("#06B6D4"),
        StormPlatform.Sega32X => Color.Parse("#F97316"),
        StormPlatform.MasterSystem => Color.Parse("#EF4444"),
        StormPlatform.MarkIII => Color.Parse("#B91C1C"),
        StormPlatform.GameGear => Color.Parse("#38BDF8"),
        StormPlatform.Sg1000 => Color.Parse("#D97706"),
        StormPlatform.Sc3000 => Color.Parse("#10B981"),
        StormPlatform.Pico => Color.Parse("#EC4899"),
        StormPlatform.Nomad => Color.Parse("#6366F1"),
        StormPlatform.MegaCd => Color.Parse("#06B6D4"),
        StormPlatform.Sg1000II => Color.Parse("#D97706"),
        StormPlatform.Beena => Color.Parse("#EC4899"),
        StormPlatform.TeraDrive => Color.Parse("#6366F1"),
        StormPlatform.SystemE or StormPlatform.SystemC or StormPlatform.SystemC2 or StormPlatform.MegaTech or StormPlatform.MegaPlay or StormPlatform.SegaArcade => Color.Parse("#FACC15"),
        _ => Color.Parse("#64748B"),
    };
}
