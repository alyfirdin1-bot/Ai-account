package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BubbleChart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.ai.getAppCheckDebugToken
import com.example.data.AssistantSettings
import com.example.data.AssistantVoice
import com.example.ui.SystemPermissionsStatus
import com.example.ui.theme.MidnightCard
import com.example.ui.theme.MidnightOutline
import com.example.ui.theme.MidnightVoid
import com.example.ui.theme.PriyaAmber
import com.example.ui.theme.PriyaEmerald
import com.example.ui.theme.PriyaTeal
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun SettingsScreen(
    settings: AssistantSettings,
    permissions: SystemPermissionsStatus,
    hasMicPermission: Boolean,
    hasContactsCallPermission: Boolean,
    hasLocationPermission: Boolean,
    wakeWordServiceRunning: Boolean,
    onSelectVoice: (AssistantVoice) -> Unit,
    onTestVoice: (AssistantVoice) -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onUpdateWakePhrase: (String) -> Unit,
    onStartBgService: () -> Unit,
    onStopBgService: () -> Unit,
    onToggleFloatingOrb: (Boolean) -> Unit,
    onToggleCallerIdAnnounce: (Boolean) -> Unit,
    onToggleAutoAnswerCalls: (Boolean) -> Unit,
    onSetAutoAnswerDelay: (Int) -> Unit,
    onToggleAutoAnswerSpeaker: (Boolean) -> Unit,
    onRequestCallScreeningRole: () -> Unit,
    onToggleOwnerVoiceLock: (Boolean) -> Unit,
    onToggleAntiNoiseStrict: (Boolean) -> Unit,
    onOpenVoiceLockHub: () -> Unit,
    onOpenAiApiVault: () -> Unit = {},
    onRequestMicAndNotifPermissions: () -> Unit,
    onRequestCallContactsPermissions: () -> Unit,
    onRequestLocationPermissions: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenUsageAccessSettings: () -> Unit,
    onRequestBatteryUnrestricted: () -> Unit,
    modifier: Modifier = Modifier
) {
    var wakePhraseDraft by remember(settings.wakeWordPhrase) {
        mutableStateOf(settings.wakeWordPhrase)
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
                    text = "ভয়েস ও সিস্টেম সেটিংস",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "কণ্ঠস্বর, ব্যাকগ্রাউন্ড ওয়েক ওয়ার্ড এবং অ্যান্ড্রয়েড সিস্টেম পারমিশন পরিচালনা করুন।",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }

        // Female Voice Model Selector (Aoede / Kore)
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.GraphicEq,
                            contentDescription = null,
                            tint = PriyaTeal
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Gemini Live নারী কণ্ঠস্বর নির্বাচন",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    AssistantVoice.entries.forEach { voice ->
                        val selected = settings.voice == voice
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) PriyaTeal.copy(alpha = 0.12f) else MidnightVoid.copy(alpha = 0.4f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .border(
                                    1.dp,
                                    if (selected) PriyaTeal else MidnightOutline,
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable { onSelectVoice(voice) }
                                .testTag("voice_option_${voice.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (selected) Icons.Filled.RadioButtonChecked else Icons.Filled.RadioButtonUnchecked,
                                        contentDescription = null,
                                        tint = if (selected) PriyaTeal else TextSecondary
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = voice.displayNameBn,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = TextPrimary
                                        )
                                        Text(
                                            text = voice.subtitleBn,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextSecondary
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onTestVoice(voice) },
                                    modifier = Modifier.testTag("test_voice_${voice.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PlayArrow,
                                        contentDescription = "কণ্ঠ পরীক্ষা করুন",
                                        tint = PriyaAmber
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Background & Screen-off Wake Word Card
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
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Hearing,
                                contentDescription = null,
                                tint = PriyaAmber
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "ব্যাকগ্রাউন্ড ও স্ক্রিন-অফ ওয়েক ওয়ার্ড",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "ফোন লক থাকলেও WakeLock-সহ সক্রিয় থাকবে",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                        }
                        Switch(
                            checked = settings.wakeWordEnabled,
                            onCheckedChange = onToggleWakeWord,
                            colors = SwitchDefaults.colors(checkedTrackColor = PriyaTeal),
                            modifier = Modifier.testTag("wakeword_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = wakePhraseDraft,
                            onValueChange = { wakePhraseDraft = it },
                            label = { Text("ওয়েক ওয়ার্ড (যেমন: হ্যালো প্রিয়া)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = PriyaTeal,
                                unfocusedBorderColor = MidnightOutline,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("wakeword_input")
                        )
                        OutlinedButton(
                            onClick = { onUpdateWakePhrase(wakePhraseDraft) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("save_wakeword_button")
                        ) {
                            Text("সেভ", color = PriyaTeal)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = if (wakeWordServiceRunning) onStopBgService else onStartBgService,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (wakeWordServiceRunning) MidnightOutline else PriyaTeal,
                                contentColor = if (wakeWordServiceRunning) TextPrimary else MidnightVoid
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("toggle_fg_service_button")
                        ) {
                            Text(
                                if (wakeWordServiceRunning) "ব্যাকগ্রাউন্ড সার্ভিস বন্ধ করুন"
                                else "ব্যাকগ্রাউন্ড সার্ভিস চালু করুন"
                            )
                        }
                    }
                }
            }
        }

        // Floating Orb & Voice Caller ID Toggles
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MidnightCard,
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .border(1.dp, MidnightOutline, RoundedCornerShape(22.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.BubbleChart,
                                contentDescription = null,
                                tint = PriyaTeal
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "ফ্লোটিং এআই অর্ব বাবল",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "অন্যান্য অ্যাপের কোণায় প্রিয়ার বাবল ভাসবে",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                        }
                        Switch(
                            checked = settings.floatingOrbEnabled,
                            onCheckedChange = onToggleFloatingOrb,
                            colors = SwitchDefaults.colors(checkedTrackColor = PriyaTeal),
                            modifier = Modifier.testTag("settings_floating_orb_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PhoneInTalk,
                                contentDescription = null,
                                tint = PriyaAmber
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "ভয়েস কলার আইডি ঘোষণা",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "কল এলে প্রিয়া কলারের নাম বলে শোনাবে",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                        }
                        Switch(
                            checked = settings.callerIdAnnounceEnabled,
                            onCheckedChange = onToggleCallerIdAnnounce,
                            colors = SwitchDefaults.colors(checkedTrackColor = PriyaTeal),
                            modifier = Modifier.testTag("settings_caller_id_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "সিম কল অটো-রিসিভ (নাম বলে কল ধরবে)",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "ফোনে সেভ করা নাম ও নম্বর বলে স্বয়ংক্রিয়ভাবে কল ধরবে",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = settings.autoAnswerCallsEnabled,
                            onCheckedChange = onToggleAutoAnswerCalls,
                            colors = SwitchDefaults.colors(checkedTrackColor = PriyaEmerald),
                            modifier = Modifier.testTag("settings_auto_answer_calls_switch")
                        )
                    }

                    if (settings.autoAnswerCallsEnabled) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "কল ধরার সময়:",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            listOf(2 to "২ সে.", 3 to "৩ সে.", 5 to "৫ সে.").forEach { (sec, label) ->
                                FilterChip(
                                    selected = settings.autoAnswerDelaySeconds == sec,
                                    onClick = { onSetAutoAnswerDelay(sec) },
                                    label = { Text(label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = PriyaTeal,
                                        selectedLabelColor = MidnightVoid,
                                        labelColor = TextSecondary
                                    )
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "কল ধরার পর স্পিকারফোন চালু রাখুন",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = settings.autoAnswerSpeakerOn,
                                onCheckedChange = onToggleAutoAnswerSpeaker,
                                colors = SwitchDefaults.colors(checkedTrackColor = PriyaTeal),
                                modifier = Modifier.testTag("settings_auto_answer_speaker_switch")
                            )
                        }
                    }

                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                        OutlinedButton(
                            onClick = onRequestCallScreeningRole,
                            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize()
                        ) {
                            Text("Caller ID রোল সেট করুন (সঠিক নম্বর পড়ার জন্য)", color = PriyaAmber)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VerifiedUser,
                                contentDescription = null,
                                tint = PriyaEmerald
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "মালিকের ভয়েস লক (Voice ID)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = if (settings.ownerVoiceprint != null) "শুধু আপনার কণ্ঠে উত্তর দেবে" else "স্মার্ট হাব থেকে কণ্ঠ এনরোল করুন",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                        }
                        Switch(
                            checked = settings.ownerVoiceLockEnabled,
                            onCheckedChange = onToggleOwnerVoiceLock,
                            colors = SwitchDefaults.colors(checkedTrackColor = PriyaEmerald),
                            modifier = Modifier.testTag("settings_owner_voice_lock_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "কঠোর ব্যাকগ্রাউন্ড নয়েজ ফিল্টার",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "ফ্যান, টিভি বা বাইরের কোলাহল ব্লক করবে",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = settings.antiNoiseStrictMode,
                            onCheckedChange = onToggleAntiNoiseStrict,
                            colors = SwitchDefaults.colors(checkedTrackColor = PriyaTeal),
                            modifier = Modifier.testTag("settings_anti_noise_switch")
                        )
                    }

                    OutlinedButton(
                        onClick = onOpenVoiceLockHub,
                        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize()
                    ) {
                        Text("স্মার্ট হাবে ভয়েসপ্রিন্ট এনরোল ও টেস্ট করুন", color = PriyaTeal)
                    }
                }
            }
        }

        // System Permissions Checklist
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MidnightCard,
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .border(1.dp, MidnightOutline, RoundedCornerShape(22.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Security,
                            contentDescription = null,
                            tint = PriyaTeal
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "সিস্টেম পারমিশন চেকলিস্ট",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }

                    PermissionRow(
                        title = "মাইক্রোফোন ও নোটিফিকেশন",
                        granted = hasMicPermission,
                        actionLabel = "অনুমতি দিন",
                        onAction = onRequestMicAndNotifPermissions,
                        tag = "perm_mic_notif"
                    )
                    PermissionRow(
                        title = "ফোন কল, কলার আইডি ও কন্টাক্টস",
                        granted = hasContactsCallPermission,
                        actionLabel = "অনুমতি দিন",
                        onAction = onRequestCallContactsPermissions,
                        tag = "perm_call_contacts"
                    )
                    PermissionRow(
                        title = "Accessibility Service (স্ক্রিন কন্ট্রোল ও লক)",
                        granted = permissions.accessibilityEnabled,
                        actionLabel = "সেটিংস খোলো",
                        onAction = onOpenAccessibilitySettings,
                        tag = "perm_accessibility"
                    )
                    PermissionRow(
                        title = "Notification Access (WhatsApp/Messenger)",
                        granted = permissions.notificationAccessEnabled,
                        actionLabel = "সেটিংস খোলো",
                        onAction = onOpenNotificationSettings,
                        tag = "perm_notification_access"
                    )
                    PermissionRow(
                        title = "Display Over Other Apps (অ্যাপ লক পিন)",
                        granted = permissions.overlayGranted,
                        actionLabel = "সেটিংস খোলো",
                        onAction = onOpenOverlaySettings,
                        tag = "perm_overlay"
                    )
                    PermissionRow(
                        title = "GPS লোকেশন ও Wi-Fi (SOS ও জিওফেন্স)",
                        granted = hasLocationPermission,
                        actionLabel = "অনুমতি দিন",
                        onAction = onRequestLocationPermissions,
                        tag = "perm_location"
                    )
                    PermissionRow(
                        title = "Usage Access (স্ক্রিন টাইম ও ফোকাস গার্ড)",
                        granted = permissions.usageStatsGranted,
                        actionLabel = "সেটিংস খোলো",
                        onAction = onOpenUsageAccessSettings,
                        tag = "perm_usage_access"
                    )
                    PermissionRow(
                        title = "Battery Unrestricted (ব্যাকগ্রাউন্ড সচল)",
                        granted = permissions.batteryUnrestricted,
                        actionLabel = "অনুমতি দিন",
                        onAction = onRequestBatteryUnrestricted,
                        tag = "perm_battery"
                    )
                }
            }
        }

        // GitHub Auto-APK & Firebase AI Logic Info Card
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Code,
                            contentDescription = null,
                            tint = PriyaAmber
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "GitHub Auto APK বিল্ড ও AI সংযোগ",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "• এই প্রজেক্টে .github/workflows/build-apk.yml যুক্ত আছে — GitHub-এ পুশ করলেই Actions ট্যাব থেকে সরাসরি APK ডাউনলোড করা যাবে।\n• Gemini AI সংযোগ Firebase AI Logic (App Check) দ্বারা সুরক্ষিত, তাই আলাদা কোনো API Key বসানোর প্রয়োজন নেই।",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )

                    if (BuildConfig.DEBUG) {
                        val context = LocalContext.current
                        val debugToken = remember { getAppCheckDebugToken(context) }
                        var tokenCopied by remember { mutableStateOf(false) }

                        if (!debugToken.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MidnightVoid.copy(alpha = 0.6f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, MidnightOutline, RoundedCornerShape(14.dp))
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "মোবাইল App Check Debug Token (PC ছাড়াই কপি করুন):",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = PriyaTeal
                                    )
                                    Text(
                                        text = debugToken,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = FontFamily.Monospace
                                        ),
                                        color = TextPrimary
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            clipboard.setPrimaryClip(
                                                ClipData.newPlainText("App Check Debug Token", debugToken)
                                            )
                                            tokenCopied = true
                                            Toast.makeText(
                                                context,
                                                "Debug Token কপি হয়েছে! Firebase Console-এ পেস্ট করুন।",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .minimumInteractiveComponentSize()
                                            .testTag("copy_debug_token_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.ContentCopy,
                                            contentDescription = null,
                                            tint = PriyaTeal,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (tokenCopied) "কপি হয়েছে ✓" else "Debug Token কপি করুন",
                                            color = PriyaTeal
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MidnightCard,
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .border(1.dp, PriyaTeal.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "ইউনিভার্সাল AI API Key ভল্ট",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "OpenAI, Claude, Gemini, Groq, OpenRouter বা যেকোনো AI API Key যাচাই করে আনলিমিটেড যোগ করুন ও চ্যাটে ব্যবহার করুন।",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = onOpenAiApiVault,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PriyaTeal,
                            contentColor = MidnightVoid
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("settings_open_ai_vault_btn")
                    ) {
                        Text("AI API ভল্ট খুলুন")
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (granted) Icons.Filled.CheckCircle else Icons.Filled.BatteryChargingFull,
                contentDescription = null,
                tint = if (granted) PriyaEmerald else PriyaAmber,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary
            )
        }
        if (granted) {
            Text(
                text = "চালু আছে",
                style = MaterialTheme.typography.labelMedium,
                color = PriyaEmerald
            )
        } else {
            OutlinedButton(
                onClick = onAction,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(tag)
            ) {
                Text(actionLabel, color = PriyaAmber)
            }
        }
    }
}
