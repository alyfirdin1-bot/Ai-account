package com.example.device

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.speech.tts.TextToSpeech
import android.telecom.TelecomManager
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.data.AppStateBus
import com.example.data.AssistantSettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Locale

private const val TAG = "PriyaCallManager"

class PriyaCallManager(
    private val context: Context,
    private val settingsRepository: AssistantSettingsRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val telephonyManager = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
    private val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as TelecomManager

    private var isListening = false
    private var lastAnnouncedTime = 0L
    private var lastCallState = TelephonyManager.CALL_STATE_IDLE
    private var tts: TextToSpeech? = null
    private var ttsReady = false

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
        initTts()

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
                val label = resolveCallerLabel(incomingNumber)
                    ?: AppStateBus.incomingCallerLabel.value
                    ?: "অজানা নম্বর"
                AppStateBus.setIncomingCallerLabel(label)
                announceCallerIfEnabled(label)
            }
            TelephonyManager.CALL_STATE_IDLE -> {
                AppStateBus.setIncomingCallerLabel(null)
            }
        }
    }

    fun onDialerNotificationCallerDetected(callerLabel: String) {
        val clean = callerLabel.trim()
        if (clean.isEmpty()) return
        AppStateBus.setIncomingCallerLabel(clean)
        announceCallerIfEnabled(clean)
    }

    private fun announceCallerIfEnabled(callerLabel: String) {
        val now = System.currentTimeMillis()
        if (now - lastAnnouncedTime < 7_000L) return
        lastAnnouncedTime = now

        scope.launch {
            val enabled = settingsRepository.getCurrentSettings().callerIdAnnounceEnabled
            if (!enabled) return@launch
            speakCallerAnnouncement("কল এসেছে: $callerLabel।")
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

    private fun resolveCallerLabel(rawNumber: String?): String? {
        val number = rawNumber?.trim().orEmpty()
        if (number.isEmpty()) return null
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return number
        }
        return try {
            val uri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(number)
            )
            context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    cursor.getString(0)?.takeIf { it.isNotBlank() } ?: number
                } else {
                    number
                }
            } ?: number
        } catch (_: Exception) {
            number
        }
    }

    private fun initTts() {
        if (tts != null) return
        tts = TextToSpeech(context.applicationContext) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) {
                val bn = Locale("bn", "BD")
                val res = tts?.setLanguage(bn)
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts?.language = Locale.getDefault()
                }
            }
        }
    }

    private fun speakCallerAnnouncement(text: String) {
        initTts()
        if (!ttsReady) return
        try {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "caller_${System.currentTimeMillis()}")
        } catch (_: Exception) {
        }
    }
}
