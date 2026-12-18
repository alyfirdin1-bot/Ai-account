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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AssistantSettings
import com.example.data.ScamAlertEntry
import com.example.data.ThreatRiskLevel
import com.example.ui.theme.MidnightCard
import com.example.ui.theme.MidnightOutline
import com.example.ui.theme.MidnightVoid
import com.example.ui.theme.PriyaAmber
import com.example.ui.theme.PriyaEmerald
import com.example.ui.theme.PriyaRose
import com.example.ui.theme.PriyaTeal
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun LazyListScope.smartHubScamShieldSection(
    settings: AssistantSettings,
    scamAlerts: List<ScamAlertEntry>,
    isScamScanBusy: Boolean,
    lastScamScanResult: ScamAlertEntry?,
    onToggleScamShield: (Boolean) -> Unit,
    onScanTextOrUrl: (String) -> Unit,
    onDeleteScamAlert: (String) -> Unit,
    onClearScamAlerts: () -> Unit
) {
    item {
        var scanInput by remember { mutableStateOf("") }

        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MidnightCard,
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth()
                .border(1.dp, PriyaRose.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                .testTag("scam_shield_card")
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Shield, contentDescription = null, tint = PriyaEmerald)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("রিয়েল-টাইম স্ক্যাম ও ফিশিং শিল্ড", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    Switch(
                        checked = settings.scamShieldEnabled,
                        onCheckedChange = onToggleScamShield,
                        modifier = Modifier.testTag("scam_shield_toggle")
                    )
                }

                Text(
                    "সক্রিয় থাকলে SMS, WhatsApp বা যেকোনো নোটিফিকেশনে ভুয়া বিকাশ/নগদ কল, OTP চুরি বা ফিশিং লিংক এলে প্রিয়া সাথে সাথে AI দিয়ে যাচাই করে সতর্ক করবে।",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                OutlinedTextField(
                    value = scanInput,
                    onValueChange = { scanInput = it },
                    label = { Text("সন্দেহজনক SMS, মেসেজ বা লিংক পেস্ট করে পরীক্ষা করুন") },
                    minLines = 3,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PriyaTeal,
                        unfocusedBorderColor = MidnightOutline,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("scam_scan_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { onScanTextOrUrl(scanInput) },
                        enabled = !isScamScanBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = PriyaRose, contentColor = MidnightVoid),
                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("scan_scam_btn")
                    ) {
                        if (isScamScanBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MidnightVoid)
                        } else {
                            Icon(Icons.Filled.Search, contentDescription = null)
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("AI দিয়ে স্ক্যান করুন", fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = {
                            scanInput = "অভিনন্দন! আপনি বিকাশ লটারিতে ৫০,০০০ টাকা জিতেছেন। টাকা নিতে http://bkash-prize-claim.xyz লিংকে আপনার OTP ও পিন দিন।"
                        },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text("টেস্ট স্ক্যাম")
                    }
                }

                lastScamScanResult?.let { result ->
                    ScamVerdictCard(entry = result, dateStr = "এইমাত্র স্ক্যানকৃত", onDelete = null)
                }
            }
        }
    }

    item {
        Row(
            modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "শনাক্তকৃত ঝুঁকি ও স্ক্যান ইতিহাস (${scamAlerts.size}টি)",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            if (scamAlerts.isNotEmpty()) {
                TextButton(onClick = onClearScamAlerts) {
                    Text("সব মুছুন", color = PriyaRose)
                }
            }
        }
    }

    if (scamAlerts.isEmpty()) {
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MidnightCard,
                modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth().border(1.dp, MidnightOutline, RoundedCornerShape(16.dp))
            ) {
                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Security, contentDescription = null, tint = PriyaEmerald)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        "এখন পর্যন্ত কোনো সন্দেহজনক স্ক্যাম বা ফিশিং মেসেজ ধরা পড়েনি। আপনার ডিভাইস সুরক্ষিত আছে।",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        }
    } else {
        items(scamAlerts, key = { it.id }) { alert ->
            val fmt = remember { SimpleDateFormat("hh:mm a, dd MMM", Locale.getDefault()) }
            ScamVerdictCard(
                entry = alert,
                dateStr = fmt.format(Date(alert.timestampMillis)),
                onDelete = { onDeleteScamAlert(alert.id) }
            )
        }
    }
}

@androidx.compose.runtime.Composable
private fun ScamVerdictCard(
    entry: ScamAlertEntry,
    dateStr: String,
    onDelete: (() -> Unit)?
) {
    val riskColor = when (entry.riskLevel) {
        ThreatRiskLevel.HIGH_RISK -> PriyaRose
        ThreatRiskLevel.SUSPICIOUS -> PriyaAmber
        ThreatRiskLevel.SAFE -> PriyaEmerald
    }
    val riskIcon = when (entry.riskLevel) {
        ThreatRiskLevel.HIGH_RISK -> Icons.Filled.GppBad
        ThreatRiskLevel.SUSPICIOUS -> Icons.Filled.Warning
        ThreatRiskLevel.SAFE -> Icons.Filled.VerifiedUser
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = riskColor.copy(alpha = 0.09f),
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxWidth()
            .border(1.dp, riskColor.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(riskIcon, contentDescription = null, tint = riskColor)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("${entry.riskLevel.labelBn}: ${entry.scamCategoryBn}", style = MaterialTheme.typography.titleSmall, color = riskColor)
                }
                if (onDelete != null) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Filled.Delete, contentDescription = "সতর্কতা মুছুন", tint = TextSecondary)
                    }
                }
            }
            Text("${entry.sourceApp} • ${entry.senderLabel} • $dateStr", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Text(entry.explanationBn, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            if (entry.detectedUrls.isNotEmpty()) {
                Text("শনাক্তকৃত লিংক: ${entry.detectedUrls.joinToString(", ")}", style = MaterialTheme.typography.labelSmall, color = PriyaAmber)
            }
            Surface(shape = RoundedCornerShape(10.dp), color = MidnightVoid, modifier = Modifier.fillMaxWidth()) {
                Text(entry.originalText, style = MaterialTheme.typography.bodySmall, color = TextSecondary, modifier = Modifier.padding(8.dp), maxLines = 3)
            }
        }
    }
}
