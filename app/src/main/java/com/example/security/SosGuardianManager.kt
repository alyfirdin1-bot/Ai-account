package com.example.security

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.data.AppStateBus
import com.example.data.AssistantSettingsRepository
import com.example.data.MessageRole
import com.example.device.DeviceController
import com.example.service.PriyaAccessibilityService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private const val TAG = "SosGuardian"

class SosGuardianManager(
    private val context: Context,
    private val settingsRepository: AssistantSettingsRepository,
    private val deviceController: DeviceController,
    private val antiTheftManager: AntiTheftManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    suspend fun matchesSecretSosPhrase(spokenText: String): Boolean {
        val settings = settingsRepository.getCurrentSettings()
        if (!settings.sosEnabled) return false
        val normalized = spokenText.trim().lowercase()
        val configured = settings.sosSecretPhrase.trim().lowercase()
        val variants = listOf(configured, "বাঁচাও প্রিয়া", "বাঁচাও প্রিয়া", "emergency sos", "help me priya")
        return variants.any { it.isNotEmpty() && normalized.contains(it) }
    }

    fun triggerEmergencySos(reason: String = "ভয়েস SOS সক্রিয়") {
        scope.launch {
            val settings = settingsRepository.getCurrentSettings()
            val locationLink = resolveLastLocationMapsLink()
            val locationSuffix = if (locationLink != null) {
                "\nআমার লাইভ লোকেশন: $locationLink"
            } else {
                ""
            }
            val sosMessage = "জরুরি সাহায্য! আমি বিপদে আছি — অনুগ্রহ করে দ্রুত যোগাযোগ করুন। ($reason)$locationSuffix"

            AppStateBus.setSosActiveMessage(sosMessage)
            AppStateBus.appendConversation(MessageRole.TOOL, "SOS ইমার্জেন্সি সক্রিয়!")

            // Flash torch strobe & sound alert
            deviceController.toggleFlashlight(true)
            antiTheftManager.startSiren()

            val contactPhone = settings.sosContactPhone.trim()
            if (contactPhone.isNotEmpty()) {
                // Prefer WhatsApp auto-send with Accessibility if WhatsApp is installed, plus dialer/SMS fallback
                val waIntent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://api.whatsapp.com/send?phone=${normalizeWaPhone(contactPhone)}&text=${Uri.encode(sosMessage)}")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                try {
                    val waPkg = listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { pkg ->
                        context.packageManager.getLaunchIntentForPackage(pkg) != null
                    }
                    if (waPkg != null) {
                        waIntent.setPackage(waPkg)
                        context.startActivity(waIntent)
                        PriyaAccessibilityService.instance?.scheduleAutoSendForPrefilledChat(waPkg, sosMessage)
                    } else {
                        launchSmsComposer(contactPhone, sosMessage)
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "WhatsApp SOS intent failed, falling back to SMS/Call", e)
                    launchSmsComposer(contactPhone, sosMessage)
                }

                // Also place emergency voice call if permission is granted
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE)
                    == PackageManager.PERMISSION_GRANTED
                ) {
                    try {
                        val callIntent = Intent(Intent.ACTION_CALL, Uri.parse("tel:$contactPhone")).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(callIntent)
                    } catch (e: Exception) {
                        Log.w(TAG, "Auto-call failed", e)
                    }
                }
            } else {
                // Share via Android share sheet if no contact saved yet
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, sosMessage)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(Intent.createChooser(share, "SOS লোকেশন পাঠান").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
            }
        }
    }

    fun clearSosBanner() {
        AppStateBus.setSosActiveMessage(null)
        deviceController.toggleFlashlight(false)
        antiTheftManager.silenceSirenOnly()
    }

    private fun launchSmsComposer(phone: String, message: String) {
        try {
            val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$phone")).apply {
                putExtra("sms_body", message)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(smsIntent)
        } catch (e: Exception) {
            Log.e(TAG, "SMS composer failed", e)
        }
    }

    @SuppressLint("MissingPermission")
    fun getBestLastLocation(): Location? {
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) return null

        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = lm.getProviders(true)
        var best: Location? = null
        for (p in providers) {
            val loc = runCatching { lm.getLastKnownLocation(p) }.getOrNull() ?: continue
            if (best == null || loc.accuracy < best.accuracy) {
                best = loc
            }
        }
        return best
    }

    private fun resolveLastLocationMapsLink(): String? {
        val loc = getBestLastLocation() ?: return null
        return "https://maps.google.com/?q=${loc.latitude},${loc.longitude}"
    }

    private fun normalizeWaPhone(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return if (digits.length == 11 && digits.startsWith("01")) "88$digits" else digits
    }
}
