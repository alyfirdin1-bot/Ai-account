package com.example.automation

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.data.AppStateBus
import com.example.data.AssistantSettingsRepository
import com.example.data.MessageRole
import com.example.data.SmartRule
import com.example.device.DeviceController
import com.example.security.SosGuardianManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "SmartAutomation"

class SmartAutomationManager(
    private val context: Context,
    private val settingsRepository: AssistantSettingsRepository,
    private val deviceController: DeviceController,
    private val sosGuardianManager: SosGuardianManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val lastRuleTriggeredAt = ConcurrentHashMap<String, Long>()
    private var callbackRegistered = false

    private val wifiCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            checkAndRunSmartRules()
        }
    }

    fun startMonitoring() {
        if (callbackRegistered) return
        try {
            val request = NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .build()
            connectivityManager.registerNetworkCallback(request, wifiCallback)
            callbackRegistered = true
        } catch (e: Exception) {
            Log.w(TAG, "Failed registering Wi-Fi callback", e)
        }
    }

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    fun getCurrentWifiSsid(): String? {
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!hasFine) return null
        return try {
            val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val raw = wifi.connectionInfo?.ssid.orEmpty().trim('"')
            if (raw.isBlank() || raw == "<unknown ssid>") null else raw
        } catch (_: Exception) {
            null
        }
    }

    fun checkAndRunSmartRules(onRuleTriggered: ((String) -> Unit)? = null) {
        scope.launch {
            val rules = settingsRepository.getCurrentSmartRules().filter { it.enabled }
            if (rules.isEmpty()) return@launch

            val currentSsid = getCurrentWifiSsid()?.lowercase()
            val currentLoc = sosGuardianManager.getBestLastLocation()
            val now = System.currentTimeMillis()

            for (rule in rules) {
                val lastRun = lastRuleTriggeredAt[rule.id] ?: 0L
                if (now - lastRun < 5 * 60_000L) continue // 5-min cooldown

                val matched = when (rule.triggerType.uppercase()) {
                    "WIFI" -> !currentSsid.isNullOrBlank() &&
                        rule.wifiSsid.isNotBlank() &&
                        currentSsid.contains(rule.wifiSsid.trim().lowercase())

                    "LOCATION" -> if (currentLoc != null && (rule.latitude != 0.0 || rule.longitude != 0.0)) {
                        val results = FloatArray(1)
                        Location.distanceBetween(
                            currentLoc.latitude,
                            currentLoc.longitude,
                            rule.latitude,
                            rule.longitude,
                            results
                        )
                        results[0] <= rule.radiusMeters
                    } else false

                    else -> false
                }

                if (matched) {
                    lastRuleTriggeredAt[rule.id] = now
                    val res = deviceController.runRoutineMacro(rule.routineKey, settingsRepository)
                    val msg = "অটো-রুটিন '${rule.nameBn}' চালু হয়েছে: ${res.getOrDefault("সম্পন্ন")}"
                    AppStateBus.appendConversation(MessageRole.TOOL, msg)
                    onRuleTriggered?.invoke(msg)
                }
            }
        }
    }

    fun buildLocationRuleForCurrentSpot(nameBn: String, routineKey: String, radiusMeters: Int = 150): SmartRule? {
        val loc = sosGuardianManager.getBestLastLocation() ?: return null
        return SmartRule(
            id = java.util.UUID.randomUUID().toString(),
            nameBn = nameBn.trim().ifEmpty { "লোকেশন জোন" },
            triggerType = "LOCATION",
            latitude = loc.latitude,
            longitude = loc.longitude,
            radiusMeters = radiusMeters,
            routineKey = routineKey,
            enabled = true
        )
    }
}
