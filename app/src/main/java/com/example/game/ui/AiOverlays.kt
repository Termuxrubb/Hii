package com.example.game.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.ai.AiUiState
import com.example.game.model.ActiveMission
import com.example.ui.theme.AsphaltStroke
import com.example.ui.theme.BrakeCrimson
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.EmeraldGo
import com.example.ui.theme.NitroCyan
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun ActiveMissionPill(
    mission: ActiveMission,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ObsidianBg.copy(alpha = 0.84f),
        border = BorderStroke(1.2.dp, SignalAmber.copy(alpha = 0.85f)),
        modifier = modifier.widthIn(max = 290.dp),
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Default.Flag, contentDescription = "Active Mission", tint = SignalAmber, modifier = Modifier.size(18.dp))
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = mission.title.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = SignalAmber,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${mission.targetShopName} • ${mission.distanceMeters}m • ${mission.remainingSec.toInt()}s • $${mission.rewardCash}",
                    fontSize = 10.sp,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(
                onClick = onCancel,
                modifier = Modifier.testTag("cancel_mission_button"),
            ) {
                Icon(Icons.Default.Close, contentDescription = "Cancel Mission", tint = TextSecondary, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
fun RadioTickerBanner(
    text: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ObsidianBg.copy(alpha = 0.82f),
        border = BorderStroke(1.dp, NitroCyan.copy(alpha = 0.65f)),
        modifier = modifier.widthIn(max = 420.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Default.Radio, contentDescription = "FM Radio", tint = NitroCyan, modifier = Modifier.size(16.dp))
            Text(
                text = text,
                fontSize = 11.sp,
                color = TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun AiDialogModal(
    state: AiUiState,
    allowNpcReply: Boolean,
    onSendNpcMessage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var inputText by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg.copy(alpha = 0.68f))
            .clickable { onDismiss() }
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = CarbonSurface,
            border = BorderStroke(1.dp, NitroCyan.copy(alpha = 0.6f)),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .clickable(enabled = false) {},
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = "Live AI", tint = NitroCyan, modifier = Modifier.size(18.dp))
                        val header = when (state) {
                            is AiUiState.Loading -> state.label
                            is AiUiState.Streaming -> state.title
                            is AiUiState.Success -> state.title
                            is AiUiState.Error -> "Signal Error"
                            AiUiState.Idle -> "Street Intel"
                        }
                        Text(
                            text = header.uppercase(),
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("ai_modal_close")) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = TextSecondary)
                    }
                }

                when (state) {
                    is AiUiState.Loading -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(vertical = 8.dp),
                        ) {
                            CircularProgressIndicator(color = NitroCyan, modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                            Text(state.label, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                    }
                    is AiUiState.Streaming -> {
                        Text(state.text, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    }
                    is AiUiState.Success -> {
                        Text(state.text, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    }
                    is AiUiState.Error -> {
                        Text(state.message, style = MaterialTheme.typography.bodyMedium, color = BrakeCrimson)
                    }
                    AiUiState.Idle -> Unit
                }

                if (allowNpcReply) {
                    Spacer(Modifier.height(2.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            placeholder = { Text("Ask a local about this street...", fontSize = 12.sp, color = TextSecondary) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = NitroCyan,
                                unfocusedBorderColor = AsphaltStroke,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("npc_chat_input"),
                        )
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = NitroCyan,
                            modifier = Modifier
                                .size(48.dp)
                                .clickable {
                                    if (inputText.isNotBlank()) {
                                        val msg = inputText
                                        inputText = ""
                                        onSendNpcMessage(msg)
                                    }
                                }
                                .testTag("npc_chat_send"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = ObsidianBg, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
