package com.example.ui

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.async
import com.example.ai.ImageAspectOption
import com.example.data.AiSquadAgent
import com.example.data.AiSquadTaskItem
import com.example.data.AntiTheftState
import com.example.data.AppStateBus
import com.example.data.AppUsageLimit
import com.example.data.AppUsageStat
import com.example.data.AssistantSettings
import com.example.data.AssistantVoice
import com.example.data.AutoReplyMediaItem
import com.example.data.AutoReplyMediaType
import com.example.data.AutoReplyStatus
import com.example.data.CapturedMessage
import com.example.data.ContactReplyProfile
import com.example.data.ConversationEntry
import com.example.data.DocumentScanResult
import com.example.data.FinanceTransaction
import com.example.data.FinanceType
import com.example.data.ImageGenUiState
import com.example.data.InstalledAppInfo
import com.example.data.InterpreterLanguage
import com.example.data.InterpreterTurn
import com.example.data.IntruderLogEntry
import com.example.data.LiveVoiceState
import com.example.data.MeetingSummaryResult
import com.example.data.MemoryItem
import android.appwidget.AppWidgetManager
import com.example.data.PriyaAvatarOutfit
import com.example.data.PriyaBehaviorMode
import com.example.data.SmartReminder
import com.example.data.SmartRule
import com.example.data.VoiceGateStatus
import com.example.data.VoiceNote
import com.example.data.OmnichannelMessage
import com.example.data.OmnichannelPlatform
import com.example.data.AgentWorkflowPipeline
import com.example.data.AiKeyProvider
import com.example.data.ApiKeyStatus
import com.example.data.BriefingPeriod
import com.example.data.BuiltInFreeAiModel
import com.example.data.CustomAiBot
import com.example.data.DailyBriefingItem
import com.example.data.FreeTierExternalModelPreset
import com.example.data.KeyInspectionResult
import com.example.data.SavedAiApiKey
import com.example.data.ScamAlertEntry
import com.example.data.ThreatRiskLevel
import com.example.data.WorkflowActionType
import com.example.data.WorkflowAiStepType
import com.example.data.WorkflowTriggerType
import com.example.device.GalleryMediaHelper
import com.example.device.PriyaWallpaperHelper
import com.example.device.PriyaWallpaperTarget
import com.example.di.PriyaAppGraph
import com.example.widget.PriyaCharacterWidgetProvider
import java.io.File
import com.example.security.VoiceprintSample
import com.example.service.PriyaAccessibilityService
import com.example.service.PriyaNotificationListenerService
import com.example.service.PriyaVoiceForegroundService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class SystemPermissionsStatus(
    val accessibilityEnabled: Boolean = false,
    val notificationAccessEnabled: Boolean = false,
    val overlayGranted: Boolean = false,
    val batteryUnrestricted: Boolean = false,
    val usageStatsGranted: Boolean = false,
    val cameraGranted: Boolean = false
)

data class VoiceEnrollmentUiState(
    val isEnrolling: Boolean = false,
    val isTesting: Boolean = false,
    val completedSamples: Int = 0,
    val targetSamples: Int = 3,
    val progress: Float = 0f,
    val lastTestResultBn: String? = null
)

class PriyaViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val graph = PriyaAppGraph.get(appContext)

    val settings: StateFlow<AssistantSettings> = graph.settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), AssistantSettings())

    val memories: StateFlow<List<MemoryItem>> = graph.settingsRepository.memoriesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val voiceNotes: StateFlow<List<VoiceNote>> = graph.settingsRepository.voiceNotesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val reminders: StateFlow<List<SmartReminder>> = graph.settingsRepository.remindersFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val financeTransactions: StateFlow<List<FinanceTransaction>> = graph.settingsRepository.financeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val intruderLogs: StateFlow<List<IntruderLogEntry>> = graph.settingsRepository.intrudersFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val smartRules: StateFlow<List<SmartRule>> = graph.settingsRepository.smartRulesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val usageLimits: StateFlow<List<AppUsageLimit>> = graph.settingsRepository.usageLimitsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val squadTasks: StateFlow<List<AiSquadTaskItem>> = graph.settingsRepository.squadTasksFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val contactProfiles: StateFlow<List<ContactReplyProfile>> = graph.settingsRepository.contactProfilesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val autoReplyMediaPool: StateFlow<List<AutoReplyMediaItem>> = graph.settingsRepository.autoReplyMediaPoolFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val omnichannelMessages: StateFlow<List<OmnichannelMessage>> = graph.settingsRepository.omnichannelMessagesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val savedAiKeys: StateFlow<List<SavedAiApiKey>> = graph.settingsRepository.savedAiKeysFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val workflowPipelines: StateFlow<List<AgentWorkflowPipeline>> = graph.settingsRepository.workflowPipelinesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val customAiBots: StateFlow<List<CustomAiBot>> = graph.settingsRepository.customAiBotsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val scamAlerts: StateFlow<List<ScamAlertEntry>> = graph.settingsRepository.scamAlertsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val dailyBriefings: StateFlow<List<DailyBriefingItem>> = graph.settingsRepository.dailyBriefingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    private val _isWorkflowBusy = MutableStateFlow(false)
    val isWorkflowBusy: StateFlow<Boolean> = _isWorkflowBusy.asStateFlow()

    private val _isCustomBotBusy = MutableStateFlow(false)
    val isCustomBotBusy: StateFlow<Boolean> = _isCustomBotBusy.asStateFlow()

    private val _isScamScanBusy = MutableStateFlow(false)
    val isScamScanBusy: StateFlow<Boolean> = _isScamScanBusy.asStateFlow()

    private val _lastScamScanResult = MutableStateFlow<ScamAlertEntry?>(null)
    val lastScamScanResult: StateFlow<ScamAlertEntry?> = _lastScamScanResult.asStateFlow()

    private val _isBriefingBusy = MutableStateFlow(false)
    val isBriefingBusy: StateFlow<Boolean> = _isBriefingBusy.asStateFlow()

    val videoStudioProjects: StateFlow<List<com.example.data.VideoStudioProject>> =
        graph.settingsRepository.videoStudioProjectsFlow
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    private val _activeVideoProjectId = MutableStateFlow<String?>(null)
    val activeVideoProjectId: StateFlow<String?> = _activeVideoProjectId.asStateFlow()

    private val _videoStudioBusyRoles = MutableStateFlow<Set<String>>(emptySet())
    val videoStudioBusyRoles: StateFlow<Set<String>> = _videoStudioBusyRoles.asStateFlow()

    private val _isVideoStudioPipelineBusy = MutableStateFlow(false)
    val isVideoStudioPipelineBusy: StateFlow<Boolean> = _isVideoStudioPipelineBusy.asStateFlow()

    private val _isVideoThumbBusy = MutableStateFlow(false)
    val isVideoThumbBusy: StateFlow<Boolean> = _isVideoThumbBusy.asStateFlow()

    private val _isVideoExportingMp4 = MutableStateFlow(false)
    val isVideoExportingMp4: StateFlow<Boolean> = _isVideoExportingMp4.asStateFlow()

    private val _videoExportProgress = MutableStateFlow(0f)
    val videoExportProgress: StateFlow<Float> = _videoExportProgress.asStateFlow()

    private val _isAnalyzingRefVideo = MutableStateFlow(false)
    val isAnalyzingRefVideo: StateFlow<Boolean> = _isAnalyzingRefVideo.asStateFlow()

    private val _lastRefVideoAnalysis = MutableStateFlow<com.example.ai.ReferenceVideoAnalysisResult?>(null)
    val lastRefVideoAnalysis: StateFlow<com.example.ai.ReferenceVideoAnalysisResult?> = _lastRefVideoAnalysis.asStateFlow()

    private val _refVideoErrorBn = MutableStateFlow("")
    val refVideoErrorBn: StateFlow<String> = _refVideoErrorBn.asStateFlow()

    private val _elevenLabsVoices = MutableStateFlow<List<com.example.ai.ElevenLabsVoice>>(emptyList())
    val elevenLabsVoices: StateFlow<List<com.example.ai.ElevenLabsVoice>> = _elevenLabsVoices.asStateFlow()

    private val _isElevenLabsBusy = MutableStateFlow(false)
    val isElevenLabsBusy: StateFlow<Boolean> = _isElevenLabsBusy.asStateFlow()

    private val _elevenLabsStatusBn = MutableStateFlow("")
    val elevenLabsStatusBn: StateFlow<String> = _elevenLabsStatusBn.asStateFlow()

    private val _elevenLabsErrorBn = MutableStateFlow("")
    val elevenLabsErrorBn: StateFlow<String> = _elevenLabsErrorBn.asStateFlow()

    private val _elevenLabsQuota = MutableStateFlow<com.example.ai.ElevenLabsQuota?>(null)
    val elevenLabsQuota: StateFlow<com.example.ai.ElevenLabsQuota?> = _elevenLabsQuota.asStateFlow()

    private val _isElevenLabsSfxBusy = MutableStateFlow(false)
    val isElevenLabsSfxBusy: StateFlow<Boolean> = _isElevenLabsSfxBusy.asStateFlow()

    private val _isCloningElevenLabsVoice = MutableStateFlow(false)
    val isCloningElevenLabsVoice: StateFlow<Boolean> = _isCloningElevenLabsVoice.asStateFlow()

    val monitor2DProjects: StateFlow<List<com.example.data.Monitor2DExplainerProject>> =
        graph.settingsRepository.liveMonitor2DProjectsFlow
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    private val _activeMonitor2DProjectId = MutableStateFlow<String?>(null)
    val activeMonitor2DProjectId: StateFlow<String?> = _activeMonitor2DProjectId.asStateFlow()

    private val _isGeneratingMonitor2D = MutableStateFlow(false)
    val isGeneratingMonitor2D: StateFlow<Boolean> = _isGeneratingMonitor2D.asStateFlow()

    private val _monitor2DStatusBn = MutableStateFlow("")
    val monitor2DStatusBn: StateFlow<String> = _monitor2DStatusBn.asStateFlow()

    private val _isExportingMonitor2DMp4 = MutableStateFlow(false)
    val isExportingMonitor2DMp4: StateFlow<Boolean> = _isExportingMonitor2DMp4.asStateFlow()

    private val _monitor2DExportProgress = MutableStateFlow(0f)
    val monitor2DExportProgress: StateFlow<Float> = _monitor2DExportProgress.asStateFlow()

    private val _monitor2DPlayingProjectId = MutableStateFlow<String?>(null)
    val monitor2DPlayingProjectId: StateFlow<String?> = _monitor2DPlayingProjectId.asStateFlow()

    private val _monitor2DActiveSceneIndex = MutableStateFlow(0)
    val monitor2DActiveSceneIndex: StateFlow<Int> = _monitor2DActiveSceneIndex.asStateFlow()

    private val _monitor2DVoiceSpeaking = MutableStateFlow(false)
    val monitor2DVoiceSpeaking: StateFlow<Boolean> = _monitor2DVoiceSpeaking.asStateFlow()

    private var monitor2DPlaybackJob: kotlinx.coroutines.Job? = null

    private val _monitorScreenBitmap = MutableStateFlow<Bitmap?>(null)
    val monitorScreenBitmap: StateFlow<Bitmap?> = _monitorScreenBitmap.asStateFlow()

    private val _monitorScreenSummary = MutableStateFlow("")
    val monitorScreenSummary: StateFlow<String> = _monitorScreenSummary.asStateFlow()

    private val _isCheckingAiKey = MutableStateFlow(false)
    val isCheckingAiKey: StateFlow<Boolean> = _isCheckingAiKey.asStateFlow()

    private val _lastKeyInspection = MutableStateFlow<KeyInspectionResult?>(null)
    val lastKeyInspection: StateFlow<KeyInspectionResult?> = _lastKeyInspection.asStateFlow()

    private val _isSandboxTestingKey = MutableStateFlow(false)
    val isSandboxTestingKey: StateFlow<Boolean> = _isSandboxTestingKey.asStateFlow()

    private val _sandboxTestReply = MutableStateFlow<String?>(null)
    val sandboxTestReply: StateFlow<String?> = _sandboxTestReply.asStateFlow()

    fun detectAiKeyHint(rawKey: String, customBaseUrl: String = ""): AiKeyProvider =
        graph.universalAiKeyManager.detectProviderHint(rawKey, customBaseUrl)

    fun inspectAndAddAiKey(
        rawKey: String,
        label: String = "",
        customBaseUrl: String = "",
        explicitProvider: AiKeyProvider? = null
    ) {
        if (_isCheckingAiKey.value) return
        _isCheckingAiKey.value = true
        viewModelScope.launch {
            try {
                val res = graph.universalAiKeyManager.inspectAndAutoSaveKey(
                    rawKey = rawKey,
                    customLabel = label,
                    customBaseUrl = customBaseUrl,
                    explicitProvider = explicitProvider
                )
                _lastKeyInspection.value = res
                _statusBanner.value = if (res.status == ApiKeyStatus.ACTIVE && res.autoAdded) {
                    "${res.detectedProvider.displayNameBn} অ্যাক্টিভ এবং অটো-অ্যাড হয়েছে ✅"
                } else {
                    "${res.detectedProvider.displayNameBn}: ${res.statusMessageBn}"
                }
            } finally {
                _isCheckingAiKey.value = false
            }
        }
    }

    fun reverifySavedAiKey(item: SavedAiApiKey) {
        if (_isCheckingAiKey.value) return
        _isCheckingAiKey.value = true
        viewModelScope.launch {
            try {
                val res = graph.universalAiKeyManager.reverifySavedKey(item)
                _lastKeyInspection.value = res
                _statusBanner.value = "${item.label}: ${res.status.labelBn}"
            } finally {
                _isCheckingAiKey.value = false
            }
        }
    }

    fun setActiveCustomAiKey(keyId: String) {
        viewModelScope.launch {
            graph.settingsRepository.setActiveCustomAiKeyId(keyId)
            val chosen = savedAiKeys.value.firstOrNull { it.id == keyId }
            _statusBanner.value = if (chosen != null) {
                "প্রিয়া চ্যাট ইঞ্জিন এখন: ${chosen.label} (${chosen.selectedModel})"
            } else {
                val builtIn = BuiltInFreeAiModel.fromId(settings.value.selectedBuiltInModelId)
                "সক্রিয় ফ্রি মডেল: ${builtIn.displayNameBn}"
            }
        }
    }

    fun selectBuiltInFreeModel(model: BuiltInFreeAiModel) {
        viewModelScope.launch {
            graph.settingsRepository.setSelectedBuiltInModelId(model.id)
            _statusBanner.value = "এআই মডেল সুইচ হয়েছে: ${model.displayNameBn} ✅"
        }
    }

    fun setAlwaysLiveWebSearch(enabled: Boolean) {
        viewModelScope.launch {
            graph.settingsRepository.setAlwaysLiveWebSearch(enabled)
            _statusBanner.value = if (enabled) {
                "রিয়েল-টাইম Google ইন্টারনেট সার্চ চালু ও সেভ করা হয়েছে ✅"
            } else {
                "অটো Google ইন্টারনেট সার্চ বন্ধ করা হয়েছে (প্রয়োজনে এখনো সার্চ করবে)।"
            }
        }
    }

    fun activateExternalPresetIfAvailable(preset: FreeTierExternalModelPreset): Boolean {
        val matchingKey = savedAiKeys.value.firstOrNull {
            it.provider == preset.provider && it.status == ApiKeyStatus.ACTIVE
        } ?: return false
        viewModelScope.launch {
            graph.settingsRepository.updateSavedAiKeyModel(matchingKey.id, preset.modelId)
            graph.settingsRepository.setActiveCustomAiKeyId(matchingKey.id)
            _statusBanner.value = "ফ্রি-টিয়ার মডেলে সুইচ হয়েছে: ${preset.displayNameBn} ✅"
        }
        return true
    }

    fun updateSavedAiKeyModel(keyId: String, model: String) {
        viewModelScope.launch {
            graph.settingsRepository.updateSavedAiKeyModel(keyId, model)
            _statusBanner.value = "মডেল আপডেট হয়েছে: $model"
        }
    }

    fun deleteSavedAiKey(keyId: String) {
        viewModelScope.launch {
            graph.settingsRepository.deleteSavedAiKey(keyId)
            _statusBanner.value = "API Key ভল্ট থেকে মুছে ফেলা হয়েছে।"
        }
    }

    fun testSandboxWithSavedKey(item: SavedAiApiKey, prompt: String) {
        if (_isSandboxTestingKey.value) return
        _isSandboxTestingKey.value = true
        _sandboxTestReply.value = null
        viewModelScope.launch {
            try {
                val result = graph.universalAiKeyManager.testChatWithSavedKey(item, prompt)
                _sandboxTestReply.value = result.fold(
                    onSuccess = { reply -> "[${item.provider.displayNameBn} • ${item.selectedModel}]\n$reply" },
                    onFailure = { err -> "টেস্ট ব্যর্থ: ${err.localizedMessage ?: "অজানা ত্রুটি"}" }
                )
            } finally {
                _isSandboxTestingKey.value = false
            }
        }
    }

    fun clearKeyInspectionState() {
        _lastKeyInspection.value = null
        _sandboxTestReply.value = null
    }

    fun addOmnichannelMessage(platform: OmnichannelPlatform, senderName: String, text: String) {
        viewModelScope.launch {
            val msg = OmnichannelMessage(
                id = UUID.randomUUID().toString(),
                platform = platform,
                senderName = senderName.trim().ifEmpty { "অজানা" },
                messageText = text.trim(),
                timestampMillis = System.currentTimeMillis(),
                isIncoming = true,
                status = "সক্রিয়"
            )
            graph.settingsRepository.addOmnichannelMessage(msg)
            _statusBanner.value = "${platform.labelBn} থেকে নতুন মেসেজ রিসিভ হয়েছে।"
        }
    }

    private val _squadBusyState = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val squadBusyState: StateFlow<Map<String, Boolean>> = _squadBusyState.asStateFlow()

    val liveState: StateFlow<LiveVoiceState> = AppStateBus.liveState
    val activeSquadSpeaker: StateFlow<AiSquadAgent?> = AppStateBus.activeSquadSpeaker
    val conversations: StateFlow<List<ConversationEntry>> = AppStateBus.conversations
    val capturedMessages: StateFlow<List<CapturedMessage>> = AppStateBus.capturedMessages
    val wakeWordServiceRunning: StateFlow<Boolean> = AppStateBus.wakeWordServiceRunning
    val wakeWordListening: StateFlow<Boolean> = AppStateBus.wakeWordListening
    val floatingOrbVisible: StateFlow<Boolean> = AppStateBus.floatingOrbVisible
    val floatingCharacterVisible: StateFlow<Boolean> = AppStateBus.floatingCharacterVisible
    val lastVisionResult: StateFlow<String?> = AppStateBus.lastVisionResult
    val lastDocumentScan: StateFlow<DocumentScanResult?> = AppStateBus.lastDocumentScan
    val lastMeetingSummary: StateFlow<MeetingSummaryResult?> = AppStateBus.lastMeetingSummary
    val interpreterTurns: StateFlow<List<InterpreterTurn>> = AppStateBus.interpreterTurns
    val antiTheftState: StateFlow<AntiTheftState> = AppStateBus.antiTheftState
    val incomingCallerLabel: StateFlow<String?> = AppStateBus.incomingCallerLabel
    val sosActiveMessage: StateFlow<String?> = AppStateBus.sosActiveMessage
    val voiceGateStatus: StateFlow<VoiceGateStatus> = AppStateBus.voiceGateStatus
    val isTextBusy: StateFlow<Boolean> = graph.voiceManager.isTextBusy
    val imageGenState: StateFlow<ImageGenUiState> = graph.imageGenerator.uiState
    val isRecordingMeeting: StateFlow<Boolean> = graph.meetingRecorderManager.isRecording
    val meetingElapsedSeconds: StateFlow<Int> = graph.meetingRecorderManager.elapsedSeconds

    private val _voiceEnrollmentState = MutableStateFlow(VoiceEnrollmentUiState())
    val voiceEnrollmentState: StateFlow<VoiceEnrollmentUiState> = _voiceEnrollmentState.asStateFlow()
    private val draftVoiceSamples = mutableListOf<VoiceprintSample>()

    private val _isVisionBusy = MutableStateFlow(false)
    val isVisionBusy: StateFlow<Boolean> = _isVisionBusy.asStateFlow()

    private val _isDocBusy = MutableStateFlow(false)
    val isDocBusy: StateFlow<Boolean> = _isDocBusy.asStateFlow()

    private val _isMeetingBusy = MutableStateFlow(false)
    val isMeetingBusy: StateFlow<Boolean> = _isMeetingBusy.asStateFlow()

    private val _isInterpreterBusy = MutableStateFlow(false)
    val isInterpreterBusy: StateFlow<Boolean> = _isInterpreterBusy.asStateFlow()

    private val _appUsageStats = MutableStateFlow<List<AppUsageStat>>(emptyList())
    val appUsageStats: StateFlow<List<AppUsageStat>> = _appUsageStats.asStateFlow()

    private val _currentWifiSsid = MutableStateFlow<String?>(null)
    val currentWifiSsid: StateFlow<String?> = _currentWifiSsid.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _permissionsStatus = MutableStateFlow(SystemPermissionsStatus())
    val permissionsStatus: StateFlow<SystemPermissionsStatus> = _permissionsStatus.asStateFlow()

    val incomingScreenShareRequest: StateFlow<Boolean> = graph.remoteControllerSync.incomingScreenShareRequest
    val isScreenSharingLocally: StateFlow<Boolean> = com.example.remote.ScreenShareForegroundService.isSharing

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    init {
        refreshInstalledApps()
        refreshSystemPermissions()
        refreshWellbeingAndAutomation()
        graph.callManager.startListening()
        graph.smartAutomationManager.startMonitoring()
        graph.remoteControllerSync.startSync()
        viewModelScope.launch(Dispatchers.IO) {
            kotlinx.coroutines.delay(1_500L)
            runCatching { graph.advancedSystemsEngine.checkProactiveScheduledBriefing() }
        }
    }

    fun dismissScreenShareRequest() {
        graph.remoteControllerSync.dismissScreenShareRequest()
    }

    fun stopLocalScreenShare() {
        com.example.remote.ScreenShareForegroundService.stop(appContext)
        graph.remoteControllerSync.setScreenShareState(
            requested = false,
            accepted = false,
            active = false,
            clearFrame = true
        )
        _statusBanner.value = "লাইভ স্ক্রিন শেয়ার বন্ধ করা হয়েছে।"
    }

    fun sendRemoteControlCommand(targetDeviceId: String, action: String, x: Float = 0f, y: Float = 0f, extraText: String = "") {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                graph.remoteControllerSync.sendAdminCommand(targetDeviceId, action, x, y, extraText)
                if (action != "TAP" && action != "SWIPE") {
                    _statusBanner.value = "রিমোট কমান্ড পাঠানো হয়েছে ($action)"
                }
            } catch (e: Exception) {
                _statusBanner.value = "রিমোট কমান্ড পাঠানো ব্যর্থ: ${e.localizedMessage}"
            }
        }
    }

    fun refreshInstalledApps() {
        viewModelScope.launch(Dispatchers.IO) {
            _installedApps.value = graph.deviceController.getInstalledLaunchableApps()
        }
    }

    fun refreshSystemPermissions() {
        val overlay = Settings.canDrawOverlays(appContext)
        val pm = appContext.getSystemService(Context.POWER_SERVICE) as PowerManager
        val batteryUnrestricted = pm.isIgnoringBatteryOptimizations(appContext.packageName)
        val accessibility = isAccessibilityServiceEnabled() || AppStateBus.accessibilityConnected.value
        val notificationAccess = isNotificationListenerEnabled() || AppStateBus.notificationAccessConnected.value
        val usageStats = graph.focusGuardManager.hasUsageStatsPermission()
        val camera = androidx.core.content.ContextCompat.checkSelfPermission(
            appContext,
            android.Manifest.permission.CAMERA
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED

        AppStateBus.setOverlayGranted(overlay)
        _permissionsStatus.value = SystemPermissionsStatus(
            accessibilityEnabled = accessibility,
            notificationAccessEnabled = notificationAccess,
            overlayGranted = overlay,
            batteryUnrestricted = batteryUnrestricted,
            usageStatsGranted = usageStats,
            cameraGranted = camera
        )
    }

    fun refreshWellbeingAndAutomation() {
        viewModelScope.launch(Dispatchers.IO) {
            _appUsageStats.value = graph.focusGuardManager.getTopSocialAndLimitedAppStats()
            _currentWifiSsid.value = graph.smartAutomationManager.getCurrentWifiSsid()
        }
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val expected = ComponentName(appContext, PriyaAccessibilityService::class.java).flattenToString()
        val enabled = Settings.Secure.getString(
            appContext.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ).orEmpty()
        return enabled.split(':').any { it.equals(expected, ignoreCase = true) }
    }

    private fun isNotificationListenerEnabled(): Boolean {
        val expected = ComponentName(appContext, PriyaNotificationListenerService::class.java).flattenToString()
        val enabled = Settings.Secure.getString(
            appContext.contentResolver,
            "enabled_notification_listeners"
        ).orEmpty()
        return enabled.split(':').any { it.equals(expected, ignoreCase = true) }
    }

    fun toggleLiveVoiceSession() {
        val current = liveState.value
        if (current is LiveVoiceState.Idle || current is LiveVoiceState.Error) {
            graph.voiceManager.startLiveVoiceSession()
        } else {
            graph.voiceManager.stopLiveVoiceSession()
        }
    }

    fun sendTextCommand(text: String, liveCameraBitmap: Bitmap? = null) =
        graph.voiceManager.sendTextCommand(text, liveCameraBitmap)

    fun sendChatMediaUri(uri: Uri, caption: String = "") =
        graph.voiceManager.sendMediaToPriyaChat(uri, caption)

    fun sendLiveCameraFrame(bitmap: Bitmap) =
        graph.voiceManager.sendLiveCameraFrameToVoice(bitmap)

    fun setBehaviorMode(mode: PriyaBehaviorMode, customPrompt: String = "") {
        viewModelScope.launch {
            graph.settingsRepository.setBehaviorMode(mode, customPrompt.ifBlank { null })
            graph.voiceManager.notifyBehaviorModeSwitched(mode, customPrompt)
            AppStateBus.appendConversation(
                role = com.example.data.MessageRole.TOOL,
                text = "আচরণ মোড পরিবর্তন: ${mode.labelBn}"
            )
            _statusBanner.value = "প্রিয়ার আচরণ এখন '${mode.labelBn}' মোডে সেভ হয়েছে — পরের নির্দেশ না দেওয়া পর্যন্ত এই মোডেই থাকবে।"
        }
    }

    fun clearConversations() = AppStateBus.clearConversations()

    fun selectVoice(voice: AssistantVoice) {
        viewModelScope.launch {
            graph.settingsRepository.setVoice(voice)
            _statusBanner.value = "${voice.displayNameBn} ভয়েস সেট করা হয়েছে।"
        }
    }

    fun testSelectedVoice(voice: AssistantVoice) {
        graph.voiceManager.startLiveVoiceSession(
            voiceOverride = voice,
            initialPrompt = "নিজের পরিচয় দিয়ে বাংলায় এক লাইনে মিষ্টি করে বলো যে তুমি কথা বলার জন্য প্রস্তুত।"
        )
    }

    fun setWakeWordEnabled(enabled: Boolean) {
        viewModelScope.launch {
            graph.settingsRepository.setWakeWordEnabled(enabled)
            if (enabled) PriyaVoiceForegroundService.start(appContext)
        }
    }

    fun setWakeWordPhrase(phrase: String) {
        viewModelScope.launch {
            graph.settingsRepository.setWakeWordPhrase(phrase)
            _statusBanner.value = "ওয়েক ওয়ার্ড আপডেট করা হয়েছে।"
        }
    }

    fun startBackgroundService() = PriyaVoiceForegroundService.start(appContext)
    fun stopBackgroundService() = PriyaVoiceForegroundService.stop(appContext)

    fun setFloatingOrbEnabled(enabled: Boolean) {
        viewModelScope.launch {
            if (enabled && !Settings.canDrawOverlays(appContext)) {
                _statusBanner.value = "ফ্লোটিং বাবল চালু করতে Overlay পারমিশন দিন।"
                return@launch
            }
            graph.settingsRepository.setFloatingOrbEnabled(enabled)
            if (enabled) graph.floatingOrbManager.showOrb() else graph.floatingOrbManager.hideOrb()
            _statusBanner.value = if (enabled) "ফ্লোটিং অর্ব চালু হয়েছে।" else "ফ্লোটিং অর্ব বন্ধ হয়েছে।"
        }
    }

    fun setCallerIdAnnounceEnabled(enabled: Boolean) {
        viewModelScope.launch {
            graph.settingsRepository.setCallerIdAnnounceEnabled(enabled)
            if (enabled) graph.callManager.startListening()
        }
    }

    fun setAutoAnswerCallsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            graph.settingsRepository.setAutoAnswerCallsEnabled(enabled)
            if (enabled) graph.callManager.startListening()
            _statusBanner.value = if (enabled) {
                "সিম কল অটো-রিসিভ চালু হয়েছে: কলারের সেভ করা নাম বলে কল ধরবে।"
            } else {
                "সিম কল অটো-রিসিভ বন্ধ করা হয়েছে।"
            }
        }
    }

    fun setAutoAnswerDelaySeconds(seconds: Int) {
        viewModelScope.launch {
            graph.settingsRepository.setAutoAnswerDelaySeconds(seconds)
        }
    }

    fun setAutoAnswerSpeakerOn(enabled: Boolean) {
        viewModelScope.launch {
            graph.settingsRepository.setAutoAnswerSpeakerOn(enabled)
        }
    }

    fun onCallPermissionsGranted() = graph.callManager.startListening()

    fun answerIncomingCall() {
        _statusBanner.value = graph.callManager.answerIncomingCall().getOrElse { it.message ?: "কল রিসিভ করা যায়নি।" }
    }

    fun rejectIncomingCall() {
        _statusBanner.value = graph.callManager.rejectOrEndCall().getOrElse { it.message ?: "কল কাটা যায়নি।" }
    }

    fun translateCurrentScreen() {
        val acc = PriyaAccessibilityService.instance
        if (acc == null) {
            _statusBanner.value = "স্ক্রিন অনুবাদ করতে Accessibility সার্ভিস চালু করুন।"
            return
        }
        val summary = acc.readScreenSummary(maxItems = 45)
        viewModelScope.launch(Dispatchers.IO) {
            _isVisionBusy.value = true
            try {
                AppStateBus.setLastVisionResult(graph.voiceManager.translateScreenTextToBengali(summary))
            } finally {
                _isVisionBusy.value = false
            }
        }
    }

    fun analyzeBitmap(bitmap: Bitmap, question: String) {
        viewModelScope.launch(Dispatchers.IO) {
            _isVisionBusy.value = true
            try {
                AppStateBus.setLastVisionResult(graph.voiceManager.analyzeImageWithGemini(bitmap, question))
            } finally {
                _isVisionBusy.value = false
            }
        }
    }

    fun analyzePickedImageUri(uri: Uri, question: String) {
        viewModelScope.launch(Dispatchers.IO) {
            _isVisionBusy.value = true
            try {
                val bitmap = decodeUriBitmap(uri)
                if (bitmap != null) {
                    AppStateBus.setLastVisionResult(graph.voiceManager.analyzeImageWithGemini(bitmap, question))
                } else {
                    _statusBanner.value = "ছবিটি পড়া যায়নি।"
                }
            } catch (e: Exception) {
                _statusBanner.value = e.localizedMessage ?: "ছবি বিশ্লেষণ করা যায়নি।"
            } finally {
                _isVisionBusy.value = false
            }
        }
    }

    fun clearVisionResult() = AppStateBus.setLastVisionResult(null)

    fun scanDocumentBitmap(bitmap: Bitmap) {
        viewModelScope.launch(Dispatchers.IO) {
            _isDocBusy.value = true
            try {
                val scan = graph.advancedAiService.scanDocumentBitmap(bitmap)
                AppStateBus.setLastDocumentScan(scan)
            } catch (e: Exception) {
                _statusBanner.value = e.localizedMessage ?: "ডকুমেন্ট স্ক্যান ব্যর্থ হয়েছে।"
            } finally {
                _isDocBusy.value = false
            }
        }
    }

    fun scanDocumentUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            _isDocBusy.value = true
            try {
                val bitmap = decodeUriBitmap(uri)
                if (bitmap != null) {
                    AppStateBus.setLastDocumentScan(graph.advancedAiService.scanDocumentBitmap(bitmap))
                } else {
                    _statusBanner.value = "ছবিটি পড়া যায়নি।"
                }
            } catch (e: Exception) {
                _statusBanner.value = e.localizedMessage ?: "ডকুমেন্ট স্ক্যান ব্যর্থ হয়েছে।"
            } finally {
                _isDocBusy.value = false
            }
        }
    }

    fun saveScannedBillToFinance(scan: DocumentScanResult) {
        val amount = scan.totalAmountBdt ?: return
        viewModelScope.launch {
            graph.settingsRepository.addFinanceTransaction(
                FinanceTransaction(
                    id = UUID.randomUUID().toString(),
                    type = FinanceType.EXPENSE,
                    amountBdt = amount,
                    provider = "Bill Scan",
                    title = scan.title,
                    note = scan.summaryBn.take(100)
                )
            )
            _statusBanner.value = "${amount.toInt()} টাকা ফিন্যান্স হিসাবে সেভ হয়েছে।"
        }
    }

    fun clearDocumentScan() = AppStateBus.setLastDocumentScan(null)

    fun generateAiImage(prompt: String, aspect: ImageAspectOption) {
        viewModelScope.launch(Dispatchers.IO) {
            graph.imageGenerator.generateImage(prompt, aspect)
        }
    }

    fun saveGeneratedImageToGallery(bitmap: Bitmap) {
        viewModelScope.launch(Dispatchers.IO) {
            val res = graph.imageGenerator.saveBitmapToGallery(bitmap)
            _statusBanner.value = res.getOrElse { it.message ?: "সেভ করা যায়নি।" }
        }
    }

    fun shareGeneratedImage(bitmap: Bitmap, caption: String) = graph.imageGenerator.shareBitmap(bitmap, caption)
    fun resetImageGen() = graph.imageGenerator.reset()

    fun translateInterpreterTurn(text: String, source: InterpreterLanguage, target: InterpreterLanguage) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            _isInterpreterBusy.value = true
            try {
                val translated = graph.advancedAiService.translateForInterpreter(clean, source, target)
                AppStateBus.appendInterpreterTurn(
                    InterpreterTurn(
                        id = UUID.randomUUID().toString(),
                        sourceLangLabel = source.labelBn,
                        targetLangLabel = target.labelBn,
                        originalText = clean,
                        translatedText = translated
                    )
                )
            } catch (e: Exception) {
                _statusBanner.value = e.localizedMessage ?: "অনুবাদ করা যায়নি।"
            } finally {
                _isInterpreterBusy.value = false
            }
        }
    }

    fun clearInterpreterTurns() = AppStateBus.clearInterpreterTurns()

    fun toggleMeetingRecording() {
        if (isRecordingMeeting.value) {
            val audioFile = graph.meetingRecorderManager.stopRecording()
            if (audioFile == null) {
                _statusBanner.value = "অডিও পাওয়া যায়নি। আবার চেষ্টা করুন।"
                return
            }
            viewModelScope.launch(Dispatchers.IO) {
                _isMeetingBusy.value = true
                try {
                    val result = graph.advancedAiService.summarizeMeetingAudio(audioFile)
                    AppStateBus.setLastMeetingSummary(result)
                } catch (e: Exception) {
                    _statusBanner.value = e.localizedMessage ?: "মিটিং সামারি তৈরি করা যায়নি।"
                } finally {
                    _isMeetingBusy.value = false
                }
            }
        } else {
            val res = graph.meetingRecorderManager.startRecording()
            if (res.isFailure) {
                _statusBanner.value = res.exceptionOrNull()?.message ?: "রেকর্ডিং শুরু করা যায়নি।"
            }
        }
    }

    fun saveMeetingSummaryToNotes(summary: MeetingSummaryResult) {
        viewModelScope.launch {
            val body = buildString {
                append(summary.summaryBn)
                if (summary.actionItems.isNotEmpty()) {
                    append("\n\nকরণীয়:\n")
                    summary.actionItems.forEach { append("• $it\n") }
                }
            }
            graph.settingsRepository.addVoiceNote(summary.title, body)
            _statusBanner.value = "মিটিং সামারি ভয়েস নোটে সেভ হয়েছে।"
        }
    }

    fun clearMeetingSummary() = AppStateBus.setLastMeetingSummary(null)

    fun setPocketGuard(armed: Boolean) { _statusBanner.value = graph.antiTheftManager.setPocketGuard(armed) }
    fun setChargerGuard(armed: Boolean) { _statusBanner.value = graph.antiTheftManager.setChargerGuard(armed) }
    fun setMotionGuard(armed: Boolean) { _statusBanner.value = graph.antiTheftManager.setMotionGuard(armed) }
    fun stopAntiTheftAlarm() {
        graph.antiTheftManager.stopAlarmAndDisarmAll()
        _statusBanner.value = "অ্যান্টি-থেফট অ্যালার্ম বন্ধ করা হয়েছে।"
    }

    fun setIntruderSelfieEnabled(enabled: Boolean) {
        viewModelScope.launch { graph.settingsRepository.setIntruderSelfieEnabled(enabled) }
    }

    fun deleteIntruderLog(id: String) {
        viewModelScope.launch { graph.settingsRepository.deleteIntruderLog(id) }
    }

    fun clearIntruderLogs() {
        viewModelScope.launch { graph.settingsRepository.clearIntruderLogs() }
    }

    fun testIntruderCapture() {
        refreshSystemPermissions()
        if (!_permissionsStatus.value.cameraGranted) {
            _statusBanner.value = "ইন্ট্রুডার সেলফির জন্য ক্যামেরা পারমিশন প্রয়োজন।"
            return
        }
        _statusBanner.value = "ফ্রন্ট ক্যামেরায় টেস্ট সেলফি তোলা হচ্ছে..."
        graph.intruderCapture.captureSilentFrontPhoto(appContext.packageName, "টেস্ট সেলফি")
    }

    fun updateSosConfig(enabled: Boolean, phrase: String, contactName: String, contactPhone: String) {
        viewModelScope.launch {
            graph.settingsRepository.updateSosConfig(enabled, phrase, contactName, contactPhone)
            _statusBanner.value = "SOS সেফটি সেটিংস সেভ করা হয়েছে।"
        }
    }

    fun triggerSosNow() = graph.sosGuardianManager.triggerEmergencySos("ম্যানুয়াল SOS বাটন")
    fun stopSosAlert() = graph.sosGuardianManager.clearSosBanner()

    fun setOwnerVoiceLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            if (enabled && settings.value.ownerVoiceprint == null) {
                _statusBanner.value = "প্রথমে আপনার কণ্ঠের ৩টি স্যাম্পল রেকর্ড করে ভয়েসপ্রিন্ট তৈরি করুন।"
                return@launch
            }
            graph.settingsRepository.setOwnerVoiceLockEnabled(enabled)
            _statusBanner.value = if (enabled) {
                "ভয়েস লক চালু: এখন শুধু আপনার কণ্ঠেই প্রিয়া উত্তর দেবে।"
            } else {
                "মালিকের ভয়েস লক বন্ধ করা হয়েছে।"
            }
        }
    }

    fun setAntiNoiseStrictMode(enabled: Boolean) {
        viewModelScope.launch {
            graph.settingsRepository.setAntiNoiseStrictMode(enabled)
            _statusBanner.value = if (enabled) "কঠোর অ্যান্টি-নয়েজ ফিল্টার চালু হয়েছে।" else "সাধারণ নয়েজ ফিল্টার সেট হয়েছে।"
        }
    }

    fun setVoiceMatchThreshold(percent: Int) {
        viewModelScope.launch {
            graph.settingsRepository.setVoiceMatchThresholdPercent(percent)
        }
    }

    fun recordNextVoiceprintSample() {
        if (_voiceEnrollmentState.value.isEnrolling || _voiceEnrollmentState.value.isTesting) return
        viewModelScope.launch {
            _voiceEnrollmentState.update { it.copy(isEnrolling = true, progress = 0f, lastTestResultBn = null) }
            val result = graph.voiceBiometricEngine.enrollSampleFromMic(durationMs = 2600L) { p ->
                _voiceEnrollmentState.update { it.copy(progress = p) }
            }
            result.onSuccess { sample ->
                draftVoiceSamples.add(sample)
                val count = draftVoiceSamples.size
                if (count >= 3) {
                    val profile = graph.voiceBiometricEngine.mergeEnrolledSamples(draftVoiceSamples)
                    graph.settingsRepository.saveOwnerVoiceprint(profile, autoEnableLock = true)
                    draftVoiceSamples.clear()
                    _voiceEnrollmentState.value = VoiceEnrollmentUiState(
                        completedSamples = 0,
                        lastTestResultBn = "ভয়েস সেভ সম্পন্ন! এআই রেটিং: ${profile.benchmarkRatingPercent}% (পিচ ${profile.baselinePitchHz.toInt()} Hz)। এখন থেকে রেটিং ${profile.benchmarkRatingPercent}% বা তার ওপরে গেলেই প্রিয়ার কাছে কথা পৌঁছাবে।"
                    )
                    _statusBanner.value = "ভয়েসপ্রিন্ট সেভ হয়েছে! রেটিং ${profile.benchmarkRatingPercent}% নির্ধারিত হয়েছে—এর উপরে গেলেই প্রিয়া উত্তর দেবে।"
                } else {
                    _voiceEnrollmentState.update {
                        it.copy(
                            isEnrolling = false,
                            completedSamples = count,
                            progress = 0f,
                            lastTestResultBn = "স্যাম্পল $count/৩ সফলভাবে নেওয়া হয়েছে ✓"
                        )
                    }
                }
            }.onFailure { err ->
                _voiceEnrollmentState.update {
                    it.copy(
                        isEnrolling = false,
                        progress = 0f,
                        lastTestResultBn = err.message ?: "স্যাম্পল রেকর্ড করা যায়নি।"
                    )
                }
                _statusBanner.value = err.message ?: "পরিষ্কার কণ্ঠ পাওয়া যায়নি। আবার বলুন।"
            }
        }
    }

    fun testOwnerVoiceMatch() {
        val profile = settings.value.ownerVoiceprint
        if (profile == null) {
            _statusBanner.value = "আগে ৩টি কণ্ঠ স্যাম্পল রেকর্ড করুন।"
            return
        }
        if (_voiceEnrollmentState.value.isEnrolling || _voiceEnrollmentState.value.isTesting) return
        viewModelScope.launch {
            _voiceEnrollmentState.update { it.copy(isTesting = true, progress = 0f, lastTestResultBn = null) }
            val result = graph.voiceBiometricEngine.enrollSampleFromMic(durationMs = 2100L) { p ->
                _voiceEnrollmentState.update { it.copy(progress = p) }
            }
            result.onSuccess { sample ->
                val decision = graph.voiceBiometricEngine.verifySampleAgainstProfile(
                    sample = sample,
                    profile = profile,
                    thresholdPercent = settings.value.voiceMatchThresholdPercent
                )
                _voiceEnrollmentState.update {
                    it.copy(
                        isTesting = false,
                        progress = 0f,
                        lastTestResultBn = "${decision.statusBn} (লিমিট: ${settings.value.voiceMatchThresholdPercent}%)"
                    )
                }
            }.onFailure { err ->
                _voiceEnrollmentState.update {
                    it.copy(isTesting = false, progress = 0f, lastTestResultBn = err.message ?: "টেস্ট ব্যর্থ হয়েছে।")
                }
            }
        }
    }

    fun clearOwnerVoiceprint() {
        draftVoiceSamples.clear()
        viewModelScope.launch {
            graph.settingsRepository.clearOwnerVoiceprint()
            _voiceEnrollmentState.value = VoiceEnrollmentUiState()
            _statusBanner.value = "ভয়েসপ্রিন্ট মুছে ফেলা হয়েছে।"
        }
    }

    fun startFocusSession(minutes: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            val cur = settings.value.focusBlockedPackages
            val targetPkgs = cur.ifEmpty {
                installedApps.value.filter { app ->
                    val p = app.packageName.lowercase()
                    p.contains("facebook") || p.contains("youtube") || p.contains("instagram") || p.contains("tiktok")
                }.map { it.packageName }.toSet()
            }
            graph.settingsRepository.setFocusSession(true, System.currentTimeMillis() + minutes * 60_000L, targetPkgs)
            _statusBanner.value = "$minutes মিনিটের ফোকাস মোড চালু হয়েছে।"
        }
    }

    fun stopFocusSession() {
        viewModelScope.launch {
            graph.settingsRepository.setFocusSession(false, 0L)
            _statusBanner.value = "ফোকাস মোড বন্ধ করা হয়েছে।"
        }
    }

    fun setAppDailyLimit(packageName: String, appName: String, limitMinutes: Int) {
        viewModelScope.launch {
            graph.settingsRepository.setAppUsageLimit(AppUsageLimit(packageName, appName, limitMinutes))
            refreshWellbeingAndAutomation()
            _statusBanner.value = if (limitMinutes > 0) "$appName: দৈনিক সীমা $limitMinutes মিনিট সেট হয়েছে।" else "$appName-এর সীমা সরানো হয়েছে।"
        }
    }

    fun toggleFocusBlockedPackage(packageName: String) {
        viewModelScope.launch { graph.settingsRepository.toggleFocusPackage(packageName) }
    }

    fun setFinanceAutoTrack(enabled: Boolean) {
        viewModelScope.launch { graph.settingsRepository.setFinanceAutoTrackEnabled(enabled) }
    }

    fun addManualFinance(type: FinanceType, amount: Double, title: String, provider: String) {
        if (amount <= 0.0) return
        viewModelScope.launch {
            graph.settingsRepository.addFinanceTransaction(
                FinanceTransaction(
                    id = UUID.randomUUID().toString(),
                    type = type,
                    amountBdt = amount,
                    provider = provider.ifBlank { "Manual" },
                    title = title.trim().ifBlank { if (type == FinanceType.INCOME) "আয়" else "খরচ" },
                    note = "ম্যানুয়াল এন্ট্রি"
                )
            )
            _statusBanner.value = "লেনদেন সেভ করা হয়েছে।"
        }
    }

    fun deleteFinanceTransaction(id: String) {
        viewModelScope.launch { graph.settingsRepository.deleteFinanceTransaction(id) }
    }

    fun addWifiSmartRule(nameBn: String, wifiSsid: String, routineKey: String) {
        val cleanSsid = wifiSsid.trim()
        if (cleanSsid.isEmpty()) return
        viewModelScope.launch {
            graph.settingsRepository.addSmartRule(
                SmartRule(
                    id = UUID.randomUUID().toString(),
                    nameBn = nameBn.trim().ifEmpty { "Wi-Fi: $cleanSsid" },
                    triggerType = "WIFI",
                    wifiSsid = cleanSsid,
                    routineKey = routineKey
                )
            )
            _statusBanner.value = "Wi-Fi অটো-রুটিন সেভ হয়েছে।"
        }
    }

    fun addCurrentLocationSmartRule(nameBn: String, routineKey: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val rule = graph.smartAutomationManager.buildLocationRuleForCurrentSpot(nameBn, routineKey)
            if (rule == null) {
                _statusBanner.value = "GPS লোকেশন পাওয়া যায়নি। লোকেশন পারমিশন ও GPS অন আছে কিনা দেখুন।"
            } else {
                graph.settingsRepository.addSmartRule(rule)
                _statusBanner.value = "লোকেশন জোন অটো-রুটিন সেভ হয়েছে।"
            }
        }
    }

    fun toggleSmartRule(id: String) { viewModelScope.launch { graph.settingsRepository.toggleSmartRule(id) } }
    fun deleteSmartRule(id: String) { viewModelScope.launch { graph.settingsRepository.deleteSmartRule(id) } }
    fun evaluateSmartRulesNow() {
        graph.smartAutomationManager.checkAndRunSmartRules { msg -> _statusBanner.value = msg }
        refreshWellbeingAndAutomation()
    }

    fun runRoutineMacro(macroKey: String) {
        viewModelScope.launch(Dispatchers.IO) {
            _statusBanner.value = graph.deviceController.runRoutineMacro(macroKey, graph.settingsRepository)
                .getOrElse { it.message ?: "রুটিন চালানো যায়নি।" }
        }
    }

    fun addMemory(fact: String) {
        val clean = fact.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            graph.settingsRepository.addMemory(clean)
            _statusBanner.value = "প্রিয়ার মেমোরিতে সেভ হয়েছে।"
        }
    }

    fun deleteMemory(id: String) { viewModelScope.launch { graph.settingsRepository.deleteMemory(id) } }

    fun addVoiceNote(title: String, content: String) {
        val clean = content.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            graph.settingsRepository.addVoiceNote(title.trim(), clean)
            _statusBanner.value = "নোট সেভ করা হয়েছে।"
        }
    }

    fun deleteVoiceNote(id: String) { viewModelScope.launch { graph.settingsRepository.deleteVoiceNote(id) } }

    fun createReminder(title: String, minutesFromNow: Int) {
        val cleanTitle = title.trim().ifEmpty { "স্মার্ট রিমাইন্ডার" }
        val mins = minutesFromNow.coerceAtLeast(1)
        viewModelScope.launch {
            val reminder = graph.settingsRepository.addReminder(cleanTitle, System.currentTimeMillis() + mins * 60_000L)
            graph.reminderScheduler.schedule(reminder)
            _statusBanner.value = "$mins মিনিট পর রিমাইন্ডার সেট হয়েছে।"
        }
    }

    fun toggleReminderCompleted(id: String) {
        viewModelScope.launch {
            graph.settingsRepository.toggleReminderCompleted(id)
            graph.reminderScheduler.cancel(id)
        }
    }

    fun deleteReminder(id: String) {
        viewModelScope.launch {
            graph.reminderScheduler.cancel(id)
            graph.settingsRepository.deleteReminder(id)
        }
    }

    fun setAutoReplyWhatsApp(enabled: Boolean) { viewModelScope.launch { graph.settingsRepository.setAutoReplyWhatsApp(enabled) } }
    fun setAutoReplyMessenger(enabled: Boolean) { viewModelScope.launch { graph.settingsRepository.setAutoReplyMessenger(enabled) } }
    fun setAutoSpeakIncomingMessages(enabled: Boolean) { viewModelScope.launch { graph.settingsRepository.setAutoSpeakIncomingMessages(enabled) } }
    fun testIncomingMessageSpeech() {
        graph.speechAnnouncer.speak("হোয়াটসঅ্যাপে করিম মেসেজ দিয়েছে: কেমন আছো? অটো রিপ্লাই পাঠানো হয়েছে: আলহামদুলিল্লাহ, ভালো আছি।", flushCurrent = true)
    }
    fun setAutoReplyInstruction(instruction: String) {
        viewModelScope.launch {
            graph.settingsRepository.setAutoReplyInstruction(instruction)
            _statusBanner.value = "অটো-রিপ্লাই স্টাইল সেভ করা হয়েছে।"
        }
    }

    fun setUserReplyStyleProfile(sampleText: String, strictGuard: Boolean) {
        viewModelScope.launch {
            graph.settingsRepository.setUserReplyStyleProfile(sampleText, strictGuard)
            _statusBanner.value = "আপনার কথা বলার নিজস্ব ধরন ও সুরক্ষা গার্ড সেভ হয়েছে।"
        }
    }

    fun upsertContactProfile(profile: ContactReplyProfile) {
        viewModelScope.launch {
            graph.settingsRepository.upsertContactProfile(profile)
            _statusBanner.value = "${profile.contactNameOrKeyword}-এর সাথে কথা বলার ধরন সেভ হয়েছে।"
        }
    }

    fun deleteContactProfile(id: String) {
        viewModelScope.launch {
            graph.settingsRepository.deleteContactProfile(id)
            _statusBanner.value = "কন্টাক্ট প্রোফাইল মুছে ফেলা হয়েছে।"
        }
    }

    fun sendAiDraftedReply(message: CapturedMessage) {
        viewModelScope.launch(Dispatchers.IO) {
            AppStateBus.updateMessageStatus(message.id, AutoReplyStatus.AI_DRAFTING)
            try {
                val draft = graph.voiceManager.generateAutoReplyDraft(
                    appLabel = message.appLabel,
                    sender = message.sender,
                    incomingText = message.text,
                    styleInstruction = settings.value.autoReplyInstruction,
                    threadContext = message.threadContext
                )
                if (draft.isNotBlank()) {
                    _statusBanner.value = graph.deviceController.sendNotificationReplyById(message.id, draft, false)
                        .getOrElse { it.message }
                } else AppStateBus.updateMessageStatus(message.id, AutoReplyStatus.FAILED)
            } catch (e: Exception) {
                AppStateBus.updateMessageStatus(message.id, AutoReplyStatus.FAILED)
                _statusBanner.value = e.localizedMessage ?: "রিপ্লাই পাঠানো যায়নি।"
            }
        }
    }

    fun sendManualReply(messageId: String, text: String) {
        if (text.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            _statusBanner.value = graph.deviceController.sendNotificationReplyById(messageId, text.trim(), false)
                .getOrElse { it.message }
        }
    }

    fun setAutoSendGalleryVideo(enabled: Boolean) {
        viewModelScope.launch { graph.settingsRepository.setAutoSendGalleryVideo(enabled) }
    }

    fun setAutoSendGalleryPhoto(enabled: Boolean) {
        viewModelScope.launch { graph.settingsRepository.setAutoSendGalleryPhoto(enabled) }
    }

    fun addGalleryAutoReplyMedia(uris: List<Uri>, type: AutoReplyMediaType) {
        if (uris.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val appCtx = getApplication<Application>()
            val imported = uris.mapNotNull { uri ->
                GalleryMediaHelper.importMediaFromUri(appCtx, uri, type)
            }
            if (imported.isNotEmpty()) {
                graph.settingsRepository.addAutoReplyMediaItems(imported)
                val kindBn = if (type == AutoReplyMediaType.VIDEO) "ভিডিও" else "ছবি"
                _statusBanner.value = "গ্যালারি অটো-রিপ্লাই ভল্টে ${imported.size}টি $kindBn যুক্ত হয়েছে।"
            } else {
                _statusBanner.value = "নির্বাচিত ফাইলগুলো পড়া যায়নি।"
            }
        }
    }

    fun deleteAutoReplyMedia(item: AutoReplyMediaItem) {
        viewModelScope.launch(Dispatchers.IO) {
            graph.settingsRepository.deleteAutoReplyMediaItem(item.id)
            _statusBanner.value = "\"${item.fileName}\" মুছে ফেলা হয়েছে।"
        }
    }

    fun sendQuickGalleryMediaReply(message: CapturedMessage, mediaType: AutoReplyMediaType) {
        viewModelScope.launch(Dispatchers.IO) {
            val pool = graph.settingsRepository.getCurrentAutoReplyMediaPool()
            val result = graph.deviceController.dispatchGalleryMediaAutoReply(
                capturedId = message.id,
                packageName = message.packageName,
                sender = message.sender,
                mediaType = mediaType,
                savedPool = pool,
                isAutoReply = false
            )
            _statusBanner.value = result.getOrElse { it.message ?: "গ্যালারি মিডিয়া পাঠানো যায়নি।" }
        }
    }

    fun setAvatarOutfit(outfit: PriyaAvatarOutfit) {
        viewModelScope.launch {
            graph.settingsRepository.setAvatarOutfit(outfit)
            PriyaCharacterWidgetProvider.refreshAllWidgets(getApplication())
            _statusBanner.value = "প্রিয়ার পোশাক '${outfit.labelBn}'-এ পরিবর্তন ও সেভ করা হয়েছে।"
        }
    }

    fun importCustomOutfitPhoto(slot: Int, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val ctx = getApplication<Application>()
            val dir = File(ctx.filesDir, "custom_outfits").apply { mkdirs() }
            val destFile = File(dir, "outfit_slot_${slot}_${System.currentTimeMillis()}.jpg")
            val ok = runCatching {
                ctx.contentResolver.openInputStream(uri)?.use { input ->
                    destFile.outputStream().use { out -> input.copyTo(out, 32 * 1024) }
                }
                destFile.exists() && destFile.length() > 0L
            }.getOrDefault(false)

            if (ok) {
                graph.settingsRepository.setCustomOutfitPath(slot, destFile.absolutePath)
                PriyaCharacterWidgetProvider.refreshAllWidgets(ctx)
                _statusBanner.value = "কাস্টম ছবি $slot সেট করা হয়েছে ও প্রিয়ার লুকে সক্রিয় হয়েছে।"
            } else {
                _statusBanner.value = "ছবিটি পড়া যায়নি।"
            }
        }
    }

    fun setAvatarHomeAnimEnabled(enabled: Boolean) {
        viewModelScope.launch {
            graph.settingsRepository.setAvatarHomeAnimEnabled(enabled)
            PriyaCharacterWidgetProvider.refreshAllWidgets(getApplication())
            _statusBanner.value = if (enabled) "হোম স্ক্রিন ও চরিত্র এনিমেশন চালু করা হয়েছে।" else "চরিত্র এনিমেশন বন্ধ করা হয়েছে।"
        }
    }

    fun testAvatarSpeechAndMotion() {
        AppStateBus.triggerPreviewSpeech(4_000L)
        graph.speechAnnouncer.speak(
            "হ্যালো! আমি প্রিয়া, দেখো কথা বলার সময় আমার চোখ, মুখ আর হাত সব সুন্দরভাবে নড়ছে!",
            flushCurrent = true
        )
    }

    fun setFloatingCharacterEnabled(enabled: Boolean) {
        viewModelScope.launch {
            if (enabled && !Settings.canDrawOverlays(getApplication())) {
                _statusBanner.value = "ফোনের উপরে ফ্লোটিং প্রিয়া রাখতে 'Display over other apps' অনুমতি অন করুন।"
                return@launch
            }
            graph.settingsRepository.setFloatingCharacterEnabled(enabled)
            if (enabled) {
                graph.floatingOrbManager.showFloatingCharacter()
                _statusBanner.value = "ফ্লোটিং এনিমেটেড প্রিয়া ফোনের স্ক্রিনের উপরে চালু হয়েছে—যেকোনো জায়গায় ছুঁয়ে সরাতে পারবেন।"
            } else {
                graph.floatingOrbManager.hideFloatingCharacter()
                _statusBanner.value = "ফ্লোটিং প্রিয়া চরিত্র লুকানো হয়েছে।"
            }
        }
    }

    fun syncFloatingCharacterIfEnabled() {
        val s = settings.value
        if (s.floatingCharacterEnabled && Settings.canDrawOverlays(getApplication())) {
            graph.floatingOrbManager.showFloatingCharacter()
        }
    }

    fun requestPinPriyaHomeWidget() {
        val ctx = getApplication<Application>()
        PriyaCharacterWidgetProvider.refreshAllWidgets(ctx)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val appWidgetManager = AppWidgetManager.getInstance(ctx)
            if (appWidgetManager.isRequestPinAppWidgetSupported) {
                val provider = ComponentName(ctx, PriyaCharacterWidgetProvider::class.java)
                val requested = appWidgetManager.requestPinAppWidget(provider, null, null)
                if (requested) {
                    _statusBanner.value = "হোম স্ক্রিনে প্রিয়া উইজেট যোগ করার পপ-আপ খোলা হয়েছে।"
                    return
                }
            }
        }
        _statusBanner.value = "আপনার ফোনের হোম স্ক্রিনে চেপে ধরে Widgets > 'Priya AI' থেকে হোম স্ক্রিনে যোগ করুন।"
    }

    fun setWallpaperFromSelectedAvatar(target: PriyaWallpaperTarget) {
        viewModelScope.launch {
            val current = settings.value
            val result = PriyaWallpaperHelper.setPriyaAsWallpaper(getApplication(), current, target)
            _statusBanner.value = result.getOrElse {
                "ওয়ালপেপার সেট করা যায়নি: ${it.localizedMessage ?: "পুনরায় চেষ্টা করুন"}"
            }
        }
    }

    fun setAppLockEnabled(enabled: Boolean) { viewModelScope.launch { graph.settingsRepository.setAppLockEnabled(enabled) } }
    fun setAppLockRelockImmediately(immediately: Boolean) {
        viewModelScope.launch {
            graph.settingsRepository.setAppLockRelockImmediately(immediately)
            _statusBanner.value = if (immediately) "অ্যাপ থেকে বের হলেই প্রতিবার লক সক্রিয় করা হয়েছে।" else "অবিলম্বে লক বন্ধ করা হয়েছে।"
        }
    }
    fun updateAppLockPin(pin: String) {
        viewModelScope.launch {
            graph.settingsRepository.setAppLockPin(pin)
            _statusBanner.value = "নতুন অ্যাপ লক পিন সেট হয়েছে।"
        }
    }
    fun assignTaskToSquad(agent: AiSquadAgent, taskPrompt: String) {
        val cleanPrompt = taskPrompt.trim()
        if (cleanPrompt.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            _squadBusyState.update { it + (agent.id to true) }
            _statusBanner.value = "${agent.nameBn} কাজটি তৈরি করছে..."
            try {
                val res = graph.aiSquadManager.executeTask(agent, cleanPrompt)
                if (res.isSuccess) {
                    _statusBanner.value = "${agent.nameBn}-এর কাজ সম্পন্ন হয়ে এআই টাস্ক বক্সে জমা হয়েছে।"
                } else {
                    _statusBanner.value = "${agent.nameBn}-এর কাজে সমস্যা: ${res.exceptionOrNull()?.message}"
                }
            } catch (e: Exception) {
                _statusBanner.value = e.localizedMessage ?: "কাজ সম্পন্ন করা যায়নি।"
            } finally {
                _squadBusyState.update { it + (agent.id to false) }
            }
        }
    }

    fun deleteSquadTask(id: String) {
        viewModelScope.launch {
            graph.settingsRepository.deleteSquadTask(id)
            _statusBanner.value = "টাস্ক বক্স থেকে কাজটি মুছে ফেলা হয়েছে।"
        }
    }

    fun clearSquadTasks() {
        viewModelScope.launch {
            graph.settingsRepository.clearSquadTasks()
            _statusBanner.value = "টাস্ক বক্স সম্পূর্ণ খালি করা হয়েছে।"
        }
    }

    fun toggleLockedPackage(packageName: String) {
        viewModelScope.launch { graph.settingsRepository.toggleLockedPackage(packageName) }
    }

    fun switchLiveSpeaker(agent: AiSquadAgent?) {
        AppStateBus.setActiveSquadSpeaker(agent)
        graph.voiceManager.notifySquadSpeakerSwitched(agent)
        val name = agent?.let { "${it.nameBn} (${it.roleTitleBn})" } ?: "প্রিয়া"
        _statusBanner.value = "লাইভ ভয়েস স্পিকার পরিবর্তিত হয়ে এখন '$name'-এর সাথে যুক্ত।"
    }

    fun dismissBanner() { _statusBanner.value = null }

    // ==================== 4 Advanced Systems Actions ====================

    fun saveWorkflowPipeline(
        nameBn: String,
        triggerType: WorkflowTriggerType,
        keywordFilter: String,
        aiStepType: WorkflowAiStepType,
        customInstruction: String,
        actionType: WorkflowActionType
    ) {
        val cleanName = nameBn.trim()
        if (cleanName.isBlank()) {
            _statusBanner.value = "ওয়ার্কফ্লোর একটি নাম লিখুন।"
            return
        }
        viewModelScope.launch {
            graph.settingsRepository.upsertWorkflowPipeline(
                AgentWorkflowPipeline(
                    id = UUID.randomUUID().toString(),
                    nameBn = cleanName,
                    triggerType = triggerType,
                    triggerKeywordFilter = keywordFilter.trim(),
                    aiStepType = aiStepType,
                    customAiInstruction = customInstruction.trim(),
                    actionType = actionType,
                    enabled = true
                )
            )
            _statusBanner.value = "নতুন AI ওয়ার্কফ্লো পাইপলাইন সেভ হয়েছে ✅"
        }
    }

    fun toggleWorkflowPipeline(id: String) {
        viewModelScope.launch { graph.settingsRepository.toggleWorkflowPipeline(id) }
    }

    fun deleteWorkflowPipeline(id: String) {
        viewModelScope.launch {
            graph.settingsRepository.deleteWorkflowPipeline(id)
            _statusBanner.value = "ওয়ার্কফ্লো মুছে ফেলা হয়েছে।"
        }
    }

    fun runWorkflowPipelineNow(pipeline: AgentWorkflowPipeline, inputText: String) {
        if (_isWorkflowBusy.value) return
        val cleanInput = inputText.trim()
        if (cleanInput.isBlank()) {
            _statusBanner.value = "টেস্ট চালানোর জন্য নিচে কিছু মেসেজ বা তথ্য লিখুন।"
            return
        }
        _isWorkflowBusy.value = true
        viewModelScope.launch {
            try {
                val res = graph.advancedSystemsEngine.runWorkflowPipeline(pipeline, cleanInput, "ম্যানুয়াল টেস্ট")
                _statusBanner.value = res.fold(
                    onSuccess = { "'${pipeline.nameBn}' সফলভাবে সম্পন্ন হয়েছে (${pipeline.actionType.labelBn}) ✅" },
                    onFailure = { "ওয়ার্কফ্লো ব্যর্থ: ${it.localizedMessage}" }
                )
            } finally {
                _isWorkflowBusy.value = false
            }
        }
    }

    fun createCustomAiBot(
        nameBn: String,
        roleTitleBn: String,
        specialtyTag: String,
        systemPrompt: String,
        accentColorHex: Long
    ) {
        val cleanName = nameBn.trim()
        val cleanPrompt = systemPrompt.trim()
        if (cleanName.isBlank() || cleanPrompt.isBlank()) {
            _statusBanner.value = "বটের নাম ও সিস্টেম নিয়মাবলি লিখুন।"
            return
        }
        viewModelScope.launch {
            graph.settingsRepository.upsertCustomAiBot(
                CustomAiBot(
                    id = UUID.randomUUID().toString(),
                    nameBn = cleanName,
                    roleTitleBn = roleTitleBn.trim().ifBlank { "কাস্টম স্পেশালিস্ট" },
                    specialtyTag = specialtyTag.trim().ifBlank { "AI এজেন্ট" },
                    systemPrompt = cleanPrompt,
                    accentColorHex = accentColorHex
                )
            )
            _statusBanner.value = "'$cleanName' বট স্টুডিওতে তৈরি হয়েছে ✅"
        }
    }

    fun deleteCustomAiBot(id: String) {
        viewModelScope.launch {
            graph.settingsRepository.deleteCustomAiBot(id)
            _statusBanner.value = "কাস্টম বট মুছে ফেলা হয়েছে।"
        }
    }

    fun runCustomAiBotTask(bot: CustomAiBot, prompt: String) {
        if (_isCustomBotBusy.value) return
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isBlank()) {
            _statusBanner.value = "বটের জন্য কাজের নির্দেশনা লিখুন।"
            return
        }
        _isCustomBotBusy.value = true
        _statusBanner.value = "${bot.nameBn} কাজটি তৈরি করছে..."
        viewModelScope.launch {
            try {
                val res = graph.advancedSystemsEngine.executeCustomBotTask(bot, cleanPrompt)
                _statusBanner.value = res.fold(
                    onSuccess = { "${bot.nameBn}-এর উত্তর টাস্ক বক্সে সেভ হয়েছে ✅" },
                    onFailure = { "বট কাজ করতে পারেনি: ${it.localizedMessage}" }
                )
            } finally {
                _isCustomBotBusy.value = false
            }
        }
    }

    fun setScamShieldEnabled(enabled: Boolean) {
        viewModelScope.launch {
            graph.settingsRepository.setScamShieldEnabled(enabled)
            _statusBanner.value = if (enabled) "রিয়েল-টাইম স্ক্যাম শিল্ড চালু হয়েছে 🛡️" else "স্ক্যাম শিল্ড বন্ধ করা হয়েছে।"
        }
    }

    fun scanTextOrUrlForScam(rawText: String) {
        if (_isScamScanBusy.value) return
        val clean = rawText.trim()
        if (clean.isBlank()) {
            _statusBanner.value = "পরীক্ষা করার জন্য SMS বা সন্দেহজনক লিংক পেস্ট করুন।"
            return
        }
        _isScamScanBusy.value = true
        viewModelScope.launch {
            try {
                val res = graph.advancedSystemsEngine.analyzeForScamAndPhishing(
                    sourceApp = "ম্যানুয়াল স্ক্যানার",
                    sender = "ব্যবহারকারী",
                    text = clean,
                    saveEvenIfSafe = true,
                    alertUserIfRisky = true
                )
                res.onSuccess { entry ->
                    _lastScamScanResult.value = entry
                    _statusBanner.value = "${entry.riskLevel.labelBn}: ${entry.scamCategoryBn}"
                }.onFailure { err ->
                    _statusBanner.value = "স্ক্যান ব্যর্থ: ${err.localizedMessage}"
                }
            } finally {
                _isScamScanBusy.value = false
            }
        }
    }

    fun deleteScamAlert(id: String) {
        viewModelScope.launch { graph.settingsRepository.deleteScamAlert(id) }
    }

    fun clearScamAlerts() {
        viewModelScope.launch {
            graph.settingsRepository.clearScamAlerts()
            _lastScamScanResult.value = null
            _statusBanner.value = "স্ক্যাম লগ পরিষ্কার করা হয়েছে।"
        }
    }

    fun generateDailyBriefingNow(period: BriefingPeriod, speakAloud: Boolean) {
        if (_isBriefingBusy.value) return
        _isBriefingBusy.value = true
        _statusBanner.value = "প্রিয়া আপনার স্মার্ট ব্রিফিং তৈরি করছে..."
        viewModelScope.launch {
            try {
                val res = graph.advancedSystemsEngine.generateDailyBriefing(
                    period = period,
                    speakAloud = speakAloud,
                    postNotification = false
                )
                _statusBanner.value = res.fold(
                    onSuccess = { "${period.labelBn} প্রস্তুত হয়েছে ✨" },
                    onFailure = { "ব্রিফিং তৈরি ব্যর্থ: ${it.localizedMessage}" }
                )
            } finally {
                _isBriefingBusy.value = false
            }
        }
    }

    fun speakDailyBriefing(item: DailyBriefingItem) {
        val text = "${item.headlineBn}। ${item.summaryBodyBn}".take(380)
        val currentSettings = settings.value
        val elKey = currentSettings.elevenLabsApiKey.trim()
        if (currentSettings.elevenLabsEnabled && elKey.isNotEmpty()) {
            viewModelScope.launch {
                val voices = ensureElevenLabsVoicesLoaded()
                val chosenVoiceId = currentSettings.elevenLabsVoiceId.takeIf { it.isNotBlank() }
                    ?: voices.firstOrNull()?.voiceId
                    ?: ""
                if (chosenVoiceId.isBlank()) {
                    graph.speechAnnouncer.speak(text, flushCurrent = true)
                    return@launch
                }
                graph.speechAnnouncer.stop()
                val res = graph.elevenLabsVoiceService.synthesizeAndPlay(
                    apiKey = elKey,
                    voiceId = chosenVoiceId,
                    text = text,
                    modelId = currentSettings.elevenLabsModelId
                )
                res.onFailure {
                    graph.speechAnnouncer.speak(text, flushCurrent = true)
                }
            }
        } else {
            graph.elevenLabsVoiceService.stop()
            graph.speechAnnouncer.speak(text, flushCurrent = true)
        }
    }

    fun deleteDailyBriefing(id: String) {
        viewModelScope.launch { graph.settingsRepository.deleteDailyBriefing(id) }
    }

    fun updateBriefingSchedule(
        morningEnabled: Boolean,
        morningHour: Int,
        nightEnabled: Boolean,
        nightHour: Int
    ) {
        viewModelScope.launch {
            graph.settingsRepository.updateBriefingSchedule(morningEnabled, morningHour, nightEnabled, nightHour)
            _statusBanner.value = "সকাল ও রাতের ব্রিফিং সময়সূচি সেভ হয়েছে ✅"
        }
    }

    // ==================== Auto-Editor & Video Script Director (18 AI Crew) ====================

    fun extractCharacterVoicesForProject(project: com.example.data.VideoStudioProject?): List<com.example.data.VideoStudioCharacterVoice> {
        if (project == null) return emptyList()
        return graph.videoStudioEngine.extractCharacterVoices(project)
    }

    fun selectVideoProject(projectId: String) {
        _activeVideoProjectId.value = projectId
    }

    fun deleteVideoProject(projectId: String) {
        viewModelScope.launch {
            graph.settingsRepository.deleteVideoStudioProject(projectId)
            if (_activeVideoProjectId.value == projectId) {
                _activeVideoProjectId.value = null
            }
            _statusBanner.value = "ভিডিও প্রজেক্ট মুছে ফেলা হয়েছে।"
        }
    }

    fun clearReferenceVideoDraft() {
        _lastRefVideoAnalysis.value = null
        _refVideoErrorBn.value = ""
    }

    fun analyzeReferenceVideoLink(
        rawUrl: String,
        extraNotes: String = "",
        attachToProjectId: String? = null
    ) {
        val cleanUrl = rawUrl.trim()
        if (cleanUrl.isBlank() || _isAnalyzingRefVideo.value) return
        _isAnalyzingRefVideo.value = true
        _refVideoErrorBn.value = ""
        _statusBanner.value = "রেফারেন্স ভিডিও বিশ্লেষণ ও ১৮ AI-এর কাজ তৈরি হচ্ছে..."

        viewModelScope.launch {
            try {
                val res = graph.referenceVideoAnalyzer.analyzeReferenceLink(cleanUrl, extraNotes)
                res.onSuccess { analysis ->
                    if (attachToProjectId != null) {
                        val existing = graph.settingsRepository.getCurrentVideoStudioProjects()
                            .firstOrNull { it.id == attachToProjectId }
                        if (existing != null) {
                            val updated = existing.copy(
                                referenceVideoUrl = analysis.url,
                                referenceVideoTitle = analysis.title,
                                referenceThumbPath = analysis.localThumbPath,
                                referenceBlueprintBn = analysis.summaryBlueprintBn,
                                referenceRoleBriefs = analysis.roleBriefs
                            )
                            graph.settingsRepository.upsertVideoStudioProject(updated)
                            _statusBanner.value = "রেফারেন্স ব্লুপ্রিন্ট যুক্ত হয়েছে! ১৮ জন AI-কে কাজ বুঝিয়ে দেওয়া হয়েছে।"
                        }
                    } else {
                        _lastRefVideoAnalysis.value = analysis
                        _statusBanner.value = "রেফারেন্স ভিডিও বিশ্লেষণ সম্পন্ন! ১৮ জন AI প্রস্তুত।"
                    }
                }.onFailure { err ->
                    val msg = err.localizedMessage ?: "রেফারেন্স ভিডিও লিংক বিশ্লেষণ করা যায়নি।"
                    _refVideoErrorBn.value = msg
                    _statusBanner.value = msg
                }
            } finally {
                _isAnalyzingRefVideo.value = false
            }
        }
    }

    fun createAndStartVideoProject(
        topic: String,
        platform: com.example.data.VideoPlatform,
        durationSeconds: Int,
        styleMoodBn: String,
        characterCount: Int
    ) {
        val cleanTopic = topic.trim()
        if (cleanTopic.isBlank() || _isVideoStudioPipelineBusy.value) return

        val refDraft = _lastRefVideoAnalysis.value
        val project = com.example.data.VideoStudioProject(
            id = java.util.UUID.randomUUID().toString(),
            title = cleanTopic.take(42),
            topic = cleanTopic,
            platform = platform,
            durationSeconds = durationSeconds,
            styleMoodBn = styleMoodBn,
            characterCount = characterCount.coerceIn(1, 6),
            referenceVideoUrl = refDraft?.url.orEmpty(),
            referenceVideoTitle = refDraft?.title.orEmpty(),
            referenceThumbPath = refDraft?.localThumbPath.orEmpty(),
            referenceBlueprintBn = refDraft?.summaryBlueprintBn.orEmpty(),
            referenceRoleBriefs = refDraft?.roleBriefs.orEmpty()
        )
        _activeVideoProjectId.value = project.id
        _lastRefVideoAnalysis.value = null
        _refVideoErrorBn.value = ""
        viewModelScope.launch {
            graph.settingsRepository.upsertVideoStudioProject(project)
            runVideoCrewBatchInternal(project, phaseFilter = null)
        }
    }

    fun runVideoCrewBatch(projectId: String, phaseFilter: com.example.data.VideoCrewPhase?) {
        if (_isVideoStudioPipelineBusy.value) return
        viewModelScope.launch {
            val project = graph.settingsRepository.getCurrentVideoStudioProjects()
                .firstOrNull { it.id == projectId } ?: return@launch
            runVideoCrewBatchInternal(project, phaseFilter)
        }
    }

    private suspend fun runVideoCrewBatchInternal(
        initialProject: com.example.data.VideoStudioProject,
        phaseFilter: com.example.data.VideoCrewPhase?
    ) {
        _isVideoStudioPipelineBusy.value = true
        var workingProject = initialProject
        val rolesToRun = if (phaseFilter != null) {
            com.example.data.VideoCrewRole.entries.filter { it.phase == phaseFilter }
        } else {
            com.example.data.VideoCrewRole.entries
        }
        _statusBanner.value = "AI ভিডিও স্টুডিও: ${rolesToRun.size} জন AI কাজ শুরু করেছে..."
        try {
            val sharedResearch = kotlinx.coroutines.withContext(Dispatchers.IO) {
                runCatching {
                    val report = com.example.ai.LiveWebResearchService.research(
                        "${workingProject.topic} ${workingProject.platform.labelBn}",
                        maxSources = 5
                    )
                    if (report.hasResults) report.toAiContextBlock() else ""
                }.getOrDefault("")
            }

            // Execute in gentle waves of 2 to respect API rate limits while keeping progress fast
            val waves = rolesToRun.chunked(2)
            var doneCount = 0
            var failCount = 0

            for (wave in waves) {
                val ids = wave.map { it.id }.toSet()
                _videoStudioBusyRoles.value = _videoStudioBusyRoles.value + ids

                val results = kotlinx.coroutines.coroutineScope {
                    wave.map { role ->
                        async(Dispatchers.IO) {
                            role to graph.videoStudioEngine.runAgent(
                                project = workingProject,
                                role = role,
                                correctionNote = null,
                                sharedResearchContext = sharedResearch
                            )
                        }
                    }.map { it.await() }
                }

                val updatedMap = workingProject.deliverables.toMutableMap()
                for ((role, res) in results) {
                    res.onSuccess { deliv ->
                        updatedMap[role.id] = deliv
                        doneCount++
                    }.onFailure { err ->
                        updatedMap[role.id] = workingProject.deliverableFor(role).copy(
                            status = com.example.data.VideoCrewAgentStatus.ERROR,
                            errorText = err.localizedMessage ?: "কাজটি সম্পন্ন হয়নি",
                            updatedAtMillis = System.currentTimeMillis()
                        )
                        failCount++
                    }
                }
                workingProject = workingProject.copy(
                    deliverables = updatedMap,
                    updatedAtMillis = System.currentTimeMillis()
                )
                graph.settingsRepository.upsertVideoStudioProject(workingProject)
                _videoStudioBusyRoles.value = _videoStudioBusyRoles.value - ids
            }

            _statusBanner.value = if (failCount == 0) {
                "Auto-Editor স্টুডিও: $doneCount জন AI সফলভাবে কাজ শেষ করেছে ✨"
            } else {
                "$doneCount জন AI সম্পন্ন, $failCount জনে সমস্যা হয়েছে (কার্ডে গিয়ে রিট্রাই করুন)।"
            }
        } finally {
            _videoStudioBusyRoles.value = emptySet()
            _isVideoStudioPipelineBusy.value = false
        }
    }

    fun runVideoCrewAgent(projectId: String, role: com.example.data.VideoCrewRole) {
        if (role.id in _videoStudioBusyRoles.value) return
        viewModelScope.launch {
            val project = graph.settingsRepository.getCurrentVideoStudioProjects()
                .firstOrNull { it.id == projectId } ?: return@launch
            _videoStudioBusyRoles.value = _videoStudioBusyRoles.value + role.id
            _statusBanner.value = "${role.nameBn} কাজ করছে..."
            try {
                val res = graph.videoStudioEngine.runAgent(project, role)
                val updatedMap = project.deliverables.toMutableMap()
                res.onSuccess { deliv ->
                    updatedMap[role.id] = deliv
                    _statusBanner.value = "${role.nameBn}-এর কাজ সম্পন্ন হয়েছে ✅"
                }.onFailure { err ->
                    updatedMap[role.id] = project.deliverableFor(role).copy(
                        status = com.example.data.VideoCrewAgentStatus.ERROR,
                        errorText = err.localizedMessage ?: "কাজটি সম্পন্ন হয়নি",
                        updatedAtMillis = System.currentTimeMillis()
                    )
                    _statusBanner.value = "${role.nameBn}: ${err.localizedMessage}"
                }
                graph.settingsRepository.upsertVideoStudioProject(
                    project.copy(deliverables = updatedMap, updatedAtMillis = System.currentTimeMillis())
                )
            } finally {
                _videoStudioBusyRoles.value = _videoStudioBusyRoles.value - role.id
            }
        }
    }

    fun applyVideoCrewCorrection(
        projectId: String,
        targetRole: com.example.data.VideoCrewRole?,
        correctionText: String
    ) {
        val cleanNote = correctionText.trim()
        if (cleanNote.isBlank()) return
        viewModelScope.launch {
            val project = graph.settingsRepository.getCurrentVideoStudioProjects()
                .firstOrNull { it.id == projectId } ?: return@launch
            val targets = if (targetRole != null) {
                listOf(targetRole)
            } else {
                graph.videoStudioEngine.detectTargetRolesForCorrection(cleanNote)
            }
            val ids = targets.map { it.id }.toSet()
            _videoStudioBusyRoles.value = _videoStudioBusyRoles.value + ids
            _statusBanner.value = "ভুল সংশোধন চলছে: ${targets.joinToString(", ") { it.shortRoleBn }}..."
            try {
                val updatedMap = project.deliverables.toMutableMap()
                var fixedCount = 0
                for (role in targets) {
                    val res = graph.videoStudioEngine.runAgent(project, role, correctionNote = cleanNote)
                    res.onSuccess { deliv ->
                        updatedMap[role.id] = deliv
                        fixedCount++
                    }.onFailure { err ->
                        updatedMap[role.id] = project.deliverableFor(role).copy(
                            status = com.example.data.VideoCrewAgentStatus.ERROR,
                            errorText = err.localizedMessage ?: "সংশোধন করা যায়নি",
                            updatedAtMillis = System.currentTimeMillis()
                        )
                        _statusBanner.value = "${role.nameBn} সংশোধন ব্যর্থ: ${err.localizedMessage}"
                    }
                }
                graph.settingsRepository.upsertVideoStudioProject(
                    project.copy(deliverables = updatedMap, updatedAtMillis = System.currentTimeMillis())
                )
                if (fixedCount > 0) {
                    _statusBanner.value = "ভুল ঠিক করা হয়েছে ✅ (${targets.joinToString(", ") { it.nameBn.substringBefore(" •") }})"
                }
            } finally {
                _videoStudioBusyRoles.value = _videoStudioBusyRoles.value - ids
            }
        }
    }

    fun generateVideoThumbnail(projectId: String) {
        if (_isVideoThumbBusy.value) return
        viewModelScope.launch {
            val project = graph.settingsRepository.getCurrentVideoStudioProjects()
                .firstOrNull { it.id == projectId } ?: return@launch
            _isVideoThumbBusy.value = true
            _statusBanner.value = "জেরিন AI থাম্বনেইল ডিজাইন করছে..."
            try {
                val res = graph.videoStudioEngine.generateThumbnailForProject(project)
                res.onSuccess { path ->
                    graph.settingsRepository.upsertVideoStudioProject(
                        project.copy(thumbnailPath = path, updatedAtMillis = System.currentTimeMillis())
                    )
                    _statusBanner.value = "AI থাম্বনেইল তৈরি সম্পন্ন হয়েছে ✨"
                }.onFailure { err ->
                    _statusBanner.value = "থাম্বনেইল তৈরি হয়নি: ${err.localizedMessage}"
                }
            } finally {
                _isVideoThumbBusy.value = false
            }
        }
    }

    fun exportProjectToMp4(projectId: String) {
        if (_isVideoExportingMp4.value) return
        viewModelScope.launch {
            val project = graph.settingsRepository.getCurrentVideoStudioProjects()
                .firstOrNull { it.id == projectId } ?: return@launch
            val voices = graph.videoStudioEngine.extractCharacterVoices(project)
            val scenes = com.example.ai.VideoStudioSceneRenderer.buildScenes(project, voices)
            _isVideoExportingMp4.value = true
            _videoExportProgress.value = 0f
            _statusBanner.value = "ভিডিও রেন্ডার শুরু হয়েছে (${scenes.size} সিন)..."
            try {
                val res = com.example.ai.VideoStudioSceneRenderer.exportSlideshowMp4(
                    context = appContext,
                    project = project,
                    scenes = scenes,
                    onProgress = { p -> _videoExportProgress.value = p }
                )
                res.onSuccess { file ->
                    graph.settingsRepository.upsertVideoStudioProject(
                        project.copy(
                            exportedVideoPath = file.absolutePath,
                            updatedAtMillis = System.currentTimeMillis()
                        )
                    )
                    _statusBanner.value = "MP4 ভিডিও তৈরি সম্পন্ন হয়েছে! বক্সে প্লে করে দেখুন 🎬"
                }.onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "MP4 ভিডিও তৈরি করা যায়নি।"
                }
            } finally {
                _isVideoExportingMp4.value = false
            }
        }
    }

    fun saveExportedVideoToGallery(projectId: String) {
        viewModelScope.launch {
            val project = graph.settingsRepository.getCurrentVideoStudioProjects()
                .firstOrNull { it.id == projectId } ?: return@launch
            val path = project.exportedVideoPath
            if (path.isBlank() || !File(path).exists()) {
                _statusBanner.value = "আগে MP4 ভিডিও তৈরি করুন।"
                return@launch
            }
            val res = com.example.ai.VideoStudioSceneRenderer.saveMp4ToGallery(
                context = appContext,
                file = File(path),
                title = project.title
            )
            res.onSuccess {
                _statusBanner.value = "ভিডিওটি আপনার ফোনের গ্যালারিতে সেভ হয়েছে ✅"
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "গ্যালারিতে সেভ করা যায়নি।"
            }
        }
    }

    fun shareExportedVideo(projectId: String) {
        viewModelScope.launch {
            val project = graph.settingsRepository.getCurrentVideoStudioProjects()
                .firstOrNull { it.id == projectId } ?: return@launch
            val path = project.exportedVideoPath
            if (path.isBlank() || !File(path).exists()) {
                _statusBanner.value = "আগে MP4 ভিডিও তৈরি করুন।"
                return@launch
            }
            com.example.ai.VideoStudioSceneRenderer.shareMp4(appContext, File(path), project.title)
        }
    }

    fun connectElevenLabsKey(rawKey: String) {
        val clean = rawKey.trim()
        if (clean.isEmpty()) {
            _elevenLabsErrorBn.value = "ElevenLabs API কী পেস্ট করুন।"
            return
        }
        if (_isElevenLabsBusy.value) return
        _isElevenLabsBusy.value = true
        _elevenLabsErrorBn.value = ""
        _elevenLabsStatusBn.value = "ElevenLabs-এর সাথে সংযোগ ও ভয়েস যাচাই হচ্ছে..."
        viewModelScope.launch {
            try {
                val res = graph.elevenLabsVoiceService.fetchVoices(clean)
                res.onSuccess { voices ->
                    _elevenLabsVoices.value = voices
                    val currentVoiceId = settings.value.elevenLabsVoiceId
                    val chosenVoice = voices.firstOrNull { it.voiceId == currentVoiceId } ?: voices.first()
                    graph.settingsRepository.saveElevenLabsConfig(
                        apiKey = clean,
                        voiceId = chosenVoice.voiceId,
                        enabled = true,
                        modelId = settings.value.elevenLabsModelId
                    )
                    graph.elevenLabsVoiceService.fetchSubscriptionQuota(clean).onSuccess {
                        _elevenLabsQuota.value = it
                    }
                    _elevenLabsStatusBn.value = "সংযুক্ত হয়েছে ✅ (${voices.size}টি ভয়েস পাওয়া গেছে)"
                    _elevenLabsErrorBn.value = ""
                    _statusBanner.value = "ElevenLabs সংযুক্ত: ${chosenVoice.name} (${voices.size} ভয়েস)"
                }.onFailure { err ->
                    val msg = err.localizedMessage ?: "ElevenLabs সংযোগ ব্যর্থ হয়েছে।"
                    _elevenLabsErrorBn.value = msg
                    _elevenLabsStatusBn.value = ""
                    _statusBanner.value = msg
                }
            } finally {
                _isElevenLabsBusy.value = false
            }
        }
    }

    fun refreshElevenLabsVoices() {
        val key = settings.value.elevenLabsApiKey.trim()
        if (key.isEmpty() || _isElevenLabsBusy.value) return
        _isElevenLabsBusy.value = true
        _elevenLabsErrorBn.value = ""
        viewModelScope.launch {
            try {
                val res = graph.elevenLabsVoiceService.fetchVoices(key)
                res.onSuccess { voices ->
                    _elevenLabsVoices.value = voices
                    if (settings.value.elevenLabsVoiceId.isBlank() && voices.isNotEmpty()) {
                        graph.settingsRepository.setElevenLabsVoiceId(voices.first().voiceId)
                    }
                    graph.elevenLabsVoiceService.fetchSubscriptionQuota(key).onSuccess {
                        _elevenLabsQuota.value = it
                    }
                    _elevenLabsStatusBn.value = "ভয়েস তালিকা আপডেট হয়েছে (${voices.size}টি)"
                }.onFailure { err ->
                    _elevenLabsErrorBn.value = err.localizedMessage ?: "ভয়েস লোড করা যায়নি।"
                }
            } finally {
                _isElevenLabsBusy.value = false
            }
        }
    }

    fun selectElevenLabsVoice(voiceId: String) {
        viewModelScope.launch {
            graph.settingsRepository.setElevenLabsVoiceId(voiceId)
            val vName = _elevenLabsVoices.value.firstOrNull { it.voiceId == voiceId }?.name ?: "ভয়েস"
            _elevenLabsStatusBn.value = "নির্বাচিত ভয়েস: $vName"
        }
    }

    fun selectElevenLabsModel(modelId: String) {
        viewModelScope.launch {
            graph.settingsRepository.setElevenLabsModelId(modelId)
            val label = com.example.ai.ELEVENLABS_MODEL_OPTIONS.firstOrNull { it.id == modelId }?.labelBn ?: modelId
            _elevenLabsStatusBn.value = "সক্রিয় মডেল: $label"
        }
    }

    fun setElevenLabsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            graph.settingsRepository.setElevenLabsEnabled(enabled)
            _statusBanner.value = if (enabled) "ElevenLabs ভয়েসওভার চালু হয়েছে ✅" else "built-in অ্যান্ড্রয়েড ভয়েস চালু রয়েছে"
        }
    }

    fun disconnectElevenLabs() {
        graph.elevenLabsVoiceService.stop()
        _elevenLabsVoices.value = emptyList()
        _elevenLabsQuota.value = null
        _elevenLabsStatusBn.value = ""
        _elevenLabsErrorBn.value = ""
        viewModelScope.launch {
            graph.settingsRepository.clearElevenLabsConfig()
            _statusBanner.value = "ElevenLabs API কী মুছে ফেলা হয়েছে।"
        }
    }

    fun generateElevenLabsSfx(prompt: String, durationSeconds: Float) {
        val key = settings.value.elevenLabsApiKey.trim()
        if (key.isEmpty()) {
            _elevenLabsErrorBn.value = "আগে ElevenLabs API কী সংযুক্ত করুন।"
            return
        }
        val clean = prompt.trim()
        if (clean.isEmpty() || _isElevenLabsSfxBusy.value) return
        _isElevenLabsSfxBusy.value = true
        _elevenLabsErrorBn.value = ""
        _statusBanner.value = "ElevenLabs সাউন্ড ইফেক্ট তৈরি হচ্ছে..."
        viewModelScope.launch {
            try {
                graph.speechAnnouncer.stop()
                val res = graph.elevenLabsVoiceService.generateSoundEffectAndPlay(
                    rawApiKey = key,
                    prompt = clean,
                    durationSeconds = durationSeconds
                )
                res.onSuccess {
                    _elevenLabsStatusBn.value = "সাউন্ড ইফেক্ট প্লে হয়েছে ✨"
                    graph.elevenLabsVoiceService.fetchSubscriptionQuota(key).onSuccess {
                        _elevenLabsQuota.value = it
                    }
                }.onFailure { err ->
                    val msg = err.localizedMessage ?: "সাউন্ড ইফেক্ট তৈরি হয়নি।"
                    _elevenLabsErrorBn.value = msg
                    _statusBanner.value = msg
                }
            } finally {
                _isElevenLabsSfxBusy.value = false
            }
        }
    }

    fun previewElevenLabsVoice(voiceId: String) {
        val key = settings.value.elevenLabsApiKey.trim()
        if (key.isEmpty()) {
            _elevenLabsErrorBn.value = "আগে ElevenLabs API কী সংযুক্ত করুন।"
            return
        }
        viewModelScope.launch {
            _isElevenLabsBusy.value = true
            _elevenLabsErrorBn.value = ""
            try {
                graph.speechAnnouncer.stop()
                val res = graph.elevenLabsVoiceService.synthesizeAndPlay(
                    apiKey = key,
                    voiceId = voiceId,
                    text = "হ্যালো! আমি আপনার AI ভিডিও স্টুডিওর নতুন ভয়েসওভার আর্টিস্ট।",
                    modelId = settings.value.elevenLabsModelId
                )
                res.onFailure { err ->
                    _elevenLabsErrorBn.value = err.localizedMessage ?: "প্রিভিউ শোনানো যায়নি।"
                }
            } finally {
                _isElevenLabsBusy.value = false
            }
        }
    }

    private suspend fun ensureElevenLabsVoicesLoaded(): List<com.example.ai.ElevenLabsVoice> {
        val cached = _elevenLabsVoices.value
        if (cached.isNotEmpty()) return cached
        val key = settings.value.elevenLabsApiKey.trim()
        if (key.isEmpty()) return emptyList()
        return graph.elevenLabsVoiceService.fetchVoices(key)
            .onSuccess { list ->
                _elevenLabsVoices.value = list
                if (settings.value.elevenLabsVoiceId.isBlank() && list.isNotEmpty()) {
                    graph.settingsRepository.setElevenLabsVoiceId(list.first().voiceId)
                }
            }
            .getOrDefault(emptyList())
    }

    fun speakCharacterVoiceLine(line: com.example.data.VideoStudioCharacterVoice) {
        val currentSettings = settings.value
        val elKey = currentSettings.elevenLabsApiKey.trim()
        if (currentSettings.elevenLabsEnabled && elKey.isNotEmpty()) {
            viewModelScope.launch {
                val voices = ensureElevenLabsVoicesLoaded()
                val chosenVoiceId = currentSettings.elevenLabsVoiceId.takeIf { it.isNotBlank() }
                    ?: voices.firstOrNull()?.voiceId
                    ?: ""
                if (chosenVoiceId.isBlank()) {
                    graph.speechAnnouncer.speakWithVoiceStyle(
                        text = line.dialogueText,
                        pitch = line.pitch,
                        rate = line.speechRate,
                        flushCurrent = true
                    )
                    return@launch
                }
                graph.speechAnnouncer.stop()
                _statusBanner.value = "ElevenLabs ভয়েসওভার চলছে: ${line.characterName}..."
                val res = graph.elevenLabsVoiceService.synthesizeAndPlay(
                    apiKey = elKey,
                    voiceId = chosenVoiceId,
                    text = line.dialogueText,
                    modelId = currentSettings.elevenLabsModelId
                )
                res.onFailure { err ->
                    _elevenLabsErrorBn.value = err.localizedMessage ?: "ElevenLabs ত্রুটি"
                    _statusBanner.value = "${err.localizedMessage ?: "ElevenLabs ব্যর্থ"} — built-in ভয়েসে শোনানো হচ্ছে।"
                    graph.speechAnnouncer.speakWithVoiceStyle(
                        text = line.dialogueText,
                        pitch = line.pitch,
                        rate = line.speechRate,
                        flushCurrent = true
                    )
                }
            }
        } else {
            graph.elevenLabsVoiceService.stop()
            graph.speechAnnouncer.speakWithVoiceStyle(
                text = line.dialogueText,
                pitch = line.pitch,
                rate = line.speechRate,
                flushCurrent = true
            )
        }
    }

    fun playAllCharacterVoiceovers(projectId: String) {
        viewModelScope.launch {
            val project = graph.settingsRepository.getCurrentVideoStudioProjects()
                .firstOrNull { it.id == projectId } ?: return@launch
            val lines = graph.videoStudioEngine.extractCharacterVoices(project)
            if (lines.isEmpty()) {
                _statusBanner.value = "ভয়েসওভার সংলাপ পেতে আগে কবীর (মাল্টি-ভয়েস অ্যাক্টর) রান করুন।"
                return@launch
            }
            val currentSettings = settings.value
            val elKey = currentSettings.elevenLabsApiKey.trim()
            if (currentSettings.elevenLabsEnabled && elKey.isNotEmpty()) {
                val voices = ensureElevenLabsVoicesLoaded()
                if (voices.isNotEmpty()) {
                    graph.speechAnnouncer.stop()
                    val characterVoiceMap = mutableMapOf<String, String>()
                    var nextIdx = 0
                    val primaryId = currentSettings.elevenLabsVoiceId.takeIf { id -> voices.any { it.voiceId == id } }
                    val orderedVoices = if (primaryId != null) {
                        listOf(voices.first { it.voiceId == primaryId }) + voices.filterNot { it.voiceId == primaryId }
                    } else {
                        voices
                    }
                    graph.elevenLabsVoiceService.playAllSequential(
                        scope = viewModelScope,
                        apiKey = elKey,
                        lines = lines,
                        voiceIdPicker = { _, line ->
                            characterVoiceMap.getOrPut(line.characterName) {
                                val chosen = orderedVoices[nextIdx % orderedVoices.size]
                                nextIdx++
                                chosen.voiceId
                            }
                        },
                        modelId = currentSettings.elevenLabsModelId,
                        onLineStart = { idx, line ->
                            _statusBanner.value = "ElevenLabs (${idx + 1}/${lines.size}): ${line.characterName}"
                        },
                        onFallbackLine = { line, msg ->
                            _elevenLabsErrorBn.value = msg
                            graph.speechAnnouncer.speakWithVoiceStyle(
                                text = line.dialogueText,
                                pitch = line.pitch,
                                rate = line.speechRate,
                                flushCurrent = false
                            )
                        },
                        onCompleted = {
                            _statusBanner.value = "সব চরিত্রের ভয়েসওভার শেষ হয়েছে ✅"
                        }
                    )
                    return@launch
                }
            }
            graph.elevenLabsVoiceService.stop()
            lines.forEachIndexed { idx, line ->
                graph.speechAnnouncer.speakWithVoiceStyle(
                    text = line.dialogueText,
                    pitch = line.pitch,
                    rate = line.speechRate,
                    flushCurrent = idx == 0
                )
            }
            _statusBanner.value = "সব চরিত্রের ভয়েসওভার (${lines.size} লাইন) চলছে..."
        }
    }

    fun stopVoiceoverPlayback() {
        monitor2DPlaybackJob?.cancel()
        monitor2DPlaybackJob = null
        _monitor2DPlayingProjectId.value = null
        _monitor2DVoiceSpeaking.value = false
        graph.elevenLabsVoiceService.stop()
        graph.speechAnnouncer.stop()
    }

    // ==================== Live Screen Monitor + 2D Explainer + ElevenLabs Voice Clone ====================

    fun captureLiveScreenContext() {
        val accText = PriyaAccessibilityService.instance?.readScreenSummary(maxItems = 55).orEmpty()
        val liveBmp = com.example.remote.ScreenShareForegroundService.decodeLatestScreenBitmap()
        if (accText.isNotBlank()) {
            _monitorScreenSummary.value = accText
        }
        if (liveBmp != null) {
            _monitorScreenBitmap.value = liveBmp
        }
        _statusBanner.value = when {
            liveBmp != null && accText.isNotBlank() -> "লাইভ স্ক্রিন ফ্রেম ও টেক্সট ক্যাপচার হয়েছে ✅"
            liveBmp != null -> "লাইভ স্ক্রিন ফ্রেম ক্যাপচার হয়েছে ✅"
            accText.isNotBlank() -> "বর্তমান স্ক্রিনের টেক্সট পড়া হয়েছে ✅"
            else -> "স্ক্রিন পড়ার জন্য লাইভ স্ক্রিন ক্যাপচার বা স্ক্রিনশট বেছে নিন অথবা Accessibility চালু করুন।"
        }
    }

    fun applyPendingOverlayScreenText(summary: String) {
        if (summary.isNotBlank()) {
            _monitorScreenSummary.value = summary
        }
        com.example.remote.ScreenShareForegroundService.decodeLatestScreenBitmap()?.let {
            _monitorScreenBitmap.value = it
        }
    }

    fun setMonitorScreenBitmapFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val bmp = decodeUriBitmap(uri)
            if (bmp != null) {
                _monitorScreenBitmap.value = bmp
                _statusBanner.value = "স্ক্রিনশট লোড হয়েছে — এখন AI-কে জিজ্ঞাসা করুন ✨"
            } else {
                _statusBanner.value = "ছবি পড়া যায়নি।"
            }
        }
    }

    fun clearMonitorScreenContext() {
        _monitorScreenBitmap.value = null
        _monitorScreenSummary.value = ""
    }

    fun selectMonitor2DProject(projectId: String) {
        if (_monitor2DPlayingProjectId.value != null && _monitor2DPlayingProjectId.value != projectId) {
            stopVoiceoverPlayback()
        }
        _activeMonitor2DProjectId.value = projectId
        _monitor2DActiveSceneIndex.value = 0
    }

    fun deleteMonitor2DProject(projectId: String) {
        viewModelScope.launch {
            if (_monitor2DPlayingProjectId.value == projectId) {
                stopVoiceoverPlayback()
            }
            graph.settingsRepository.deleteLiveMonitor2DProject(projectId)
            if (_activeMonitor2DProjectId.value == projectId) {
                _activeMonitor2DProjectId.value = null
            }
            _statusBanner.value = "2D এক্সপ্লেইনার প্রজেক্ট মুছে ফেলা হয়েছে।"
        }
    }

    fun generateLiveMonitor2DExplainer(
        question: String,
        webUrl: String,
        includeScreenContext: Boolean,
        autoPlayWithVoiceAndMp4: Boolean = true
    ) {
        if (_isGeneratingMonitor2D.value) return
        val screenText = if (includeScreenContext) _monitorScreenSummary.value else ""
        val screenBmp = if (includeScreenContext) _monitorScreenBitmap.value else null

        val currentSettings = settings.value
        val activeVoiceName = if (currentSettings.elevenLabsEnabled && currentSettings.elevenLabsApiKey.isNotBlank()) {
            _elevenLabsVoices.value.firstOrNull { it.voiceId == currentSettings.elevenLabsVoiceId }?.name
                ?.let { "ElevenLabs: $it" } ?: "ElevenLabs ভয়েস"
        } else {
            "প্রিয়া বাংলা ভয়েস"
        }

        stopVoiceoverPlayback()
        _isGeneratingMonitor2D.value = true
        _monitor2DStatusBn.value = "লাইভ ইন্টারনেট ও স্ক্রিন বিশ্লেষণ শুরু হয়েছে..."
        viewModelScope.launch {
            try {
                val res = graph.liveScreen2DMonitorEngine.generateExplainer(
                    question = question,
                    webUrl = webUrl,
                    screenSummary = screenText,
                    screenBitmap = screenBmp,
                    voiceLabelBn = activeVoiceName,
                    onPhaseUpdate = { phase -> _monitor2DStatusBn.value = phase }
                )
                val initialProject = res.getOrElse { err ->
                    val msg = err.localizedMessage ?: "লাইভ মনিটর ব্যাখ্যা তৈরি করা যায়নি।"
                    _monitor2DStatusBn.value = msg
                    _statusBanner.value = msg
                    return@launch
                }

                graph.settingsRepository.upsertLiveMonitor2DProject(initialProject)
                _activeMonitor2DProjectId.value = initialProject.id
                _monitor2DActiveSceneIndex.value = 0

                // Automatically synthesize ElevenLabs (or TTS fallback) audio per scene
                val voicedProject = synthesizeVoiceClipsForMonitor2DProject(initialProject)
                graph.settingsRepository.upsertLiveMonitor2DProject(voicedProject)

                _statusBanner.value = "ভয়েস ও 2D অ্যানিমেশন প্রস্তুত — এখনই প্লে হচ্ছে 🎬"
                if (autoPlayWithVoiceAndMp4 && voicedProject.scenes.isNotEmpty()) {
                    startMonitor2DSynchronizedPlayback(
                        projectId = voicedProject.id,
                        startIndex = 0,
                        isMuted = false
                    )
                    // Concurrently prepare real MP4 WITH audio in background so playback + save work seamlessly
                    launch {
                        exportMonitor2DToMp4Internal(voicedProject.id)
                    }
                } else {
                    _monitor2DStatusBn.value = "${voicedProject.scenes.size}টি 2D ধাপ ও ভয়েস প্রস্তুত ✅"
                }
            } finally {
                _isGeneratingMonitor2D.value = false
            }
        }
    }

    fun refineLiveMonitor2DExplainer(projectId: String, feedbackNote: String) {
        if (_isGeneratingMonitor2D.value) return
        stopVoiceoverPlayback()
        _isGeneratingMonitor2D.value = true
        _monitor2DStatusBn.value = "AI ডিরেক্টর 2D সিন আপডেট করছে..."
        viewModelScope.launch {
            try {
                val existing = graph.settingsRepository.getCurrentLiveMonitor2DProjects()
                    .firstOrNull { it.id == projectId } ?: return@launch
                val res = graph.liveScreen2DMonitorEngine.refineExplainer(
                    project = existing,
                    feedbackNote = feedbackNote,
                    onPhaseUpdate = { phase -> _monitor2DStatusBn.value = phase }
                )
                val updated = res.getOrElse { err ->
                    val msg = err.localizedMessage ?: "সংশোধন করা যায়নি।"
                    _monitor2DStatusBn.value = msg
                    _statusBanner.value = msg
                    return@launch
                }
                graph.settingsRepository.upsertLiveMonitor2DProject(updated)
                val voiced = synthesizeVoiceClipsForMonitor2DProject(updated)
                graph.settingsRepository.upsertLiveMonitor2DProject(voiced)

                _statusBanner.value = "নতুন 2D দৃশ্য ও ভয়েস আপডেট হয়েছে — প্লে হচ্ছে ✨"
                startMonitor2DSynchronizedPlayback(projectId = voiced.id, startIndex = 0, isMuted = false)
                launch {
                    exportMonitor2DToMp4Internal(voiced.id)
                }
            } finally {
                _isGeneratingMonitor2D.value = false
            }
        }
    }

    private suspend fun synthesizeVoiceClipsForMonitor2DProject(
        project: com.example.data.Monitor2DExplainerProject
    ): com.example.data.Monitor2DExplainerProject {
        val currentSettings = settings.value
        val elKey = currentSettings.elevenLabsApiKey.trim()
        val useElevenLabs = currentSettings.elevenLabsEnabled && elKey.isNotEmpty()
        val chosenVoiceId = if (useElevenLabs) {
            val voices = ensureElevenLabsVoicesLoaded()
            currentSettings.elevenLabsVoiceId.takeIf { it.isNotBlank() }
                ?: voices.firstOrNull()?.voiceId
                ?: ""
        } else ""
        val chosenVoiceName = if (useElevenLabs && chosenVoiceId.isNotBlank()) {
            _elevenLabsVoices.value.firstOrNull { it.voiceId == chosenVoiceId }?.name
                ?.let { "ElevenLabs: $it" } ?: "ElevenLabs ভয়েস"
        } else {
            "প্রিয়া বাংলা ভয়েস"
        }

        val fallbackDir = File(appContext.cacheDir, "monitor2d_tts").apply { mkdirs() }
        var usedElevenLabsAtLeastOnce = false
        var elevenLabsWarning: String? = null

        val enrichedScenes = project.scenes.mapIndexed { idx, sc ->
            val existingFile = sc.audioPath.takeIf { it.isNotBlank() }?.let { File(it) }
                ?.takeIf { it.exists() && it.length() > 256L }
            if (existingFile != null && sc.audioDurationMs > 300L) {
                return@mapIndexed sc
            }

            _monitor2DStatusBn.value = if (useElevenLabs && chosenVoiceId.isNotBlank()) {
                "ElevenLabs নিজেই ভয়েস তৈরি করছে (ধাপ ${idx + 1}/${project.scenes.size})..."
            } else {
                "2D ভয়েসওভার তৈরি হচ্ছে (ধাপ ${idx + 1}/${project.scenes.size})..."
            }

            var audioFile: File? = null
            var voiceLabel = ""

            if (useElevenLabs && chosenVoiceId.isNotBlank()) {
                val elRes = graph.elevenLabsVoiceService.synthesizeToFile(
                    rawApiKey = elKey,
                    voiceId = chosenVoiceId,
                    text = sc.narrationBn,
                    modelId = currentSettings.elevenLabsModelId
                )
                elRes.onSuccess { file ->
                    audioFile = file
                    voiceLabel = "ElevenLabs"
                    usedElevenLabsAtLeastOnce = true
                }.onFailure { err ->
                    elevenLabsWarning = err.localizedMessage
                }
            }

            if (audioFile == null) {
                val wavFile = File(fallbackDir, "tts_${project.id}_${sc.stepNumber}_$idx.wav")
                val ok = graph.speechAnnouncer.synthesizeToFileSuspending(sc.narrationBn, wavFile)
                if (ok) {
                    audioFile = wavFile
                    voiceLabel = "প্রিয়া TTS"
                }
            }

            val durMs = audioFile?.let {
                graph.elevenLabsVoiceService.probeAudioDurationMs(it, sc.narrationBn)
            } ?: (sc.narrationBn.trim().length * 78L).coerceIn(2_500L, 12_000L)

            sc.copy(
                audioPath = audioFile?.absolutePath.orEmpty(),
                audioDurationMs = durMs,
                voiceSourceLabel = voiceLabel.ifBlank { if (useElevenLabs) "ElevenLabs" else "প্রিয়া TTS" }
            )
        }

        if (elevenLabsWarning != null && !usedElevenLabsAtLeastOnce) {
            _elevenLabsErrorBn.value = elevenLabsWarning.orEmpty()
        }

        return project.copy(
            scenes = enrichedScenes,
            usedVoiceLabelBn = if (usedElevenLabsAtLeastOnce) chosenVoiceName else "প্রিয়া বাংলা TTS",
            updatedAtMillis = System.currentTimeMillis()
        )
    }

    fun startMonitor2DSynchronizedPlayback(
        projectId: String,
        startIndex: Int = 0,
        isMuted: Boolean = false
    ) {
        monitor2DPlaybackJob?.cancel()
        graph.elevenLabsVoiceService.stop()
        graph.speechAnnouncer.stop()

        monitor2DPlaybackJob = viewModelScope.launch {
            val project = graph.settingsRepository.getCurrentLiveMonitor2DProjects()
                .firstOrNull { it.id == projectId } ?: return@launch
            if (project.scenes.isEmpty()) return@launch

            _monitor2DPlayingProjectId.value = projectId
            val safeStart = startIndex.coerceIn(0, project.scenes.lastIndex)

            try {
                val currentSettings = settings.value
                val elKey = currentSettings.elevenLabsApiKey.trim()
                val chosenVoiceId = if (currentSettings.elevenLabsEnabled && elKey.isNotEmpty()) {
                    val voices = ensureElevenLabsVoicesLoaded()
                    currentSettings.elevenLabsVoiceId.takeIf { id -> voices.any { it.voiceId == id } }
                        ?: voices.firstOrNull()?.voiceId
                        ?: ""
                } else ""

                for (idx in safeStart until project.scenes.size) {
                    val sc = project.scenes[idx]
                    _monitor2DActiveSceneIndex.value = idx
                    _monitor2DVoiceSpeaking.value = !isMuted

                    val durFallback = sc.audioDurationMs.takeIf { it > 400L }
                        ?: (sc.narrationBn.trim().length * 78L).coerceIn(2_500L, 12_000L)

                    if (isMuted) {
                        _monitor2DStatusBn.value = "মিউট মোডে 2D চলছে (ধাপ ${idx + 1}/${project.scenes.size})"
                        kotlinx.coroutines.delay(durFallback)
                    } else {
                        val existingFile = sc.audioPath.takeIf { it.isNotBlank() }?.let { File(it) }
                            ?.takeIf { it.exists() && it.length() > 128L }

                        _monitor2DStatusBn.value = if (sc.voiceSourceLabel.isNotBlank()) {
                            "${sc.voiceSourceLabel} কথা বলছে (ধাপ ${idx + 1}/${project.scenes.size})"
                        } else {
                            "ভয়েস ও 2D ব্যাখ্যা চলছে (ধাপ ${idx + 1}/${project.scenes.size})"
                        }

                        if (existingFile != null) {
                            graph.elevenLabsVoiceService.playAudioFileSuspending(existingFile)
                        } else if (chosenVoiceId.isNotBlank() && elKey.isNotBlank()) {
                            val res = graph.elevenLabsVoiceService.synthesizeAndPlay(
                                apiKey = elKey,
                                voiceId = chosenVoiceId,
                                text = sc.narrationBn,
                                modelId = currentSettings.elevenLabsModelId
                            )
                            if (res.isFailure) {
                                _elevenLabsErrorBn.value = res.exceptionOrNull()?.localizedMessage.orEmpty()
                                graph.speechAnnouncer.speak(sc.narrationBn, flushCurrent = true)
                                kotlinx.coroutines.delay(durFallback)
                            }
                        } else {
                            graph.speechAnnouncer.speak(sc.narrationBn, flushCurrent = true)
                            kotlinx.coroutines.delay(durFallback)
                        }
                    }
                }
                // Speech ended on the last scene -> video playback ends cleanly ("কথা বলা শেষ, ভিডিওটাও শেষ")
                _monitor2DStatusBn.value = "ভয়েস বলা ও 2D ভিডিও সম্পন্ন হয়েছে ✅"
            } finally {
                _monitor2DVoiceSpeaking.value = false
                if (_monitor2DPlayingProjectId.value == projectId) {
                    _monitor2DPlayingProjectId.value = null
                }
            }
        }
    }

    fun selectMonitor2DSceneStep(projectId: String, index: Int, autoPlayIfActive: Boolean = false) {
        _monitor2DActiveSceneIndex.value = index.coerceAtLeast(0)
        if (_monitor2DPlayingProjectId.value == projectId || autoPlayIfActive) {
            startMonitor2DSynchronizedPlayback(projectId = projectId, startIndex = index, isMuted = false)
        }
    }

    fun speakMonitor2DText(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val currentSettings = settings.value
        val elKey = currentSettings.elevenLabsApiKey.trim()
        if (currentSettings.elevenLabsEnabled && elKey.isNotEmpty()) {
            viewModelScope.launch {
                val voices = ensureElevenLabsVoicesLoaded()
                val chosenVoiceId = currentSettings.elevenLabsVoiceId.takeIf { it.isNotBlank() }
                    ?: voices.firstOrNull()?.voiceId
                    ?: ""
                if (chosenVoiceId.isBlank()) {
                    graph.speechAnnouncer.speak(clean, flushCurrent = true)
                    return@launch
                }
                graph.speechAnnouncer.stop()
                _monitor2DVoiceSpeaking.value = true
                try {
                    val res = graph.elevenLabsVoiceService.synthesizeAndPlay(
                        apiKey = elKey,
                        voiceId = chosenVoiceId,
                        text = clean,
                        modelId = currentSettings.elevenLabsModelId
                    )
                    res.onFailure { err ->
                        _elevenLabsErrorBn.value = err.localizedMessage ?: "ElevenLabs ভয়েস ত্রুটি"
                        graph.speechAnnouncer.speak(clean, flushCurrent = true)
                    }
                } finally {
                    _monitor2DVoiceSpeaking.value = false
                }
            }
        } else {
            graph.elevenLabsVoiceService.stop()
            graph.speechAnnouncer.speak(clean, flushCurrent = true)
        }
    }

    fun playAllMonitor2DScenes(projectId: String) {
        startMonitor2DSynchronizedPlayback(projectId = projectId, startIndex = 0, isMuted = false)
    }

    fun exportMonitor2DToMp4(projectId: String) {
        if (_isExportingMonitor2DMp4.value) return
        viewModelScope.launch {
            exportMonitor2DToMp4Internal(projectId)
        }
    }

    private suspend fun exportMonitor2DToMp4Internal(projectId: String) {
        if (_isExportingMonitor2DMp4.value) return
        var project = graph.settingsRepository.getCurrentLiveMonitor2DProjects()
            .firstOrNull { it.id == projectId } ?: return
        _isExportingMonitor2DMp4.value = true
        _monitor2DExportProgress.value = 0f
        try {
            // Ensure every scene has real voice audio (ElevenLabs or TTS fallback) before muxing MP4
            val needsAudio = project.scenes.any { it.audioPath.isBlank() || !File(it.audioPath).exists() }
            if (needsAudio) {
                project = synthesizeVoiceClipsForMonitor2DProject(project)
                graph.settingsRepository.upsertLiveMonitor2DProject(project)
            }
            val res = com.example.ai.LiveScreen2DRenderer.exportExplainerMp4(
                context = appContext,
                project = project,
                onProgress = { p -> _monitor2DExportProgress.value = p }
            )
            res.onSuccess { file ->
                val latest = graph.settingsRepository.getCurrentLiveMonitor2DProjects()
                    .firstOrNull { it.id == projectId } ?: project
                graph.settingsRepository.upsertLiveMonitor2DProject(
                    latest.copy(
                        scenes = project.scenes,
                        usedVoiceLabelBn = project.usedVoiceLabelBn,
                        exportedVideoPath = file.absolutePath,
                        updatedAtMillis = System.currentTimeMillis()
                    )
                )
                _statusBanner.value = "ভয়েস সহ 2D MP4 ভিডিও প্রস্তুত! প্লে করে দেখুন 🎬"
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "2D MP4 রেন্ডার করা যায়নি।"
            }
        } finally {
            _isExportingMonitor2DMp4.value = false
        }
    }

    fun saveMonitor2DMp4ToGallery(projectId: String) {
        viewModelScope.launch {
            val project = graph.settingsRepository.getCurrentLiveMonitor2DProjects()
                .firstOrNull { it.id == projectId } ?: return@launch
            val path = project.exportedVideoPath
            if (path.isBlank() || !File(path).exists()) {
                _statusBanner.value = "আগে 2D MP4 ভিডিও তৈরি করুন।"
                return@launch
            }
            val res = com.example.ai.VideoStudioSceneRenderer.saveMp4ToGallery(
                context = appContext,
                file = File(path),
                title = project.question.take(32).ifBlank { "Priya2DExplainer" }
            )
            res.onSuccess {
                _statusBanner.value = "2D ভিডিও ফোনের গ্যালারিতে সেভ হয়েছে ✅"
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "গ্যালারিতে সেভ করা যায়নি।"
            }
        }
    }

    fun shareMonitor2DMp4(projectId: String) {
        viewModelScope.launch {
            val project = graph.settingsRepository.getCurrentLiveMonitor2DProjects()
                .firstOrNull { it.id == projectId } ?: return@launch
            val path = project.exportedVideoPath
            if (path.isBlank() || !File(path).exists()) {
                _statusBanner.value = "আগে 2D MP4 ভিডিও তৈরি করুন।"
                return@launch
            }
            com.example.ai.VideoStudioSceneRenderer.shareMp4(
                context = appContext,
                file = File(path),
                title = project.question.take(50)
            )
        }
    }

    fun cloneElevenLabsVoiceFromFile(voiceName: String, audioFile: File) {
        val key = settings.value.elevenLabsApiKey.trim()
        if (key.isEmpty()) {
            _elevenLabsErrorBn.value = "ভয়েস ক্লোন করতে আগে ElevenLabs API কী সংযুক্ত করুন।"
            _statusBanner.value = "আগে ElevenLabs API কী সংযুক্ত করুন।"
            return
        }
        if (_isCloningElevenLabsVoice.value) return
        _isCloningElevenLabsVoice.value = true
        _elevenLabsErrorBn.value = ""
        _elevenLabsStatusBn.value = "ElevenLabs-এ '$voiceName' ভয়েস ক্লোন হচ্ছে..."
        viewModelScope.launch {
            try {
                val res = graph.elevenLabsVoiceService.cloneVoiceFromAudio(
                    rawApiKey = key,
                    voiceName = voiceName,
                    audioFile = audioFile
                )
                res.onSuccess { cloned ->
                    graph.settingsRepository.saveElevenLabsConfig(
                        apiKey = key,
                        voiceId = cloned.voiceId,
                        enabled = true,
                        modelId = settings.value.elevenLabsModelId
                    )
                    // Refresh voices list so the new cloned voice appears right away
                    graph.elevenLabsVoiceService.fetchVoices(key).onSuccess { list ->
                        _elevenLabsVoices.value = list
                    }.onFailure {
                        _elevenLabsVoices.value = listOf(cloned) + _elevenLabsVoices.value
                    }
                    _elevenLabsStatusBn.value = "ভয়েস ক্লোন সফল: ${cloned.name} ✅"
                    _statusBanner.value = "নতুন ভয়েস '${cloned.name}' ক্লোন ও সেট হয়েছে 🎙️"
                }.onFailure { err ->
                    val msg = err.localizedMessage ?: "ভয়েস ক্লোন করা যায়নি।"
                    _elevenLabsErrorBn.value = msg
                    _elevenLabsStatusBn.value = ""
                    _statusBanner.value = msg
                }
            } finally {
                _isCloningElevenLabsVoice.value = false
            }
        }
    }

    fun cloneElevenLabsVoiceFromUri(voiceName: String, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val outDir = File(appContext.cacheDir, "voice_clone").apply { mkdirs() }
            val mime = appContext.contentResolver.getType(uri).orEmpty().lowercase()
            val ext = when {
                "mpeg" in mime || "mp3" in mime -> "mp3"
                "wav" in mime -> "wav"
                "ogg" in mime -> "ogg"
                "webm" in mime -> "webm"
                else -> "m4a"
            }
            val tmpFile = File(outDir, "sample_${System.currentTimeMillis()}.$ext")
            val copied = runCatching {
                appContext.contentResolver.openInputStream(uri)?.use { input ->
                    tmpFile.outputStream().use { out -> input.copyTo(out) }
                }
                tmpFile.exists() && tmpFile.length() > 1024L
            }.getOrDefault(false)
            if (!copied) {
                tmpFile.delete()
                _elevenLabsErrorBn.value = "অডিও ফাইল পড়া যায়নি।"
                _statusBanner.value = "অডিও ফাইল পড়া যায়নি।"
                return@launch
            }
            cloneElevenLabsVoiceFromFile(voiceName, tmpFile)
        }
    }

    private fun decodeUriBitmap(uri: Uri): Bitmap? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(appContext.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, _, _ -> decoder.isMutableRequired = true }
        } else {
            appContext.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
        }
    }
}
