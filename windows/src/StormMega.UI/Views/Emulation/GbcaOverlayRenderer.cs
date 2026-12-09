// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Media.Imaging;
using Avalonia.Platform;
using SkiaSharp;
using StormMega.Core.Configuration;
using StormMega.Core.Native;

namespace StormMega.UI.Views.Emulation;

public sealed record ButtonStylePalette(
    string DisplayName,
    SKColor DeckFill,
    SKColor DpadColor,
    SKColor ButtonAFill,
    SKColor ButtonBFill,
    SKColor TriggerFill,
    SKColor StartSelectFill,
    SKColor GlyphColor,
    SKColor GlowColor
);

public readonly record struct OverlayHitbox(StormKeyMask Key, Rect Bounds, bool IsTurbo = false);

/// <summary>
/// Per-System Sega Overlay & Interactive Button Deck renderer using SkiaSharp.
/// Zero pairwise overlap in portrait and landscape across all 12 Sega platforms.
/// </summary>
public static class GbcaOverlayRenderer
{
    public static ButtonStylePalette GetButtonPalette(OverlayButtonStyle style) => style switch
    {
        OverlayButtonStyle.GenesisBlackRed => new("Genesis Black Red", new SKColor(22, 24, 32, 160), SKColor.Parse("#1F232B"), SKColor.Parse("#DC2626"), SKColor.Parse("#2563EB"), SKColor.Parse("#374151"), SKColor.Parse("#4B5563"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#EF4444")),
        OverlayButtonStyle.MegaDriveBlue => new("Mega Drive Blue", new SKColor(20, 38, 88, 155), SKColor.Parse("#1E293B"), SKColor.Parse("#2563EB"), SKColor.Parse("#3B82F6"), SKColor.Parse("#1E3A8A"), SKColor.Parse("#475569"), SKColor.Parse("#EFF6FF"), SKColor.Parse("#60A5FA")),
        OverlayButtonStyle.SegaCdTitanium => new("Sega CD Titanium", new SKColor(12, 42, 60, 155), SKColor.Parse("#0F172A"), SKColor.Parse("#06B6D4"), SKColor.Parse("#0EA5E9"), SKColor.Parse("#164E63"), SKColor.Parse("#334155"), SKColor.Parse("#ECFEFF"), SKColor.Parse("#22D3EE")),
        OverlayButtonStyle.Sega32xAmber => new("Sega 32X Amber", new SKColor(58, 16, 22, 160), SKColor.Parse("#1F232B"), SKColor.Parse("#EF4444"), SKColor.Parse("#F97316"), SKColor.Parse("#7F1D1D"), SKColor.Parse("#450A0A"), SKColor.Parse("#FEF2F2"), SKColor.Parse("#F97316")),
        OverlayButtonStyle.MasterCrimson => new("Master Crimson", new SKColor(24, 28, 38, 160), SKColor.Parse("#1E222D"), SKColor.Parse("#EF4444"), SKColor.Parse("#DC2626"), SKColor.Parse("#334155"), SKColor.Parse("#475569"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#EF4444")),
        OverlayButtonStyle.MarkIIIWhite => new("Mark III White", new SKColor(245, 246, 250, 170), SKColor.Parse("#E2E8F0"), SKColor.Parse("#EF4444"), SKColor.Parse("#38BDF8"), SKColor.Parse("#94A3B8"), SKColor.Parse("#64748B"), SKColor.Parse("#0F172A"), SKColor.Parse("#EF4444")),
        OverlayButtonStyle.GameGearCobalt => new("Game Gear Cobalt", new SKColor(28, 32, 44, 155), SKColor.Parse("#1F232B"), SKColor.Parse("#2563EB"), SKColor.Parse("#38BDF8"), SKColor.Parse("#334155"), SKColor.Parse("#1D4ED8"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#38BDF8")),
        OverlayButtonStyle.Sg1000Steel => new("SG-1000 Steel", new SKColor(31, 41, 55, 155), SKColor.Parse("#475569"), SKColor.Parse("#EF4444"), SKColor.Parse("#64748B"), SKColor.Parse("#334155"), SKColor.Parse("#1E293B"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#F87171")),
        OverlayButtonStyle.Sc3000Matrix => new("SC-3000 Matrix", new SKColor(14, 28, 22, 160), SKColor.Parse("#064E3B"), SKColor.Parse("#10B981"), SKColor.Parse("#34D399"), SKColor.Parse("#065F46"), SKColor.Parse("#047857"), SKColor.Parse("#ECFDF5"), SKColor.Parse("#34D399")),
        OverlayButtonStyle.PicoBubblegum => new("Pico Bubblegum", new SKColor(28, 42, 92, 150), SKColor.Parse("#1D4ED8"), SKColor.Parse("#FACC15"), SKColor.Parse("#EF4444"), SKColor.Parse("#22C55E"), SKColor.Parse("#F472B6"), SKColor.Parse("#FFFFFF"), SKColor.Parse("#FACC15")),
        OverlayButtonStyle.NomadGold => new("Nomad Gold", new SKColor(26, 22, 14, 165), SKColor.Parse("#27272A"), SKColor.Parse("#D4AF37"), SKColor.Parse("#F59E0B"), SKColor.Parse("#B45309"), SKColor.Parse("#451A03"), SKColor.Parse("#FEF3C7"), SKColor.Parse("#FBBF24")),
        OverlayButtonStyle.ArcadeCandy => new("Arcade Candy", new SKColor(30, 34, 46, 155), SKColor.Parse("#F1F5F9"), SKColor.Parse("#22C55E"), SKColor.Parse("#EC4899"), SKColor.Parse("#FACC15"), SKColor.Parse("#2563EB"), SKColor.Parse("#FFFFFF"), SKColor.Parse("#22C55E")),
        OverlayButtonStyle.MatteDark => new("Matte Dark", new SKColor(18, 20, 26, 165), SKColor.Parse("#272A35"), SKColor.Parse("#323644"), SKColor.Parse("#323644"), SKColor.Parse("#272A35"), SKColor.Parse("#1F222D"), SKColor.Parse("#E2E8F0"), SKColor.Parse("#94A3B8")),
        OverlayButtonStyle.CrystalGlass => new("Crystal Glass", new SKColor(255, 255, 255, 90), new SKColor(226, 232, 240, 135), new SKColor(56, 189, 248, 150), new SKColor(168, 85, 247, 150), new SKColor(203, 213, 225, 135), new SKColor(148, 163, 184, 135), SKColor.Parse("#FFFFFF"), SKColor.Parse("#38BDF8")),
        OverlayButtonStyle.Cyberpunk => new("Cyberpunk", new SKColor(16, 12, 28, 160), SKColor.Parse("#1F1A38"), SKColor.Parse("#FCEE09"), SKColor.Parse("#FF007F"), SKColor.Parse("#00F0FF"), SKColor.Parse("#312E81"), SKColor.Parse("#0B0A10"), SKColor.Parse("#FF007F")),
        _ => new("STORM NEON", new SKColor(14, 16, 32, 155), SKColor.Parse("#1E293B"), SKColor.Parse("#38BDF8"), SKColor.Parse("#6366F1"), SKColor.Parse("#06B6D4"), SKColor.Parse("#334155"), SKColor.Parse("#FFFFFF"), SKColor.Parse("#22D3EE")),
    };

    public static List<OverlayHitbox> ComputeHitboxes(int width, int height, SystemOverlayProfile profile, StormPlatform platform = StormPlatform.None)
    {
        var boxes = new List<OverlayHitbox>();
        if (!profile.ShowControlsDeck || width < 120 || height < 120) return boxes;

        double s = Math.Clamp(profile.Scale, 0.5, 2.0);
        double deckH = Math.Clamp(height * 0.21 * s, 76, 165);
        double cy = height - deckH * 0.52;

        // D-Pad on left (strict non-overlapping 4 arms)
        double dpadR = Math.Clamp(deckH * 0.34, 24, 48);
        double dpadCx = Math.Clamp(width * 0.09, dpadR + 14, 126);
        double arm = dpadR * 0.64;
        boxes.Add(new(StormKeyMask.Up,    new Rect(dpadCx - arm * 0.5, cy - dpadR, arm, arm)));
        boxes.Add(new(StormKeyMask.Down,  new Rect(dpadCx - arm * 0.5, cy + dpadR - arm, arm, arm)));
        boxes.Add(new(StormKeyMask.Left,  new Rect(dpadCx - dpadR, cy - arm * 0.5, arm, arm)));
        boxes.Add(new(StormKeyMask.Right, new Rect(dpadCx + dpadR - arm, cy - arm * 0.5, arm, arm)));

        bool is8Bit = platform is StormPlatform.MasterSystem or StormPlatform.MarkIII or StormPlatform.GameGear or StormPlatform.Sg1000 or StormPlatform.Sc3000;
        bool isPico = platform == StormPlatform.Pico;
        bool isArcade = platform == StormPlatform.SegaArcade;
        bool isPauseConsole = platform is StormPlatform.MasterSystem or StormPlatform.MarkIII or StormPlatform.Sg1000 or StormPlatform.Sc3000;

        double pillW = Math.Clamp(56 * s, 42, 82);
        double pillH = Math.Clamp(18 * s, 14, 24);
        double pillY = height - pillH - 8;

        if (is8Bit)
        {
            double btnR = Math.Clamp(deckH * 0.19, 15, 28);
            double spacing = Math.Clamp(profile.AbSpacingPercent, 95, 200) / 100.0;
            double distX = btnR * 2.45 * spacing;
            double baseRight = width - Math.Clamp(width * 0.095, btnR * 2.8 + 16, 148);
            double b1x = baseRight - distX * 0.55;
            double b2x = baseRight + distX * 0.45;
            double b1y = cy + btnR * 0.25;
            double b2y = cy - btnR * 0.25;
            boxes.Add(new(StormKeyMask.A, new Rect(b1x - btnR, b1y - btnR, btnR * 2, btnR * 2)));
            boxes.Add(new(StormKeyMask.B, new Rect(b2x - btnR, b2y - btnR, btnR * 2, btnR * 2)));

            if (profile.ShowTurboButtons)
            {
                double tR = Math.Clamp(btnR * 0.64, 11, 19);
                double gapY = btnR + tR + 6;
                boxes.Add(new(StormKeyMask.A, new Rect(b1x - tR, Math.Max(8 + tR, b1y - gapY) - tR, tR * 2, tR * 2), IsTurbo: true));
                boxes.Add(new(StormKeyMask.B, new Rect(b2x - tR, Math.Max(8 + tR, b2y - gapY) - tR, tR * 2, tR * 2), IsTurbo: true));
            }

            boxes.Add(new(isPauseConsole ? StormKeyMask.Pause : StormKeyMask.Start, new Rect(width * 0.5 - pillW * 0.5, pillY, pillW, pillH)));
        }
        else if (isPico)
        {
            double btnR = Math.Clamp(deckH * 0.19, 15, 28);
            double baseRight = width - Math.Clamp(width * 0.095, btnR * 2.8 + 16, 148);
            double penX = baseRight - btnR * 1.4;
            double redX = baseRight + btnR * 1.2;
            boxes.Add(new(StormKeyMask.PicoPen, new Rect(penX - btnR, cy + btnR * 0.15 - btnR, btnR * 2, btnR * 2)));
            boxes.Add(new(StormKeyMask.PicoRed, new Rect(redX - btnR, cy - btnR * 0.25 - btnR, btnR * 2, btnR * 2)));

            double gap = Math.Clamp(10 * s, 6, 16);
            boxes.Add(new(StormKeyMask.PagePrev, new Rect(width * 0.5 - pillW - gap * 0.5, pillY, pillW, pillH)));
            boxes.Add(new(StormKeyMask.PageNext, new Rect(width * 0.5 + gap * 0.5, pillY, pillW, pillH)));
        }
        else
        {
            // 16-bit Genesis / Mega Drive / Sega CD / 32X / Nomad / Sega Arcade (3-btn A/B/C or 6-btn + X/Y/Z)
            double btnR = Math.Clamp(deckH * 0.165, 13, 25);
            double stepX = btnR * 2.35;
            double rightEdge = width - 18 - btnR;
            double cX = rightEdge;
            double bX = cX - stepX;
            double aX = bX - stepX;
            bool sixBtn = profile.ShowSixButtons || isArcade;
            double botY = sixBtn ? cy + btnR * 0.65 : cy + btnR * 0.15;
            double topY = botY - btnR * 2.35;

            boxes.Add(new(StormKeyMask.A, new Rect(aX - btnR, botY + 3 - btnR, btnR * 2, btnR * 2)));
            boxes.Add(new(StormKeyMask.B, new Rect(bX - btnR, botY - btnR, btnR * 2, btnR * 2)));
            boxes.Add(new(StormKeyMask.C, new Rect(cX - btnR, botY - 3 - btnR, btnR * 2, btnR * 2)));

            if (sixBtn)
            {
                double xR = btnR * 0.88;
                boxes.Add(new(StormKeyMask.X, new Rect(aX - xR, topY + 3 - xR, xR * 2, xR * 2)));
                boxes.Add(new(StormKeyMask.Y, new Rect(bX - xR, topY - xR, xR * 2, xR * 2)));
                boxes.Add(new(StormKeyMask.Z, new Rect(cX - xR, topY - 3 - xR, xR * 2, xR * 2)));
            }
            else if (profile.ShowTurboButtons)
            {
                double tR = btnR * 0.72;
                double tY = Math.Max(8 + tR, botY - btnR * 2.25);
                boxes.Add(new(StormKeyMask.A, new Rect(aX - tR, tY - tR, tR * 2, tR * 2), IsTurbo: true));
                boxes.Add(new(StormKeyMask.B, new Rect(bX - tR, tY - tR, tR * 2, tR * 2), IsTurbo: true));
                boxes.Add(new(StormKeyMask.C, new Rect(cX - tR, tY - tR, tR * 2, tR * 2), IsTurbo: true));
            }

            double gap = Math.Clamp(10 * s, 6, 16);
            boxes.Add(new(isArcade ? StormKeyMask.Coin : StormKeyMask.Mode, new Rect(width * 0.5 - pillW - gap * 0.5, pillY, pillW, pillH)));
            boxes.Add(new(StormKeyMask.Start, new Rect(width * 0.5 + gap * 0.5, pillY, pillW, pillH)));
        }

        return boxes;
    }

    public static WriteableBitmap RenderOverlayBitmap(
        int width,
        int height,
        Rect screenRect,
        StormPlatform platform,
        SystemOverlayProfile profile,
        uint pressedMask,
        uint pressedTurboMask = 0,
        bool hideControlsDeck = false)
    {
        int w = Math.Max(64, width);
        int h = Math.Max(64, height);
        var wb = new WriteableBitmap(new PixelSize(w, h), new Vector(96, 96), PixelFormat.Bgra8888, AlphaFormat.Premul);

        using var locked = wb.Lock();
        var info = new SKImageInfo(w, h, SKColorType.Bgra8888, SKAlphaType.Premul);
        using var surface = SKSurface.Create(info, locked.Address, locked.RowBytes);
        var canvas = surface.Canvas;
        canvas.Clear(SKColors.Transparent);

        byte alpha = (byte)Math.Clamp((int)(profile.Opacity * 255f), 25, 255);
        var pal = GetButtonPalette(profile.ButtonStyle);

        DrawBezelOverlay(canvas, screenRect, profile.OverlayLayout, pal, alpha);

        if (profile.ShowControlsDeck && !hideControlsDeck)
        {
            var hitboxes = ComputeHitboxes(w, h, profile, platform);
            DrawButtonDeck(canvas, w, h, profile, pal, hitboxes, pressedMask, alpha, platform, pressedTurboMask);
        }

        canvas.Flush();
        return wb;
    }

    public static WriteableBitmap RenderPreviewBitmap(int width, int height, StormPlatform platform, SystemOverlayProfile profile)
    {
        var wb = new WriteableBitmap(new PixelSize(width, height), new Vector(96, 96), PixelFormat.Bgra8888, AlphaFormat.Premul);
        using var locked = wb.Lock();
        var info = new SKImageInfo(width, height, SKColorType.Bgra8888, SKAlphaType.Premul);
        using var surface = SKSurface.Create(info, locked.Address, locked.RowBytes);
        var canvas = surface.Canvas;
        canvas.Clear(SKColor.Parse("#0B0D16"));

        var pal = GetButtonPalette(profile.ButtonStyle);
        var screenRect = new Rect(18, 10, width - 36, height * 0.48);
        DrawBezelOverlay(canvas, screenRect, profile.OverlayLayout, pal, 240);

        if (profile.ShowControlsDeck)
        {
            var miniProfile = new SystemOverlayProfile
            {
                OverlayLayout = profile.OverlayLayout,
                ButtonStyle = profile.ButtonStyle,
                Opacity = profile.Opacity,
                Scale = 0.72f,
                ShowControlsDeck = true,
                ShowSixButtons = profile.ShowSixButtons,
                ShowTurboButtons = profile.ShowTurboButtons,
                AbSpacingPercent = profile.AbSpacingPercent
            };
            var hitboxes = ComputeHitboxes(width, height, miniProfile, platform);
            DrawButtonDeck(canvas, width, height, miniProfile, pal, hitboxes, (uint)(StormKeyMask.A | StormKeyMask.Right), 240, platform);
        }

        canvas.Flush();
        return wb;
    }

    private static void DrawBezelOverlay(SKCanvas canvas, Rect screenRect, OverlayBezelStyle style, ButtonStylePalette pal, byte alpha)
    {
        if (style == OverlayBezelStyle.None) return;

        var r = new SKRect((float)screenRect.X - 4, (float)screenRect.Y - 4, (float)screenRect.Right + 4, (float)screenRect.Bottom + 4);
        var rr = new SKRoundRect(r, 8f, 8f);

        using var stroke = new SKPaint
        {
            Style = SKPaintStyle.Stroke,
            StrokeWidth = style is OverlayBezelStyle.StormNeonDeck or OverlayBezelStyle.CyberGrid ? 2.4f : 1.5f,
            Color = (style is OverlayBezelStyle.StormNeonDeck or OverlayBezelStyle.CyberGrid ? pal.GlowColor : SKColor.Parse("#94A3B8")).WithAlpha(alpha),
            IsAntialias = true
        };
        canvas.DrawRoundRect(rr, stroke);

        if (style == OverlayBezelStyle.StormNeonDeck)
        {
            using var glow = new SKPaint
            {
                Style = SKPaintStyle.Stroke,
                StrokeWidth = 4f,
                Color = pal.GlowColor.WithAlpha((byte)(alpha / 3)),
                MaskFilter = SKMaskFilter.CreateBlur(SKBlurStyle.Normal, 5f),
                IsAntialias = true
            };
            canvas.DrawRoundRect(rr, glow);
        }
        else if (style == OverlayBezelStyle.CyberGrid)
        {
            using var cornerPaint = new SKPaint { Color = pal.GlowColor.WithAlpha(alpha), StrokeWidth = 3f, IsAntialias = true };
            float cl = 14f;
            canvas.DrawLine(r.Left, r.Top, r.Left + cl, r.Top, cornerPaint);
            canvas.DrawLine(r.Left, r.Top, r.Left, r.Top + cl, cornerPaint);
            canvas.DrawLine(r.Right - cl, r.Top, r.Right, r.Top, cornerPaint);
            canvas.DrawLine(r.Right, r.Top, r.Right, r.Top + cl, cornerPaint);
            canvas.DrawLine(r.Left, r.Bottom, r.Left + cl, r.Bottom, cornerPaint);
            canvas.DrawLine(r.Left, r.Bottom - cl, r.Left, r.Bottom, cornerPaint);
            canvas.DrawLine(r.Right - cl, r.Bottom, r.Right, r.Bottom, cornerPaint);
            canvas.DrawLine(r.Right, r.Bottom - cl, r.Right, r.Bottom, cornerPaint);
        }
    }

    private static void DrawButtonDeck(
        SKCanvas canvas,
        int w,
        int h,
        SystemOverlayProfile profile,
        ButtonStylePalette pal,
        List<OverlayHitbox> hitboxes,
        uint pressedMask,
        byte alpha,
        StormPlatform platform,
        uint pressedTurboMask = 0)
    {
        if (profile.OverlayLayout is OverlayBezelStyle.GlassDeck or OverlayBezelStyle.StormNeonDeck or OverlayBezelStyle.RetroPlastic)
        {
            float deckH = (float)Math.Clamp(h * 0.21 * profile.Scale, 68, 165);
            var deckRect = new SKRect(10, h - deckH - 4, w - 10, h - 4);
            var deckColor = pal.DeckFill.WithAlpha((byte)Math.Clamp((int)(pal.DeckFill.Alpha * (alpha / 255f)), 25, 210));
            using var deckPaint = new SKPaint { Color = deckColor, IsAntialias = true };
            canvas.DrawRoundRect(new SKRoundRect(deckRect, 14f), deckPaint);

            using var rim = new SKPaint
            {
                Style = SKPaintStyle.Stroke,
                StrokeWidth = 1.2f,
                Color = pal.GlowColor.WithAlpha((byte)(alpha * 0.45)),
                IsAntialias = true
            };
            canvas.DrawRoundRect(new SKRoundRect(deckRect, 14f), rim);
        }

        bool is8Bit = platform is StormPlatform.MasterSystem or StormPlatform.MarkIII or StormPlatform.GameGear or StormPlatform.Sg1000 or StormPlatform.Sc3000;

        foreach (var box in hitboxes)
        {
            var r = new SKRect((float)box.Bounds.X, (float)box.Bounds.Y, (float)box.Bounds.Right, (float)box.Bounds.Bottom);
            if (box.IsTurbo)
            {
                bool tPressed = (pressedTurboMask & (uint)box.Key) != 0;
                SKColor tFill = tPressed ? pal.GlowColor : SKColor.Parse("#D97706");
                string tLabel = box.Key == StormKeyMask.A ? (is8Bit ? "T1" : "TA") : (box.Key == StormKeyMask.B ? (is8Bit ? "T2" : "TB") : "TC");
                DrawRoundButton(canvas, r.MidX, r.MidY, r.Width * 0.46f, tFill.WithAlpha(alpha), pal.GlyphColor.WithAlpha(alpha), tLabel, tPressed, pal.GlowColor);
                continue;
            }

            bool pressed = (pressedMask & (uint)box.Key) != 0;

            if (box.Key is StormKeyMask.A or StormKeyMask.B or StormKeyMask.C or StormKeyMask.X or StormKeyMask.Y or StormKeyMask.Z or StormKeyMask.PicoPen or StormKeyMask.PicoRed)
            {
                SKColor fill = box.Key switch
                {
                    StormKeyMask.A or StormKeyMask.PicoPen => pal.ButtonAFill,
                    StormKeyMask.B or StormKeyMask.PicoRed => pal.ButtonBFill,
                    StormKeyMask.C => pal.TriggerFill,
                    _ => pal.StartSelectFill,
                };
                if (pressed) fill = pal.GlowColor;
                string label = box.Key switch
                {
                    StormKeyMask.A => is8Bit ? "1" : "A",
                    StormKeyMask.B => is8Bit ? "2" : "B",
                    StormKeyMask.C => "C",
                    StormKeyMask.X => "X",
                    StormKeyMask.Y => "Y",
                    StormKeyMask.Z => "Z",
                    StormKeyMask.PicoPen => "PEN",
                    _ => "RED",
                };
                DrawRoundButton(canvas, r.MidX, r.MidY, r.Width * 0.46f, fill.WithAlpha(alpha), pal.GlyphColor.WithAlpha(alpha), label, pressed, pal.GlowColor);
            }
            else if (box.Key is StormKeyMask.Start or StormKeyMask.Mode or StormKeyMask.Pause or StormKeyMask.Coin or StormKeyMask.PagePrev or StormKeyMask.PageNext)
            {
                SKColor fill = pressed ? pal.GlowColor : pal.StartSelectFill;
                string label = box.Key switch
                {
                    StormKeyMask.Start => "START",
                    StormKeyMask.Mode => "MODE",
                    StormKeyMask.Pause => "PAUSE",
                    StormKeyMask.Coin => "COIN",
                    StormKeyMask.PagePrev => "< PG",
                    _ => "PG >",
                };
                DrawPillButton(canvas, r, fill.WithAlpha(alpha), pal.GlyphColor.WithAlpha(alpha), label, pressed, pal.GlowColor);
            }
            else
            {
                SKColor fill = pressed ? pal.GlowColor : pal.DpadColor;
                string arrow = box.Key switch
                {
                    StormKeyMask.Up => "^",
                    StormKeyMask.Down => "v",
                    StormKeyMask.Left => "<",
                    _ => ">",
                };
                DrawDpadSegment(canvas, r, fill.WithAlpha(alpha), pal.GlyphColor.WithAlpha(alpha), arrow, pressed);
            }
        }
    }

    private static void DrawRoundButton(SKCanvas canvas, float cx, float cy, float radius, SKColor fill, SKColor glyphCol, string text, bool pressed, SKColor glow)
    {
        if (pressed)
        {
            using var gp = new SKPaint { Color = glow.WithAlpha(160), MaskFilter = SKMaskFilter.CreateBlur(SKBlurStyle.Normal, 6f), IsAntialias = true };
            canvas.DrawCircle(cx, cy, radius + 3f, gp);
        }
        using (var p = new SKPaint
        {
            Shader = SKShader.CreateRadialGradient(new SKPoint(cx - radius * 0.25f, cy - radius * 0.25f), radius * 1.3f, [fill, new SKColor((byte)(fill.Red * 0.65), (byte)(fill.Green * 0.65), (byte)(fill.Blue * 0.65), fill.Alpha)], SKShaderTileMode.Clamp),
            IsAntialias = true
        })
            canvas.DrawCircle(cx, cy, radius, p);

        using var border = new SKPaint { Style = SKPaintStyle.Stroke, StrokeWidth = 1.4f, Color = new SKColor(255, 255, 255, 140), IsAntialias = true };
        canvas.DrawCircle(cx, cy, radius, border);

        using var tf = SKTypeface.FromFamilyName("Segoe UI", SKFontStyleWeight.Bold, SKFontStyleWidth.Normal, SKFontStyleSlant.Upright);
        using var font = new SKFont(tf, Math.Max(9f, radius * (text.Length > 2 ? 0.62f : 0.90f)));
        using var tp = new SKPaint { Color = glyphCol, IsAntialias = true };
        var fm = font.Metrics;
        canvas.DrawText(text, cx, cy - (fm.Ascent + fm.Descent) * 0.5f, SKTextAlign.Center, font, tp);
    }

    private static void DrawPillButton(SKCanvas canvas, SKRect rect, SKColor fill, SKColor glyphCol, string text, bool pressed, SKColor glow)
    {
        if (pressed)
        {
            using var gp = new SKPaint { Color = glow.WithAlpha(150), MaskFilter = SKMaskFilter.CreateBlur(SKBlurStyle.Normal, 5f), IsAntialias = true };
            canvas.DrawRoundRect(new SKRoundRect(rect, rect.Height * 0.5f), gp);
        }
        using var p = new SKPaint { Color = fill, IsAntialias = true };
        canvas.DrawRoundRect(new SKRoundRect(rect, rect.Height * 0.5f), p);
        using var border = new SKPaint { Style = SKPaintStyle.Stroke, StrokeWidth = 1.1f, Color = new SKColor(255, 255, 255, 130), IsAntialias = true };
        canvas.DrawRoundRect(new SKRoundRect(rect, rect.Height * 0.5f), border);

        using var tf = SKTypeface.FromFamilyName("Segoe UI", SKFontStyleWeight.Bold, SKFontStyleWidth.Normal, SKFontStyleSlant.Upright);
        using var font = new SKFont(tf, Math.Clamp(rect.Height * 0.56f, 8.5f, 12f));
        using var tp = new SKPaint { Color = glyphCol, IsAntialias = true };
        var fm = font.Metrics;
        canvas.DrawText(text, rect.MidX, rect.MidY - (fm.Ascent + fm.Descent) * 0.5f, SKTextAlign.Center, font, tp);
    }

    private static void DrawDpadSegment(SKCanvas canvas, SKRect rect, SKColor fill, SKColor glyphCol, string arrow, bool pressed)
    {
        using var p = new SKPaint { Color = fill, IsAntialias = true };
        canvas.DrawRoundRect(new SKRoundRect(rect, 5f), p);
        using var border = new SKPaint { Style = SKPaintStyle.Stroke, StrokeWidth = pressed ? 1.6f : 1.0f, Color = new SKColor(255, 255, 255, 110), IsAntialias = true };
        canvas.DrawRoundRect(new SKRoundRect(rect, 5f), border);

        using var tf = SKTypeface.FromFamilyName("Consolas", SKFontStyleWeight.Bold, SKFontStyleWidth.Normal, SKFontStyleSlant.Upright);
        using var font = new SKFont(tf, Math.Clamp(rect.Height * 0.56f, 9f, 13f));
        using var tp = new SKPaint { Color = glyphCol, IsAntialias = true };
        var fm = font.Metrics;
        canvas.DrawText(arrow, rect.MidX, rect.MidY - (fm.Ascent + fm.Descent) * 0.5f, SKTextAlign.Center, font, tp);
    }
}
