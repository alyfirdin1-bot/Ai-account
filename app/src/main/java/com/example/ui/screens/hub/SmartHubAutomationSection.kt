package com.example.ui.screens.hub

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Wifi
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
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.MemoryItem
import com.example.data.SmartRule
import com.example.device.DeviceController
import com.example.ui.theme.MidnightCard
import com.example.ui.theme.MidnightOutline
import com.example.ui.theme.MidnightSurfaceVariant
import com.example.ui.theme.MidnightVoid
import com.example.ui.theme.PriyaAmber
import com.example.ui.theme.PriyaEmerald
import com.example.ui.theme.PriyaSky
import com.example.ui.theme.PriyaTeal
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
fun LazyListScope.smartHubAutomationSection(
    currentWifiSsid: String?,
    smartRules: List<SmartRule>,
    memories: List<MemoryItem>,
    onAddWifiRule: (String, String, String) -> Unit,
    onAddLocationRule: (String, String) -> Unit,
    onToggleRule: (String) -> Unit,
    onDeleteRule: (String) -> Unit,
    onEvaluateRulesNow: () -> Unit,
    onRunRoutineMacro: (String) -> Unit,
    onAddMemory: (String) -> Unit,
    onDeleteMemory: (String) -> Unit
) {
    // 1. Smart Wi-Fi & Location Auto-Routines
    item {
        GeoWifiRulesCard(
            currentWifiSsid = currentWifiSsid,
            rules = smartRules,
            onAddWifiRule = onAddWifiRule,
            onAddLocationRule = onAddLocationRule,
            onToggleRule = onToggleRule,
            onDeleteRule = onDeleteRule,
            onEvaluateRulesNow = onEvaluateRulesNow
        )
    }

    // 2. One-Tap Routine Macros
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
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = PriyaAmber)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("ওয়ান-ট্যাপ রুটিন ম্যাক্রো", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Text("মুখে \"অফিস মোড অন করো\" বলুন অথবা নিচের কার্ডে ট্যাপ করুন:", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DeviceController.builtInRoutines.forEach { routine ->
                        Surface(
                            onClick = { onRunRoutineMacro(routine.key) },
                            shape = RoundedCornerShape(16.dp),
                            color = MidnightSurfaceVariant,
                            modifier = Modifier
                                .border(1.dp, MidnightOutline, RoundedCornerShape(16.dp))
                                .minimumInteractiveComponentSize()
                                .testTag("routine_${routine.key}")
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                Text(routine.nameBn, style = MaterialTheme.typography.titleSmall, color = PriyaTeal)
                                Text(routine.descriptionBn, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                        }
                    }
                }
            }
        }
    }

    // 3. Smart Memory
    item {
        SmartMemoryCard(
            memories = memories,
            onAddMemory = onAddMemory,
            onDeleteMemory = onDeleteMemory
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GeoWifiRulesCard(
    currentWifiSsid: String?,
    rules: List<SmartRule>,
    onAddWifiRule: (String, String, String) -> Unit,
    onAddLocationRule: (String, String) -> Unit,
    onToggleRule: (String) -> Unit,
    onDeleteRule: (String) -> Unit,
    onEvaluateRulesNow: () -> Unit
) {
    val context = LocalContext.current
    var ruleName by remember { mutableStateOf("") }
    var wifiName by remember(currentWifiSsid) { mutableStateOf(currentWifiSsid.orEmpty()) }
    var selectedRoutine by remember { mutableStateOf("office") }

    val locPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        onEvaluateRulesNow()
    }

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
                    Icon(Icons.Filled.LocationOn, contentDescription = null, tint = PriyaSky)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("জিওফেন্স (লোকেশন ও Wi-Fi অটো রুটিন)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                OutlinedButton(onClick = onEvaluateRulesNow) { Text("চেক", color = PriyaTeal) }
            }

            Text(
                text = "বর্তমান Wi-Fi: ${currentWifiSsid ?: "অজানা (লোকেশন পারমিশন দিন)"}",
                style = MaterialTheme.typography.bodySmall,
                color = PriyaAmber
            )

            OutlinedTextField(
                value = ruleName,
                onValueChange = { ruleName = it },
                label = { Text("নিয়মের নাম (যেমন: অফিস জোন / বাসা)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = PriyaTeal, unfocusedBorderColor = MidnightOutline, focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = wifiName,
                onValueChange = { wifiName = it },
                label = { Text("Wi-Fi SSID নাম") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = PriyaTeal, unfocusedBorderColor = MidnightOutline, focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary),
                modifier = Modifier.fillMaxWidth()
            )

            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DeviceController.builtInRoutines.forEach { r ->
                    FilterChip(
                        selected = selectedRoutine == r.key,
                        onClick = { selectedRoutine = r.key },
                        label = { Text(r.nameBn) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = PriyaTeal, selectedLabelColor = MidnightVoid, labelColor = TextSecondary)
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        if (wifiName.isNotBlank()) {
                            onAddWifiRule(ruleName.ifBlank { "Wi-Fi: $wifiName" }, wifiName, selectedRoutine)
                            ruleName = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PriyaTeal, contentColor = MidnightVoid),
                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Filled.Wifi, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Wi-Fi রুটিন")
                }
                OutlinedButton(
                    onClick = {
                        val hasLoc = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        if (hasLoc) {
                            onAddLocationRule(ruleName.ifBlank { "আমার লোকেশন জোন" }, selectedRoutine)
                            ruleName = ""
                        } else {
                            locPermLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                        }
                    },
                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Filled.LocationOn, contentDescription = null, tint = PriyaEmerald)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("GPS জোন সেভ", color = PriyaEmerald)
                }
            }

            rules.forEach { rule ->
                Surface(shape = RoundedCornerShape(12.dp), color = MidnightSurfaceVariant, modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rule.nameBn, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text(
                                if (rule.triggerType == "WIFI") "Wi-Fi: ${rule.wifiSsid} -> ${rule.routineKey}"
                                else "GPS জোন (${rule.radiusMeters}m) -> ${rule.routineKey}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Switch(checked = rule.enabled, onCheckedChange = { onToggleRule(rule.id) })
                        IconButton(onClick = { onDeleteRule(rule.id) }) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "মুছুন", tint = TextSecondary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmartMemoryCard(
    memories: List<MemoryItem>,
    onAddMemory: (String) -> Unit,
    onDeleteMemory: (String) -> Unit
) {
    var memoryInput by remember { mutableStateOf("") }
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
                Icon(Icons.Filled.Psychology, contentDescription = null, tint = PriyaTeal)
                Spacer(modifier = Modifier.width(8.dp))
                Text("প্রিয়ার স্মার্ট মেমোরি", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = memoryInput,
                    onValueChange = { memoryInput = it },
                    label = { Text("প্রিয়া কী মনে রাখবে?") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = PriyaTeal, unfocusedBorderColor = MidnightOutline, focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary),
                    modifier = Modifier.weight(1f).testTag("memory_input")
                )
                IconButton(
                    onClick = {
                        if (memoryInput.isNotBlank()) {
                            onAddMemory(memoryInput)
                            memoryInput = ""
                        }
                    },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("add_memory_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "মেমোরি যোগ করুন", tint = PriyaTeal)
                }
            }
            if (memories.isEmpty()) {
                Text("এখনো কোনো ব্যক্তিগত তথ্য সংরক্ষিত নেই।", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            } else {
                memories.forEach { item ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("• ${item.fact}", style = MaterialTheme.typography.bodyMedium, color = TextPrimary, modifier = Modifier.weight(1f))
                        IconButton(onClick = { onDeleteMemory(item.id) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "মেমোরি মুছুন", tint = TextSecondary)
                        }
                    }
                }
            }
        }
    }
}
