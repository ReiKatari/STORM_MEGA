package com.stormmega.emulator.ui.emulator.overlay

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.ControlCamera
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Upload
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.stormmega.emulator.ui.common.stormTvFocusRing

enum class DockHotkeyId {
    MENU,
    REWIND,
    FAST_FORWARD,
    QUICK_SAVE,
    QUICK_LOAD,
    SCREENSHOT,
    CONTROL_MODE,
    LEFT_HANDED,
    KEYBOARD,
    TRANSLATE,
}

internal data class DockHotkeySpec(
    val id: DockHotkeyId,
    val icon: ImageVector,
    val contentDesc: String,
    val accent: Color,
    val active: Boolean = false,
    val pulseGlow: Boolean = false,
    val isRewindHold: Boolean = false,
    val isFastForwardTrigger: Boolean = false,
    val onClick: () -> Unit = {},
)

/**
 * Gold-standard hotkey button with smooth dynamic toggle highlight (220ms animateColorAsState /
 * animateFloatAsState), pulsing glow halo on active Fast-Forward, zero residual highlight when OFF,
 * and long-press (>= 320ms) radial wheel support.
 */
@Composable
internal fun StormDrawerIconButton(
    icon: ImageVector,
    contentDescription: String,
    sizeDp: Dp,
    shape: Shape,
    accentColor: Color,
    borderGlow: Color = accentColor,
    active: Boolean,
    pulseGlow: Boolean = false,
    alpha: Float = 0.92f,
    isRewindHold: Boolean = false,
    isFastForwardTrigger: Boolean = false,
    onClick: () -> Unit,
    onRewindHoldChanged: ((Boolean) -> Unit)? = null,
    onRewindRadialStart: ((Offset) -> Unit)? = null,
    onRewindRadialMove: ((Offset) -> Unit)? = null,
    onRewindRadialEnd: (() -> Unit)? = null,
    onFastForwardPressChanged: ((Boolean) -> Unit)? = null,
    onLongPressRadialStart: ((Offset) -> Unit)? = null,
    onLongPressRadialMove: ((Offset) -> Unit)? = null,
    onLongPressRadialEnd: (() -> Unit)? = null,
) {
    val curOnClick by rememberUpdatedState(onClick)
    val haptic = LocalHapticFeedback.current
    val curActive by rememberUpdatedState(active)
    val curRewindHold by rememberUpdatedState(onRewindHoldChanged)
    val curRwRadialStart by rememberUpdatedState(onRewindRadialStart)
    val curRwRadialMove by rememberUpdatedState(onRewindRadialMove)
    val curRwRadialEnd by rememberUpdatedState(onRewindRadialEnd)
    val curFfPress by rememberUpdatedState(onFastForwardPressChanged)
    val curRadialStart by rememberUpdatedState(onLongPressRadialStart)
    val curRadialMove by rememberUpdatedState(onLongPressRadialMove)
    val curRadialEnd by rememberUpdatedState(onLongPressRadialEnd)

    var boundsInRoot by remember { mutableStateOf(Rect.Zero) }
    var pressedLocally by remember { mutableStateOf(false) }
    val clickInteraction = remember { MutableInteractionSource() }
    val isPressedByClick by clickInteraction.collectIsPressedAsState()
    val isPressed = pressedLocally || isPressedByClick
    val highlighted = active || isPressed
    val activeAccent = if (isRewindHold) Color(0xFF00E5FF) else lerp(borderGlow, accentColor, 0.35f)
    val idleBg = Color(0xCC111827)

    val animDuration = 220
    val bgColor by animateColorAsState(
        targetValue = if (highlighted) lerp(idleBg, activeAccent, 0.30f) else idleBg,
        animationSpec = tween(animDuration),
        label = "hk_bg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (highlighted) activeAccent else borderGlow.copy(alpha = 0.44f),
        animationSpec = tween(animDuration),
        label = "hk_border",
    )
    val iconTint by animateColorAsState(
        targetValue = if (highlighted) lerp(activeAccent, Color.White, 0.25f) else accentColor,
        animationSpec = tween(animDuration),
        label = "hk_tint",
    )
    val glowAlpha by animateFloatAsState(
        targetValue = if (highlighted) 1f else 0f,
        animationSpec = tween(animDuration),
        label = "hk_glow_alpha",
    )
    val scaleAnim by animateFloatAsState(
        targetValue = when {
            isPressed -> 1.08f
            active -> 1.05f
            else -> 1.0f
        },
        animationSpec = tween(animDuration),
        label = "hk_scale",
    )

    val pulseFactor = if (pulseGlow && active) {
        val infinite = rememberInfiniteTransition(label = "ff_pulse")
        val p by infinite.animateFloat(
            initialValue = 0.55f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(1100, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "ff_pulse_val",
        )
        p
    } else {
        1.0f
    }

    val gestureMod = when {
        isFastForwardTrigger -> Modifier
            .focusable(interactionSource = clickInteraction)
            .speedHotkeyPointerGestures(
            enabled = true,
            isActiveProvider = { curActive },
            anchorCenterProvider = { boundsInRoot.center },
            boundsTopLeftProvider = { boundsInRoot.topLeft },
            onPressedChanged = {
                if (it && !pressedLocally && com.stormmega.emulator.data.MegaPrefs.coreConfigState.value.rumbleEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                pressedLocally = it
            },
            onSetActive = { next ->
                val handler = curFfPress
                if (handler != null) {
                    handler(next)
                } else if (next != curActive) {
                    curOnClick()
                }
            },
            onOpenRadial = { anchor -> curRadialStart?.invoke(anchor) },
            onRadialMove = { pt -> curRadialMove?.invoke(pt) },
            onRadialEnd = { curRadialEnd?.invoke() },
        )

        isRewindHold -> Modifier
            .focusable(interactionSource = clickInteraction)
            .speedHotkeyPointerGestures(
            enabled = true,
            isActiveProvider = { curActive },
            anchorCenterProvider = { boundsInRoot.center },
            boundsTopLeftProvider = { boundsInRoot.topLeft },
            onPressedChanged = {
                if (it && !pressedLocally && com.stormmega.emulator.data.MegaPrefs.coreConfigState.value.rumbleEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                pressedLocally = it
            },
            onSetActive = { next -> curRewindHold?.invoke(next) },
            onOpenRadial = { anchor -> curRwRadialStart?.invoke(anchor) },
            onRadialMove = { pt -> curRwRadialMove?.invoke(pt) },
            onRadialEnd = { curRwRadialEnd?.invoke() },
        )

        else -> Modifier.clickable(
            interactionSource = clickInteraction,
            indication = null,
            onClick = {
                if (com.stormmega.emulator.data.MegaPrefs.coreConfigState.value.rumbleEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                curOnClick()
            },
        )
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(sizeDp)
            .onGloballyPositioned { coords -> boundsInRoot = coords.boundsInRoot() }
            .drawBehind {
                if (glowAlpha > 0.01f) {
                    val haloR = size.minDimension * 0.72f
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(
                                activeAccent.copy(alpha = 0.44f * glowAlpha * pulseFactor),
                                Color.Transparent,
                            ),
                            center = center,
                            radius = haloR,
                        ),
                        radius = haloR,
                        center = center,
                    )
                }
            }
            .graphicsLayer {
                scaleX = scaleAnim
                scaleY = scaleAnim
                this.alpha = alpha.coerceIn(0.25f, 1f)
            }
            .clip(shape)
            .background(bgColor)
            .border(width = if (active) 1.6.dp else 1.0.dp, color = borderColor, shape = shape)
            .hoverable(clickInteraction)
            .stormTvFocusRing(clickInteraction, shape = shape)
            .then(gestureMod),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size((sizeDp * 0.53f).coerceIn(13.dp, 26.dp)),
        )
    }
}

internal fun resolveLeftControlModeIcon(mode: Int): ImageVector = when (mode) {
    1 -> Icons.Filled.SportsEsports
    2 -> Icons.Filled.ControlCamera
    else -> Icons.Filled.Gamepad
}

internal fun resolveDockDefaultIcon(id: DockHotkeyId, leftMode: Int): ImageVector = when (id) {
    DockHotkeyId.MENU -> Icons.Filled.Menu
    DockHotkeyId.REWIND -> Icons.Filled.History
    DockHotkeyId.FAST_FORWARD -> Icons.Filled.FastForward
    DockHotkeyId.QUICK_SAVE -> Icons.Filled.Save
    DockHotkeyId.QUICK_LOAD -> Icons.Filled.Upload
    DockHotkeyId.SCREENSHOT -> Icons.Filled.CameraAlt
    DockHotkeyId.CONTROL_MODE -> resolveLeftControlModeIcon(leftMode)
    DockHotkeyId.LEFT_HANDED -> Icons.Filled.SwapHoriz
    DockHotkeyId.KEYBOARD -> Icons.Filled.Keyboard
    DockHotkeyId.TRANSLATE -> Icons.Filled.Translate
}
