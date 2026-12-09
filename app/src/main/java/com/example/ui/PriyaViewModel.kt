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
import com.example.data.AppStateBus
import com.example.data.AssistantSettings
import com.example.data.AssistantVoice
import com.example.data.AutoReplyStatus
import com.example.data.CapturedMessage
import com.example.data.ConversationEntry
import com.example.data.InstalledAppInfo
import com.example.data.LiveVoiceState
import com.example.data.MemoryItem
import com.example.data.SmartReminder
import com.example.data.VoiceNote
import com.example.di.PriyaAppGraph
import com.example.service.PriyaAccessibilityService
import com.example.service.PriyaNotificationListenerService
import com.example.service.PriyaVoiceForegroundService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SystemPermissionsStatus(
    val accessibilityEnabled: Boolean = false,
    val notificationAccessEnabled: Boolean = false,
    val overlayGranted: Boolean = false,
    val batteryUnrestricted: Boolean = false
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

    val liveState: StateFlow<LiveVoiceState> = AppStateBus.liveState
    val conversations: StateFlow<List<ConversationEntry>> = AppStateBus.conversations
    val capturedMessages: StateFlow<List<CapturedMessage>> = AppStateBus.capturedMessages
    val wakeWordServiceRunning: StateFlow<Boolean> = AppStateBus.wakeWordServiceRunning
    val wakeWordListening: StateFlow<Boolean> = AppStateBus.wakeWordListening
    val floatingOrbVisible: StateFlow<Boolean> = AppStateBus.floatingOrbVisible
    val lastVisionResult: StateFlow<String?> = AppStateBus.lastVisionResult
    val incomingCallerLabel: StateFlow<String?> = AppStateBus.incomingCallerLabel
    val isTextBusy: StateFlow<Boolean> = graph.voiceManager.isTextBusy

    private val _isVisionBusy = MutableStateFlow(false)
    val isVisionBusy: StateFlow<Boolean> = _isVisionBusy.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _permissionsStatus = MutableStateFlow(SystemPermissionsStatus())
    val permissionsStatus: StateFlow<SystemPermissionsStatus> = _permissionsStatus.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    init {
        refreshInstalledApps()
        refreshSystemPermissions()
        graph.callManager.startListening()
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

        AppStateBus.setOverlayGranted(overlay)
        _permissionsStatus.value = SystemPermissionsStatus(
            accessibilityEnabled = accessibility,
            notificationAccessEnabled = notificationAccess,
            overlayGranted = overlay,
            batteryUnrestricted = batteryUnrestricted
        )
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

    fun sendTextCommand(text: String) {
        graph.voiceManager.sendTextCommand(text)
    }

    fun clearConversations() {
        AppStateBus.clearConversations()
    }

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
            if (enabled) {
                PriyaVoiceForegroundService.start(appContext)
            }
        }
    }

    fun setWakeWordPhrase(phrase: String) {
        viewModelScope.launch {
            graph.settingsRepository.setWakeWordPhrase(phrase)
            _statusBanner.value = "ওয়েক ওয়ার্ড আপডেট করা হয়েছে।"
        }
    }

    fun startBackgroundService() {
        PriyaVoiceForegroundService.start(appContext)
    }

    fun stopBackgroundService() {
        PriyaVoiceForegroundService.stop(appContext)
    }

    fun setFloatingOrbEnabled(enabled: Boolean) {
        viewModelScope.launch {
            if (enabled && !Settings.canDrawOverlays(appContext)) {
                _statusBanner.value = "ফ্লোটিং বাবল চালু করতে প্রথমে Overlay (Display Over Other Apps) পারমিশন দিন।"
                return@launch
            }
            graph.settingsRepository.setFloatingOrbEnabled(enabled)
            if (enabled) {
                graph.floatingOrbManager.showOrb()
                _statusBanner.value = "ফ্লোটিং প্রিয়া অর্ব চালু হয়েছে।"
            } else {
                graph.floatingOrbManager.hideOrb()
                _statusBanner.value = "ফ্লোটিং প্রিয়া অর্ব বন্ধ করা হয়েছে।"
            }
        }
    }

    fun setCallerIdAnnounceEnabled(enabled: Boolean) {
        viewModelScope.launch {
            graph.settingsRepository.setCallerIdAnnounceEnabled(enabled)
            if (enabled) {
                graph.callManager.startListening()
            }
            _statusBanner.value = if (enabled) {
                "ইনকামিং কলার নাম ঘোষণা চালু হয়েছে।"
            } else {
                "ইনকামিং কলার নাম ঘোষণা বন্ধ করা হয়েছে।"
            }
        }
    }

    fun onCallPermissionsGranted() {
        graph.callManager.startListening()
    }

    fun answerIncomingCall() {
        val res = graph.callManager.answerIncomingCall()
        _statusBanner.value = res.getOrElse { it.message ?: "কল রিসিভ করা যায়নি।" }
    }

    fun rejectIncomingCall() {
        val res = graph.callManager.rejectOrEndCall()
        _statusBanner.value = res.getOrElse { it.message ?: "কল কাটা যায়নি।" }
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
                val translated = graph.voiceManager.translateScreenTextToBengali(summary)
                AppStateBus.setLastVisionResult(translated)
            } finally {
                _isVisionBusy.value = false
            }
        }
    }

    fun analyzeBitmap(bitmap: Bitmap, question: String) {
        viewModelScope.launch(Dispatchers.IO) {
            _isVisionBusy.value = true
            try {
                val answer = graph.voiceManager.analyzeImageWithGemini(bitmap, question)
                AppStateBus.setLastVisionResult(answer)
            } finally {
                _isVisionBusy.value = false
            }
        }
    }

    fun analyzePickedImageUri(uri: Uri, question: String) {
        viewModelScope.launch(Dispatchers.IO) {
            _isVisionBusy.value = true
            try {
                val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val source = ImageDecoder.createSource(appContext.contentResolver, uri)
                    ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                        decoder.isMutableRequired = true
                    }
                } else {
                    appContext.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }
                }
                if (bitmap != null) {
                    val answer = graph.voiceManager.analyzeImageWithGemini(bitmap, question)
                    AppStateBus.setLastVisionResult(answer)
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

    fun clearVisionResult() {
        AppStateBus.setLastVisionResult(null)
    }

    fun runRoutineMacro(macroKey: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val res = graph.deviceController.runRoutineMacro(macroKey, graph.settingsRepository)
            _statusBanner.value = res.getOrElse { it.message ?: "রুটিন চালানো যায়নি।" }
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

    fun deleteMemory(id: String) {
        viewModelScope.launch {
            graph.settingsRepository.deleteMemory(id)
        }
    }

    fun addVoiceNote(title: String, content: String) {
        val cleanContent = content.trim()
        if (cleanContent.isEmpty()) return
        viewModelScope.launch {
            graph.settingsRepository.addVoiceNote(title.trim(), cleanContent)
            _statusBanner.value = "নোট সেভ করা হয়েছে।"
        }
    }

    fun deleteVoiceNote(id: String) {
        viewModelScope.launch {
            graph.settingsRepository.deleteVoiceNote(id)
        }
    }

    fun createReminder(title: String, minutesFromNow: Int) {
        val cleanTitle = title.trim().ifEmpty { "স্মার্ট রিমাইন্ডার" }
        val mins = minutesFromNow.coerceAtLeast(1)
        val triggerAt = System.currentTimeMillis() + mins * 60_000L
        viewModelScope.launch {
            val reminder = graph.settingsRepository.addReminder(cleanTitle, triggerAt)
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

    fun setAutoReplyWhatsApp(enabled: Boolean) {
        viewModelScope.launch {
            graph.settingsRepository.setAutoReplyWhatsApp(enabled)
        }
    }

    fun setAutoReplyMessenger(enabled: Boolean) {
        viewModelScope.launch {
            graph.settingsRepository.setAutoReplyMessenger(enabled)
        }
    }

    fun setAutoReplyInstruction(instruction: String) {
        viewModelScope.launch {
            graph.settingsRepository.setAutoReplyInstruction(instruction)
            _statusBanner.value = "অটো-রিপ্লাই স্টাইল সেভ করা হয়েছে।"
        }
    }

    fun sendAiDraftedReply(message: CapturedMessage) {
        viewModelScope.launch(Dispatchers.IO) {
            AppStateBus.updateMessageStatus(message.id, AutoReplyStatus.AI_DRAFTING)
            try {
                val style = settings.value.autoReplyInstruction
                val draft = graph.voiceManager.generateAutoReplyDraft(
                    appLabel = message.appLabel,
                    sender = message.sender,
                    incomingText = message.text,
                    styleInstruction = style
                )
                if (draft.isNotBlank()) {
                    val result = graph.deviceController.sendNotificationReplyById(
                        messageId = message.id,
                        replyBody = draft,
                        isAutoReply = false
                    )
                    _statusBanner.value = result.getOrElse { it.message }
                } else {
                    AppStateBus.updateMessageStatus(message.id, AutoReplyStatus.FAILED)
                }
            } catch (e: Exception) {
                AppStateBus.updateMessageStatus(message.id, AutoReplyStatus.FAILED)
                _statusBanner.value = e.localizedMessage ?: "রিপ্লাই পাঠানো যায়নি।"
            }
        }
    }

    fun sendManualReply(messageId: String, text: String) {
        if (text.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val result = graph.deviceController.sendNotificationReplyById(
                messageId = messageId,
                replyBody = text.trim(),
                isAutoReply = false
            )
            _statusBanner.value = result.getOrElse { it.message }
        }
    }

    fun setAppLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            graph.settingsRepository.setAppLockEnabled(enabled)
        }
    }

    fun updateAppLockPin(pin: String) {
        viewModelScope.launch {
            graph.settingsRepository.setAppLockPin(pin)
            _statusBanner.value = "নতুন অ্যাপ লক পিন সেট হয়েছে।"
        }
    }

    fun toggleLockedPackage(packageName: String) {
        viewModelScope.launch {
            graph.settingsRepository.toggleLockedPackage(packageName)
        }
    }

    fun dismissBanner() {
        _statusBanner.value = null
    }
}
