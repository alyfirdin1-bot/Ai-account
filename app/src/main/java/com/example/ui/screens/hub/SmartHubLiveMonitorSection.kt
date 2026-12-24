package com.example.ui.screens.hub

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Screenshot
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.ElevenLabsVoice
import com.example.data.AssistantSettings
import com.example.data.Monitor2DExplainerProject
import com.example.ui.PriyaViewModel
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
import kotlinx.coroutines.delay
import java.io.File

data class LiveMonitor2DBinding(
    val screenBitmapPreview: Bitmap? = null,
    val screenSummaryPreview: String = "",
    val projects: List<Monitor2DExplainerProject> = emptyList(),
    val activeProjectId: String? = null,
    val isGenerating: Boolean = false,
    val statusBn: String = "",
    val isExportingMp4: Boolean = false,
    val exportProgress: Float = 0f,
    val isCloningVoice: Boolean = false,
    val playingProjectId: String? = null,
    val syncedSceneIndex: Int = 0,
    val isVoiceSpeaking: Boolean = false,
    val onCaptureLiveScreenContext: () -> Unit = {},
    val onPickScreenImageUri: (Uri) -> Unit = {},
    val onClearScreenContext: () -> Unit = {},
    val onGenerateExplainer: (String, String, Boolean) -> Unit = { _, _, _ -> },
    val onRefineExplainer: (String, String) -> Unit = { _, _ -> },
    val onSelectProject: (String) -> Unit = {},
    val onDeleteProject: (String) -> Unit = {},
    val onSpeakText: (String) -> Unit = {},
    val onPlayAllScenes: (String) -> Unit = {},
    val onStartSyncedPlayback: (String, Int, Boolean) -> Unit = { _, _, _ -> },
    val onSelectSceneStep: (String, Int, Boolean) -> Unit = { _, _, _ -> },
    val onExportMp4: (String) -> Unit = {},
    val onSaveMp4ToGallery: (String) -> Unit = {},
    val onShareMp4: (String) -> Unit = {},
    val onCloneVoiceFromFile: (String, File) -> Unit = { _, _ -> },
    val onCloneVoiceFromUri: (String, Uri) -> Unit = { _, _ -> }
)

@Composable
fun rememberLiveMonitor2DBinding(viewModel: PriyaViewModel): LiveMonitor2DBinding {
    val screenBitmapPreview by viewModel.monitorScreenBitmap.collectAsStateWithLifecycle()
    val screenSummaryPreview by viewModel.monitorScreenSummary.collectAsStateWithLifecycle()
    val projects by viewModel.monitor2DProjects.collectAsStateWithLifecycle()
    val activeProjectId by viewModel.activeMonitor2DProjectId.collectAsStateWithLifecycle()
    val isGenerating by viewModel.isGeneratingMonitor2D.collectAsStateWithLifecycle()
    val statusBn by viewModel.monitor2DStatusBn.collectAsStateWithLifecycle()
    val isExportingMp4 by viewModel.isExportingMonitor2DMp4.collectAsStateWithLifecycle()
    val exportProgress by viewModel.monitor2DExportProgress.collectAsStateWithLifecycle()
    val isCloningVoice by viewModel.isCloningElevenLabsVoice.collectAsStateWithLifecycle()
    val playingProjectId by viewModel.monitor2DPlayingProjectId.collectAsStateWithLifecycle()
    val syncedSceneIndex by viewModel.monitor2DActiveSceneIndex.collectAsStateWithLifecycle()
    val isVoiceSpeaking by viewModel.monitor2DVoiceSpeaking.collectAsStateWithLifecycle()

    return LiveMonitor2DBinding(
        screenBitmapPreview = screenBitmapPreview,
        screenSummaryPreview = screenSummaryPreview,
        projects = projects,
        activeProjectId = activeProjectId,
        isGenerating = isGenerating,
        statusBn = statusBn,
        isExportingMp4 = isExportingMp4,
        exportProgress = exportProgress,
        isCloningVoice = isCloningVoice,
        playingProjectId = playingProjectId,
        syncedSceneIndex = syncedSceneIndex,
        isVoiceSpeaking = isVoiceSpeaking,
        onCaptureLiveScreenContext = viewModel::captureLiveScreenContext,
        onPickScreenImageUri = viewModel::setMonitorScreenBitmapFromUri,
        onClearScreenContext = viewModel::clearMonitorScreenContext,
        onGenerateExplainer = viewModel::generateLiveMonitor2DExplainer,
        onRefineExplainer = viewModel::refineLiveMonitor2DExplainer,
        onSelectProject = viewModel::selectMonitor2DProject,
        onDeleteProject = viewModel::deleteMonitor2DProject,
        onSpeakText = viewModel::speakMonitor2DText,
        onPlayAllScenes = viewModel::playAllMonitor2DScenes,
        onStartSyncedPlayback = viewModel::startMonitor2DSynchronizedPlayback,
        onSelectSceneStep = viewModel::selectMonitor2DSceneStep,
        onExportMp4 = viewModel::exportMonitor2DToMp4,
        onSaveMp4ToGallery = viewModel::saveMonitor2DMp4ToGallery,
        onShareMp4 = viewModel::shareMonitor2DMp4,
        onCloneVoiceFromFile = viewModel::cloneElevenLabsVoiceFromFile,
        onCloneVoiceFromUri = viewModel::cloneElevenLabsVoiceFromUri
    )
}

private val quickMonitorPrompts = listOf(
    "ইন্টারনেট থেকে এই বিষয়টা কীভাবে কাজ করে 2D-তে বোঝাও",
    "আমার স্ক্রিনে যা দেখা যাচ্ছে তা সহজ বাংলায় 2D অ্যানিমেশনে ব্যাখ্যা করো",
    "আজকের সর্বশেষ বড় টেক আপডেট খুঁজে 2D ভিডিও বানাও"
)

fun LazyListScope.smartHubLiveMonitorSection(
    settings: AssistantSettings,
    permissions: SystemPermissionsStatus,
    floatingOrbVisible: Boolean,
    isScreenSharingLocally: Boolean,
    binding: LiveMonitor2DBinding,
    elevenLabsVoices: List<ElevenLabsVoice>,
    elevenLabsStatusBn: String,
    elevenLabsErrorBn: String,
    onToggleFloatingOrb: (Boolean) -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onStartLocalScreenShare: () -> Unit,
    onStopLocalScreenShare: () -> Unit,
    onStopAudio: () -> Unit,
    onToggleElevenLabsEnabled: (Boolean) -> Unit,
    onSelectElevenLabsVoice: (String) -> Unit,
    onOpenVideoStudioElevenLabs: () -> Unit
) {
    val projects = binding.projects
    val activeProjectId = binding.activeProjectId
    val isGenerating = binding.isGenerating
    item {
        LiveMonitorInputAndScreenCard(
            settings = settings,
            permissions = permissions,
            floatingOrbVisible = floatingOrbVisible,
            isScreenSharingLocally = isScreenSharingLocally,
            screenBitmapPreview = binding.screenBitmapPreview,
            screenSummaryPreview = binding.screenSummaryPreview,
            isGenerating = isGenerating,
            statusBn = binding.statusBn,
            onToggleFloatingOrb = onToggleFloatingOrb,
            onOpenOverlaySettings = onOpenOverlaySettings,
            onStartLocalScreenShare = onStartLocalScreenShare,
            onStopLocalScreenShare = onStopLocalScreenShare,
            onCaptureLiveScreenContext = binding.onCaptureLiveScreenContext,
            onPickScreenImageUri = binding.onPickScreenImageUri,
            onClearScreenContext = binding.onClearScreenContext,
            onGenerateExplainer = binding.onGenerateExplainer
        )
    }

    val activeProject = projects.firstOrNull { it.id == activeProjectId } ?: projects.firstOrNull()
    if (activeProject != null) {
        item {
            Monitor2DAnimationStage(
                project = activeProject,
                isGenerating = isGenerating,
                isExportingMp4 = binding.isExportingMp4,
                exportProgress = binding.exportProgress,
                isPlayingSynced = binding.playingProjectId == activeProject.id,
                syncedSceneIndex = binding.syncedSceneIndex,
                isVoiceSpeaking = binding.isVoiceSpeaking,
                statusBn = binding.statusBn,
                onStartSyncedPlayback = { startIdx, muted ->
                    binding.onStartSyncedPlayback(activeProject.id, startIdx, muted)
                },
                onSelectSceneStep = { idx ->
                    binding.onSelectSceneStep(activeProject.id, idx, false)
                },
                onSpeakText = binding.onSpeakText,
                onPlayAllAudio = { binding.onPlayAllScenes(activeProject.id) },
                onStopAudio = onStopAudio,
                onExportMp4 = { binding.onExportMp4(activeProject.id) },
                onSaveMp4ToGallery = { binding.onSaveMp4ToGallery(activeProject.id) },
                onShareMp4 = { binding.onShareMp4(activeProject.id) },
                onRefineExplainer = { note -> binding.onRefineExplainer(activeProject.id, note) }
            )
        }
    }

    item {
        ElevenLabsCloneAndAutoVoiceCard(
            settings = settings,
            voices = elevenLabsVoices,
            isCloning = binding.isCloningVoice,
            statusBn = elevenLabsStatusBn,
            errorBn = elevenLabsErrorBn,
            onToggleElevenLabsEnabled = onToggleElevenLabsEnabled,
            onSelectElevenLabsVoice = onSelectElevenLabsVoice,
            onCloneVoiceFromFile = binding.onCloneVoiceFromFile,
            onCloneVoiceFromUri = binding.onCloneVoiceFromUri,
            onOpenVideoStudioElevenLabs = onOpenVideoStudioElevenLabs
        )
    }

    if (projects.isNotEmpty()) {
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MidnightCard,
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .border(1.dp, MidnightOutline, RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "তৈরি করা 2D অ্যানিমেশন প্রজেক্ট (${projects.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    projects.forEach { p ->
                        val isSelected = p.id == activeProject?.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isSelected) PriyaTeal.copy(alpha = 0.14f) else MidnightSurfaceVariant)
                                .border(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) PriyaTeal else MidnightOutline,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { binding.onSelectProject(p.id) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = p.question,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${p.scenes.size}টি 2D ধাপ" +
                                        if (p.exportedVideoPath.isNotBlank()) " • MP4 প্রস্তুত 🎬" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) PriyaTeal else TextSecondary
                                )
                            }
                            IconButton(
                                onClick = { binding.onDeleteProject(p.id) },
                                modifier = Modifier.testTag("delete_monitor_2d_${p.id}")
                            ) {
                                Icon(Icons.Filled.Delete, contentDescription = "মুছুন", tint = PriyaRose)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveMonitorInputAndScreenCard(
    settings: AssistantSettings,
    permissions: SystemPermissionsStatus,
    floatingOrbVisible: Boolean,
    isScreenSharingLocally: Boolean,
    screenBitmapPreview: Bitmap?,
    screenSummaryPreview: String,
    isGenerating: Boolean,
    statusBn: String,
    onToggleFloatingOrb: (Boolean) -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onStartLocalScreenShare: () -> Unit,
    onStopLocalScreenShare: () -> Unit,
    onCaptureLiveScreenContext: () -> Unit,
    onPickScreenImageUri: (Uri) -> Unit,
    onClearScreenContext: () -> Unit,
    onGenerateExplainer: (String, String, Boolean) -> Unit
) {
    var question by remember { mutableStateOf("") }
    var webUrl by remember { mutableStateOf("") }
    var includeScreen by remember { mutableStateOf(true) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onPickScreenImageUri(uri)
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MidnightCard,
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxWidth()
            .border(1.dp, PriyaSky.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Visibility, contentDescription = null, tint = PriyaTeal)
                Column {
                    Text(
                        text = "লাইভ স্ক্রিন মনিটর ও 2D অ্যানিমেশন স্টুডিও",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = "ইন্টারনেট সার্চ + লাইভ স্ক্রিন দেখে 2D অ্যানিমেশন ও ভয়েসে বুঝিয়ে দেবে",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            // Live Monitor Status Badges
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatusBadgeChip(
                    label = if (floatingOrbVisible) "ফ্লোটিং মনিটর: চালু" else "ফ্লোটিং মনিটর: বন্ধ",
                    active = floatingOrbVisible
                )
                StatusBadgeChip(
                    label = if (isScreenSharingLocally) "লাইভ স্ক্রিন ক্যাপচার: সক্রিয়" else "স্ক্রিন ক্যাপচার: রেডি",
                    active = isScreenSharingLocally
                )
                StatusBadgeChip(
                    label = "Google লাইভ সার্চ: চালু",
                    active = true
                )
                StatusBadgeChip(
                    label = if (settings.elevenLabsEnabled && settings.elevenLabsApiKey.isNotBlank()) "ElevenLabs ভয়েস" else "প্রিয়া ভয়েস",
                    active = settings.elevenLabsEnabled && settings.elevenLabsApiKey.isNotBlank()
                )
            }

            // Floating Screen Monitor Bubble + Live Screen Capture Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MidnightSurfaceVariant,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("ফ্লোটিং বাবল মনিটর", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                            Text("যেকোনো অ্যাপের উপর থেকে প্রশ্ন", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                        Switch(
                            checked = floatingOrbVisible,
                            onCheckedChange = { wantOn ->
                                if (wantOn && !permissions.overlayGranted) {
                                    onOpenOverlaySettings()
                                } else {
                                    onToggleFloatingOrb(wantOn)
                                }
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = MidnightVoid, checkedTrackColor = PriyaTeal),
                            modifier = Modifier.testTag("monitor_floating_orb_switch")
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        if (isScreenSharingLocally) onStopLocalScreenShare() else onStartLocalScreenShare()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("monitor_screen_capture_toggle_btn")
                ) {
                    Icon(
                        imageVector = if (isScreenSharingLocally) Icons.Filled.Stop else Icons.Filled.Cast,
                        contentDescription = null,
                        tint = if (isScreenSharingLocally) PriyaRose else PriyaSky,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isScreenSharingLocally) "শেয়ার বন্ধ" else "লাইভ স্ক্রিন",
                        color = if (isScreenSharingLocally) PriyaRose else PriyaSky
                    )
                }
            }

            // Screen Snapshot / Accessibility Reader Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCaptureLiveScreenContext,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("monitor_read_screen_btn")
                ) {
                    Icon(Icons.Filled.Screenshot, contentDescription = null, tint = PriyaTeal, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("বর্তমান স্ক্রিন পড়ুন", style = MaterialTheme.typography.labelMedium, color = PriyaTeal)
                }

                OutlinedButton(
                    onClick = {
                        imagePicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("monitor_pick_screenshot_btn")
                ) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null, tint = PriyaAmber, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("স্ক্রিনশট বাছুন", style = MaterialTheme.typography.labelMedium, color = PriyaAmber)
                }
            }

            if (screenBitmapPreview != null || screenSummaryPreview.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MidnightSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, PriyaTeal.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (screenBitmapPreview != null) {
                            Image(
                                bitmap = screenBitmapPreview.asImageBitmap(),
                                contentDescription = "ক্যাপচার করা স্ক্রিন",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "স্ক্রিন কনটেক্সট যুক্ত আছে",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = PriyaEmerald
                                )
                                FilterChip(
                                    selected = includeScreen,
                                    onClick = { includeScreen = !includeScreen },
                                    label = { Text(if (includeScreen) "ব্যবহার হবে" else "বাদ", style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                            }
                            if (screenSummaryPreview.isNotBlank()) {
                                Text(
                                    text = screenSummaryPreview,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(onClick = onClearScreenContext) {
                            Icon(Icons.Filled.Delete, contentDescription = "স্ক্রিন মুছুন", tint = TextSecondary)
                        }
                    }
                }
            }

            // Question + Optional Internet URL Inputs
            OutlinedTextField(
                value = question,
                onValueChange = { question = it },
                label = { Text("AI-কে কী জানতে চান বা বোঝাতে চান?") },
                placeholder = { Text("যেমন: কৃত্রিম বুদ্ধিমত্তা কীভাবে কাজ করে / স্ক্রিনের এই নিউজটা বুঝিয়ে দাও") },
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
                    .testTag("monitor_question_input")
            )

            OutlinedTextField(
                value = webUrl,
                onValueChange = { webUrl = it },
                leadingIcon = { Icon(Icons.Filled.Link, contentDescription = null, tint = PriyaSky) },
                label = { Text("ঐচ্ছিক ওয়েবপেজ / আর্টিকেল / ভিডিও লিংক") },
                placeholder = { Text("https://...") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PriyaSky,
                    unfocusedBorderColor = MidnightOutline,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("monitor_url_input")
            )

            // Quick Suggestion Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                quickMonitorPrompts.forEachIndexed { idx, preset ->
                    FilterChip(
                        selected = false,
                        onClick = { question = preset },
                        label = { Text(preset.take(32) + "...", style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MidnightSurfaceVariant,
                            labelColor = TextPrimary
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("monitor_quick_prompt_$idx")
                    )
                }
            }

            if (statusBn.isNotBlank()) {
                Text(text = statusBn, style = MaterialTheme.typography.labelMedium, color = PriyaAmber)
            }

            Button(
                onClick = { onGenerateExplainer(question, webUrl, includeScreen) },
                enabled = !isGenerating && (question.isNotBlank() || webUrl.isNotBlank() || screenBitmapPreview != null || screenSummaryPreview.isNotBlank()),
                colors = ButtonDefaults.buttonColors(containerColor = PriyaTeal, contentColor = MidnightVoid),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("monitor_generate_2d_btn")
            ) {
                if (isGenerating) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MidnightVoid)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("ইন্টারনেট সার্চ ও 2D অ্যানিমেশন তৈরি হচ্ছে...")
                } else {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("লাইভ সার্চ + 2D অ্যানিমেশন ও ভয়েস তৈরি করুন")
                }
            }
        }
    }
}

@Composable
private fun ElevenLabsCloneAndAutoVoiceCard(
    settings: AssistantSettings,
    voices: List<ElevenLabsVoice>,
    isCloning: Boolean,
    statusBn: String,
    errorBn: String,
    onToggleElevenLabsEnabled: (Boolean) -> Unit,
    onSelectElevenLabsVoice: (String) -> Unit,
    onCloneVoiceFromFile: (String, File) -> Unit,
    onCloneVoiceFromUri: (String, Uri) -> Unit,
    onOpenVideoStudioElevenLabs: () -> Unit
) {
    val context = LocalContext.current
    var cloneVoiceName by remember { mutableStateOf("আমার নিজের ভয়েস") }
    var isRecording by remember { mutableStateOf(false) }
    var recordedSeconds by remember { mutableIntStateOf(0) }
    var recorderRef by remember { mutableStateOf<MediaRecorder?>(null) }
    var recordedFileRef by remember { mutableStateOf<File?>(null) }
    var pendingRecordOnPerm by remember { mutableStateOf(false) }

    fun startSampleRecording() {
        val dir = File(context.cacheDir, "voice_clone").apply { mkdirs() }
        val out = File(dir, "mic_clone_${System.currentTimeMillis()}.m4a")
        runCatching {
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(128_000)
                setAudioSamplingRate(44_100)
                setOutputFile(out.absolutePath)
                prepare()
                start()
            }
            recorderRef = mr
            recordedFileRef = out
            recordedSeconds = 0
            isRecording = true
        }.onFailure {
            runCatching { recorderRef?.release() }
            recorderRef = null
            isRecording = false
        }
    }

    fun stopAndSubmitRecording() {
        val file = recordedFileRef
        runCatching { recorderRef?.stop() }
        runCatching { recorderRef?.release() }
        recorderRef = null
        isRecording = false
        if (file != null && file.exists() && file.length() > 1024L) {
            onCloneVoiceFromFile(cloneVoiceName.ifBlank { "Cloned Voice" }, file)
        }
    }

    LaunchedEffect(isRecording) {
        while (isRecording) {
            delay(1_000L)
            recordedSeconds += 1
            if (recordedSeconds >= 20) {
                stopAndSubmitRecording()
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { recorderRef?.stop() }
            runCatching { recorderRef?.release() }
            recorderRef = null
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && pendingRecordOnPerm) {
            pendingRecordOnPerm = false
            startSampleRecording()
        } else {
            pendingRecordOnPerm = false
        }
    }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onCloneVoiceFromUri(cloneVoiceName.ifBlank { "Uploaded Voice Clone" }, uri)
        }
    }

    val hasKey = settings.elevenLabsApiKey.isNotBlank()

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MidnightCard,
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxWidth()
            .border(1.dp, PriyaAmber.copy(alpha = 0.5f), RoundedCornerShape(22.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = PriyaAmber)
                    Column {
                        Text(
                            text = "ElevenLabs ভয়েস ক্লোন ও অটো ভয়েস তৈরি",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = if (hasKey) "যেকোনো কণ্ঠ কপি/ক্লোন করে 2D ভিডিওতে অটো কথা বলাবে" else "আগে ভিডিও স্টুডিও থেকে ElevenLabs API কী সংযুক্ত করুন",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
                if (hasKey) {
                    Switch(
                        checked = settings.elevenLabsEnabled,
                        onCheckedChange = onToggleElevenLabsEnabled,
                        colors = SwitchDefaults.colors(checkedThumbColor = MidnightVoid, checkedTrackColor = PriyaAmber),
                        modifier = Modifier.testTag("monitor_elevenlabs_auto_switch")
                    )
                }
            }

            if (!hasKey) {
                OutlinedButton(
                    onClick = onOpenVideoStudioElevenLabs,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("monitor_open_elevenlabs_connect_btn")
                ) {
                    Text("ভিডিও স্টুডিওতে ElevenLabs সংযুক্ত করুন", color = PriyaAmber)
                }
            } else {
                OutlinedTextField(
                    value = cloneVoiceName,
                    onValueChange = { cloneVoiceName = it },
                    label = { Text("নতুন ক্লোন ভয়েসের নাম") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PriyaAmber,
                        unfocusedBorderColor = MidnightOutline,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("monitor_clone_voice_name_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            if (isRecording) {
                                stopAndSubmitRecording()
                            } else {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    startSampleRecording()
                                } else {
                                    pendingRecordOnPerm = true
                                    micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        },
                        enabled = !isCloning,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isRecording) PriyaRose else PriyaAmber,
                            contentColor = MidnightVoid
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("monitor_record_voice_clone_btn")
                    ) {
                        Icon(
                            imageVector = if (isRecording) Icons.Filled.Stop else Icons.Filled.Mic,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isRecording) "থামান (${recordedSeconds}s)" else "মাইকে ভয়েস কপি",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }

                    OutlinedButton(
                        onClick = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                        enabled = !isCloning && !isRecording,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("monitor_upload_voice_clone_btn")
                    ) {
                        Icon(Icons.Filled.AudioFile, contentDescription = null, tint = PriyaTeal, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("অডিও ফাইল থেকে ক্লোন", style = MaterialTheme.typography.labelMedium, color = PriyaTeal)
                    }
                }

                if (isCloning) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = PriyaAmber)
                        Text("ElevenLabs সার্ভারে ভয়েস ক্লোন হচ্ছে...", style = MaterialTheme.typography.labelSmall, color = PriyaAmber)
                    }
                }

                if (voices.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        voices.take(12).forEach { v ->
                            val selected = settings.elevenLabsVoiceId == v.voiceId
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectElevenLabsVoice(v.voiceId) },
                                label = {
                                    Text(
                                        text = if (v.category == "cloned") "🎙️ ${v.name}" else v.name,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PriyaAmber,
                                    selectedLabelColor = MidnightVoid,
                                    containerColor = MidnightSurfaceVariant,
                                    labelColor = TextPrimary
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("monitor_elevenlabs_voice_${v.voiceId}")
                            )
                        }
                    }
                }
            }

            if (statusBn.isNotBlank()) {
                Text(text = statusBn, style = MaterialTheme.typography.labelSmall, color = PriyaEmerald)
            }
            if (errorBn.isNotBlank()) {
                Text(text = errorBn, style = MaterialTheme.typography.labelSmall, color = PriyaRose)
            }
        }
    }
}

@Composable
private fun StatusBadgeChip(label: String, active: Boolean) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (active) PriyaEmerald.copy(alpha = 0.16f) else MidnightSurfaceVariant
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (active) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = PriyaEmerald, modifier = Modifier.size(13.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (active) PriyaEmerald else TextSecondary
            )
        }
    }
}
