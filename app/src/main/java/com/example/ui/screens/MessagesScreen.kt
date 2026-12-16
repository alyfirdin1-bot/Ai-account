package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MarkChatUnread
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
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
import com.example.data.AutoReplyMediaItem
import com.example.data.AutoReplyMediaType
import com.example.data.AutoReplyStatus
import com.example.data.CapturedMessage
import com.example.data.ContactRelationType
import com.example.data.ContactReplyProfile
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
import java.util.UUID

@Composable
fun MessagesScreen(
    settings: AssistantSettings,
    notificationAccessEnabled: Boolean,
    capturedMessages: List<CapturedMessage>,
    contactProfiles: List<ContactReplyProfile> = emptyList(),
    autoReplyMediaPool: List<AutoReplyMediaItem> = emptyList(),
    onOpenNotificationSettings: () -> Unit,
    onToggleWhatsAppAutoReply: (Boolean) -> Unit,
    onToggleMessengerAutoReply: (Boolean) -> Unit,
    onToggleAutoSpeakMessages: (Boolean) -> Unit,
    onToggleAutoSendVideo: (Boolean) -> Unit = {},
    onToggleAutoSendPhoto: (Boolean) -> Unit = {},
    onImportGalleryMedia: (List<Uri>, AutoReplyMediaType) -> Unit = { _, _ -> },
    onDeleteGalleryMedia: (AutoReplyMediaItem) -> Unit = {},
    onTestSpeechReadout: () -> Unit,
    onSaveAutoReplyInstruction: (String) -> Unit,
    onSaveUserStyleProfile: (String, Boolean) -> Unit = { _, _ -> },
    onUpsertContactProfile: (ContactReplyProfile) -> Unit = {},
    onDeleteContactProfile: (String) -> Unit = {},
    onSendAiReply: (CapturedMessage) -> Unit,
    onSendManualReply: (String, String) -> Unit,
    onSendQuickGalleryMedia: (CapturedMessage, AutoReplyMediaType) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10)
    ) { uris ->
        if (uris.isNotEmpty()) {
            onImportGalleryMedia(uris, AutoReplyMediaType.VIDEO)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 15)
    ) { uris ->
        if (uris.isNotEmpty()) {
            onImportGalleryMedia(uris, AutoReplyMediaType.PHOTO)
        }
    }
    var instructionDraft by remember(settings.autoReplyInstruction) {
        mutableStateOf(settings.autoReplyInstruction)
    }
    var userStyleSampleDraft by remember(settings.userStyleSampleText) {
        mutableStateOf(settings.userStyleSampleText)
    }
    var strictGuardDraft by remember(settings.strictNoHallucinationGuard) {
        mutableStateOf(settings.strictNoHallucinationGuard)
    }

    var showContactDialog by remember { mutableStateOf(false) }
    var editingProfileId by remember { mutableStateOf<String?>(null) }
    var contactNameInput by remember { mutableStateOf("") }
    var selectedRelation by remember { mutableStateOf(ContactRelationType.CLOSE_FRIEND) }
    var customToneInput by remember { mutableStateOf("") }
    var samplePhrasesInput by remember { mutableStateOf("") }
    var autoReplyAllowedInput by remember { mutableStateOf(true) }

    fun openContactDialog(existing: ContactReplyProfile? = null, prefillSender: String? = null) {
        editingProfileId = existing?.id
        contactNameInput = existing?.contactNameOrKeyword ?: prefillSender.orEmpty()
        selectedRelation = existing?.relation ?: ContactRelationType.CLOSE_FRIEND
        customToneInput = existing?.customToneNote.orEmpty()
        samplePhrasesInput = existing?.sampleUserPhrases.orEmpty()
        autoReplyAllowedInput = existing?.autoReplyAllowed ?: true
        showContactDialog = true
    }

    if (showContactDialog) {
        AlertDialog(
            onDismissRequest = { showContactDialog = false },
            containerColor = MidnightCard,
            title = {
                Text(
                    text = if (editingProfileId == null) "নতুন কন্টাক্ট ধরন যোগ করুন" else "কন্টাক্ট ধরন এডিট করুন",
                    color = TextPrimary
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = contactNameInput,
                        onValueChange = { contactNameInput = it },
                        label = { Text("প্রেরকের নাম বা কী-ওয়ার্ড") },
                        placeholder = { Text("যেমন: আম্মু / রাকিব / বস", color = TextSecondary) },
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
                            .testTag("contact_profile_name_input")
                    )

                    Text(
                        text = "সম্পর্ক ও সম্বোধন বেছে নিন",
                        style = MaterialTheme.typography.labelLarge,
                        color = PriyaSky
                    )

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(ContactRelationType.entries, key = { it.id }) { relation ->
                            val isSelected = selectedRelation == relation
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedRelation = relation },
                                label = {
                                    Text(
                                        text = relation.labelBn,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PriyaTeal.copy(alpha = 0.22f),
                                    selectedLabelColor = PriyaTeal
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("relation_chip_${relation.id}")
                            )
                        }
                    }

                    Text(
                        text = "ধরন: ${selectedRelation.pronounHintBn}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )

                    OutlinedTextField(
                        value = customToneInput,
                        onValueChange = { customToneInput = it },
                        label = { Text("উনার সাথে আমি যেভাবে কথা বলি") },
                        placeholder = {
                            Text("যেমন: তুই করে ফ্রি কথা বলি, খুব সংক্ষিপ্ত ও হাসিখুশি", color = TextSecondary)
                        },
                        minLines = 2,
                        maxLines = 3,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PriyaTeal,
                            unfocusedBorderColor = MidnightOutline,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("contact_profile_tone_input")
                    )

                    OutlinedTextField(
                        value = samplePhrasesInput,
                        onValueChange = { samplePhrasesInput = it },
                        label = { Text("আমার নমুনা কথা (ঐচ্ছিক)") },
                        placeholder = {
                            Text("যেমন: হ্যাঁ দোস্ত একটু কাজে আছি, পরে নক দিচ্ছি", color = TextSecondary)
                        },
                        minLines = 2,
                        maxLines = 3,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PriyaTeal,
                            unfocusedBorderColor = MidnightOutline,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("contact_profile_phrases_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "স্বয়ংক্রিয় অটো-রিপ্লাই চালু",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "বন্ধ থাকলে শুধু মেসেজ পড়ে রাখবে, অটো পাঠাবে না",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = autoReplyAllowedInput,
                            onCheckedChange = { autoReplyAllowedInput = it },
                            colors = SwitchDefaults.colors(checkedTrackColor = PriyaEmerald),
                            modifier = Modifier.testTag("contact_profile_autoreply_switch")
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmedName = contactNameInput.trim()
                        if (trimmedName.isNotEmpty()) {
                            onUpsertContactProfile(
                                ContactReplyProfile(
                                    id = editingProfileId ?: UUID.randomUUID().toString(),
                                    contactNameOrKeyword = trimmedName,
                                    relation = selectedRelation,
                                    customToneNote = customToneInput.trim(),
                                    sampleUserPhrases = samplePhrasesInput.trim(),
                                    autoReplyAllowed = autoReplyAllowedInput
                                )
                            )
                            showContactDialog = false
                        }
                    },
                    enabled = contactNameInput.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PriyaTeal,
                        contentColor = MidnightVoid
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("confirm_contact_profile_button")
                ) {
                    Text("সেভ করুন")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showContactDialog = false },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("বাতিল", color = PriyaAmber)
                }
            }
        )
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
                    text = "WhatsApp ও Messenger-এ কে মেসেজ দিয়েছে, তার সাথে আপনার সম্পর্ক ও কথা বলার ধরন বুঝে প্রিয়া আপনার মতো করে নির্ভুল উত্তর পাঠাবে।",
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

        // Gallery Video & Photo Auto-Reply Vault Card
        item {
            val savedVideos = remember(autoReplyMediaPool) {
                autoReplyMediaPool.filter { it.type == AutoReplyMediaType.VIDEO }
            }
            val savedPhotos = remember(autoReplyMediaPool) {
                autoReplyMediaPool.filter { it.type == AutoReplyMediaType.PHOTO }
            }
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
                            imageVector = Icons.Filled.VideoLibrary,
                            contentDescription = null,
                            tint = PriyaAmber,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "গ্যালারি ভিডিও ও ছবি অটো-রিপ্লাই",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Messenger বা WhatsApp-এ কেউ 'ভিডিও দাও', 'গ্যালারি থেকে একটি ভিডিও দাও' বা 'ছবি/ফটো দাও' লিখলেই প্রিয়া স্বয়ংক্রিয়ভাবে গ্যালারি থেকে ভিডিও বা ছবি পাঠিয়ে দেবে।",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "'ভিডিও দাও' বললে অটো ভিডিও",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary
                            )
                            Text(
                                text = "জমা আছে: ${savedVideos.size}টি ভিডিও (গ্যালারি ভল্ট)",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (savedVideos.isEmpty()) PriyaAmber else PriyaEmerald
                            )
                        }
                        Switch(
                            checked = settings.autoSendGalleryVideoOnRequest,
                            onCheckedChange = onToggleAutoSendVideo,
                            colors = SwitchDefaults.colors(checkedTrackColor = PriyaTeal),
                            modifier = Modifier.testTag("auto_send_video_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "'ছবি/ফটো দাও' বললে অটো ছবি",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary
                            )
                            Text(
                                text = "জমা আছে: ${savedPhotos.size}টি ছবি (গ্যালারি ভল্ট)",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (savedPhotos.isEmpty()) PriyaAmber else PriyaEmerald
                            )
                        }
                        Switch(
                            checked = settings.autoSendGalleryPhotoOnRequest,
                            onCheckedChange = onToggleAutoSendPhoto,
                            colors = SwitchDefaults.colors(checkedTrackColor = PriyaTeal),
                            modifier = Modifier.testTag("auto_send_photo_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                videoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("add_autoreply_videos_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VideoLibrary,
                                contentDescription = "গ্যালারি থেকে ভিডিও যোগ করুন",
                                tint = PriyaAmber,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "ভিডিও যোগ",
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("add_autoreply_photos_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PhotoLibrary,
                                contentDescription = "গ্যালারি থেকে ছবি যোগ করুন",
                                tint = PriyaSky,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "ছবি যোগ",
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (autoReplyMediaPool.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            autoReplyMediaPool.take(6).forEach { mediaItem ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MidnightSurfaceVariant,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (mediaItem.type == AutoReplyMediaType.VIDEO) {
                                                Icons.Filled.VideoLibrary
                                            } else {
                                                Icons.Filled.PhotoLibrary
                                            },
                                            contentDescription = mediaItem.type.labelBn,
                                            tint = if (mediaItem.type == AutoReplyMediaType.VIDEO) PriyaAmber else PriyaSky,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "${mediaItem.type.labelBn}: ${mediaItem.fileName}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = { onDeleteGalleryMedia(mediaItem) },
                                            modifier = Modifier.testTag("delete_gallery_media_${mediaItem.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Delete,
                                                contentDescription = "মিডিয়া মুছুন",
                                                tint = PriyaRose
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "টিপস: উপরের বাটন চেপে আপনার পছন্দের কিছু ভিডিও ও ছবি যোগ করে রাখলে ব্যাকগ্রাউন্ড থেকেই সাথে সাথে পাঠানো যাবে।",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        // User Style DNA & Anti-Hallucination Guard Card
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
                            imageVector = Icons.Filled.Psychology,
                            contentDescription = null,
                            tint = PriyaTeal,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "আমার কথা বলার ধরন ও সুরক্ষা (Style DNA)",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "আপনার সাধারণ কথা বলার নমুনা দিলে প্রিয়া একদম আপনার মতো ভাষায় উত্তর দেবে, বানিয়ে কোনো উল্টাপাল্টা কথা বলবে না।",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = userStyleSampleDraft,
                        onValueChange = { userStyleSampleDraft = it },
                        label = { Text("আমি সাধারণত যেভাবে কথা বলি") },
                        placeholder = {
                            Text(
                                "যেমন: হ্যাঁ ভালো আছি, একটু বাইরে আছি পরে কল দিচ্ছি / তুই কেমন আছিস রে?",
                                color = TextSecondary
                            )
                        },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PriyaTeal,
                            unfocusedBorderColor = MidnightOutline,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("user_style_dna_input")
                    )

                    Spacer(modifier = Modifier.height(12.dp))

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
                                imageVector = Icons.Filled.Shield,
                                contentDescription = null,
                                tint = PriyaEmerald,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "উল্টাপাল্টা কথা প্রতিরোধ গার্ড",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "না জানা তথ্য বানিয়ে বলবে না বা অপ্রাসঙ্গিক রোমান্টিক কথা মিশাবে না",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = strictGuardDraft,
                            onCheckedChange = { checked ->
                                strictGuardDraft = checked
                                onSaveUserStyleProfile(userStyleSampleDraft, checked)
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = PriyaEmerald),
                            modifier = Modifier.testTag("strict_reply_guard_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Button(
                            onClick = { onSaveUserStyleProfile(userStyleSampleDraft, strictGuardDraft) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PriyaTeal,
                                contentColor = MidnightVoid
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("save_user_style_dna_button")
                        ) {
                            Text("Style DNA সেভ করুন")
                        }
                    }
                }
            }
        }

        // Contact Relationship Profiles Card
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
                                imageVector = Icons.Filled.Person,
                                contentDescription = null,
                                tint = PriyaSky,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "কার সাথে কেমন কথা বলবো (${contactProfiles.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                        }
                        OutlinedButton(
                            onClick = { openContactDialog() },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("add_contact_profile_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                tint = PriyaTeal,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("যোগ করুন", color = PriyaTeal)
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "পরিবার, বন্ধু, বস বা বিশেষ কারও সাথে আপনি কোন টোনে (তুই/তুমি/আপনি) কথা বলেন তা সেভ করে রাখুন। ভয়েসেও প্রিয়াকে বলতে পারবেন।",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    if (contactProfiles.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MidnightSurfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "এখনও কোনো নির্দিষ্ট কন্টাক্ট সেভ করা হয়নি। প্রিয়া মেসেজের কথোপকথন ও আপনার Style DNA দেখে বুঝে উত্তর দেবে, অথবা 'যোগ করুন' চেপে নির্দিষ্ট প্রোফাইল সেট করুন।",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            contactProfiles.forEach { profile ->
                                ContactProfileRow(
                                    profile = profile,
                                    onEdit = { openContactDialog(existing = profile) },
                                    onDelete = { onDeleteContactProfile(profile.id) }
                                )
                            }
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
                            text = "Notification Access অন থাকলে নতুন মেসেজ এখানে লাইভ দেখা যাবে এবং প্রিয়া সম্পর্ক বুঝে আপনার মতো করে উত্তর দেবে।",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            }
        } else {
            items(capturedMessages, key = { it.id }) { msg ->
                val existingForSender = remember(contactProfiles, msg.sender) {
                    contactProfiles.firstOrNull { profile ->
                        msg.sender.contains(profile.contactNameOrKeyword, ignoreCase = true) ||
                            profile.contactNameOrKeyword.contains(msg.sender, ignoreCase = true)
                    }
                }
                CapturedMessageCard(
                    message = msg,
                    hasSavedProfile = existingForSender != null,
                    onConfigureContact = {
                        openContactDialog(
                            existing = existingForSender,
                            prefillSender = msg.sender
                        )
                    },
                    onSendAiReply = { onSendAiReply(msg) },
                    onSendManualReply = { text -> onSendManualReply(msg.id, text) },
                    onSendQuickVideo = { onSendQuickGalleryMedia(msg, AutoReplyMediaType.VIDEO) },
                    onSendQuickPhoto = { onSendQuickGalleryMedia(msg, AutoReplyMediaType.PHOTO) }
                )
            }
        }
    }
}

@Composable
private fun ContactProfileRow(
    profile: ContactReplyProfile,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MidnightSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MidnightOutline.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = profile.contactNameOrKeyword,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = PriyaSky.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = profile.relation.labelBn,
                            style = MaterialTheme.typography.labelSmall,
                            color = PriyaSky,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (profile.autoReplyAllowed) "অটো-রিপ্লাই চালু" else "শুধু ড্রাফট (অটো নয়)",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (profile.autoReplyAllowed) PriyaEmerald else PriyaAmber
                )
                if (profile.customToneNote.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "ধরন: ${profile.customToneNote}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (profile.sampleUserPhrases.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "নমুনা: \"${profile.sampleUserPhrases}\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(
                onClick = onEdit,
                modifier = Modifier.testTag("edit_contact_profile_${profile.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = "কন্টাক্ট এডিট করুন",
                    tint = PriyaSky
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_contact_profile_${profile.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = "কন্টাক্ট মুছুন",
                    tint = PriyaRose
                )
            }
        }
    }
}

@Composable
private fun CapturedMessageCard(
    message: CapturedMessage,
    hasSavedProfile: Boolean,
    onConfigureContact: () -> Unit,
    onSendAiReply: () -> Unit,
    onSendManualReply: (String) -> Unit,
    onSendQuickVideo: () -> Unit,
    onSendQuickPhoto: () -> Unit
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

            if (!message.matchedRelationLabel.isNullOrBlank() || message.threadContext.size > 1) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!message.matchedRelationLabel.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = PriyaEmerald.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "সম্পর্ক: ${message.matchedRelationLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = PriyaEmerald,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    if (message.threadContext.size > 1) {
                        Text(
                            text = "থ্রেড প্রেক্ষাপট: ${message.threadContext.size} লাইন",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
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

                TextButton(
                    onClick = onConfigureContact,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("set_sender_style_${message.id}")
                ) {
                    Text(
                        text = if (hasSavedProfile) "সম্পর্ক এডিট" else "ধরন সেট করুন",
                        style = MaterialTheme.typography.labelMedium,
                        color = PriyaSky
                    )
                }
            }

            if (!message.replyText.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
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
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onSendQuickVideo,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("quick_send_video_${message.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VideoLibrary,
                            contentDescription = "ভিডিও পাঠান",
                            tint = PriyaAmber,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "ভিডিও পাঠান",
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = onSendQuickPhoto,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("quick_send_photo_${message.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PhotoLibrary,
                            contentDescription = "ছবি পাঠান",
                            tint = PriyaSky,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "ছবি পাঠান",
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

