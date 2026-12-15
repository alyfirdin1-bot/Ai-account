package com.example.ui.screens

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VerifiedUser
import com.example.device.PriyaSpeechAnnouncer
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AiSquadAgent
import com.example.data.AssistantSettings
import com.example.data.ConversationEntry
import com.example.data.LiveVoiceState
import com.example.data.MessageRole
import com.example.data.VoiceGateStatus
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
import com.example.ui.components.PriyaAnimeAvatarView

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
    onRequestMicPermission: () -> Unit,
    onToggleLiveVoice: () -> Unit,
    onSwitchSpeaker: (AiSquadAgent?) -> Unit,
    onSendTextCommand: (String) -> Unit,
    onClearConversations: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenVoiceLockSetup: () -> Unit,
    onSendMediaUri: (Uri) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val context = androidx.compose.ui.platform.LocalContext.current
    val speechAnnouncer = remember { PriyaSpeechAnnouncer(context) }

    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onSendMediaUri(uri)
        }
    }

    LaunchedEffect(conversations.size) {
        if (conversations.isNotEmpty()) {
            listState.animateScrollToItem(conversations.lastIndex)
            val last = conversations.last()
            if (last.role == MessageRole.PRIYA) {
                speechAnnouncer.speak(last.text)
            }
        }
    }

    val quickCommands = remember {
        listOf(
            "আরিয়ানকে কোড লিখতে বলো",
            "মায়াকে একটি কবিতা লিখতে বলো",
            "এআই টাস্ক বক্সের কাজ দেখাও",
            "ইউটিউবে বাংলা গান সার্চ করো",
            "স্ক্রিনে কী আছে দেখো",
            "এই অ্যাপ থেকে বের হও",
            "ফ্ল্যাশলাইট জ্বালাও",
            "সাম্প্রতিক মেসেজ পড়ো",
            "হোয়াটসঅ্যাপ লক করে দাও"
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
                    .padding(top = 8.dp, bottom = 10.dp),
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
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.GraphicEq,
                            contentDescription = "সক্রিয় কণ্ঠস্বর",
                            tint = PriyaTeal,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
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
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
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
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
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
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when {
                                wakeWordListening -> "\"${settings.wakeWordPhrase}\" শুনছে"
                                wakeWordServiceRunning -> "ব্যাকগ্রাউন্ড সক্রিয়"
                                else -> "ওয়েক ওয়ার্ড বন্ধ"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Hero Acoustic Orb Card
            LiveVoiceHeroCard(
                settings = settings,
                liveState = liveState,
                voiceGateStatus = voiceGateStatus,
                hasMicPermission = hasMicPermission,
                onOrbClick = {
                    if (!hasMicPermission) onRequestMicPermission() else onToggleLiveVoice()
                }
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Live Squad Speaker Switcher Bar
            LiveSquadSpeakerBar(
                activeSquadSpeaker = activeSquadSpeaker,
                onSwitchSpeaker = onSwitchSpeaker
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Quick Voice Command Suggestions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickCommands.forEachIndexed { idx, cmd ->
                    AssistChip(
                        onClick = { onSendTextCommand(cmd) },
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

            Spacer(modifier = Modifier.height(8.dp))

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
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (conversations.isEmpty()) {
                    item {
                        EmptyConversationHint(wakePhrase = settings.wakeWordPhrase)
                    }
                } else {
                    items(conversations, key = { it.id }) { entry ->
                        ConversationBubble(entry = entry)
                    }
                }
            }

            // Text Command Input Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = {
                        galleryPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                        )
                    },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("attach_gallery_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.PhotoLibrary,
                        contentDescription = "গ্যালারি থেকে ছবি বা ভিডিও পাঠান",
                        tint = PriyaTeal
                    )
                }

                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = {
                        Text(
                            text = "প্রিয়াকে বাংলায় বা ইংরেজিতে লিখুন...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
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
                            if (inputText.isNotBlank() && !isTextBusy) {
                                onSendTextCommand(inputText)
                                inputText = ""
                            }
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("command_text_input")
                )

                Surface(
                    shape = CircleShape,
                    color = if (inputText.isNotBlank() && !isTextBusy) PriyaTeal else MidnightSurfaceVariant,
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .clickable(enabled = inputText.isNotBlank() && !isTextBusy) {
                            onSendTextCommand(inputText)
                            inputText = ""
                        }
                        .testTag("send_command_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "কমান্ড পাঠান",
                            tint = if (inputText.isNotBlank() && !isTextBusy) MidnightVoid else TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveVoiceHeroCard(
    settings: AssistantSettings,
    liveState: LiveVoiceState,
    voiceGateStatus: VoiceGateStatus,
    hasMicPermission: Boolean,
    onOrbClick: () -> Unit
) {
    val isLive = liveState !is LiveVoiceState.Idle && liveState !is LiveVoiceState.Error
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

    val statusTitle = when (liveState) {
        LiveVoiceState.Idle -> if (hasMicPermission) "কথা বলতে ট্যাপ করুন" else "মাইক্রোফোন পারমিশন দিন"
        LiveVoiceState.Connecting -> "Gemini Live কানেক্ট হচ্ছে..."
        LiveVoiceState.Listening -> "প্রিয়া শুনছে... বলুন"
        LiveVoiceState.Speaking -> "প্রিয়া উত্তর দিচ্ছে (কথা বললে থামবে)"
        is LiveVoiceState.ProcessingTool -> "কাজ চলছে: ${liveState.toolLabelBn}"
        is LiveVoiceState.Error -> liveState.message
    }

    val accentColor = when (liveState) {
        LiveVoiceState.Speaking -> PriyaAmber
        LiveVoiceState.Listening -> PriyaTeal
        LiveVoiceState.Connecting -> PriyaSky
        is LiveVoiceState.ProcessingTool -> PriyaSky
        is LiveVoiceState.Error -> PriyaRose
        LiveVoiceState.Idle -> PriyaTeal
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(210.dp)
            .clip(RoundedCornerShape(28.dp))
            .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(28.dp))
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
                    Brush.verticalGradient(
                        colors = listOf(
                            MidnightVoid.copy(alpha = 0.35f),
                            MidnightVoid.copy(alpha = 0.85f)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Live Anime Character Avatar in place of the microphone with acoustic aura and mic badge
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(116.dp)
                    .clickable { onOrbClick() }
                    .testTag("live_mic_button")
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val baseR = size.minDimension / 2.2f
                    drawCircle(
                        color = accentColor.copy(alpha = if (isLive) 0.35f else 0.18f),
                        radius = baseR * pulseScale,
                        style = Stroke(width = 3.dp.toPx())
                    )
                    if (isLive) {
                        drawCircle(
                            color = PriyaAmber.copy(alpha = 0.25f),
                            radius = baseR * (pulseScale + 0.14f),
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }
                }

                PriyaAnimeAvatarView(
                    liveState = liveState,
                    size = 98.dp,
                    showMicBadge = true,
                    hasMicPermission = hasMicPermission
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = statusTitle,
                style = if (liveState is LiveVoiceState.Error) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleMedium,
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
                        "✓ আপনার কণ্ঠ রেটিং: ${voiceGateStatus.similarityPercent}% (সেভ রেটিং $enrolledRating% পাস করেছে)" to PriyaEmerald
                    lockActive && voiceGateStatus.similarityPercent in 1 until enrolledRating ->
                        "⊘ কণ্ঠ রেটিং: ${voiceGateStatus.similarityPercent}% ($enrolledRating%-এর নিচে থাকায় ব্লক)" to PriyaRose
                    voiceGateStatus.isNoiseBlocked ->
                        "⊘ ব্যাকগ্রাউন্ড নয়েজ ফিল্টার হয়েছে" to PriyaAmber
                    lockActive ->
                        "ভয়েস লক চালু • সেভ রেটিং ($enrolledRating%) এর ওপরে গেলেই প্রিয়া শুনবে" to PriyaTeal
                    else ->
                        "Barge-in সক্রিয় • যেকোনো সময় কথা বলুন" to PriyaTeal
                }
                Text(
                    text = gateText,
                    style = MaterialTheme.typography.labelSmall,
                    color = gateColor,
                    modifier = Modifier.padding(top = 2.dp)
                )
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
                    Text(
                        text = entry.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextPrimary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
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
private fun LiveSquadSpeakerBar(
    activeSquadSpeaker: AiSquadAgent?,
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
                    text = "লাইভ ভয়েস স্পিকার:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextSecondary,
                    modifier = Modifier.padding(start = 4.dp)
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = (activeSquadSpeaker?.composeColor ?: PriyaTeal).copy(alpha = 0.15f)
                ) {
                    Text(
                        text = activeSquadSpeaker?.let { "${it.nameBn} (${it.roleTitleBn})" } ?: "প্রিয়া (প্রধান অ্যাসিস্ট্যান্ট)",
                        style = MaterialTheme.typography.labelSmall,
                        color = activeSquadSpeaker?.composeColor ?: PriyaTeal,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Priya Chip
                FilterChip(
                    selected = activeSquadSpeaker == null,
                    onClick = { onSwitchSpeaker(null) },
                    label = { Text("প্রিয়া 👑") },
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
                        label = { Text(agent.nameBn) },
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
private fun EmptyConversationHint(wakePhrase: String) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MidnightCard,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MidnightOutline, RoundedCornerShape(20.dp))
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Filled.AutoAwesome,
                contentDescription = null,
                tint = PriyaTeal,
                modifier = Modifier.size(30.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "প্রিয়া আপনার সাথে বাংলায় কথা বলতে প্রস্তুত",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "উপরের মাইক্রোফোন বাটনে ট্যাপ করুন অথবা ব্যাকগ্রাউন্ডে বলুন \"$wakePhrase\"। আপনি বললেই অ্যাপ খোলা, মেসেজ রিপ্লাই, কল বা অ্যাপ লক কাজ করবে।",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}
