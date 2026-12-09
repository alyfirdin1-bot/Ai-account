package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.pm.PackageManager
import android.graphics.Path
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.data.AppStateBus
import com.example.di.PriyaAppGraph
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

private const val TAG = "PriyaAccessibility"

class PriyaAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        AppStateBus.setAccessibilityConnected(true)
        Log.d(TAG, "PriyaAccessibilityService connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName || pkg == "com.android.systemui") return

        serviceScope.launch {
            val graph = PriyaAppGraph.get(applicationContext)
            val settings = graph.settingsRepository.getCurrentSettings()
            if (settings.appLockEnabled &&
                pkg in settings.lockedPackages &&
                !AppStateBus.isTemporarilyUnlocked(pkg)
            ) {
                val appLabel = resolveAppLabel(pkg)
                graph.appLockOverlayManager.showLockOverlay(
                    packageName = pkg,
                    appLabel = appLabel,
                    onCancelHome = { performHome() }
                )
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
    }

    override fun onDestroy() {
        super.onDestroy()
        if (instance === this) {
            instance = null
        }
        AppStateBus.setAccessibilityConnected(false)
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

    fun readScreenSummary(maxItems: Int = 25): String {
        val root = rootInActiveWindow
            ?: return "স্ক্রিনের তথ্য পড়া যাচ্ছে না। Accessibility চালু আছে কিনা দেখুন।"
        val pkg = root.packageName?.toString().orEmpty()
        val appName = if (pkg.isNotBlank()) resolveAppLabel(pkg) else "বর্তমান স্ক্রিন"

        val items = LinkedHashSet<String>()
        collectReadableLabels(root, items, maxItems)
        if (items.isEmpty()) {
            return "$appName খোলা আছে, কিন্তু পড়া যায় এমন কোনো টেক্সট পাওয়া যায়নি।"
        }
        return "বর্তমান অ্যাপ: $appName\nস্ক্রিনের বিষয়বস্তু:\n" + items.joinToString(" | ")
    }

    private fun collectReadableLabels(
        node: AccessibilityNodeInfo?,
        out: MutableSet<String>,
        maxItems: Int
    ) {
        if (node == null || out.size >= maxItems) return
        val text = node.text?.toString()?.trim().orEmpty()
        val desc = node.contentDescription?.toString()?.trim().orEmpty()
        val label = when {
            text.isNotEmpty() -> text
            desc.isNotEmpty() -> desc
            else -> ""
        }
        if (label.length in 2..120) {
            out.add(label)
        }
        for (i in 0 until node.childCount) {
            if (out.size >= maxItems) break
            collectReadableLabels(node.getChild(i), out, maxItems)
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
