package com.example.remote

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.os.Bundle
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo
import com.example.service.PriyaAccessibilityService

private const val TAG = "RemoteControlExec"

object RemoteControlExecutor {

    fun executeCommand(service: AccessibilityService, action: String, x: Float, y: Float, extraText: String?) {
        val dm = service.resources.displayMetrics
        val screenW = dm.widthPixels.toFloat()
        val screenH = dm.heightPixels.toFloat()

        when (action) {
            "TAP" -> {
                val absX = x * screenW
                val absY = y * screenH
                val path = Path().apply { moveTo(absX, absY) }
                val stroke = GestureDescription.StrokeDescription(path, 0L, 80L)
                val gesture = GestureDescription.Builder().addStroke(stroke).build()
                service.dispatchGesture(gesture, null, null)
                Log.d(TAG, "Remote TAP at ($absX, $absY)")
            }
            "SWIPE" -> {
                // x and y represent start, extraText (if formatted as "endX,endY") can represent end
                val startX = x * screenW
                val startY = y * screenH
                val parts = extraText?.split(",")
                val endX = parts?.getOrNull(0)?.toFloatOrNull()?.let { it * screenW } ?: (startX)
                val endY = parts?.getOrNull(1)?.toFloatOrNull()?.let { it * screenH } ?: (startY - 300f)

                val path = Path().apply {
                    moveTo(startX, startY)
                    lineTo(endX, endY)
                }
                val stroke = GestureDescription.StrokeDescription(path, 0L, 250L)
                val gesture = GestureDescription.Builder().addStroke(stroke).build()
                service.dispatchGesture(gesture, null, null)
                Log.d(TAG, "Remote SWIPE from ($startX, $startY) to ($endX, $endY)")
            }
            "BACK" -> {
                service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
            }
            "HOME" -> {
                service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
            }
            "RECENTS" -> {
                service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_RECENTS)
            }
            "TYPE" -> {
                if (!extraText.isNullOrBlank()) {
                    typeTextIntoActiveField(service, extraText)
                }
            }
            else -> {
                Log.w(TAG, "Unknown remote action: $action")
            }
        }
    }

    private fun typeTextIntoActiveField(service: AccessibilityService, text: String) {
        val root = service.rootInActiveWindow ?: return
        val targetNode = findEditableNode(root) ?: return
        targetNode.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        targetNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        targetNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    private fun findEditableNode(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        val editables = mutableListOf<AccessibilityNodeInfo>()
        collectEditables(node, editables)
        return editables.firstOrNull { it.isFocused } ?: editables.firstOrNull()
    }

    private fun collectEditables(node: AccessibilityNodeInfo?, out: MutableList<AccessibilityNodeInfo>) {
        if (node == null) return
        if (node.isEditable || node.className?.toString()?.contains("EditText", true) == true) {
            out.add(node)
        }
        for (i in 0 until node.childCount) {
            collectEditables(node.getChild(i), out)
        }
    }
}
