package com.example.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.AppStateBus
import com.example.data.LiveVoiceState
import com.example.di.PriyaAppGraph
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

private const val TAG = "PriyaVoiceFGService"
private const val CHANNEL_ID = "priya_voice_bg_channel"
private const val NOTIFICATION_ID = 7001

class PriyaVoiceForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var wakeLock: PowerManager.WakeLock? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var isDestroyed = false
    private var wakeWordEnabled = true
    private var customWakePhrase = "হ্যালো প্রিয়া"
    private var isPausedForLiveSession = false
    private var ownerVoiceLockReady = false

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startAsMicrophoneForegroundService()
        acquirePartialWakeLock()
        AppStateBus.setWakeWordServiceRunning(true)

        val graph = PriyaAppGraph.get(applicationContext)
        graph.callManager.startListening()
        graph.smartAutomationManager.startMonitoring()

        kotlinx.coroutines.GlobalScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            while (true) {
                kotlinx.coroutines.delay(6_000L)
                val serviceInstance = PriyaAccessibilityService.instance
                val isConnected = serviceInstance != null
                AppStateBus.setAccessibilityConnected(isConnected)

                if (!isConnected) {
                    try {
                        val expected = android.content.ComponentName(applicationContext, PriyaAccessibilityService::class.java).flattenToString()
                        val enabledServices = android.provider.Settings.Secure.getString(
                            contentResolver,
                            android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
                        ).orEmpty()
                        val isSystemEnabled = enabledServices.split(':').any { it.equals(expected, ignoreCase = true) }
                        if (isSystemEnabled) {
                            Log.w(TAG, "Accessibility service enabled in system settings but instance is null. Auto-recovery monitoring active...")
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Error in accessibility watchdog", e)
                    }
                }
            }
        }

        serviceScope.launch {
            graph.settingsRepository.settingsFlow.collectLatest { settings ->
                wakeWordEnabled = settings.wakeWordEnabled
                customWakePhrase = settings.wakeWordPhrase
                ownerVoiceLockReady = settings.ownerVoiceLockEnabled && settings.ownerVoiceprint != null
                if (!wakeWordEnabled) {
                    stopWakeWordRecognizer()
                    AppStateBus.setWakeWordListening(false)
                } else if (!isPausedForLiveSession) {
                    scheduleWakeWordStart(300L)
                }

                if (settings.floatingOrbEnabled) {
                    graph.floatingOrbManager.showOrb()
                } else {
                    graph.floatingOrbManager.hideOrb()
                }
            }
        }

        serviceScope.launch {
            AppStateBus.liveState.collectLatest { state ->
                val liveActive = state !is LiveVoiceState.Idle && state !is LiveVoiceState.Error
                if (liveActive) {
                    isPausedForLiveSession = true
                    stopWakeWordRecognizer()
                    AppStateBus.setWakeWordListening(false)
                } else {
                    isPausedForLiveSession = false
                    if (wakeWordEnabled) {
                        scheduleWakeWordStart(600L)
                    }
                }
                updateNotification(state)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_LIVE_VOICE -> launchLiveSessionFromService()
            ACTION_STOP_SERVICE -> {
                stopSelf()
                return START_NOT_STICKY
            }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startAsMicrophoneForegroundService() {
        val notification = buildForegroundNotification("ব্যাকগ্রাউন্ড ওয়েক ওয়ার্ড সক্রিয় আছে")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun acquirePartialWakeLock() {
        try {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "PriyaAI::BackgroundWakeWordLock"
            ).apply {
                setReferenceCounted(false)
                acquire(10 * 60 * 60 * 1000L) // Keep CPU wake capability cleanly bounded
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to acquire PARTIAL_WAKE_LOCK", e)
        }
    }

    private fun scheduleWakeWordStart(delayMs: Long) {
        mainHandler.removeCallbacks(startWakeWordRunnable)
        mainHandler.postDelayed(startWakeWordRunnable, delayMs)
    }

    private val startWakeWordRunnable = Runnable {
        if (!isDestroyed && wakeWordEnabled && !isPausedForLiveSession) {
            startWakeWordRecognizer()
        }
    }

    private fun startWakeWordRecognizer() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            AppStateBus.setWakeWordListening(false)
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            AppStateBus.setWakeWordListening(false)
            return
        }

        stopWakeWordRecognizer()
        try {
            val recognizer = SpeechRecognizer.createSpeechRecognizer(this)
            speechRecognizer = recognizer
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    AppStateBus.setWakeWordListening(true)
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}

                override fun onError(error: Int) {
                    AppStateBus.setWakeWordListening(false)
                    if (!isDestroyed && wakeWordEnabled && !isPausedForLiveSession) {
                        val backoff = if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) 1200L else 700L
                        scheduleWakeWordStart(backoff)
                    }
                }

                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                    if (matches.any { isSosSpeechMatch(it) }) {
                        PriyaAppGraph.get(applicationContext).sosGuardianManager
                            .triggerEmergencySos("ব্যাকগ্রাউন্ড সিক্রেট ভয়েস SOS")
                        scheduleWakeWordStart(1500L)
                        return
                    }
                    if (matches.any { matchesWakeWord(it) }) {
                        val matchedPhrase = matches.first()
                        onWakeWordDetected(matchedPhrase)
                    } else if (!isDestroyed && wakeWordEnabled && !isPausedForLiveSession) {
                        scheduleWakeWordStart(300L)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partials = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                    if (partials.any { isSosSpeechMatch(it) }) {
                        PriyaAppGraph.get(applicationContext).sosGuardianManager
                            .triggerEmergencySos("ব্যাকগ্রাউন্ড সিক্রেট ভয়েস SOS")
                        return
                    }
                    if (partials.any { matchesWakeWord(it) }) {
                        onWakeWordDetected(partials.first())
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }
            recognizer.startListening(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Wake word SpeechRecognizer failed", e)
            AppStateBus.setWakeWordListening(false)
            scheduleWakeWordStart(2000L)
        }
    }

    private fun stopWakeWordRecognizer() {
        mainHandler.removeCallbacks(startWakeWordRunnable)
        try {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }
        speechRecognizer = null
    }

    private fun matchesWakeWord(spoken: String): Boolean {
        val text = spoken.trim().lowercase()
        val normalizedCustom = customWakePhrase.trim().lowercase()
        val wakeVariants = listOf(
            normalizedCustom,
            "হ্যালো প্রিয়া",
            "হ্যালো প্রিয়া",
            "হেলো প্রিয়া",
            "হেলো প্রিয়া",
            "hello priya",
            "ওকে অ্যাসিস্ট্যান্ট",
            "ওকে এসিস্ট্যান্ট",
            "ok assistant",
            "হাই প্রিয়া",
            "হাই প্রিয়া",
            "hey priya"
        )
        return wakeVariants.any { it.isNotEmpty() && text.contains(it) }
    }

    private fun isSosSpeechMatch(spoken: String): Boolean {
        val text = spoken.trim().lowercase()
        return text.contains("বাঁচাও প্রিয়া") ||
            text.contains("বাঁচাও প্রিয়া") ||
            text.contains("help me priya") ||
            text.contains("emergency sos")
    }

    private fun onWakeWordDetected(heardPhrase: String) {
        if (isPausedForLiveSession) return
        Log.d(TAG, "Wake word detected: $heardPhrase")
        isPausedForLiveSession = true
        stopWakeWordRecognizer()
        AppStateBus.setWakeWordListening(false)
        AppStateBus.emitWakeWordDetected(heardPhrase)
        if (!ownerVoiceLockReady) {
            playChime()
        }
        launchLiveSessionFromService(silentVerify = ownerVoiceLockReady)
    }

    private fun launchLiveSessionFromService(silentVerify: Boolean = false) {
        val graph = PriyaAppGraph.get(applicationContext)
        graph.voiceManager.startLiveVoiceSession(
            initialPrompt = if (silentVerify) null else "ইউজার তোমাকে ওয়েক ওয়ার্ড দিয়ে ডেকেছে। মিষ্টি করে ছোট্ট একটি অভিবাদন জানিয়ে জিজ্ঞাসা করো কীভাবে সাহায্য করতে পারো।",
            silentWaitForOwner = silentVerify,
            onSessionEnded = {
                isPausedForLiveSession = false
                if (!isDestroyed && wakeWordEnabled) {
                    scheduleWakeWordStart(700L)
                }
            }
        )
    }

    private fun playChime() {
        try {
            val tone = ToneGenerator(AudioManager.STREAM_MUSIC, 75)
            tone.startTone(ToneGenerator.TONE_PROP_ACK, 180)
            mainHandler.postDelayed({ tone.release() }, 250L)
        } catch (_: Exception) {
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.fg_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.fg_channel_desc)
                setShowBadge(false)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    private fun updateNotification(state: LiveVoiceState) {
        val statusText = when (state) {
            LiveVoiceState.Idle -> if (wakeWordEnabled) "\"$customWakePhrase\" শোনার জন্য প্রস্তুত" else "ব্যাকগ্রাউন্ড সার্ভিস চালু"
            LiveVoiceState.Connecting -> "প্রিয়া লাইভ কানেক্ট হচ্ছে..."
            LiveVoiceState.Listening -> "প্রিয়া আপনার কথা শুনছে..."
            LiveVoiceState.Speaking -> "প্রিয়া কথা বলছে (যেকোনো সময় থামাতে পারবেন)"
            is LiveVoiceState.ProcessingTool -> "কাজ চলছে: ${state.toolLabelBn}"
            is LiveVoiceState.Error -> "ত্রুটি: ${state.message}"
        }
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIFICATION_ID, buildForegroundNotification(statusText))
    }

    private fun buildForegroundNotification(contentText: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val pendingOpen = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, PriyaVoiceForegroundService::class.java).apply {
            action = ACTION_STOP_SERVICE
        }
        val pendingStop = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("প্রিয়া এআই অ্যাসিস্ট্যান্ট")
            .setContentText(contentText)
            .setContentIntent(pendingOpen)
            .setOngoing(true)
            .setSilent(true)
            .addAction(0, "বন্ধ করুন", pendingStop)
            .build()
    }

    override fun onDestroy() {
        isDestroyed = true
        stopWakeWordRecognizer()
        AppStateBus.setWakeWordListening(false)
        AppStateBus.setWakeWordServiceRunning(false)
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (_: Exception) {
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START_LIVE_VOICE = "com.example.action.START_LIVE_VOICE"
        const val ACTION_STOP_SERVICE = "com.example.action.STOP_SERVICE"

        fun start(context: Context) {
            val intent = Intent(context, PriyaVoiceForegroundService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, PriyaVoiceForegroundService::class.java).apply {
                action = ACTION_STOP_SERVICE
            }
            context.startService(intent)
        }
    }
}
