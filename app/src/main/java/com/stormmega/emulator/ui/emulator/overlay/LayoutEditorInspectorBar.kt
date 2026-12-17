package com.stormmega.emulator.ui.emulator.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Slider
import androidx.compose.material.SliderDefaults
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormmega.emulator.R
import com.stormmega.emulator.model.CustomControlPos
import com.stormmega.emulator.ui.theme.SpaceGrotesk
import com.stormmega.emulator.ui.theme.WatermelonMono
import com.stormmega.emulator.ui.theme.watermelon
import kotlin.math.roundToInt

const val NUDGE_STEP_FRACTION = 0.005f

@Composable
internal fun LayoutEditorHudPill(
    label: String,
    pos: CustomControlPos,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val xPct = (pos.xFraction * 100f).roundToInt()
    val yPct = (pos.yFraction * 100f).roundToInt()
    val sPct = (pos.scale * 100f).roundToInt()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Color(0xE60B101C))
            .border(1.dp, colors.green.copy(alpha = 0.65f), RoundedCornerShape(999.dp))
            .padding(horizontal = 12.dp, vertical = 5.dp),
    ) {
        Text(
            text = label,
            color = colors.green,
            fontFamily = SpaceGrotesk,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.ExtraBold,
        )
        Text(
            text = "X:$xPct%  Y:$yPct%  $sPct%",
            color = Color.White,
            fontFamily = WatermelonMono,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

/**
 * Floating Pro Inspector Bar for fine-tuning the selected control:
 * 0.5% D-Pad nudges, Scale slider (60%-160%), Opacity slider (20%-100%), Reset, Hide, Done.
 */
@Composable
internal fun LayoutEditorInspectorBar(
    elementLabel: String,
    pos: CustomControlPos,
    opacityPercent: Int,
    onNudge: (dx: Float, dy: Float) -> Unit,
    onScaleChange: (Float) -> Unit,
    onOpacityChange: (Int) -> Unit,
    onResetElement: () -> Unit,
    onHideElement: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xF00B101C))
            .border(1.dp, colors.green.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        // Row 1: Element badge + 4-way micro nudge + Reset / Hide / Done
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = elementLabel,
                color = colors.green,
                fontFamily = SpaceGrotesk,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.weight(1f),
            )
            InspectorMiniBtn(Icons.Filled.KeyboardArrowLeft, "Left") { onNudge(-NUDGE_STEP_FRACTION, 0f) }
            InspectorMiniBtn(Icons.Filled.KeyboardArrowUp, "Up") { onNudge(0f, -NUDGE_STEP_FRACTION) }
            InspectorMiniBtn(Icons.Filled.KeyboardArrowDown, "Down") { onNudge(0f, NUDGE_STEP_FRACTION) }
            InspectorMiniBtn(Icons.Filled.KeyboardArrowRight, "Right") { onNudge(NUDGE_STEP_FRACTION, 0f) }
            Spacer(Modifier.width(4.dp))
            InspectorMiniBtn(Icons.Filled.Refresh, "Reset", onClick = onResetElement)
            InspectorMiniBtn(Icons.Filled.VisibilityOff, "Hide", tint = Color(0xFFF87171), onClick = onHideElement)
            InspectorMiniBtn(Icons.Filled.Check, "Done", tint = colors.green, onClick = onDone)
        }

        Spacer(Modifier.height(4.dp))

        // Row 2: Scale & Opacity side-by-side compact sliders
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${stringResource(R.string.overlay_scale)}: ${(pos.scale * 100f).roundToInt()}%",
                    color = Color(0xFFCBD5E1),
                    fontFamily = WatermelonMono,
                    fontSize = 10.5.sp,
                )
                Slider(
                    value = pos.scale.coerceIn(0.60f, 1.60f),
                    onValueChange = onScaleChange,
                    valueRange = 0.60f..1.60f,
                    colors = SliderDefaults.colors(
                        thumbColor = colors.green,
                        activeTrackColor = colors.green,
                        inactiveTrackColor = Color(0x4494A3B8),
                    ),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${stringResource(R.string.overlay_opacity)}: $opacityPercent%",
                    color = Color(0xFFCBD5E1),
                    fontFamily = WatermelonMono,
                    fontSize = 10.5.sp,
                )
                Slider(
                    value = opacityPercent.toFloat().coerceIn(20f, 100f),
                    onValueChange = { onOpacityChange(it.roundToInt().coerceIn(20, 100)) },
                    valueRange = 20f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = colors.green,
                        activeTrackColor = colors.green,
                        inactiveTrackColor = Color(0x4494A3B8),
                    ),
                )
            }
        }
    }
}

@Composable
private fun InspectorMiniBtn(
    icon: ImageVector,
    contentDesc: String,
    tint: Color = Color.White,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(30.dp)
            .clip(shape)
            .background(Color(0xFF182032))
            .border(1.dp, Color(0x4494A3B8), shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
    ) {
        Icon(icon, contentDescription = contentDesc, tint = tint, modifier = Modifier.size(17.dp))
    }
}
