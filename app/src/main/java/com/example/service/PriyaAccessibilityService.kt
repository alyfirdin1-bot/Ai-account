package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.inputmethod.InputMethodManager
import com.example.data.AppStateBus
import com.example.data.MessageRole
import com.example.device.PriyaSpeechAnnouncer
import com.example.di.PriyaAppGraph
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val TAG = "PriyaAccessibility"

class PriyaAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var autoSendJob: Job? = null

    private val screenLockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF,
                Intent.ACTION_USER_PRESENT -> {
                    AppStateBus.clearAllTemporaryUnlocks()
                    try {
                        PriyaAppGraph.get(applicationContext).appLockOverlayManager.dismiss()
                    } catch (_: Exception) {}
                    Log.d(TAG, "Screen locked/off: All temporary app unlocks revoked")
                }
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        AppStateBus.setAccessibilityConnected(true)
        Log.d(TAG, "PriyaAccessibilityService connected")
        announceStatus("অ্যাক্সেসিবিলিটি সার্ভিস সফলভাবে কানেক্ট হয়েছে।")

        try {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_USER_PRESENT)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(screenLockReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(screenLockReceiver, filter)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to register screenLockReceiver", e)
        }
    }

    private fun announceStatus(message: String) {
        try {
            val announcer = PriyaSpeechAnnouncer(applicationContext)
            announcer.speak(message)
            AppStateBus.appendConversation(MessageRole.TOOL, message)
        } catch (_: Exception) {
        }
    }

    private fun isTransientOrKeyboardPackage(pkg: String): Boolean {
        if (pkg == "com.android.systemui") return true
        if (pkg.contains("permissioncontroller", ignoreCase = true) ||
            pkg.contains("packageinstaller", ignoreCase = true) ||
            pkg.contains("documentsui", ignoreCase = true) ||
            pkg.contains("photopicker", ignoreCase = true)
        ) return true
        if (pkg.contains("inputmethod", ignoreCase = true) ||
            pkg.contains("keyboard", ignoreCase = true) ||
            pkg.contains("ime", ignoreCase = true)
        ) return true
        return try {
            val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.enabledInputMethodList?.any { it.packageName == pkg } == true
        } catch (_: Exception) {
            false
        }
    }

    private fun isLauncherPackage(pkg: String): Boolean {
        if (pkg.contains("launcher", ignoreCase = true) ||
            pkg.contains("home", ignoreCase = true) ||
            pkg.endsWith(".nexuslauncher") ||
            pkg == "com.google.android.apps.nexuslauncher" ||
            pkg == "com.android.launcher3" ||
            pkg == "com.sec.android.app.launcher" ||
            pkg == "com.miui.home" ||
            pkg == "com.huawei.android.launcher" ||
            pkg == "com.oppo.launcher" ||
            pkg == "com.bbk.launcher2" ||
            pkg == "com.oneplus.launcher"
        ) {
            return true
        }
        return try {
            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
            }
            val resolveInfos = packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
            resolveInfos.any { it.activityInfo?.packageName == pkg }
        } catch (_: Exception) {
            false
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return

        // Ignore transient system components or keyboards so typing/permissions do not trigger re-lock
        if (isTransientOrKeyboardPackage(pkg)) return

        // If user returns to Home Screen, immediately lock all apps and dismiss any active lock overlay
        if (isLauncherPackage(pkg)) {
            AppStateBus.clearAllTemporaryUnlocks()
            AppStateBus.onForegroundAppChanged(pkg, revokePreviousIfExited = true)
            try {
                PriyaAppGraph.get(applicationContext).appLockOverlayManager.dismiss()
            } catch (_: Exception) {}
            return
        }

        // If user opens Priya Assistant itself, revoke previous app's unlock
        if (pkg == packageName) {
            AppStateBus.onForegroundAppChanged(pkg, revokePreviousIfExited = true)
            return
        }

        // User is opening or switching to this package; revoke previous app's unlock immediately
        AppStateBus.onForegroundAppChanged(pkg, revokePreviousIfExited = true)

        serviceScope.launch {
            val graph = PriyaAppGraph.get(applicationContext)
            val settings = graph.settingsRepository.getCurrentSettings()
            val appLabel = resolveAppLabel(pkg)

            val wrongPinCallback: ((String, String) -> Unit)? = if (settings.intruderSelfieEnabled) {
                { lockedPkg, lockedLabel ->
                    graph.intruderCapture.captureSilentFrontPhoto(lockedPkg, lockedLabel)
                }
            } else null

            if (settings.appLockEnabled &&
                pkg in settings.lockedPackages &&
                !AppStateBus.isTemporarilyUnlocked(pkg)
            ) {
                graph.appLockOverlayManager.showLockOverlay(
                    packageName = pkg,
                    appLabel = appLabel,
                    onWrongPinAttempt = wrongPinCallback,
                    onCancelHome = { performHome() }
                )
                return@launch
            }

            if (!AppStateBus.isTemporarilyUnlocked(pkg)) {
                val blockReason = graph.focusGuardManager.checkShouldBlockForFocusOrLimit(pkg, appLabel)
                if (blockReason != null) {
                    graph.appLockOverlayManager.showLockOverlay(
                        packageName = pkg,
                        appLabel = appLabel,
                        reasonSubtitle = blockReason,
                        onWrongPinAttempt = wrongPinCallback,
                        onCancelHome = { performHome() }
                    )
                }
            }
        }
    }

    private fun resolveAppLabel(pkg: String): String {
        return try {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                packageManager.getApplicationInfo(pkg, 0)
            }
            packageManager.getApplicationLabel(info).toString()
        } catch (_: Exception) {
            pkg
        }
    }

    override fun onInterrupt() {
        Log.w(TAG, "PriyaAccessibilityService interrupted")
        AppStateBus.setAccessibilityConnected(false)
        announceStatus("সতর্কতা! অ্যাক্সেসিবিলিটি সার্ভিস ইন্টারাপ্ট বা ডিসকানেক্ট হয়েছে।")
    }

    override fun onDestroy() {
        super.onDestroy()
        if (instance === this) {
            instance = null
        }
        try {
            unregisterReceiver(screenLockReceiver)
        } catch (_: Exception) {}
        AppStateBus.setAccessibilityConnected(false)
        announceStatus("সতর্কতা! অ্যাক্সেসিবিলিটি সার্ভিস বন্ধ হয়ে গেছে।")
        serviceScope.cancel()
    }

    fun performScroll(down: Boolean): Boolean {
        val dm = resources.displayMetrics
        val centerX = dm.widthPixels / 2f
        val startY = if (down) dm.heightPixels * 0.72f else dm.heightPixels * 0.30f
        val endY = if (down) dm.heightPixels * 0.25f else dm.heightPixels * 0.78f

        val path = Path().apply {
            moveTo(centerX, startY)
            lineTo(centerX, endY)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 320L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    fun performHorizontalSwipe(swipeLeft: Boolean): Boolean {
        val dm = resources.displayMetrics
        val centerY = dm.heightPixels * 0.5f
        val startX = if (swipeLeft) dm.widthPixels * 0.82f else dm.widthPixels * 0.18f
        val endX = if (swipeLeft) dm.widthPixels * 0.18f else dm.widthPixels * 0.82f

        val path = Path().apply {
            moveTo(startX, centerY)
            lineTo(endX, centerY)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 280L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    fun closeCurrentAppFromRecents(): Boolean {
        val openedRecents = performGlobalAction(GLOBAL_ACTION_RECENTS)
        if (!openedRecents) return performHome()

        mainHandler.postDelayed({
            val dm = resources.displayMetrics
            val centerX = dm.widthPixels / 2f
            val path = Path().apply {
                moveTo(centerX, dm.heightPixels * 0.58f)
                lineTo(centerX, dm.heightPixels * 0.12f)
            }
            val stroke = GestureDescription.StrokeDescription(path, 0L, 260L)
            val gesture = GestureDescription.Builder().addStroke(stroke).build()
            dispatchGesture(gesture, object : GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    mainHandler.postDelayed({ performHome() }, 250L)
                }
            }, null)
        }, 450L)
        return true
    }

    fun typeTextIntoScreen(
        text: String,
        fieldHint: String? = null,
        submitSearch: Boolean = true
    ): Boolean {
        val root = rootInActiveWindow ?: return false
        val targetNode = findEditableNode(root, fieldHint?.trim()?.lowercase())
            ?: return false

        targetNode.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        targetNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)

        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        val setOk = targetNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        if (!setOk) return false

        if (submitSearch) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                targetNode.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
            } else {
                clickNodeByText("Search") || clickNodeByText("সার্চ") || clickNodeByText("Go")
            }
        }
        return true
    }

    private fun findEditableNode(
        node: AccessibilityNodeInfo?,
        hintLower: String?
    ): AccessibilityNodeInfo? {
        if (node == null) return null

        val allEditables = mutableListOf<AccessibilityNodeInfo>()
        collectEditables(node, allEditables)
        if (allEditables.isEmpty()) return null

        if (!hintLower.isNullOrBlank()) {
            allEditables.firstOrNull { candidate ->
                val hint = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    candidate.hintText?.toString()?.lowercase().orEmpty()
                } else ""
                val text = candidate.text?.toString()?.lowercase().orEmpty()
                val desc = candidate.contentDescription?.toString()?.lowercase().orEmpty()
                val viewId = candidate.viewIdResourceName?.lowercase().orEmpty()
                hint.contains(hintLower) || text.contains(hintLower) ||
                    desc.contains(hintLower) || viewId.contains(hintLower)
            }?.let { return it }
        }

        return allEditables.firstOrNull { it.isFocused } ?: allEditables.first()
    }

    private fun collectEditables(
        node: AccessibilityNodeInfo?,
        out: MutableList<AccessibilityNodeInfo>
    ) {
        if (node == null) return
        val isEditText = node.className?.toString()?.contains("EditText", ignoreCase = true) == true
        if (node.isEditable || isEditText) {
            out.add(node)
        }
        for (i in 0 until node.childCount) {
            collectEditables(node.getChild(i), out)
        }
    }

    fun typeAndSendMessageInCurrentScreen(message: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val inputNode = findMessageInputNode(root) ?: return false
        if (!setNodeText(inputNode, message)) return false

        autoSendJob?.cancel()
        autoSendJob = serviceScope.launch(Dispatchers.Main) {
            delay(260L)
            var sent = clickSendButtonOnCurrentScreen()
            if (!sent) {
                delay(350L)
                sent = clickSendButtonOnCurrentScreen()
            }
            if (!sent && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                inputNode.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
            }
            if (sent) {
                AppStateBus.appendConversation(MessageRole.TOOL, "মেসেজ টাইপ ও সেন্ড করা হয়েছে")
            }
        }
        return true
    }

    fun scheduleAutoSendForPrefilledChat(targetPackage: String, message: String) {
        autoSendJob?.cancel()
        autoSendJob = serviceScope.launch(Dispatchers.Main) {
            for (attempt in 0 until 14) {
                if (!isActive) return@launch
                delay(400L)
                val root = rootInActiveWindow ?: continue
                val currentPkg = root.packageName?.toString().orEmpty()
                if (currentPkg != targetPackage && !currentPkg.startsWith(targetPackage)) {
                    continue
                }

                val inputNode = findMessageInputNode(root)
                if (inputNode != null) {
                    val existing = inputNode.text?.toString().orEmpty()
                    if (existing.isBlank() || !existing.contains(message.take(12))) {
                        setNodeText(inputNode, message)
                        delay(280L)
                    }
                }
                if (clickSendButtonOnCurrentScreen()) {
                    AppStateBus.appendConversation(MessageRole.TOOL, "মেসেজ টাইপ ও সেন্ড করা হয়েছে")
                    return@launch
                }
            }
        }
    }

    fun scheduleAutoSendMediaShare(
        targetPackage: String,
        recipient: String,
        hasDirectJid: Boolean
    ) {
        autoSendJob?.cancel()
        autoSendJob = serviceScope.launch(Dispatchers.Main) {
            val cleanRecipient = recipient.trim()
            var appReady = false
            repeat(12) {
                if (!isActive) return@launch
                delay(350L)
                val pkg = rootInActiveWindow?.packageName?.toString().orEmpty()
                if (pkg == targetPackage || pkg.startsWith(targetPackage)) {
                    appReady = true
                    return@repeat
                }
            }
            if (!appReady) return@launch

            if (!hasDirectJid && cleanRecipient.isNotEmpty()) {
                var selectedRecipient = false
                val initialRoot = rootInActiveWindow
                if (initialRoot != null) {
                    selectedRecipient = findAndClickRecipientResult(initialRoot, cleanRecipient)
                }
                if (!selectedRecipient) {
                    var searchBox = findSearchEditableNode(rootInActiveWindow)
                    if (searchBox == null) {
                        clickSearchTrigger(rootInActiveWindow)
                        delay(550L)
                        repeat(4) {
                            searchBox = findSearchEditableNode(rootInActiveWindow)
                            if (searchBox != null) return@repeat
                            delay(250L)
                        }
                    }
                    val activeSearch = searchBox
                    if (activeSearch != null && setNodeText(activeSearch, cleanRecipient)) {
                        delay(850L)
                        repeat(4) {
                            val r = rootInActiveWindow
                            if (r != null && findAndClickRecipientResult(r, cleanRecipient)) {
                                selectedRecipient = true
                                return@repeat
                            }
                            delay(350L)
                        }
                    }
                }
                if (selectedRecipient) {
                    delay(450L)
                    clickNextOrConfirmOnShareSheet()
                }
            }

            repeat(12) {
                if (!isActive) return@launch
                delay(420L)
                if (clickSendButtonOnCurrentScreen(allowMediaDesc = true)) {
                    AppStateBus.appendConversation(MessageRole.TOOL, "গ্যালারির মিডিয়া অটো-সেন্ড করা হয়েছে")
                    return@launch
                }
                clickNextOrConfirmOnShareSheet()
            }
        }
    }

    private fun clickNextOrConfirmOnShareSheet(): Boolean {
        val root = rootInActiveWindow ?: return false
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            if (node.isVisibleToUser) {
                val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
                val text = node.text?.toString()?.lowercase().orEmpty()
                val viewId = node.viewIdResourceName?.lowercase().orEmpty()
                val isNext = text == "next" || text == "done" || text == "পরবর্তী" ||
                    desc == "next" || desc == "done" ||
                    viewId.endsWith(":id/next") || viewId.contains("next_button")
                if (isNext && clickNodeOrParent(node)) {
                    return true
                }
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return false
    }

    fun scheduleOpenSearchTypeAndSend(
        targetPackage: String,
        recipient: String,
        message: String
    ) {
        autoSendJob?.cancel()
        autoSendJob = serviceScope.launch(Dispatchers.Main) {
            val cleanRecipient = recipient.trim()
            var appReady = false
            repeat(10) {
                if (!isActive) return@launch
                delay(380L)
                val pkg = rootInActiveWindow?.packageName?.toString().orEmpty()
                if (pkg == targetPackage || pkg.startsWith(targetPackage)) {
                    appReady = true
                    return@repeat
                }
            }
            if (!appReady) return@launch

            if (cleanRecipient.isEmpty()) {
                typeAndSendAfterDelay(message)
                return@launch
            }

            // If the target person's chat is already open, type & send directly
            val initialRoot = rootInActiveWindow
            if (initialRoot != null &&
                isRecipientVisibleOnScreen(initialRoot, cleanRecipient) &&
                findMessageInputNode(initialRoot) != null
            ) {
                typeAndSendAfterDelay(message)
                return@launch
            }

            // Step 1: Locate or open search box
            var searchBox = findSearchEditableNode(rootInActiveWindow)
            if (searchBox == null) {
                clickSearchTrigger(rootInActiveWindow)
                delay(650L)
                repeat(4) {
                    searchBox = findSearchEditableNode(rootInActiveWindow)
                    if (searchBox != null) return@repeat
                    delay(300L)
                }
            }

            val activeSearch = searchBox ?: return@launch
            if (!setNodeText(activeSearch, cleanRecipient)) return@launch
            delay(1000L)

            // Step 2: Click matching recipient row
            var clickedChat = false
            repeat(4) {
                val r = rootInActiveWindow
                if (r != null && findAndClickRecipientResult(r, cleanRecipient)) {
                    clickedChat = true
                    return@repeat
                }
                delay(400L)
            }
            if (!clickedChat) return@launch

            // Step 3: Wait for chat screen to open, type message, and click Send
            delay(650L)
            typeAndSendAfterDelay(message)
        }
    }

    private suspend fun typeAndSendAfterDelay(message: String) {
        repeat(6) {
            val root = rootInActiveWindow
            val inputNode = if (root != null) findMessageInputNode(root) else null
            if (inputNode != null && setNodeText(inputNode, message)) {
                delay(300L)
                if (clickSendButtonOnCurrentScreen()) {
                    AppStateBus.appendConversation(MessageRole.TOOL, "মেসেজ টাইপ ও সেন্ড করা হয়েছে")
                    return
                }
                delay(350L)
                if (clickSendButtonOnCurrentScreen()) {
                    AppStateBus.appendConversation(MessageRole.TOOL, "মেসেজ টাইপ ও সেন্ড করা হয়েছে")
                    return
                }
            }
            delay(350L)
        }
    }

    private fun setNodeText(node: AccessibilityNodeInfo, text: String): Boolean {
        node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    private fun findMessageInputNode(root: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (root == null) return null
        val allEditables = mutableListOf<AccessibilityNodeInfo>()
        collectEditables(root, allEditables)
        val visibleEditables = allEditables.filter { it.isVisibleToUser }
        val candidates = visibleEditables.ifEmpty { allEditables }
        if (candidates.isEmpty()) return null

        val messageHints = listOf("message", "মেসেজ", "type", "write", "chat", "entry", "aa", "লিখুন")
        candidates.firstOrNull { node ->
            val hint = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                node.hintText?.toString()?.lowercase().orEmpty()
            } else ""
            val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
            val viewId = node.viewIdResourceName?.lowercase().orEmpty()
            messageHints.any { h -> hint.contains(h) || desc.contains(h) || viewId.contains(h) } &&
                !hint.contains("search") && !viewId.contains("search")
        }?.let { return it }

        // Fallback: pick the lowest (bottom-most) editable field on screen
        return candidates.maxByOrNull { node ->
            val rect = Rect()
            node.getBoundsInScreen(rect)
            rect.bottom
        }
    }

    private fun findSearchEditableNode(root: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (root == null) return null
        val allEditables = mutableListOf<AccessibilityNodeInfo>()
        collectEditables(root, allEditables)
        return allEditables.firstOrNull { node ->
            if (!node.isVisibleToUser) return@firstOrNull false
            val hint = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                node.hintText?.toString()?.lowercase().orEmpty()
            } else ""
            val viewId = node.viewIdResourceName?.lowercase().orEmpty()
            val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
            hint.contains("search") || hint.contains("সার্চ") || hint.contains("খুঁজুন") ||
                viewId.contains("search") || desc.contains("search")
        } ?: allEditables.firstOrNull { node ->
            val rect = Rect()
            node.getBoundsInScreen(rect)
            node.isVisibleToUser && rect.top < resources.displayMetrics.heightPixels * 0.35f
        }
    }

    private fun clickSearchTrigger(root: AccessibilityNodeInfo?): Boolean {
        if (root == null) return false
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
            val text = node.text?.toString()?.lowercase().orEmpty()
            val viewId = node.viewIdResourceName?.lowercase().orEmpty()
            val matches = viewId.contains("search") ||
                desc == "search" || desc.contains("search") ||
                text == "search" || text.contains("search") ||
                text.contains("সার্চ") || text.contains("খুঁজুন")
            if (node.isVisibleToUser && matches && clickNodeOrParent(node)) {
                return true
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return false
    }

    private fun isRecipientVisibleOnScreen(root: AccessibilityNodeInfo, recipient: String): Boolean {
        val queryLower = recipient.lowercase()
        val maxTopY = (resources.displayMetrics.heightPixels * 0.22f).toInt()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            val rect = Rect()
            node.getBoundsInScreen(rect)
            if (rect.top <= maxTopY) {
                val text = node.text?.toString()?.lowercase().orEmpty()
                if (text.contains(queryLower)) return true
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return false
    }

    private fun findAndClickRecipientResult(root: AccessibilityNodeInfo, recipient: String): Boolean {
        val tokens = recipient.lowercase().split(Regex("\\s+")).filter { it.length >= 2 }
        val queryLower = recipient.lowercase()
        val minResultTop = (resources.displayMetrics.heightPixels * 0.14f).toInt()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            val isEdit = node.isEditable ||
                node.className?.toString()?.contains("EditText", ignoreCase = true) == true
            if (!isEdit && node.isVisibleToUser) {
                val rect = Rect()
                node.getBoundsInScreen(rect)
                if (rect.top >= minResultTop) {
                    val text = node.text?.toString()?.lowercase().orEmpty()
                    val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
                    val combined = "$text $desc"
                    val matched = combined.contains(queryLower) ||
                        (tokens.isNotEmpty() && tokens.all { combined.contains(it) })
                    if (matched && clickNodeOrParent(node)) {
                        return true
                    }
                }
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return false
    }

    private fun clickSendButtonOnCurrentScreen(allowMediaDesc: Boolean = false): Boolean {
        val root = rootInActiveWindow ?: return false
        val excluded = if (allowMediaDesc) {
            listOf("voice", "audio", "record", "mic", "camera", "attach", "emoji", "sticker", "gif", "call")
        } else {
            listOf("voice", "audio", "record", "mic", "camera", "attach", "photo", "emoji", "sticker", "gif", "call", "video")
        }
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            if (node.isVisibleToUser) {
                val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
                val text = node.text?.toString()?.lowercase().orEmpty()
                val viewId = node.viewIdResourceName?.lowercase().orEmpty()
                val combined = "$desc $text $viewId"
                val hasExcluded = excluded.any { combined.contains(it) }
                val isSendCandidate = !hasExcluded && (
                    viewId.endsWith(":id/send") ||
                        viewId.contains("send_button") ||
                        viewId.contains("btn_send") ||
                        viewId.contains("chat_send") ||
                        desc == "send" ||
                        desc.contains("send") ||
                        desc.contains("পাঠান") ||
                        desc.contains("সেন্ড") ||
                        text == "send" ||
                        text == "পাঠান" ||
                        text == "সেন্ড"
                    )
                if (isSendCandidate && clickNodeOrParent(node)) {
                    return true
                }
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return false
    }

    fun readScreenSummary(maxItems: Int = 55): String {
        val activeRoots = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            windows.mapNotNull { it.root }
        } else {
            listOfNotNull(rootInActiveWindow)
        }

        val primaryRoot = rootInActiveWindow
        val allRoots = (activeRoots + listOfNotNull(primaryRoot)).distinct()
        if (allRoots.isEmpty()) {
            return "স্ক্রিনের তথ্য পড়া যাচ্ছে না। Accessibility অনুমতি দেওয়া আছে কি না বা স্ক্রিন লক আছে কি না দেখুন।"
        }

        val pkg = primaryRoot?.packageName?.toString().orEmpty()
        val appName = if (pkg.isNotBlank()) resolveAppLabel(pkg) else "বর্তমান স্ক্রিন"

        val items = LinkedHashSet<String>()
        for (root in allRoots) {
            collectReadableLabelsRecursive(root, items, maxItems)
        }

        if (items.isEmpty()) {
            return "$appName খোলা আছে, কিন্তু স্ক্রিনে কোনো টেক্সট বা লেবেল পাওয়া যায়নি।"
        }
        return "বর্তমান অ্যাপ: $appName\nস্ক্রিনের সম্পূর্ণ বিষয়বস্তু (${items.size}টি আইটেম):\n" + items.joinToString(" | ")
    }

    private fun collectReadableLabelsRecursive(
        node: AccessibilityNodeInfo?,
        out: MutableSet<String>,
        maxItems: Int
    ) {
        if (node == null || out.size >= maxItems) return
        val text = node.text?.toString()?.trim().orEmpty()
        val desc = node.contentDescription?.toString()?.trim().orEmpty()
        val hint = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            node.hintText?.toString()?.trim().orEmpty()
        } else ""

        val label = when {
            text.isNotEmpty() -> text
            desc.isNotEmpty() -> desc
            hint.isNotEmpty() -> "[$hint]"
            else -> ""
        }
        if (label.length in 1..180) {
            out.add(label)
        }

        for (i in 0 until node.childCount) {
            if (out.size >= maxItems) break
            try {
                collectReadableLabelsRecursive(node.getChild(i), out, maxItems)
            } catch (_: Exception) {
            }
        }
    }

    fun clickNodeByText(targetText: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val query = targetText.trim()
        if (query.isEmpty()) return false

        val directMatches = root.findAccessibilityNodeInfosByText(query)
        for (node in directMatches) {
            if (clickNodeOrParent(node)) return true
        }
        return searchAndClickRecursive(root, query.lowercase())
    }

    private fun searchAndClickRecursive(node: AccessibilityNodeInfo?, queryLower: String): Boolean {
        if (node == null) return false
        val textMatch = node.text?.toString()?.lowercase()?.contains(queryLower) == true
        val descMatch = node.contentDescription?.toString()?.lowercase()?.contains(queryLower) == true
        if ((textMatch || descMatch) && clickNodeOrParent(node)) {
            return true
        }
        for (i in 0 until node.childCount) {
            if (searchAndClickRecursive(node.getChild(i), queryLower)) {
                return true
            }
        }
        return false
    }

    private fun clickNodeOrParent(node: AccessibilityNodeInfo): Boolean {
        var current: AccessibilityNodeInfo? = node
        var depth = 0
        while (current != null && depth < 5) {
            if (current.isClickable) {
                return current.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
            current = current.parent
            depth++
        }
        return false
    }

    fun performBack(): Boolean = performGlobalAction(GLOBAL_ACTION_BACK)

    fun performHome(): Boolean = performGlobalAction(GLOBAL_ACTION_HOME)

    fun openNotificationsPanel(): Boolean = performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)

    fun openQuickSettings(): Boolean = performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)

    fun openRecents(): Boolean = performGlobalAction(GLOBAL_ACTION_RECENTS)

    fun takeScreenshotGlobal(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
        } else {
            false
        }
    }

    fun inspectInteractiveUiElements(maxItems: Int = 35): String {
        val root = rootInActiveWindow
            ?: return "স্ক্রিনের কোনো উইন্ডো পাওয়া যায়নি।"
        val pkg = root.packageName?.toString().orEmpty()
        val appName = if (pkg.isNotBlank()) resolveAppLabel(pkg) else "বর্তমান স্ক্রিন"

        val elements = mutableListOf<String>()
        val dm = resources.displayMetrics
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        while (queue.isNotEmpty() && elements.size < maxItems) {
            val node = queue.removeFirst()
            if (node.isVisibleToUser) {
                val label = listOfNotNull(
                    node.text?.toString()?.trim()?.takeIf { it.isNotEmpty() },
                    node.contentDescription?.toString()?.trim()?.takeIf { it.isNotEmpty() },
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        node.hintText?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                    } else null
                ).firstOrNull().orEmpty()

                val isInput = node.isEditable || node.className?.toString()?.contains("EditText", true) == true
                if ((node.isClickable || isInput) && (label.isNotEmpty() || isInput)) {
                    val rect = Rect()
                    node.getBoundsInScreen(rect)
                    val cxPct = ((rect.centerX().toFloat() / dm.widthPixels.coerceAtLeast(1)) * 100).toInt().coerceIn(0, 100)
                    val cyPct = ((rect.centerY().toFloat() / dm.heightPixels.coerceAtLeast(1)) * 100).toInt().coerceIn(0, 100)
                    val tag = when {
                        isInput -> "INPUT"
                        node.isClickable -> "BUTTON"
                        else -> "TEXT"
                    }
                    val shownLabel = label.take(60).ifEmpty { "ইনপুট বক্স" }
                    elements.add("[$tag] \"$shownLabel\" @(${cxPct}%,${cyPct}%)")
                }
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }

        return if (elements.isEmpty()) {
            "$appName খোলা আছে, তবে ইন্টারঅ্যাক্টিভ এলিমেন্ট পাওয়া যায়নি।"
        } else {
            "বর্তমান অ্যাপ: $appName\nইন্টারঅ্যাক্টিভ স্ক্রিন এলিমেন্ট:\n" + elements.joinToString("\n")
        }
    }

    fun tapCoordinatesPercent(xPercent: Int, yPercent: Int): Boolean {
        val dm = resources.displayMetrics
        val x = (dm.widthPixels * (xPercent.coerceIn(1, 99) / 100f))
        val y = (dm.heightPixels * (yPercent.coerceIn(1, 99) / 100f))
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 90L)
        return dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }

    fun lockScreenGlobal(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
        } else {
            false
        }
    }

    companion object {
        @Volatile
        var instance: PriyaAccessibilityService? = null
            private set
    }
}
