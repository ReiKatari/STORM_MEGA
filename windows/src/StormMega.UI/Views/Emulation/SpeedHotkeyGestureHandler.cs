// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Controls;
using Avalonia.Input;
using Avalonia.Interactivity;
using Avalonia.Threading;

namespace StormMega.UI.Views.Emulation;

public sealed class SpeedHotkeyGestureHandler
{
    public const long HoldThresholdMs = 260;
    public const long DoubleTapWindowMs = 280;

    public enum DownOutcome
    {
        PendingTapOrHold = 0,
        DoubleTapRadial = 1,
    }

    private long _lastShortTapUpMs = -1;
    private bool _preFirstTapActive;
    private long _activeDownMs = -1;
    private bool _gesturePreTapActive;
    private bool _momentaryHoldActive;
    private bool _doubleTapRadialActive;

    public bool IsMomentaryHeld => _momentaryHoldActive;
    public bool IsDoubleTapRadialActive => _doubleTapRadialActive;

    public DownOutcome OnPointerDown(long nowMs, bool currentActive, Action<bool> setActive, Action openRadial)
    {
        if (_lastShortTapUpMs >= 0 && (nowMs - _lastShortTapUpMs) >= 0 && (nowMs - _lastShortTapUpMs) <= DoubleTapWindowMs)
        {
            _lastShortTapUpMs = -1;
            _doubleTapRadialActive = true;
            _momentaryHoldActive = false;
            _activeDownMs = nowMs;
            setActive(_preFirstTapActive);
            openRadial();
            return DownOutcome.DoubleTapRadial;
        }
        _lastShortTapUpMs = -1;
        _activeDownMs = nowMs;
        _gesturePreTapActive = currentActive;
        _momentaryHoldActive = false;
        _doubleTapRadialActive = false;
        return DownOutcome.PendingTapOrHold;
    }

    public bool OnHoldThresholdElapsed(Action<bool> setActive)
    {
        if (_doubleTapRadialActive || _activeDownMs < 0 || _momentaryHoldActive) return false;
        _momentaryHoldActive = true;
        _lastShortTapUpMs = -1;
        setActive(true);
        return true;
    }

    public void OnPointerUp(long nowMs, Action<bool> setActive, Action onRadialDragEnd)
    {
        if (_doubleTapRadialActive)
        {
            _doubleTapRadialActive = false;
            _activeDownMs = -1;
            onRadialDragEnd();
            return;
        }
        long downMs = _activeDownMs;
        _activeDownMs = -1;
        if (_momentaryHoldActive || (downMs >= 0 && (nowMs - downMs) >= HoldThresholdMs))
        {
            _momentaryHoldActive = false;
            _lastShortTapUpMs = -1;
            setActive(false);
            return;
        }
        _preFirstTapActive = _gesturePreTapActive;
        _lastShortTapUpMs = nowMs;
        setActive(!_gesturePreTapActive);
    }

    public void OnPointerCancel(Action<bool> setActive, Action onRadialDragEnd)
    {
        _activeDownMs = -1;
        if (_doubleTapRadialActive)
        {
            _doubleTapRadialActive = false;
            onRadialDragEnd();
        }
        else if (_momentaryHoldActive)
        {
            _momentaryHoldActive = false;
            setActive(false);
        }
    }

    public static void Attach(
        Control target,
        Visual rootVisual,
        Func<bool> isActiveProvider,
        Action<bool> setActive,
        Action<Point> openRadial,
        Action<Point> updateRadialPointer,
        Action finishRadialDrag)
    {
        var controller = new SpeedHotkeyGestureHandler();
        bool pointerDown = false;
        var holdTimer = new DispatcherTimer { Interval = TimeSpan.FromMilliseconds(HoldThresholdMs) };
        holdTimer.Tick += (_, _) =>
        {
            holdTimer.Stop();
            if (pointerDown)
            {
                controller.OnHoldThresholdElapsed(setActive);
            }
        };

        target.AddHandler(InputElement.PointerPressedEvent, (_, e) =>
        {
            if (!target.IsEnabled) return;
            var pt = e.GetCurrentPoint(target);
            if (!pt.Properties.IsLeftButtonPressed) return;
            e.Handled = true;
            pointerDown = true;
            holdTimer.Stop();

            long nowMs = Environment.TickCount64;
            Point center = target.TranslatePoint(
                new Point(target.Bounds.Width * 0.5, target.Bounds.Height * 0.5),
                rootVisual) ?? new Point(120, 60);

            var outcome = controller.OnPointerDown(
                nowMs,
                isActiveProvider(),
                setActive,
                () => openRadial(center));

            if (outcome == DownOutcome.PendingTapOrHold)
            {
                holdTimer.Start();
            }
            e.Pointer.Capture(target);
        }, RoutingStrategies.Tunnel);

        target.AddHandler(InputElement.PointerMovedEvent, (_, e) =>
        {
            if (!pointerDown || !controller.IsDoubleTapRadialActive) return;
            Point rootPt = e.GetPosition(rootVisual);
            updateRadialPointer(rootPt);
        }, RoutingStrategies.Tunnel);

        target.AddHandler(InputElement.PointerReleasedEvent, (_, e) =>
        {
            if (!pointerDown) return;
            e.Handled = true;
            pointerDown = false;
            holdTimer.Stop();
            if (e.Pointer.Captured == target) e.Pointer.Capture(null);
            controller.OnPointerUp(Environment.TickCount64, setActive, finishRadialDrag);
        }, RoutingStrategies.Tunnel);

        target.PointerCaptureLost += (_, _) =>
        {
            if (!pointerDown) return;
            pointerDown = false;
            holdTimer.Stop();
            controller.OnPointerCancel(setActive, finishRadialDrag);
        };
    }
}
