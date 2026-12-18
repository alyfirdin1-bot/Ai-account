package com.example.ui.screens.hub

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AssistantSettings
import com.example.data.BriefingPeriod
import com.example.data.DailyBriefingItem
import com.example.ui.theme.MidnightCard
import com.example.ui.theme.MidnightOutline
import com.example.ui.theme.MidnightVoid
import com.example.ui.theme.PriyaAmber
import com.example.ui.theme.PriyaEmerald
import com.example.ui.theme.PriyaRose
import com.example.ui.theme.PriyaSky
import com.example.ui.theme.PriyaTeal
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun LazyListScope.smartHubBriefingSection(
    settings: AssistantSettings,
    briefings: List<DailyBriefingItem>,
    isBriefingBusy: Boolean,
    onGenerateBriefingNow: (BriefingPeriod, Boolean) -> Unit,
    onSpeakBriefing: (DailyBriefingItem) -> Unit,
    onDeleteBriefing: (String) -> Unit,
    onUpdateSchedule: (Boolean, Int, Boolean, Int) -> Unit
) {
    item {
        var morningEnabled by remember(settings.morningBriefingEnabled) {
            mutableStateOf(settings.morningBriefingEnabled)
        }
        var morningHour by remember(settings.morningBriefingHour) {
            mutableIntStateOf(settings.morningBriefingHour)
        }
        var nightEnabled by remember(settings.nightBriefingEnabled) {
            mutableStateOf(settings.nightBriefingEnabled)
        }
        var nightHour by remember(settings.nightBriefingHour) {
            mutableIntStateOf(settings.nightBriefingHour)
        }
        var speakImmediately by remember { mutableStateOf(true) }

        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MidnightCard,
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth()
                .border(1.dp, PriyaSky.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                .testTag("daily_briefing_card")
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = PriyaSky)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("প্রোঅ্যাক্টিভ ডেইলি স্মার্ট ব্রিফিং", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Text(
                    "সকাল ও রাতে প্রিয়া নিজে থেকেই আপনার বাকি রিমাইন্ডার, আজকের খরচ, গুরুত্বপূর্ণ মেসেজ ও স্ক্যাম অ্যালার্ট মিলিয়ে ভয়েস ও কার্ড ব্রিফিং দেবে।",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("তৈরির পর প্রিয়া মুখে পড়ে শোনাবে (Voice)", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    Switch(checked = speakImmediately, onCheckedChange = { speakImmediately = it })
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { onGenerateBriefingNow(BriefingPeriod.MORNING, speakImmediately) },
                        enabled = !isBriefingBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = PriyaAmber, contentColor = MidnightVoid),
                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("gen_morning_briefing_btn")
                    ) {
                        if (isBriefingBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MidnightVoid)
                        } else {
                            Icon(Icons.Filled.WbSunny, contentDescription = null)
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("সকালের ব্রিফিং", fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = { onGenerateBriefingNow(BriefingPeriod.NIGHT, speakImmediately) },
                        enabled = !isBriefingBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = PriyaSky, contentColor = MidnightVoid),
                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("gen_night_briefing_btn")
                    ) {
                        Icon(Icons.Filled.NightsStay, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("রাতের ব্রিফিং", fontWeight = FontWeight.SemiBold)
                    }
                }

                OutlinedButton(
                    onClick = { onGenerateBriefingNow(BriefingPeriod.ON_DEMAND, speakImmediately) },
                    enabled = !isBriefingBusy,
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("gen_instant_briefing_btn")
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = PriyaTeal)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("এখনই তাৎক্ষণিক ব্রিফিং নিন", color = PriyaTeal)
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MidnightVoid,
                    modifier = Modifier.fillMaxWidth().border(1.dp, MidnightOutline, RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("স্বয়ংক্রিয় সকাল-রাত সময়সূচি", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("সকাল অটো-ব্রিফিং ($morningHour:00 AM)", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(onClick = { morningHour = (morningHour - 1).coerceIn(5, 11) }) { Text("-") }
                                OutlinedButton(onClick = { morningHour = (morningHour + 1).coerceIn(5, 11) }) { Text("+") }
                                Switch(checked = morningEnabled, onCheckedChange = { morningEnabled = it })
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val dispNight = if (nightHour > 12) nightHour - 12 else nightHour
                            Text("রাত অটো-ব্রিফিং ($dispNight:00 PM)", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(onClick = { nightHour = (nightHour - 1).coerceIn(18, 23) }) { Text("-") }
                                OutlinedButton(onClick = { nightHour = (nightHour + 1).coerceIn(18, 23) }) { Text("+") }
                                Switch(checked = nightEnabled, onCheckedChange = { nightEnabled = it })
                            }
                        }
                        Button(
                            onClick = { onUpdateSchedule(morningEnabled, morningHour, nightEnabled, nightHour) },
                            colors = ButtonDefaults.buttonColors(containerColor = PriyaTeal, contentColor = MidnightVoid),
                            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize()
                        ) {
                            Text("সময়সূচি সেভ করুন")
                        }
                    }
                }
            }
        }
    }

    item {
        Text(
            text = "ব্রিফিং কার্ডসমূহ (${briefings.size}টি)",
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()
        )
    }

    if (briefings.isEmpty()) {
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MidnightCard,
                modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth().border(1.dp, MidnightOutline, RoundedCornerShape(16.dp))
            ) {
                Text(
                    "এখনো কোনো ব্রিফিং তৈরি হয়নি। উপরের বাটনে ট্যাপ করে প্রিয়ার কাছ থেকে আজকের স্মার্ট ব্রিফিং শুনুন।",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
    } else {
        items(briefings, key = { it.id }) { item ->
            val fmt = remember { SimpleDateFormat("hh:mm a, dd MMM", Locale.getDefault()) }
            val accent = when (item.period) {
                BriefingPeriod.MORNING -> PriyaAmber
                BriefingPeriod.NIGHT -> PriyaSky
                BriefingPeriod.ON_DEMAND -> PriyaEmerald
            }
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MidnightCard,
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.period.labelBn, style = MaterialTheme.typography.labelMedium, color = accent)
                            Text(item.headlineBn, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text(fmt.format(Date(item.createdAtMillis)), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                        IconButton(onClick = { onSpeakBriefing(item) }) {
                            Icon(Icons.Filled.VolumeUp, contentDescription = "ভয়েসে শুনুন", tint = PriyaTeal)
                        }
                        IconButton(onClick = { onDeleteBriefing(item.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "ব্রিফিং মুছুন", tint = PriyaRose)
                        }
                    }

                    Text(item.summaryBodyBn, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        BriefingMetricChip("রিমাইন্ডার: ${item.pendingRemindersCount}", PriyaSky, Modifier.weight(1f))
                        BriefingMetricChip("আজকের খরচ: ৳${item.todayExpenseBdt.toInt()}", PriyaAmber, Modifier.weight(1f))
                        BriefingMetricChip("সতর্কতা: ${item.alertsCount}", if (item.alertsCount > 0) PriyaRose else PriyaEmerald, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun BriefingMetricChip(label: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = color.copy(alpha = 0.14f),
        modifier = modifier.border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
        )
    }
}
