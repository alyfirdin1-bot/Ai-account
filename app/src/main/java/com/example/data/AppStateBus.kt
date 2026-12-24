package com.example.data

import android.app.Notification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

object AppStateBus {

    private val _liveState = MutableStateFlow<LiveVoiceState>(LiveVoiceState.Idle)
    val liveState: StateFlow<LiveVoiceState> = _liveState.asStateFlow()

    private val _priyaSpeechLevel = MutableStateFlow(0f)
    val priyaSpeechLevel: StateFlow<Float> = _priyaSpeechLevel.asStateFlow()

    private val _isTtsSpeaking = MutableStateFlow(false)
    val isTtsSpeaking: StateFlow<Boolean> = _isTtsSpeaking.asStateFlow()

    private val _activeSquadSpeaker = MutableStateFlow<AiSquadAgent?>(null)
    val activeSquadSpeaker: StateFlow<AiSquadAgent?> = _activeSquadSpeaker.asStateFlow()

    private val _wakeWordServiceRunning = MutableStateFlow(false)
    val wakeWordServiceRunning: StateFlow<Boolean> = _wakeWordServiceRunning.asStateFlow()

    private val _wakeWordListening = MutableStateFlow(false)
    val wakeWordListening: StateFlow<Boolean> = _wakeWordListening.asStateFlow()

    private val _conversations = MutableStateFlow<List<ConversationEntry>>(emptyList())
    val conversations: StateFlow<List<ConversationEntry>> = _conversations.asStateFlow()

    private val _capturedMessages = MutableStateFlow<List<CapturedMessage>>(emptyList())
    val capturedMessages: StateFlow<List<CapturedMessage>> = _capturedMessages.asStateFlow()

    private val _accessibilityConnected = MutableStateFlow(false)
    val accessibilityConnected: StateFlow<Boolean> = _accessibilityConnected.asStateFlow()

    private val _notificationAccessConnected = MutableStateFlow(false)
    val notificationAccessConnected: StateFlow<Boolean> = _notificationAccessConnected.asStateFlow()

    private val _overlayGranted = MutableStateFlow(false)
    val overlayGranted: StateFlow<Boolean> = _overlayGranted.asStateFlow()

    private val _flashlightOn = MutableStateFlow(false)
    val flashlightOn: StateFlow<Boolean> = _flashlightOn.asStateFlow()

    private val _lastHeardTranscript = MutableStateFlow("")
    val lastHeardTranscript: StateFlow<String> = _lastHeardTranscript.asStateFlow()

    private val _floatingOrbVisible = MutableStateFlow(false)
    val floatingOrbVisible: StateFlow<Boolean> = _floatingOrbVisible.asStateFlow()

    private val _floatingCharacterVisible = MutableStateFlow(false)
    val floatingCharacterVisible: StateFlow<Boolean> = _floatingCharacterVisible.asStateFlow()

    private val _lastVisionResult = MutableStateFlow<String?>(null)
    val lastVisionResult: StateFlow<String?> = _lastVisionResult.asStateFlow()

    private val _lastDocumentScan = MutableStateFlow<DocumentScanResult?>(null)
    val lastDocumentScan: StateFlow<DocumentScanResult?> = _lastDocumentScan.asStateFlow()

    private val _lastMeetingSummary = MutableStateFlow<MeetingSummaryResult?>(null)
    val lastMeetingSummary: StateFlow<MeetingSummaryResult?> = _lastMeetingSummary.asStateFlow()

    private val _interpreterTurns = MutableStateFlow<List<InterpreterTurn>>(emptyList())
    val interpreterTurns: StateFlow<List<InterpreterTurn>> = _interpreterTurns.asStateFlow()

    private val _antiTheftState = MutableStateFlow(AntiTheftState())
    val antiTheftState: StateFlow<AntiTheftState> = _antiTheftState.asStateFlow()

    private val _incomingCallerLabel = MutableStateFlow<String?>(null)
    val incomingCallerLabel: StateFlow<String?> = _incomingCallerLabel.asStateFlow()

    private val _sosActiveMessage = MutableStateFlow<String?>(null)
    val sosActiveMessage: StateFlow<String?> = _sosActiveMessage.asStateFlow()

    private val _voiceGateStatus = MutableStateFlow(VoiceGateStatus())
    val voiceGateStatus: StateFlow<VoiceGateStatus> = _voiceGateStatus.asStateFlow()

    private val _wakeWordEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val wakeWordEvents: SharedFlow<String> = _wakeWordEvents.asSharedFlow()

    private val _openLiveMonitorSignal = MutableStateFlow(0)
    val openLiveMonitorSignal: StateFlow<Int> = _openLiveMonitorSignal.asStateFlow()

    private val _pendingLiveMonitorScreenText = MutableStateFlow("")
    val pendingLiveMonitorScreenText: StateFlow<String> = _pendingLiveMonitorScreenText.asStateFlow()

    // Stores RemoteInput reply actions keyed by CapturedMessage.id
    private val replyActions = ConcurrentHashMap<String, Notification.Action>()

    // Temporarily unlocked packages during their active foreground session
    private val unlockedPackages = ConcurrentHashMap.newKeySet<String>()
    private val unlockedAtMillis = ConcurrentHashMap<String, Long>()

    // Fallback in-app foreground session tracker when PACKAGE_USAGE_STATS is not granted
    private val trackedSessionSeconds = ConcurrentHashMap<String, Long>()
    private var currentForegroundPkg: String? = null
    private var currentForegroundStartMs: Long = 0L

    fun updateLiveState(state: LiveVoiceState) {
        _liveState.value = state
        if (state !is LiveVoiceState.Speaking) {
            _priyaSpeechLevel.value = 0f
        }
    }

    fun setPriyaSpeechLevel(level: Float) {
        _priyaSpeechLevel.value = level.coerceIn(0f, 1f)
    }

    private val previewScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var previewSpeechJob: Job? = null
    @Volatile
    private var rawTtsSpeaking: Boolean = false
    @Volatile
    private var previewSpeaking: Boolean = false

    fun setTtsSpeaking(speaking: Boolean) {
        rawTtsSpeaking = speaking
        _isTtsSpeaking.value = rawTtsSpeaking || previewSpeaking
    }

    fun triggerPreviewSpeech(durationMs: Long = 3_800L) {
        previewSpeechJob?.cancel()
        previewSpeechJob = previewScope.launch {
            previewSpeaking = true
            _isTtsSpeaking.value = true
            try {
                delay(durationMs.coerceIn(800L, 8_000L))
            } finally {
                previewSpeaking = false
                _isTtsSpeaking.value = rawTtsSpeaking
            }
        }
    }

    fun setWakeWordServiceRunning(running: Boolean) {
        _wakeWordServiceRunning.value = running
    }

    fun setWakeWordListening(listening: Boolean) {
        _wakeWordListening.value = listening
    }

    fun setLastHeardTranscript(text: String) {
        _lastHeardTranscript.value = text
    }

    fun emitWakeWordDetected(phrase: String) {
        _wakeWordEvents.tryEmit(phrase)
    }

    fun setActiveSquadSpeaker(agent: AiSquadAgent?) {
        _activeSquadSpeaker.value = agent
    }

    fun appendConversation(
        role: MessageRole,
        text: String,
        speakerName: String? = null,
        speakerColorHex: Long? = null,
        mediaBitmap: android.graphics.Bitmap? = null,
        isVideoMedia: Boolean = false
    ) {
        if (text.isBlank() && mediaBitmap == null) return
        val active = _activeSquadSpeaker.value
        val resolvedName = speakerName ?: if (role == MessageRole.PRIYA) {
            active?.let { "${it.nameBn} (${it.roleTitleBn})" } ?: "প্রিয়া"
        } else null
        val resolvedColor = speakerColorHex ?: if (role == MessageRole.PRIYA) {
            active?.colorHex ?: 0xFF2DD4BFL
        } else null

        _conversations.update { current ->
            val updated = current + ConversationEntry(
                id = UUID.randomUUID().toString(),
                role = role,
                text = text.trim(),
                speakerName = resolvedName,
                speakerColorHex = resolvedColor,
                mediaBitmap = mediaBitmap,
                isVideoMedia = isVideoMedia
            )
            updated.takeLast(60)
        }
    }

    fun appendOrUpdateStreamingUser(delta: String) =
        appendOrUpdateStreamingTurn(MessageRole.USER, delta)

    fun appendOrUpdateStreamingPriya(delta: String) =
        appendOrUpdateStreamingTurn(MessageRole.PRIYA, delta)

    private fun appendOrUpdateStreamingTurn(role: MessageRole, delta: String) {
        if (delta.isEmpty()) return
        val now = System.currentTimeMillis()
        val active = _activeSquadSpeaker.value
        val resolvedName = if (role == MessageRole.PRIYA) {
            active?.let { "${it.nameBn} (${it.roleTitleBn})" } ?: "প্রিয়া"
        } else null
        val resolvedColor = if (role == MessageRole.PRIYA) {
            active?.colorHex ?: 0xFF2DD4BFL
        } else null

        _conversations.update { current ->
            val last = current.lastOrNull()
            if (last != null && last.role == role && (now - last.timestampMillis) < 8_000L) {
                val merged = when {
                    delta.startsWith(last.text) -> delta
                    delta.length > 4 && last.text.endsWith(delta) -> last.text
                    else -> last.text + delta
                }
                current.dropLast(1) + last.copy(
                    text = merged.trimStart(),
                    timestampMillis = now,
                    speakerName = resolvedName,
                    speakerColorHex = resolvedColor
                )
            } else {
                val trimmed = delta.trimStart()
                if (trimmed.isEmpty()) {
                    current
                } else {
                    (current + ConversationEntry(
                        id = UUID.randomUUID().toString(),
                        role = role,
                        text = trimmed,
                        speakerName = resolvedName,
                        speakerColorHex = resolvedColor
                    )).takeLast(60)
                }
            }
        }
    }

    fun upsertStreamingPriyaMessage(entryId: String, fullText: String) {
        if (fullText.isBlank()) return
        val active = _activeSquadSpeaker.value
        val resolvedName = active?.let { "${it.nameBn} (${it.roleTitleBn})" } ?: "প্রিয়া"
        val resolvedColor = active?.colorHex ?: 0xFF2DD4BFL

        _conversations.update { current ->
            val index = current.indexOfLast { it.id == entryId }
            if (index >= 0) {
                current.toMutableList().apply {
                    this[index] = this[index].copy(
                        text = fullText.trimStart(),
                        timestampMillis = System.currentTimeMillis(),
                        speakerName = resolvedName,
                        speakerColorHex = resolvedColor
                    )
                }
            } else {
                (current + ConversationEntry(
                    id = entryId,
                    role = MessageRole.PRIYA,
                    text = fullText.trimStart(),
                    speakerName = resolvedName,
                    speakerColorHex = resolvedColor
                )).takeLast(60)
            }
        }
    }

    fun clearConversations() {
        _conversations.value = emptyList()
    }

    fun recordCapturedMessage(message: CapturedMessage, action: Notification.Action?) {
        if (action != null) {
            replyActions[message.id] = action
        }
        _capturedMessages.update { current ->
            val filtered = current.filterNot {
                it.notificationKey == message.notificationKey &&
                    it.sender == message.sender &&
                    it.text == message.text
            }
            (listOf(message) + filtered).take(40)
        }
    }

    fun updateMessageStatus(
        messageId: String,
        status: AutoReplyStatus,
        replyText: String? = null
    ) {
        _capturedMessages.update { list ->
            list.map { msg ->
                if (msg.id == messageId) {
                    msg.copy(status = status, replyText = replyText ?: msg.replyText)
                } else {
                    msg
                }
            }
        }
    }

    fun getReplyAction(messageId: String): Notification.Action? = replyActions[messageId]

    fun setAccessibilityConnected(connected: Boolean) {
        _accessibilityConnected.value = connected
    }

    fun setNotificationAccessConnected(connected: Boolean) {
        _notificationAccessConnected.value = connected
    }

    fun setOverlayGranted(granted: Boolean) {
        _overlayGranted.value = granted
    }

    fun setFlashlightOn(on: Boolean) {
        _flashlightOn.value = on
    }

    fun markAppTemporarilyUnlocked(packageName: String, durationMs: Long = 7_200_000L) {
        unlockedPackages.add(packageName)
        unlockedAtMillis[packageName] = System.currentTimeMillis()
    }

    fun isTemporarilyUnlocked(packageName: String): Boolean {
        if (!unlockedPackages.contains(packageName)) return false
        val unlockedAt = unlockedAtMillis[packageName] ?: 0L
        if (System.currentTimeMillis() - unlockedAt > 7_200_000L) {
            revokeTemporaryUnlock(packageName)
            return false
        }
        return true
    }

    fun revokeTemporaryUnlock(packageName: String) {
        unlockedPackages.remove(packageName)
        unlockedAtMillis.remove(packageName)
    }

    fun clearTemporaryUnlocks() {
        unlockedPackages.clear()
        unlockedAtMillis.clear()
    }

    fun clearAllTemporaryUnlocks() {
        clearTemporaryUnlocks()
    }

    fun onForegroundAppChanged(pkg: String, revokePreviousIfExited: Boolean = true) {
        val now = System.currentTimeMillis()
        val prev = currentForegroundPkg
        if (prev != null && currentForegroundStartMs > 0L) {
            val deltaSec = ((now - currentForegroundStartMs) / 1000L).coerceIn(0L, 3600L)
            trackedSessionSeconds[prev] = (trackedSessionSeconds[prev] ?: 0L) + deltaSec
        }
        // If switching from an app to a different package, revoke the previous app's temporary unlock
        if (revokePreviousIfExited && prev != null && prev != pkg) {
            revokeTemporaryUnlock(prev)
        }
        currentForegroundPkg = pkg
        currentForegroundStartMs = now
    }

    fun getFallbackMinutesUsed(pkg: String): Int {
        var secs = trackedSessionSeconds[pkg] ?: 0L
        if (currentForegroundPkg == pkg && currentForegroundStartMs > 0L) {
            secs += ((System.currentTimeMillis() - currentForegroundStartMs) / 1000L).coerceAtLeast(0L)
        }
        return (secs / 60L).toInt()
    }

    fun setFloatingOrbVisible(visible: Boolean) {
        _floatingOrbVisible.value = visible
    }

    fun setFloatingCharacterVisible(visible: Boolean) {
        _floatingCharacterVisible.value = visible
    }

    fun setLastVisionResult(result: String?) {
        _lastVisionResult.value = result
    }

    fun setLastDocumentScan(result: DocumentScanResult?) {
        _lastDocumentScan.value = result
    }

    fun setLastMeetingSummary(result: MeetingSummaryResult?) {
        _lastMeetingSummary.value = result
    }

    fun appendInterpreterTurn(turn: InterpreterTurn) {
        _interpreterTurns.update { (listOf(turn) + it).take(30) }
    }

    fun clearInterpreterTurns() {
        _interpreterTurns.value = emptyList()
    }

    fun updateAntiTheftState(transform: (AntiTheftState) -> AntiTheftState) {
        _antiTheftState.update(transform)
    }

    fun setIncomingCallerLabel(caller: String?) {
        _incomingCallerLabel.value = caller
    }

    fun setSosActiveMessage(msg: String?) {
        _sosActiveMessage.value = msg
    }

    fun updateVoiceGateStatus(status: VoiceGateStatus) {
        _voiceGateStatus.value = status
    }

    fun triggerLiveMonitorFromOverlay(screenSummary: String) {
        _pendingLiveMonitorScreenText.value = screenSummary
        _openLiveMonitorSignal.update { it + 1 }
    }

    fun clearPendingLiveMonitorScreenText() {
        _pendingLiveMonitorScreenText.value = ""
    }
}
