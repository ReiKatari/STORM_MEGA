// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia.Controls;
using StormMega.Core.Localization;

namespace StormMega.UI.Common;

public static class StormTooltipHelper
{
    public const int DefaultShowDelayMs = 350;

    public static T Apply<T>(
        T control,
        string? text,
        PlacementMode placement = PlacementMode.Top,
        int showDelayMs = DefaultShowDelayMs)
        where T : Control
    {
        if (string.IsNullOrWhiteSpace(text))
        {
            ToolTip.SetTip(control, null);
            return control;
        }

        ToolTip.SetTip(control, text.Trim());
        ToolTip.SetShowDelay(control, showDelayMs);
        ToolTip.SetPlacement(control, placement);
        return control;
    }

    public static void SetTip(
        Control control,
        string? text,
        PlacementMode placement = PlacementMode.Top,
        int showDelayMs = DefaultShowDelayMs)
        => Apply(control, text, placement, showDelayMs);

    public static T ApplyLoc<T>(
        T control,
        string locKey,
        PlacementMode placement = PlacementMode.Top,
        int showDelayMs = DefaultShowDelayMs)
        where T : Control
        => Apply(control, MegaLoc.T(locKey), placement, showDelayMs);
}
