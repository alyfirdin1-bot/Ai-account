package com.example.service

import android.app.Notification
import android.app.Person
import android.os.Build
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.example.data.AppStateBus
import com.example.data.AutoReplyMediaType
import com.example.data.AutoReplyStatus
import com.example.data.CapturedMessage
import com.example.data.MessageRole
import com.example.data.WorkflowTriggerType
import com.example.device.GalleryMediaHelper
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
    private val dedupeLock = Any()
    private val recentHandledMessages = LinkedHashMap<String, Long>()
    private val recentSentReplies = LinkedHashMap<String, Long>()

    private val supportedApps = mapOf(
        "com.whatsapp" to "WhatsApp",
        "com.whatsapp.w4b" to "WhatsApp Business",
        "com.facebook.orca" to "Messenger",
        "com.facebook.mlite" to "Messenger Lite"
    )

    private val dialerPackages = setOf(
        "com.google.android.dialer",
        "com.android.dialer",
        "com.android.phone",
        "com.android.incallui",
        "com.samsung.android.incallui",
        "com.oneplus.dialer",
        "com.coloros.incallui",
        "com.miui.incallui",
        "com.xiaomi.incallui"
    )

    private val ignoredSystemPhrases = listOf(
        "checking for new messages",
        "new messages",
        "unread messages",
        "typing...",
        "is typing",
        "tap for more info",
        "chat heads active",
        "নতুন মেসেজ চেক",
        "টাইপ করছে"
    )

    override fun onListenerConnected() {
        super.onListenerConnected()
        AppStateBus.setNotificationAccessConnected(true)
        PriyaAppGraph.get(applicationContext).speechAnnouncer.warmup()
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
            val callText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
            val callSubText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()
            val lowerText = callText.lowercase()
            val isIncoming = lowerText.contains("incoming") ||
                lowerText.contains("ইনকামিং") ||
                lowerText.contains("calling") ||
                lowerText.contains("কল") ||
                notification.fullScreenIntent != null
            if (isIncoming && (callerTitle.isNotEmpty() || callText.isNotEmpty())) {
                PriyaAppGraph.get(applicationContext).callManager
                    .onDialerNotificationCallerDetected(callerTitle, callText, callSubText)
            }
            return
        }

        val rawTitle = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val rawBody = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString()?.trim().orEmpty()
        val isOngoingOrSummary = (notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0 ||
            (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0
        val isOwnApp = sbn.packageName == packageName

        // Auto-track MFS (bKash/Nagad/Rocket/Bank) transactions from notifications & trigger finance workflows
        val parsedFinance = FinanceNotificationParser.parseFromNotification(sbn.packageName, rawTitle, rawBody)
        if (parsedFinance != null && !isOwnApp) {
            scope.launch {
                val graph = PriyaAppGraph.get(applicationContext)
                if (graph.settingsRepository.getCurrentSettings().financeAutoTrackEnabled) {
                    graph.settingsRepository.addFinanceTransaction(parsedFinance)
                }
                graph.advancedSystemsEngine.evaluateMatchingWorkflows(
                    triggerType = WorkflowTriggerType.FINANCE_ALERT,
                    inputText = "$rawTitle — $rawBody",
                    senderLabel = parsedFinance.provider
                )
            }
        }

        // Real-Time Scam & Phishing Shield across SMS, messaging, and general notifications
        val combinedSignalText = "$rawTitle $rawBody".trim()
        if (!isOwnApp && !isOngoingOrSummary && combinedSignalText.length >= 10) {
            val engine = PriyaAppGraph.get(applicationContext).advancedSystemsEngine
            if (engine.hasSuspiciousScamSignals(combinedSignalText)) {
                scope.launch {
                    val graph = PriyaAppGraph.get(applicationContext)
                    if (graph.settingsRepository.getCurrentSettings().scamShieldEnabled) {
                        graph.advancedSystemsEngine.analyzeForScamAndPhishing(
                            sourceApp = supportedApps[sbn.packageName] ?: sbn.packageName.substringAfterLast('.'),
                            sender = rawTitle.ifBlank { "অজানা প্রেরক" },
                            text = combinedSignalText,
                            saveEvenIfSafe = false,
                            alertUserIfRisky = true
                        )
                    }
                }
            }
        }

        val appLabel = supportedApps[sbn.packageName] ?: return
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return
        if ((notification.flags and Notification.FLAG_ONGOING_EVENT) != 0) return

        val (sender, messageText, threadLines) = extractSenderAndThread(extras) ?: return
        if (isIgnoredSystemOrSelfMessage(sender, messageText, extras)) return

        // Deduplicate rapid notification updates and ignore our own echoed RemoteInput replies
        val now = System.currentTimeMillis()
        synchronized(dedupeLock) {
            pruneOldEntries(recentHandledMessages, now, 45_000L)
            pruneOldEntries(recentSentReplies, now, 60_000L)

            val echoKey = "${sbn.packageName}|${messageText.lowercase()}"
            if (recentSentReplies.containsKey(echoKey)) {
                return
            }

            val dedupeKey = "${sbn.packageName}|${sender.lowercase()}|${messageText.lowercase()}"
            if (recentHandledMessages.containsKey(dedupeKey)) {
                return
            }
            recentHandledMessages[dedupeKey] = now
        }

        val replyAction = notification.actions?.firstOrNull { action ->
            !action.remoteInputs.isNullOrEmpty()
        }

        val capturedId = UUID.randomUUID().toString()

        scope.launch {
            val graph = PriyaAppGraph.get(applicationContext)
            val settings = graph.settingsRepository.getCurrentSettings()
            val matchedProfile = graph.voiceManager.findMatchingContactProfile(sender)

            val captured = CapturedMessage(
                id = capturedId,
                notificationKey = sbn.key,
                packageName = sbn.packageName,
                appLabel = appLabel,
                sender = sender,
                text = messageText,
                timestampMillis = sbn.postTime,
                hasReplyAction = replyAction != null,
                threadContext = threadLines,
                matchedRelationLabel = matchedProfile?.relation?.labelBn
            )
            AppStateBus.recordCapturedMessage(captured, replyAction)

            graph.advancedSystemsEngine.evaluateMatchingWorkflows(
                triggerType = WorkflowTriggerType.INCOMING_MESSAGE,
                inputText = messageText,
                senderLabel = "$sender ($appLabel)"
            )

            if (settings.autoSpeakIncomingMessages) {
                graph.speechAnnouncer.speak("$appLabel-এ $sender মেসেজ দিয়েছে: $messageText")
            }

            val appAutoEnabled = when (sbn.packageName) {
                "com.whatsapp", "com.whatsapp.w4b" -> settings.autoReplyWhatsApp
                "com.facebook.orca", "com.facebook.mlite" -> settings.autoReplyMessenger
                else -> false
            }
            val contactAllowsAuto = matchedProfile?.autoReplyAllowed ?: true

            if (!appAutoEnabled || !contactAllowsAuto) {
                if (settings.autoSpeakIncomingMessages) {
                    AppStateBus.appendConversation(
                        MessageRole.PRIYA,
                        "$appLabel ($sender): \"$messageText\""
                    )
                }
                return@launch
            }

            AppStateBus.updateMessageStatus(capturedId, AutoReplyStatus.AI_DRAFTING)
            try {
                val requestedMediaType = GalleryMediaHelper.detectRequestedMediaType(messageText)
                val shouldHandleMedia = when (requestedMediaType) {
                    AutoReplyMediaType.VIDEO -> settings.autoSendGalleryVideoOnRequest
                    AutoReplyMediaType.PHOTO -> settings.autoSendGalleryPhotoOnRequest
                    null -> false
                }

                if (shouldHandleMedia && requestedMediaType != null) {
                    val mediaPool = graph.settingsRepository.getCurrentAutoReplyMediaPool()
                    val mediaResult = graph.deviceController.dispatchGalleryMediaAutoReply(
                        capturedId = capturedId,
                        packageName = sbn.packageName,
                        sender = sender,
                        mediaType = requestedMediaType,
                        savedPool = mediaPool,
                        isAutoReply = true
                    )
                    if (mediaResult.isSuccess) {
                        val sentDesc = mediaResult.getOrNull().orEmpty()
                        synchronized(dedupeLock) {
                            if (sentDesc.isNotBlank()) {
                                recentSentReplies["${sbn.packageName}|${sentDesc.lowercase()}"] = System.currentTimeMillis()
                            }
                        }
                        AppStateBus.appendConversation(
                            MessageRole.PRIYA,
                            "$appLabel ($sender): \"$messageText\"\nঅটো গ্যালারি মিডিয়া: $sentDesc"
                        )
                        if (settings.autoSpeakIncomingMessages) {
                            val spokenKind = if (requestedMediaType == AutoReplyMediaType.VIDEO) "ভিডিও" else "ছবি"
                            graph.speechAnnouncer.speak("$sender-কে গ্যালারি থেকে একটি $spokenKind পাঠানো হচ্ছে।")
                        }
                        return@launch
                    }
                }

                val aiReply = graph.voiceManager.generateAutoReplyDraft(
                    appLabel = appLabel,
                    sender = sender,
                    incomingText = messageText,
                    styleInstruction = settings.autoReplyInstruction,
                    threadContext = threadLines,
                    matchedProfile = matchedProfile
                )
                if (aiReply.isNotBlank()) {
                    synchronized(dedupeLock) {
                        recentSentReplies["${sbn.packageName}|${aiReply.lowercase()}"] = System.currentTimeMillis()
                    }
                    var sentOk = false
                    if (replyAction != null) {
                        val sendResult = graph.deviceController.sendNotificationReplyById(
                            messageId = capturedId,
                            replyBody = aiReply,
                            isAutoReply = true
                        )
                        sentOk = sendResult.isSuccess
                    }

                    if (sentOk) {
                        AppStateBus.appendConversation(
                            MessageRole.PRIYA,
                            "$appLabel ($sender): \"$messageText\"\nঅটো-রিপ্লাই: \"$aiReply\""
                        )
                        if (settings.autoSpeakIncomingMessages) {
                            graph.speechAnnouncer.speak("অটো রিপ্লাই পাঠানো হয়েছে: $aiReply")
                        }
                    } else if (settings.autoSpeakIncomingMessages) {
                        graph.speechAnnouncer.speak("রিপ্লাই পাঠানো যায়নি। অ্যাক্সেসিবিলিটি পারমিশন চেক করুন।")
                    }
                } else {
                    AppStateBus.updateMessageStatus(capturedId, AutoReplyStatus.FAILED)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Auto-reply generation failed", e)
                AppStateBus.updateMessageStatus(capturedId, AutoReplyStatus.FAILED)
            }
        }
    }

    private fun extractSenderAndThread(extras: Bundle): Triple<String, String, List<String>>? {
        val convTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.trim()
        val fallbackTitle = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()

        @Suppress("DEPRECATION")
        val rawMessages = extras.getParcelableArray(Notification.EXTRA_MESSAGES)
        if (!rawMessages.isNullOrEmpty()) {
            val bundles = rawMessages.mapNotNull { it as? Bundle }
            val threadLines = bundles.takeLast(6).mapNotNull { b ->
                val text = b.getCharSequence("text")?.toString()?.trim().orEmpty()
                if (text.isEmpty()) return@mapNotNull null
                val who = extractBundleSender(b) ?: convTitle ?: fallbackTitle
                if (who.isNotEmpty()) "$who: $text" else text
            }
            val lastBundle = bundles.lastOrNull()
            if (lastBundle != null) {
                val msgText = lastBundle.getCharSequence("text")?.toString()?.trim().orEmpty()
                val msgSender = extractBundleSender(lastBundle)
                    ?: convTitle
                    ?: fallbackTitle
                if (msgSender.isNotEmpty() && msgText.isNotEmpty()) {
                    return Triple(msgSender, msgText, threadLines)
                }
            }
        }

        val sender = fallbackTitle
        val body = (extras.getCharSequence(Notification.EXTRA_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_BIG_TEXT))?.toString()?.trim().orEmpty()
        if (sender.isEmpty() || body.isEmpty()) return null
        return Triple(sender, body, listOf("$sender: $body"))
    }

    private fun extractBundleSender(bundle: Bundle): String? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            @Suppress("DEPRECATION")
            val person = bundle.getParcelable<Person>("sender_person")
            val name = person?.name?.toString()?.trim()
            if (!name.isNullOrEmpty()) return name
        }
        return bundle.getCharSequence("sender")?.toString()?.trim()?.takeIf { it.isNotEmpty() }
    }

    private fun isIgnoredSystemOrSelfMessage(sender: String, body: String, extras: Bundle): Boolean {
        val lowerSender = sender.lowercase()
        val lowerBody = body.lowercase()
        if (lowerSender == "you" || lowerSender == "me" || lowerSender == "আপনি") return true

        val selfName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            @Suppress("DEPRECATION")
            extras.getParcelable<Person>(Notification.EXTRA_MESSAGING_PERSON)?.name?.toString()?.trim()
        } else {
            extras.getCharSequence(Notification.EXTRA_SELF_DISPLAY_NAME)?.toString()?.trim()
        }
        if (!selfName.isNullOrBlank() && sender.equals(selfName, ignoreCase = true)) {
            return true
        }

        return ignoredSystemPhrases.any { phrase ->
            lowerBody.contains(phrase) || lowerSender.contains("whatsapp") && lowerBody.contains("messages")
        }
    }

    private fun pruneOldEntries(map: LinkedHashMap<String, Long>, now: Long, ttlMs: Long) {
        val it = map.entries.iterator()
        while (it.hasNext()) {
            if (now - it.next().value > ttlMs) {
                it.remove()
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
    }
}
