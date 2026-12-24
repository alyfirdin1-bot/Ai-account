package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ai.ImageAspectOption
import com.example.data.AntiTheftState
import com.example.data.AppUsageStat
import com.example.data.AssistantSettings
import com.example.data.DocumentScanResult
import com.example.data.FinanceTransaction
import com.example.data.FinanceType
import com.example.data.ImageGenUiState
import com.example.data.InterpreterLanguage
import com.example.data.InterpreterTurn
import com.example.data.IntruderLogEntry
import com.example.data.LiveVoiceState
import com.example.data.MeetingSummaryResult
import com.example.data.MemoryItem
import com.example.data.AiSquadAgent
import com.example.data.AiSquadTaskItem
import com.example.data.PriyaAvatarOutfit
import com.example.data.SmartReminder
import com.example.data.SmartRule
import com.example.data.VoiceNote
import com.example.device.PriyaWallpaperTarget
import com.example.ui.SystemPermissionsStatus
import com.example.ui.VoiceEnrollmentUiState
import com.example.ui.screens.hub.smartHubAiApiVaultSection
import com.example.ui.screens.hub.smartHubAiSquadSection
import com.example.ui.screens.hub.smartHubAiVisionSection
import com.example.ui.screens.hub.smartHubAutomationSection
import com.example.ui.screens.hub.smartHubAvatarStudioSection
import com.example.ui.screens.hub.smartHubBriefingSection
import com.example.ui.screens.hub.smartHubCustomBotsSection
import com.example.ui.screens.hub.smartHubFinanceSection
import com.example.ui.screens.hub.smartHubOmnichannelSection
import com.example.ui.screens.hub.smartHubRemoteControlSection
import com.example.ui.screens.hub.smartHubScamShieldSection
import com.example.ui.screens.hub.smartHubSecuritySection
import com.example.ui.screens.hub.smartHubWorkflowSection
import com.example.data.AgentWorkflowPipeline
import com.example.data.AiKeyProvider
import com.example.data.BriefingPeriod
import com.example.data.BuiltInFreeAiModel
import com.example.data.CustomAiBot
import com.example.data.DailyBriefingItem
import com.example.data.FreeTierExternalModelPreset
import com.example.data.KeyInspectionResult
import com.example.data.OmnichannelMessage
import com.example.data.OmnichannelPlatform
import com.example.data.SavedAiApiKey
import com.example.data.ScamAlertEntry
import com.example.data.WorkflowActionType
import com.example.data.WorkflowAiStepType
import com.example.data.WorkflowTriggerType
import com.example.ui.theme.MidnightSurfaceVariant
import com.example.ui.theme.MidnightVoid
import com.example.ui.theme.PriyaAmber
import com.example.ui.theme.PriyaEmerald
import com.example.ui.theme.PriyaRose
import com.example.ui.theme.PriyaTeal
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

import com.example.ui.screens.hub.LiveMonitor2DBinding
import com.example.ui.screens.hub.smartHubVideoStudioSection
import com.example.ui.screens.hub.smartHubLiveMonitorSection
import com.example.data.VideoCrewPhase
import com.example.data.VideoCrewRole
import com.example.data.VideoPlatform
import com.example.data.VideoStudioCharacterVoice
import com.example.data.VideoStudioProject

enum class HubSection(val labelBn: String, val tag: String) {
    LIVE_MONITOR_2D("লাইভ মনিটর ও 2D", "hub_sec_live_monitor_2d"),
    VIDEO_STUDIO("AI ভিডিও স্টুডিও", "hub_sec_video_studio"),
    AVATAR_STUDIO("পোশাক ও হোম স্টুডিও", "hub_sec_avatar"),
    AI_API_VAULT("AI API ভল্ট", "hub_sec_api_vault"),
    WORKFLOWS("AI ওয়ার্কফ্লো", "hub_sec_workflows"),
    CUSTOM_BOTS("কাস্টম বট স্টুডিও", "hub_sec_custom_bots"),
    SCAM_SHIELD("স্ক্যাম শিল্ড", "hub_sec_scam_shield"),
    SMART_BRIEFING("ডেইলি ব্রিফিং", "hub_sec_briefing"),
    AI_SQUAD("৪টি এআই স্কোয়াড", "hub_sec_squad"),
    AI_VISION("এআই ও ভিশন", "hub_sec_ai"),
    SECURITY("নিরাপত্তা ও SOS", "hub_sec_security"),
    FINANCE("ফিন্যান্স ও নোটস", "hub_sec_finance"),
    AUTOMATION("রুটিন ও মেমোরি", "hub_sec_auto"),
    REMOTE("রিমোট কন্ট্রোল", "hub_sec_remote"),
    OMNICHANNEL("ওমনিচ্যানেল হাব", "hub_sec_omnichannel")
}

@Composable
fun SmartHubScreen(
    settings: AssistantSettings,
    permissions: SystemPermissionsStatus,
    squadTasks: List<AiSquadTaskItem> = emptyList(),
    squadBusyState: Map<String, Boolean> = emptyMap(),
    onAssignSquadTask: (AiSquadAgent, String) -> Unit = { _, _ -> },
    onDeleteSquadTask: (String) -> Unit = {},
    onClearSquadTasks: () -> Unit = {},
    floatingOrbVisible: Boolean,
    isVisionBusy: Boolean,
    lastVisionResult: String?,
    isDocBusy: Boolean,
    lastDocumentScan: DocumentScanResult?,
    imageGenState: ImageGenUiState,
    interpreterTurns: List<InterpreterTurn>,
    isInterpreterBusy: Boolean,
    isRecordingMeeting: Boolean,
    meetingElapsedSeconds: Int,
    isMeetingBusy: Boolean,
    lastMeetingSummary: MeetingSummaryResult?,
    antiTheftState: AntiTheftState,
    sosActiveMessage: String?,
    voiceEnrollmentState: VoiceEnrollmentUiState,
    intruderLogs: List<IntruderLogEntry>,
    appUsageStats: List<AppUsageStat>,
    financeTransactions: List<FinanceTransaction>,
    currentWifiSsid: String?,
    smartRules: List<SmartRule>,
    incomingCallerLabel: String?,
    memories: List<MemoryItem>,
    voiceNotes: List<VoiceNote>,
    reminders: List<SmartReminder>,
    onToggleOwnerVoiceLock: (Boolean) -> Unit,
    onToggleAntiNoiseStrict: (Boolean) -> Unit,
    onSetVoiceMatchThreshold: (Int) -> Unit,
    onRecordVoiceSample: () -> Unit,
    onTestOwnerVoiceMatch: () -> Unit,
    onClearVoiceprint: () -> Unit,
    onToggleFloatingOrb: (Boolean) -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onTranslateCurrentScreen: () -> Unit,
    onAnalyzeCameraBitmap: (Bitmap, String) -> Unit,
    onAnalyzePickedUri: (Uri, String) -> Unit,
    onClearVisionResult: () -> Unit,
    onScanDocumentBitmap: (Bitmap) -> Unit,
    onScanDocumentUri: (Uri) -> Unit,
    onSaveScannedBillToFinance: (DocumentScanResult) -> Unit,
    onClearDocumentScan: () -> Unit,
    onGenerateAiImage: (String, ImageAspectOption) -> Unit,
    onSaveGeneratedImage: (Bitmap) -> Unit,
    onShareGeneratedImage: (Bitmap, String) -> Unit,
    onTranslateInterpreterTurn: (String, InterpreterLanguage, InterpreterLanguage) -> Unit,
    onClearInterpreterTurns: () -> Unit,
    onToggleMeetingRecording: () -> Unit,
    onSaveMeetingSummaryToNotes: (MeetingSummaryResult) -> Unit,
    onClearMeetingSummary: () -> Unit,
    onUpdateSosConfig: (Boolean, String, String, String) -> Unit,
    onTriggerSosNow: () -> Unit,
    onStopSosAlert: () -> Unit,
    onSetPocketGuard: (Boolean) -> Unit,
    onSetChargerGuard: (Boolean) -> Unit,
    onSetMotionGuard: (Boolean) -> Unit,
    onStopAntiTheftAlarm: () -> Unit,
    onToggleIntruderSelfie: (Boolean) -> Unit,
    onDeleteIntruderLog: (String) -> Unit = {},
    onClearIntruderLogs: () -> Unit,
    onTestIntruderCapture: () -> Unit = {},
    onRequestCameraPermission: () -> Unit = {},
    onStartFocusSession: (Int) -> Unit,
    onStopFocusSession: () -> Unit,
    onSetAppDailyLimit: (String, String, Int) -> Unit,
    onRefreshUsageStats: () -> Unit,
    onToggleFinanceAutoTrack: (Boolean) -> Unit,
    onAddManualFinance: (FinanceType, Double, String, String) -> Unit,
    onDeleteFinance: (String) -> Unit,
    onAddWifiRule: (String, String, String) -> Unit,
    onAddLocationRule: (String, String) -> Unit,
    onToggleRule: (String) -> Unit,
    onDeleteRule: (String) -> Unit,
    onEvaluateRulesNow: () -> Unit,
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
    currentDeviceId: String = "",
    currentDeviceName: String = "",
    isScreenSharingLocally: Boolean = false,
    onStartLocalScreenShare: () -> Unit = {},
    onStopLocalScreenShare: () -> Unit = {},
    onSendRemoteCommand: (String, String, Float, Float, String) -> Unit = { _, _, _, _, _ -> },
    requestedSection: HubSection? = null,
    onClearRequestedSection: () -> Unit = {},
    liveState: LiveVoiceState = LiveVoiceState.Idle,
    speechLevel: Float = 0f,
    isTtsSpeaking: Boolean = false,
    floatingCharacterVisible: Boolean = false,
    onSelectAvatarOutfit: (PriyaAvatarOutfit) -> Unit = {},
    onImportCustomOutfit: (Int, Uri) -> Unit = { _, _ -> },
    onToggleHomeAnimation: (Boolean) -> Unit = {},
    onToggleFloatingCharacter: (Boolean) -> Unit = {},
    onPinHomeWidget: () -> Unit = {},
    onSetWallpaper: (PriyaWallpaperTarget) -> Unit = {},
    onTestCharacterMotion: () -> Unit = {},
    omnichannelMessages: List<OmnichannelMessage> = emptyList(),
    onAddOmnichannelMessage: (OmnichannelPlatform, String, String) -> Unit = { _, _, _ -> },
    savedAiKeys: List<SavedAiApiKey> = emptyList(),
    isCheckingAiKey: Boolean = false,
    lastKeyInspection: KeyInspectionResult? = null,
    isSandboxTestingKey: Boolean = false,
    sandboxTestReply: String? = null,
    onDetectAiKeyHint: (String, String) -> AiKeyProvider = { _, _ -> AiKeyProvider.UNKNOWN },
    onInspectAndAddAiKey: (String, String, String, AiKeyProvider?) -> Unit = { _, _, _, _ -> },
    onReverifyAiKey: (SavedAiApiKey) -> Unit = {},
    onSetActiveCustomAiKey: (String) -> Unit = {},
    onUpdateAiKeyModel: (String, String) -> Unit = { _, _ -> },
    onDeleteAiKey: (String) -> Unit = {},
    onTestSandboxWithKey: (SavedAiApiKey, String) -> Unit = { _, _ -> },
    onClearKeyInspection: () -> Unit = {},
    onSelectBuiltInFreeModel: (BuiltInFreeAiModel) -> Unit = {},
    onToggleAlwaysLiveWebSearch: (Boolean) -> Unit = {},
    onActivateExternalPreset: (FreeTierExternalModelPreset) -> Boolean = { false },
    workflowPipelines: List<AgentWorkflowPipeline> = emptyList(),
    isWorkflowBusy: Boolean = false,
    onSaveWorkflowPipeline: (String, WorkflowTriggerType, String, WorkflowAiStepType, String, WorkflowActionType) -> Unit = { _, _, _, _, _, _ -> },
    onToggleWorkflowPipeline: (String) -> Unit = {},
    onDeleteWorkflowPipeline: (String) -> Unit = {},
    onRunWorkflowPipelineNow: (AgentWorkflowPipeline, String) -> Unit = { _, _ -> },
    customAiBots: List<CustomAiBot> = emptyList(),
    isCustomBotBusy: Boolean = false,
    onCreateCustomAiBot: (String, String, String, String, Long) -> Unit = { _, _, _, _, _ -> },
    onDeleteCustomAiBot: (String) -> Unit = {},
    onRunCustomAiBotTask: (CustomAiBot, String) -> Unit = { _, _ -> },
    scamAlerts: List<ScamAlertEntry> = emptyList(),
    isScamScanBusy: Boolean = false,
    lastScamScanResult: ScamAlertEntry? = null,
    onToggleScamShield: (Boolean) -> Unit = {},
    onScanTextOrUrlForScam: (String) -> Unit = {},
    onDeleteScamAlert: (String) -> Unit = {},
    onClearScamAlerts: () -> Unit = {},
    dailyBriefings: List<DailyBriefingItem> = emptyList(),
    isBriefingBusy: Boolean = false,
    onGenerateDailyBriefingNow: (BriefingPeriod, Boolean) -> Unit = { _, _ -> },
    onSpeakDailyBriefing: (DailyBriefingItem) -> Unit = {},
    onDeleteDailyBriefing: (String) -> Unit = {},
    onUpdateBriefingSchedule: (Boolean, Int, Boolean, Int) -> Unit = { _, _, _, _ -> },
    videoStudioProjects: List<VideoStudioProject> = emptyList(),
    activeVideoProjectId: String? = null,
    videoStudioBusyRoles: Set<String> = emptySet(),
    isVideoStudioPipelineBusy: Boolean = false,
    isVideoThumbBusy: Boolean = false,
    isVideoExportingMp4: Boolean = false,
    videoExportProgress: Float = 0f,
    activeCharacterVoices: List<VideoStudioCharacterVoice> = emptyList(),
    onExportVideoMp4: (String) -> Unit = {},
    onSaveVideoMp4ToGallery: (String) -> Unit = {},
    onShareVideoMp4: (String) -> Unit = {},
    onCreateAndStartVideoProject: (String, VideoPlatform, Int, String, Int) -> Unit = { _, _, _, _, _ -> },
    onSelectVideoProject: (String) -> Unit = {},
    onDeleteVideoProject: (String) -> Unit = {},
    onRunVideoCrewBatch: (String, VideoCrewPhase?) -> Unit = { _, _ -> },
    onRunVideoCrewAgent: (String, VideoCrewRole) -> Unit = { _, _ -> },
    onApplyVideoCrewCorrection: (String, VideoCrewRole?, String) -> Unit = { _, _, _ -> },
    onGenerateVideoThumbnail: (String) -> Unit = {},
    onSpeakCharacterVoiceLine: (VideoStudioCharacterVoice) -> Unit = {},
    onPlayAllCharacterVoices: (String) -> Unit = {},
    onStopVoiceoverPlayback: () -> Unit = {},
    isAnalyzingRefVideo: Boolean = false,
    pendingRefAnalysis: com.example.ai.ReferenceVideoAnalysisResult? = null,
    refVideoErrorBn: String = "",
    onAnalyzeReferenceLink: (String, String, String?) -> Unit = { _, _, _ -> },
    onClearPendingRefAnalysis: () -> Unit = {},
    elevenLabsVoices: List<com.example.ai.ElevenLabsVoice> = emptyList(),
    elevenLabsQuota: com.example.ai.ElevenLabsQuota? = null,
    isElevenLabsBusy: Boolean = false,
    isElevenLabsSfxBusy: Boolean = false,
    elevenLabsStatusBn: String = "",
    elevenLabsErrorBn: String = "",
    onConnectElevenLabs: (String) -> Unit = {},
    onRefreshElevenLabsVoices: () -> Unit = {},
    onSelectElevenLabsVoice: (String) -> Unit = {},
    onSelectElevenLabsModel: (String) -> Unit = {},
    onToggleElevenLabsEnabled: (Boolean) -> Unit = {},
    onDisconnectElevenLabs: () -> Unit = {},
    onPreviewElevenLabsVoice: (String) -> Unit = {},
    onGenerateElevenLabsSfx: (String, Float) -> Unit = { _, _ -> },
    liveMonitor2D: LiveMonitor2DBinding = LiveMonitor2DBinding(),
    modifier: Modifier = Modifier
) {
    var activeSection by remember { mutableStateOf(requestedSection ?: HubSection.AVATAR_STUDIO) }

    LaunchedEffect(requestedSection) {
        if (requestedSection != null) {
            activeSection = requestedSection
            onClearRequestedSection()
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
                Text("স্মার্ট হাব ও অ্যাডভান্সড সিস্টেম", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "পোশাক ও হোম স্টুডিও, ৪টি এআই স্কোয়াড, ভিশন, AI ইমেজ, দোভাষী, SOS এবং অটো-রুটিন।",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HubSection.entries.forEach { sec ->
                        FilterChip(
                            selected = activeSection == sec,
                            onClick = { activeSection = sec },
                            label = { Text(sec.labelBn) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PriyaTeal,
                                selectedLabelColor = MidnightVoid,
                                containerColor = MidnightSurfaceVariant,
                                labelColor = TextSecondary
                            ),
                            modifier = Modifier.testTag(sec.tag)
                        )
                    }
                }
            }
        }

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
                        Text("ইনকামিং কল: $incomingCallerLabel", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onAnswerCall,
                                colors = ButtonDefaults.buttonColors(containerColor = PriyaEmerald, contentColor = MidnightVoid),
                                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("answer_call_button")
                            ) {
                                Icon(Icons.Filled.Call, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("রিসিভ")
                            }
                            Button(
                                onClick = onRejectCall,
                                colors = ButtonDefaults.buttonColors(containerColor = PriyaRose, contentColor = MidnightVoid),
                                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("reject_call_button")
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

        when (activeSection) {
            HubSection.AVATAR_STUDIO -> smartHubAvatarStudioSection(
                settings = settings,
                permissions = permissions,
                liveState = liveState,
                speechLevel = speechLevel,
                isTtsSpeaking = isTtsSpeaking,
                floatingCharacterVisible = floatingCharacterVisible,
                onSelectOutfit = onSelectAvatarOutfit,
                onImportCustomOutfit = onImportCustomOutfit,
                onToggleHomeAnimation = onToggleHomeAnimation,
                onToggleFloatingCharacter = onToggleFloatingCharacter,
                onOpenOverlaySettings = onOpenOverlaySettings,
                onPinHomeWidget = onPinHomeWidget,
                onSetWallpaper = onSetWallpaper,
                onTestCharacterMotion = onTestCharacterMotion
            )

            HubSection.AI_SQUAD -> smartHubAiSquadSection(
                squadTasks = squadTasks,
                squadBusyState = squadBusyState,
                onAssignTask = onAssignSquadTask,
                onDeleteTask = onDeleteSquadTask,
                onClearTasks = onClearSquadTasks
            )

            HubSection.AI_VISION -> smartHubAiVisionSection(
                settings = settings,
                permissions = permissions,
                floatingOrbVisible = floatingOrbVisible,
                isVisionBusy = isVisionBusy,
                lastVisionResult = lastVisionResult,
                isDocBusy = isDocBusy,
                lastDocumentScan = lastDocumentScan,
                imageGenState = imageGenState,
                interpreterTurns = interpreterTurns,
                isInterpreterBusy = isInterpreterBusy,
                isRecordingMeeting = isRecordingMeeting,
                meetingElapsedSeconds = meetingElapsedSeconds,
                isMeetingBusy = isMeetingBusy,
                lastMeetingSummary = lastMeetingSummary,
                onToggleFloatingOrb = onToggleFloatingOrb,
                onOpenOverlaySettings = onOpenOverlaySettings,
                onTranslateCurrentScreen = onTranslateCurrentScreen,
                onAnalyzeCameraBitmap = onAnalyzeCameraBitmap,
                onAnalyzePickedUri = onAnalyzePickedUri,
                onClearVisionResult = onClearVisionResult,
                onScanDocumentBitmap = onScanDocumentBitmap,
                onScanDocumentUri = onScanDocumentUri,
                onSaveScannedBillToFinance = onSaveScannedBillToFinance,
                onCreateReminderFromScan = onCreateReminder,
                onClearDocumentScan = onClearDocumentScan,
                onGenerateAiImage = onGenerateAiImage,
                onSaveGeneratedImage = onSaveGeneratedImage,
                onShareGeneratedImage = onShareGeneratedImage,
                onTranslateInterpreterTurn = onTranslateInterpreterTurn,
                onClearInterpreterTurns = onClearInterpreterTurns,
                onToggleMeetingRecording = onToggleMeetingRecording,
                onSaveMeetingSummaryToNotes = onSaveMeetingSummaryToNotes,
                onClearMeetingSummary = onClearMeetingSummary
            )

            HubSection.SECURITY -> smartHubSecuritySection(
                settings = settings,
                permissions = permissions,
                voiceEnrollmentState = voiceEnrollmentState,
                antiTheftState = antiTheftState,
                sosActiveMessage = sosActiveMessage,
                intruderLogs = intruderLogs,
                appUsageStats = appUsageStats,
                onToggleOwnerVoiceLock = onToggleOwnerVoiceLock,
                onToggleAntiNoiseStrict = onToggleAntiNoiseStrict,
                onSetVoiceMatchThreshold = onSetVoiceMatchThreshold,
                onRecordVoiceSample = onRecordVoiceSample,
                onTestOwnerVoiceMatch = onTestOwnerVoiceMatch,
                onClearVoiceprint = onClearVoiceprint,
                onUpdateSosConfig = onUpdateSosConfig,
                onTriggerSosNow = onTriggerSosNow,
                onStopSosAlert = onStopSosAlert,
                onSetPocketGuard = onSetPocketGuard,
                onSetChargerGuard = onSetChargerGuard,
                onSetMotionGuard = onSetMotionGuard,
                onStopAntiTheftAlarm = onStopAntiTheftAlarm,
                onToggleIntruderSelfie = onToggleIntruderSelfie,
                onDeleteIntruderLog = onDeleteIntruderLog,
                onClearIntruderLogs = onClearIntruderLogs,
                onTestIntruderCapture = onTestIntruderCapture,
                onRequestCameraPermission = onRequestCameraPermission,
                onStartFocusSession = onStartFocusSession,
                onStopFocusSession = onStopFocusSession,
                onSetAppDailyLimit = onSetAppDailyLimit,
                onRefreshUsageStats = onRefreshUsageStats
            )

            HubSection.FINANCE -> smartHubFinanceSection(
                settings = settings,
                financeTransactions = financeTransactions,
                voiceNotes = voiceNotes,
                reminders = reminders,
                onToggleFinanceAutoTrack = onToggleFinanceAutoTrack,
                onAddManualFinance = onAddManualFinance,
                onDeleteFinance = onDeleteFinance,
                onAddVoiceNote = onAddVoiceNote,
                onDeleteVoiceNote = onDeleteVoiceNote,
                onCreateReminder = onCreateReminder,
                onToggleReminderCompleted = onToggleReminderCompleted,
                onDeleteReminder = onDeleteReminder
            )

            HubSection.AUTOMATION -> smartHubAutomationSection(
                currentWifiSsid = currentWifiSsid,
                smartRules = smartRules,
                memories = memories,
                onAddWifiRule = onAddWifiRule,
                onAddLocationRule = onAddLocationRule,
                onToggleRule = onToggleRule,
                onDeleteRule = onDeleteRule,
                onEvaluateRulesNow = onEvaluateRulesNow,
                onRunRoutineMacro = onRunRoutineMacro,
                onAddMemory = onAddMemory,
                onDeleteMemory = onDeleteMemory
            )

            HubSection.REMOTE -> smartHubRemoteControlSection(
                currentDeviceId = currentDeviceId,
                currentDeviceName = currentDeviceName,
                isScreenSharingLocally = isScreenSharingLocally,
                onStartLocalScreenShare = onStartLocalScreenShare,
                onStopLocalScreenShare = onStopLocalScreenShare,
                onSendCommand = onSendRemoteCommand
            )

            HubSection.OMNICHANNEL -> smartHubOmnichannelSection(
                omnichannelMessages = omnichannelMessages,
                onAddOmnichannelMessage = onAddOmnichannelMessage
            )

            HubSection.AI_API_VAULT -> smartHubAiApiVaultSection(
                settings = settings,
                savedAiKeys = savedAiKeys,
                isCheckingAiKey = isCheckingAiKey,
                lastKeyInspection = lastKeyInspection,
                isSandboxTestingKey = isSandboxTestingKey,
                sandboxTestReply = sandboxTestReply,
                onDetectKeyHint = onDetectAiKeyHint,
                onInspectAndAddKey = onInspectAndAddAiKey,
                onReverifyKey = onReverifyAiKey,
                onSetActiveCustomAiKey = onSetActiveCustomAiKey,
                onUpdateKeyModel = onUpdateAiKeyModel,
                onDeleteKey = onDeleteAiKey,
                onTestSandboxWithKey = onTestSandboxWithKey,
                onClearInspection = onClearKeyInspection,
                onSelectBuiltInFreeModel = onSelectBuiltInFreeModel,
                onToggleAlwaysLiveWebSearch = onToggleAlwaysLiveWebSearch,
                onActivateExternalPreset = onActivateExternalPreset
            )

            HubSection.WORKFLOWS -> smartHubWorkflowSection(
                pipelines = workflowPipelines,
                isWorkflowBusy = isWorkflowBusy,
                onSavePipeline = onSaveWorkflowPipeline,
                onTogglePipeline = onToggleWorkflowPipeline,
                onDeletePipeline = onDeleteWorkflowPipeline,
                onRunPipelineNow = onRunWorkflowPipelineNow
            )

            HubSection.CUSTOM_BOTS -> smartHubCustomBotsSection(
                customBots = customAiBots,
                squadTasks = squadTasks,
                isCustomBotBusy = isCustomBotBusy,
                onCreateBot = onCreateCustomAiBot,
                onDeleteBot = onDeleteCustomAiBot,
                onRunBotTask = onRunCustomAiBotTask,
                onDeleteTask = onDeleteSquadTask
            )

            HubSection.SCAM_SHIELD -> smartHubScamShieldSection(
                settings = settings,
                scamAlerts = scamAlerts,
                isScamScanBusy = isScamScanBusy,
                lastScamScanResult = lastScamScanResult,
                onToggleScamShield = onToggleScamShield,
                onScanTextOrUrl = onScanTextOrUrlForScam,
                onDeleteScamAlert = onDeleteScamAlert,
                onClearScamAlerts = onClearScamAlerts
            )

            HubSection.SMART_BRIEFING -> smartHubBriefingSection(
                settings = settings,
                briefings = dailyBriefings,
                isBriefingBusy = isBriefingBusy,
                onGenerateBriefingNow = onGenerateDailyBriefingNow,
                onSpeakBriefing = onSpeakDailyBriefing,
                onDeleteBriefing = onDeleteDailyBriefing,
                onUpdateSchedule = onUpdateBriefingSchedule
            )

            HubSection.VIDEO_STUDIO -> smartHubVideoStudioSection(
                settings = settings,
                elevenLabsVoices = elevenLabsVoices,
                elevenLabsQuota = elevenLabsQuota,
                isElevenLabsBusy = isElevenLabsBusy,
                isElevenLabsSfxBusy = isElevenLabsSfxBusy,
                elevenLabsStatusBn = elevenLabsStatusBn,
                elevenLabsErrorBn = elevenLabsErrorBn,
                onConnectElevenLabs = onConnectElevenLabs,
                onRefreshElevenLabsVoices = onRefreshElevenLabsVoices,
                onSelectElevenLabsVoice = onSelectElevenLabsVoice,
                onSelectElevenLabsModel = onSelectElevenLabsModel,
                onToggleElevenLabsEnabled = onToggleElevenLabsEnabled,
                onDisconnectElevenLabs = onDisconnectElevenLabs,
                onPreviewElevenLabsVoice = onPreviewElevenLabsVoice,
                onGenerateElevenLabsSfx = onGenerateElevenLabsSfx,
                projects = videoStudioProjects,
                activeProjectId = activeVideoProjectId,
                busyRoles = videoStudioBusyRoles,
                isPipelineBusy = isVideoStudioPipelineBusy,
                isThumbBusy = isVideoThumbBusy,
                isExportingMp4 = isVideoExportingMp4,
                exportProgress = videoExportProgress,
                activeCharacterVoices = activeCharacterVoices,
                onExportVideoMp4 = onExportVideoMp4,
                onSaveVideoMp4ToGallery = onSaveVideoMp4ToGallery,
                onShareVideoMp4 = onShareVideoMp4,
                onCreateAndRunProject = onCreateAndStartVideoProject,
                onSelectProject = onSelectVideoProject,
                onDeleteProject = onDeleteVideoProject,
                onRunFullCrew = onRunVideoCrewBatch,
                onRunSingleAgent = onRunVideoCrewAgent,
                onApplyCorrection = onApplyVideoCrewCorrection,
                onGenerateThumbnail = onGenerateVideoThumbnail,
                onSpeakCharacterLine = onSpeakCharacterVoiceLine,
                onPlayAllVoices = onPlayAllCharacterVoices,
                onStopVoicePlayback = onStopVoiceoverPlayback,
                isAnalyzingRefVideo = isAnalyzingRefVideo,
                pendingRefAnalysis = pendingRefAnalysis,
                refVideoErrorBn = refVideoErrorBn,
                onAnalyzeReferenceLink = onAnalyzeReferenceLink,
                onClearPendingRefAnalysis = onClearPendingRefAnalysis
            )

            HubSection.LIVE_MONITOR_2D -> smartHubLiveMonitorSection(
                settings = settings,
                permissions = permissions,
                floatingOrbVisible = floatingOrbVisible,
                isScreenSharingLocally = isScreenSharingLocally,
                binding = liveMonitor2D,
                elevenLabsVoices = elevenLabsVoices,
                elevenLabsStatusBn = elevenLabsStatusBn,
                elevenLabsErrorBn = elevenLabsErrorBn,
                onToggleFloatingOrb = onToggleFloatingOrb,
                onOpenOverlaySettings = onOpenOverlaySettings,
                onStartLocalScreenShare = onStartLocalScreenShare,
                onStopLocalScreenShare = onStopLocalScreenShare,
                onStopAudio = onStopVoiceoverPlayback,
                onToggleElevenLabsEnabled = onToggleElevenLabsEnabled,
                onSelectElevenLabsVoice = onSelectElevenLabsVoice,
                onOpenVideoStudioElevenLabs = { activeSection = HubSection.VIDEO_STUDIO }
            )
        }
    }
}
