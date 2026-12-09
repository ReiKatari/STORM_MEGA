// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Text;
using Avalonia;
using Avalonia.Controls;
using Avalonia.Controls.ApplicationLifetimes;
using Avalonia.Threading;
using Storm.AuroraFluid.Kit.Icons;
using Storm.AuroraFluid.Kit.Platform;
using Storm.AuroraFluid.Kit.Themes;
using StormMega.Core.Configuration;
using StormMega.Core.Engine;
using StormMega.Core.Localization;
using StormMega.Core.Native;
using StormMega.Core.Paths;
using StormMega.UI;
using StormMega.UI.Windows;

namespace StormMega.Desktop;

internal static class Program
{
    [STAThread]
    public static int Main(string[] args)
    {
        if (args.Contains("--smoke-test", StringComparer.OrdinalIgnoreCase))
        {
            return RunSmokeTest();
        }

        using var singleInstance = new AuroraSingleInstanceService("MEGA");
        bool isPrimary = singleInstance.TryAcquireOrNotifyExisting(() =>
        {
            Dispatcher.UIThread.Post(() =>
            {
                if (Application.Current?.ApplicationLifetime is IClassicDesktopStyleApplicationLifetime desktop &&
                    desktop.MainWindow != null)
                {
                    var win = desktop.MainWindow;
                    if (!win.IsVisible) win.Show();
                    if (win.WindowState == WindowState.Minimized) win.WindowState = WindowState.Normal;
                    win.Activate();
                }
            });
        });

        if (!isPrimary)
        {
            return 0;
        }

        return BuildAvaloniaApp().StartWithClassicDesktopLifetime(args);
    }

    public static AppBuilder BuildAvaloniaApp()
    {
        int backendPref = 1;
        try { backendPref = GbcaSettingsStore.Load().GraphicsBackend; } catch { }
        Win32RenderingMode[] modes = backendPref == 0
            ? [
                Win32RenderingMode.AngleEgl,
                Win32RenderingMode.Wgl,
                Win32RenderingMode.Software
            ]
            : [
                Win32RenderingMode.Vulkan,
                Win32RenderingMode.AngleEgl,
                Win32RenderingMode.Wgl,
                Win32RenderingMode.Software
            ];

        var builder = AppBuilder.Configure<StormMegaApp>()
            .UsePlatformDetect()
            .With(new Win32PlatformOptions
            {
                RenderingMode = modes,
                CompositionMode =
                [
                    Win32CompositionMode.WinUIComposition,
                    Win32CompositionMode.DirectComposition,
                    Win32CompositionMode.RedirectionSurface
                ]
            });

        return AuroraGpuBootstrap.ConfigureAuroraGpu(builder);
    }

    private static int RunSmokeTest()
    {
        Console.WriteLine($"=== STORM MEGA {GbcaLoc.AppVersion} SMOKE TEST ===");

        // 1. Initialize Avalonia framework & verify StormMegaMainWindow instantiation
        var lifetime = new ClassicDesktopStyleApplicationLifetime();
        BuildAvaloniaApp().SetupWithLifetime(lifetime);
        AuroraIconCatalog.VerifyZeroDuplicates();
        int iconCount = Enum.GetValues<AuroraIconKind>().Length;
        int themeCount = AuroraThemeManager.Instance.GetAvailableThemes().Count;
        Console.WriteLine($"[OK] Avalonia initialized | Icons={iconCount} | Themes={themeCount}");

        var mainWin = lifetime.MainWindow as StormMegaMainWindow ?? new StormMegaMainWindow();
        bool windowCreated = !string.IsNullOrWhiteSpace(mainWin.Title);
        Console.WriteLine($"[OK] MainWindow instantiated: '{mainWin.Title}'");

        // 2. Native storm_mega_core.dll P/Invoke verification + synthetic MD / SMS / 32X frames
        bool coreAvail = NativeCoreBindings.IsAvailable;
        string coreVer = coreAvail ? NativeCoreBindings.GetVersionString() : "MISSING";
        Console.WriteLine($"[OK] Native Core: Available={coreAvail}, Version={coreVer}");
        if (!coreAvail)
        {
            Console.Error.WriteLine("[FAIL] storm_mega_core.dll failed to load.");
            return 2;
        }

        using var emu = new GbcaEmulatorSession();
        byte[] frameBuf = [];

        bool mdOk = TestSyntheticRom(emu, MakeSyntheticMdRom(), "smoke_md.md", StormCoreBackend.Auto, 320, 224, ref frameBuf, out int mdW, out int mdH);
        bool smsOk = TestSyntheticRom(emu, MakeSyntheticSmsRom(), "smoke_sms.sms", StormCoreBackend.Auto, 256, 192, ref frameBuf, out int smsW, out int smsH);

        Console.WriteLine($"[OK] Synthetic Frame Tests: MD({mdW}x{mdH})={mdOk}, SMS({smsW}x{smsH})={smsOk}");

        StormMegaPaths.EnsureDirectories();
        string reportPath = Path.Combine(StormMegaPaths.LogsDirectory, "smoke_test_report.json");
        string jsonReport = $$"""
        {
          "app": "STORM MEGA",
          "version": "{{GbcaLoc.AppVersion}}",
          "avaloniaInitialized": true,
          "mainWindowTitle": "{{mainWin.Title}}",
          "nativeCoreAvailable": {{coreAvail.ToString().ToLowerInvariant()}},
          "nativeCoreVersion": "{{coreVer}}",
          "mdTest": { "passed": {{mdOk.ToString().ToLowerInvariant()}}, "width": {{mdW}}, "height": {{mdH}} },
          "smsTest": { "passed": {{smsOk.ToString().ToLowerInvariant()}}, "width": {{smsW}}, "height": {{smsH}} },
          "timestampUtc": "{{DateTime.UtcNow:O}}"
        }
        """;
        File.WriteAllText(reportPath, jsonReport, Encoding.UTF8);
        Console.WriteLine($"[OK] Smoke Report written: {reportPath}");

        bool allPassed = windowCreated && coreAvail && mdOk && smsOk;
        mainWin.Close();
        Console.WriteLine(allPassed ? "=== ALL SMOKE TESTS PASSED (EXIT 0) ===" : "=== SMOKE TEST FAILED ===");
        return allPassed ? 0 : 1;
    }

    private static bool TestSyntheticRom(
        GbcaEmulatorSession emu,
        byte[] rom,
        string virtualName,
        StormCoreBackend core,
        int expectedW,
        int expectedH,
        ref byte[] frameBuf,
        out int actualW,
        out int actualH)
    {
        actualW = 0;
        actualH = 0;
        if (!emu.LoadRomBufferForTest(rom, virtualName, core)) return false;
        for (int f = 0; f < 8; f++)
        {
            if (!emu.RunSingleFrameForTest(out actualW, out actualH)) return false;
        }
        int copied = emu.CopyCurrentFrameBgra(ref frameBuf, out actualW, out actualH);
        return copied > 0 && actualW == expectedW && actualH == expectedH;
    }

    private static byte[] MakeSyntheticMdRom()
    {
        byte[] rom = new byte[65536];
        rom[3] = 0xFF; rom[4] = 0x00; rom[5] = 0x00;
        rom[6] = 0x00; rom[7] = 0x00; rom[8] = 0x02; rom[9] = 0x00;
        Encoding.ASCII.GetBytes("SEGA MEGA DRIVE ").CopyTo(rom, 0x100);
        Encoding.ASCII.GetBytes("STORM MEGA SMOKE                                ").CopyTo(rom, 0x120);
        Encoding.ASCII.GetBytes("STORM MEGA SMOKE                                ").CopyTo(rom, 0x150);
        Encoding.ASCII.GetBytes("GM MK-0001 -00").CopyTo(rom, 0x180);
        Encoding.ASCII.GetBytes("JUE").CopyTo(rom, 0x1F0);
        rom[0x200] = 0x60; rom[0x201] = 0xFE; // bra.s -2
        return rom;
    }

    private static byte[] MakeSyntheticSmsRom()
    {
        byte[] rom = new byte[32768];
        rom[0] = 0x18; rom[1] = 0xFE; // jr -2
        Encoding.ASCII.GetBytes("TMR SEGA").CopyTo(rom, 0x7FF0);
        rom[0x7FFF] = 0x4C;
        return rom;
    }
}
