package com.example.di

import android.content.Context
import com.example.ai.AssistantToolRegistry
import com.example.ai.PriyaLiveVoiceManager
import com.example.ai.configureAppCheck
import com.example.data.AssistantSettingsRepository
import com.example.device.DeviceController
import com.example.device.PriyaCallManager
import com.example.device.ReminderScheduler
import com.example.lock.AppLockOverlayManager
import com.example.overlay.FloatingOrbManager

class PriyaAppGraph private constructor(context: Context) {
    private val appContext = context.applicationContext

    init {
        configureAppCheck(appContext, null)
    }

    val settingsRepository = AssistantSettingsRepository(appContext)
    val deviceController = DeviceController(appContext)
    val reminderScheduler = ReminderScheduler(appContext)
    val callManager = PriyaCallManager(appContext, settingsRepository)
    val toolRegistry = AssistantToolRegistry(
        context = appContext,
        settingsRepository = settingsRepository,
        deviceController = deviceController,
        reminderScheduler = reminderScheduler,
        callManager = callManager
    )
    val voiceManager = PriyaLiveVoiceManager(appContext, settingsRepository, toolRegistry)
    val appLockOverlayManager = AppLockOverlayManager(appContext, settingsRepository)
    val floatingOrbManager = FloatingOrbManager(appContext, settingsRepository, voiceManager)

    companion object {
        @Volatile
        private var instance: PriyaAppGraph? = null

        fun get(context: Context): PriyaAppGraph {
            return instance ?: synchronized(this) {
                instance ?: PriyaAppGraph(context).also { instance = it }
            }
        }
    }
}
