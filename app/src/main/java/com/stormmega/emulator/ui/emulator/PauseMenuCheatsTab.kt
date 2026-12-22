package com.stormmega.emulator.ui.emulator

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.OutlinedTextField
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.Text
import androidx.compose.material.TextFieldDefaults
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Memory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.focus.FocusRequester
import com.stormmega.emulator.R
import com.stormmega.emulator.ui.common.StormRequestInitialFocus
import com.stormmega.emulator.ui.common.stormGamepadTextField
import com.stormmega.emulator.model.CheatItem
import com.stormmega.emulator.ui.common.StormDsDialogScaffold
import com.stormmega.emulator.ui.common.StormDsSwitch
import com.stormmega.emulator.ui.common.stormTvFocusRing
import com.stormmega.emulator.ui.theme.SpaceGrotesk
import com.stormmega.emulator.ui.theme.WatermelonMono
import com.stormmega.emulator.ui.theme.watermelon
import java.util.UUID

@Composable
internal fun PauseCheatsDialog(
    cheats: List<CheatItem>,
    onUpdateCheats: (List<CheatItem>) -> Unit,
    onOpenRamFinder: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val onAccent = if (colors.green.luminance() > 0.45f) Color(0xFF0B0F14) else Color.White
    var nameInput by remember { mutableStateOf("") }
    var codeInput by remember { mutableStateOf(TextFieldValue("")) }

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.pause_cheats),
        subtitle = stringResource(R.string.rom_cheats_count_fmt, cheats.count { it.enabled }, cheats.size),
        icon = Icons.Filled.BugReport,
        maxWidth = 680.dp,
        maxHeightFraction = 0.86f,
        headerAction = {
            val ramSrc = remember { MutableInteractionSource() }
            val shape = RoundedCornerShape(10.dp)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(shape)
                    .background(colors.surface2)
                    .border(1.dp, colors.line, shape)
                    .stormTvFocusRing(ramSrc, shape = shape)
                    .clickable(interactionSource = ramSrc, indication = null, onClick = onOpenRamFinder)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
            ) {
                Icon(Icons.Filled.Memory, contentDescription = null, tint = colors.green, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "RAM",
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        },
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            // Multi-line Cheat input + "Add to code" + "Add"
            val nameFocus = remember { FocusRequester() }
            val codeFocus = remember { FocusRequester() }
            StormRequestInitialFocus(nameFocus)
            val tfColors = TextFieldDefaults.outlinedTextFieldColors(
                textColor = colors.text,
                focusedBorderColor = colors.green,
                unfocusedBorderColor = colors.line,
                cursorColor = colors.green,
            )
            OutlinedTextField(
                value = nameInput,
                onValueChange = { nameInput = it },
                placeholder = { Text(stringResource(R.string.cheat_name_hint), color = colors.text2, fontSize = 12.sp) },
                singleLine = true,
                colors = tfColors,
                modifier = Modifier.fillMaxWidth().stormGamepadTextField(nameFocus, singleLine = true),
            )
            OutlinedTextField(
                value = codeInput,
                onValueChange = { fv -> codeInput = fv.copy(text = fv.text.uppercase()) },
                placeholder = { Text(stringResource(R.string.cheat_code_hint), color = colors.text2, fontSize = 12.sp) },
                singleLine = false,
                minLines = 2,
                maxLines = 8,
                textStyle = TextStyle(fontFamily = WatermelonMono, color = colors.text, fontSize = 13.sp),
                colors = tfColors,
                modifier = Modifier.fillMaxWidth().stormGamepadTextField(codeFocus, singleLine = false),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                val addLineSrc = remember { MutableInteractionSource() }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surface2)
                        .border(1.dp, colors.green.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                        .stormTvFocusRing(addLineSrc, shape = RoundedCornerShape(10.dp))
                        .clickable(interactionSource = addLineSrc, indication = null) {
                            val base = codeInput.text.trimEnd('\r', '\n')
                            val nextText = if (base.isEmpty()) "" else "$base\n"
                            codeInput = TextFieldValue(text = nextText, selection = TextRange(nextText.length))
                            runCatching { codeFocus.requestFocus() }
                        },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.PlaylistAdd, contentDescription = null, tint = colors.green, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.cheat_add_to_code), color = colors.green, fontFamily = SpaceGrotesk, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                val addSrc = remember { MutableInteractionSource() }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.green)
                        .stormTvFocusRing(addSrc, shape = RoundedCornerShape(10.dp))
                        .clickable(interactionSource = addSrc, indication = null) {
                            val cleanCode = codeInput.text.trim()
                            if (cleanCode.isNotBlank()) {
                                val nextName = nameInput.trim().ifBlank { "Cheat ${cheats.size + 1}" }
                                onUpdateCheats(cheats + CheatItem(UUID.randomUUID().toString(), nextName, cleanCode, true))
                                nameInput = ""
                                codeInput = TextFieldValue("")
                            }
                        },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Add, contentDescription = null, tint = onAccent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_add), color = onAccent, fontFamily = SpaceGrotesk, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (cheats.isEmpty()) {
                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.rom_cheats_empty_desc),
                    color = colors.text2,
                    fontFamily = SpaceGrotesk,
                    fontSize = 13.sp,
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    items(cheats, key = { it.id }) { item ->
                        val shape = RoundedCornerShape(12.dp)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shape)
                                .background(colors.surface2)
                                .border(1.dp, if (item.enabled) colors.green.copy(alpha = 0.55f) else colors.line, shape)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    color = colors.text,
                                    fontFamily = SpaceGrotesk,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = item.code,
                                    color = colors.green,
                                    fontFamily = WatermelonMono,
                                    fontSize = 11.5.sp,
                                )
                            }
                            StormDsSwitch(
                                checked = item.enabled,
                                onCheckedChange = { en ->
                                    onUpdateCheats(cheats.map { if (it.id == item.id) it.copy(enabled = en) else it })
                                },
                            )
                            Spacer(Modifier.width(6.dp))
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                        onUpdateCheats(cheats.filterNot { it.id == item.id })
                                    },
                            ) {
                                Icon(Icons.Filled.Delete, contentDescription = null, tint = colors.red, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
