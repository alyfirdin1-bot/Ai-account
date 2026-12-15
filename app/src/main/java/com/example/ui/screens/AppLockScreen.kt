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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AssistantSettings
import com.example.data.InstalledAppInfo
import com.example.data.IntruderLogEntry
import com.example.ui.SystemPermissionsStatus
import com.example.ui.components.IntruderSelfieVaultCard
import com.example.ui.theme.MidnightCard
import com.example.ui.theme.MidnightOutline
import com.example.ui.theme.MidnightVoid
import com.example.ui.theme.PriyaAmber
import com.example.ui.theme.PriyaTeal
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun AppLockScreen(
    settings: AssistantSettings,
    permissions: SystemPermissionsStatus,
    installedApps: List<InstalledAppInfo>,
    intruderLogs: List<IntruderLogEntry> = emptyList(),
    onToggleAppLockMaster: (Boolean) -> Unit,
    onUpdatePin: (String) -> Unit,
    onTogglePackageLocked: (String) -> Unit,
    onToggleIntruderSelfie: (Boolean) -> Unit = {},
    onDeleteIntruderLog: (String) -> Unit = {},
    onClearIntruderLogs: () -> Unit = {},
    onTestIntruderCapture: () -> Unit = {},
    onRequestCameraPermission: () -> Unit = {},
    onOpenAccessibilitySettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onIgnoreBatteryOptimizations: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var pinInput by remember(settings.appLockPin) { mutableStateOf(settings.appLockPin) }

    val filteredApps = remember(installedApps, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) installedApps
        else installedApps.filter {
            it.appName.lowercase().contains(q) || it.packageName.lowercase().contains(q)
        }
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
                    text = "স্মার্ট অ্যাপ লক",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "ভয়েসে \"হোয়াটসঅ্যাপ লক করে দাও\" বলুন অথবা নিচের তালিকা থেকে অ্যাপ সুরক্ষিত করুন।",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }

        if (!permissions.accessibilityEnabled || !permissions.overlayGranted) {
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
                                text = "অ্যাপ লকের জন্য প্রয়োজনীয় পারমিশন",
                                style = MaterialTheme.typography.titleMedium,
                                color = PriyaAmber
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (!permissions.accessibilityEnabled) {
                                Button(
                                    onClick = onOpenAccessibilitySettings,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = PriyaAmber,
                                        contentColor = MidnightVoid
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("applock_accessibility_btn")
                                ) {
                                    Text("Accessibility অন করুন")
                                }
                            }
                            if (!permissions.overlayGranted) {
                                Button(
                                    onClick = onOpenOverlaySettings,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = PriyaTeal,
                                        contentColor = MidnightVoid
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("applock_overlay_btn")
                                ) {
                                    Text("Overlay অন করুন")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Battery Optimization Fix Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MidnightCard,
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .border(1.dp, PriyaTeal.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "ব্যাকগ্রাউন্ড প্রসেস ও ব্যাটারি অপ্টিমাইজেশন ফিক্স",
                        style = MaterialTheme.typography.titleMedium,
                        color = PriyaTeal
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "অ্যান্ড্রয়েড যেন ব্যাটারি বাঁচাতে অ্যাপ লক সার্ভিস বন্ধ না করে, সেজন্য ব্যাকগ্রাউন্ড রেস্ট্রিকশন অফ করুন।",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = onIgnoreBatteryOptimizations,
                        colors = ButtonDefaults.buttonColors(containerColor = PriyaTeal, contentColor = MidnightVoid),
                        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize()
                    ) {
                        Text("ব্যাটারি অপ্টিমাইজেশন বন্ধ করুন (ফিক্স)")
                    }
                }
            }
        }

        // Master Switch & PIN Card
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
                                imageVector = Icons.Filled.Security,
                                contentDescription = null,
                                tint = PriyaTeal
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "অ্যাপ লক সক্রিয়",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "${settings.lockedPackages.size}টি অ্যাপ লক করা আছে",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                        }
                        Switch(
                            checked = settings.appLockEnabled,
                            onCheckedChange = onToggleAppLockMaster,
                            colors = SwitchDefaults.colors(checkedTrackColor = PriyaTeal),
                            modifier = Modifier.testTag("applock_master_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = pinInput,
                            onValueChange = { v ->
                                pinInput = v.filter { it.isDigit() }.take(6)
                            },
                            label = { Text("লক পিন (৪-৬ সংখ্যা)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = PriyaTeal,
                                unfocusedBorderColor = MidnightOutline,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("applock_pin_input")
                        )
                        OutlinedButton(
                            onClick = { onUpdatePin(pinInput) },
                            enabled = pinInput.length >= 4,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("save_pin_button")
                        ) {
                            Text("সেভ", color = PriyaTeal)
                        }
                    }
                }
            }
        }

        // Intruder Selfie Guard & Photo Vault
        item {
            IntruderSelfieVaultCard(
                intruderSelfieEnabled = settings.intruderSelfieEnabled,
                cameraGranted = permissions.cameraGranted,
                intruderLogs = intruderLogs,
                onToggleIntruderSelfie = onToggleIntruderSelfie,
                onDeleteIntruderLog = onDeleteIntruderLog,
                onClearIntruderLogs = onClearIntruderLogs,
                onTestIntruderCapture = onTestIntruderCapture,
                onRequestCameraPermission = onRequestCameraPermission
            )
        }

        // Search installed apps
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("অ্যাপ খুঁজুন...", color = TextSecondary) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = TextSecondary
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MidnightCard,
                    unfocusedContainerColor = MidnightCard,
                    focusedBorderColor = PriyaTeal,
                    unfocusedBorderColor = MidnightOutline,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .testTag("applock_search_input")
            )
        }

        items(filteredApps, key = { it.packageName }) { app ->
            val isLocked = app.packageName in settings.lockedPackages
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MidnightCard,
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        if (isLocked) PriyaTeal.copy(alpha = 0.5f) else MidnightOutline,
                        RoundedCornerShape(18.dp)
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isLocked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                            contentDescription = if (isLocked) "লক করা" else "আনলক",
                            tint = if (isLocked) PriyaTeal else TextSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = app.appName,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = app.packageName,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Switch(
                        checked = isLocked,
                        onCheckedChange = { onTogglePackageLocked(app.packageName) },
                        colors = SwitchDefaults.colors(checkedTrackColor = PriyaTeal),
                        modifier = Modifier.testTag("lock_switch_${app.packageName}")
                    )
                }
            }
        }
    }
}
