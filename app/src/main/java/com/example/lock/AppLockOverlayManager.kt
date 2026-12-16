package com.example.lock

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.example.data.AppStateBus
import com.example.data.AssistantSettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private const val TAG = "AppLockOverlay"

class AppLockOverlayManager(
    private val context: Context,
    private val settingsRepository: AssistantSettingsRepository
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var overlayView: View? = null
    private var currentLockedPackage: String? = null
    private var enteredPin = StringBuilder()
    private var speechRecognizer: SpeechRecognizer? = null

    fun showLockOverlay(
        packageName: String,
        appLabel: String,
        reasonSubtitle: String? = null,
        onWrongPinAttempt: ((String, String) -> Unit)? = null,
        onCancelHome: () -> Unit
    ) {
        if (!Settings.canDrawOverlays(context)) {
            Log.w(TAG, "Overlay permission not granted; requesting overlay permission for $packageName")
            try {
                val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:${context.packageName}")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start overlay permission settings", e)
            }
            return
        }

        mainHandler.post {
            if (overlayView != null && currentLockedPackage == packageName) {
                return@post
            }
            dismissInternal()
            currentLockedPackage = packageName
            enteredPin.clear()

            val view = buildLockView(appLabel, packageName, reasonSubtitle, onWrongPinAttempt, onCancelHome)
            val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            }

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                layoutType,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_FULLSCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.CENTER
            }

            try {
                windowManager.addView(view, params)
                overlayView = view
            } catch (e: Exception) {
                Log.e(TAG, "Failed to attach lock overlay", e)
            }
        }
    }

    fun dismiss() {
        mainHandler.post { dismissInternal() }
    }

    private fun dismissInternal() {
        stopVoicePinRecognizer()
        overlayView?.let {
            try {
                windowManager.removeView(it)
            } catch (e: Exception) {
                Log.w(TAG, "Error removing overlay view", e)
            }
        }
        overlayView = null
        currentLockedPackage = null
        enteredPin.clear()
    }

    private fun buildLockView(
        appLabel: String,
        packageName: String,
        reasonSubtitle: String?,
        onWrongPinAttempt: ((String, String) -> Unit)?,
        onCancelHome: () -> Unit
    ): View {
        val dp = { v: Int ->
            TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                v.toFloat(),
                context.resources.displayMetrics
            ).toInt()
        }

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#F50A0E1B"))
            setPadding(dp(28), dp(48), dp(28), dp(36))
            isFocusableInTouchMode = true
            isFocusable = true
            setOnKeyListener { _, keyCode, keyEvent ->
                if (keyCode == android.view.KeyEvent.KEYCODE_BACK && keyEvent.action == android.view.KeyEvent.ACTION_UP) {
                    dismissInternal()
                    onCancelHome()
                    true
                } else {
                    false
                }
            }
        }

        val badge = TextView(context).apply {
            text = if (reasonSubtitle != null) "PRIYA FOCUS & TIME GUARD" else "PRIYA SMART LOCK"
            setTextColor(Color.parseColor(if (reasonSubtitle != null) "#F59E0B" else "#2DD4BF"))
            textSize = 12f
            letterSpacing = 0.14f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }
        root.addView(badge)

        val title = TextView(context).apply {
            text = "$appLabel লক করা আছে"
            setTextColor(Color.WHITE)
            textSize = 24f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, dp(6))
        }
        root.addView(title)

        val statusText = TextView(context).apply {
            text = reasonSubtitle ?: "পিন দিন অথবা ভয়েস পিন বলুন"
            setTextColor(Color.parseColor(if (reasonSubtitle != null) "#FCD34D" else "#94A3B8"))
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(22))
        }
        root.addView(statusText)

        val pinDisplay = TextView(context).apply {
            text = "○  ○  ○  ○"
            setTextColor(Color.parseColor("#38BDF8"))
            textSize = 26f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(24))
        }
        root.addView(pinDisplay)

        fun refreshPinDots() {
            val len = enteredPin.length.coerceAtLeast(4)
            val dots = (0 until len).joinToString("  ") { idx ->
                if (idx < enteredPin.length) "●" else "○"
            }
            pinDisplay.text = dots
        }

        fun verifyPin(candidate: String) {
            scope.launch {
                val expectedPin = settingsRepository.getCurrentSettings().appLockPin
                mainHandler.post {
                    if (candidate == expectedPin) {
                        AppStateBus.markAppTemporarilyUnlocked(packageName)
                        dismissInternal()
                    } else {
                        enteredPin.clear()
                        refreshPinDots()
                        statusText.text = "ভুল পিন! অনুপ্রবেশকারীর ছবি সংরক্ষিত হচ্ছে..."
                        statusText.setTextColor(Color.parseColor("#FB7185"))
                        onWrongPinAttempt?.invoke(packageName, appLabel)
                    }
                }
            }
        }

        fun onDigitPressed(digit: String) {
            if (enteredPin.length < 6) {
                enteredPin.append(digit)
                refreshPinDots()
                scope.launch {
                    val targetLen = settingsRepository.getCurrentSettings().appLockPin.length
                    if (enteredPin.length >= targetLen) {
                        verifyPin(enteredPin.toString())
                    }
                }
            }
        }

        val keyBg = { fillHex: String ->
            GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor(fillHex))
                setStroke(dp(1), Color.parseColor("#334155"))
            }
        }

        val rows = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("⌫", "0", "✓")
        )

        for (rowKeys in rows) {
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                setPadding(0, dp(6), 0, dp(6))
            }
            for (key in rowKeys) {
                val btn = Button(context).apply {
                    text = key
                    setTextColor(Color.WHITE)
                    textSize = 20f
                    typeface = Typeface.DEFAULT_BOLD
                    background = keyBg(if (key == "✓") "#0D9488" else "#161D31")
                    layoutParams = LinearLayout.LayoutParams(dp(72), dp(72)).apply {
                        setMargins(dp(12), dp(4), dp(12), dp(4))
                    }
                    setOnClickListener {
                        when (key) {
                            "⌫" -> {
                                if (enteredPin.isNotEmpty()) {
                                    enteredPin.deleteCharAt(enteredPin.length - 1)
                                    refreshPinDots()
                                }
                            }
                            "✓" -> verifyPin(enteredPin.toString())
                            else -> onDigitPressed(key)
                        }
                    }
                }
                row.addView(btn)
            }
            root.addView(row)
        }

        val voiceBtn = Button(context).apply {
            text = "ভয়েস পিন বলুন"
            setTextColor(Color.parseColor("#0A0E1B"))
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                cornerRadius = dp(24).toFloat()
                setColor(Color.parseColor("#2DD4BF"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(52)
            ).apply {
                topMargin = dp(22)
            }
            setOnClickListener {
                startVoicePinListening(statusText) { spokenPin ->
                    enteredPin.clear()
                    enteredPin.append(spokenPin)
                    refreshPinDots()
                    verifyPin(spokenPin)
                }
            }
        }
        root.addView(voiceBtn)

        val cancelBtn = Button(context).apply {
            text = "হোম স্ক্রিনে ফিরুন"
            setTextColor(Color.parseColor("#CBD5E1"))
            textSize = 14f
            setBackgroundColor(Color.TRANSPARENT)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                dp(48)
            ).apply {
                topMargin = dp(10)
            }
            setOnClickListener {
                dismissInternal()
                onCancelHome()
            }
        }
        root.addView(cancelBtn)

        return root
    }

    private fun startVoicePinListening(
        statusView: TextView,
        onDigitsCaptured: (String) -> Unit
    ) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            statusView.text = "মাইক্রোফোন পারমিশন নেই"
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            statusView.text = "ভয়েস রিকগনিশন উপলব্ধ নয়"
            return
        }

        stopVoicePinRecognizer()
        statusView.text = "আপনার পিন নম্বর বলুন..."
        statusView.setTextColor(Color.parseColor("#2DD4BF"))

        val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
        speechRecognizer = recognizer
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error: Int) {
                statusView.text = "ভয়েস পিন বোঝা যায়নি, কীপ্যাড ব্যবহার করুন"
                statusView.setTextColor(Color.parseColor("#FB7185"))
            }

            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                val digits = matches.firstNotNullOfOrNull { extractDigitsFromSpeech(it) }
                if (!digits.isNullOrEmpty()) {
                    onDigitsCaptured(digits)
                } else {
                    statusView.text = "সংখ্যা বোঝা যায়নি, আবার চেষ্টা করুন"
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        recognizer.startListening(intent)
    }

    private fun stopVoicePinRecognizer() {
        try {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }
        speechRecognizer = null
    }

    private fun extractDigitsFromSpeech(spoken: String): String? {
        val bnToAscii = mapOf(
            '০' to '0', '১' to '1', '২' to '2', '৩' to '3', '৪' to '4',
            '৫' to '5', '৬' to '6', '৭' to '7', '৮' to '8', '৯' to '9'
        )
        val wordMap = mapOf(
            "শূন্য" to "0", "zero" to "0",
            "এক" to "1", "one" to "1",
            "দুই" to "2", "two" to "2",
            "তিন" to "3", "three" to "3",
            "চার" to "4", "four" to "4",
            "পাঁচ" to "5", "পাচ" to "5", "five" to "5",
            "ছয়" to "6", "ছয়" to "6", "six" to "6",
            "সাত" to "7", "seven" to "7",
            "আট" to "8", "eight" to "8",
            "নয়" to "9", "নয়" to "9", "nine" to "9"
        )

        var normalized = spoken.lowercase().map { bnToAscii[it] ?: it }.joinToString("")
        wordMap.forEach { (word, digit) ->
            normalized = normalized.replace(word, digit)
        }
        val onlyDigits = normalized.filter { it.isDigit() }
        return onlyDigits.ifEmpty { null }
    }
}
