// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Controls;
using Avalonia.Input;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Platform;
using Avalonia.Rendering.SceneGraph;
using Avalonia.Skia;
using Avalonia.Threading;
using SkiaSharp;
using Storm.AuroraFluid.Kit.Controls;
using StormMega.Core.Localization;
using StormMega.UI.Common;

namespace StormMega.UI.Views.Modals;

public enum TvCalibrationMode
{
    Off = 0,
    WhiteSnow = 1,
    Ueit = 2,
    Tit0249 = 3,
    Smpte = 4,
    Pm5544 = 5,
    Ebu = 6,
    Fubk = 7,
    IndianHead = 8,
}

public static class TvCalibrationModeExtensions
{
    public static readonly TvCalibrationMode[] SelectableModes =
    [
        TvCalibrationMode.WhiteSnow,
        TvCalibrationMode.Ueit,
        TvCalibrationMode.Tit0249,
        TvCalibrationMode.Smpte,
        TvCalibrationMode.Pm5544,
        TvCalibrationMode.Ebu,
        TvCalibrationMode.Fubk,
        TvCalibrationMode.IndianHead,
    ];

    public static string ToId(this TvCalibrationMode mode) => mode switch
    {
        TvCalibrationMode.WhiteSnow => "white_snow",
        TvCalibrationMode.Ueit => "ueit",
        TvCalibrationMode.Tit0249 => "tit_0249",
        TvCalibrationMode.Smpte => "smpte",
        TvCalibrationMode.Pm5544 => "pm5544",
        TvCalibrationMode.Ebu => "ebu",
        TvCalibrationMode.Fubk => "fubk",
        TvCalibrationMode.IndianHead => "indian_head",
        _ => "off",
    };

    public static TvCalibrationMode FromId(string? id) => (id ?? string.Empty).Trim().ToLowerInvariant() switch
    {
        "white_snow" => TvCalibrationMode.WhiteSnow,
        "ueit" => TvCalibrationMode.Ueit,
        "tit_0249" => TvCalibrationMode.Tit0249,
        "smpte" => TvCalibrationMode.Smpte,
        "pm5544" => TvCalibrationMode.Pm5544,
        "ebu" => TvCalibrationMode.Ebu,
        "fubk" => TvCalibrationMode.Fubk,
        "indian_head" => TvCalibrationMode.IndianHead,
        _ => TvCalibrationMode.Off,
    };

    public static TvCalibrationMode Next(TvCalibrationMode current)
    {
        int idx = Array.IndexOf(SelectableModes, current);
        return idx < 0 ? SelectableModes[0] : SelectableModes[(idx + 1) % SelectableModes.Length];
    }

    public static TvCalibrationMode Prev(TvCalibrationMode current)
    {
        int idx = Array.IndexOf(SelectableModes, current);
        return idx < 0 ? SelectableModes[^1] : SelectableModes[(idx - 1 + SelectableModes.Length) % SelectableModes.Length];
    }

    public static string GetLabel(TvCalibrationMode mode) => mode switch
    {
        TvCalibrationMode.Off => MegaLoc.T("TvModeOff"),
        TvCalibrationMode.WhiteSnow => MegaLoc.T("TvModeWhiteSnow"),
        TvCalibrationMode.Ueit => MegaLoc.T("TvModeUeit"),
        TvCalibrationMode.Tit0249 => MegaLoc.T("TvModeTit0249"),
        TvCalibrationMode.Smpte => MegaLoc.T("TvModeSmpte"),
        TvCalibrationMode.Pm5544 => MegaLoc.T("TvModePm5544"),
        TvCalibrationMode.Ebu => MegaLoc.T("TvModeEbu"),
        TvCalibrationMode.Fubk => MegaLoc.T("TvModeFubk"),
        TvCalibrationMode.IndianHead => MegaLoc.T("TvModeIndianHead"),
        _ => MegaLoc.T("TvModeOff"),
    };
}

internal static class StormTvCalibrationPainter
{
    private const int SnowW = 320;
    private const int SnowH = 180;
    private static readonly byte[] s_snowBgra = new byte[SnowW * SnowH * 4];
    private static uint s_rngState = 0x5A17C391u;
    private static readonly object s_lock = new();
    private static SKImage? s_indianHeadImg;
    private static bool s_indianHeadLoaded;

    private static readonly SKColor[] Smpte75 =
    [
        new(191, 191, 191), new(191, 191, 0), new(0, 191, 191), new(0, 191, 0),
        new(191, 0, 191), new(191, 0, 0), new(0, 0, 191),
    ];

    private static readonly SKColor[] UeitPastel =
    [
        new(191, 191, 191), new(191, 191, 96), new(96, 191, 191), new(96, 191, 96),
        new(191, 96, 191), new(191, 96, 96), new(96, 96, 191), new(96, 96, 96),
    ];

    private static readonly SKColor[] UeitFull =
    [
        new(191, 191, 191), new(192, 192, 0), new(0, 192, 192), new(0, 192, 0),
        new(192, 0, 192), new(192, 0, 0), new(0, 0, 192), new(0, 0, 0),
    ];

    private static readonly SKColor[] Pm5544Colors =
    [
        new(191, 191, 0), new(0, 191, 191), new(0, 191, 0),
        new(191, 0, 191), new(191, 0, 0), new(0, 0, 191),
    ];

    private static readonly SKColor[] EbuColors =
    [
        new(255, 255, 255), new(192, 192, 0), new(0, 192, 192), new(0, 192, 0),
        new(192, 0, 192), new(192, 0, 0), new(0, 0, 192), new(0, 0, 0),
    ];

    public static void AdvanceSnowFrame()
    {
        lock (s_lock)
        {
            uint x = s_rngState == 0 ? 0x6D2B79F5u : s_rngState;
            const float tone = 0.24f;
            const float rScale = 1.0f + tone * 0.08f;
            const float gScale = 1.0f + tone * 0.02f;
            const float bScale = 1.0f - tone * 0.07f;
            int idx = 0;
            for (int y = 0; y < SnowH; y++)
            {
                float scanFactor = (y & 1) == 0 ? 0.91f : 1.04f;
                for (int px = 0; px < SnowW; px++)
                {
                    x ^= x << 13;
                    x ^= x >> 17;
                    x ^= x << 5;
                    uint a = x & 0xFFu;
                    uint b = (x >> 8) & 0xFFu;
                    float softLuma = (a + b) >> 1;
                    float luma = 18f + softLuma * 0.88f * scanFactor;
                    s_snowBgra[idx++] = (byte)Math.Clamp((int)(luma * bScale), 0, 255);
                    s_snowBgra[idx++] = (byte)Math.Clamp((int)(luma * gScale), 0, 255);
                    s_snowBgra[idx++] = (byte)Math.Clamp((int)(luma * rScale), 0, 255);
                    s_snowBgra[idx++] = 255;
                }
            }
            s_rngState = x;
        }
    }

    private static SKImage? ResolveIndianHeadImage()
    {
        lock (s_lock)
        {
            if (s_indianHeadLoaded) return s_indianHeadImg;
            s_indianHeadLoaded = true;
            try
            {
                var uri = new Uri("avares://StormMega.UI/Assets/tv_card_indian_head.png");
                if (AssetLoader.Exists(uri))
                {
                    using var stream = AssetLoader.Open(uri);
                    using var data = SKData.Create(stream);
                    s_indianHeadImg = SKImage.FromEncodedData(data);
                }
            }
            catch
            {
                s_indianHeadImg = null;
            }
            return s_indianHeadImg;
        }
    }

    public static void DrawCard(SKCanvas canvas, TvCalibrationMode mode, float w, float h, float opacity, bool showScrim, bool isDark)
    {
        if (w <= 1f || h <= 1f || mode == TvCalibrationMode.Off) return;
        float clampedAlpha = Math.Clamp(opacity, 0.05f, 1.0f);
        byte alphaByte = (byte)Math.Round(clampedAlpha * 255f);

        int saveCount = clampedAlpha < 0.999f
            ? canvas.SaveLayer(new SKRect(0, 0, w, h), new SKPaint { Color = new SKColor(255, 255, 255, alphaByte) })
            : canvas.Save();
        try
        {
            switch (mode)
            {
                case TvCalibrationMode.WhiteSnow:
                    DrawWhiteSnow(canvas, w, h);
                    break;
                case TvCalibrationMode.Ueit:
                    DrawIn4x3(canvas, w, h, new SKColor(64, 64, 64), DrawUeit);
                    break;
                case TvCalibrationMode.Tit0249:
                    DrawIn4x3(canvas, w, h, new SKColor(42, 42, 42), DrawTit0249);
                    break;
                case TvCalibrationMode.Smpte:
                    DrawSmpte(canvas, w, h);
                    break;
                case TvCalibrationMode.Pm5544:
                    DrawIn4x3(canvas, w, h, new SKColor(64, 64, 64), DrawPm5544);
                    break;
                case TvCalibrationMode.Ebu:
                    DrawBars(canvas, 0, 0, w, h, EbuColors);
                    break;
                case TvCalibrationMode.Fubk:
                    DrawIn4x3(canvas, w, h, new SKColor(62, 62, 62), DrawFubk);
                    break;
                case TvCalibrationMode.IndianHead:
                    DrawIn4x3(canvas, w, h, new SKColor(18, 18, 18), DrawIndianHead);
                    break;
            }
        }
        finally
        {
            canvas.RestoreToCount(saveCount);
        }

        if (showScrim)
        {
            using var scrim = new SKPaint
            {
                Color = isDark ? new SKColor(10, 12, 18, 56) : new SKColor(246, 247, 250, 77),
                Style = SKPaintStyle.Fill,
            };
            canvas.DrawRect(0, 0, w, h, scrim);
        }
    }

    private static void DrawIn4x3(SKCanvas canvas, float w, float h, SKColor letterbox, Action<SKCanvas, float, float, float, float> draw)
    {
        using var bg = new SKPaint { Color = letterbox, Style = SKPaintStyle.Fill };
        canvas.DrawRect(0, 0, w, h, bg);
        const float targetAspect = 4f / 3f;
        float fw, fh;
        if (w / h > targetAspect) { fh = h; fw = fh * targetAspect; }
        else { fw = w; fh = fw / targetAspect; }
        float fx = (w - fw) * 0.5f;
        float fy = (h - fh) * 0.5f;
        canvas.Save();
        canvas.ClipRect(new SKRect(fx, fy, fx + fw, fy + fh));
        draw(canvas, fx, fy, fw, fh);
        canvas.Restore();
    }

    private static void DrawWhiteSnow(SKCanvas canvas, float w, float h)
    {
        byte[] copy;
        lock (s_lock)
        {
            if (s_snowBgra[3] == 0) AdvanceSnowFrame();
            copy = (byte[])s_snowBgra.Clone();
        }
        var info = new SKImageInfo(SnowW, SnowH, SKColorType.Bgra8888, SKAlphaType.Premul);
        using var img = SKImage.FromPixelCopy(info, copy, SnowW * 4);
        if (img != null)
        {
            canvas.DrawImage(img, SKRect.Create(0, 0, w, h), new SKSamplingOptions(SKFilterMode.Linear), null);
        }
        using var scan = new SKPaint { Color = new SKColor(0, 0, 0, 38), Style = SKPaintStyle.Fill };
        float step = MathF.Max(3f, h / 140f);
        for (float y = 0; y < h; y += step)
            canvas.DrawRect(0, y, w, step * 0.38f, scan);
        using var vignetteShader = SKShader.CreateRadialGradient(
            new SKPoint(w * 0.5f, h * 0.5f),
            MathF.Max(w, h) * 0.72f,
            [new SKColor(0, 0, 0, 0), new SKColor(0, 0, 0, 24), new SKColor(0, 0, 0, 135)],
            [0.55f, 0.82f, 1.0f],
            SKShaderTileMode.Clamp);
        using var vig = new SKPaint { Shader = vignetteShader, Style = SKPaintStyle.Fill };
        canvas.DrawRect(0, 0, w, h, vig);
    }

    private static void DrawBars(SKCanvas canvas, float x, float y, float w, float h, SKColor[] colors)
    {
        float bw = w / colors.Length;
        using var fill = new SKPaint { Style = SKPaintStyle.Fill };
        for (int i = 0; i < colors.Length; i++)
        {
            fill.Color = colors[i];
            canvas.DrawRect(x + i * bw, y, bw + 0.5f, h, fill);
        }
    }

    private static void DrawGraySteps(SKCanvas canvas, float x, float y, float w, float h, int steps)
    {
        float sw = w / steps;
        using var fill = new SKPaint { Style = SKPaintStyle.Fill };
        for (int i = 0; i < steps; i++)
        {
            byte v = (byte)Math.Clamp((int)MathF.Round(255f * i / Math.Max(1, steps - 1)), 0, 255);
            fill.Color = new SKColor(v, v, v);
            canvas.DrawRect(x + i * sw, y, sw + 0.5f, h, fill);
        }
    }

    private static void DrawGrill(SKCanvas canvas, float x, float y, float w, float h, int pairs, SKColor c1, SKColor c2)
    {
        int total = Math.Max(2, pairs * 2);
        float sw = w / total;
        using var fill = new SKPaint { Style = SKPaintStyle.Fill };
        for (int i = 0; i < total; i++)
        {
            fill.Color = (i & 1) == 0 ? c1 : c2;
            canvas.DrawRect(x + i * sw, y, sw + 0.4f, h, fill);
        }
    }

    private static void DrawSinGrill(SKCanvas canvas, float x, float y, float w, float h, int cycles)
    {
        int steps = Math.Max(16, cycles * 6);
        float dx = w / steps;
        using var fill = new SKPaint { Style = SKPaintStyle.Fill };
        for (int i = 0; i < steps; i++)
        {
            float phase = (i / (float)steps) * cycles * 2f * MathF.PI;
            byte v = (byte)Math.Clamp((int)MathF.Round(128f + 124f * MathF.Sin(phase)), 0, 255);
            fill.Color = new SKColor(v, v, v);
            canvas.DrawRect(x + i * dx, y, dx + 0.5f, h, fill);
        }
    }

    private static void DrawBullseye(SKCanvas canvas, float cx, float cy, float maxR, SKColor light, SKColor dark, int rings)
    {
        using var fill = new SKPaint { Style = SKPaintStyle.Fill, IsAntialias = true };
        for (int i = rings; i >= 1; i--)
        {
            fill.Color = (i & 1) == 0 ? light : dark;
            canvas.DrawCircle(cx, cy, maxR * (i / (float)rings), fill);
        }
    }

    private static void DrawCenteredText(SKCanvas canvas, string text, float cx, float cy, float size, SKColor color)
    {
        using var font = new SKFont(SKTypeface.FromFamilyName("Arial", SKFontStyle.Bold), size);
        using var paint = new SKPaint { Color = color, IsAntialias = true };
        font.MeasureText(text, out var bounds, paint);
        float y = cy - (bounds.Top + bounds.Bottom) * 0.5f;
        canvas.DrawText(text, cx, y, SKTextAlign.Center, font, paint);
    }

    private static void DrawSmpte(SKCanvas canvas, float w, float h)
    {
        float topH = h * 0.67f;
        float midH = h * 0.75f;
        DrawBars(canvas, 0, 0, w, topH, Smpte75);
        DrawBars(canvas, 0, topH, w, midH - topH, [
            new(0, 0, 191), new(16, 16, 16), new(191, 0, 191), new(16, 16, 16),
            new(0, 191, 191), new(16, 16, 16), new(191, 191, 191),
        ]);
        float unit = w / 28f;
        float x = 0;
        using var fill = new SKPaint { Style = SKPaintStyle.Fill };
        SKColor[] bottom = [new(0, 33, 76), new(255, 255, 255), new(50, 0, 106), new(16, 16, 16)];
        foreach (var c in bottom) { fill.Color = c; canvas.DrawRect(x, midH, unit * 5f, h - midH, fill); x += unit * 5f; }
        float pw = unit * (4f / 3f);
        fill.Color = new(6, 6, 6); canvas.DrawRect(x, midH, pw, h - midH, fill);
        fill.Color = new(16, 16, 16); canvas.DrawRect(x + pw, midH, pw, h - midH, fill);
        fill.Color = new(28, 28, 28); canvas.DrawRect(x + pw * 2f, midH, unit * 4f - pw * 2f, h - midH, fill);
        x += unit * 4f;
        fill.Color = new(16, 16, 16); canvas.DrawRect(x, midH, w - x, h - midH, fill);
    }

    private static void DrawUeit(SKCanvas canvas, float fx, float fy, float fw, float fh)
    {
        var gridBg = new SKColor(112, 112, 112);
        var gridLine = new SKColor(198, 198, 198);
        var circleBg = new SKColor(180, 180, 180);
        var white = new SKColor(255, 255, 255);
        var black = new SKColor(0, 0, 0);
        using var fill = new SKPaint { Color = gridBg, Style = SKPaintStyle.Fill, IsAntialias = true };
        using var stroke = new SKPaint { Color = gridLine, Style = SKPaintStyle.Stroke, StrokeWidth = MathF.Max(1.1f, fw * 0.0024f), IsAntialias = true };
        canvas.DrawRect(fx, fy, fw, fh, fill);
        const int cols = 16, rows = 12;
        float bx = fw * 0.03f, by = fh * 0.032f, iw = fw - 2 * bx, ih = fh - 2 * by;
        float cw = iw / cols, ch = ih / rows;
        for (int c = 0; c <= cols; c++) canvas.DrawLine(fx + bx + c * cw, fy + by, fx + bx + c * cw, fy + by + ih, stroke);
        for (int r = 0; r <= rows; r++) canvas.DrawLine(fx + bx, fy + by + r * ch, fx + bx + iw, fy + by + r * ch, stroke);
        for (int c = 0; c < cols; c++)
        {
            float sx = fx + bx + c * cw;
            fill.Color = (c & 1) == 0 ? white : black;
            canvas.DrawRect(sx, fy, cw, by * 0.55f, fill);
            canvas.DrawRect(sx, fy + fh - by * 0.55f, cw, by * 0.55f, fill);
            fill.Color = (c & 1) == 0 ? black : white;
            canvas.DrawRect(sx, fy + by * 0.55f, cw, by * 0.45f, fill);
            canvas.DrawRect(sx, fy + fh - by, cw, by * 0.45f, fill);
        }
        float cx = fx + fw * 0.5f, cy = fy + fh * 0.5f, mainR = fh * 0.415f;
        fill.Color = circleBg; canvas.DrawCircle(cx, cy, mainR, fill);
        DrawBars(canvas, fx + bx, fy + fh * 0.242f, iw, fh * 0.098f, UeitPastel);
        fill.Color = black; canvas.DrawRect(fx + bx, fy + fh * 0.340f, iw, fh * 0.058f, fill);
        DrawGraySteps(canvas, fx + fw * 0.148f, fy + fh * 0.340f, fw * 0.704f, fh * 0.058f, 9);
        canvas.Save();
        using var clip = new SKPath(); clip.AddCircle(cx, cy, mainR); canvas.ClipPath(clip);
        using var grad = SKShader.CreateLinearGradient(new SKPoint(fx + fw * 0.18f, 0), new SKPoint(fx + fw * 0.82f, 0), [new SKColor(0, 232, 0), new SKColor(255, 0, 255)], SKShaderTileMode.Clamp);
        using var gp = new SKPaint { Shader = grad, Style = SKPaintStyle.Fill };
        canvas.DrawRect(fx + fw * 0.18f, fy + fh * 0.552f, fw * 0.64f, fh * 0.053f, gp);
        canvas.Restore();
        int[] mbSegs = [12, 18, 26, 36, 26, 18, 12, 10];
        string[] mbLabels = ["2", "3", "4", "5", "4", "3", "2", ""];
        float mbW = iw / mbSegs.Length, mbTop = fy + fh * 0.605f, mbH = fh * 0.055f;
        for (int i = 0; i < mbSegs.Length; i++)
        {
            float sx = fx + bx + i * mbW;
            DrawGrill(canvas, sx, mbTop, mbW, mbH, mbSegs[i], new(188, 188, 188), new(48, 48, 48));
            if (mbLabels[i].Length > 0) DrawCenteredText(canvas, mbLabels[i], sx + mbW * 0.12f, mbTop + mbH * 0.5f, mbH * 0.6f, white);
        }
        DrawBars(canvas, fx + bx, fy + fh * 0.660f, iw, fh * 0.100f, UeitFull);
    }

    private static void DrawTit0249(SKCanvas canvas, float fx, float fy, float fw, float fh)
    {
        var white = new SKColor(248, 248, 248);
        var gray = new SKColor(112, 112, 112);
        var black = new SKColor(10, 10, 10);
        using var fill = new SKPaint { Color = white, Style = SKPaintStyle.Fill, IsAntialias = true };
        using var stroke = new SKPaint { Color = black, Style = SKPaintStyle.Stroke, StrokeWidth = MathF.Max(1.6f, fw * 0.0052f), IsAntialias = true };
        canvas.DrawRect(fx, fy, fw, fh, fill);
        float cw = fw / 8f, rh = fh / 6f;
        fill.Color = gray;
        canvas.DrawRect(fx, fy, fw, rh, fill);
        canvas.DrawRect(fx, fy + fh - rh, fw, rh, fill);
        canvas.DrawRect(fx, fy + rh, cw, fh - 2 * rh, fill);
        canvas.DrawRect(fx + fw - cw, fy + rh, cw, fh - 2 * rh, fill);
        for (int c = 0; c <= 8; c++) canvas.DrawLine(fx + c * cw, fy, fx + c * cw, fy + fh, stroke);
        for (int r = 0; r <= 6; r++) canvas.DrawLine(fx, fy + r * rh, fx + fw, fy + r * rh, stroke);
        float cx = fx + fw * 0.5f, cy = fy + fh * 0.5f, mainR = fh * 0.345f;
        fill.Color = white; canvas.DrawCircle(cx, cy, mainR, fill);
        stroke.StrokeWidth = MathF.Max(2.2f, fh * 0.0085f); canvas.DrawCircle(cx, cy, mainR, stroke);
        float br = fh * 0.028f;
        DrawBullseye(canvas, fx + cw * 1.76f, fy + rh * 1.72f, br, white, black, 4);
        DrawBullseye(canvas, fx + fw - cw * 1.76f, fy + rh * 1.72f, br, white, black, 4);
        DrawBullseye(canvas, fx + cw * 1.76f, fy + fh - rh * 1.72f, br, white, black, 4);
        DrawBullseye(canvas, fx + fw - cw * 1.76f, fy + fh - rh * 1.72f, br, white, black, 4);
        DrawBullseye(canvas, cx, cy, fh * 0.028f, white, black, 4);
        DrawGraySteps(canvas, cx - fw * 0.105f, cy - fh * 0.258f, fw * 0.23f, fh * 0.055f, 6);
        DrawGraySteps(canvas, cx - fw * 0.105f, cy + fh * 0.215f, fw * 0.23f, fh * 0.055f, 6);
        for (int i = 0; i < 6; i++)
        {
            float tx = fx + (i + 1.5f) * cw;
            DrawCenteredText(canvas, (i + 2).ToString(), tx, fy + rh * 0.36f, fh * 0.052f, black);
            DrawCenteredText(canvas, (i + 2).ToString(), tx, fy + fh - rh * 0.30f, fh * 0.052f, black);
        }
        string[] sides = ["\u0411", "\u0412", "\u0413", "\u0414"];
        for (int i = 0; i < 4; i++)
        {
            float ty = fy + (i + 1.5f) * rh;
            DrawCenteredText(canvas, sides[i], fx + cw * 0.30f, ty, fh * 0.052f, black);
            DrawCenteredText(canvas, sides[i], fx + fw - cw * 0.30f, ty, fh * 0.052f, black);
        }
        DrawCenteredText(canvas, "\u0422\u0430\u0431\u043B\u0438\u0446\u0430", cx - fw * 0.095f, cy - fh * 0.125f, fh * 0.036f, black);
        DrawCenteredText(canvas, "0249 \u0431\u0438\u0441", cx - fw * 0.088f, cy - fh * 0.074f, fh * 0.032f, black);
        fill.Color = black;
        canvas.DrawRect(cx - fw * 0.06f, cy + fh * 0.072f, fw * 0.12f, fh * 0.032f, fill);
        float mbW = fw * 0.244f, mbSw = mbW / 4f, mbLeft = cx - mbW * 0.5f, mbTop = cy + fh * 0.174f;
        int[] freqs = [6, 9, 12, 16];
        string[] names = ["450", "500", "550", "600"];
        for (int i = 0; i < 4; i++)
        {
            DrawGrill(canvas, mbLeft + i * mbSw + 1, mbTop, mbSw - 2, fh * 0.026f, freqs[i], white, black);
            DrawCenteredText(canvas, names[i], mbLeft + (i + 0.5f) * mbSw, mbTop - fh * 0.02f, fh * 0.03f, black);
        }
    }

    private static void DrawPm5544(SKCanvas canvas, float fx, float fy, float fw, float fh)
    {
        var white = new SKColor(255, 255, 255);
        var black = new SKColor(0, 0, 0);
        using var fill = new SKPaint { Color = new SKColor(128, 128, 128), Style = SKPaintStyle.Fill, IsAntialias = true };
        using var stroke = new SKPaint { Color = white, Style = SKPaintStyle.Stroke, StrokeWidth = MathF.Max(1.2f, fw * 0.0038f) };
        canvas.DrawRect(fx, fy, fw, fh, fill);
        float cell = fw * (28f / 500f), cx = fx + fw * 0.5f, cy = fy + fh * 0.5f;
        for (float gx = cx; gx >= fx; gx -= cell) canvas.DrawLine(gx, fy, gx, fy + fh, stroke);
        for (float gx = cx + cell; gx <= fx + fw; gx += cell) canvas.DrawLine(gx, fy, gx, fy + fh, stroke);
        for (float gy = cy; gy >= fy; gy -= cell) canvas.DrawLine(fx, gy, fx + fw, gy, stroke);
        for (float gy = cy + cell; gy <= fy + fh; gy += cell) canvas.DrawLine(fx, gy, fx + fw, gy, stroke);
        float r = 6f * cell;
        canvas.Save();
        using var clip = new SKPath(); clip.AddCircle(cx, cy, r); canvas.ClipPath(clip);
        fill.Color = white; canvas.DrawRect(cx - r, cy - r, r * 2, r * 2, fill);
        fill.Color = black; canvas.DrawRect(cx - 2f * cell, cy - 5.5f * cell, 4f * cell, 1.1f * cell, fill);
        DrawBars(canvas, cx - r, cy - 2.5f * cell, r * 2, 2f * cell, Pm5544Colors);
        fill.Color = black; canvas.DrawRect(cx - r, cy - 0.5f * cell, r * 2, cell, fill);
        canvas.DrawLine(cx - r, cy, cx + r, cy, stroke);
        int[] freqs = [6, 12, 18, 25, 34];
        for (int i = 0; i < 5; i++) DrawSinGrill(canvas, cx - 5f * cell + i * 2f * cell, cy + 0.5f * cell, 2f * cell, 2f * cell, freqs[i]);
        DrawGraySteps(canvas, cx - 5f * cell, cy + 2.5f * cell, 10f * cell, cell, 6);
        fill.Color = black; canvas.DrawRect(cx - 3f * cell, cy + 3.5f * cell, 6f * cell, cell, fill);
        fill.Color = new(192, 192, 0); canvas.DrawRect(cx - r, cy + 4.5f * cell, r * 2, r - 4.5f * cell, fill);
        fill.Color = new(191, 0, 0); canvas.DrawRect(cx - 0.5f * cell, cy + 4.5f * cell, cell, r - 4.5f * cell, fill);
        canvas.Restore();
    }

    private static void DrawFubk(SKCanvas canvas, float fx, float fy, float fw, float fh)
    {
        var white = new SKColor(255, 255, 255);
        var black = new SKColor(0, 0, 0);
        using var fill = new SKPaint { Color = new SKColor(62, 62, 62), Style = SKPaintStyle.Fill, IsAntialias = true };
        using var stroke = new SKPaint { Color = white, Style = SKPaintStyle.Stroke, StrokeWidth = MathF.Max(1.1f, fw * 0.0032f), IsAntialias = true };
        canvas.DrawRect(fx, fy, fw, fh, fill);
        float cell = fw * (26f / 500f), cx = fx + fw * 0.5f, cy = fy + fh * 0.5f;
        for (float gx = cx; gx >= fx; gx -= cell) canvas.DrawLine(gx, fy, gx, fy + fh, stroke);
        for (float gx = cx + cell; gx <= fx + fw; gx += cell) canvas.DrawLine(gx, fy, gx, fy + fh, stroke);
        for (float gy = cy; gy >= fy; gy -= cell) canvas.DrawLine(fx, gy, fx + fw, gy, stroke);
        for (float gy = cy + cell; gy <= fy + fh; gy += cell) canvas.DrawLine(fx, gy, fx + fw, gy, stroke);
        float rL = cx - 6f * cell, rT = cy - 5f * cell, rW = 12f * cell;
        DrawBars(canvas, rL, rT, rW, 3f * cell, UeitFull);
        DrawGraySteps(canvas, rL, rT + 3f * cell, rW, 2f * cell, 5);
        fill.Color = white; canvas.DrawRect(rL, rT + 5f * cell, rW, 3f * cell, fill);
        fill.Color = black;
        canvas.DrawRect(cx - 3.6f * cell, rT + 5f * cell, 3.56f * cell, cell, fill);
        canvas.DrawRect(cx + 0.04f * cell, rT + 5f * cell, 3.56f * cell, cell, fill);
        DrawSinGrill(canvas, cx - 4.3f * cell, rT + 6f * cell, 1.8f * cell, cell, 6);
        DrawSinGrill(canvas, cx - 2.2f * cell, rT + 6f * cell, 1.7f * cell, cell, 10);
        DrawSinGrill(canvas, cx + 0.5f * cell, rT + 6f * cell, 1.7f * cell, cell, 14);
        fill.Color = new(177, 128, 0); canvas.DrawRect(cx + 2.5f * cell, rT + 6f * cell, 3f * cell, cell, fill);
        using var rGrad = SKShader.CreateLinearGradient(new SKPoint(rL, 0), new SKPoint(cx + 2f * cell, 0), [new SKColor(254, 13, 94), black], SKShaderTileMode.Clamp);
        using var bGrad = SKShader.CreateLinearGradient(new SKPoint(rL, 0), new SKPoint(cx + 2f * cell, 0), [new SKColor(95, 64, 255), black], SKShaderTileMode.Clamp);
        using var gp = new SKPaint { Style = SKPaintStyle.Fill };
        gp.Shader = rGrad; canvas.DrawRect(rL, rT + 8f * cell, 8f * cell, cell, gp);
        gp.Shader = bGrad; canvas.DrawRect(rL, rT + 9f * cell, 8f * cell, cell, gp);
        stroke.StrokeWidth = MathF.Max(1.5f, fw * 0.0040f);
        canvas.DrawCircle(cx, cy, 6.72f * cell, stroke);
    }

    private static void DrawIndianHead(SKCanvas canvas, float fx, float fy, float fw, float fh)
    {
        var img = ResolveIndianHeadImage();
        if (img != null)
        {
            canvas.DrawImage(img, SKRect.Create(fx, fy, fw, fh), new SKSamplingOptions(SKFilterMode.Linear), null);
            return;
        }
        using var fill = new SKPaint { Color = new SKColor(42, 42, 42), Style = SKPaintStyle.Fill, IsAntialias = true };
        using var stroke = new SKPaint { Color = new SKColor(220, 218, 206), Style = SKPaintStyle.Stroke, StrokeWidth = MathF.Max(2f, fh * 0.006f), IsAntialias = true };
        canvas.DrawRect(fx, fy, fw, fh, fill);
        float cx = fx + fw * 0.5f, cy = fy + fh * 0.5f;
        fill.Color = new(138, 136, 128); canvas.DrawCircle(cx, cy, fh * 0.45f, fill); canvas.DrawCircle(cx, cy, fh * 0.45f, stroke);
        fill.Color = new(22, 22, 22); canvas.DrawCircle(cx, cy, fh * 0.25f, fill); canvas.DrawCircle(cx, cy, fh * 0.25f, stroke);
        DrawBullseye(canvas, cx - fw * 0.36f, cy - fh * 0.32f, fh * 0.11f, new(220, 218, 206), new(22, 22, 22), 4);
        DrawBullseye(canvas, cx + fw * 0.36f, cy - fh * 0.32f, fh * 0.11f, new(220, 218, 206), new(22, 22, 22), 4);
        DrawBullseye(canvas, cx - fw * 0.36f, cy + fh * 0.32f, fh * 0.11f, new(220, 218, 206), new(22, 22, 22), 4);
        DrawBullseye(canvas, cx + fw * 0.36f, cy + fh * 0.32f, fh * 0.11f, new(220, 218, 206), new(22, 22, 22), 4);
        DrawCenteredText(canvas, "PLEASE STAND BY", cx, cy, fh * 0.075f, new(220, 218, 206));
    }
}

public sealed class StormTvCalibrationCanvasControl : Control
{
    private DispatcherTimer? _timer;
    public TvCalibrationMode Mode { get; set; } = TvCalibrationMode.Off;
    public bool OverlayEnabled { get; set; }
    public float OpacityLevel { get; set; } = 0.52f;
    public bool ShowScrim { get; set; } = true;
    public bool IsDarkTheme { get; set; } = true;

    public StormTvCalibrationCanvasControl()
    {
        ClipToBounds = true;
        IsHitTestVisible = false;
    }

    public void RefreshState(TvCalibrationMode mode, bool enabled, float opacity, bool showScrim, bool isDark)
    {
        Mode = mode;
        OverlayEnabled = enabled;
        OpacityLevel = opacity;
        ShowScrim = showScrim;
        IsDarkTheme = isDark;
        UpdateTimer();
        InvalidateVisual();
    }

    protected override void OnAttachedToVisualTree(VisualTreeAttachmentEventArgs e)
    {
        base.OnAttachedToVisualTree(e);
        UpdateTimer();
    }

    protected override void OnDetachedFromVisualTree(VisualTreeAttachmentEventArgs e)
    {
        _timer?.Stop();
        base.OnDetachedFromVisualTree(e);
    }

    private void UpdateTimer()
    {
        bool shouldRun = OverlayEnabled && Mode == TvCalibrationMode.WhiteSnow;
        if (shouldRun)
        {
            _timer ??= new DispatcherTimer(TimeSpan.FromMilliseconds(42), DispatcherPriority.Render, (_, _) =>
            {
                StormTvCalibrationPainter.AdvanceSnowFrame();
                InvalidateVisual();
            });
            if (!_timer.IsEnabled) _timer.Start();
        }
        else
        {
            _timer?.Stop();
        }
    }

    public override void Render(DrawingContext context)
    {
        if (!OverlayEnabled || Mode == TvCalibrationMode.Off) return;
        var bounds = new Rect(0, 0, Bounds.Width, Bounds.Height);
        if (bounds.Width < 4 || bounds.Height < 4) return;
        context.Custom(new CalibrationDrawOp(bounds, Mode, OpacityLevel, ShowScrim, IsDarkTheme));
    }

    private sealed class CalibrationDrawOp(Rect bounds, TvCalibrationMode mode, float opacity, bool showScrim, bool isDark) : ICustomDrawOperation
    {
        public Rect Bounds { get; } = bounds;
        public bool HitTest(Point p) => false;
        public bool Equals(ICustomDrawOperation? other) => false;
        public void Dispose() { }

        public void Render(ImmediateDrawingContext context)
        {
            var leaseFeature = context.TryGetFeature<ISkiaSharpApiLeaseFeature>();
            if (leaseFeature == null) return;
            using var lease = leaseFeature.Lease();
            StormTvCalibrationPainter.DrawCard(lease.SkCanvas, mode, (float)Bounds.Width, (float)Bounds.Height, opacity, showScrim, isDark);
        }
    }
}

public sealed class StormTvCalibrationViewerModal : Grid
{
    private readonly StormTvCalibrationCanvasControl _canvas;
    private readonly TextBlock _titleText;
    private readonly Border _topHud;
    private readonly Border _bottomHud;
    private readonly WrapPanel _modePills;
    private readonly CheckBox _bgCheck;
    private TvCalibrationMode _currentMode;
    private bool _hudVisible = true;

    public event Action? CloseRequested;

    public StormTvCalibrationViewerModal()
    {
        Focusable = true;
        Background = Brushes.Black;
        var settings = StormMegaUiState.Instance.Settings;
        var startMode = TvCalibrationModeExtensions.FromId(settings.TvCalibrationMode);
        _currentMode = startMode == TvCalibrationMode.Off ? TvCalibrationMode.WhiteSnow : startMode;

        _canvas = new StormTvCalibrationCanvasControl();
        Children.Add(_canvas);

        _titleText = new TextBlock
        {
            FontSize = 15,
            FontWeight = FontWeight.SemiBold,
            Foreground = Brushes.White,
        };
        var closeBtn = new AuroraVolumetricButton { Height = 32, Padding = new Thickness(14, 0) };
        closeBtn.Content = new TextBlock { Text = MegaLoc.T("ActionClose"), FontSize = 12, FontWeight = FontWeight.SemiBold, Foreground = Brushes.White };
        closeBtn.Click += (_, _) => CloseRequested?.Invoke();

        _topHud = new Border
        {
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Top,
            Margin = new Thickness(16),
            Padding = new Thickness(16, 10),
            CornerRadius = new CornerRadius(14),
            Background = new SolidColorBrush(Color.FromArgb(204, 17, 22, 34)),
            BorderBrush = new SolidColorBrush(Color.FromArgb(85, 56, 189, 248)),
            BorderThickness = new Thickness(1),
            Child = new StackPanel
            {
                Orientation = Orientation.Horizontal,
                Spacing = 14,
                VerticalAlignment = VerticalAlignment.Center,
                Children =
                {
                    new StackPanel
                    {
                        Spacing = 2,
                        Children =
                        {
                            _titleText,
                            new TextBlock { Text = MegaLoc.T("TvCalibrationHudHint"), FontSize = 11, Foreground = new SolidColorBrush(Color.Parse("#B8C4D9")) },
                        },
                    },
                    closeBtn,
                },
            },
        };
        Children.Add(_topHud);

        _modePills = new WrapPanel { Orientation = Orientation.Horizontal };
        _bgCheck = new CheckBox
        {
            Content = MegaLoc.T("TvCalibrationBgToggle"),
            IsChecked = settings.TvCalibrationAsBackground,
            Foreground = Brushes.White,
            FontSize = 13,
            FontWeight = FontWeight.Medium,
        };
        _bgCheck.IsCheckedChanged += (_, _) =>
        {
            bool enabled = _bgCheck.IsChecked == true;
            var s = StormMegaUiState.Instance.Settings;
            if (enabled)
            {
                s.TvCalibrationMode = _currentMode.ToId();
                s.TvCalibrationAsBackground = true;
            }
            else
            {
                s.TvCalibrationAsBackground = false;
            }
            StormMegaUiState.Instance.SaveSettings();
            StormMegaUiState.Instance.NotifySkinOrOverlayChanged();
        };

        _bottomHud = new Border
        {
            HorizontalAlignment = HorizontalAlignment.Stretch,
            VerticalAlignment = VerticalAlignment.Bottom,
            Padding = new Thickness(16, 12),
            CornerRadius = new CornerRadius(16, 16, 0, 0),
            Background = new SolidColorBrush(Color.FromArgb(216, 17, 22, 34)),
            BorderBrush = new SolidColorBrush(Color.FromArgb(68, 56, 189, 248)),
            BorderThickness = new Thickness(1, 1, 1, 0),
            Child = new StackPanel { Spacing = 10, Children = { _modePills, _bgCheck } },
        };
        Children.Add(_bottomHud);

        PointerPressed += (_, e) =>
        {
            if (ReferenceEquals(e.Source, this) || ReferenceEquals(e.Source, _canvas))
            {
                _hudVisible = !_hudVisible;
                _topHud.IsVisible = _hudVisible;
                _bottomHud.IsVisible = _hudVisible;
            }
        };
        KeyDown += (_, e) =>
        {
            if (e.Key == Key.Left) { SelectMode(TvCalibrationModeExtensions.Prev(_currentMode)); e.Handled = true; }
            else if (e.Key == Key.Right) { SelectMode(TvCalibrationModeExtensions.Next(_currentMode)); e.Handled = true; }
            else if (e.Key is Key.Space or Key.Enter)
            {
                _hudVisible = !_hudVisible;
                _topHud.IsVisible = _hudVisible;
                _bottomHud.IsVisible = _hudVisible;
                e.Handled = true;
            }
            else if (e.Key == Key.Escape) { CloseRequested?.Invoke(); e.Handled = true; }
        };

        SelectMode(_currentMode, save: false);
    }

    private void SelectMode(TvCalibrationMode mode, bool save = true)
    {
        _currentMode = mode;
        _titleText.Text = $"{MegaLoc.T("TvCalibrationTitle")} - {TvCalibrationModeExtensions.GetLabel(mode)}";
        _canvas.RefreshState(mode, enabled: true, opacity: 1.0f, showScrim: false, isDark: true);
        RebuildPills();
        if (save)
        {
            StormMegaUiState.Instance.Settings.TvCalibrationMode = mode.ToId();
            StormMegaUiState.Instance.SaveSettings();
            StormMegaUiState.Instance.NotifySkinOrOverlayChanged();
        }
    }

    private void RebuildPills()
    {
        _modePills.Children.Clear();
        foreach (var item in TvCalibrationModeExtensions.SelectableModes)
        {
            bool sel = item == _currentMode;
            var btn = new Border
            {
                Margin = new Thickness(0, 0, 8, 6),
                Padding = new Thickness(12, 7),
                CornerRadius = new CornerRadius(10),
                Cursor = new Cursor(StandardCursorType.Hand),
                Background = new SolidColorBrush(Color.Parse(sel ? "#00B4D8" : "#232B3D")),
                BorderBrush = new SolidColorBrush(Color.Parse(sel ? "#FFFFFF" : "#3A4660")),
                BorderThickness = new Thickness(1),
                Child = new TextBlock
                {
                    Text = TvCalibrationModeExtensions.GetLabel(item),
                    FontSize = 12,
                    FontWeight = sel ? FontWeight.Bold : FontWeight.Medium,
                    Foreground = Brushes.White,
                },
            };
            var captured = item;
            btn.PointerPressed += (_, _) => SelectMode(captured);
            _modePills.Children.Add(btn);
        }
    }
}
