package com.stormmega.emulator.ui.romdetails

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormmega.emulator.ui.common.StormHintTrigger
import com.stormmega.emulator.ui.common.WatermelonCard
import com.stormmega.emulator.ui.common.WatermelonRowSeparator
import com.stormmega.emulator.ui.common.WatermelonSectionLabel
import com.stormmega.emulator.ui.common.WatermelonSwitch
import com.stormmega.emulator.ui.common.stormTvFocusRing
import com.stormmega.emulator.ui.theme.watermelon

@Composable
internal fun ConfigSection(
    title: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        if (title != null) {
            WatermelonSectionLabel(title)
        } else {
            Spacer(Modifier.size(12.dp))
        }
        WatermelonCard(content = content)
    }
}

@Composable
internal fun ConfigRow(
    title: String,
    value: String,
    enabled: Boolean = true,
    showDivider: Boolean = false,
    hintMessage: String? = null,
    onClick: () -> Unit,
) {
    val colors = watermelon
    if (showDivider) {
        WatermelonRowSeparator()
    }
    val rowSrc = remember(title) { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .stormTvFocusRing(rowSrc, shape = RoundedCornerShape(8.dp))
            .let { if (enabled) it.clickable(interactionSource = rowSrc, indication = LocalIndication.current, onClick = onClick) else it }
            .alpha(if (enabled) 1f else 0.45f)
            .heightIn(min = 48.dp)
            .padding(horizontal = 15.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            color = colors.text,
            fontSize = 13.5.sp,
            lineHeight = 17.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (!hintMessage.isNullOrBlank()) {
            Spacer(Modifier.width(6.dp))
            StormHintTrigger(title = title, message = hintMessage)
        }
        Spacer(Modifier.width(12.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.widthIn(max = 200.dp),
        ) {
            Text(
                text = value,
                color = colors.text2,
                fontSize = 12.5.sp,
                lineHeight = 15.sp,
                textAlign = TextAlign.End,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.text3,
                modifier = Modifier.size(17.dp).padding(start = 1.dp),
            )
        }
    }
}

@Composable
internal fun ConfigToggleRow(
    title: String,
    subtitle: String? = null,
    isOn: Boolean,
    enabled: Boolean = true,
    showDivider: Boolean = false,
    hintMessage: String? = null,
    onToggle: (Boolean) -> Unit,
) {
    val colors = watermelon
    if (showDivider) {
        WatermelonRowSeparator()
    }
    val rowSrc = remember(title) { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .stormTvFocusRing(rowSrc, shape = RoundedCornerShape(8.dp))
            .let { if (enabled) it.clickable(interactionSource = rowSrc, indication = LocalIndication.current) { onToggle(!isOn) } else it }
            .alpha(if (enabled) 1f else 0.45f)
            .heightIn(min = 48.dp)
            .padding(horizontal = 15.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Text(
                text = title,
                color = colors.text,
                fontSize = 13.5.sp,
                lineHeight = 17.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    color = colors.text3,
                    fontSize = 11.5.sp,
                    lineHeight = 14.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        if (!hintMessage.isNullOrBlank()) {
            Spacer(Modifier.width(6.dp))
            StormHintTrigger(title = title, message = hintMessage)
        }
        Spacer(Modifier.width(16.dp))
        WatermelonSwitch(
            checked = isOn,
            onCheckedChange = if (enabled) onToggle else null,
            enabled = enabled,
        )
    }
}
