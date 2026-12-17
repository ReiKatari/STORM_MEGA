// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Controls;
using Avalonia.Controls.ApplicationLifetimes;
using Avalonia.Themes.Fluent;
using Avalonia.Threading;
using Storm.AuroraFluid.Kit.Icons;
using Storm.AuroraFluid.Kit.Platform;
using Storm.AuroraFluid.Kit.Services;
using Storm.AuroraFluid.Kit.Themes;
using StormMega.Core.Localization;
using StormMega.UI.Common;
using StormMega.UI.Windows;

namespace StormMega.UI;

public class StormMegaApp : Application
{
    public override void Initialize()
    {
        Styles.Add(new FluentTheme());
    }

    public override void OnFrameworkInitializationCompleted()
    {
        AuroraIconCatalog.VerifyZeroDuplicates();

        var uiState = StormMegaUiState.Instance;
        string savedTheme = uiState.Settings.Theme;
        if (string.IsNullOrWhiteSpace(savedTheme)) savedTheme = AuroraThemeManager.ThemeMidnight;
        string themeKey = savedTheme.Replace("STORM ", "").Trim();
        if (string.Equals(themeKey, "AURORA", StringComparison.OrdinalIgnoreCase))
        {
            themeKey = AuroraThemeManager.ThemeStorm;
        }

        AuroraAccentKind? parsedAccent = Enum.TryParse<AuroraAccentKind>(uiState.Settings.AccentName, true, out var acc) ? acc : null;
        AuroraTypographyPreset? parsedTypo = Enum.TryParse<AuroraTypographyPreset>(uiState.Settings.TypographyName, true, out var typ) ? typ : null;

        AuroraThemeManager.Instance.ApplyTheme(themeKey, parsedAccent, parsedTypo);
        AuroraTactileFeedbackService.Instance.Enabled = uiState.Settings.UiTactileAudioEnabled;

        if (!string.IsNullOrWhiteSpace(uiState.Settings.Language))
        {
            MegaLoc.CurrentLanguage = uiState.Settings.Language;
        }

        if (ApplicationLifetime is IClassicDesktopStyleApplicationLifetime desktop)
        {
            var mainWindow = new StormMegaMainWindow();
            desktop.MainWindow = mainWindow;

            var trayIcon = new TrayIcon { ToolTipText = $"STORM MEGA {MegaLoc.AppVersion}" };
            string iconPath = Path.Combine(AppContext.BaseDirectory, "assets", "AppIcon.ico");
            if (File.Exists(iconPath))
            {
                try { trayIcon.Icon = new WindowIcon(iconPath); } catch { }
            }

            var trayMenu = new NativeMenu();
            trayMenu.Items.Add(new NativeMenuItem($"STORM MEGA {MegaLoc.AppVersion}") { IsEnabled = false });
            var statusItem = new NativeMenuItem(MegaLoc.T("TrayReady")) { IsEnabled = false };
            trayMenu.Items.Add(statusItem);
            trayMenu.Items.Add(new NativeMenuItemSeparator());

            var openItem = new NativeMenuItem(MegaLoc.T("TrayOpenWindow"));
            openItem.Click += (_, _) => AuroraTrayManager.Instance.ShowAndActivate();
            trayMenu.Items.Add(openItem);

            var resumeItem = new NativeMenuItem(MegaLoc.T("TrayContinue"));
            resumeItem.Click += (_, _) =>
            {
                AuroraTrayManager.Instance.ShowAndActivate();
                if (!StormMegaUiState.Instance.IsEmulationActive) StormMegaUiState.Instance.StartEmulation();
                else if (StormMegaUiState.Instance.IsPaused) StormMegaUiState.Instance.TogglePause();
            };
            trayMenu.Items.Add(resumeItem);

            var pauseItem = new NativeMenuItem(MegaLoc.T("TrayPause"));
            pauseItem.Click += (_, _) =>
            {
                if (StormMegaUiState.Instance.IsEmulationActive && !StormMegaUiState.Instance.IsPaused)
                {
                    StormMegaUiState.Instance.TogglePause();
                }
            };
            trayMenu.Items.Add(pauseItem);

            var settingsItem = new NativeMenuItem(MegaLoc.T("TraySettings"));
            settingsItem.Click += (_, _) =>
            {
                AuroraTrayManager.Instance.ShowAndActivate();
                StormMegaUiState.Instance.SetNavSection(NavSectionKind.Settings);
            };
            trayMenu.Items.Add(settingsItem);

            trayMenu.Items.Add(new NativeMenuItemSeparator());
            var exitItem = new NativeMenuItem(MegaLoc.T("TrayExit"));
            exitItem.Click += (_, _) =>
            {
                StormMegaUiState.Instance.StopEmulation();
                AuroraTrayManager.Instance.RequestExit();
            };
            trayMenu.Items.Add(exitItem);
            trayIcon.Menu = trayMenu;

            void RefreshTrayMenu()
            {
                Dispatcher.UIThread.Post(() =>
                {
                    var state = StormMegaUiState.Instance;
                    bool active = state.IsEmulationActive;
                    bool paused = state.IsPaused;

                    if (active && state.SelectedRom != null)
                    {
                        statusItem.Header = paused
                            ? $"{state.SelectedRom.Title} ({MegaLoc.T("MenuPause")})"
                            : state.SelectedRom.Title;
                    }
                    else
                    {
                        statusItem.Header = MegaLoc.T("TrayReady");
                    }

                    openItem.Header = MegaLoc.T("TrayOpenWindow");
                    resumeItem.Header = MegaLoc.T("TrayContinue");
                    resumeItem.IsEnabled = !active || paused || state.SelectedRom != null;
                    pauseItem.Header = MegaLoc.T("TrayPause");
                    pauseItem.IsEnabled = active && !paused;
                    settingsItem.Header = MegaLoc.T("TraySettings");
                    exitItem.Header = MegaLoc.T("TrayExit");
                });
            }

            AuroraLocalizationService.Instance.SetLanguageCode(MegaLoc.CurrentLanguage);
            MegaLoc.LanguageChanged += lang =>
            {
                AuroraLocalizationService.Instance.SetLanguageCode(lang);
                RefreshTrayMenu();
            };
            uiState.EmulationStarted += _ => RefreshTrayMenu();
            uiState.EmulationStopped += RefreshTrayMenu;
            uiState.StateChanged += RefreshTrayMenu;
            RefreshTrayMenu();

            TrayIcon.SetIcons(this, new TrayIcons { trayIcon });
            AuroraTrayManager.Instance.AttachToWindow(
                mainWindow,
                "STORM MEGA",
                MegaLoc.AppVersion,
                trayIcon,
                onShowRequested: () =>
                {
                    StormMegaUiState.Instance.SetHiddenToTray(false);
                    mainWindow.Activate();
                },
                shouldCloseToTray: () => StormMegaUiState.Instance.Settings.MinimizeToTrayOnClose);

            mainWindow.Closing += (_, _) =>
            {
                bool minimizingToTray = StormMegaUiState.Instance.Settings.MinimizeToTrayOnClose &&
                                        !AuroraTrayManager.Instance.IsExitRequestedFromTray;
                if (minimizingToTray)
                {
                    StormMegaUiState.Instance.SetHiddenToTray(true);
                }
                else
                {
                    StormMegaUiState.Instance.StopEmulation();
                    StormMegaUiState.Instance.Emulator.Dispose();
                }
            };
        }

        base.OnFrameworkInitializationCompleted();
    }
}
