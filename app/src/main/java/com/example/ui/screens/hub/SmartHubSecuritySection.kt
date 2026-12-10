package com.example.ui.screens.hub

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraFront
import androidx.compose.material.icons.filled.Emergency
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.AntiTheftState
import com.example.data.AppUsageStat
import com.example.data.AssistantSettings
import com.example.data.IntruderLogEntry
import com.example.ui.SystemPermissionsStatus
import com.example.ui.VoiceEnrollmentUiState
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
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
fun LazyListScope.smartHubSecuritySection(
    settings: AssistantSettings,
    permissions: SystemPermissionsStatus,
    voiceEnrollmentState: VoiceEnrollmentUiState,
    antiTheftState: AntiTheftState,
    sosActiveMessage: String?,
    intruderLogs: List<IntruderLogEntry>,
    appUsageStats: List<AppUsageStat>,
    onToggleOwnerVoiceLock: (Boolean) -> Unit,
    onToggleAntiNoiseStrict: (Boolean) -> Unit,
    onSetVoiceMatchThreshold: (Int) -> Unit,
    onRecordVoiceSample: () -> Unit,
    onTestOwnerVoiceMatch: () -> Unit,
    onClearVoiceprint: () -> Unit,
    onUpdateSosConfig: (Boolean, String, String, String) -> Unit,
    onTriggerSosNow: () -> Unit,
    onStopSosAlert: () -> Unit,
    onSetPocketGuard: (Boolean) -> Unit,
    onSetChargerGuard: (Boolean) -> Unit,
    onSetMotionGuard: (Boolean) -> Unit,
    onStopAntiTheftAlarm: () -> Unit,
    onToggleIntruderSelfie: (Boolean) -> Unit,
    onClearIntruderLogs: () -> Unit,
    onStartFocusSession: (Int) -> Unit,
    onStopFocusSession: () -> Unit,
    onSetAppDailyLimit: (String, String, Int) -> Unit,
    onRefreshUsageStats: () -> Unit
) {
    // 0. Real-Time Owner-Only Voice Biometrics & Anti-Noise Lock
    item {
        VoiceBiometricsLockCard(
            settings = settings,
            enrollState = voiceEnrollmentState,
            onToggleOwnerLock = onToggleOwnerVoiceLock,
            onToggleAntiNoiseStrict = onToggleAntiNoiseStrict,
            onSetThreshold = onSetVoiceMatchThreshold,
            onRecordSample = onRecordVoiceSample,
            onTestMatch = onTestOwnerVoiceMatch,
            onClearProfile = onClearVoiceprint
        )
    }

    // 1. Voice Secret SOS & Safety Guardian
    item {
        SosGuardianCard(
            settings = settings,
            sosActiveMessage = sosActiveMessage,
            onSaveConfig = onUpdateSosConfig,
            onTriggerSos = onTriggerSosNow,
            onStopSos = onStopSosAlert
        )
    }

    // 2. Anti-Theft Guard (Pocket / Charger / Motion)
    item {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = if (antiTheftState.alarmRinging) PriyaRose.copy(alpha = 0.18f) else MidnightCard,
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth()
                .border(1.dp, if (antiTheftState.alarmRinging) PriyaRose else MidnightOutline, RoundedCornerShape(22.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Shield, contentDescription = null, tint = PriyaAmber)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("অ্যান্টি-থেফট গার্ড (পকেট, চার্জার ও মোশন)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }

                if (antiTheftState.alarmRinging) {
                    Text(
                        antiTheftState.triggerReasonBn ?: "অ্যান্টি-থেফট সাইরেন বাজছে!",
                        style = MaterialTheme.typography.titleSmall,
                        color = PriyaRose
                    )
                    Button(
                        onClick = onStopAntiTheftAlarm,
                        colors = ButtonDefaults.buttonColors(containerColor = PriyaRose, contentColor = MidnightVoid),
                        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("stop_antitheft_button")
                    ) {
                        Icon(Icons.Filled.VolumeOff, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("সাইরেন বন্ধ করুন")
                    }
                }

                GuardSwitchRow(
                    title = "পকেট-পিক গার্ড (পকেট থেকে বের করলে অ্যালার্ম)",
                    checked = antiTheftState.pocketArmed,
                    onCheckedChange = onSetPocketGuard,
                    tag = "pocket_guard_switch"
                )
                GuardSwitchRow(
                    title = "চার্জার অ্যালার্ম (চার্জার খুললেই সাইরেন)",
                    checked = antiTheftState.chargerArmed,
                    onCheckedChange = onSetChargerGuard,
                    tag = "charger_guard_switch"
                )
                GuardSwitchRow(
                    title = "মোশন গার্ড (টেবিল থেকে ফোন তুললে অ্যালার্ম)",
                    checked = antiTheftState.motionArmed,
                    onCheckedChange = onSetMotionGuard,
                    tag = "motion_guard_switch"
                )
            }
        }
    }

    // 3. Intruder Selfie Vault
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
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.CameraFront, contentDescription = null, tint = PriyaSky)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("ইন্ট্রুডার সেলফি গার্ড", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text("অ্যাপ লকে ভুল পিন দিলে ফ্রন্ট ক্যামেরায় ছবি তুলবে", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                    Switch(
                        checked = settings.intruderSelfieEnabled,
                        onCheckedChange = onToggleIntruderSelfie,
                        colors = SwitchDefaults.colors(checkedTrackColor = PriyaTeal)
                    )
                }

                if (intruderLogs.isEmpty()) {
                    Text("এখনো কোনো ভুল পিনের ছবি পাওয়া যায়নি।", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                } else {
                    val fmt = remember { SimpleDateFormat("dd MMM hh:mm a", Locale.getDefault()) }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(intruderLogs, key = { it.id }) { entry ->
                            val bmp = remember(entry.imagePath) {
                                val f = File(entry.imagePath)
                                if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MidnightSurfaceVariant,
                                modifier = Modifier.width(135.dp)
                            ) {
                                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = "অনুপ্রবেশকারীর ছবি",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxWidth().height(110.dp).clip(RoundedCornerShape(10.dp))
                                        )
                                    }
                                    Text(entry.appLabel, style = MaterialTheme.typography.labelMedium, color = PriyaAmber, maxLines = 1)
                                    Text(fmt.format(Date(entry.timestampMillis)), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                }
                            }
                        }
                    }
                    OutlinedButton(onClick = onClearIntruderLogs) {
                        Text("সব ছবি মুছুন", color = PriyaRose)
                    }
                }
            }
        }
    }

    // 4. Digital Wellbeing & Focus / Game Guard
    item {
        FocusWellbeingCard(
            settings = settings,
            permissions = permissions,
            stats = appUsageStats,
            onStartFocus = onStartFocusSession,
            onStopFocus = onStopFocusSession,
            onSetDailyLimit = onSetAppDailyLimit,
            onRefresh = onRefreshUsageStats
        )
    }
}

@Composable
private fun SosGuardianCard(
    settings: AssistantSettings,
    sosActiveMessage: String?,
    onSaveConfig: (Boolean, String, String, String) -> Unit,
    onTriggerSos: () -> Unit,
    onStopSos: () -> Unit
) {
    val context = LocalContext.current
    var phraseDraft by remember(settings.sosSecretPhrase) { mutableStateOf(settings.sosSecretPhrase) }
    var nameDraft by remember(settings.sosContactName) { mutableStateOf(settings.sosContactName) }
    var phoneDraft by remember(settings.sosContactPhone) { mutableStateOf(settings.sosContactPhone) }

    val locPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {}

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = if (!sosActiveMessage.isNullOrBlank()) PriyaRose.copy(alpha = 0.16f) else MidnightCard,
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxWidth()
            .border(1.dp, if (!sosActiveMessage.isNullOrBlank()) PriyaRose else MidnightOutline, RoundedCornerShape(22.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Emergency, contentDescription = null, tint = PriyaRose)
                Spacer(modifier = Modifier.width(8.dp))
                Text("ভয়েস সিক্রেট SOS ও সেফটি গার্ডিয়ান", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            }

            if (!sosActiveMessage.isNullOrBlank()) {
                Text(sosActiveMessage, style = MaterialTheme.typography.bodyMedium, color = PriyaRose)
                Button(
                    onClick = onStopSos,
                    colors = ButtonDefaults.buttonColors(containerColor = PriyaRose, contentColor = MidnightVoid),
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize()
                ) {
                    Text("SOS অ্যালার্ট বন্ধ করুন")
                }
            }

            OutlinedTextField(
                value = phraseDraft,
                onValueChange = { phraseDraft = it },
                label = { Text("গোপন SOS বাক্য (যেমন: বাঁচাও প্রিয়া)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = PriyaTeal, unfocusedBorderColor = MidnightOutline, focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary),
                modifier = Modifier.fillMaxWidth()
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { nameDraft = it },
                    label = { Text("জরুরি নাম") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = PriyaTeal, unfocusedBorderColor = MidnightOutline, focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = phoneDraft,
                    onValueChange = { phoneDraft = it },
                    label = { Text("ফোন নম্বর") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = PriyaTeal, unfocusedBorderColor = MidnightOutline, focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary),
                    modifier = Modifier.weight(1.2f)
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        val hasLoc = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        if (!hasLoc) {
                            locPermLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                        }
                        onSaveConfig(true, phraseDraft, nameDraft, phoneDraft)
                    },
                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                ) {
                    Text("SOS সেভ করুন", color = PriyaTeal)
                }
                Button(
                    onClick = onTriggerSos,
                    colors = ButtonDefaults.buttonColors(containerColor = PriyaRose, contentColor = MidnightVoid),
                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("trigger_sos_button")
                ) {
                    Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("SOS পাঠান")
                }
            }
        }
    }
}

@Composable
private fun GuardSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = PriyaAmber),
            modifier = Modifier.testTag(tag)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FocusWellbeingCard(
    settings: AssistantSettings,
    permissions: SystemPermissionsStatus,
    stats: List<AppUsageStat>,
    onStartFocus: (Int) -> Unit,
    onStopFocus: () -> Unit,
    onSetDailyLimit: (String, String, Int) -> Unit,
    onRefresh: () -> Unit
) {
    val context = LocalContext.current
    val focusActive = settings.focusModeEnabled && System.currentTimeMillis() < settings.focusEndTimeMillis
    val minsLeft = ((settings.focusEndTimeMillis - System.currentTimeMillis()) / 60_000L).coerceAtLeast(1)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MidnightCard,
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxWidth()
            .border(1.dp, MidnightOutline, RoundedCornerShape(22.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.HourglassTop, contentDescription = null, tint = PriyaEmerald)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("ডিজিটাল ওয়েলবিয়িং ও ফোকাস গার্ড", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                OutlinedButton(onClick = onRefresh) { Text("রিফ্রেশ", color = PriyaSky) }
            }

            if (!permissions.usageStatsGranted) {
                OutlinedButton(
                    onClick = {
                        context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    },
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize()
                ) {
                    Text("সঠিক স্ক্রিন টাইমের জন্য Usage Access অনুমতি দিন", color = PriyaAmber)
                }
            }

            if (focusActive) {
                Button(
                    onClick = onStopFocus,
                    colors = ButtonDefaults.buttonColors(containerColor = PriyaAmber, contentColor = MidnightVoid),
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize()
                ) {
                    Text("ফোকাস মোড চলছে ($minsLeft মি. বাকি) — বন্ধ করুন")
                }
            } else {
                Text("১-ট্যাপ ফোকাস মোড (সোশ্যাল/গেম অ্যাপ সাময়িক লক রাখবে):", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15 to "১৫ মি. ফোকাস", 25 to "২৫ মি. পড়া/কাজ", 45 to "৪৫ মি. ডিপ ফোকাস").forEach { (m, label) ->
                        FilterChip(
                            selected = false,
                            onClick = { onStartFocus(m) },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(labelColor = PriyaEmerald)
                        )
                    }
                }
            }

            if (stats.isEmpty()) {
                Text("আজকের সোশ্যাল বা গেমিং অ্যাপের ব্যবহার এখানে দেখা যাবে।", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            } else {
                stats.take(5).forEach { app ->
                    val limit = app.limitMinutes
                    val progress = if (limit != null && limit > 0) (app.usedMinutesToday.toFloat() / limit).coerceIn(0f, 1f) else 0f
                    Surface(shape = RoundedCornerShape(12.dp), color = MidnightSurfaceVariant, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(app.appName, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text(
                                    if (limit != null) "${app.usedMinutesToday}/$limit মি." else "${app.usedMinutesToday} মি. আজ",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (limit != null && app.usedMinutesToday >= limit) PriyaRose else PriyaSky
                                )
                            }
                            if (limit != null) {
                                LinearProgressIndicator(
                                    progress = { progress },
                                    color = if (progress >= 1f) PriyaRose else PriyaTeal,
                                    trackColor = MidnightOutline,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(15 to "১৫ মি.", 30 to "৩০ মি.", 60 to "১ ঘ.", 0 to "লিমিট নেই").forEach { (mins, lbl) ->
                                    FilterChip(
                                        selected = (limit ?: 0) == mins,
                                        onClick = { onSetDailyLimit(app.packageName, app.appName, mins) },
                                        label = { Text(lbl) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = PriyaTeal,
                                            selectedLabelColor = MidnightVoid,
                                            labelColor = TextSecondary
                                        )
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VoiceBiometricsLockCard(
    settings: AssistantSettings,
    enrollState: VoiceEnrollmentUiState,
    onToggleOwnerLock: (Boolean) -> Unit,
    onToggleAntiNoiseStrict: (Boolean) -> Unit,
    onSetThreshold: (Int) -> Unit,
    onRecordSample: () -> Unit,
    onTestMatch: () -> Unit,
    onClearProfile: () -> Unit
) {
    val context = LocalContext.current
    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) onRecordSample()
    }
    val hasProfile = settings.ownerVoiceprint != null
    val samplePrompts = remember {
        listOf(
            "\"হ্যালো প্রিয়া, আজকের সময় ও আবহাওয়া বলো\"",
            "\"প্রিয়া, আমার ফোনের কাজগুলো তুমি সামলে নাও\"",
            "\"আমি তোমার মালিক বলছি, অন্য কারো কথা শুনবে না\""
        )
    }
    val currentPrompt = samplePrompts[enrollState.completedSamples.coerceIn(0, samplePrompts.lastIndex)]

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = if (settings.ownerVoiceLockEnabled && hasProfile) PriyaTeal.copy(alpha = 0.08f) else MidnightCard,
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxWidth()
            .border(
                1.dp,
                if (settings.ownerVoiceLockEnabled && hasProfile) PriyaTeal else MidnightOutline,
                RoundedCornerShape(22.dp)
            )
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (hasProfile) Icons.Filled.VerifiedUser else Icons.Filled.GraphicEq,
                        contentDescription = null,
                        tint = if (hasProfile) PriyaEmerald else PriyaTeal
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("মালিকের ভয়েস লক ও অ্যান্টি-নয়েজ (Voice ID)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(
                            if (hasProfile) "ভয়েসপ্রিন্ট সেভ আছে (এআই বেঞ্চমার্ক রেটিং: ${settings.ownerVoiceprint!!.benchmarkRatingPercent}%, পিচ ${settings.ownerVoiceprint!!.baselinePitchHz.toInt()} Hz)"
                            else "শুধু আপনার কণ্ঠের সাথে ম্যাচ হলেই রিয়েল-টাইমে উত্তর দেবে",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (hasProfile) PriyaEmerald else TextSecondary
                        )
                    }
                }
            }

            GuardSwitchRow(
                title = "শুধু আমার কণ্ঠ ম্যাচ করলে উত্তর (Owner Voice Lock)",
                checked = settings.ownerVoiceLockEnabled,
                onCheckedChange = onToggleOwnerLock,
                tag = "owner_voice_lock_switch"
            )
            GuardSwitchRow(
                title = "ব্যাকগ্রাউন্ড নয়েজ ও অন্য আওয়াজ ফিল্টার (Anti-Noise DSP)",
                checked = settings.antiNoiseStrictMode,
                onCheckedChange = onToggleAntiNoiseStrict,
                tag = "anti_noise_strict_switch"
            )

            Text("ভয়েস ম্যাচ রেটিং লিমিট (বর্তমান: ${settings.voiceMatchThresholdPercent}%):", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(50 to "স্ট্যান্ডার্ড ৫০%", 65 to "কঠোর ৬৫%", 78 to "ম্যাক্সিমাম ৭৮%").forEach { (pct, label) ->
                    FilterChip(
                        selected = settings.voiceMatchThresholdPercent == pct,
                        onClick = { onSetThreshold(pct) },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PriyaTeal,
                            selectedLabelColor = MidnightVoid,
                            labelColor = TextSecondary
                        )
                    )
                }
            }

            Surface(shape = RoundedCornerShape(14.dp), color = MidnightSurfaceVariant, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (hasProfile) "নতুন করে ৩টি স্যাম্পল দিয়ে ভয়েসপ্রিন্ট আপডেট করতে পারেন:"
                        else "কণ্ঠ এনরোল করুন (ধাপ ${enrollState.completedSamples + 1}/৩) — নিচের বাক্যটি পরিষ্কারভাবে বলুন:",
                        style = MaterialTheme.typography.labelMedium,
                        color = PriyaSky
                    )
                    Text(currentPrompt, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)

                    if (enrollState.isEnrolling || enrollState.isTesting) {
                        LinearProgressIndicator(
                            progress = { enrollState.progress },
                            color = PriyaTeal,
                            trackColor = MidnightOutline,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (!enrollState.lastTestResultBn.isNullOrBlank()) {
                        Text(enrollState.lastTestResultBn, style = MaterialTheme.typography.labelMedium, color = PriyaAmber)
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                    onRecordSample()
                                } else {
                                    micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            enabled = !enrollState.isEnrolling && !enrollState.isTesting,
                            colors = ButtonDefaults.buttonColors(containerColor = PriyaTeal, contentColor = MidnightVoid),
                            modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("enroll_voice_sample_button")
                        ) {
                            Icon(Icons.Filled.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                if (enrollState.isEnrolling) "শুনছি..."
                                else "স্যাম্পল ${enrollState.completedSamples + 1}/৩ রেকর্ড"
                            )
                        }

                        if (hasProfile) {
                            OutlinedButton(
                                onClick = onTestMatch,
                                enabled = !enrollState.isEnrolling && !enrollState.isTesting,
                                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("test_voiceprint_button")
                            ) {
                                Text(if (enrollState.isTesting) "টেস্ট চলছে..." else "ভয়েস টেস্ট", color = PriyaEmerald)
                            }
                        }
                    }

                    if (hasProfile) {
                        OutlinedButton(
                            onClick = onClearProfile,
                            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize()
                        ) {
                            Text("ভয়েসপ্রিন্ট রিসেট করুন", color = PriyaRose)
                        }
                    }
                }
            }
        }
    }
}

