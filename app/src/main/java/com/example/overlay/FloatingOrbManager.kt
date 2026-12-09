package com.example.overlay

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.example.ai.PriyaLiveVoiceManager
import com.example.data.AppStateBus
import com.example.data.AssistantSettingsRepository
import com.example.data.LiveVoiceState
import com.example.service.PriyaAccessibilityService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs

private const val TAG = "FloatingOrbManager"

class FloatingOrbManager(
    private val context: Context,
    private val settingsRepository: AssistantSettingsRepository,
    private val voiceManager: PriyaLiveVoiceManager
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var rootContainer: LinearLayout? = null
    private var orbButton: TextView? = null
    private var menuPanel: LinearLayout? = null
    private var previewTextView: TextView? = null
    private var liveActionTextView: TextView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var stateObserverJob: Job? = null
    private var isMenuExpanded = false

    private var tts: TextToSpeech? = null
    private var ttsReady = false

    fun showOrb() {
        if (!Settings.canDrawOverlays(context)) {
            Log.w(TAG, "Overlay permission missing; cannot show floating orb")
            AppStateBus.setFloatingOrbVisible(false)
            return
        }
        mainHandler.post {
            if (rootContainer != null) {
                AppStateBus.setFloatingOrbVisible(true)
                return@post
            }
            initTts()
            val container = buildFloatingContainer()
            val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            }

            val dm = context.resources.displayMetrics
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                layoutType,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = dm.widthPixels - dp(84)
                y = (dm.heightPixels * 0.34f).toInt()
            }

            try {
                windowManager.addView(container, params)
                rootContainer = container
                layoutParams = params
                AppStateBus.setFloatingOrbVisible(true)
                observeLiveVoiceState()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to add floating orb overlay", e)
                AppStateBus.setFloatingOrbVisible(false)
            }
        }
    }

    fun hideOrb() {
        mainHandler.post {
            stateObserverJob?.cancel()
            stateObserverJob = null
            rootContainer?.let { view ->
                try {
                    windowManager.removeView(view)
                } catch (_: Exception) {
                }
            }
            rootContainer = null
            orbButton = null
            menuPanel = null
            previewTextView = null
            liveActionTextView = null
            layoutParams = null
            isMenuExpanded = false
            AppStateBus.setFloatingOrbVisible(false)
        }
    }

    private fun observeLiveVoiceState() {
        stateObserverJob?.cancel()
        stateObserverJob = scope.launch {
            AppStateBus.liveState.collectLatest { state ->
                val ringHex = when (state) {
                    LiveVoiceState.Speaking -> "#F59E0B"
                    LiveVoiceState.Listening, LiveVoiceState.Connecting -> "#2DD4BF"
                    is LiveVoiceState.ProcessingTool -> "#38BDF8"
                    is LiveVoiceState.Error -> "#FB7185"
                    LiveVoiceState.Idle -> "#2DD4BF"
                }
                val isActive = state !is LiveVoiceState.Idle && state !is LiveVoiceState.Error
                orbButton?.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor(if (isActive) "#112236" else "#E60E1528"))
                    setStroke(dp(3), Color.parseColor(ringHex))
                }
                orbButton?.text = if (isActive) "●" else "প্রিয়া"
                liveActionTextView?.text = if (isActive) "ভয়েস থামান" else "কথা বলুন"
            }
        }
    }

    private fun buildFloatingContainer(): LinearLayout {
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.END
        }

        val orb = TextView(context).apply {
            text = "প্রিয়া"
            setTextColor(Color.parseColor("#E6FFFA"))
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#E60E1528"))
                setStroke(dp(3), Color.parseColor("#2DD4BF"))
            }
            elevation = dp(8).toFloat()
            layoutParams = LinearLayout.LayoutParams(dp(60), dp(60))
        }

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var moved = false

        orb.setOnTouchListener { _, event ->
            val params = layoutParams ?: return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (abs(dx) > 10 || abs(dy) > 10) {
                        moved = true
                    }
                    params.x = initialX + dx
                    params.y = initialY + dy
                    try {
                        windowManager.updateViewLayout(container, params)
                    } catch (_: Exception) {
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        toggleExpandedMenu()
                    }
                    true
                }
                else -> false
            }
        }

        val panel = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor("#F20F172A"))
                setStroke(dp(1), Color.parseColor("#334155"))
            }
            layoutParams = LinearLayout.LayoutParams(dp(230), LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(8)
            }
        }

        val preview = TextView(context).apply {
            text = "কুইক অ্যাকশন বেছে নিন"
            setTextColor(Color.parseColor("#CBD5E1"))
            textSize = 12f
            maxLines = 4
            setPadding(dp(4), dp(2), dp(4), dp(8))
        }
        panel.addView(preview)
        previewTextView = preview

        val liveBtn = createMenuPillButton("কথা বলুন", "#115E59") {
            val current = AppStateBus.liveState.value
            if (current is LiveVoiceState.Idle || current is LiveVoiceState.Error) {
                voiceManager.startLiveVoiceSession()
                preview.text = "লাইভ ভয়েস চালু হয়েছে..."
            } else {
                voiceManager.stopSession()
                preview.text = "লাইভ ভয়েস বন্ধ করা হয়েছে।"
            }
        }
        liveActionTextView = liveBtn
        panel.addView(liveBtn)

        panel.addView(
            createMenuPillButton("স্ক্রিন অনুবাদ (বাংলা)", "#1E293B") {
                translateCurrentScreenFromOrb(preview)
            }
        )

        panel.addView(
            createMenuPillButton("স্ক্রিন পড়ে শোনাও", "#1E293B") {
                readCurrentScreenFromOrb(preview)
            }
        )

        panel.addView(
            createMenuPillButton("বাবল লুকান", "#3F1D2B") {
                scope.launch {
                    settingsRepository.setFloatingOrbEnabled(false)
                }
                hideOrb()
            }
        )

        orbButton = orb
        menuPanel = panel
        container.addView(orb)
        container.addView(panel)
        return container
    }

    private fun createMenuPillButton(
        label: String,
        bgHex: String,
        onClick: () -> Unit
    ): TextView {
        return TextView(context).apply {
            text = label
            setTextColor(Color.WHITE)
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(11), dp(14), dp(11))
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor(bgHex))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(6)
            }
            minHeight = dp(44)
            setOnClickListener { onClick() }
        }
    }

    private fun toggleExpandedMenu() {
        isMenuExpanded = !isMenuExpanded
        menuPanel?.visibility = if (isMenuExpanded) View.VISIBLE else View.GONE
    }

    private fun translateCurrentScreenFromOrb(preview: TextView) {
        val acc = PriyaAccessibilityService.instance
        if (acc == null) {
            val msg = "স্ক্রিন অনুবাদের জন্য Accessibility চালু করুন।"
            preview.text = msg
            speakText(msg)
            return
        }
        val summary = acc.readScreenSummary(maxItems = 45)
        preview.text = "স্ক্রিন অনুবাদ হচ্ছে..."
        scope.launch {
            val translated = voiceManager.translateScreenTextToBengali(summary)
            AppStateBus.setLastVisionResult(translated)
            preview.text = translated
            speakText(translated.take(260))
        }
    }

    private fun readCurrentScreenFromOrb(preview: TextView) {
        val acc = PriyaAccessibilityService.instance
        if (acc == null) {
            val msg = "স্ক্রিন পড়ার জন্য Accessibility চালু করুন।"
            preview.text = msg
            speakText(msg)
            return
        }
        val summary = acc.readScreenSummary(maxItems = 35)
        AppStateBus.setLastVisionResult(summary)
        preview.text = summary
        speakText(summary.take(260))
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

    private fun speakText(text: String) {
        if (!ttsReady || text.isBlank()) return
        try {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "orb_${System.currentTimeMillis()}")
        } catch (_: Exception) {
        }
    }

    private fun dp(v: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            v.toFloat(),
            context.resources.displayMetrics
        ).toInt()
    }
}
