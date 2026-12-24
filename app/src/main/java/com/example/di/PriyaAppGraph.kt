package com.example.di

import android.content.Context
import com.example.ai.AdvancedSystemsEngine
import com.example.ai.AssistantToolRegistry
import com.example.ai.PriyaAdvancedAiService
import com.example.ai.PriyaImageGenerator
import com.example.ai.PriyaLiveVoiceManager
import com.example.ai.UniversalAiKeyManager
import com.example.automation.SmartAutomationManager
import com.example.data.AssistantSettingsRepository
import com.example.device.DeviceController
import com.example.device.PriyaCallManager
import com.example.device.PriyaSpeechAnnouncer
import com.example.device.ReminderScheduler
import com.example.lock.AppLockOverlayManager
import com.example.media.MeetingRecorderManager
import com.example.overlay.FloatingOrbManager
import com.example.security.AntiTheftManager
import com.example.security.FocusGuardManager
import com.example.security.IntruderCameraCapture
import com.example.security.SosGuardianManager
import com.example.security.VoiceBiometricEngine

class PriyaAppGraph private constructor(context: Context) {
    private val appContext = context.applicationContext

    val settingsRepository = AssistantSettingsRepository(appContext)
    val deviceController = DeviceController(appContext)
    val reminderScheduler = ReminderScheduler(appContext)
    val speechAnnouncer = PriyaSpeechAnnouncer(appContext)
    val callManager = PriyaCallManager(appContext, settingsRepository, speechAnnouncer)

    val antiTheftManager = AntiTheftManager(appContext)
    val intruderCapture = IntruderCameraCapture(appContext, settingsRepository)
    val voiceBiometricEngine = VoiceBiometricEngine(appContext)
    val sosGuardianManager = SosGuardianManager(
        context = appContext,
        settingsRepository = settingsRepository,
        deviceController = deviceController,
        antiTheftManager = antiTheftManager
    )
    val focusGuardManager = FocusGuardManager(appContext, settingsRepository, deviceController)
    val smartAutomationManager = SmartAutomationManager(
        context = appContext,
        settingsRepository = settingsRepository,
        deviceController = deviceController,
        sosGuardianManager = sosGuardianManager
    )
    val meetingRecorderManager = MeetingRecorderManager(appContext)
    val advancedAiService = PriyaAdvancedAiService(appContext)
    val imageGenerator = PriyaImageGenerator(appContext)
    val universalAiKeyManager = UniversalAiKeyManager(settingsRepository)
    val aiSquadManager = com.example.ai.AiSquadManager(appContext, settingsRepository, universalAiKeyManager)
    val advancedSystemsEngine = AdvancedSystemsEngine(
        context = appContext,
        settingsRepository = settingsRepository,
        reminderScheduler = reminderScheduler,
        speechAnnouncer = speechAnnouncer,
        universalAiKeyManager = universalAiKeyManager
    )
    val videoStudioEngine = com.example.ai.VideoStudioEngine(
        context = appContext,
        settingsRepository = settingsRepository,
        universalAiKeyManager = universalAiKeyManager,
        imageGenerator = imageGenerator
    )
    val referenceVideoAnalyzer = com.example.ai.ReferenceVideoAnalyzer(
        context = appContext,
        settingsRepository = settingsRepository,
        universalAiKeyManager = universalAiKeyManager
    )
    val elevenLabsVoiceService = com.example.ai.ElevenLabsVoiceService(appContext)
    val liveScreen2DMonitorEngine = com.example.ai.LiveScreen2DMonitorEngine(
        context = appContext,
        settingsRepository = settingsRepository,
        universalAiKeyManager = universalAiKeyManager
    )

    val toolRegistry = AssistantToolRegistry(
        context = appContext,
        settingsRepository = settingsRepository,
        deviceController = deviceController,
        reminderScheduler = reminderScheduler,
        callManager = callManager,
        antiTheftManager = antiTheftManager,
        sosGuardianManager = sosGuardianManager,
        focusGuardManager = focusGuardManager,
        smartAutomationManager = smartAutomationManager,
        advancedAiService = advancedAiService,
        imageGenerator = imageGenerator,
        aiSquadManager = aiSquadManager
    )

    val voiceManager = PriyaLiveVoiceManager(
        context = appContext,
        settingsRepository = settingsRepository,
        toolRegistry = toolRegistry,
        sosGuardianManager = sosGuardianManager,
        voiceBiometricEngine = voiceBiometricEngine,
        universalAiKeyManager = universalAiKeyManager
    )
    val appLockOverlayManager = AppLockOverlayManager(appContext, settingsRepository)
    val floatingOrbManager = FloatingOrbManager(appContext, settingsRepository, voiceManager)

    val firestoreDb = com.google.firebase.firestore.FirebaseFirestore.getInstance(
        appContext.getString(com.example.R.string.firestore_database_id)
    )
    val remoteControllerSync = com.example.remote.RemoteControllerSync(appContext, firestoreDb)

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
