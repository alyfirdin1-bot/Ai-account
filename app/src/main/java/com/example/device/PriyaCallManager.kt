package com.example.device

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.telecom.TelecomManager
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.data.AppStateBus
import com.example.data.AssistantSettingsRepository
import com.example.data.MessageRole
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val TAG = "PriyaCallManager"

data class CallerDetails(
    val savedContactName: String?,
    val phoneNumber: String?,
    val isSavedInContacts: Boolean
) {
    fun uiLabel(): String = when {
        !savedContactName.isNullOrBlank() && !phoneNumber.isNullOrBlank() ->
            "$savedContactName ($phoneNumber)"
        !savedContactName.isNullOrBlank() -> savedContactName
        !phoneNumber.isNullOrBlank() -> "সেভ নেই ($phoneNumber)"
        else -> "অজানা নম্বর"
    }
}

class PriyaCallManager(
    private val context: Context,
    private val settingsRepository: AssistantSettingsRepository,
    private val speechAnnouncer: PriyaSpeechAnnouncer = PriyaSpeechAnnouncer(context)
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val telephonyManager = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
    private val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as TelecomManager
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private var isListening = false
    private var lastCallState = TelephonyManager.CALL_STATE_IDLE
    private var lastAnnouncedTime = 0L
    private var lastAnnouncedSpecific = false

    private var pendingFallbackJob: Job? = null
    private var autoAnswerJob: Job? = null

    private var telephonyCallback: Any? = null
    @Suppress("DEPRECATION")
    private var legacyListener: PhoneStateListener? = null

    fun startListening() {
        if (isListening) return
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        speechAnnouncer.warmup()

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val callback = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
                    override fun onCallStateChanged(state: Int) {
                        handleCallStateChange(state, null)
                    }
                }
                telephonyManager.registerTelephonyCallback(context.mainExecutor, callback)
                telephonyCallback = callback
                isListening = true
            } else {
                @Suppress("DEPRECATION")
                val listener = object : PhoneStateListener() {
                    @Deprecated("Deprecated in Java")
                    override fun onCallStateChanged(state: Int, phoneNumber: String?) {
                        handleCallStateChange(state, phoneNumber)
                    }
                }
                @Suppress("DEPRECATION")
                telephonyManager.listen(listener, PhoneStateListener.LISTEN_CALL_STATE)
                legacyListener = listener
                isListening = true
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to register call state listener", e)
        }
    }

    fun stopListening() {
        if (!isListening) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (telephonyCallback as? TelephonyCallback)?.let {
                    telephonyManager.unregisterTelephonyCallback(it)
                }
            } else {
                @Suppress("DEPRECATION")
                legacyListener?.let {
                    telephonyManager.listen(it, PhoneStateListener.LISTEN_NONE)
                }
            }
        } catch (_: Exception) {
        }
        isListening = false
    }

    private fun handleCallStateChange(state: Int, incomingNumber: String?) {
        if (state == lastCallState) return
        lastCallState = state

        when (state) {
            TelephonyManager.CALL_STATE_RINGING -> {
                lastAnnouncedSpecific = false
                if (!incomingNumber.isNullOrBlank()) {
                    onIncomingCallSignal(rawNumber = incomingNumber, rawLabel = null)
                } else {
                    // Wait briefly (400ms) for CallScreeningService or Dialer notification to deliver exact number/name
                    pendingFallbackJob?.cancel()
                    pendingFallbackJob = scope.launch {
                        delay(420L)
                        if (lastCallState == TelephonyManager.CALL_STATE_RINGING && !lastAnnouncedSpecific) {
                            processIncomingCaller(CallerDetails(null, null, false), isSpecific = false)
                        }
                    }
                }
            }

            TelephonyManager.CALL_STATE_OFFHOOK -> {
                pendingFallbackJob?.cancel()
                autoAnswerJob?.cancel()
            }

            TelephonyManager.CALL_STATE_IDLE -> {
                pendingFallbackJob?.cancel()
                autoAnswerJob?.cancel()
                lastAnnouncedSpecific = false
                AppStateBus.setIncomingCallerLabel(null)
            }
        }
    }

    fun onDialerNotificationCallerDetected(
        rawTitle: String,
        rawText: String = "",
        rawSubText: String = ""
    ) {
        val numberFromText = extractPhoneCandidate(rawTitle)
            ?: extractPhoneCandidate(rawText)
            ?: extractPhoneCandidate(rawSubText)
        val cleanTitle = rawTitle.trim().takeIf { it.isNotEmpty() && !isGenericCallTitle(it) }
        if (numberFromText == null && cleanTitle == null) return
        onIncomingCallSignal(rawNumber = numberFromText, rawLabel = cleanTitle)
    }

    fun onIncomingCallSignal(rawNumber: String?, rawLabel: String?) {
        pendingFallbackJob?.cancel()
        scope.launch {
            val details = resolveCallerDetails(rawNumber, rawLabel)
            val isSpecific = !details.savedContactName.isNullOrBlank() || !details.phoneNumber.isNullOrBlank()
            processIncomingCaller(details, isSpecific = isSpecific)
        }
    }

    private suspend fun processIncomingCaller(details: CallerDetails, isSpecific: Boolean) {
        val now = System.currentTimeMillis()
        // If we already spoke a generic notice ("অজানা নম্বর") but now resolved the real name, speak the update!
        val recentlySpoken = (now - lastAnnouncedTime) < 8_000L
        if (recentlySpoken && (lastAnnouncedSpecific || !isSpecific)) {
            AppStateBus.setIncomingCallerLabel(details.uiLabel())
            return
        }

        lastAnnouncedTime = now
        if (isSpecific) lastAnnouncedSpecific = true

        val uiText = details.uiLabel()
        AppStateBus.setIncomingCallerLabel(uiText)

        val settings = settingsRepository.getCurrentSettings()
        if (settings.callerIdAnnounceEnabled) {
            val speechMsg = buildCallerSpeechText(details, autoAnswer = settings.autoAnswerCallsEnabled)
            speechAnnouncer.speak(speechMsg, flushCurrent = true)
            AppStateBus.appendConversation(MessageRole.PRIYA, "📞 $speechMsg")
        }

        if (settings.autoAnswerCallsEnabled) {
            scheduleAutoAnswer(
                delaySeconds = settings.autoAnswerDelaySeconds,
                turnOnSpeaker = settings.autoAnswerSpeakerOn,
                callerLabel = uiText
            )
        }
    }

    private fun scheduleAutoAnswer(
        delaySeconds: Int,
        turnOnSpeaker: Boolean,
        callerLabel: String
    ) {
        if (autoAnswerJob?.isActive == true) return
        autoAnswerJob = scope.launch {
            val waitMs = (delaySeconds * 1000L).coerceIn(1_500L, 8_000L)
            delay(waitMs)
            // Ensure call wasn't already answered or cancelled while waiting
            if (lastCallState == TelephonyManager.CALL_STATE_OFFHOOK) return@launch
            if (lastCallState == TelephonyManager.CALL_STATE_IDLE) return@launch

            val res = answerIncomingCall()
            if (res.isSuccess) {
                AppStateBus.appendConversation(MessageRole.PRIYA, "✅ অটো-রিসিভ করা হয়েছে: $callerLabel")
                if (turnOnSpeaker) {
                    delay(650L)
                    enableSpeakerphoneSafely()
                }
            } else {
                val err = res.exceptionOrNull()?.message
                if (!err.isNullOrBlank()) {
                    Log.w(TAG, "Auto-answer failed: $err")
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun answerIncomingCall(): Result<String> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return Result.failure(IllegalStateException("এই অ্যান্ড্রয়েড ভার্সনে ভয়েস দিয়ে কল রিসিভ করা সমর্থিত নয়।"))
        }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ANSWER_PHONE_CALLS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return Result.failure(IllegalStateException("কল কন্ট্রোল (ANSWER_PHONE_CALLS) পারমিশন দেওয়া নেই।"))
        }
        return try {
            @Suppress("DEPRECATION")
            telecomManager.acceptRingingCall()
            Result.success("ইনকামিং কল রিসিভ করা হয়েছে।")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    @SuppressLint("MissingPermission")
    fun rejectOrEndCall(): Result<String> {
        autoAnswerJob?.cancel()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            return Result.failure(IllegalStateException("এই অ্যান্ড্রয়েড ভার্সনে কল কাটা সমর্থিত নয়।"))
        }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ANSWER_PHONE_CALLS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return Result.failure(IllegalStateException("কল কন্ট্রোল (ANSWER_PHONE_CALLS) পারমিশন দেওয়া নেই।"))
        }
        return try {
            @Suppress("DEPRECATION")
            val ended = telecomManager.endCall()
            if (ended) {
                AppStateBus.setIncomingCallerLabel(null)
                Result.success("কল কেটে দেওয়া হয়েছে।")
            } else {
                Result.failure(IllegalStateException("বর্তমানে কোনো কল চালু নেই বা কল কাটা যায়নি।"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun enableSpeakerphoneSafely() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val speaker = audioManager.availableCommunicationDevices
                    .firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                if (speaker != null) {
                    audioManager.setCommunicationDevice(speaker)
                }
            } else {
                @Suppress("DEPRECATION")
                audioManager.isSpeakerphoneOn = true
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to turn on speakerphone", e)
        }
    }

    private fun resolveCallerDetails(rawNumber: String?, rawLabel: String?): CallerDetails {
        val cleanLabel = rawLabel?.trim()?.takeIf { it.isNotEmpty() }
        val candidateNumber = rawNumber?.trim()?.takeIf { it.isNotEmpty() }
            ?: cleanLabel?.let { extractPhoneCandidate(it) }

        val hasContactsPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED

        if (candidateNumber != null) {
            if (!hasContactsPerm) {
                val labelIfDifferent = cleanLabel?.takeIf { extractPhoneCandidate(it) == null }
                return CallerDetails(
                    savedContactName = labelIfDifferent,
                    phoneNumber = candidateNumber,
                    isSavedInContacts = labelIfDifferent != null
                )
            }
            val contactMatch = lookupByNumber(candidateNumber)
            if (contactMatch != null) {
                return CallerDetails(
                    savedContactName = contactMatch.first,
                    phoneNumber = contactMatch.second ?: candidateNumber,
                    isSavedInContacts = true
                )
            }
            val labelIfDifferent = cleanLabel?.takeIf { extractPhoneCandidate(it) == null }
            return CallerDetails(
                savedContactName = labelIfDifferent,
                phoneNumber = candidateNumber,
                isSavedInContacts = labelIfDifferent != null
            )
        }

        // Only a display name was available (e.g., from Dialer notification) -> verify against Contacts
        if (cleanLabel != null && hasContactsPerm) {
            val nameMatch = lookupByName(cleanLabel)
            if (nameMatch != null) {
                return CallerDetails(
                    savedContactName = nameMatch.first,
                    phoneNumber = nameMatch.second,
                    isSavedInContacts = true
                )
            }
            return CallerDetails(savedContactName = cleanLabel, phoneNumber = null, isSavedInContacts = false)
        }

        return CallerDetails(savedContactName = cleanLabel, phoneNumber = null, isSavedInContacts = false)
    }

    private fun lookupByNumber(number: String): Pair<String, String?>? {
        return try {
            val uri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(number)
            )
            context.contentResolver.query(
                uri,
                arrayOf(
                    ContactsContract.PhoneLookup.DISPLAY_NAME,
                    ContactsContract.PhoneLookup.NUMBER
                ),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val name = cursor.getString(0)?.takeIf { it.isNotBlank() }
                    val normalized = cursor.getString(1)?.takeIf { it.isNotBlank() }
                    if (name != null) name to normalized else null
                } else null
            }
        } catch (e: Exception) {
            Log.w(TAG, "PhoneLookup failed", e)
            null
        }
    }

    private fun lookupByName(nameQuery: String): Pair<String, String?>? {
        return try {
            val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )
            context.contentResolver.query(
                uri,
                projection,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?",
                arrayOf("%$nameQuery%"),
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val savedName = cursor.getString(0)?.takeIf { it.isNotBlank() } ?: nameQuery
                    val phone = cursor.getString(1)?.takeIf { it.isNotBlank() }
                    savedName to phone
                } else null
            }
        } catch (e: Exception) {
            Log.w(TAG, "Contact name lookup failed", e)
            null
        }
    }

    private fun buildCallerSpeechText(details: CallerDetails, autoAnswer: Boolean): String {
        val spokenNumber = details.phoneNumber?.let { formatNumberForSpeech(it) }
        val base = when {
            details.isSavedInContacts && !details.savedContactName.isNullOrBlank() -> {
                if (spokenNumber != null) {
                    "সিম কল এসেছে। আপনার ফোনে ${details.savedContactName} নামে সেভ করা আছে, নম্বর $spokenNumber।"
                } else {
                    "সিম কল এসেছে। আপনার ফোনে ${details.savedContactName} নামে সেভ করা আছে।"
                }
            }
            !details.savedContactName.isNullOrBlank() -> {
                "সিম কল এসেছে, কলার: ${details.savedContactName}।"
            }
            spokenNumber != null -> {
                "অপরিচিত নম্বর থেকে কল এসেছে, ফোনে সেভ করা নেই। নম্বর হলো $spokenNumber।"
            }
            else -> {
                "ইনকামিং সিম কল এসেছে।"
            }
        }
        return if (autoAnswer) "$base কলটি রিসিভ করছি।" else base
    }

    private fun extractPhoneCandidate(raw: String): String? {
        val cleaned = raw.replace(Regex("[\\s\\-()]"), "")
        val match = Regex("\\+?\\d{6,15}").find(cleaned)
        return match?.value
    }

    private fun formatNumberForSpeech(number: String): String {
        val digits = number.filter { it.isDigit() || it == '+' }
        return digits.toCharArray().joinToString(" ")
    }

    private fun isGenericCallTitle(title: String): Boolean {
        val lower = title.trim().lowercase()
        return lower == "incoming call" ||
            lower == "phone" ||
            lower == "কল আসছে" ||
            lower == "ইনকামিং কল"
    }
}
