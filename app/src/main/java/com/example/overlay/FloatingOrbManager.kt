package com.example.overlay

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.example.R
import com.example.ai.PriyaLiveVoiceManager
import com.example.data.AppStateBus
import com.example.data.AssistantSettings
import com.example.data.AssistantSettingsRepository
import com.example.data.LiveVoiceState
import com.example.data.PriyaAvatarOutfit
import com.example.data.PriyaBehaviorMode
import com.example.service.PriyaAccessibilityService
import com.example.ui.components.PriyaCharacterLiveRenderer
import com.example.widget.PriyaCharacterWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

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

    // Floating Animated Full-Body Character Overlay
    private var characterRootContainer: LinearLayout? = null
    private var characterFrameCard: FrameLayout? = null
    private var characterLiveView: PriyaFloatingCharacterView? = null
    private var characterStatusBadge: TextView? = null
    private var characterMenuPanel: LinearLayout? = null
    private var characterVoiceBtn: TextView? = null
    private var characterAnimBtn: TextView? = null
    private var characterLayoutParams: WindowManager.LayoutParams? = null
    private var characterStateJob: Job? = null
    private var characterSettingsJob: Job? = null
    private var characterAnimator: AnimatorSet? = null
    private var isCharacterMenuExpanded = false
    private var currentCharacterSettings: AssistantSettings? = null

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

    fun showFloatingCharacter() {
        if (!Settings.canDrawOverlays(context)) {
            Log.w(TAG, "Overlay permission missing; cannot show floating character")
            AppStateBus.setFloatingCharacterVisible(false)
            return
        }
        mainHandler.post {
            if (characterRootContainer != null) {
                AppStateBus.setFloatingCharacterVisible(true)
                return@post
            }
            initTts()
            val container = buildFloatingCharacterContainer()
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
                x = dm.widthPixels - dp(164)
                y = (dm.heightPixels * 0.24f).toInt()
            }

            try {
                windowManager.addView(container, params)
                characterRootContainer = container
                characterLayoutParams = params
                AppStateBus.setFloatingCharacterVisible(true)
                observeCharacterSettings()
                observeCharacterVoiceState()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to add floating character overlay", e)
                AppStateBus.setFloatingCharacterVisible(false)
            }
        }
    }

    fun hideFloatingCharacter() {
        mainHandler.post {
            characterStateJob?.cancel()
            characterStateJob = null
            characterSettingsJob?.cancel()
            characterSettingsJob = null
            characterAnimator?.cancel()
            characterAnimator = null
            characterRootContainer?.let { view ->
                try {
                    windowManager.removeView(view)
                } catch (_: Exception) {
                }
            }
            characterRootContainer = null
            characterFrameCard = null
            characterLiveView = null
            characterStatusBadge = null
            characterMenuPanel = null
            characterVoiceBtn = null
            characterAnimBtn = null
            characterLayoutParams = null
            isCharacterMenuExpanded = false
            AppStateBus.setFloatingCharacterVisible(false)
        }
    }

    private fun observeCharacterSettings() {
        characterSettingsJob?.cancel()
        characterSettingsJob = scope.launch {
            settingsRepository.settingsFlow.collectLatest { settings ->
                currentCharacterSettings = settings
                applyCharacterOutfitAndAnimation(
                    settings = settings,
                    state = AppStateBus.liveState.value,
                    ttsSpeaking = AppStateBus.isTtsSpeaking.value
                )
            }
        }
    }

    private fun observeCharacterVoiceState() {
        characterStateJob?.cancel()
        characterStateJob = scope.launch {
            combine(AppStateBus.liveState, AppStateBus.isTtsSpeaking) { state, tts ->
                state to tts
            }.collectLatest { (state, tts) ->
                val settings = currentCharacterSettings ?: settingsRepository.getCurrentSettings()
                applyCharacterOutfitAndAnimation(settings, state, tts)
            }
        }
    }

    private fun applyCharacterOutfitAndAnimation(
        settings: AssistantSettings,
        state: LiveVoiceState,
        ttsSpeaking: Boolean
    ) {
        val liveView = characterLiveView ?: return
        val card = characterFrameCard ?: return
        val badge = characterStatusBadge ?: return

        val customPath = when (settings.avatarOutfit) {
            PriyaAvatarOutfit.CUSTOM_1 -> settings.customOutfit1Path
            PriyaAvatarOutfit.CUSTOM_2 -> settings.customOutfit2Path
            else -> ""
        }
        liveView.updateConfig(
            outfit = settings.avatarOutfit,
            behaviorMode = settings.behaviorMode,
            customPath = customPath,
            enableAnimation = settings.avatarHomeAnimEnabled
        )

        val isSpeaking = (state is LiveVoiceState.Speaking) || ttsSpeaking
        val isActive = state !is LiveVoiceState.Idle && state !is LiveVoiceState.Error
        val ringHex = when {
            isSpeaking -> "#F59E0B"
            state is LiveVoiceState.Listening || state is LiveVoiceState.Connecting -> "#2DD4BF"
            state is LiveVoiceState.ProcessingTool -> "#38BDF8"
            state is LiveVoiceState.Error -> "#FB7185"
            else -> "#2DD4BF"
        }

        card.background = GradientDrawable().apply {
            cornerRadius = dp(20).toFloat()
            setColor(Color.parseColor("#040B1B"))
            setStroke(dp(2), Color.parseColor(ringHex))
        }
        badge.text = when {
            isSpeaking -> "প্রিয়া • কথা বলছে"
            isActive -> "প্রিয়া • শুনছে"
            else -> "প্রিয়া • ${settings.avatarOutfit.shortBadgeBn}"
        }
        characterVoiceBtn?.text = if (isActive) "ভয়েস থামান" else "কথা বলুন"
        characterAnimBtn?.text = if (settings.avatarHomeAnimEnabled) "অ্যানিমেশন: চালু" else "অ্যানিমেশন: বন্ধ"

        if (settings.avatarHomeAnimEnabled || isSpeaking) {
            startCharacterBreathingAnimation(card, isSpeaking)
        } else {
            characterAnimator?.cancel()
            characterAnimator = null
            card.scaleX = 1f
            card.scaleY = 1f
            card.translationY = 0f
            card.rotation = 0f
        }
    }

    private fun startCharacterBreathingAnimation(target: View, isSpeaking: Boolean) {
        characterAnimator?.cancel()
        val durationMs = if (isSpeaking) 480L else 1900L
        val scaleTarget = if (isSpeaking) 1.045f else 1.022f
        val floatTarget = if (isSpeaking) -dp(4).toFloat() else -dp(2).toFloat()
        val tilt = if (isSpeaking) 1.6f else 0.8f

        val sx = ObjectAnimator.ofFloat(target, View.SCALE_X, 1f, scaleTarget).apply {
            duration = durationMs
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
        }
        val sy = ObjectAnimator.ofFloat(target, View.SCALE_Y, 1f, scaleTarget).apply {
            duration = durationMs
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
        }
        val ty = ObjectAnimator.ofFloat(target, View.TRANSLATION_Y, 0f, floatTarget).apply {
            duration = durationMs
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
        }
        val rot = ObjectAnimator.ofFloat(target, View.ROTATION, -tilt, tilt).apply {
            duration = durationMs * 2
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
        }
        characterAnimator = AnimatorSet().apply {
            playTogether(sx, sy, ty, rot)
            start()
        }
    }

    private fun buildFloatingCharacterContainer(): LinearLayout {
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.END
        }

        val frameCard = FrameLayout(context).apply {
            background = GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                setColor(Color.parseColor("#040B1B"))
                setStroke(dp(2), Color.parseColor("#2DD4BF"))
            }
            clipToOutline = true
            elevation = dp(10).toFloat()
            layoutParams = LinearLayout.LayoutParams(dp(138), dp(188))
        }

        val liveCharView = PriyaFloatingCharacterView(context).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        val badge = TextView(context).apply {
            text = "প্রিয়া • ক্লাসিক বানি"
            setTextColor(Color.parseColor("#E6FFFA"))
            textSize = 10.5f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(4), dp(8), dp(4))
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#CC040B1B"))
            }
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            ).apply {
                bottomMargin = dp(6)
            }
        }

        frameCard.addView(liveCharView)
        frameCard.addView(badge)

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var moved = false

        frameCard.setOnTouchListener { _, event ->
            val params = characterLayoutParams ?: return@setOnTouchListener false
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
                        isCharacterMenuExpanded = !isCharacterMenuExpanded
                        characterMenuPanel?.visibility = if (isCharacterMenuExpanded) View.VISIBLE else View.GONE
                    }
                    true
                }
                else -> false
            }
        }

        val panel = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(dp(10), dp(10), dp(10), dp(10))
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#F20F172A"))
                setStroke(dp(1), Color.parseColor("#334155"))
            }
            layoutParams = LinearLayout.LayoutParams(dp(190), LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(8)
            }
        }

        val voiceBtn = createMenuPillButton("কথা বলুন", "#115E59") {
            val current = AppStateBus.liveState.value
            if (current is LiveVoiceState.Idle || current is LiveVoiceState.Error) {
                voiceManager.startLiveVoiceSession()
            } else {
                voiceManager.stopSession()
            }
        }
        characterVoiceBtn = voiceBtn
        panel.addView(voiceBtn)

        panel.addView(
            createMenuPillButton("পোশাক বদলান", "#1E293B") {
                scope.launch {
                    val settings = settingsRepository.getCurrentSettings()
                    val next = nextAvailableOutfit(settings)
                    settingsRepository.setAvatarOutfit(next)
                    PriyaCharacterWidgetProvider.refreshAllWidgets(context)
                    speakText("পোশাক পরিবর্তন করে ${next.labelBn} করা হয়েছে।")
                }
            }
        )

        val animBtn = createMenuPillButton("অ্যানিমেশন: চালু", "#1E293B") {
            scope.launch {
                val cur = settingsRepository.getCurrentSettings().avatarHomeAnimEnabled
                settingsRepository.setAvatarHomeAnimEnabled(!cur)
                PriyaCharacterWidgetProvider.refreshAllWidgets(context)
            }
        }
        characterAnimBtn = animBtn
        panel.addView(animBtn)

        panel.addView(
            createMenuPillButton("নড়াচড়া টেস্ট", "#1E293B") {
                AppStateBus.triggerPreviewSpeech(4_000L)
                speakText("হ্যালো! দেখো কথা বলার সময় আমার চোখ, মুখ আর হাত সব সুন্দরভাবে নড়ছে!")
            }
        )

        panel.addView(
            createMenuPillButton("স্ক্রিন + 2D ব্যাখ্যা", "#0F766E") {
                openLiveMonitor2DFromOverlay(null)
            }
        )

        panel.addView(
            createMenuPillButton("লুকান", "#3F1D2B") {
                scope.launch {
                    settingsRepository.setFloatingCharacterEnabled(false)
                }
                hideFloatingCharacter()
            }
        )

        characterFrameCard = frameCard
        characterLiveView = liveCharView
        characterStatusBadge = badge
        characterMenuPanel = panel
        container.addView(frameCard)
        container.addView(panel)
        return container
    }

    private fun nextAvailableOutfit(settings: AssistantSettings): PriyaAvatarOutfit {
        val order = buildList {
            add(PriyaAvatarOutfit.CLASSIC)
            add(PriyaAvatarOutfit.KITCHEN_APRON)
            add(PriyaAvatarOutfit.COZY_CARDIGAN)
            add(PriyaAvatarOutfit.SKETCH_APRON)
            add(PriyaAvatarOutfit.SKETCH_CARDIGAN)
            if (settings.customOutfit1Path.isNotBlank()) add(PriyaAvatarOutfit.CUSTOM_1)
            if (settings.customOutfit2Path.isNotBlank()) add(PriyaAvatarOutfit.CUSTOM_2)
        }
        val idx = order.indexOf(settings.avatarOutfit)
        return order[(idx + 1) % order.size]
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
            createMenuPillButton("স্ক্রিন + 2D ব্যাখ্যা", "#0F766E") {
                openLiveMonitor2DFromOverlay(preview)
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

    private fun openLiveMonitor2DFromOverlay(preview: TextView?) {
        val summary = PriyaAccessibilityService.instance?.readScreenSummary(maxItems = 50).orEmpty()
        AppStateBus.triggerLiveMonitorFromOverlay(summary)
        preview?.text = "লাইভ স্ক্রিন মনিটর ও 2D স্টুডিও খোলা হচ্ছে..."
        isMenuExpanded = false
        menuPanel?.visibility = View.GONE
        isCharacterMenuExpanded = false
        characterMenuPanel?.visibility = View.GONE
        runCatching {
            val intent = android.content.Intent(context, com.example.MainActivity::class.java).apply {
                addFlags(
                    android.content.Intent.FLAG_ACTIVITY_NEW_TASK or
                        android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
            }
            context.startActivity(intent)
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
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        AppStateBus.setTtsSpeaking(true)
                    }

                    override fun onDone(utteranceId: String?) {
                        AppStateBus.setTtsSpeaking(false)
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        AppStateBus.setTtsSpeaking(false)
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        AppStateBus.setTtsSpeaking(false)
                    }
                })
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

    private inner class PriyaFloatingCharacterView(ctx: Context) : View(ctx) {
        private var currentOutfit: PriyaAvatarOutfit = PriyaAvatarOutfit.CLASSIC
        private var currentBehavior: PriyaBehaviorMode = PriyaBehaviorMode.WIFE
        private var currentCustomPath: String = ""
        private var enableAnim: Boolean = true
        private var activeBitmap: Bitmap? = null
        private val vertsBuffer = FloatArray(PriyaCharacterLiveRenderer.MESH_VERT_FLOATS)

        private var lastTickMs: Long = 0L
        private var breathPhase: Float = 0f
        private var breathClock: Float = 0f
        private var gesturePhase: Float = 0f
        private var speechPhase: Float = 0f
        private var mouthOpen: Float = 0f

        private var nextBlinkAtMs: Long = 0L
        private var blinkStartedAtMs: Long = 0L
        private var isWinkCycle: Boolean = false
        private var leftBlink: Float = 0f
        private var rightBlink: Float = 0f
        private var blinkCounter: Int = 0

        private val ticker = object : Runnable {
            override fun run() {
                if (!isAttachedToWindow) return
                stepAnimation()
                invalidate()
                postOnAnimation(this)
            }
        }

        init {
            reloadBitmap()
            nextBlinkAtMs = SystemClock.uptimeMillis() + 1400L
        }

        fun updateConfig(
            outfit: PriyaAvatarOutfit,
            behaviorMode: PriyaBehaviorMode,
            customPath: String,
            enableAnimation: Boolean
        ) {
            val bitmapChanged = outfit != currentOutfit || customPath != currentCustomPath || activeBitmap == null
            currentOutfit = outfit
            currentBehavior = behaviorMode
            currentCustomPath = customPath
            enableAnim = enableAnimation
            if (bitmapChanged) {
                reloadBitmap()
            }
            invalidate()
        }

        private fun reloadBitmap() {
            val customDecoded = if (currentCustomPath.isNotBlank() && File(currentCustomPath).exists()) {
                runCatching {
                    val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                    BitmapFactory.decodeFile(currentCustomPath, opts)
                }.getOrNull()
            } else null

            activeBitmap = customDecoded ?: run {
                val resId = when (currentOutfit) {
                    PriyaAvatarOutfit.KITCHEN_APRON -> R.drawable.img_priya_outfit_apron_1797431332580
                    PriyaAvatarOutfit.COZY_CARDIGAN -> R.drawable.img_priya_outfit_cardigan_1797431334671
                    PriyaAvatarOutfit.SKETCH_APRON -> R.drawable.img_priya_colored_sketch_apron_1797433299457
                    PriyaAvatarOutfit.SKETCH_CARDIGAN -> R.drawable.img_priya_colored_sketch_cardigan_1797433299783
                    else -> R.drawable.img_priya_colored_vcut_1797409875346
                }
                BitmapFactory.decodeResource(resources, resId)
            }
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            lastTickMs = SystemClock.uptimeMillis()
            removeCallbacks(ticker)
            postOnAnimation(ticker)
        }

        override fun onDetachedFromWindow() {
            removeCallbacks(ticker)
            super.onDetachedFromWindow()
        }

        private fun stepAnimation() {
            val now = SystemClock.uptimeMillis()
            val dt = if (lastTickMs == 0L) 0.016f else ((now - lastTickMs).coerceIn(1L, 64L) / 1000f)
            lastTickMs = now

            val live = AppStateBus.liveState.value
            val tts = AppStateBus.isTtsSpeaking.value
            val level = AppStateBus.priyaSpeechLevel.value
            val isSpeaking = (live is LiveVoiceState.Speaking) || tts || (level > 0.05f)
            val activeMotion = enableAnim || isSpeaking

            if (activeMotion) {
                breathClock += dt * (PI.toFloat() / 2.1f)
                breathPhase = 0.5f + 0.5f * sin(breathClock)
                gesturePhase += dt * if (isSpeaking) 4.8f else if (live is LiveVoiceState.Listening) 2.6f else 1.85f
            } else {
                breathPhase *= 0.85f
            }

            if (isSpeaking) {
                speechPhase += dt * 17f
            } else {
                speechPhase = 0f
            }

            val targetMouth = when {
                isSpeaking -> {
                    val syllableWave = abs(sin(speechPhase * 0.95f))
                    val vowelShape = 0.5f + 0.5f * cos(speechPhase * 1.8f)
                    val baseMouth = 0.28f + 0.64f * syllableWave * (0.65f + 0.35f * vowelShape)
                    val rmsBoost = (level * 0.35f).coerceIn(0f, 0.25f)
                    (baseMouth + rmsBoost).coerceIn(0.22f, 1.0f)
                }
                else -> 0f
            }
            mouthOpen += (targetMouth - mouthOpen) * (dt * 18f).coerceIn(0f, 1f)

            // Blink state machine (200ms natural blink every 2.0-2.6s)
            if (!activeMotion) {
                leftBlink = 0f
                rightBlink = 0f
                blinkStartedAtMs = 0L
            } else if (blinkStartedAtMs > 0L) {
                val elapsed = now - blinkStartedAtMs
                val totalDuration = if (isWinkCycle) 320L else 210L
                if (elapsed >= totalDuration) {
                    blinkStartedAtMs = 0L
                    leftBlink = 0f
                    rightBlink = 0f
                    nextBlinkAtMs = now + if (isSpeaking) 2000L else 2500L
                } else {
                    val progress = elapsed.toFloat() / totalDuration.toFloat()
                    val v = if (progress < 0.45f) (progress / 0.45f) else (1f - (progress - 0.45f) / 0.55f)
                    if (isWinkCycle) {
                        leftBlink = 0f
                        rightBlink = v.coerceIn(0f, 1f)
                    } else {
                        leftBlink = v.coerceIn(0f, 1f)
                        rightBlink = leftBlink
                    }
                }
            } else if (now >= nextBlinkAtMs) {
                blinkCounter++
                isWinkCycle = (blinkCounter % 4 == 0) &&
                    (currentBehavior == PriyaBehaviorMode.PLAYFUL ||
                        currentBehavior == PriyaBehaviorMode.BEST_FRIEND ||
                        currentBehavior == PriyaBehaviorMode.GIRLFRIEND)
                blinkStartedAtMs = now
            }
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val bmp = activeBitmap ?: return
            val live = AppStateBus.liveState.value
            val tts = AppStateBus.isTtsSpeaking.value
            val level = AppStateBus.priyaSpeechLevel.value
            val isSpeaking = (live is LiveVoiceState.Speaking) || tts || (level > 0.05f)
            val isListening = live is LiveVoiceState.Listening
            val isThinking = live is LiveVoiceState.ProcessingTool || live is LiveVoiceState.Connecting

            PriyaCharacterLiveRenderer.drawAnimatedCharacter(
                canvas = canvas,
                bitmap = bmp,
                canvasW = width.toFloat(),
                canvasH = height.toFloat(),
                outfit = currentOutfit,
                behaviorMode = currentBehavior,
                enableAnimation = enableAnim,
                breathPhase = breathPhase,
                leftBlink = leftBlink,
                rightBlink = rightBlink,
                mouthOpen = mouthOpen,
                speechPhase = speechPhase,
                gesturePhase = gesturePhase,
                isSpeaking = isSpeaking,
                isListening = isListening,
                isThinking = isThinking,
                vertsBuffer = vertsBuffer
            )
        }
    }
}
