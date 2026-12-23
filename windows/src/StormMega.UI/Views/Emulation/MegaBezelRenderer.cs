// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Collections.Concurrent;
using System.Text.Json;
using Avalonia;
using Avalonia.Media.Imaging;
using Avalonia.Platform;
using SkiaSharp;
using StormMega.Core.Configuration;
using StormMega.Core.Native;
using StormMega.Core.Paths;

namespace StormMega.UI.Views.Emulation;

/// <summary>
/// Per-system multi-variant auto-adapting bezel renderer (Landscape side-art pillars / Portrait header + lower deck)
/// with per-platform WebP bezels and custom PNG/WebP import support.
/// </summary>
public static class MegaBezelRenderer
{
    private static readonly ConcurrentDictionary<string, SKBitmap?> s_studioBezelCache = new();
    private static volatile Dictionary<string, BezelCutoutSpec>? s_manifestCache;

    private readonly record struct BezelCutoutSpec(
        float Left,
        float Top,
        float Right,
        float Bottom,
        float PortraitLeft,
        float PortraitTop,
        float PortraitRight,
        float PortraitBottom);

    private static string PlatformKeyFor(StormPlatform platform) => platform switch
    {
        StormPlatform.Genesis => "genesis",
        StormPlatform.MegaDrive => "mega_drive",
        StormPlatform.Nomad => "nomad",
        StormPlatform.TeraDrive => "teradrive",
        StormPlatform.SegaCd => "sega_cd",
        StormPlatform.MegaCd => "mega_cd",
        StormPlatform.Sega32X => "sega_32x",
        StormPlatform.MasterSystem => "master_system",
        StormPlatform.MarkIII => "mark_iii",
        StormPlatform.GameGear => "game_gear",
        StormPlatform.Sg1000 => "sg_1000",
        StormPlatform.Sg1000II => "sg_1000_ii",
        StormPlatform.Sc3000 => "sc_3000",
        StormPlatform.Pico => "pico",
        StormPlatform.Beena => "beena",
        StormPlatform.SystemE => "system_e",
        StormPlatform.SystemC => "system_c",
        StormPlatform.SystemC2 => "system_c2",
        StormPlatform.MegaTech or StormPlatform.SegaArcade => "mega_tech",
        StormPlatform.MegaPlay => "mega_play",
        _ => "mega_drive",
    };

    private static string StyleKeyFor(SystemBezelTheme theme) => theme switch
    {
        SystemBezelTheme.HardwareArt => "hardware_art",
        SystemBezelTheme.ClassicCartridge => "classic_cartridge",
        SystemBezelTheme.SuperBorder => "super_border",
        SystemBezelTheme.CyberArcade => "cyber_arcade",
        SystemBezelTheme.MuseumDark => "museum_dark",
        SystemBezelTheme.RetroMagazine => "retro_magazine",
        _ => "",
    };

    private static BezelCutoutSpec GetCutoutSpec(StormPlatform platform, SystemBezelTheme theme)
    {
        string key = StyleKeyFor(theme);
        var map = s_manifestCache ??= LoadManifest();
        if (!string.IsNullOrEmpty(key))
        {
            string platScopedKey = $"{PlatformKeyFor(platform)}__{key}";
            if (map.TryGetValue(platScopedKey, out var platSpec))
            {
                return platSpec;
            }
            if (map.TryGetValue(key, out var spec))
            {
                return spec;
            }
        }
        bool narrower = theme is SystemBezelTheme.MuseumDark or SystemBezelTheme.SuperBorder;
        return narrower
            ? new BezelCutoutSpec(0.1906f, 0.05f, 0.8094f, 0.875f, 0.0593f, 0.17f, 0.9407f, 0.4675f)
            : new BezelCutoutSpec(0.1719f, 0.0625f, 0.8281f, 0.9375f, 0.0593f, 0.17f, 0.9407f, 0.4675f);
    }

    private static float ReadFrac(JsonElement el, string primary, string fallback, float defaultVal)
    {
        if (el.TryGetProperty(primary, out var p1) && p1.TryGetDouble(out double d1)) return (float)d1;
        if (el.TryGetProperty(fallback, out var p2) && p2.TryGetDouble(out double d2)) return (float)d2;
        return defaultVal;
    }

    private static Dictionary<string, BezelCutoutSpec> LoadManifest()
    {
        var outMap = new Dictionary<string, BezelCutoutSpec>(StringComparer.OrdinalIgnoreCase);
        try
        {
            string manifestPath = Path.Combine(AppContext.BaseDirectory, "assets", "bezels", "bezel_manifest.json");
            if (!File.Exists(manifestPath)) return outMap;
            using var doc = JsonDocument.Parse(File.ReadAllText(manifestPath));
            if (!doc.RootElement.TryGetProperty("bezels", out var arr) || arr.ValueKind != JsonValueKind.Array)
                return outMap;
            foreach (var el in arr.EnumerateArray())
            {
                if (!el.TryGetProperty("id", out var idEl)) continue;
                string? id = idEl.GetString()?.Trim().ToLowerInvariant();
                if (string.IsNullOrEmpty(id)) continue;
                outMap[id] = new BezelCutoutSpec(
                    ReadFrac(el, "cutoutLeft", "screenLeft", 0.1719f),
                    ReadFrac(el, "cutoutTop", "screenTop", 0.0625f),
                    ReadFrac(el, "cutoutRight", "screenRight", 0.8281f),
                    ReadFrac(el, "cutoutBottom", "screenBottom", 0.9375f),
                    ReadFrac(el, "portraitCutoutLeft", "portraitScreenLeft", 0.0593f),
                    ReadFrac(el, "portraitCutoutTop", "portraitScreenTop", 0.17f),
                    ReadFrac(el, "portraitCutoutRight", "portraitScreenRight", 0.9407f),
                    ReadFrac(el, "portraitCutoutBottom", "portraitScreenBottom", 0.4675f));
            }
        }
        catch
        {
            // Ignore malformed manifest and fall back to canonical cutout coordinates.
        }
        return outMap;
    }

    private static SKBitmap? LoadStudioWebp(StormPlatform platform, SystemBezelTheme theme, bool isPortrait)
    {
        string key = StyleKeyFor(theme);
        if (string.IsNullOrEmpty(key)) return null;
        string platKey = PlatformKeyFor(platform);
        string suffix = isPortrait ? "_portrait.webp" : ".webp";
        string ck = $"{platKey}_{key}{suffix}";
        return s_studioBezelCache.GetOrAdd(ck, _ =>
        {
            string bezelsRoot = Path.Combine(AppContext.BaseDirectory, "assets", "bezels");
            string[] candidates = isPortrait
                ? [
                    Path.Combine(bezelsRoot, platKey, key + "_portrait.webp"),
                    Path.Combine(bezelsRoot, platKey, key + ".webp"),
                    Path.Combine(bezelsRoot, key + "_portrait.webp"),
                    Path.Combine(bezelsRoot, key + ".webp"),
                ]
                : [
                    Path.Combine(bezelsRoot, platKey, key + ".webp"),
                    Path.Combine(bezelsRoot, key + ".webp"),
                ];
            string? path = candidates.FirstOrDefault(File.Exists);
            if (path == null) return null;
            try { return SKBitmap.Decode(path); } catch { return null; }
        });
    }

    private readonly record struct BezelPaletteSpec(
        string ChipCode,
        SKColor Primary,
        SKColor Secondary,
        SKColor Accent,
        SKColor ShellTint,
        SKColor StripeA,
        SKColor StripeB);

    private static BezelPaletteSpec GetSpec(StormPlatform platform) => platform switch
    {
        StormPlatform.Genesis => new("16-BIT 68K", SKColor.Parse("#1F2937"), SKColor.Parse("#0F172A"), SKColor.Parse("#EF4444"), SKColor.Parse("#27272A"), SKColor.Parse("#D4AF37"), SKColor.Parse("#3B82F6")),
        StormPlatform.MegaDrive => new("68K PAL/JP", SKColor.Parse("#1E293B"), SKColor.Parse("#0B1120"), SKColor.Parse("#38BDF8"), SKColor.Parse("#1D4ED8"), SKColor.Parse("#D4AF37"), SKColor.Parse("#EF4444")),
        StormPlatform.SegaCd or StormPlatform.MegaCd => new("SEGA CD PCM", SKColor.Parse("#0F172A"), SKColor.Parse("#06131F"), SKColor.Parse("#06B6D4"), SKColor.Parse("#164E63"), SKColor.Parse("#22D3EE"), SKColor.Parse("#F43F5E")),
        StormPlatform.Sega32X => new("DUAL SH-2", SKColor.Parse("#2B1115"), SKColor.Parse("#14080A"), SKColor.Parse("#F97316"), SKColor.Parse("#7C2D12"), SKColor.Parse("#EF4444"), SKColor.Parse("#FACC15")),
        StormPlatform.MasterSystem => new("Z80 3.58MHz", SKColor.Parse("#1E222D"), SKColor.Parse("#0F1219"), SKColor.Parse("#EF4444"), SKColor.Parse("#334155"), SKColor.Parse("#EF4444"), SKColor.Parse("#F8FAFC")),
        StormPlatform.MarkIII => new("Z80 + YM2413", SKColor.Parse("#E2E0D6"), SKColor.Parse("#2B2F3A"), SKColor.Parse("#DC2626"), SKColor.Parse("#94A3B8"), SKColor.Parse("#DC2626"), SKColor.Parse("#2563EB")),
        StormPlatform.GameGear => new("GG COLOR", SKColor.Parse("#252830"), SKColor.Parse("#10131C"), SKColor.Parse("#38BDF8"), SKColor.Parse("#1D4ED8"), SKColor.Parse("#EF4444"), SKColor.Parse("#22C55E")),
        StormPlatform.Sg1000 or StormPlatform.Sg1000II => new("TMS9918 8-BIT", SKColor.Parse("#EAE6DC"), SKColor.Parse("#262228"), SKColor.Parse("#BE123C"), SKColor.Parse("#881337"), SKColor.Parse("#BE123C"), SKColor.Parse("#2563EB")),
        StormPlatform.Sc3000 => new("SC-3000 BASIC", SKColor.Parse("#1E293B"), SKColor.Parse("#0F172A"), SKColor.Parse("#22C55E"), SKColor.Parse("#14532D"), SKColor.Parse("#22C55E"), SKColor.Parse("#38BDF8")),
        StormPlatform.Pico or StormPlatform.Beena => new("PICO TOUCH", SKColor.Parse("#1D4ED8"), SKColor.Parse("#1E1B4B"), SKColor.Parse("#FACC15"), SKColor.Parse("#2563EB"), SKColor.Parse("#FACC15"), SKColor.Parse("#F472B6")),
        StormPlatform.Nomad or StormPlatform.TeraDrive => new("68K PORTABLE", SKColor.Parse("#1F232D"), SKColor.Parse("#0C0E14"), SKColor.Parse("#60A5FA"), SKColor.Parse("#1E3A8A"), SKColor.Parse("#38BDF8"), SKColor.Parse("#EF4444")),
        _ => new("SEGA ARCADE", SKColor.Parse("#1E222E"), SKColor.Parse("#0D1017"), SKColor.Parse("#FACC15"), SKColor.Parse("#334155"), SKColor.Parse("#FACC15"), SKColor.Parse("#EF4444")),
    };

    public static string? ImportCustomBezelPng(string sourcePath, StormPlatform platform)
    {
        if (string.IsNullOrWhiteSpace(sourcePath) || !File.Exists(sourcePath)) return null;
        try
        {
            string bezelDir = Path.Combine(StormMegaPaths.RootDirectory, "bezels");
            Directory.CreateDirectory(bezelDir);
            string dst = Path.Combine(bezelDir, $"custom_{platform.ToString().ToLowerInvariant()}.png");
            File.Copy(sourcePath, dst, overwrite: true);
            return dst;
        }
        catch
        {
            return null;
        }
    }

    public static WriteableBitmap RenderBezelBitmap(
        int width,
        int height,
        Rect screenRect,
        StormPlatform platform,
        SystemOverlayProfile profile)
    {
        int w = Math.Max(64, width);
        int h = Math.Max(64, height);
        var wb = new WriteableBitmap(new PixelSize(w, h), new Vector(96, 96), PixelFormat.Bgra8888, AlphaFormat.Premul);

        using var locked = wb.Lock();
        var info = new SKImageInfo(w, h, SKColorType.Bgra8888, SKAlphaType.Premul);
        using var surface = SKSurface.Create(info, locked.Address, locked.RowBytes);
        var canvas = surface.Canvas;
        canvas.Clear(SKColors.Transparent);

        float dim = Math.Clamp(profile.BezelDimmingPercent, 30, 100) / 100f;
        var theme = profile.BezelTheme;
        if (theme == SystemBezelTheme.None) return wb;

        var spec = GetSpec(platform);
        var hole = new SKRoundRect(new SKRect((float)screenRect.X, (float)screenRect.Y, (float)screenRect.Right, (float)screenRect.Bottom), 6f, 6f);

        canvas.Save();
        canvas.ClipRoundRect(hole, SKClipOperation.Difference, true);

        if (theme == SystemBezelTheme.CustomPng && !string.IsNullOrWhiteSpace(profile.CustomBezelPath) && File.Exists(profile.CustomBezelPath))
        {
            using var skBmp = SKBitmap.Decode(profile.CustomBezelPath);
            if (skBmp != null && skBmp.Width > 0 && skBmp.Height > 0)
            {
                DrawAdaptiveCustomPng(canvas, skBmp, w, h, screenRect, dim);
            }
            else
            {
                DrawProceduralBezel(canvas, w, h, screenRect, SystemBezelTheme.HardwareArt, spec, dim);
            }
        }
        else
        {
            var effective = theme == SystemBezelTheme.CustomPng ? SystemBezelTheme.HardwareArt : theme;
            var studioBmp = LoadStudioWebp(platform, effective, h > w);
            if (studioBmp != null && studioBmp.Width > 0 && studioBmp.Height > 0)
            {
                DrawStudioWebpFrame(canvas, studioBmp, w, h, screenRect, GetCutoutSpec(platform, effective), dim);
            }
            else
            {
                DrawProceduralBezel(canvas, w, h, screenRect, effective, spec, dim);
            }
        }

        canvas.Restore();

        // Dark bezel rim + subtle inner accent border
        using var outerRim = new SKPaint
        {
            Style = SKPaintStyle.Stroke,
            StrokeWidth = 6f,
            Color = ApplyDim(SKColor.Parse("#07090F"), 0.94f * dim),
            IsAntialias = true,
        };
        var rimRect = new SKRect((float)screenRect.X - 3, (float)screenRect.Y - 3, (float)screenRect.Right + 3, (float)screenRect.Bottom + 3);
        canvas.DrawRoundRect(new SKRoundRect(rimRect, 8f, 8f), outerRim);

        using var accentRim = new SKPaint
        {
            Style = SKPaintStyle.Stroke,
            StrokeWidth = 1.5f,
            Color = ApplyDim(spec.Accent, 0.35f * dim),
            IsAntialias = true,
        };
        canvas.DrawRoundRect(new SKRoundRect(new SKRect((float)screenRect.X - 1, (float)screenRect.Y - 1, (float)screenRect.Right + 1, (float)screenRect.Bottom + 1), 5f, 5f), accentRim);

        canvas.Flush();
        return wb;
    }

    public static WriteableBitmap RenderPreviewBitmap(int width, int height, StormPlatform platform, SystemBezelTheme theme, string customPath)
    {
        var tempProf = new SystemOverlayProfile
        {
            BezelTheme = theme,
            CustomBezelPath = customPath,
            BezelDimmingPercent = 100,
        };
        var cutout = GetCutoutSpec(platform, theme);
        var vp = new Rect(
            width * cutout.Left,
            height * cutout.Top,
            width * (cutout.Right - cutout.Left),
            height * (cutout.Bottom - cutout.Top));
        return RenderBezelBitmap(width, height, vp, platform, tempProf);
    }

    private static void DrawStudioWebpFrame(
        SKCanvas canvas,
        SKBitmap bmp,
        int cw,
        int ch,
        Rect screenRect,
        BezelCutoutSpec cutout,
        float dim)
    {
        using var paint = new SKPaint { IsAntialias = true };
        if (dim < 0.999f)
        {
            paint.Color = new SKColor(255, 255, 255, (byte)Math.Clamp((int)(dim * 255f), 20, 255));
        }

        int bw = Math.Max(4, bmp.Width);
        int bh = Math.Max(4, bmp.Height);
        if (cw >= ch)
        {
            float srcLeft = Math.Clamp(bw * cutout.Left, 8f, bw * 0.45f);
            float srcRight = Math.Clamp(bw * cutout.Right, bw * 0.55f, bw - 8f);
            float srcTop = Math.Clamp(bh * cutout.Top, 4f, bh * 0.33f);
            float srcBot = Math.Clamp(bh * cutout.Bottom, bh * 0.67f, bh - 4f);

            float dstLeft = Math.Max(0f, (float)screenRect.X);
            float dstRight = Math.Min(cw, (float)screenRect.Right);
            float dstTop = Math.Max(0f, (float)screenRect.Y);
            float dstBot = Math.Clamp((float)screenRect.Bottom, dstTop, ch);

            if (dstLeft > 0f)
                canvas.DrawBitmap(bmp, new SKRect(0f, 0f, srcLeft, bh), new SKRect(0f, 0f, dstLeft, ch), paint);
            if (cw - dstRight > 0f)
                canvas.DrawBitmap(bmp, new SKRect(srcRight, 0f, bw, bh), new SKRect(dstRight, 0f, cw, ch), paint);
            if (dstTop > 0f && dstRight > dstLeft)
                canvas.DrawBitmap(bmp, new SKRect(srcLeft, 0f, srcRight, srcTop), new SKRect(dstLeft, 0f, dstRight, dstTop), paint);
            if (ch - dstBot > 0f && dstRight > dstLeft)
                canvas.DrawBitmap(bmp, new SKRect(srcLeft, srcBot, srcRight, bh), new SKRect(dstLeft, dstBot, dstRight, ch), paint);
        }
        else
        {
            float srcTop = Math.Clamp(bh * cutout.PortraitTop, 8f, bh * 0.5f);
            float srcBot = Math.Clamp(bh * cutout.PortraitBottom, bh * 0.5f, bh - 8f);
            float dstTop = Math.Max(0f, (float)screenRect.Y);
            float dstBot = Math.Clamp((float)screenRect.Bottom, dstTop, ch);

            if (dstTop > 0f)
                canvas.DrawBitmap(bmp, new SKRect(0f, 0f, bw, srcTop), new SKRect(0f, 0f, cw, dstTop), paint);
            if (ch - dstBot > 0f)
                canvas.DrawBitmap(bmp, new SKRect(0f, srcBot, bw, bh), new SKRect(0f, dstBot, cw, ch), paint);

            float dstLeft = Math.Max(0f, (float)screenRect.X);
            float dstRight = Math.Min(cw, (float)screenRect.Right);
            float srcSideW = Math.Clamp(bw * 0.08f, 4f, bw * 0.25f);
            if (dstLeft > 0f && dstBot > dstTop)
                canvas.DrawBitmap(bmp, new SKRect(0f, srcTop, srcSideW, srcBot), new SKRect(0f, dstTop, dstLeft, dstBot), paint);
            if (cw - dstRight > 0f && dstBot > dstTop)
                canvas.DrawBitmap(bmp, new SKRect(bw - srcSideW, srcTop, bw, srcBot), new SKRect(dstRight, dstTop, cw, dstBot), paint);
        }
    }

    private static void DrawAdaptiveCustomPng(SKCanvas canvas, SKBitmap bmp, int cw, int ch, Rect screenRect, float dim)
    {
        using var paint = new SKPaint { IsAntialias = true };
        if (dim < 0.999f)
        {
            paint.Color = new SKColor(255, 255, 255, (byte)Math.Clamp((int)(dim * 255f), 20, 255));
        }

        bool isLandscape = cw >= ch;
        if (isLandscape || bmp.Height >= bmp.Width)
        {
            canvas.DrawBitmap(bmp, new SKRect(0, 0, cw, ch), paint);
        }
        else
        {
            canvas.Clear(ApplyDim(SKColor.Parse("#0A0D16"), dim));
            int stripW = Math.Clamp((int)(bmp.Width * 0.22f), 32, bmp.Width / 2);
            float topH = (float)Math.Max(24, screenRect.Y);
            float botY = (float)Math.Clamp(screenRect.Bottom, topH, ch);
            canvas.DrawBitmap(bmp, new SKRect(0, 0, stripW, bmp.Height), new SKRect(0, 0, cw, topH), paint);
            canvas.DrawBitmap(bmp, new SKRect(bmp.Width - stripW, 0, bmp.Width, bmp.Height), new SKRect(0, botY, cw, ch), paint);
        }
    }

    private static void DrawProceduralBezel(
        SKCanvas canvas,
        int w,
        int h,
        Rect screenRect,
        SystemBezelTheme theme,
        BezelPaletteSpec spec,
        float dim)
    {
        SKColor topCol = theme switch
        {
            SystemBezelTheme.MuseumDark => SKColor.Parse("#11141C"),
            SystemBezelTheme.CyberArcade => SKColor.Parse("#060916"),
            SystemBezelTheme.RetroMagazine => ApplyDim(spec.Secondary, 0.95f * dim),
            _ => SKColor.Parse("#0B0E17"),
        };
        SKColor botCol = theme switch
        {
            SystemBezelTheme.MuseumDark => SKColor.Parse("#191E28"),
            SystemBezelTheme.CyberArcade => SKColor.Parse("#100A26"),
            _ => spec.Secondary,
        };

        using var bgPaint = new SKPaint
        {
            Shader = SKShader.CreateLinearGradient(
                new SKPoint(0, 0),
                new SKPoint(0, h),
                [ApplyDim(topCol, dim), ApplyDim(botCol, dim)],
                SKShaderTileMode.Clamp),
        };
        canvas.DrawRect(0, 0, w, h, bgPaint);

        if (w >= h)
        {
            float leftW = (float)Math.Max(0, screenRect.X);
            float rightX = (float)Math.Min(w, screenRect.Right);
            float rightW = Math.Max(0, w - rightX);

            if (leftW > 10)
            {
                DrawPillar(canvas, 0, leftW, h, isLeft: true, theme, spec, dim);
                using var sh = new SKPaint
                {
                    Shader = SKShader.CreateLinearGradient(
                        new SKPoint(Math.Max(0, leftW - 18), 0),
                        new SKPoint(leftW, 0),
                        [SKColors.Transparent, ApplyDim(SKColors.Black, 0.7f * dim)],
                        SKShaderTileMode.Clamp),
                };
                canvas.DrawRect(Math.Max(0, leftW - 18), 0, Math.Min(18, leftW), h, sh);
            }
            if (rightW > 10)
            {
                DrawPillar(canvas, rightX, rightW, h, isLeft: false, theme, spec, dim);
                using var sh = new SKPaint
                {
                    Shader = SKShader.CreateLinearGradient(
                        new SKPoint(rightX, 0),
                        new SKPoint(Math.Min(w, rightX + 18), 0),
                        [ApplyDim(SKColors.Black, 0.7f * dim), SKColors.Transparent],
                        SKShaderTileMode.Clamp),
                };
                canvas.DrawRect(rightX, 0, Math.Min(18, rightW), h, sh);
            }
        }
        else
        {
            float topH = (float)Math.Max(0, screenRect.Y);
            float botY = (float)Math.Min(h, screenRect.Bottom);
            if (topH > 20)
            {
                using var topStripe = new SKPaint { Color = ApplyDim(spec.Accent, dim) };
                canvas.DrawRect(0, topH - 4, w, 4, topStripe);
            }
            if (h - botY > 20)
            {
                using var decPaint = new SKPaint { Color = ApplyDim(spec.ShellTint, 0.45f * dim) };
                canvas.DrawRect(0, botY, w, h - botY, decPaint);
            }
        }
    }

    private static void DrawPillar(
        SKCanvas canvas,
        float px,
        float pw,
        float ph,
        bool isLeft,
        SystemBezelTheme theme,
        BezelPaletteSpec spec,
        float dim)
    {
        switch (theme)
        {
            case SystemBezelTheme.HardwareArt:
            {
                using var baseP = new SKPaint
                {
                    Shader = SKShader.CreateLinearGradient(
                        new SKPoint(px, 0), new SKPoint(px + pw, ph),
                        [ApplyDim(spec.ShellTint, 0.92f * dim), ApplyDim(spec.Secondary, 0.98f * dim)],
                        SKShaderTileMode.Clamp),
                };
                canvas.DrawRect(px, 0, pw, ph, baseP);

                float artCx = px + pw * (isLeft ? 0.34f : 0.66f);
                float artCy = ph * 0.54f;
                float cardW = pw * 0.82f;
                float cardH = ph * 0.66f;
                canvas.Save();
                canvas.RotateDegrees(isLeft ? -15f : 14f, artCx, artCy);
                var cardRect = new SKRect(artCx - cardW * 0.5f, artCy - cardH * 0.5f, artCx + cardW * 0.5f, artCy + cardH * 0.5f);
                using var cardPaint = new SKPaint { Color = ApplyDim(spec.Primary, 0.90f * dim), IsAntialias = true };
                canvas.DrawRoundRect(new SKRoundRect(cardRect, 20f, 20f), cardPaint);

                if (isLeft)
                {
                    float dSz = Math.Min(cardW, cardH) * 0.35f;
                    float dCy = artCy - cardH * 0.14f;
                    using var dark = new SKPaint { Color = ApplyDim(SKColor.Parse("#151822"), dim), IsAntialias = true };
                    canvas.DrawRoundRect(new SKRoundRect(new SKRect(artCx - dSz * 0.5f, dCy - dSz * 0.16f, artCx + dSz * 0.5f, dCy + dSz * 0.16f), 4f), dark);
                    canvas.DrawRoundRect(new SKRoundRect(new SKRect(artCx - dSz * 0.16f, dCy - dSz * 0.5f, artCx + dSz * 0.16f, dCy + dSz * 0.5f), 4f), dark);
                    using var ab = new SKPaint { Color = ApplyDim(spec.Accent, dim), IsAntialias = true };
                    float br = dSz * 0.24f;
                    canvas.DrawCircle(artCx + cardW * 0.14f, artCy + cardH * 0.16f, br, ab);
                    canvas.DrawCircle(artCx - cardW * 0.12f, artCy + cardH * 0.22f, br, ab);
                }
                else
                {
                    using var rib = new SKPaint { Color = ApplyDim(SKColor.Parse("#0A0D14"), 0.78f * dim), IsAntialias = true };
                    for (int i = 0; i < 6; i++)
                    {
                        float ry = artCy - cardH * 0.30f + i * 16f;
                        canvas.DrawRoundRect(new SKRoundRect(new SKRect(artCx - cardW * 0.34f, ry, artCx + cardW * 0.34f, ry + 7f), 3f), rib);
                    }
                    using var led = new SKPaint { Color = ApplyDim(SKColor.Parse("#22C55E"), dim), IsAntialias = true };
                    canvas.DrawCircle(artCx - cardW * 0.26f, artCy + cardH * 0.18f, 6.5f, led);
                }
                canvas.Restore();

                float stripW = Math.Clamp(pw * 0.26f, 20f, 50f);
                float stripX = isLeft ? px + pw - stripW : px;
                using var stripPaint = new SKPaint
                {
                    Shader = SKShader.CreateLinearGradient(
                        new SKPoint(stripX, 0), new SKPoint(stripX, ph),
                        [ApplyDim(SKColor.Parse("#E5E7EB"), 0.94f * dim), ApplyDim(SKColor.Parse("#9CA3AF"), 0.88f * dim)],
                        SKShaderTileMode.Clamp),
                };
                canvas.DrawRect(stripX, 0, stripW, ph, stripPaint);

                float pillW = stripW * 0.56f;
                float pillH = Math.Clamp(ph * 0.36f, 64f, 165f);
                using var pillStroke = new SKPaint { Color = ApplyDim(spec.Accent, dim), Style = SKPaintStyle.Stroke, StrokeWidth = 2.8f, IsAntialias = true };
                canvas.DrawRoundRect(new SKRoundRect(new SKRect(stripX + (stripW - pillW) * 0.5f, ph * 0.14f, stripX + (stripW + pillW) * 0.5f, ph * 0.14f + pillH), pillW * 0.5f), pillStroke);
                break;
            }
            case SystemBezelTheme.ClassicCartridge:
            {
                float cw = pw * 0.64f;
                float ch = cw * 1.18f;
                float cx = px + (pw - cw) * 0.5f;
                float cy = ph * 0.26f;
                using var body = new SKPaint { Color = ApplyDim(spec.Primary, 0.90f * dim), IsAntialias = true };
                canvas.DrawRoundRect(new SKRoundRect(new SKRect(cx, cy, cx + cw, cy + ch), 12f), body);
                using var art = new SKPaint
                {
                    Shader = SKShader.CreateLinearGradient(new SKPoint(cx, cy), new SKPoint(cx + cw, cy + ch), [ApplyDim(spec.StripeA, dim), ApplyDim(spec.StripeB, dim)], SKShaderTileMode.Clamp),
                    IsAntialias = true,
                };
                canvas.DrawRoundRect(new SKRoundRect(new SKRect(cx + cw * 0.12f, cy + ch * 0.34f, cx + cw * 0.88f, cy + ch * 0.84f), 8f), art);
                break;
            }
            case SystemBezelTheme.SuperBorder:
            {
                using var fill = new SKPaint { Color = ApplyDim(spec.ShellTint, 0.92f * dim) };
                canvas.DrawRect(px, 0, pw, ph, fill);
                float pad = pw * 0.14f;
                using var border = new SKPaint { Color = ApplyDim(spec.Secondary, 0.65f * dim), Style = SKPaintStyle.Stroke, StrokeWidth = 3f, IsAntialias = true };
                canvas.DrawRoundRect(new SKRoundRect(new SKRect(px + pad, ph * 0.08f, px + pw - pad, ph * 0.92f), 14f), border);
                break;
            }
            case SystemBezelTheme.CyberArcade:
            {
                float beamX = isLeft ? px + pw - 10f : px + 10f;
                using var b1 = new SKPaint { Color = ApplyDim(spec.StripeA, 0.95f * dim), StrokeWidth = 5f, IsAntialias = true };
                using var b2 = new SKPaint { Color = ApplyDim(spec.StripeB, 0.85f * dim), StrokeWidth = 2.5f, IsAntialias = true };
                canvas.DrawLine(beamX, 0, beamX, ph, b1);
                float bx2 = beamX + (isLeft ? -14f : 14f);
                canvas.DrawLine(bx2, 0, bx2, ph, b2);
                break;
            }
            case SystemBezelTheme.RetroMagazine:
            {
                using var s1 = new SKPaint { Color = ApplyDim(spec.StripeA, 0.25f * dim) };
                using var s2 = new SKPaint { Color = ApplyDim(spec.StripeB, 0.28f * dim) };
                canvas.DrawRect(px, ph * 0.14f, pw, ph * 0.16f, s1);
                canvas.DrawRect(px, ph * 0.68f, pw, ph * 0.16f, s2);
                using var ring = new SKPaint { Color = ApplyDim(spec.Accent, 0.85f * dim), Style = SKPaintStyle.Stroke, StrokeWidth = 6f, IsAntialias = true };
                canvas.DrawCircle(px + pw * 0.5f, ph * 0.48f, Math.Min(pw, ph) * 0.22f, ring);
                break;
            }
            default:
            {
                float lx = isLeft ? px + pw - 16f : px + 16f;
                using var lineP = new SKPaint { Color = ApplyDim(spec.Accent, 0.28f * dim), StrokeWidth = 2f };
                canvas.DrawLine(lx, ph * 0.15f, lx, ph * 0.85f, lineP);
                break;
            }
        }
    }

    private static SKColor ApplyDim(SKColor c, float factor) =>
        new((byte)(c.Red * factor), (byte)(c.Green * factor), (byte)(c.Blue * factor), c.Alpha);
}
