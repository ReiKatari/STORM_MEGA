package com.stormmega.emulator.ui.emulator

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormmega.emulator.data.MegaPrefs
import com.stormmega.emulator.ui.common.stormHorizontalSafePadding
import com.stormmega.emulator.ui.common.stormTopSystemBarPadding
import com.stormmega.emulator.ui.common.stormBottomSystemBarPadding
import com.stormmega.emulator.ui.ra.RaChallengeOverlayStrip
import com.stormmega.emulator.ui.ra.RaLeaderboardTrackerPill
import com.stormmega.emulator.ui.ra.RaMeasuredPill
import com.stormmega.emulator.ui.ra.RaStartupSessionBanner
import com.stormmega.emulator.ui.ra.RaUnlockToastCard
import com.stormmega.emulator.ui.theme.SpaceGrotesk
import com.stormmega.emulator.ui.theme.WatermelonMono
import ru.stormgames.mega.NativeCore
import java.util.Locale

/**
 * Floating HUD banners, optional corner FPS counter (OFF by default!), RetroAchievements
 * session/unlock/challenge overlays, and toast pill. Completely independent of DockBar.
 */
@Composable
private fun EmulatorFpsPillLeaf(
    currentFpsProvider: () -> Float,
    frameTimeMsProvider: () -> Float,
    modifier: Modifier = Modifier,
) {
    val currentFps = currentFpsProvider()
    val frameTimeMs = frameTimeMsProvider()
    val fpsCol = when {
        currentFps >= 48f -> Color(0xFF4ADE80)
        currentFps >= 30f -> Color(0xFFFACC15)
        else -> Color(0xFFF87171)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xC8080C16))
            .border(0.8.dp, fpsCol.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(fpsCol),
        )
        Text(
            text = String.format(Locale.US, "%.1f FPS  %.1fms", currentFps, frameTimeMs),
            color = Color.White,
            fontFamily = WatermelonMono,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
fun BoxScope.EmulatorFpsAndBanners(
    showFpsCounter: Boolean,
    fpsPosition: Int,
    currentFpsProvider: () -> Float,
    frameTimeMsProvider: () -> Float,
    netplayStatus: NativeCore.NetplayStatusInfo,
    toastMessage: String?,
    raBridge: EmulatorRaBridge,
) {
    // 1. Optional corner FPS badge isolated in leaf composable (default is false)
    if (showFpsCounter) {
        val align = when (fpsPosition) {
            1 -> Alignment.TopEnd
            2 -> Alignment.BottomStart
            3 -> Alignment.BottomEnd
            else -> Alignment.TopStart
        }
        EmulatorFpsPillLeaf(
            currentFpsProvider = currentFpsProvider,
            frameTimeMsProvider = frameTimeMsProvider,
            modifier = Modifier
                .align(align)
                .padding(10.dp),
        )
    }

    // 2. Active Netplay compact status pill (only when netplay session is running)
    if (netplayStatus.active) {
        val dotColor = if (netplayStatus.connected) Color(0xFF22C55E) else Color(0xFFFACC15)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 10.dp, end = 10.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color(0xD80A101E))
                .border(1.dp, dotColor.copy(alpha = 0.65f), RoundedCornerShape(999.dp))
                .padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(dotColor))
            val pingTxt = if (netplayStatus.pingMs > 0) " · ${netplayStatus.pingMs}ms" else ""
            Text(
                text = "P${netplayStatus.playerSlot + 1} (${netplayStatus.playerCount}P)$pingTxt",
                color = Color.White,
                fontFamily = WatermelonMono,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }

    // 3. RetroAchievements Banners, Unlock Toasts, Challenges & Leaderboards
    val notifPos = if (MegaPrefs.raPrefsRevState.intValue >= 0) MegaPrefs.getRaNotifPosition() else "top"
    val notifAlign = if (notifPos == "bottom") Alignment.BottomCenter else Alignment.TopCenter
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .align(notifAlign)
            .padding(horizontal = 14.dp, vertical = 14.dp),
    ) {
        val startup = raBridge.startupBannerState.value
        AnimatedVisibility(visible = startup != null, enter = fadeIn(), exit = fadeOut()) {
            if (startup != null) {
                RaStartupSessionBanner(session = startup.first, hardcore = startup.second)
            }
        }
        val unlock = raBridge.unlockToastState.value
        AnimatedVisibility(visible = unlock != null, enter = fadeIn(), exit = fadeOut()) {
            if (unlock != null) {
                RaUnlockToastCard(toast = unlock)
            }
        }
        val measured = raBridge.measuredPillState.value
        AnimatedVisibility(visible = !measured.isNullOrBlank(), enter = fadeIn(), exit = fadeOut()) {
            if (!measured.isNullOrBlank()) {
                RaMeasuredPill(text = measured)
            }
        }
        val activeLb = raBridge.activeLeaderboardState.value
        if (activeLb != null) {
            RaLeaderboardTrackerPill(lb = activeLb)
        }
    }

    val primed = raBridge.primedIdsState.value
    val session = raBridge.sessionState.value
    if (primed.isNotEmpty() && session != null) {
        val primedList = session.achievements.filter { it.id in primed }
        if (primedList.isNotEmpty()) {
            RaChallengeOverlayStrip(
                primed = primedList,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp),
            )
        }
    }

    // 4. Clean centered transient toast pill (Save/Load/FF/Screenshot feedback)
    AnimatedVisibility(
        visible = !toastMessage.isNullOrBlank(),
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .stormBottomSystemBarPadding()
            .stormHorizontalSafePadding()
            .padding(bottom = 22.dp, start = 16.dp, end = 16.dp),
    ) {
        if (!toastMessage.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color(0xEB1D5FD6), Color(0xEB2563EB))))
                    .border(1.5.dp, Color(0xCC60A5FA), RoundedCornerShape(14.dp))
                    .padding(horizontal = 18.dp, vertical = 9.dp),
            ) {
                Text(
                    text = toastMessage,
                    color = Color.White,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
