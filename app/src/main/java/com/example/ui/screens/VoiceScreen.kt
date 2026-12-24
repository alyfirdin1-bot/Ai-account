package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.data.AiSquadAgent
import com.example.data.ApiKeyStatus
import com.example.data.AppStateBus
import com.example.data.AssistantSettings
import com.example.data.BuiltInFreeAiModel
import com.example.data.FreeTierExternalModelCatalog
import com.example.data.FreeTierExternalModelPreset
import com.example.data.SavedAiApiKey
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ConversationEntry
import com.example.data.LiveVoiceState
import com.example.data.MessageRole
import com.example.data.PriyaAvatarOutfit
import com.example.data.PriyaBehaviorMode
import com.example.data.VoiceGateStatus
import com.example.device.PriyaSpeechAnnouncer
import com.example.ui.components.PriyaFullBodyCharacterStage
import com.example.ui.components.PriyaLiveCameraPreview
import com.example.ui.theme.MidnightCard
import com.example.ui.theme.MidnightOutline
import com.example.ui.theme.MidnightSurfaceVariant
import com.example.ui.theme.MidnightVoid
import com.example.ui.theme.PriyaAmber
import com.example.ui.theme.PriyaEmerald
import com.example.ui.theme.PriyaRose
import com.example.ui.theme.PriyaSky
import com.example.ui.theme.PriyaTeal
import com.example.ui.theme.PriyaTealDeep
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun VoiceScreen(
    settings: AssistantSettings,
    liveState: LiveVoiceState,
    voiceGateStatus: VoiceGateStatus,
    activeSquadSpeaker: AiSquadAgent?,
    conversations: List<ConversationEntry>,
    wakeWordServiceRunning: Boolean,
    wakeWordListening: Boolean,
    isTextBusy: Boolean,
    hasMicPermission: Boolean,
    hasCameraPermission: Boolean = false,
    onRequestMicPermission: () -> Unit,
    onRequestCameraPermission: () -> Unit = {},
    onToggleLiveVoice: () -> Unit,
    onSwitchSpeaker: (AiSquadAgent?) -> Unit,
    onSwitchBehaviorMode: (PriyaBehaviorMode, String) -> Unit = { _, _ -> },
    onSendTextCommand: (String, Bitmap?) -> Unit,
    onClearConversations: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenVoiceLockSetup: () -> Unit,
    onSendMediaUri: (Uri, String) -> Unit = { _, _ -> },
    onLiveCameraFrame: (Bitmap) -> Unit = {},
    onSelectOutfit: (PriyaAvatarOutfit) -> Unit = {},
    onOpenAvatarStudio: () -> Unit = {},
    savedAiKeys: List<SavedAiApiKey> = emptyList(),
    onSelectBuiltInFreeModel: (BuiltInFreeAiModel) -> Unit = {},
    onToggleAlwaysLiveWebSearch: (Boolean) -> Unit = {},
    onSelectCustomAiKey: (String) -> Unit = {},
    onActivateExternalPreset: (FreeTierExternalModelPreset) -> Boolean = { false },
    onOpenAiModelHub: () -> Unit = {},
    onOpenLiveMonitor2D: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var inputText by remember { mutableStateOf("") }
    var liveCameraActive by remember { mutableStateOf(false) }
    var pendingEnableCameraAfterPerm by remember { mutableStateOf(false) }
    var useFrontCamera by remember { mutableStateOf(false) }
    var latestCameraFrame by remember { mutableStateOf<Bitmap?>(null) }
    var showCustomBehaviorDialog by remember { mutableStateOf(false) }
    var showFullBodyPreviewDialog by remember { mutableStateOf(false) }
    var showAiModelSwitcherDialog by remember { mutableStateOf(false) }
    var customBehaviorInput by remember(settings.customBehaviorPrompt) {
        mutableStateOf(settings.customBehaviorPrompt)
    }

    val listState = rememberLazyListState()
    val context = LocalContext.current
    val speechAnnouncer = remember { PriyaSpeechAnnouncer(context) }
    var lastSpokenId by remember { mutableStateOf<String?>(null) }
    val priyaSpeechLevel by AppStateBus.priyaSpeechLevel.collectAsStateWithLifecycle()
    val isTtsSpeaking by AppStateBus.isTtsSpeaking.collectAsStateWithLifecycle()

    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val caption = inputText.trim()
            inputText = ""
            onSendMediaUri(uri, caption)
        }
    }

    LaunchedEffect(hasCameraPermission) {
        if (hasCameraPermission && pendingEnableCameraAfterPerm) {
            pendingEnableCameraAfterPerm = false
            liveCameraActive = true
        }
    }

    LaunchedEffect(conversations.size, conversations.lastOrNull()?.text, isTextBusy, liveState) {
        if (conversations.isNotEmpty()) {
            listState.animateScrollToItem(conversations.lastIndex)
            val last = conversations.last()
            val canSpeakTts = !isTextBusy &&
                (liveState is LiveVoiceState.Idle || liveState is LiveVoiceState.Error)
            if (canSpeakTts && last.role == MessageRole.PRIYA && last.id != lastSpokenId && last.text.isNotBlank()) {
                lastSpokenId = last.id
                speechAnnouncer.speak(last.text)
            }
        }
    }

    if (showCustomBehaviorDialog) {
        AlertDialog(
            onDismissRequest = { showCustomBehaviorDialog = false },
            containerColor = MidnightCard,
            title = {
                Text(
                    text = "প্রিয়ার কাস্টম আচরণ সেট করুন",
                    color = TextPrimary,
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "আপনি প্রিয়াকে যেমন আচরণ করতে বলবেন (যেমন: সেরা বন্ধুর মতো তুই করে কথা বলো, কিংবা কোনো নির্দিষ্ট আবেগ), সে স্থায়ীভাবে সেই আচরণেই থাকবে।",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    OutlinedTextField(
                        value = customBehaviorInput,
                        onValueChange = { customBehaviorInput = it },
                        placeholder = {
                            Text("যেমন: একদম কাছের বন্ধুর মতো মজা করে কথা বলো", color = TextSecondary)
                        },
                        minLines = 2,
                        maxLines = 4,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PriyaTeal,
                            unfocusedBorderColor = MidnightOutline,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_behavior_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = customBehaviorInput.trim()
                        if (clean.isNotEmpty()) {
                            onSwitchBehaviorMode(PriyaBehaviorMode.CUSTOM, clean)
                        }
                        showCustomBehaviorDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PriyaTeal, contentColor = MidnightVoid),
                    modifier = Modifier.testTag("save_custom_behavior_button")
                ) {
                    Text("সুইচ ও সেভ করুন")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomBehaviorDialog = false }) {
                    Text("বাতিল", color = TextSecondary)
                }
            }
        )
    }

    if (showFullBodyPreviewDialog) {
        Dialog(onDismissRequest = { showFullBodyPreviewDialog = false }) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MidnightCard,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, PriyaTeal.copy(alpha = 0.5f), RoundedCornerShape(24.dp))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "প্রিয়া AI",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                            Text(
                                text = settings.behaviorMode.shortBadgeBn,
                                style = MaterialTheme.typography.labelMedium,
                                color = PriyaTeal
                            )
                        }
                        IconButton(onClick = { showFullBodyPreviewDialog = false }) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "বন্ধ করুন",
                                tint = TextPrimary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    PriyaFullBodyCharacterStage(
                        liveState = liveState,
                        behaviorMode = settings.behaviorMode,
                        avatarOutfit = settings.avatarOutfit,
                        customOutfit1Path = settings.customOutfit1Path,
                        customOutfit2Path = settings.customOutfit2Path,
                        enableIdleAnimation = settings.avatarHomeAnimEnabled,
                        speechLevel = priyaSpeechLevel,
                        isTtsSpeaking = isTtsSpeaking,
                        onClick = { showFullBodyPreviewDialog = false },
                        showExpressionTag = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(400.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val quickOutfits = buildList {
                            add(PriyaAvatarOutfit.CLASSIC)
                            add(PriyaAvatarOutfit.KITCHEN_APRON)
                            add(PriyaAvatarOutfit.COZY_CARDIGAN)
                            add(PriyaAvatarOutfit.SKETCH_APRON)
                            add(PriyaAvatarOutfit.SKETCH_CARDIGAN)
                            if (settings.customOutfit1Path.isNotBlank()) add(PriyaAvatarOutfit.CUSTOM_1)
                            if (settings.customOutfit2Path.isNotBlank()) add(PriyaAvatarOutfit.CUSTOM_2)
                        }
                        quickOutfits.forEach { outfit ->
                            FilterChip(
                                selected = settings.avatarOutfit == outfit,
                                onClick = { onSelectOutfit(outfit) },
                                label = { Text(outfit.shortBadgeBn, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PriyaTeal,
                                    selectedLabelColor = MidnightVoid,
                                    containerColor = MidnightSurfaceVariant,
                                    labelColor = TextPrimary
                                ),
                                modifier = Modifier.testTag("dialog_outfit_chip_${outfit.id}")
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                AppStateBus.triggerPreviewSpeech(4_000L)
                                speechAnnouncer.speak("হ্যালো! দেখো যেকোনো এনিমেশন পোশাকেই কথা বলার সময় আমার চোখ, মুখ আর হাত সব সুন্দরভাবে নড়ছে!", flushCurrent = true)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = PriyaTeal, contentColor = MidnightVoid),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("dialog_test_motion_button")
                        ) {
                            Text("নড়াচড়া টেস্ট")
                        }

                        OutlinedButton(
                            onClick = {
                                showFullBodyPreviewDialog = false
                                onOpenAvatarStudio()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("dialog_open_avatar_studio_button")
                        ) {
                            Text("পোশাক স্টুডিও", color = TextPrimary)
                        }
                    }
                }
            }
        }
    }

    if (showAiModelSwitcherDialog) {
        FreeAiModelSwitcherDialog(
            settings = settings,
            savedAiKeys = savedAiKeys,
            onDismiss = { showAiModelSwitcherDialog = false },
            onSelectBuiltInFreeModel = {
                onSelectBuiltInFreeModel(it)
                showAiModelSwitcherDialog = false
            },
            onToggleAlwaysLiveWebSearch = onToggleAlwaysLiveWebSearch,
            onSelectCustomAiKey = {
                onSelectCustomAiKey(it)
                showAiModelSwitcherDialog = false
            },
            onActivateExternalPreset = { preset ->
                val ok = onActivateExternalPreset(preset)
                showAiModelSwitcherDialog = false
                if (!ok) {
                    onOpenAiModelHub()
                }
            },
            onOpenAiModelHub = {
                showAiModelSwitcherDialog = false
                onOpenAiModelHub()
            }
        )
    }

    val quickCommands = remember {
        listOf(
            "বন্ধুর মতো কথা বলো",
            "স্ত্রীর মতো আবেগে কথা বলো",
            "ইউটিউবে বাংলা গান সার্চ করো",
            "স্ক্রিনে কী আছে দেখো",
            "ফ্ল্যাশলাইট জ্বালাও",
            "সাম্প্রতিক মেসেজ পড়ো"
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
        ) {
            // Top Status Pill Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MidnightSurfaceVariant,
                    modifier = Modifier
                        .clickable { onOpenSettings() }
                        .testTag("voice_badge_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.GraphicEq,
                            contentDescription = "সক্রিয় কণ্ঠস্বর",
                            tint = PriyaTeal,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "কণ্ঠ: ${settings.voice.id}",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (settings.ownerVoiceLockEnabled && settings.ownerVoiceprint != null) {
                        PriyaEmerald.copy(alpha = 0.16f)
                    } else {
                        MidnightSurfaceVariant
                    },
                    modifier = Modifier
                        .clickable { onOpenVoiceLockSetup() }
                        .testTag("voice_lock_badge_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VerifiedUser,
                            contentDescription = "ভয়েস লক স্ট্যাটাস",
                            tint = if (settings.ownerVoiceLockEnabled && settings.ownerVoiceprint != null) PriyaEmerald else TextSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (settings.ownerVoiceLockEnabled && settings.ownerVoiceprint != null) "ভয়েস লক" else "সেট লক",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (settings.ownerVoiceLockEnabled && settings.ownerVoiceprint != null) PriyaEmerald else TextSecondary
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (wakeWordListening) PriyaTealDeep.copy(alpha = 0.35f) else MidnightSurfaceVariant
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        wakeWordListening -> PriyaTeal
                                        wakeWordServiceRunning -> PriyaAmber
                                        else -> TextSecondary
                                    }
                                )
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = when {
                                wakeWordListening -> "\"${settings.wakeWordPhrase}\" শুনছে"
                                wakeWordServiceRunning -> "সক্রিয়"
                                else -> "অফ"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Live Camera Preview OR Full Hero Acoustic Orb
            if (liveCameraActive && hasCameraPermission) {
                CompactLiveVoiceBar(
                    liveState = liveState,
                    hasMicPermission = hasMicPermission,
                    onMicClick = {
                        if (!hasMicPermission) onRequestMicPermission() else onToggleLiveVoice()
                    }
                )
                Spacer(modifier = Modifier.height(8.dp))
                PriyaLiveCameraPreview(
                    useFrontCamera = useFrontCamera,
                    onToggleFacing = { useFrontCamera = !useFrontCamera },
                    onClose = {
                        liveCameraActive = false
                        latestCameraFrame = null
                    },
                    onFrameCaptured = { frame ->
                        latestCameraFrame = frame
                        onLiveCameraFrame(frame)
                    },
                    onAskPriyaNow = {
                        val frame = latestCameraFrame
                        if (frame != null && !isTextBusy) {
                            onSendTextCommand(
                                inputText.trim().ifEmpty { "আমার লাইভ ক্যামেরায় এখন কী দেখছ তা স্পষ্ট করে বলো" },
                                frame
                            )
                            inputText = ""
                        }
                    }
                )
            } else {
                LiveVoiceHeroCard(
                    settings = settings,
                    liveState = liveState,
                    speechLevel = priyaSpeechLevel,
                    isTtsSpeaking = isTtsSpeaking,
                    voiceGateStatus = voiceGateStatus,
                    hasMicPermission = hasMicPermission,
                    onOrbClick = {
                        if (!hasMicPermission) onRequestMicPermission() else onToggleLiveVoice()
                    },
                    onFullBodyClick = { showFullBodyPreviewDialog = true },
                    onCycleOutfit = {
                        val next = when (settings.avatarOutfit) {
                            PriyaAvatarOutfit.CLASSIC -> PriyaAvatarOutfit.KITCHEN_APRON
                            PriyaAvatarOutfit.KITCHEN_APRON -> PriyaAvatarOutfit.COZY_CARDIGAN
                            PriyaAvatarOutfit.COZY_CARDIGAN -> PriyaAvatarOutfit.SKETCH_APRON
                            PriyaAvatarOutfit.SKETCH_APRON -> PriyaAvatarOutfit.SKETCH_CARDIGAN
                            PriyaAvatarOutfit.SKETCH_CARDIGAN -> if (settings.customOutfit1Path.isNotBlank()) PriyaAvatarOutfit.CUSTOM_1 else PriyaAvatarOutfit.CLASSIC
                            PriyaAvatarOutfit.CUSTOM_1 -> if (settings.customOutfit2Path.isNotBlank()) PriyaAvatarOutfit.CUSTOM_2 else PriyaAvatarOutfit.CLASSIC
                            PriyaAvatarOutfit.CUSTOM_2 -> PriyaAvatarOutfit.CLASSIC
                        }
                        onSelectOutfit(next)
                    }
                )

                Spacer(modifier = Modifier.height(6.dp))

                // Instant Anime Character Switcher Bar on Voice Screen
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = PriyaTeal.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "এনিমে:",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = PriyaTeal,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp)
                        )
                    }

                    val allOutfits = buildList {
                        add(PriyaAvatarOutfit.CLASSIC)
                        add(PriyaAvatarOutfit.KITCHEN_APRON)
                        add(PriyaAvatarOutfit.COZY_CARDIGAN)
                        add(PriyaAvatarOutfit.SKETCH_APRON)
                        add(PriyaAvatarOutfit.SKETCH_CARDIGAN)
                        if (settings.customOutfit1Path.isNotBlank()) add(PriyaAvatarOutfit.CUSTOM_1)
                        if (settings.customOutfit2Path.isNotBlank()) add(PriyaAvatarOutfit.CUSTOM_2)
                    }

                    allOutfits.forEach { outfit ->
                        val isSelected = settings.avatarOutfit == outfit
                        FilterChip(
                            selected = isSelected,
                            onClick = { onSelectOutfit(outfit) },
                            label = {
                                Text(
                                    text = outfit.shortBadgeBn,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PriyaTeal,
                                selectedLabelColor = MidnightVoid,
                                containerColor = MidnightSurfaceVariant,
                                labelColor = TextPrimary
                            ),
                            modifier = Modifier.testTag("voice_screen_outfit_${outfit.id}")
                        )
                    }

                    AssistChip(
                        onClick = {
                            AppStateBus.triggerPreviewSpeech(4_000L)
                            speechAnnouncer.speak("হ্যালো! দেখো যেকোনো এনিমেশন পোশাকেই কথা বলার সময় আমার চোখ, মুখ আর হাত সব সুন্দরভাবে নড়ছে!", flushCurrent = true)
                        },
                        label = {
                            Text(
                                text = "🎬 নড়াচড়া টেস্ট",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = PriyaAmber.copy(alpha = 0.18f),
                            labelColor = PriyaAmber
                        ),
                        modifier = Modifier.testTag("voice_test_character_motion_chip")
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Sticky Behavior Mode + Live Speaker Switcher Bar
            BehaviorAndSpeakerBar(
                activeBehaviorMode = settings.behaviorMode,
                customBehaviorPrompt = settings.customBehaviorPrompt,
                activeSquadSpeaker = activeSquadSpeaker,
                onSelectBehaviorMode = { mode ->
                    if (mode == PriyaBehaviorMode.CUSTOM) {
                        showCustomBehaviorDialog = true
                    } else {
                        onSwitchBehaviorMode(mode, "")
                    }
                },
                onSwitchSpeaker = onSwitchSpeaker
            )

            Spacer(modifier = Modifier.height(6.dp))

            FreeAiModelSwitcherBar(
                settings = settings,
                savedAiKeys = savedAiKeys,
                onSelectBuiltInFreeModel = onSelectBuiltInFreeModel,
                onSelectCustomAiKey = onSelectCustomAiKey,
                onOpenFullSwitcher = { showAiModelSwitcherDialog = true }
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Quick Voice Command & Studio Suggestions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AssistChip(
                    onClick = onOpenAvatarStudio,
                    label = {
                        Text(
                            text = "পোশাক ও হোম স্টুডিও",
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Checkroom,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = PriyaTeal
                        )
                    },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = MidnightCard,
                        labelColor = PriyaTeal
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("voice_open_avatar_studio_chip")
                )
                AssistChip(
                    onClick = onOpenLiveMonitor2D,
                    label = {
                        Text(
                            text = "লাইভ মনিটর + 2D",
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.PlayCircleFilled,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = PriyaAmber
                        )
                    },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = MidnightCard,
                        labelColor = PriyaAmber
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("voice_open_live_monitor_2d_chip")
                )
                quickCommands.forEachIndexed { idx, cmd ->
                    AssistChip(
                        onClick = { onSendTextCommand(cmd, if (liveCameraActive) latestCameraFrame else null) },
                        label = {
                            Text(
                                text = cmd,
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                                tint = PriyaAmber
                            )
                        },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = MidnightCard,
                            labelColor = TextPrimary
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("quick_cmd_$idx")
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Conversation Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "লাইভ কথোপকথন ও কমান্ড",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                if (conversations.isNotEmpty()) {
                    IconButton(
                        onClick = onClearConversations,
                        modifier = Modifier.testTag("clear_chat_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteSweep,
                            contentDescription = "কথোপকথন মুছুন",
                            tint = TextSecondary
                        )
                    }
                }
            }

            // Conversation Feed
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (conversations.isEmpty()) {
                    item {
                        EmptyConversationHint(
                            wakePhrase = settings.wakeWordPhrase,
                            behaviorLabel = settings.behaviorMode.labelBn
                        )
                    }
                } else {
                    items(conversations, key = { it.id }) { entry ->
                        ConversationBubble(entry = entry)
                    }
                }
            }

            // Text + Media + Live Camera Command Input Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = {
                        galleryPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                        )
                    },
                    enabled = !isTextBusy,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("attach_gallery_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.PhotoLibrary,
                        contentDescription = "গ্যালারি থেকে ছবি বা ভিডিও পাঠান",
                        tint = if (isTextBusy) TextSecondary else PriyaTeal
                    )
                }

                IconButton(
                    onClick = {
                        if (!hasCameraPermission) {
                            pendingEnableCameraAfterPerm = true
                            onRequestCameraPermission()
                        } else {
                            liveCameraActive = !liveCameraActive
                            if (!liveCameraActive) latestCameraFrame = null
                        }
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("toggle_live_camera_button")
                ) {
                    Icon(
                        imageVector = if (liveCameraActive) Icons.Filled.VideocamOff else Icons.Filled.Videocam,
                        contentDescription = if (liveCameraActive) "লাইভ ক্যামেরা বন্ধ করুন" else "লাইভ ক্যামেরা চালু করুন",
                        tint = if (liveCameraActive) PriyaRose else PriyaAmber
                    )
                }

                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = {
                        Text(
                            text = if (liveCameraActive) "ক্যামেরা নিয়ে প্রিয়াকে লিখুন..." else "প্রিয়াকে বাংলায় লিখুন...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MidnightCard,
                        unfocusedContainerColor = MidnightCard,
                        focusedBorderColor = PriyaTeal,
                        unfocusedBorderColor = MidnightOutline,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if ((inputText.isNotBlank() || (liveCameraActive && latestCameraFrame != null)) && !isTextBusy) {
                                onSendTextCommand(inputText, if (liveCameraActive) latestCameraFrame else null)
                                inputText = ""
                            }
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("command_text_input")
                )

                val canSend = !isTextBusy && (inputText.isNotBlank() || (liveCameraActive && latestCameraFrame != null))
                Surface(
                    shape = CircleShape,
                    color = if (canSend) PriyaTeal else MidnightSurfaceVariant,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(enabled = canSend) {
                            onSendTextCommand(inputText, if (liveCameraActive) latestCameraFrame else null)
                            inputText = ""
                        }
                        .testTag("send_command_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "কমান্ড পাঠান",
                            tint = if (canSend) MidnightVoid else TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactLiveVoiceBar(
    liveState: LiveVoiceState,
    hasMicPermission: Boolean,
    onMicClick: () -> Unit
) {
    val isLive = liveState !is LiveVoiceState.Idle && liveState !is LiveVoiceState.Error
    val statusText = when (liveState) {
        LiveVoiceState.Idle -> if (hasMicPermission) "লাইভ কথা বলতে ট্যাপ করুন (ক্যামেরা প্রিয়া দেখবে)" else "মাইক পারমিশন দিন"
        LiveVoiceState.Connecting -> "Gemini Live কানেক্ট হচ্ছে..."
        LiveVoiceState.Listening -> "প্রিয়া শুনছে ও লাইভ ক্যামেরা দেখছে..."
        LiveVoiceState.Speaking -> "প্রিয়া উত্তর দিচ্ছে..."
        is LiveVoiceState.ProcessingTool -> liveState.toolLabelBn
        is LiveVoiceState.Error -> liveState.message
    }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MidnightCard,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, if (isLive) PriyaTeal else MidnightOutline, RoundedCornerShape(18.dp))
            .clickable { onMicClick() }
            .testTag("compact_live_voice_bar")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = if (isLive) PriyaRose else PriyaTeal,
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isLive) Icons.Filled.Stop else Icons.Filled.Mic,
                        contentDescription = if (isLive) "ভয়েস বন্ধ করুন" else "ভয়েস চালু করুন",
                        tint = MidnightVoid,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelLarge,
                color = if (liveState is LiveVoiceState.Error) PriyaRose else TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun LiveVoiceHeroCard(
    settings: AssistantSettings,
    liveState: LiveVoiceState,
    speechLevel: Float,
    isTtsSpeaking: Boolean,
    voiceGateStatus: VoiceGateStatus,
    hasMicPermission: Boolean,
    onOrbClick: () -> Unit,
    onFullBodyClick: () -> Unit,
    onCycleOutfit: () -> Unit = {}
) {
    val isSpeakingActive = (liveState is LiveVoiceState.Speaking) || isTtsSpeaking || (speechLevel > 0.05f)
    val isLive = (liveState !is LiveVoiceState.Idle && liveState !is LiveVoiceState.Error) || isTtsSpeaking
    val infiniteTransition = rememberInfiniteTransition(label = "orb_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isLive) 950 else 2100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    val statusTitle = when {
        isTtsSpeaking && liveState !is LiveVoiceState.Speaking -> "প্রিয়া মুখে উত্তর বলছে..."
        liveState is LiveVoiceState.Idle -> if (hasMicPermission) "কথা বলতে ট্যাপ করুন" else "মাইক্রোফোন পারমিশন দিন"
        liveState is LiveVoiceState.Connecting -> "Gemini Live কানেক্ট হচ্ছে..."
        liveState is LiveVoiceState.Listening -> "প্রিয়া শুনছে... বলুন"
        liveState is LiveVoiceState.Speaking -> "প্রিয়া উত্তর দিচ্ছে (কথা বললে থামবে)"
        liveState is LiveVoiceState.ProcessingTool -> "কাজ চলছে: ${liveState.toolLabelBn}"
        liveState is LiveVoiceState.Error -> liveState.message
        else -> "কথা বলতে ট্যাপ করুন"
    }

    val accentColor = when {
        isSpeakingActive -> PriyaAmber
        liveState is LiveVoiceState.Listening -> PriyaTeal
        liveState is LiveVoiceState.Connecting -> PriyaSky
        liveState is LiveVoiceState.ProcessingTool -> PriyaSky
        liveState is LiveVoiceState.Error -> PriyaRose
        else -> PriyaTeal
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(250.dp)
            .clip(RoundedCornerShape(24.dp))
            .border(1.dp, accentColor.copy(alpha = 0.38f), RoundedCornerShape(24.dp))
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_priya_hero_orb_1796737999697),
            contentDescription = stringResource(R.string.hero_orb_desc),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            MidnightVoid.copy(alpha = 0.55f),
                            MidnightVoid.copy(alpha = 0.88f)
                        )
                    )
                )
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Left: Full-Body Animated Priya Portrait (lip-sync, blinking, mood blush, uncropped)
            PriyaFullBodyCharacterStage(
                liveState = liveState,
                behaviorMode = settings.behaviorMode,
                avatarOutfit = settings.avatarOutfit,
                customOutfit1Path = settings.customOutfit1Path,
                customOutfit2Path = settings.customOutfit2Path,
                enableIdleAnimation = settings.avatarHomeAnimEnabled,
                speechLevel = speechLevel,
                isTtsSpeaking = isTtsSpeaking,
                onClick = onCycleOutfit,
                modifier = Modifier
                    .width(158.dp)
                    .fillMaxHeight()
            )

            // Right: Live Voice Pulse Control & Status
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = accentColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "প্রিয়া • ${settings.behaviorMode.shortBadgeBn}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(76.dp)
                        .clickable { onOrbClick() }
                        .testTag("live_mic_button")
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val baseR = size.minDimension / 2.3f
                        drawCircle(
                            color = accentColor.copy(alpha = if (isLive) 0.42f else 0.22f),
                            radius = baseR * pulseScale,
                            style = Stroke(width = 3.dp.toPx())
                        )
                        if (isLive) {
                            drawCircle(
                                color = PriyaAmber.copy(alpha = 0.28f),
                                radius = baseR * (pulseScale + 0.14f),
                                style = Stroke(width = 2.dp.toPx())
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = if (isLive) PriyaRose else PriyaTeal,
                        shadowElevation = 8.dp,
                        modifier = Modifier.size(56.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = when {
                                    !hasMicPermission -> Icons.Filled.MicOff
                                    isLive -> Icons.Filled.Stop
                                    else -> Icons.Filled.Mic
                                },
                                contentDescription = if (isLive) "লাইভ সেশন থামান" else "লাইভ ভয়েস শুরু করুন",
                                tint = MidnightVoid,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = statusTitle,
                    style = if (liveState is LiveVoiceState.Error) MaterialTheme.typography.bodySmall else MaterialTheme.typography.titleSmall,
                    color = if (liveState is LiveVoiceState.Error) PriyaRose else TextPrimary,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                AnimatedVisibility(visible = isLive) {
                    val hasProfile = settings.ownerVoiceprint != null
                    val lockActive = settings.ownerVoiceLockEnabled || hasProfile
                    val enrolledRating = settings.ownerVoiceprint?.benchmarkRatingPercent ?: settings.voiceMatchThresholdPercent
                    val (gateText, gateColor) = when {
                        lockActive && voiceGateStatus.isOwnerMatched ->
                            "✓ কণ্ঠ মিলেছে (${voiceGateStatus.similarityPercent}%)" to PriyaEmerald
                        lockActive && voiceGateStatus.similarityPercent in 1 until enrolledRating ->
                            "⊘ কণ্ঠ ${voiceGateStatus.similarityPercent}% ($enrolledRating%-এর নিচে)" to PriyaRose
                        voiceGateStatus.isNoiseBlocked ->
                            "⊘ ব্যাকগ্রাউন্ড নয়েজ ফিল্টার হয়েছে" to PriyaAmber
                        lockActive ->
                            "ভয়েস লক চালু ($enrolledRating%+)" to PriyaTeal
                        else ->
                            "Barge-in সক্রিয় • কথা বলুন" to PriyaTeal
                    }
                    Text(
                        text = gateText,
                        style = MaterialTheme.typography.labelSmall,
                        color = gateColor,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 3.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ConversationBubble(entry: ConversationEntry) {
    when (entry.role) {
        MessageRole.TOOL -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MidnightSurfaceVariant,
                    modifier = Modifier.border(
                        1.dp,
                        PriyaAmber.copy(alpha = 0.4f),
                        RoundedCornerShape(16.dp)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Build,
                            contentDescription = null,
                            tint = PriyaAmber,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = entry.text,
                            style = MaterialTheme.typography.labelMedium,
                            color = PriyaAmber
                        )
                    }
                }
            }
        }

        MessageRole.USER -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp),
                    color = PriyaTealDeep,
                    modifier = Modifier.widthIn(max = 300.dp)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        entry.mediaBitmap?.let { bmp ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 170.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            ) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = if (entry.isVideoMedia) "পাঠানো ভিডিও" else "পাঠানো ছবি",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (entry.isVideoMedia) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MidnightVoid.copy(alpha = 0.72f),
                                        modifier = Modifier
                                            .align(Alignment.Center)
                                            .padding(4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.PlayCircleFilled,
                                                contentDescription = "ভিডিও",
                                                tint = PriyaAmber,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "ভিডিও",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextPrimary
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                        if (entry.text.isNotBlank()) {
                            Text(
                                text = entry.text,
                                style = MaterialTheme.typography.bodyLarge,
                                color = TextPrimary,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }

        MessageRole.PRIYA -> {
            val name = entry.speakerName ?: "প্রিয়া"
            val color = entry.speakerColorHex?.let { Color(it) } ?: PriyaTeal
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp),
                    color = MidnightCard,
                    modifier = Modifier
                        .widthIn(max = 310.dp)
                        .border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp))
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = color
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = entry.text,
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BehaviorAndSpeakerBar(
    activeBehaviorMode: PriyaBehaviorMode,
    customBehaviorPrompt: String,
    activeSquadSpeaker: AiSquadAgent?,
    onSelectBehaviorMode: (PriyaBehaviorMode) -> Unit,
    onSwitchSpeaker: (AiSquadAgent?) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MidnightCard,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MidnightOutline, RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "আচরণ মোড (স্থায়ী):",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextSecondary,
                    modifier = Modifier.padding(start = 2.dp)
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = PriyaAmber.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = if (activeBehaviorMode == PriyaBehaviorMode.CUSTOM && customBehaviorPrompt.isNotBlank()) {
                            "✨ ${customBehaviorPrompt.take(22)}"
                        } else {
                            activeBehaviorMode.shortBadgeBn
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = PriyaAmber,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PriyaBehaviorMode.entries.forEach { mode ->
                    val selected = activeBehaviorMode == mode
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectBehaviorMode(mode) },
                        label = { Text(mode.shortBadgeBn, style = MaterialTheme.typography.labelMedium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PriyaAmber,
                            selectedLabelColor = MidnightVoid,
                            containerColor = MidnightSurfaceVariant,
                            labelColor = TextPrimary
                        ),
                        modifier = Modifier.testTag("behavior_chip_${mode.id}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "স্পিকার:",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    modifier = Modifier.padding(end = 2.dp)
                )
                FilterChip(
                    selected = activeSquadSpeaker == null,
                    onClick = { onSwitchSpeaker(null) },
                    label = { Text("প্রিয়া 👑", style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = PriyaTeal,
                        selectedLabelColor = MidnightVoid,
                        containerColor = MidnightSurfaceVariant,
                        labelColor = TextPrimary
                    ),
                    modifier = Modifier.testTag("speaker_chip_priya")
                )

                AiSquadAgent.entries.forEach { agent ->
                    val selected = activeSquadSpeaker == agent
                    FilterChip(
                        selected = selected,
                        onClick = { onSwitchSpeaker(agent) },
                        label = { Text(agent.nameBn, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = agent.composeColor,
                            selectedLabelColor = MidnightVoid,
                            containerColor = MidnightSurfaceVariant,
                            labelColor = TextPrimary
                        ),
                        modifier = Modifier.testTag("speaker_chip_${agent.id}")
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyConversationHint(
    wakePhrase: String,
    behaviorLabel: String
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MidnightCard,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MidnightOutline, RoundedCornerShape(20.dp))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Filled.AutoAwesome,
                contentDescription = null,
                tint = PriyaTeal,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "প্রিয়া ($behaviorLabel) আপনার সাথে কথা বলতে প্রস্তুত",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "মাইক্রোফোনে কথা বলুন, নিচে থেকে ছবি/ভিডিও বা লাইভ ক্যামেরা দেখান, অথবা \"$wakePhrase\" বলুন। যে আচরণে সুইচ করবেন, প্রিয়া তাতেই স্থির থাকবে।",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun FreeAiModelSwitcherBar(
    settings: AssistantSettings,
    savedAiKeys: List<SavedAiApiKey>,
    onSelectBuiltInFreeModel: (BuiltInFreeAiModel) -> Unit,
    onSelectCustomAiKey: (String) -> Unit,
    onOpenFullSwitcher: () -> Unit
) {
    val activeCustom = savedAiKeys.firstOrNull {
        it.id == settings.activeCustomAiKeyId && it.status == ApiKeyStatus.ACTIVE
    }
    val selectedBuiltIn = BuiltInFreeAiModel.fromId(settings.selectedBuiltInModelId)
    val activeVaultKeys = savedAiKeys.filter { it.status == ApiKeyStatus.ACTIVE }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = PriyaEmerald.copy(alpha = 0.16f),
            modifier = Modifier
                .clickable { onOpenFullSwitcher() }
                .testTag("voice_ai_model_switcher_badge")
        ) {
            Text(
                text = "🤖 ফ্রি AI:",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = PriyaEmerald,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
            )
        }

        BuiltInFreeAiModel.entries.forEach { model ->
            val isSelected = activeCustom == null && selectedBuiltIn == model
            FilterChip(
                selected = isSelected,
                onClick = { onSelectBuiltInFreeModel(model) },
                label = {
                    Text(
                        text = model.shortChipBn,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = PriyaEmerald,
                    selectedLabelColor = MidnightVoid,
                    containerColor = MidnightSurfaceVariant,
                    labelColor = TextPrimary
                ),
                modifier = Modifier.testTag("voice_model_chip_${model.id}")
            )
        }

        activeVaultKeys.forEach { vaultKey ->
            val isSelected = activeCustom?.id == vaultKey.id
            FilterChip(
                selected = isSelected,
                onClick = { onSelectCustomAiKey(vaultKey.id) },
                label = {
                    Text(
                        text = "${vaultKey.label} (${vaultKey.selectedModel.substringAfterLast("/")})",
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = PriyaSky,
                    selectedLabelColor = MidnightVoid,
                    containerColor = MidnightSurfaceVariant,
                    labelColor = PriyaSky
                ),
                modifier = Modifier.testTag("voice_vault_model_${vaultKey.id}")
            )
        }

        AssistChip(
            onClick = onOpenFullSwitcher,
            label = {
                Text(
                    text = "সব মডেল / ভল্ট (${BuiltInFreeAiModel.entries.size + FreeTierExternalModelCatalog.presets.size}+)",
                    style = MaterialTheme.typography.labelSmall
                )
            },
            colors = AssistChipDefaults.assistChipColors(
                containerColor = MidnightCard,
                labelColor = PriyaTeal
            ),
            modifier = Modifier.testTag("voice_open_all_models_chip")
        )
    }
}

@Composable
private fun FreeAiModelSwitcherDialog(
    settings: AssistantSettings,
    savedAiKeys: List<SavedAiApiKey>,
    onDismiss: () -> Unit,
    onSelectBuiltInFreeModel: (BuiltInFreeAiModel) -> Unit,
    onToggleAlwaysLiveWebSearch: (Boolean) -> Unit,
    onSelectCustomAiKey: (String) -> Unit,
    onActivateExternalPreset: (FreeTierExternalModelPreset) -> Unit,
    onOpenAiModelHub: () -> Unit
) {
    val activeCustom = savedAiKeys.firstOrNull {
        it.id == settings.activeCustomAiKeyId && it.status == ApiKeyStatus.ACTIVE
    }
    val selectedBuiltIn = BuiltInFreeAiModel.fromId(settings.selectedBuiltInModelId)
    val activeVaultKeys = savedAiKeys.filter { it.status == ApiKeyStatus.ACTIVE }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MidnightCard,
        title = {
            Text(
                text = "সব ফ্রি AI মডেল সুইচার",
                color = TextPrimary,
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (settings.alwaysLiveWebSearch) PriyaSky.copy(alpha = 0.14f) else MidnightVoid,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                if (settings.alwaysLiveWebSearch) PriyaSky.copy(alpha = 0.6f) else MidnightOutline,
                                RoundedCornerShape(12.dp)
                            )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "রিয়েল-টাইম Google ইন্টারনেট সার্চ",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (settings.alwaysLiveWebSearch) PriyaSky else TextPrimary
                                )
                                Text(
                                    text = "সব প্রশ্নে ইন্টারনেট থেকে সূত্রসহ সাম্প্রতিক তথ্য আনবে।",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            Switch(
                                checked = settings.alwaysLiveWebSearch,
                                onCheckedChange = onToggleAlwaysLiveWebSearch,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MidnightVoid,
                                    checkedTrackColor = PriyaSky
                                ),
                                modifier = Modifier.testTag("voice_live_web_search_switch")
                            )
                        }
                    }
                }

                item {
                    Text(
                        text = "১. বিল্ট-ইন ১০০% ফ্রি মডেল (Key ছাড়াই সাথে সাথে চলবে):",
                        style = MaterialTheme.typography.labelLarge,
                        color = PriyaEmerald
                    )
                }

                items(BuiltInFreeAiModel.entries) { model ->
                    val isSelected = activeCustom == null && selectedBuiltIn == model
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) PriyaEmerald.copy(alpha = 0.16f) else MidnightVoid,
                        onClick = { onSelectBuiltInFreeModel(model) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) PriyaEmerald else MidnightOutline,
                                shape = RoundedCornerShape(12.dp)
                            )
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = if (isSelected) "✅ ${model.displayNameBn}" else model.displayNameBn,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isSelected) PriyaEmerald else TextPrimary
                            )
                            Text(
                                text = model.descriptionBn,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }

                if (activeVaultKeys.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "২. আপনার ভল্টের অ্যাক্টিভ কাস্টম/ফ্রি AI:",
                            style = MaterialTheme.typography.labelLarge,
                            color = PriyaSky
                        )
                    }
                    items(activeVaultKeys, key = { it.id }) { vk ->
                        val isSelected = activeCustom?.id == vk.id
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) PriyaSky.copy(alpha = 0.16f) else MidnightVoid,
                            onClick = { onSelectCustomAiKey(vk.id) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) PriyaSky else MidnightOutline,
                                    shape = RoundedCornerShape(12.dp)
                                )
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = if (isSelected) "✅ ${vk.label} (${vk.selectedModel})" else "${vk.label} (${vk.selectedModel})",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isSelected) PriyaSky else TextPrimary
                                )
                                Text(
                                    text = vk.provider.displayNameBn,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "৩. পপুলার ফ্রি-টিয়ার ওপেন AI মডেল (Llama, DeepSeek, Qwen, GPT-OSS, Gemma):",
                        style = MaterialTheme.typography.labelLarge,
                        color = PriyaAmber
                    )
                }

                items(FreeTierExternalModelCatalog.presets, key = { it.id }) { preset ->
                    val hasKey = activeVaultKeys.any { it.provider == preset.provider }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MidnightVoid,
                        onClick = { onActivateExternalPreset(preset) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MidnightOutline, RoundedCornerShape(12.dp))
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = if (hasKey) "⚡ ${preset.displayNameBn} (ভল্ট সক্রিয়)" else "${preset.displayNameBn} (+ ফ্রি Key দিন)",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (hasKey) PriyaTeal else TextPrimary
                            )
                            Text(
                                text = preset.summaryBn,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onOpenAiModelHub,
                colors = ButtonDefaults.buttonColors(containerColor = PriyaTeal, contentColor = MidnightVoid)
            ) {
                Text("AI API ভল্ট খুলুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("বন্ধ করুন", color = TextSecondary)
            }
        }
    )
}

