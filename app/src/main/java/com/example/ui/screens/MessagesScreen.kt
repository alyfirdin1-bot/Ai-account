package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.MarkChatUnread
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AssistantSettings
import com.example.data.AutoReplyStatus
import com.example.data.CapturedMessage
import com.example.ui.theme.MidnightCard
import com.example.ui.theme.MidnightOutline
import com.example.ui.theme.MidnightSurfaceVariant
import com.example.ui.theme.MidnightVoid
import com.example.ui.theme.PriyaAmber
import com.example.ui.theme.PriyaEmerald
import com.example.ui.theme.PriyaRose
import com.example.ui.theme.PriyaSky
import com.example.ui.theme.PriyaTeal
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun MessagesScreen(
    settings: AssistantSettings,
    notificationAccessEnabled: Boolean,
    capturedMessages: List<CapturedMessage>,
    onOpenNotificationSettings: () -> Unit,
    onToggleWhatsAppAutoReply: (Boolean) -> Unit,
    onToggleMessengerAutoReply: (Boolean) -> Unit,
    onToggleAutoSpeakMessages: (Boolean) -> Unit,
    onTestSpeechReadout: () -> Unit,
    onSaveAutoReplyInstruction: (String) -> Unit,
    onSendAiReply: (CapturedMessage) -> Unit,
    onSendManualReply: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var instructionDraft by remember(settings.autoReplyInstruction) {
        mutableStateOf(settings.autoReplyInstruction)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
                Text(
                    text = "অটো মেসেজ রিপ্লাই",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "WhatsApp ও Messenger-এ আসা মেসেজ পড়া এবং Gemini AI দিয়ে সরাসরি রিপ্লাই পাঠানো।",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }

        if (!notificationAccessEnabled) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = PriyaAmber.copy(alpha = 0.14f),
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxWidth()
                        .border(1.dp, PriyaAmber.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Warning,
                                contentDescription = null,
                                tint = PriyaAmber
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Notification Access চালু নেই",
                                style = MaterialTheme.typography.titleMedium,
                                color = PriyaAmber
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "নতুন মেসেজ পড়া ও RemoteInput দিয়ে উত্তর পাঠাতে 'Priya AI Auto-Reply' পারমিশন অন করুন।",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = onOpenNotificationSettings,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PriyaAmber,
                                contentColor = MidnightVoid
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("enable_notification_access_button")
                        ) {
                            Text("Notification Access অন করুন")
                        }
                    }
                }
            }
        }

        // Auto-reply controls card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MidnightCard,
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .border(1.dp, MidnightOutline, RoundedCornerShape(22.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "WhatsApp অটো-রিপ্লাই",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "নতুন মেসেজ এলে AI স্বয়ংক্রিয়ভাবে উত্তর দেবে",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = settings.autoReplyWhatsApp,
                            onCheckedChange = onToggleWhatsAppAutoReply,
                            colors = SwitchDefaults.colors(checkedTrackColor = PriyaTeal),
                            modifier = Modifier.testTag("whatsapp_autoreply_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Messenger অটো-রিপ্লাই",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "ফেসবুক মেসেঞ্জারে AI স্মার্ট রিপ্লাই",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = settings.autoReplyMessenger,
                            onCheckedChange = onToggleMessengerAutoReply,
                            colors = SwitchDefaults.colors(checkedTrackColor = PriyaTeal),
                            modifier = Modifier.testTag("messenger_autoreply_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "মেসেজ এলে মুখে পড়ে শোনান (Voice)",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "মেসেজ ও পাঠানো উত্তর প্রিয়া অটোমেটিক মুখে বলবে",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = settings.autoSpeakIncomingMessages,
                            onCheckedChange = onToggleAutoSpeakMessages,
                            colors = SwitchDefaults.colors(checkedTrackColor = PriyaEmerald),
                            modifier = Modifier.testTag("auto_speak_messages_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedTextField(
                        value = instructionDraft,
                        onValueChange = { instructionDraft = it },
                        label = { Text("AI রিপ্লাই স্টাইল নির্দেশনা") },
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PriyaTeal,
                            unfocusedBorderColor = MidnightOutline,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("autoreply_style_input")
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        OutlinedButton(
                            onClick = onTestSpeechReadout,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("test_message_speech_button")
                        ) {
                            Text("কণ্ঠ টেস্ট করুন", color = PriyaSky)
                        }
                        OutlinedButton(
                            onClick = { onSaveAutoReplyInstruction(instructionDraft) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("save_autoreply_style_button")
                        ) {
                            Text("নির্দেশনা সেভ করুন", color = PriyaTeal)
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.NotificationsActive,
                    contentDescription = null,
                    tint = PriyaTeal,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "সাম্প্রতিক ইনকামিং মেসেজ (${capturedMessages.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
            }
        }

        if (capturedMessages.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MidnightCard,
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxWidth()
                        .border(1.dp, MidnightOutline, RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MarkChatUnread,
                            contentDescription = null,
                            tint = TextSecondary,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "এখনও কোনো WhatsApp বা Messenger মেসেজ পাওয়া যায়নি",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Notification Access অন থাকলে নতুন মেসেজ এখানে লাইভ দেখা যাবে এবং ভয়েসে 'করিমকে মেসেজ দাও...' বলে উত্তর দিতে পারবেন।",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            }
        } else {
            items(capturedMessages, key = { it.id }) { msg ->
                CapturedMessageCard(
                    message = msg,
                    onSendAiReply = { onSendAiReply(msg) },
                    onSendManualReply = { text -> onSendManualReply(msg.id, text) }
                )
            }
        }
    }
}

@Composable
private fun CapturedMessageCard(
    message: CapturedMessage,
    onSendAiReply: () -> Unit,
    onSendManualReply: (String) -> Unit
) {
    var quickReplyText by remember { mutableStateOf("") }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MidnightCard,
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxWidth()
            .border(1.dp, MidnightOutline, RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = message.sender,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MidnightSurfaceVariant
                ) {
                    Text(
                        text = message.appLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = PriyaSky,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyLarge,
                color = TextPrimary
            )

            Spacer(modifier = Modifier.height(10.dp))

            val statusLabel = when (message.status) {
                AutoReplyStatus.RECEIVED -> "অপেক্ষমাণ"
                AutoReplyStatus.AI_DRAFTING -> "AI উত্তর লিখছে..."
                AutoReplyStatus.AUTO_REPLIED -> "AI অটো-রিপ্লাই পাঠানো হয়েছে"
                AutoReplyStatus.MANUAL_REPLIED -> "উত্তর পাঠানো হয়েছে"
                AutoReplyStatus.FAILED -> "পাঠানো যায়নি"
            }

            val statusColor = when (message.status) {
                AutoReplyStatus.AUTO_REPLIED, AutoReplyStatus.MANUAL_REPLIED -> PriyaEmerald
                AutoReplyStatus.AI_DRAFTING -> PriyaAmber
                AutoReplyStatus.FAILED -> PriyaRose
                AutoReplyStatus.RECEIVED -> TextSecondary
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = statusColor
                )
            }

            if (!message.replyText.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "পাঠানো উত্তর: ${message.replyText}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = PriyaTeal
                )
            }

            if (message.hasReplyAction) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = quickReplyText,
                        onValueChange = { quickReplyText = it },
                        placeholder = { Text("রিপ্লাই লিখুন...", color = TextSecondary) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            onSendManualReply(quickReplyText)
                            quickReplyText = ""
                        },
                        enabled = quickReplyText.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PriyaTeal,
                            contentColor = MidnightVoid
                        ),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Reply,
                            contentDescription = "পাঠান"
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onSendAiReply,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = PriyaAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Gemini AI দিয়ে স্মার্ট রিপ্লাই পাঠান", color = TextPrimary)
                }
            }
        }
    }
}
