package com.example.ui.screens.hub

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.OmnichannelMessage
import com.example.data.OmnichannelPlatform
import com.example.ui.theme.MidnightCard
import com.example.ui.theme.MidnightOutline
import com.example.ui.theme.MidnightVoid
import com.example.ui.theme.PriyaEmerald
import com.example.ui.theme.PriyaTeal
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun LazyListScope.smartHubOmnichannelSection(
    omnichannelMessages: List<OmnichannelMessage>,
    onAddOmnichannelMessage: (OmnichannelPlatform, String, String) -> Unit
) {
    item {
        val dateFormat = remember { SimpleDateFormat("hh:mm a, dd MMM", Locale.getDefault()) }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MidnightCard,
                modifier = Modifier.fillMaxWidth().border(1.dp, PriyaTeal.copy(alpha = 0.5f), RoundedCornerShape(22.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Share, contentDescription = null, tint = PriyaTeal)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("ওমনিচ্যানেল সিঙ্ক ও মাল্টি-প্লাটফর্ম হাব", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "WhatsApp, Messenger, Telegram, Facebook Page এবং Website চ্যাট একসঙ্গে একটি ইউনিফাইড ইনবক্সে ম্যানেজ করুন।",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    // Connected Channels Status Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OmnichannelPlatform.entries.forEach { platform ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = PriyaTeal.copy(alpha = 0.12f),
                                modifier = Modifier.weight(1f).border(1.dp, PriyaTeal.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                            ) {
                                Column(
                                    modifier = Modifier.padding(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(platform.labelBn, style = MaterialTheme.typography.labelSmall, color = PriyaTeal)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = PriyaEmerald, modifier = Modifier.width(12.dp).height(12.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("সক্রিয়", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = {
                            onAddOmnichannelMessage(
                                OmnichannelPlatform.WHATSAPP,
                                "আরাফাত ইসলাম",
                                "হ্যালো প্রিয়া, ওমনিচ্যানেল হাব থেকে কেমন আছো?"
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = PriyaTeal, contentColor = MidnightVoid),
                        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("simulate_omnichannel_btn")
                    ) {
                        Icon(Icons.Filled.Chat, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("টেস্ট মেসেজ সিমুলেট করুন")
                    }
                }
            }

            // Unified Inbox Messages List
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MidnightCard,
                modifier = Modifier.fillMaxWidth().border(1.dp, MidnightOutline, RoundedCornerShape(22.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "ইউনিফাইড ইনবক্স (${omnichannelMessages.size}টি মেসেজ)",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    if (omnichannelMessages.isEmpty()) {
                        Text(
                            text = "কোনো ওমনিচ্যানেল মেসেজ নেই। উপরে টেস্ট মেসেজ সিমুলেট করুন।",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            omnichannelMessages.take(15).forEach { msg ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MidnightVoid,
                                    modifier = Modifier.fillMaxWidth().border(1.dp, MidnightOutline, RoundedCornerShape(14.dp))
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "${msg.senderName} (${msg.platform.labelBn})",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = PriyaTeal
                                            )
                                            Text(
                                                text = dateFormat.format(Date(msg.timestampMillis)),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = msg.messageText,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
