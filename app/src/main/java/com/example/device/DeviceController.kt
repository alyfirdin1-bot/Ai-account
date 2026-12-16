package com.example.device

import android.Manifest
import android.app.NotificationManager
import android.app.RemoteInput
import android.app.SearchManager
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import android.util.Log
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import com.example.data.AppStateBus
import com.example.data.AssistantSettingsRepository
import com.example.data.AutoReplyMediaItem
import com.example.data.AutoReplyMediaType
import com.example.data.AutoReplyStatus
import com.example.data.CapturedMessage
import com.example.data.InstalledAppInfo
import com.example.data.RoutineMacro
import com.example.service.PriyaAccessibilityService

private const val TAG = "DeviceController"

class DeviceController(private val context: Context) {

    private val messagingPackages = setOf(
        "com.whatsapp",
        "com.whatsapp.w4b",
        "com.facebook.orca",
        "com.facebook.mlite",
        "org.telegram.messenger",
        "com.instagram.android"
    )

    private val appAliasMap = mapOf(
        "ইউটিউব" to listOf("youtube"),
        "হোয়াটসঅ্যাপ" to listOf("whatsapp"),
        "হোয়াটসঅ্যাপ" to listOf("whatsapp"),
        "মেসেঞ্জার" to listOf("messenger", "orca"),
        "ফেসবুক" to listOf("facebook"),
        "ক্যামেরা" to listOf("camera"),
        "গ্যালারি" to listOf("gallery", "photos"),
        "ক্রোম" to listOf("chrome"),
        "সেটিংস" to listOf("settings"),
        "ক্যালকুলেটর" to listOf("calculator"),
        "জিমেইল" to listOf("gmail"),
        "ম্যাপ" to listOf("maps"),
        "ফোন" to listOf("phone", "dialer", "contacts"),
        "ক্যালেন্ডার" to listOf("calendar"),
        "ঘড়ি" to listOf("clock"),
        "মিউজিক" to listOf("music", "spotify", "yt music"),
        "ইনস্টাগ্রাম" to listOf("instagram"),
        "টেলিগ্রাম" to listOf("telegram"),
        "প্লে স্টোর" to listOf("play store")
    )

    fun getInstalledLaunchableApps(): List<InstalledAppInfo> {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }

        return resolveInfos
            .asSequence()
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == context.packageName) return@mapNotNull null
                val label = info.loadLabel(pm)?.toString()?.trim().orEmpty()
                if (label.isEmpty()) return@mapNotNull null
                InstalledAppInfo(
                    packageName = pkg,
                    appName = label,
                    isMessaging = pkg in messagingPackages
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.appName.lowercase() }
            .toList()
    }

    fun resolveAppByQuery(query: String): InstalledAppInfo? {
        val cleaned = query.trim().lowercase()
        if (cleaned.isEmpty()) return null
        val apps = getInstalledLaunchableApps()

        // 1. Exact or substring match against installed app labels or package names
        apps.firstOrNull { it.appName.lowercase() == cleaned }?.let { return it }
        apps.firstOrNull { it.appName.lowercase().contains(cleaned) }?.let { return it }
        apps.firstOrNull { it.packageName.lowercase().contains(cleaned) }?.let { return it }

        // 2. Bengali -> English alias mapping
        val aliases = appAliasMap.entries
            .firstOrNull { (bn, _) -> cleaned.contains(bn) }
            ?.value
            ?: emptyList()

        for (alias in aliases) {
            apps.firstOrNull {
                it.appName.lowercase().contains(alias) || it.packageName.lowercase().contains(alias)
            }?.let { return it }
        }
        return null
    }

    fun openApp(appQuery: String): Result<String> {
        val target = resolveAppByQuery(appQuery)
            ?: return Result.failure(IllegalStateException("'$appQuery' অ্যাপটি ফোনে খুঁজে পাওয়া যায়নি।"))

        val launchIntent = context.packageManager.getLaunchIntentForPackage(target.packageName)
            ?: return Result.failure(IllegalStateException("${target.appName} চালু করা যায়নি।"))

        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        context.startActivity(launchIntent)
        return Result.success("${target.appName} ওপেন করা হয়েছে।")
    }

    fun toggleFlashlight(turnOn: Boolean): Result<String> {
        return try {
            val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return Result.failure(IllegalStateException("এই ডিভাইসে ফ্ল্যাশলাইট পাওয়া যায়নি।"))

            cameraManager.setTorchMode(cameraId, turnOn)
            AppStateBus.setFlashlightOn(turnOn)
            val status = if (turnOn) "ফ্ল্যাশলাইট চালু করা হয়েছে।" else "ফ্ল্যাশলাইট বন্ধ করা হয়েছে।"
            Result.success(status)
        } catch (e: Exception) {
            Log.e(TAG, "Flashlight toggle failed", e)
            Result.failure(e)
        }
    }

    fun controlConnectivity(target: String, turnOn: Boolean): Result<String> {
        val normalized = target.trim().lowercase()
        return when {
            normalized.contains("wifi") || normalized.contains("ওয়াইফাই") || normalized.contains("ওয়াইফাই") -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val panelIntent = Intent(Settings.Panel.ACTION_WIFI).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(panelIntent)
                    Result.success("ওয়াইফাই কন্ট্রোল প্যানেল খোলা হয়েছে।")
                } else {
                    @Suppress("DEPRECATION")
                    val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
                    @Suppress("DEPRECATION")
                    wifi.isWifiEnabled = turnOn
                    Result.success(if (turnOn) "ওয়াইফাই চালু হয়েছে।" else "ওয়াইফাই বন্ধ হয়েছে।")
                }
            }

            normalized.contains("bluetooth") || normalized.contains("ব্লুটুথ") -> {
                try {
                    val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
                    val adapter = btManager?.adapter
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU && adapter != null) {
                        val hasBtPerm = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                            ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.BLUETOOTH_CONNECT
                            ) == PackageManager.PERMISSION_GRANTED
                        if (hasBtPerm) {
                            @Suppress("DEPRECATION")
                            val ok = if (turnOn) adapter.enable() else adapter.disable()
                            if (ok) {
                                return Result.success(
                                    if (turnOn) "ব্লুটুথ চালু করা হয়েছে।" else "ব্লুটুথ বন্ধ করা হয়েছে।"
                                )
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Direct BT toggle restricted, opening settings", e)
                }
                val btIntent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(btIntent)
                Result.success("ব্লুটুথ সেটিংস খোলা হয়েছে।")
            }

            else -> Result.failure(IllegalArgumentException("অজানা সেটিংস: $target"))
        }
    }

    fun makePhoneCall(contactOrNumber: String): Result<String> {
        val raw = contactOrNumber.trim()
        if (raw.isEmpty()) {
            return Result.failure(IllegalArgumentException("কল করার জন্য নাম বা নম্বর প্রয়োজন।"))
        }

        val resolvedNumber = if (raw.any { it.isDigit() } && raw.count { it.isDigit() } >= 3) {
            raw.filter { it.isDigit() || it == '+' }
        } else {
            lookupPhoneNumberByName(raw)
        }

        if (resolvedNumber.isNullOrBlank()) {
            val dialIntent = Intent(Intent.ACTION_DIAL).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(dialIntent)
            return Result.failure(
                IllegalStateException("'$raw' নামে কোনো নম্বর পাওয়া যায়নি। ডায়ালার খোলা হয়েছে।")
            )
        }

        val hasCallPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

        val action = if (hasCallPermission) Intent.ACTION_CALL else Intent.ACTION_DIAL
        val intent = Intent(action, Uri.parse("tel:$resolvedNumber")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return if (hasCallPermission) {
            Result.success("$raw ($resolvedNumber) নম্বরে কল করা হচ্ছে।")
        } else {
            Result.success("$raw-এর নম্বর ডায়ালারে তোলা হয়েছে।")
        }
    }

    private fun lookupPhoneNumberByName(nameQuery: String): String? {
        if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_CONTACTS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return null
        }
        val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        val selection = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"
        val args = arrayOf("%$nameQuery%")
        return try {
            context.contentResolver.query(uri, projection, selection, args, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    cursor.getString(1)?.filter { it.isDigit() || it == '+' }
                } else {
                    null
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Contact lookup failed", e)
            null
        }
    }

    fun sendNotificationReplyById(
        messageId: String,
        replyBody: String,
        isAutoReply: Boolean = false
    ): Result<String> {
        val action = AppStateBus.getReplyAction(messageId)
            ?: return Result.failure(IllegalStateException("এই মেসেজে রিপ্লাই অ্যাকশন পাওয়া যায়নি।"))

        val remoteInputs = action.remoteInputs
        if (remoteInputs.isNullOrEmpty()) {
            return Result.failure(IllegalStateException("RemoteInput অনুপলব্ধ।"))
        }

        return try {
            val fillInIntent = Intent()
            val resultsBundle = Bundle()
            for (input in remoteInputs) {
                resultsBundle.putCharSequence(input.resultKey, replyBody)
            }
            RemoteInput.addResultsToIntent(remoteInputs, fillInIntent, resultsBundle)
            action.actionIntent.send(context, 0, fillInIntent)

            AppStateBus.updateMessageStatus(
                messageId = messageId,
                status = if (isAutoReply) AutoReplyStatus.AUTO_REPLIED else AutoReplyStatus.MANUAL_REPLIED,
                replyText = replyBody
            )
            Result.success("রিপ্লাই পাঠানো হয়েছে: $replyBody")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to send RemoteInput reply", e)
            AppStateBus.updateMessageStatus(messageId, AutoReplyStatus.FAILED)
            Result.failure(e)
        }
    }

    fun dispatchGalleryMediaAutoReply(
        capturedId: String?,
        packageName: String,
        sender: String,
        mediaType: AutoReplyMediaType,
        savedPool: List<AutoReplyMediaItem>,
        isAutoReply: Boolean
    ): Result<String> {
        val resolved = GalleryMediaHelper.resolveRandomMediaForAutoReply(context, mediaType, savedPool)
            ?: return Result.failure(
                IllegalStateException(
                    if (mediaType == AutoReplyMediaType.VIDEO) {
                        "গ্যালারির ভল্টে কোনো ভিডিও যোগ করা নেই। 'মেসেজ' ট্যাব থেকে ভিডিও যোগ করুন।"
                    } else {
                        "গ্যালারির ভল্টে কোনো ছবি যোগ করা নেই। 'মেসেজ' ট্যাব থেকে ছবি যোগ করুন।"
                    }
                )
            )

        val targetPkg = when {
            context.packageManager.getLaunchIntentForPackage(packageName) != null -> packageName
            else -> firstInstalledPackage(
                listOf("com.whatsapp", "com.whatsapp.w4b", "com.facebook.orca", "com.facebook.mlite")
            )
        } ?: return Result.failure(IllegalStateException("মেসেঞ্জার বা WhatsApp অ্যাপ খুঁজে পাওয়া যায়নি।"))

        val replyNote = if (mediaType == AutoReplyMediaType.VIDEO) {
            "এই নাও গ্যালারি থেকে একটি ভিডিও পাঠাচ্ছি 🎬 (${resolved.title})"
        } else {
            "এই নাও গ্যালারি থেকে একটি ছবি পাঠাচ্ছি 📸 (${resolved.title})"
        }

        // Send short text confirmation over RemoteInput if available so the sender gets immediate feedback
        if (capturedId != null) {
            runCatching {
                sendNotificationReplyById(
                    messageId = capturedId,
                    replyBody = replyNote,
                    isAutoReply = isAutoReply
                )
            }
        }

        val isWhatsApp = targetPkg == "com.whatsapp" || targetPkg == "com.whatsapp.w4b"
        var hasDirectJid = false
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = resolved.mimeType
            putExtra(Intent.EXTRA_STREAM, resolved.uri)
            putExtra(Intent.EXTRA_TEXT, replyNote)
            setPackage(targetPkg)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        if (isWhatsApp && sender.isNotBlank()) {
            val rawNumber = if (sender.any { it.isDigit() } && sender.count { it.isDigit() } >= 6) {
                sender
            } else {
                lookupPhoneNumberByName(sender)
            }
            val waPhone = normalizePhoneForWhatsApp(rawNumber)
            if (!waPhone.isNullOrEmpty()) {
                shareIntent.putExtra("jid", "$waPhone@s.whatsapp.net")
                hasDirectJid = true
            }
        }

        runCatching {
            context.grantUriPermission(targetPkg, resolved.uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        return try {
            if (shareIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(shareIntent)
                PriyaAccessibilityService.instance?.scheduleAutoSendMediaShare(
                    targetPackage = targetPkg,
                    recipient = sender,
                    hasDirectJid = hasDirectJid
                )
            } else {
                val chooser = Intent.createChooser(shareIntent, "গ্যালারি মিডিয়া পাঠান").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(chooser)
            }

            if (capturedId != null) {
                AppStateBus.updateMessageStatus(
                    messageId = capturedId,
                    status = if (isAutoReply) AutoReplyStatus.AUTO_REPLIED else AutoReplyStatus.MANUAL_REPLIED,
                    replyText = replyNote
                )
            }
            Result.success(replyNote)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to dispatch gallery media auto-reply", e)
            Result.failure(e)
        }
    }

    fun sendMessageToRecipient(
        recipient: String,
        message: String,
        appPreference: String? = null
    ): Result<String> {
        val cleanRecipient = recipient.trim()
        val cleanMessage = message.trim()
        if (cleanMessage.isEmpty()) {
            return Result.failure(IllegalArgumentException("পাঠানোর জন্য কোনো মেসেজ পাওয়া যায়নি।"))
        }

        val acc = PriyaAccessibilityService.instance
        val query = cleanRecipient.lowercase()

        // 1. If user is referring to the currently open chat screen or gave no recipient
        val isCurrentChat = cleanRecipient.isEmpty() ||
            query == "current" ||
            query == "current_chat" ||
            query == "this" ||
            query.contains("এই চ্যাট")
        if (isCurrentChat && acc != null) {
            if (acc.typeAndSendMessageInCurrentScreen(cleanMessage)) {
                return Result.success("বর্তমান চ্যাটে মেসেজ টাইপ করে পাঠানো হয়েছে: \"$cleanMessage\"")
            }
        }

        // 2. If a recent notification from this recipient exists, reply directly via RemoteInput
        if (query.isNotEmpty()) {
            val captured: CapturedMessage? = AppStateBus.capturedMessages.value.firstOrNull { msg ->
                val senderMatch = msg.sender.lowercase().contains(query)
                val appMatch = appPreference.isNullOrBlank() ||
                    msg.appLabel.lowercase().contains(appPreference.lowercase())
                senderMatch && appMatch && msg.hasReplyAction
            }

            if (captured != null) {
                val res = sendNotificationReplyById(captured.id, cleanMessage, isAutoReply = false)
                if (res.isSuccess) {
                    return Result.success("${captured.sender}-কে ${captured.appLabel}-এ মেসেজ পাঠানো হয়েছে: \"$cleanMessage\"")
                }
            }
        }

        // 3. Resolve target messaging package
        val prefLower = appPreference?.trim()?.lowercase().orEmpty()
        val targetPkg = when {
            prefLower.contains("messenger") || prefLower.contains("মেসেঞ্জার") ->
                firstInstalledPackage(listOf("com.facebook.orca", "com.facebook.mlite"))
            prefLower.contains("telegram") || prefLower.contains("টেলিগ্রাম") ->
                firstInstalledPackage(listOf("org.telegram.messenger"))
            prefLower.contains("whatsapp") || prefLower.contains("হোয়াটসঅ্যাপ") || prefLower.contains("হোয়াটসঅ্যাপ") ->
                firstInstalledPackage(listOf("com.whatsapp", "com.whatsapp.w4b"))
            prefLower.isNotEmpty() ->
                resolveAppByQuery(appPreference!!)?.packageName
            else ->
                firstInstalledPackage(listOf("com.whatsapp", "com.whatsapp.w4b", "com.facebook.orca"))
        }

        val isWhatsApp = targetPkg == "com.whatsapp" || targetPkg == "com.whatsapp.w4b"

        // 4. WhatsApp direct deep-link by phone/contact + automatic Send tap via Accessibility
        if (isWhatsApp && cleanRecipient.isNotEmpty()) {
            val rawNumber = if (cleanRecipient.any { it.isDigit() } && cleanRecipient.count { it.isDigit() } >= 6) {
                cleanRecipient
            } else {
                lookupPhoneNumberByName(cleanRecipient)
            }
            val waPhone = normalizePhoneForWhatsApp(rawNumber)
            if (!waPhone.isNullOrEmpty()) {
                return try {
                    val waIntent = Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://api.whatsapp.com/send?phone=$waPhone&text=${Uri.encode(cleanMessage)}")
                    ).apply {
                        setPackage(targetPkg)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(waIntent)
                    if (acc != null) {
                        acc.scheduleAutoSendForPrefilledChat(targetPkg!!, cleanMessage)
                        Result.success("$cleanRecipient-কে WhatsApp-এ মেসেজ টাইপ ও সেন্ড করা হচ্ছে: \"$cleanMessage\"")
                    } else {
                        Result.success("$cleanRecipient-এর WhatsApp চ্যাটে মেসেজ লেখা হয়েছে (অটো-সেন্ডের জন্য Accessibility চালু করুন)।")
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "WhatsApp deep-link failed, falling back to in-app search", e)
                    launchMessagingAppWithAutomation(targetPkg, cleanRecipient, cleanMessage, acc)
                }
            }
        }

        // 5. Open Messenger / WhatsApp / Telegram / any messaging app, search contact, type & send
        if (targetPkg != null) {
            return launchMessagingAppWithAutomation(targetPkg, cleanRecipient, cleanMessage, acc)
        }

        // 6. Final fallback: Android Share sheet
        return try {
            val genericIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, cleanMessage)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(genericIntent, "মেসেজ পাঠান").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            Result.success("মেসেজ পাঠানোর শেয়ার শিট খোলা হয়েছে।")
        } catch (e: Exception) {
            Log.e(TAG, "Fallback send message failed", e)
            Result.failure(e)
        }
    }

    private fun launchMessagingAppWithAutomation(
        targetPkg: String,
        recipient: String,
        message: String,
        acc: PriyaAccessibilityService?
    ): Result<String> {
        return try {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(targetPkg)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                context.startActivity(launchIntent)
                if (acc != null) {
                    acc.scheduleOpenSearchTypeAndSend(targetPkg, recipient, message)
                    Result.success("$recipient-কে মেসেজ টাইপ করে সেন্ড করা হচ্ছে: \"$message\"")
                } else {
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, message)
                        setPackage(targetPkg)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    if (sendIntent.resolveActivity(context.packageManager) != null) {
                        context.startActivity(sendIntent)
                    }
                    Result.success("অ্যাপ খোলা হয়েছে। সরাসরি টাইপ ও সেন্ড করতে Accessibility চালু করুন।")
                }
            } else {
                Result.failure(IllegalStateException("নির্বাচিত মেসেজিং অ্যাপটি চালু করা যায়নি।"))
            }
        } catch (e: Exception) {
            Log.e(TAG, "Automated messaging launch failed", e)
            Result.failure(e)
        }
    }

    private fun firstInstalledPackage(candidates: List<String>): String? {
        return candidates.firstOrNull { pkg ->
            context.packageManager.getLaunchIntentForPackage(pkg) != null
        }
    }

    private fun normalizePhoneForWhatsApp(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val digits = raw.filter { it.isDigit() }
        if (digits.length < 7) return null
        return when {
            digits.length == 11 && digits.startsWith("01") -> "88$digits"
            else -> digits
        }
    }

    fun searchAnywhere(query: String, targetApp: String? = null): Result<String> {
        val q = query.trim()
        if (q.isEmpty()) {
            return Result.failure(IllegalArgumentException("সার্চ করার জন্য কিছু লিখতে বা বলতে হবে।"))
        }
        val target = targetApp?.trim()?.lowercase().orEmpty()

        return try {
            when {
                target.contains("current") || target.contains("screen") || target.contains("এই অ্যাপ") -> {
                    val acc = PriyaAccessibilityService.instance
                    if (acc != null && acc.typeTextIntoScreen(q, fieldHint = "search", submitSearch = true)) {
                        Result.success("বর্তমান অ্যাপে '$q' সার্চ করা হয়েছে।")
                    } else {
                        openWebSearch(q)
                    }
                }

                target.contains("youtube") || target.contains("ইউটিউব") -> {
                    val ytIntent = Intent(Intent.ACTION_SEARCH).apply {
                        setPackage("com.google.android.youtube")
                        putExtra("query", q)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    if (ytIntent.resolveActivity(context.packageManager) != null) {
                        context.startActivity(ytIntent)
                        Result.success("ইউটিউবে '$q' সার্চ করা হয়েছে।")
                    } else {
                        val webYt = Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(q)}")
                        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                        context.startActivity(webYt)
                        Result.success("ইউটিউবে '$q' সার্চ খোলা হয়েছে।")
                    }
                }

                target.contains("play") || target.contains("প্লে স্টোর") -> {
                    val playIntent = Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("market://search?q=${Uri.encode(q)}&c=apps")
                    ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                    context.startActivity(playIntent)
                    Result.success("প্লে স্টোরে '$q' সার্চ করা হয়েছে।")
                }

                target.contains("map") || target.contains("ম্যাপ") -> {
                    val mapIntent = Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("geo:0,0?q=${Uri.encode(q)}")
                    ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                    context.startActivity(mapIntent)
                    Result.success("গুগল ম্যাপে '$q' খোঁজা হচ্ছে।")
                }

                target.contains("music") || target.contains("song") || target.contains("গান") -> {
                    val musicIntent = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
                        putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
                        putExtra(SearchManager.QUERY, q)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    if (musicIntent.resolveActivity(context.packageManager) != null) {
                        context.startActivity(musicIntent)
                        Result.success("মিউজিক অ্যাপে '$q' সার্চ করা হয়েছে।")
                    } else {
                        searchAnywhere(q, "youtube")
                    }
                }

                target.isNotEmpty() && !target.contains("google") && !target.contains("গুগল") &&
                    !target.contains("chrome") && !target.contains("ক্রোম") && !target.contains("web") -> {
                    // Open requested app first, then attempt accessibility search or fall back to web search
                    val opened = openApp(target)
                    if (opened.isSuccess) {
                        val acc = PriyaAccessibilityService.instance
                        if (acc != null) {
                            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                                acc.typeTextIntoScreen(q, fieldHint = "search", submitSearch = true)
                            }, 900L)
                            Result.success("$targetApp খুলে '$q' সার্চ করা হচ্ছে।")
                        } else {
                            Result.success("$targetApp খোলা হয়েছে। স্ক্রিনে সার্চ করতে Accessibility চালু রাখুন।")
                        }
                    } else {
                        openWebSearch(q)
                    }
                }

                else -> openWebSearch(q)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Search failed for $q in $targetApp", e)
            openWebSearch(q)
        }
    }

    private fun openWebSearch(query: String): Result<String> {
        return try {
            val webIntent = Intent(Intent.ACTION_WEB_SEARCH).apply {
                putExtra(SearchManager.QUERY, query)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (webIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(webIntent)
            } else {
                val browserIntent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://www.google.com/search?q=${Uri.encode(query)}")
                ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                context.startActivity(browserIntent)
            }
            Result.success("গুগলে '$query' সার্চ করা হয়েছে।")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun controlMediaOrVolume(action: String): Result<String> {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val normalized = action.trim().lowercase()
        return try {
            when (normalized) {
                "volume_up", "increase_volume" -> {
                    audioManager.adjustStreamVolume(
                        AudioManager.STREAM_MUSIC,
                        AudioManager.ADJUST_RAISE,
                        AudioManager.FLAG_SHOW_UI
                    )
                    Result.success("ভলিউম বাড়ানো হয়েছে।")
                }

                "volume_down", "decrease_volume" -> {
                    audioManager.adjustStreamVolume(
                        AudioManager.STREAM_MUSIC,
                        AudioManager.ADJUST_LOWER,
                        AudioManager.FLAG_SHOW_UI
                    )
                    Result.success("ভলিউম কমানো হয়েছে।")
                }

                "mute" -> {
                    audioManager.adjustStreamVolume(
                        AudioManager.STREAM_MUSIC,
                        AudioManager.ADJUST_MUTE,
                        AudioManager.FLAG_SHOW_UI
                    )
                    Result.success("সাউন্ড মিউট করা হয়েছে।")
                }

                "unmute" -> {
                    audioManager.adjustStreamVolume(
                        AudioManager.STREAM_MUSIC,
                        AudioManager.ADJUST_UNMUTE,
                        AudioManager.FLAG_SHOW_UI
                    )
                    Result.success("সাউন্ড আনমিউট করা হয়েছে।")
                }

                "play_pause", "play", "pause" -> {
                    dispatchMediaKey(audioManager, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                    Result.success("মিডিয়া প্লে/পজ করা হয়েছে।")
                }

                "next", "next_track" -> {
                    dispatchMediaKey(audioManager, KeyEvent.KEYCODE_MEDIA_NEXT)
                    Result.success("পরবর্তী মিডিয়াতে যাওয়া হয়েছে।")
                }

                "previous", "previous_track" -> {
                    dispatchMediaKey(audioManager, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
                    Result.success("আগের মিডিয়াতে ফেরা হয়েছে।")
                }

                else -> Result.failure(IllegalArgumentException("অজানা মিডিয়া/ভলিউম অ্যাকশন: $action"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun dispatchMediaKey(audioManager: AudioManager, keyCode: Int) {
        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }

    fun setAlarmOrTimer(
        type: String,
        hour: Int? = null,
        minute: Int? = null,
        seconds: Int? = null,
        label: String? = null
    ): Result<String> {
        return try {
            if (type.lowercase().contains("timer")) {
                val secs = (seconds ?: 60).coerceAtLeast(1)
                val timerIntent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                    putExtra(AlarmClock.EXTRA_LENGTH, secs)
                    if (!label.isNullOrBlank()) putExtra(AlarmClock.EXTRA_MESSAGE, label)
                    putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(timerIntent)
                Result.success("$secs সেকেন্ডের টাইমার সেট করা হয়েছে।")
            } else {
                val h = (hour ?: 7).coerceIn(0, 23)
                val m = (minute ?: 0).coerceIn(0, 59)
                val alarmIntent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                    putExtra(AlarmClock.EXTRA_HOUR, h)
                    putExtra(AlarmClock.EXTRA_MINUTES, m)
                    if (!label.isNullOrBlank()) putExtra(AlarmClock.EXTRA_MESSAGE, label)
                    putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(alarmIntent)
                Result.success(String.format("%02d:%02d-এ অ্যালার্ম সেট করা হয়েছে।", h, m))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun runRoutineMacro(
        macroKey: String,
        settingsRepo: AssistantSettingsRepository
    ): Result<String> {
        val key = macroKey.trim().lowercase()
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val hasDndPolicy = Build.VERSION.SDK_INT < Build.VERSION_CODES.M ||
            nm.isNotificationPolicyAccessGranted

        fun trySetRinger(mode: Int): Boolean {
            return try {
                if (mode == AudioManager.RINGER_MODE_SILENT && !hasDndPolicy) {
                    audioManager.ringerMode = AudioManager.RINGER_MODE_VIBRATE
                    false
                } else {
                    audioManager.ringerMode = mode
                    true
                }
            } catch (_: Exception) {
                false
            }
        }

        return when {
            key.contains("office") || key.contains("অফিস") -> {
                trySetRinger(AudioManager.RINGER_MODE_VIBRATE)
                toggleFlashlight(false)
                settingsRepo.setAutoReplyWhatsApp(true)
                settingsRepo.setAutoReplyMessenger(true)
                Result.success("অফিস মোড চালু: ফোন ভাইব্রেট, ফ্ল্যাশলাইট অফ এবং WhatsApp ও Messenger অটো-রিপ্লাই অন করা হয়েছে।")
            }

            key.contains("night") || key.contains("নাইট") || key.contains("ঘুম") -> {
                val exactSilent = trySetRinger(AudioManager.RINGER_MODE_SILENT)
                toggleFlashlight(false)
                settingsRepo.setAutoReplyWhatsApp(true)
                val suffix = if (exactSilent) "সাইলেন্ট মোড" else "ভাইব্রেট মোড"
                Result.success("নাইট মোড চালু: $suffix, ফ্ল্যাশলাইট অফ ও WhatsApp অটো-রিপ্লাই অন করা হয়েছে।")
            }

            key.contains("driving") || key.contains("ড্রাইভিং") || key.contains("গাড়ি") -> {
                trySetRinger(AudioManager.RINGER_MODE_NORMAL)
                settingsRepo.setCallerIdAnnounceEnabled(true)
                settingsRepo.setAutoReplyWhatsApp(true)
                settingsRepo.setAutoReplyMessenger(true)
                Result.success("ড্রাইভিং মোড চালু: ভয়েস কলার আইডি ঘোষণা অন, রিংগার নরমাল এবং অটো-রিপ্লাই চালু করা হয়েছে।")
            }

            key.contains("meeting") || key.contains("মিটিং") -> {
                val exactSilent = trySetRinger(AudioManager.RINGER_MODE_SILENT)
                toggleFlashlight(false)
                settingsRepo.setAutoReplyWhatsApp(true)
                settingsRepo.setAutoReplyMessenger(true)
                val suffix = if (exactSilent) "সাইলেন্ট" else "ভাইব্রেট"
                Result.success("মিটিং মোড চালু: ফোন $suffix ও সব মেসেজিং অটো-রিপ্লাই অন করা হয়েছে।")
            }

            else -> Result.failure(IllegalArgumentException("অজানা রুটিন মোড: $macroKey"))
        }
    }

    companion object {
        val builtInRoutines = listOf(
            RoutineMacro(
                id = "office",
                nameBn = "অফিস মোড",
                key = "office",
                descriptionBn = "ভাইব্রেট + ফ্ল্যাশ অফ + অটো-রিপ্লাই অন"
            ),
            RoutineMacro(
                id = "night",
                nameBn = "নাইট মোড",
                key = "night",
                descriptionBn = "সাইলেন্ট + ফ্ল্যাশ অফ + WhatsApp রিপ্লাই"
            ),
            RoutineMacro(
                id = "driving",
                nameBn = "ড্রাইভিং মোড",
                key = "driving",
                descriptionBn = "কলার নাম ঘোষণা + অটো-রিপ্লাই অন"
            ),
            RoutineMacro(
                id = "meeting",
                nameBn = "মিটিং মোড",
                key = "meeting",
                descriptionBn = "সাইলেন্ট + সব অটো-রিপ্লাই অন"
            )
        )
    }
}
