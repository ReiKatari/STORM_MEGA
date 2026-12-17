// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Globalization;
using Avalonia;
using Avalonia.Controls;
using Avalonia.Controls.Shapes;
using Avalonia.Input;
using Avalonia.Layout;
using Avalonia.Media;

namespace StormMega.UI.Views.Emulation;

public sealed class StormSpeedRadialOverlay : Grid
{
    public static readonly float[] FastForwardPresets = [1.5f, 2.0f, 3.0f, 4.0f, 6.0f, 8.0f];
    public static readonly float[] RewindPresets = [0.5f, 1.0f, 1.5f, 2.0f, 3.0f, 4.0f];

    private const double WheelDiameter = 224.0;
    private const double WheelRadius = 104.0;
    private const double HubRadius = 38.0;

    private readonly Canvas _wheelCanvas;
    private readonly List<Border> _sectorBadges = [];
    private readonly List<TextBlock> _sectorLabels = [];
    private readonly Border _hubBorder;
    private readonly TextBlock _hubTitle;
    private readonly TextBlock _hubSpeedText;

    private float[] _presets = FastForwardPresets;
    private float _currentSpeed = 2.0f;
    private Color _accentColor = Color.Parse("#F59E0B");
    private Point _wheelCenter;
    private int? _hoveredSector;
    private Action<float>? _onSelectSpeed;

    public StormSpeedRadialOverlay()
    {
        IsVisible = false;
        Background = new SolidColorBrush(Color.FromArgb(95, 4, 6, 12));
        HorizontalAlignment = HorizontalAlignment.Stretch;
        VerticalAlignment = VerticalAlignment.Stretch;

        _wheelCanvas = new Canvas
        {
            Width = WheelDiameter,
            Height = WheelDiameter,
            HorizontalAlignment = HorizontalAlignment.Left,
            VerticalAlignment = VerticalAlignment.Top,
        };

        var outerRing = new Ellipse
        {
            Width = WheelRadius * 2,
            Height = WheelRadius * 2,
            Fill = new SolidColorBrush(Color.FromArgb(242, 11, 17, 32)),
            StrokeThickness = 1.5,
        };
        Canvas.SetLeft(outerRing, (WheelDiameter - WheelRadius * 2) * 0.5);
        Canvas.SetTop(outerRing, (WheelDiameter - WheelRadius * 2) * 0.5);
        _wheelCanvas.Children.Add(outerRing);

        for (int i = 0; i < 6; i++)
        {
            var tb = new TextBlock
            {
                FontSize = 12,
                FontWeight = FontWeight.Bold,
                Foreground = Brushes.White,
                HorizontalAlignment = HorizontalAlignment.Center,
                VerticalAlignment = VerticalAlignment.Center,
            };
            var badge = new Border
            {
                Width = 52,
                Height = 28,
                CornerRadius = new CornerRadius(14),
                BorderThickness = new Thickness(1),
                Cursor = new Cursor(StandardCursorType.Hand),
                Child = tb,
            };
            int sectorIdx = i;
            badge.PointerPressed += (_, e) =>
            {
                e.Handled = true;
                SelectSectorAndClose(sectorIdx);
            };
            double midDeg = -120.0 + i * 60.0 + 30.0;
            double rad = midDeg * Math.PI / 180.0;
            double ringR = WheelRadius * 0.67;
            double cx = WheelDiameter * 0.5 + ringR * Math.Cos(rad) - 26.0;
            double cy = WheelDiameter * 0.5 + ringR * Math.Sin(rad) - 14.0;
            Canvas.SetLeft(badge, cx);
            Canvas.SetTop(badge, cy);
            _sectorBadges.Add(badge);
            _sectorLabels.Add(tb);
            _wheelCanvas.Children.Add(badge);
        }

        _hubTitle = new TextBlock
        {
            FontSize = 9.5,
            FontWeight = FontWeight.Bold,
            HorizontalAlignment = HorizontalAlignment.Center,
        };
        _hubSpeedText = new TextBlock
        {
            FontSize = 13.5,
            FontWeight = FontWeight.ExtraBold,
            Foreground = Brushes.White,
            HorizontalAlignment = HorizontalAlignment.Center,
        };
        _hubBorder = new Border
        {
            Width = HubRadius * 2,
            Height = HubRadius * 2,
            CornerRadius = new CornerRadius(HubRadius),
            Background = new SolidColorBrush(Color.Parse("#0E1525")),
            BorderThickness = new Thickness(1.6),
            Child = new StackPanel
            {
                Spacing = 1,
                VerticalAlignment = VerticalAlignment.Center,
                HorizontalAlignment = HorizontalAlignment.Center,
                Children = { _hubTitle, _hubSpeedText }
            }
        };
        Canvas.SetLeft(_hubBorder, WheelDiameter * 0.5 - HubRadius);
        Canvas.SetTop(_hubBorder, WheelDiameter * 0.5 - HubRadius);
        _wheelCanvas.Children.Add(_hubBorder);
        Children.Add(_wheelCanvas);

        PointerMoved += (_, e) => UpdateDragPointer(e.GetPosition(this));
        PointerPressed += (_, e) =>
        {
            e.Handled = true;
            int? hit = ResolveSector(e.GetPosition(this));
            if (hit.HasValue)
            {
                SelectSectorAndClose(hit.Value);
            }
            else
            {
                Dismiss();
            }
        };
    }

    public void Open(Point anchorInParent, string title, float[] presets, float currentSpeed, Color accent, Action<float> onSelect)
    {
        _presets = presets.Length == 6 ? presets : FastForwardPresets;
        _currentSpeed = currentSpeed;
        _accentColor = accent;
        _onSelectSpeed = onSelect;
        _hoveredSector = null;
        _hubTitle.Text = title;
        _hubTitle.Foreground = new SolidColorBrush(accent);
        _hubBorder.BorderBrush = new SolidColorBrush(Color.FromArgb(185, accent.R, accent.G, accent.B));

        double vw = Bounds.Width > 0 ? Bounds.Width : 960;
        double vh = Bounds.Height > 0 ? Bounds.Height : 600;
        double margin = WheelRadius + 16.0;
        double cx = Math.Clamp(anchorInParent.X, Math.Min(margin, vw * 0.5), Math.Max(margin, vw - margin));
        double cy = Math.Clamp(anchorInParent.Y, Math.Min(margin, vh * 0.5), Math.Max(margin, vh - margin));
        _wheelCenter = new Point(cx, cy);
        _wheelCanvas.Margin = new Thickness(cx - WheelDiameter * 0.5, cy - WheelDiameter * 0.5, 0, 0);

        RefreshVisuals();
        IsVisible = true;
    }

    public void UpdateDragPointer(Point ptInParent)
    {
        if (!IsVisible) return;
        int? next = ResolveSector(ptInParent);
        if (next != _hoveredSector)
        {
            _hoveredSector = next;
            RefreshVisuals();
        }
    }

    public void FinishDragRelease()
    {
        if (!IsVisible) return;
        if (_hoveredSector.HasValue && _hoveredSector.Value >= 0 && _hoveredSector.Value < _presets.Length)
        {
            SelectSectorAndClose(_hoveredSector.Value);
        }
    }

    public void Dismiss()
    {
        IsVisible = false;
        _hoveredSector = null;
        _onSelectSpeed = null;
    }

    private void SelectSectorAndClose(int idx)
    {
        if (idx >= 0 && idx < _presets.Length)
        {
            _onSelectSpeed?.Invoke(_presets[idx]);
        }
        Dismiss();
    }

    private int? ResolveSector(Point pt)
    {
        double dx = pt.X - _wheelCenter.X;
        double dy = pt.Y - _wheelCenter.Y;
        double dist = Math.Sqrt(dx * dx + dy * dy);
        if (dist < HubRadius || dist > WheelRadius * 1.45) return null;
        double deg = (Math.Atan2(dy, dx) * 180.0 / Math.PI + 360.0) % 360.0;
        double shifted = (deg - 240.0 + 360.0) % 360.0;
        return Math.Clamp((int)(shifted / 60.0), 0, _presets.Length - 1);
    }

    private void RefreshVisuals()
    {
        int activeIdx = 0;
        double bestDiff = double.MaxValue;
        for (int i = 0; i < _presets.Length; i++)
        {
            double diff = Math.Abs(_presets[i] - _currentSpeed);
            if (diff < bestDiff)
            {
                bestDiff = diff;
                activeIdx = i;
            }
        }

        for (int i = 0; i < 6 && i < _presets.Length; i++)
        {
            bool hovered = _hoveredSector == i;
            bool active = activeIdx == i;
            _sectorLabels[i].Text = FormatSpeed(_presets[i]);
            _sectorLabels[i].Foreground = (hovered || active) ? Brushes.White : new SolidColorBrush(Color.Parse("#CBD5E1"));
            _sectorBadges[i].Background = new SolidColorBrush(hovered
                ? Color.FromArgb(145, _accentColor.R, _accentColor.G, _accentColor.B)
                : active
                    ? Color.FromArgb(65, _accentColor.R, _accentColor.G, _accentColor.B)
                    : Color.FromArgb(75, 22, 30, 48));
            _sectorBadges[i].BorderBrush = new SolidColorBrush(hovered || active
                ? _accentColor
                : Color.FromArgb(60, 148, 163, 184));
        }

        float shown = _hoveredSector.HasValue && _hoveredSector.Value < _presets.Length
            ? _presets[_hoveredSector.Value]
            : _currentSpeed;
        _hubSpeedText.Text = FormatSpeed(shown);
    }

    public static string FormatSpeed(float speed)
    {
        return Math.Abs(speed % 1f) < 0.001f
            ? $"{Math.Round(speed).ToString(CultureInfo.InvariantCulture)}x"
            : $"{speed.ToString("0.0", CultureInfo.InvariantCulture)}x";
    }
}
