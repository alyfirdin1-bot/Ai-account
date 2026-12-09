package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BubbleChart
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.AssistantSettings
import com.example.data.MemoryItem
import com.example.data.SmartReminder
import com.example.data.VoiceNote
import com.example.device.DeviceController
import com.example.ui.SystemPermissionsStatus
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SmartHubScreen(
    settings: AssistantSettings,
    permissions: SystemPermissionsStatus,
    floatingOrbVisible: Boolean,
    isVisionBusy: Boolean,
    lastVisionResult: String?,
    incomingCallerLabel: String?,
    memories: List<MemoryItem>,
    voiceNotes: List<VoiceNote>,
    reminders: List<SmartReminder>,
    onToggleFloatingOrb: (Boolean) -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onTranslateCurrentScreen: () -> Unit,
    onAnalyzeCameraBitmap: (Bitmap, String) -> Unit,
    onAnalyzePickedUri: (Uri, String) -> Unit,
    onClearVisionResult: () -> Unit,
    onRunRoutineMacro: (String) -> Unit,
    onAddMemory: (String) -> Unit,
    onDeleteMemory: (String) -> Unit,
    onAddVoiceNote: (String, String) -> Unit,
    onDeleteVoiceNote: (String) -> Unit,
    onCreateReminder: (String, Int) -> Unit,
    onToggleReminderCompleted: (String) -> Unit,
    onDeleteReminder: (String) -> Unit,
    onAnswerCall: () -> Unit,
    onRejectCall: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    var visionQuestion by remember { mutableStateOf("") }
    var memoryInput by remember { mutableStateOf("") }
    var noteTitleInput by remember { mutableStateOf("") }
    var noteBodyInput by remember { mutableStateOf("") }
    var reminderTitleInput by remember { mutableStateOf("") }
    var reminderMinutes by remember { mutableIntStateOf(15) }

    val cameraPreviewLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            onAnalyzeCameraBitmap(bitmap, visionQuestion)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            cameraPreviewLauncher.launch(null)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onAnalyzePickedUri(uri, visionQuestion)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
                Text(
                    text = "স্মার্ট হাব ও ভিশন",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "ফ্লোটিং অর্ব, ক্যামেরা ও স্ক্রিন অনুবাদ, রুটিন ম্যাক্রো, স্মার্ট মেমোরি এবং নোট-রিমাইন্ডার।",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }

        // Live Incoming Call Control Card (shows whenever an incoming call is detected)
        if (!incomingCallerLabel.isNullOrBlank()) {
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = PriyaAmber.copy(alpha = 0.14f),
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxWidth()
                        .border(1.dp, PriyaAmber, RoundedCornerShape(22.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "ইনকামিং কল: $incomingCallerLabel",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onAnswerCall,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PriyaEmerald,
                                    contentColor = MidnightVoid
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("answer_call_button")
                            ) {
                                Icon(Icons.Filled.Call, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("রিসিভ")
                            }
                            Button(
                                onClick = onRejectCall,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PriyaRose,
                                    contentColor = MidnightVoid
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("reject_call_button")
                            ) {
                                Icon(Icons.Filled.CallEnd, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("কেটে দিন")
                            }
                        }
                    }
                }
            }
        }

        // 1. Floating AI Orb Card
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
                                imageVector = Icons.Filled.BubbleChart,
                                contentDescription = null,
                                tint = PriyaTeal
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "ফ্লোটিং এআই অর্ব (Floating Bubble)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = if (floatingOrbVisible) {
                                        "যেকোনো অ্যাপের উপরে প্রিয়া বাবল ভাসছে"
                                    } else {
                                        "YouTube বা Facebook-এ থেকেই এক ট্যাপে কমান্ড দিন"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                        }
                        Switch(
                            checked = settings.floatingOrbEnabled && floatingOrbVisible,
                            onCheckedChange = onToggleFloatingOrb,
                            colors = SwitchDefaults.colors(checkedTrackColor = PriyaTeal),
                            modifier = Modifier.testTag("floating_orb_switch")
                        )
                    }

                    if (!permissions.overlayGranted) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onOpenOverlaySettings,
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("hub_overlay_perm_button")
                        ) {
                            Text("Display Over Other Apps অনুমতি দিন", color = PriyaAmber)
                        }
                    }
                }
            }
        }

        // 2. Vision & Screen Translator Card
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
                            imageVector = Icons.Filled.Translate,
                            contentDescription = null,
                            tint = PriyaSky
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "ভিশন ও স্ক্রিন বাংলা অনুবাদক",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }

                    OutlinedTextField(
                        value = visionQuestion,
                        onValueChange = { visionQuestion = it },
                        label = { Text("প্রশ্ন লিখুন (ঐচ্ছিক - যেমন: এটি বাংলায় বুঝিয়ে বলো)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PriyaTeal,
                            unfocusedBorderColor = MidnightOutline,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vision_question_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.CAMERA
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    cameraPreviewLauncher.launch(null)
                                } else {
                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                            },
                            enabled = !isVisionBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PriyaTeal,
                                contentColor = MidnightVoid
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("vision_camera_button")
                        ) {
                            Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ক্যামেরা")
                        }

                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isVisionBusy,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("vision_gallery_button")
                        ) {
                            Icon(Icons.Filled.Image, contentDescription = null, tint = PriyaSky, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ছবি বাছুন", color = PriyaSky)
                        }
                    }

                    OutlinedButton(
                        onClick = onTranslateCurrentScreen,
                        enabled = !isVisionBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("vision_translate_screen_button")
                    ) {
                        Icon(Icons.Filled.Translate, contentDescription = null, tint = PriyaAmber, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("স্ক্রিনের লেখা বাংলায় অনুবাদ করুন", color = PriyaAmber)
                    }

                    if (isVisionBusy) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                color = PriyaTeal,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                            Text("প্রিয়া ছবি বা স্ক্রিন বিশ্লেষণ করছে...", color = TextSecondary)
                        }
                    }

                    if (!lastVisionResult.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MidnightSurfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "প্রিয়ার ভিশন বিশ্লেষণ",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = PriyaTeal
                                    )
                                    IconButton(
                                        onClick = onClearVisionResult,
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.Close,
                                            contentDescription = "ফলাফল মুছুন",
                                            tint = TextSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = lastVisionResult,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Routine Macros Card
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
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = PriyaAmber
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "ওয়ান-ট্যাপ রুটিন ম্যাক্রো",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }
                    Text(
                        text = "মুখে \"অফিস মোড অন করো\" বলুন অথবা নিচের কার্ডে ট্যাপ করুন:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )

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
                                    Text(
                                        text = routine.nameBn,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = PriyaTeal
                                    )
                                    Text(
                                        text = routine.descriptionBn,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Smart Memory Card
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
                            imageVector = Icons.Filled.Psychology,
                            contentDescription = null,
                            tint = PriyaTeal
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "প্রিয়ার স্মার্ট মেমোরি",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = memoryInput,
                            onValueChange = { memoryInput = it },
                            label = { Text("প্রিয়া কী মনে রাখবে? (যেমন: আমি চিনি ছাড়া চা খাই)") },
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
                                .testTag("memory_input")
                        )
                        IconButton(
                            onClick = {
                                if (memoryInput.isNotBlank()) {
                                    onAddMemory(memoryInput)
                                    memoryInput = ""
                                }
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("add_memory_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "মেমোরি যোগ করুন", tint = PriyaTeal)
                        }
                    }

                    if (memories.isEmpty()) {
                        Text(
                            text = "এখনো কোনো ব্যক্তিগত তথ্য সংরক্ষিত নেই। মুখেও বলতে পারেন: \"মনে রেখো...\"",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    } else {
                        memories.forEach { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "• ${item.fact}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { onDeleteMemory(item.id) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        Icons.Filled.DeleteOutline,
                                        contentDescription = "মেমোরি মুছুন",
                                        tint = TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Voice Notes & Smart Reminders Card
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Description,
                            contentDescription = null,
                            tint = PriyaAmber
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "ভয়েস নোটস ও স্মার্ট রিমাইন্ডার",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }

                    // Add Voice Note
                    OutlinedTextField(
                        value = noteTitleInput,
                        onValueChange = { noteTitleInput = it },
                        label = { Text("নোটের শিরোনাম (যেমন: বাজারের তালিকা)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PriyaTeal,
                            unfocusedBorderColor = MidnightOutline,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("note_title_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = noteBodyInput,
                            onValueChange = { noteBodyInput = it },
                            label = { Text("নোটের বিবরণ লিখুন") },
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = PriyaTeal,
                                unfocusedBorderColor = MidnightOutline,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            ),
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
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PriyaTeal,
                                contentColor = MidnightVoid
                            ),
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("add_note_button")
                        ) {
                            Text("সেভ")
                        }
                    }

                    voiceNotes.forEach { note ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MidnightSurfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = note.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = PriyaAmber
                                    )
                                    Text(
                                        text = note.content,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextPrimary
                                    )
                                }
                                IconButton(onClick = { onDeleteVoiceNote(note.id) }) {
                                    Icon(
                                        Icons.Filled.DeleteOutline,
                                        contentDescription = "নোট মুছুন",
                                        tint = TextSecondary
                                    )
                                }
                            }
                        }
                    }

                    // Add Smart Reminder
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Alarm,
                            contentDescription = null,
                            tint = PriyaSky,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "সময়মতো রিমাইন্ডার সেট করুন",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                    }

                    OutlinedTextField(
                        value = reminderTitleInput,
                        onValueChange = { reminderTitleInput = it },
                        label = { Text("কী মনে করিয়ে দেব? (যেমন: ওষুধ খাওয়া)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PriyaTeal,
                            unfocusedBorderColor = MidnightOutline,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("reminder_title_input")
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(5 to "৫ মি.", 15 to "১৫ মি.", 30 to "৩০ মি.", 60 to "১ ঘণ্টা").forEach { (mins, label) ->
                            FilterChip(
                                selected = reminderMinutes == mins,
                                onClick = { reminderMinutes = mins },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PriyaTeal,
                                    selectedLabelColor = MidnightVoid,
                                    labelColor = TextSecondary
                                )
                            )
                        }
                        Button(
                            onClick = {
                                if (reminderTitleInput.isNotBlank()) {
                                    onCreateReminder(reminderTitleInput, reminderMinutes)
                                    reminderTitleInput = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PriyaAmber,
                                contentColor = MidnightVoid
                            ),
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("add_reminder_button")
                        ) {
                            Text("রিমাইন্ডার সেট")
                        }
                    }

                    val timeFormat = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()) }
                    reminders.forEach { reminder ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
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
                                Text(
                                    text = timeFormat.format(Date(reminder.triggerAtMillis)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PriyaSky
                                )
                            }
                            IconButton(onClick = { onDeleteReminder(reminder.id) }) {
                                Icon(
                                    Icons.Filled.DeleteOutline,
                                    contentDescription = "রিমাইন্ডার মুছুন",
                                    tint = TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
