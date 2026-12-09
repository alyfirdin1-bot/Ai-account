package com.example.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.example.data.AppStateBus
import com.example.data.AutoReplyStatus
import com.example.data.CapturedMessage
import com.example.di.PriyaAppGraph
import com.example.finance.FinanceNotificationParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.UUID

private const val TAG = "PriyaNotification"

class PriyaNotificationListenerService : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val supportedApps = mapOf(
        "com.whatsapp" to "WhatsApp",
        "com.whatsapp.w4b" to "WhatsApp Business",
        "com.facebook.orca" to "Messenger",
        "com.facebook.mlite" to "Messenger Lite"
    )

    private val dialerPackages = setOf(
        "com.google.android.dialer",
        "com.android.dialer",
        "com.android.incallui",
        "com.samsung.android.incallui",
        "com.oneplus.dialer",
        "com.coloros.incallui",
        "com.miui.incallui"
    )

    override fun onListenerConnected() {
        super.onListenerConnected()
        AppStateBus.setNotificationAccessConnected(true)
        Log.d(TAG, "NotificationListenerService connected")
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        AppStateBus.setNotificationAccessConnected(false)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val notification = sbn.notification ?: return
        val extras = notification.extras ?: return

        if (notification.category == Notification.CATEGORY_CALL || sbn.packageName in dialerPackages) {
            val callerTitle = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
            val callText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.lowercase().orEmpty()
            val isIncoming = callText.contains("incoming") ||
                callText.contains("ইনকামিং") ||
                callText.contains("calling") ||
                callText.contains("কল") ||
                notification.fullScreenIntent != null
            if (isIncoming && callerTitle.isNotEmpty()) {
                PriyaAppGraph.get(applicationContext).callManager.onDialerNotificationCallerDetected(callerTitle)
            }
            return
        }

        val rawTitle = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val rawBody = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString()?.trim().orEmpty()

        // Auto-track MFS (bKash/Nagad/Rocket/Bank) transactions from notifications
        val parsedFinance = FinanceNotificationParser.parseFromNotification(sbn.packageName, rawTitle, rawBody)
        if (parsedFinance != null) {
            scope.launch {
                val graph = PriyaAppGraph.get(applicationContext)
                if (graph.settingsRepository.getCurrentSettings().financeAutoTrackEnabled) {
                    graph.settingsRepository.addFinanceTransaction(parsedFinance)
                }
            }
        }

        val appLabel = supportedApps[sbn.packageName] ?: return
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val sender = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val messageText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        if (sender.isEmpty() || messageText.isEmpty()) return

        val replyAction = notification.actions?.firstOrNull { action ->
            !action.remoteInputs.isNullOrEmpty()
        }

        val capturedId = UUID.randomUUID().toString()
        val captured = CapturedMessage(
            id = capturedId,
            notificationKey = sbn.key,
            packageName = sbn.packageName,
            appLabel = appLabel,
            sender = sender,
            text = messageText,
            timestampMillis = sbn.postTime,
            hasReplyAction = replyAction != null
        )

        AppStateBus.recordCapturedMessage(captured, replyAction)

        if (replyAction == null) return

        scope.launch {
            val graph = PriyaAppGraph.get(applicationContext)
            val settings = graph.settingsRepository.getCurrentSettings()
            val shouldAutoReply = when (sbn.packageName) {
                "com.whatsapp", "com.whatsapp.w4b" -> settings.autoReplyWhatsApp
                "com.facebook.orca", "com.facebook.mlite" -> settings.autoReplyMessenger
                else -> false
            }

            if (!shouldAutoReply) return@launch

            AppStateBus.updateMessageStatus(capturedId, AutoReplyStatus.AI_DRAFTING)
            try {
                val aiReply = graph.voiceManager.generateAutoReplyDraft(
                    appLabel = appLabel,
                    sender = sender,
                    incomingText = messageText,
                    styleInstruction = settings.autoReplyInstruction
                )
                if (aiReply.isNotBlank()) {
                    graph.deviceController.sendNotificationReplyById(
                        messageId = capturedId,
                        replyBody = aiReply,
                        isAutoReply = true
                    )
                } else {
                    AppStateBus.updateMessageStatus(capturedId, AutoReplyStatus.FAILED)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Auto-reply generation failed", e)
                AppStateBus.updateMessageStatus(capturedId, AutoReplyStatus.FAILED)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
    }
}
