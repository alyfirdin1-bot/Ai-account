package com.example.ui.screens.hub

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.AssistantSettings
import com.example.data.FinanceTransaction
import com.example.data.FinanceType
import com.example.data.SmartReminder
import com.example.data.VoiceNote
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun LazyListScope.smartHubFinanceSection(
    settings: AssistantSettings,
    financeTransactions: List<FinanceTransaction>,
    voiceNotes: List<VoiceNote>,
    reminders: List<SmartReminder>,
    onToggleFinanceAutoTrack: (Boolean) -> Unit,
    onAddManualFinance: (FinanceType, Double, String, String) -> Unit,
    onDeleteFinance: (String) -> Unit,
    onAddVoiceNote: (String, String) -> Unit,
    onDeleteVoiceNote: (String) -> Unit,
    onCreateReminder: (String, Int) -> Unit,
    onToggleReminderCompleted: (String) -> Unit,
    onDeleteReminder: (String) -> Unit
) {
    item {
        FinanceTrackerCard(
            autoTrackEnabled = settings.financeAutoTrackEnabled,
            transactions = financeTransactions,
            onToggleAutoTrack = onToggleFinanceAutoTrack,
            onAddManual = onAddManualFinance,
            onDelete = onDeleteFinance
        )
    }

    item {
        NotesAndRemindersCard(
            voiceNotes = voiceNotes,
            reminders = reminders,
            onAddVoiceNote = onAddVoiceNote,
            onDeleteVoiceNote = onDeleteVoiceNote,
            onCreateReminder = onCreateReminder,
            onToggleReminderCompleted = onToggleReminderCompleted,
            onDeleteReminder = onDeleteReminder
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FinanceTrackerCard(
    autoTrackEnabled: Boolean,
    transactions: List<FinanceTransaction>,
    onToggleAutoTrack: (Boolean) -> Unit,
    onAddManual: (FinanceType, Double, String, String) -> Unit,
    onDelete: (String) -> Unit
) {
    val totalIncome = transactions.filter { it.type == FinanceType.INCOME }.sumOf { it.amountBdt }
    val totalExpense = transactions.filter { it.type == FinanceType.EXPENSE }.sumOf { it.amountBdt }
    val ratio = if (totalIncome + totalExpense > 0) (totalExpense / (totalIncome + totalExpense)).toFloat() else 0f

    var selectedType by remember { mutableStateOf(FinanceType.EXPENSE) }
    var amountDraft by remember { mutableStateOf("") }
    var titleDraft by remember { mutableStateOf("") }
    var providerDraft by remember { mutableStateOf("Cash") }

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
                    Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, tint = PriyaEmerald)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("অটো ফিন্যান্স ও bKash/Nagad ট্র্যাকার", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text("নোটিফিকেশন থেকে আয়-ব্যয়ের হিসাব অটো সেভ হবে", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
                Switch(
                    checked = autoTrackEnabled,
                    onCheckedChange = onToggleAutoTrack,
                    colors = SwitchDefaults.colors(checkedTrackColor = PriyaTeal)
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(shape = RoundedCornerShape(14.dp), color = PriyaEmerald.copy(alpha = 0.12f), modifier = Modifier.weight(1f)) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("মোট আয়", style = MaterialTheme.typography.labelMedium, color = PriyaEmerald)
                        Text("৳ ${totalIncome.toInt()}", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    }
                }
                Surface(shape = RoundedCornerShape(14.dp), color = PriyaRose.copy(alpha = 0.12f), modifier = Modifier.weight(1f)) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("মোট খরচ", style = MaterialTheme.typography.labelMedium, color = PriyaRose)
                        Text("৳ ${totalExpense.toInt()}", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    }
                }
            }

            if (totalIncome + totalExpense > 0) {
                LinearProgressIndicator(
                    progress = { ratio.coerceIn(0f, 1f) },
                    color = PriyaRose,
                    trackColor = PriyaEmerald,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = selectedType == FinanceType.EXPENSE,
                    onClick = { selectedType = FinanceType.EXPENSE },
                    label = { Text("খরচ") },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = PriyaRose, selectedLabelColor = MidnightVoid, labelColor = TextSecondary)
                )
                FilterChip(
                    selected = selectedType == FinanceType.INCOME,
                    onClick = { selectedType = FinanceType.INCOME },
                    label = { Text("আয়") },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = PriyaEmerald, selectedLabelColor = MidnightVoid, labelColor = TextSecondary)
                )
                listOf("Cash", "bKash", "Nagad", "Bank").forEach { prov ->
                    FilterChip(
                        selected = providerDraft == prov,
                        onClick = { providerDraft = prov },
                        label = { Text(prov) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = PriyaSky, selectedLabelColor = MidnightVoid, labelColor = TextSecondary)
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = amountDraft,
                    onValueChange = { amountDraft = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("টাকা") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = PriyaTeal, unfocusedBorderColor = MidnightOutline, focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = titleDraft,
                    onValueChange = { titleDraft = it },
                    label = { Text("বিবরণ (যেমন: বাজার)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = PriyaTeal, unfocusedBorderColor = MidnightOutline, focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary),
                    modifier = Modifier.weight(1.3f)
                )
                Button(
                    onClick = {
                        val amt = amountDraft.toDoubleOrNull() ?: 0.0
                        if (amt > 0.0) {
                            onAddManual(selectedType, amt, titleDraft, providerDraft)
                            amountDraft = ""
                            titleDraft = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PriyaTeal, contentColor = MidnightVoid),
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("add_finance_button")
                ) {
                    Text("যোগ")
                }
            }

            if (transactions.isEmpty()) {
                Text("এখনো কোনো লেনদেন নেই। bKash/Nagad/ব্যাংক নোটিফিকেশন এলেই এখানে যোগ হবে।", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            } else {
                val fmt = remember { SimpleDateFormat("dd MMM hh:mm a", Locale.getDefault()) }
                transactions.take(10).forEach { tx ->
                    Surface(shape = RoundedCornerShape(12.dp), color = MidnightSurfaceVariant, modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${tx.title} (${tx.provider})", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text(fmt.format(Date(tx.timestampMillis)), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                            Text(
                                text = "${if (tx.type == FinanceType.INCOME) "+" else "-"}৳${tx.amountBdt.toInt()}",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (tx.type == FinanceType.INCOME) PriyaEmerald else PriyaRose
                            )
                            IconButton(onClick = { onDelete(tx.id) }) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = "মুছুন", tint = TextSecondary)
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
private fun NotesAndRemindersCard(
    voiceNotes: List<VoiceNote>,
    reminders: List<SmartReminder>,
    onAddVoiceNote: (String, String) -> Unit,
    onDeleteVoiceNote: (String) -> Unit,
    onCreateReminder: (String, Int) -> Unit,
    onToggleReminderCompleted: (String) -> Unit,
    onDeleteReminder: (String) -> Unit
) {
    var noteTitleInput by remember { mutableStateOf("") }
    var noteBodyInput by remember { mutableStateOf("") }
    var reminderTitleInput by remember { mutableStateOf("") }
    var reminderMinutes by remember { mutableIntStateOf(15) }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MidnightCard,
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxWidth()
            .border(1.dp, MidnightOutline, RoundedCornerShape(22.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Description, contentDescription = null, tint = PriyaAmber)
                Spacer(modifier = Modifier.width(8.dp))
                Text("ভয়েস নোটস ও স্মার্ট রিমাইন্ডার", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            }

            OutlinedTextField(
                value = noteTitleInput,
                onValueChange = { noteTitleInput = it },
                label = { Text("নোটের শিরোনাম (যেমন: বাজারের তালিকা)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = PriyaTeal, unfocusedBorderColor = MidnightOutline, focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary),
                modifier = Modifier.fillMaxWidth().testTag("note_title_input")
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = noteBodyInput,
                    onValueChange = { noteBodyInput = it },
                    label = { Text("নোটের বিবরণ লিখুন") },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = PriyaTeal, unfocusedBorderColor = MidnightOutline, focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary),
                    modifier = Modifier.weight(1f).testTag("note_body_input")
                )
                Button(
                    onClick = {
                        if (noteBodyInput.isNotBlank()) {
                            onAddVoiceNote(noteTitleInput.ifBlank { "ভয়েস নোট" }, noteBodyInput)
                            noteTitleInput = ""
                            noteBodyInput = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PriyaTeal, contentColor = MidnightVoid),
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("add_note_button")
                ) {
                    Text("সেভ")
                }
            }

            voiceNotes.forEach { note ->
                Surface(shape = RoundedCornerShape(12.dp), color = MidnightSurfaceVariant, modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(note.title, style = MaterialTheme.typography.labelLarge, color = PriyaAmber)
                            Text(note.content, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        }
                        IconButton(onClick = { onDeleteVoiceNote(note.id) }) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "নোট মুছুন", tint = TextSecondary)
                        }
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Alarm, contentDescription = null, tint = PriyaSky, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("সময়মতো রিমাইন্ডার সেট করুন", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            }

            OutlinedTextField(
                value = reminderTitleInput,
                onValueChange = { reminderTitleInput = it },
                label = { Text("কী মনে করিয়ে দেব? (যেমন: ওষুধ খাওয়া)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = PriyaTeal, unfocusedBorderColor = MidnightOutline, focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary),
                modifier = Modifier.fillMaxWidth().testTag("reminder_title_input")
            )

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(5 to "৫ মি.", 15 to "১৫ মি.", 30 to "৩০ মি.", 60 to "১ ঘণ্টা").forEach { (mins, label) ->
                    FilterChip(
                        selected = reminderMinutes == mins,
                        onClick = { reminderMinutes = mins },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = PriyaTeal, selectedLabelColor = MidnightVoid, labelColor = TextSecondary)
                    )
                }
                Button(
                    onClick = {
                        if (reminderTitleInput.isNotBlank()) {
                            onCreateReminder(reminderTitleInput, reminderMinutes)
                            reminderTitleInput = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PriyaAmber, contentColor = MidnightVoid),
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("add_reminder_button")
                ) {
                    Text("রিমাইন্ডার সেট")
                }
            }

            val timeFormat = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()) }
            reminders.forEach { reminder ->
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = reminder.isCompleted,
                        onCheckedChange = { onToggleReminderCompleted(reminder.id) },
                        colors = CheckboxDefaults.colors(checkedColor = PriyaTeal)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = reminder.title,
                            style = MaterialTheme.typography.bodyMedium,
                            textDecoration = if (reminder.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                            color = if (reminder.isCompleted) TextSecondary else TextPrimary
                        )
                        Text(timeFormat.format(Date(reminder.triggerAtMillis)), style = MaterialTheme.typography.labelSmall, color = PriyaSky)
                    }
                    IconButton(onClick = { onDeleteReminder(reminder.id) }) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "রিমাইন্ডার মুছুন", tint = TextSecondary)
                    }
                }
            }
        }
    }
}
