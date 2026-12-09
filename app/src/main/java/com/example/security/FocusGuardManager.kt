package com.example.security

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.Process
import android.speech.tts.TextToSpeech
import android.util.Log
import com.example.data.AppStateBus
import com.example.data.AppUsageStat
import com.example.data.AssistantSettingsRepository
import com.example.device.DeviceController
import java.util.Calendar
import java.util.Locale

private const val TAG = "FocusGuardManager"

class FocusGuardManager(
    private val context: Context,
    private val settingsRepository: AssistantSettingsRepository,
    private val deviceController: DeviceController
) {
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var lastWarnedPkg: String? = null
    private var lastWarnedMs = 0L

    fun hasUsageStatsPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun getTodayUsageMinutes(packageName: String): Int {
        if (hasUsageStatsPermission()) {
            try {
                val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
                val cal = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val start = cal.timeInMillis
                val end = System.currentTimeMillis()
                val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, end)
                val match = stats?.filter { it.packageName == packageName }
                val totalMs = match?.sumOf { it.totalTimeInForeground } ?: 0L
                if (totalMs > 0L) {
                    return (totalMs / 60_000L).toInt()
                }
            } catch (e: Exception) {
                Log.w(TAG, "UsageStats query failed for $packageName", e)
            }
        }
        return AppStateBus.getFallbackMinutesUsed(packageName)
    }

    suspend fun getTopSocialAndLimitedAppStats(): List<AppUsageStat> {
        val limits = settingsRepository.getCurrentUsageLimits().associateBy { it.packageName }
        val installed = deviceController.getInstalledLaunchableApps()
        val socialKeywords = listOf("facebook", "youtube", "instagram", "tiktok", "musically", "messenger", "pubg", "freefire")
        val interesting = installed.filter { app ->
            val pkgLower = app.packageName.lowercase()
            app.packageName in limits || socialKeywords.any { pkgLower.contains(it) }
        }
        return interesting.map { app ->
            AppUsageStat(
                packageName = app.packageName,
                appName = app.appName,
                usedMinutesToday = getTodayUsageMinutes(app.packageName),
                limitMinutes = limits[app.packageName]?.dailyLimitMinutes
            )
        }.sortedByDescending { it.usedMinutesToday }
    }

    suspend fun checkShouldBlockForFocusOrLimit(packageName: String, appLabel: String): String? {
        val settings = settingsRepository.getCurrentSettings()
        val now = System.currentTimeMillis()

        // 1. Active Focus / Study Pomodoro Mode
        if (settings.focusModeEnabled && now < settings.focusEndTimeMillis && packageName in settings.focusBlockedPackages) {
            val minsLeft = ((settings.focusEndTimeMillis - now) / 60_000L).coerceAtLeast(1)
            val reason = "ফোকাস মোড চালু আছে ($minsLeft মিনিট বাকি)"
            speakWarningOnce(packageName, "এখন আপনার ফোকাস মোড চলছে। $appLabel ব্যবহার না করে কাজে মনোযোগ দিন।")
            return reason
        } else if (settings.focusModeEnabled && settings.focusEndTimeMillis > 0L && now >= settings.focusEndTimeMillis) {
            settingsRepository.setFocusSession(enabled = false, endTimeMillis = 0L)
        }

        // 2. Daily App Time Limit Check
        val limit = settingsRepository.getCurrentUsageLimits().firstOrNull { it.packageName == packageName }
        if (limit != null && limit.dailyLimitMinutes > 0) {
            val used = getTodayUsageMinutes(packageName)
            if (used >= limit.dailyLimitMinutes) {
                val reason = "আজ $appLabel-এর দৈনিক সময়সীমা ($used/${limit.dailyLimitMinutes} মি.) শেষ"
                speakWarningOnce(packageName, "আজ $appLabel ব্যবহারের দৈনিক সময়সীমা শেষ হয়ে গেছে। একটু বিরতি নিন।")
                return reason
            }
        }
        return null
    }

    private fun speakWarningOnce(pkg: String, messageBn: String) {
        val now = System.currentTimeMillis()
        if (lastWarnedPkg == pkg && now - lastWarnedMs < 15_000L) return
        lastWarnedPkg = pkg
        lastWarnedMs = now

        if (tts == null) {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    ttsReady = true
                    tts?.language = Locale("bn", "BD")
                    tts?.speak(messageBn, TextToSpeech.QUEUE_FLUSH, null, "focus_warn_${System.currentTimeMillis()}")
                }
            }
        } else if (ttsReady) {
            tts?.speak(messageBn, TextToSpeech.QUEUE_FLUSH, null, "focus_warn_${System.currentTimeMillis()}")
        }
    }
}
