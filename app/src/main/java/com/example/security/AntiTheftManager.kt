package com.example.security

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.BatteryManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import com.example.data.AppStateBus
import kotlin.math.sqrt

private const val TAG = "AntiTheftManager"

class AntiTheftManager(private val context: Context) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val proximitySensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_PROXIMITY)
    private val accelSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private var pocketArmedAtMs = 0L
    private var motionArmedAtMs = 0L
    private var wasCoveredInPocket = false
    private var lastAccelMag = 9.81f
    private var chargerReceiverRegistered = false
    private var activeRingtone: Ringtone? = null

    private val chargerReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_POWER_DISCONNECTED &&
                AppStateBus.antiTheftState.value.chargerArmed
            ) {
                triggerAlarm("চার্জার খোলা হয়েছে! অ্যান্টি-থেফট অ্যালার্ম।")
            }
        }
    }

    fun setPocketGuard(armed: Boolean): String {
        if (armed && proximitySensor == null) {
            return "এই ডিভাইসে প্রক্সিমিটি সেন্সর পাওয়া যায়নি।"
        }
        AppStateBus.updateAntiTheftState { it.copy(pocketArmed = armed) }
        if (armed) {
            pocketArmedAtMs = System.currentTimeMillis()
            wasCoveredInPocket = false
            sensorManager.registerListener(this, proximitySensor, SensorManager.SENSOR_DELAY_NORMAL)
            return "পকেট গার্ড চালু হয়েছে (ফোন পকেটে ঢোকান, বের করলেই অ্যালার্ম বাজবে)।"
        } else {
            refreshSensorRegistrations()
            return "পকেট গার্ড বন্ধ করা হয়েছে।"
        }
    }

    fun setChargerGuard(armed: Boolean): String {
        if (armed && !isChargerConnected()) {
            return "প্রথমে ফোনে চার্জার লাগান, তারপর চার্জার গার্ড চালু করুন।"
        }
        AppStateBus.updateAntiTheftState { it.copy(chargerArmed = armed) }
        if (armed) {
            registerChargerReceiver()
            return "চার্জার অ্যালার্ম চালু: কেউ চার্জার খুললেই সাইরেন বাজবে।"
        } else {
            unregisterChargerReceiver()
            return "চার্জার অ্যালার্ম বন্ধ করা হয়েছে।"
        }
    }

    fun setMotionGuard(armed: Boolean): String {
        if (armed && accelSensor == null) {
            return "এই ডিভাইসে মোশন সেন্সর পাওয়া যায়নি।"
        }
        AppStateBus.updateAntiTheftState { it.copy(motionArmed = armed) }
        if (armed) {
            motionArmedAtMs = System.currentTimeMillis()
            lastAccelMag = 9.81f
            sensorManager.registerListener(this, accelSensor, SensorManager.SENSOR_DELAY_NORMAL)
            return "মোশন গার্ড চালু: ৩ সেকেন্ড পর ফোন নড়াচড়া করলেই অ্যালার্ম বাজবে।"
        } else {
            refreshSensorRegistrations()
            return "মোশন গার্ড বন্ধ করা হয়েছে।"
        }
    }

    fun stopAlarmAndDisarmAll() {
        stopSiren()
        AppStateBus.updateAntiTheftState {
            it.copy(
                pocketArmed = false,
                chargerArmed = false,
                motionArmed = false,
                alarmRinging = false,
                triggerReasonBn = null
            )
        }
        unregisterChargerReceiver()
        sensorManager.unregisterListener(this)
    }

    fun silenceSirenOnly() {
        stopSiren()
        AppStateBus.updateAntiTheftState {
            it.copy(alarmRinging = false, triggerReasonBn = null)
        }
    }

    private fun isChargerConnected(): Boolean {
        val status = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val plugged = status?.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1) ?: -1
        return plugged == BatteryManager.BATTERY_PLUGGED_AC ||
            plugged == BatteryManager.BATTERY_PLUGGED_USB ||
            plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS
    }

    private fun registerChargerReceiver() {
        if (chargerReceiverRegistered) return
        val filter = IntentFilter(Intent.ACTION_POWER_DISCONNECTED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(chargerReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            context.registerReceiver(chargerReceiver, filter)
        }
        chargerReceiverRegistered = true
    }

    private fun unregisterChargerReceiver() {
        if (!chargerReceiverRegistered) return
        try {
            context.unregisterReceiver(chargerReceiver)
        } catch (_: Exception) {
        }
        chargerReceiverRegistered = false
    }

    private fun refreshSensorRegistrations() {
        val st = AppStateBus.antiTheftState.value
        if (!st.pocketArmed && proximitySensor != null) {
            sensorManager.unregisterListener(this, proximitySensor)
        }
        if (!st.motionArmed && accelSensor != null) {
            sensorManager.unregisterListener(this, accelSensor)
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        event ?: return
        val st = AppStateBus.antiTheftState.value
        val now = System.currentTimeMillis()

        when (event.sensor.type) {
            Sensor.TYPE_PROXIMITY -> {
                if (!st.pocketArmed) return
                val maxRange = proximitySensor?.maximumRange ?: 5f
                val isCovered = event.values[0] < maxRange && event.values[0] < 4f
                if (isCovered) {
                    wasCoveredInPocket = true
                } else if (wasCoveredInPocket && now - pocketArmedAtMs > 2_500L) {
                    triggerAlarm("পকেট থেকে ফোন বের করা হয়েছে!")
                }
            }

            Sensor.TYPE_ACCELEROMETER -> {
                if (!st.motionArmed || now - motionArmedAtMs < 3_500L) return
                val x = event.values[0]
                val y = event.values[1]
                val z = event.values[2]
                val mag = sqrt(x * x + y * y + z * z)
                val delta = kotlin.math.abs(mag - lastAccelMag)
                lastAccelMag = mag
                if (delta > 3.2f) {
                    triggerAlarm("ফোনে অননুমোদিত নড়াচড়া শনাক্ত হয়েছে!")
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private fun triggerAlarm(reasonBn: String) {
        if (AppStateBus.antiTheftState.value.alarmRinging) return
        AppStateBus.updateAntiTheftState {
            it.copy(alarmRinging = true, triggerReasonBn = reasonBn)
        }
        startSiren()
        vibrateAlert()
    }

    fun startSiren() {
        try {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val maxAlarmVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            audioManager.setStreamVolume(AudioManager.STREAM_ALARM, maxAlarmVol, 0)

            val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            val ringtone = RingtoneManager.getRingtone(context, alarmUri)
            ringtone.audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ringtone.isLooping = true
            }
            ringtone.play()
            activeRingtone = ringtone
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start siren", e)
        }
    }

    private fun stopSiren() {
        try {
            activeRingtone?.stop()
        } catch (_: Exception) {
        }
        activeRingtone = null
    }

    private fun vibrateAlert() {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(800L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(800L)
            }
        } catch (_: Exception) {
        }
    }
}
