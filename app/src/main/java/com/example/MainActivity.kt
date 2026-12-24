package com.example

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import com.example.data.AiSquadAgent
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import com.example.remote.ScreenShareForegroundService
import com.example.ui.theme.MidnightCard
import com.example.ui.theme.PriyaAmber
import com.example.ui.theme.PriyaEmerald
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.configureAppCheck
import com.example.data.AppStateBus
import com.example.service.PriyaVoiceForegroundService
import com.example.ui.PriyaViewModel
import com.example.ui.screens.AppLockScreen
import com.example.ui.screens.HubSection
import com.example.ui.screens.MessagesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SmartHubScreen
import com.example.ui.screens.VoiceScreen
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.MidnightVoid
import com.example.ui.theme.PriyaAssistantTheme
import com.example.ui.theme.PriyaTeal
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.widget.PriyaCharacterWidgetProvider

private enum class PriyaTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    VOICE("voice", R.string.nav_voice, Icons.Filled.Mic, Icons.Outlined.Mic, "tab_voice"),
    HUB("hub", R.string.nav_hub, Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome, "tab_hub"),
    MESSAGES("messages", R.string.nav_messages, Icons.Filled.Chat, Icons.Outlined.Chat, "tab_messages"),
    APPLOCK("applock", R.string.nav_applock, Icons.Filled.Lock, Icons.Outlined.Lock, "tab_applock"),
    SETTINGS("settings", R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings, "tab_settings")
}

class MainActivity : ComponentActivity() {
    private var openAvatarStudioSignal by mutableStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Mandatory Step 1: Configure Firebase App Check with launch intent before UI/ViewModels
        configureAppCheck(this, intent)
        if (intent?.getBooleanExtra(PriyaCharacterWidgetProvider.EXTRA_OPEN_AVATAR_STUDIO, false) == true) {
            openAvatarStudioSignal++
        }

        enableEdgeToEdge()
        setContent {
            PriyaAssistantTheme {
                PriyaAssistantApp(openAvatarStudioSignal = openAvatarStudioSignal)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.hasExtra("FIREBASE_APPCHECK_DEBUG_TOKEN")) {
            configureAppCheck(this, intent)
        }
        if (intent.getBooleanExtra(PriyaCharacterWidgetProvider.EXTRA_OPEN_AVATAR_STUDIO, false)) {
            openAvatarStudioSignal++
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PriyaAssistantApp(
    openAvatarStudioSignal: Int = 0,
    viewModel: PriyaViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val voiceNotes by viewModel.voiceNotes.collectAsStateWithLifecycle()
    val reminders by viewModel.reminders.collectAsStateWithLifecycle()
    val financeTransactions by viewModel.financeTransactions.collectAsStateWithLifecycle()
    val intruderLogs by viewModel.intruderLogs.collectAsStateWithLifecycle()
    val smartRules by viewModel.smartRules.collectAsStateWithLifecycle()
    val liveState by viewModel.liveState.collectAsStateWithLifecycle()
    val activeSquadSpeaker by viewModel.activeSquadSpeaker.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val capturedMessages by viewModel.capturedMessages.collectAsStateWithLifecycle()
    val contactProfiles by viewModel.contactProfiles.collectAsStateWithLifecycle()
    val autoReplyMediaPool by viewModel.autoReplyMediaPool.collectAsStateWithLifecycle()
    val omnichannelMessages by viewModel.omnichannelMessages.collectAsStateWithLifecycle()
    val savedAiKeys by viewModel.savedAiKeys.collectAsStateWithLifecycle()
    val isCheckingAiKey by viewModel.isCheckingAiKey.collectAsStateWithLifecycle()
    val lastKeyInspection by viewModel.lastKeyInspection.collectAsStateWithLifecycle()
    val isSandboxTestingKey by viewModel.isSandboxTestingKey.collectAsStateWithLifecycle()
    val sandboxTestReply by viewModel.sandboxTestReply.collectAsStateWithLifecycle()
    val wakeWordServiceRunning by viewModel.wakeWordServiceRunning.collectAsStateWithLifecycle()
    val wakeWordListening by viewModel.wakeWordListening.collectAsStateWithLifecycle()
    val floatingOrbVisible by viewModel.floatingOrbVisible.collectAsStateWithLifecycle()
    val floatingCharacterVisible by viewModel.floatingCharacterVisible.collectAsStateWithLifecycle()
    val speechLevel by AppStateBus.priyaSpeechLevel.collectAsStateWithLifecycle()
    val isTtsSpeaking by AppStateBus.isTtsSpeaking.collectAsStateWithLifecycle()
    val isVisionBusy by viewModel.isVisionBusy.collectAsStateWithLifecycle()
    val lastVisionResult by viewModel.lastVisionResult.collectAsStateWithLifecycle()
    val isDocBusy by viewModel.isDocBusy.collectAsStateWithLifecycle()
    val lastDocumentScan by viewModel.lastDocumentScan.collectAsStateWithLifecycle()
    val imageGenState by viewModel.imageGenState.collectAsStateWithLifecycle()
    val interpreterTurns by viewModel.interpreterTurns.collectAsStateWithLifecycle()
    val isInterpreterBusy by viewModel.isInterpreterBusy.collectAsStateWithLifecycle()
    val isRecordingMeeting by viewModel.isRecordingMeeting.collectAsStateWithLifecycle()
    val meetingElapsedSeconds by viewModel.meetingElapsedSeconds.collectAsStateWithLifecycle()
    val isMeetingBusy by viewModel.isMeetingBusy.collectAsStateWithLifecycle()
    val lastMeetingSummary by viewModel.lastMeetingSummary.collectAsStateWithLifecycle()
    val antiTheftState by viewModel.antiTheftState.collectAsStateWithLifecycle()
    val sosActiveMessage by viewModel.sosActiveMessage.collectAsStateWithLifecycle()
    val voiceGateStatus by viewModel.voiceGateStatus.collectAsStateWithLifecycle()
    val voiceEnrollmentState by viewModel.voiceEnrollmentState.collectAsStateWithLifecycle()
    val appUsageStats by viewModel.appUsageStats.collectAsStateWithLifecycle()
    val currentWifiSsid by viewModel.currentWifiSsid.collectAsStateWithLifecycle()
    val incomingCallerLabel by viewModel.incomingCallerLabel.collectAsStateWithLifecycle()
    val squadTasks by viewModel.squadTasks.collectAsStateWithLifecycle()
    val squadBusyState by viewModel.squadBusyState.collectAsStateWithLifecycle()
    val isTextBusy by viewModel.isTextBusy.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val permissions by viewModel.permissionsStatus.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val incomingScreenShareRequest by viewModel.incomingScreenShareRequest.collectAsStateWithLifecycle()
    val isScreenSharingLocally by viewModel.isScreenSharingLocally.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(PriyaTab.VOICE) }
    var requestedHubSection by remember { mutableStateOf<HubSection?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    val openLiveMonitorSignal by AppStateBus.openLiveMonitorSignal.collectAsStateWithLifecycle()

    LaunchedEffect(openAvatarStudioSignal) {
        if (openAvatarStudioSignal > 0) {
            requestedHubSection = HubSection.AVATAR_STUDIO
            currentTab = PriyaTab.HUB
        }
    }

    LaunchedEffect(openLiveMonitorSignal) {
        if (openLiveMonitorSignal > 0) {
            val pendingSummary = AppStateBus.pendingLiveMonitorScreenText.value
            viewModel.applyPendingOverlayScreenText(pendingSummary)
            AppStateBus.clearPendingLiveMonitorScreenText()
            requestedHubSection = HubSection.LIVE_MONITOR_2D
            currentTab = PriyaTab.HUB
        }
    }

    LaunchedEffect(settings.floatingCharacterEnabled) {
        viewModel.syncFloatingCharacterIfEnabled()
    }

    val screenCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            ScreenShareForegroundService.start(context, result.resultCode, data)
        } else {
            viewModel.dismissScreenShareRequest()
        }
    }

    val startMediaProjectionCapture = {
        val mpm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        screenCaptureLauncher.launch(mpm.createScreenCaptureIntent())
    }

    if (incomingScreenShareRequest) {
        AlertDialog(
            onDismissRequest = {},
            containerColor = MidnightCard,
            title = {
                Text(
                    text = "লাইভ স্ক্রিন শেয়ার ও রিমোট কন্ট্রোল অনুরোধ",
                    color = TextPrimary
                )
            },
            text = {
                Text(
                    text = "অ্যাডমিন ডিভাইস আপনার ফোনের লাইভ স্ক্রিন দেখতে ও রিমোট কন্ট্রোল করতে চাচ্ছে। অনুমতি দিলে আপনার ফোনের স্ক্রিন সরাসরি মিরর হবে।",
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.dismissScreenShareRequest()
                        startMediaProjectionCapture()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PriyaEmerald)
                ) {
                    Text("স্ক্রিন শেয়ার শুরু করুন", color = MidnightVoid)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { viewModel.dismissScreenShareRequest() }) {
                    Text("বাতিল", color = PriyaAmber)
                }
            }
        )
    }

    fun checkCallAndContactsGranted(): Boolean {
        val basic = ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED
        val answerOk = Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ANSWER_PHONE_CALLS) == PackageManager.PERMISSION_GRANTED
        return basic && answerOk
    }

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED
        )
    }

    var hasCallContactsPermission by remember {
        mutableStateOf(checkCallAndContactsGranted())
    }

    val micAndNotifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        hasMicPermission = grants[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (hasMicPermission && settings.wakeWordEnabled) {
            PriyaVoiceForegroundService.start(context)
        }
    }

    val callContactsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasCallContactsPermission = checkCallAndContactsGranted()
        viewModel.onCallPermissionsGranted()
    }

    LaunchedEffect(hasMicPermission, settings.wakeWordEnabled) {
        if (hasMicPermission && settings.wakeWordEnabled && !wakeWordServiceRunning) {
            PriyaVoiceForegroundService.start(context)
        }
    }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissBanner()
        }
    }

    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        )
    }

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasLocationPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        viewModel.refreshWellbeingAndAutomation()
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshSystemPermissions()
    }

    val callScreeningRoleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.onCallPermissionsGranted()
    }

    val requestCallScreeningRole = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) && !roleManager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)) {
                callScreeningRoleLauncher.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING))
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasMicPermission = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                hasCallContactsPermission = checkCallAndContactsGranted()
                hasLocationPermission = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACCESS_FINE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
                viewModel.onCallPermissionsGranted()
                viewModel.refreshSystemPermissions()
                viewModel.refreshWellbeingAndAutomation()
                viewModel.syncFloatingCharacterIfEnabled()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BackHandler(enabled = currentTab != PriyaTab.VOICE) {
        currentTab = PriyaTab.VOICE
    }

    val requestMicAndNotif = {
        val perms = buildList {
            add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
        micAndNotifLauncher.launch(perms)
    }

    val requestCallContacts = {
        val perms = buildList {
            add(Manifest.permission.CALL_PHONE)
            add(Manifest.permission.READ_CONTACTS)
            add(Manifest.permission.READ_PHONE_STATE)
            add(Manifest.permission.CAMERA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                add(Manifest.permission.ANSWER_PHONE_CALLS)
            }
        }.toTypedArray()
        callContactsLauncher.launch(perms)
    }

    val openAccessibility = {
        context.startActivity(
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
    }

    val openNotificationAccess = {
        context.startActivity(
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
    }

    val openOverlaySettings = {
        context.startActivity(
            Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
    }

    val openBatteryOptimization = {
        try {
            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            try {
                val fallbackIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallbackIntent)
            } catch (_: Exception) {}
        }
    }

    @SuppressLint("BatteryLife")
    val requestBatteryUnrestricted = {
        context.startActivity(
            Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
    }

    val openUsageAccessSettings = {
        context.startActivity(
            Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
    }

    val requestLocationPerms = {
        locationLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }

    val requestCameraPerm = {
        cameraPermLauncher.launch(Manifest.permission.CAMERA)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MidnightVoid,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = "প্রিয়া এআই অ্যাসিস্ট্যান্ট",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MidnightVoid
                    )
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = MidnightSurface) {
                        PriyaTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MidnightVoid,
                                    selectedTextColor = PriyaTeal,
                                    indicatorColor = PriyaTeal,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(containerColor = MidnightSurface) {
                        PriyaTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MidnightVoid,
                                    selectedTextColor = PriyaTeal,
                                    indicatorColor = PriyaTeal,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                when (currentTab) {
                    PriyaTab.VOICE -> VoiceScreen(
                        settings = settings,
                        liveState = liveState,
                        voiceGateStatus = voiceGateStatus,
                        activeSquadSpeaker = activeSquadSpeaker,
                        conversations = conversations,
                        wakeWordServiceRunning = wakeWordServiceRunning,
                        wakeWordListening = wakeWordListening,
                        isTextBusy = isTextBusy,
                        hasMicPermission = hasMicPermission,
                        hasCameraPermission = permissions.cameraGranted,
                        onRequestMicPermission = requestMicAndNotif,
                        onRequestCameraPermission = requestCameraPerm,
                        onToggleLiveVoice = { viewModel.toggleLiveVoiceSession() },
                        onSwitchSpeaker = { viewModel.switchLiveSpeaker(it) },
                        onSwitchBehaviorMode = { mode, custom -> viewModel.setBehaviorMode(mode, custom) },
                        onSendTextCommand = { text, camBitmap -> viewModel.sendTextCommand(text, camBitmap) },
                        onClearConversations = { viewModel.clearConversations() },
                        onOpenSettings = { currentTab = PriyaTab.SETTINGS },
                        onOpenVoiceLockSetup = {
                            requestedHubSection = HubSection.SECURITY
                            currentTab = PriyaTab.HUB
                        },
                        onSendMediaUri = { uri, caption -> viewModel.sendChatMediaUri(uri, caption) },
                        onLiveCameraFrame = { frame -> viewModel.sendLiveCameraFrame(frame) },
                        onSelectOutfit = { viewModel.setAvatarOutfit(it) },
                        onOpenAvatarStudio = {
                            requestedHubSection = HubSection.AVATAR_STUDIO
                            currentTab = PriyaTab.HUB
                        },
                        savedAiKeys = savedAiKeys,
                        onSelectBuiltInFreeModel = { viewModel.selectBuiltInFreeModel(it) },
                        onToggleAlwaysLiveWebSearch = { viewModel.setAlwaysLiveWebSearch(it) },
                        onSelectCustomAiKey = { viewModel.setActiveCustomAiKey(it) },
                        onActivateExternalPreset = { viewModel.activateExternalPresetIfAvailable(it) },
                        onOpenAiModelHub = {
                            requestedHubSection = HubSection.AI_API_VAULT
                            currentTab = PriyaTab.HUB
                        },
                        onOpenLiveMonitor2D = {
                            viewModel.captureLiveScreenContext()
                            requestedHubSection = HubSection.LIVE_MONITOR_2D
                            currentTab = PriyaTab.HUB
                        },
                        modifier = Modifier.weight(1f)
                    )

                    PriyaTab.HUB -> SmartHubTabRoute(
                        viewModel = viewModel,
                        context = context,
                        requestedSection = requestedHubSection,
                        onClearRequestedSection = { requestedHubSection = null },
                        openOverlaySettings = openOverlaySettings,
                        requestCameraPerm = requestCameraPerm,
                        startMediaProjectionCapture = startMediaProjectionCapture,
                        modifier = Modifier.weight(1f)
                    )

                    PriyaTab.MESSAGES -> MessagesScreen(
                        settings = settings,
                        notificationAccessEnabled = permissions.notificationAccessEnabled,
                        capturedMessages = capturedMessages,
                        contactProfiles = contactProfiles,
                        autoReplyMediaPool = autoReplyMediaPool,
                        onOpenNotificationSettings = openNotificationAccess,
                        onToggleWhatsAppAutoReply = { viewModel.setAutoReplyWhatsApp(it) },
                        onToggleMessengerAutoReply = { viewModel.setAutoReplyMessenger(it) },
                        onToggleAutoSpeakMessages = { viewModel.setAutoSpeakIncomingMessages(it) },
                        onToggleAutoSendVideo = { viewModel.setAutoSendGalleryVideo(it) },
                        onToggleAutoSendPhoto = { viewModel.setAutoSendGalleryPhoto(it) },
                        onImportGalleryMedia = { uris, type -> viewModel.addGalleryAutoReplyMedia(uris, type) },
                        onDeleteGalleryMedia = { viewModel.deleteAutoReplyMedia(it) },
                        onTestSpeechReadout = { viewModel.testIncomingMessageSpeech() },
                        onSaveAutoReplyInstruction = { viewModel.setAutoReplyInstruction(it) },
                        onSaveUserStyleProfile = { sample, strict -> viewModel.setUserReplyStyleProfile(sample, strict) },
                        onUpsertContactProfile = { viewModel.upsertContactProfile(it) },
                        onDeleteContactProfile = { viewModel.deleteContactProfile(it) },
                        onSendAiReply = { viewModel.sendAiDraftedReply(it) },
                        onSendManualReply = { id, body -> viewModel.sendManualReply(id, body) },
                        onSendQuickGalleryMedia = { msg, type -> viewModel.sendQuickGalleryMediaReply(msg, type) },
                        modifier = Modifier.weight(1f)
                    )

                    PriyaTab.APPLOCK -> AppLockScreen(
                        settings = settings,
                        permissions = permissions,
                        installedApps = installedApps,
                        intruderLogs = intruderLogs,
                        onToggleAppLockMaster = { viewModel.setAppLockEnabled(it) },
                        onUpdatePin = { viewModel.updateAppLockPin(it) },
                        onTogglePackageLocked = { viewModel.toggleLockedPackage(it) },
                        onToggleIntruderSelfie = { viewModel.setIntruderSelfieEnabled(it) },
                        onDeleteIntruderLog = { viewModel.deleteIntruderLog(it) },
                        onClearIntruderLogs = { viewModel.clearIntruderLogs() },
                        onTestIntruderCapture = { viewModel.testIntruderCapture() },
                        onRequestCameraPermission = requestCameraPerm,
                        onOpenAccessibilitySettings = openAccessibility,
                        onOpenOverlaySettings = openOverlaySettings,
                        onIgnoreBatteryOptimizations = openBatteryOptimization,
                        modifier = Modifier.weight(1f)
                    )

                    PriyaTab.SETTINGS -> SettingsScreen(
                        settings = settings,
                        permissions = permissions,
                        hasMicPermission = hasMicPermission,
                        hasContactsCallPermission = hasCallContactsPermission,
                        hasLocationPermission = hasLocationPermission,
                        wakeWordServiceRunning = wakeWordServiceRunning,
                        onSelectVoice = { viewModel.selectVoice(it) },
                        onTestVoice = {
                            if (!hasMicPermission) requestMicAndNotif() else viewModel.testSelectedVoice(it)
                        },
                        onToggleWakeWord = { viewModel.setWakeWordEnabled(it) },
                        onUpdateWakePhrase = { viewModel.setWakeWordPhrase(it) },
                        onStartBgService = {
                            if (!hasMicPermission) requestMicAndNotif() else viewModel.startBackgroundService()
                        },
                        onStopBgService = { viewModel.stopBackgroundService() },
                        onToggleFloatingOrb = { viewModel.setFloatingOrbEnabled(it) },
                        onToggleCallerIdAnnounce = { viewModel.setCallerIdAnnounceEnabled(it) },
                        onToggleAutoAnswerCalls = { viewModel.setAutoAnswerCallsEnabled(it) },
                        onSetAutoAnswerDelay = { viewModel.setAutoAnswerDelaySeconds(it) },
                        onToggleAutoAnswerSpeaker = { viewModel.setAutoAnswerSpeakerOn(it) },
                        onRequestCallScreeningRole = requestCallScreeningRole,
                        onToggleOwnerVoiceLock = { viewModel.setOwnerVoiceLockEnabled(it) },
                        onToggleAntiNoiseStrict = { viewModel.setAntiNoiseStrictMode(it) },
                        onOpenVoiceLockHub = {
                            requestedHubSection = HubSection.SECURITY
                            currentTab = PriyaTab.HUB
                        },
                        onOpenAiApiVault = {
                            requestedHubSection = HubSection.AI_API_VAULT
                            currentTab = PriyaTab.HUB
                        },
                        onRequestMicAndNotifPermissions = requestMicAndNotif,
                        onRequestCallContactsPermissions = requestCallContacts,
                        onRequestLocationPermissions = requestLocationPerms,
                        onOpenAccessibilitySettings = openAccessibility,
                        onOpenNotificationSettings = openNotificationAccess,
                        onOpenOverlaySettings = openOverlaySettings,
                        onOpenUsageAccessSettings = openUsageAccessSettings,
                        onRequestBatteryUnrestricted = requestBatteryUnrestricted,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun SmartHubTabRoute(
    viewModel: PriyaViewModel,
    context: Context,
    requestedSection: HubSection?,
    onClearRequestedSection: () -> Unit,
    openOverlaySettings: () -> Unit,
    requestCameraPerm: () -> Unit,
    startMediaProjectionCapture: () -> Unit,
    modifier: Modifier = Modifier
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val permissions by viewModel.permissionsStatus.collectAsStateWithLifecycle()
    val liveState by viewModel.liveState.collectAsStateWithLifecycle()
    val squadTasks by viewModel.squadTasks.collectAsStateWithLifecycle()
    val squadBusyState by viewModel.squadBusyState.collectAsStateWithLifecycle()
    val floatingOrbVisible by viewModel.floatingOrbVisible.collectAsStateWithLifecycle()
    val isVisionBusy by viewModel.isVisionBusy.collectAsStateWithLifecycle()
    val lastVisionResult by viewModel.lastVisionResult.collectAsStateWithLifecycle()
    val isDocBusy by viewModel.isDocBusy.collectAsStateWithLifecycle()
    val lastDocumentScan by viewModel.lastDocumentScan.collectAsStateWithLifecycle()
    val imageGenState by viewModel.imageGenState.collectAsStateWithLifecycle()
    val interpreterTurns by viewModel.interpreterTurns.collectAsStateWithLifecycle()
    val isInterpreterBusy by viewModel.isInterpreterBusy.collectAsStateWithLifecycle()
    val isRecordingMeeting by viewModel.isRecordingMeeting.collectAsStateWithLifecycle()
    val meetingElapsedSeconds by viewModel.meetingElapsedSeconds.collectAsStateWithLifecycle()
    val isMeetingBusy by viewModel.isMeetingBusy.collectAsStateWithLifecycle()
    val lastMeetingSummary by viewModel.lastMeetingSummary.collectAsStateWithLifecycle()
    val antiTheftState by viewModel.antiTheftState.collectAsStateWithLifecycle()
    val sosActiveMessage by viewModel.sosActiveMessage.collectAsStateWithLifecycle()
    val voiceEnrollmentState by viewModel.voiceEnrollmentState.collectAsStateWithLifecycle()
    val intruderLogs by viewModel.intruderLogs.collectAsStateWithLifecycle()
    val appUsageStats by viewModel.appUsageStats.collectAsStateWithLifecycle()
    val financeTransactions by viewModel.financeTransactions.collectAsStateWithLifecycle()
    val currentWifiSsid by viewModel.currentWifiSsid.collectAsStateWithLifecycle()
    val smartRules by viewModel.smartRules.collectAsStateWithLifecycle()
    val incomingCallerLabel by viewModel.incomingCallerLabel.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val voiceNotes by viewModel.voiceNotes.collectAsStateWithLifecycle()
    val reminders by viewModel.reminders.collectAsStateWithLifecycle()
    val isScreenSharingLocally by viewModel.isScreenSharingLocally.collectAsStateWithLifecycle()
    val speechLevel by AppStateBus.priyaSpeechLevel.collectAsStateWithLifecycle()
    val isTtsSpeaking by AppStateBus.isTtsSpeaking.collectAsStateWithLifecycle()
    val floatingCharacterVisible by viewModel.floatingCharacterVisible.collectAsStateWithLifecycle()
    val omnichannelMessages by viewModel.omnichannelMessages.collectAsStateWithLifecycle()
    val savedAiKeys by viewModel.savedAiKeys.collectAsStateWithLifecycle()
    val isCheckingAiKey by viewModel.isCheckingAiKey.collectAsStateWithLifecycle()
    val lastKeyInspection by viewModel.lastKeyInspection.collectAsStateWithLifecycle()
    val isSandboxTestingKey by viewModel.isSandboxTestingKey.collectAsStateWithLifecycle()
    val sandboxTestReply by viewModel.sandboxTestReply.collectAsStateWithLifecycle()
    val workflowPipelines by viewModel.workflowPipelines.collectAsStateWithLifecycle()
    val isWorkflowBusy by viewModel.isWorkflowBusy.collectAsStateWithLifecycle()
    val customAiBots by viewModel.customAiBots.collectAsStateWithLifecycle()
    val isCustomBotBusy by viewModel.isCustomBotBusy.collectAsStateWithLifecycle()
    val scamAlerts by viewModel.scamAlerts.collectAsStateWithLifecycle()
    val isScamScanBusy by viewModel.isScamScanBusy.collectAsStateWithLifecycle()
    val lastScamScanResult by viewModel.lastScamScanResult.collectAsStateWithLifecycle()
    val dailyBriefings by viewModel.dailyBriefings.collectAsStateWithLifecycle()
    val isBriefingBusy by viewModel.isBriefingBusy.collectAsStateWithLifecycle()
    val videoStudioProjects by viewModel.videoStudioProjects.collectAsStateWithLifecycle()
    val activeVideoProjectId by viewModel.activeVideoProjectId.collectAsStateWithLifecycle()
    val videoStudioBusyRoles by viewModel.videoStudioBusyRoles.collectAsStateWithLifecycle()
    val isVideoStudioPipelineBusy by viewModel.isVideoStudioPipelineBusy.collectAsStateWithLifecycle()
    val isVideoThumbBusy by viewModel.isVideoThumbBusy.collectAsStateWithLifecycle()
    val isVideoExportingMp4 by viewModel.isVideoExportingMp4.collectAsStateWithLifecycle()
    val videoExportProgress by viewModel.videoExportProgress.collectAsStateWithLifecycle()
    val isAnalyzingRefVideo by viewModel.isAnalyzingRefVideo.collectAsStateWithLifecycle()
    val pendingRefAnalysis by viewModel.lastRefVideoAnalysis.collectAsStateWithLifecycle()
    val refVideoErrorBn by viewModel.refVideoErrorBn.collectAsStateWithLifecycle()
    val elevenLabsVoices by viewModel.elevenLabsVoices.collectAsStateWithLifecycle()
    val elevenLabsQuota by viewModel.elevenLabsQuota.collectAsStateWithLifecycle()
    val isElevenLabsBusy by viewModel.isElevenLabsBusy.collectAsStateWithLifecycle()
    val isElevenLabsSfxBusy by viewModel.isElevenLabsSfxBusy.collectAsStateWithLifecycle()
    val elevenLabsStatusBn by viewModel.elevenLabsStatusBn.collectAsStateWithLifecycle()
    val elevenLabsErrorBn by viewModel.elevenLabsErrorBn.collectAsStateWithLifecycle()
    val liveMonitor2D = com.example.ui.screens.hub.rememberLiveMonitor2DBinding(viewModel)
    val activeVideoProject = remember(videoStudioProjects, activeVideoProjectId) {
        videoStudioProjects.firstOrNull { it.id == activeVideoProjectId } ?: videoStudioProjects.firstOrNull()
    }
    val activeCharacterVoices = remember(activeVideoProject) {
        viewModel.extractCharacterVoicesForProject(activeVideoProject)
    }

    SmartHubScreen(
        settings = settings,
        permissions = permissions,
        squadTasks = squadTasks,
        squadBusyState = squadBusyState,
        onAssignSquadTask = { agent, p -> viewModel.assignTaskToSquad(agent, p) },
        onDeleteSquadTask = { viewModel.deleteSquadTask(it) },
        onClearSquadTasks = { viewModel.clearSquadTasks() },
        floatingOrbVisible = floatingOrbVisible,
        isVisionBusy = isVisionBusy,
        lastVisionResult = lastVisionResult,
        isDocBusy = isDocBusy,
        lastDocumentScan = lastDocumentScan,
        imageGenState = imageGenState,
        interpreterTurns = interpreterTurns,
        isInterpreterBusy = isInterpreterBusy,
        isRecordingMeeting = isRecordingMeeting,
        meetingElapsedSeconds = meetingElapsedSeconds,
        isMeetingBusy = isMeetingBusy,
        lastMeetingSummary = lastMeetingSummary,
        antiTheftState = antiTheftState,
        sosActiveMessage = sosActiveMessage,
        voiceEnrollmentState = voiceEnrollmentState,
        intruderLogs = intruderLogs,
        appUsageStats = appUsageStats,
        financeTransactions = financeTransactions,
        currentWifiSsid = currentWifiSsid,
        smartRules = smartRules,
        incomingCallerLabel = incomingCallerLabel,
        memories = memories,
        voiceNotes = voiceNotes,
        reminders = reminders,
        onToggleOwnerVoiceLock = { viewModel.setOwnerVoiceLockEnabled(it) },
        onToggleAntiNoiseStrict = { viewModel.setAntiNoiseStrictMode(it) },
        onSetVoiceMatchThreshold = { viewModel.setVoiceMatchThreshold(it) },
        onRecordVoiceSample = { viewModel.recordNextVoiceprintSample() },
        onTestOwnerVoiceMatch = { viewModel.testOwnerVoiceMatch() },
        onClearVoiceprint = { viewModel.clearOwnerVoiceprint() },
        onToggleFloatingOrb = { viewModel.setFloatingOrbEnabled(it) },
        onOpenOverlaySettings = openOverlaySettings,
        onTranslateCurrentScreen = { viewModel.translateCurrentScreen() },
        onAnalyzeCameraBitmap = { bitmap, q -> viewModel.analyzeBitmap(bitmap, q) },
        onAnalyzePickedUri = { uri, q -> viewModel.analyzePickedImageUri(uri, q) },
        onClearVisionResult = { viewModel.clearVisionResult() },
        onScanDocumentBitmap = { viewModel.scanDocumentBitmap(it) },
        onScanDocumentUri = { viewModel.scanDocumentUri(it) },
        onSaveScannedBillToFinance = { viewModel.saveScannedBillToFinance(it) },
        onClearDocumentScan = { viewModel.clearDocumentScan() },
        onGenerateAiImage = { prompt, aspect -> viewModel.generateAiImage(prompt, aspect) },
        onSaveGeneratedImage = { viewModel.saveGeneratedImageToGallery(it) },
        onShareGeneratedImage = { bmp, cap -> viewModel.shareGeneratedImage(bmp, cap) },
        onTranslateInterpreterTurn = { text, src, tgt -> viewModel.translateInterpreterTurn(text, src, tgt) },
        onClearInterpreterTurns = { viewModel.clearInterpreterTurns() },
        onToggleMeetingRecording = { viewModel.toggleMeetingRecording() },
        onSaveMeetingSummaryToNotes = { viewModel.saveMeetingSummaryToNotes(it) },
        onClearMeetingSummary = { viewModel.clearMeetingSummary() },
        onUpdateSosConfig = { en, phr, nm, ph -> viewModel.updateSosConfig(en, phr, nm, ph) },
        onTriggerSosNow = { viewModel.triggerSosNow() },
        onStopSosAlert = { viewModel.stopSosAlert() },
        onSetPocketGuard = { viewModel.setPocketGuard(it) },
        onSetChargerGuard = { viewModel.setChargerGuard(it) },
        onSetMotionGuard = { viewModel.setMotionGuard(it) },
        onStopAntiTheftAlarm = { viewModel.stopAntiTheftAlarm() },
        onToggleIntruderSelfie = { viewModel.setIntruderSelfieEnabled(it) },
        onDeleteIntruderLog = { viewModel.deleteIntruderLog(it) },
        onClearIntruderLogs = { viewModel.clearIntruderLogs() },
        onTestIntruderCapture = { viewModel.testIntruderCapture() },
        onRequestCameraPermission = requestCameraPerm,
        onStartFocusSession = { viewModel.startFocusSession(it) },
        onStopFocusSession = { viewModel.stopFocusSession() },
        onSetAppDailyLimit = { pkg, name, mins -> viewModel.setAppDailyLimit(pkg, name, mins) },
        onRefreshUsageStats = { viewModel.refreshWellbeingAndAutomation() },
        onToggleFinanceAutoTrack = { viewModel.setFinanceAutoTrack(it) },
        onAddManualFinance = { t, a, title, prov -> viewModel.addManualFinance(t, a, title, prov) },
        onDeleteFinance = { viewModel.deleteFinanceTransaction(it) },
        onAddWifiRule = { name, ssid, key -> viewModel.addWifiSmartRule(name, ssid, key) },
        onAddLocationRule = { name, key -> viewModel.addCurrentLocationSmartRule(name, key) },
        onToggleRule = { viewModel.toggleSmartRule(it) },
        onDeleteRule = { viewModel.deleteSmartRule(it) },
        onEvaluateRulesNow = { viewModel.evaluateSmartRulesNow() },
        onRunRoutineMacro = { viewModel.runRoutineMacro(it) },
        onAddMemory = { viewModel.addMemory(it) },
        onDeleteMemory = { viewModel.deleteMemory(it) },
        onAddVoiceNote = { title, body -> viewModel.addVoiceNote(title, body) },
        onDeleteVoiceNote = { viewModel.deleteVoiceNote(it) },
        onCreateReminder = { title, mins -> viewModel.createReminder(title, mins) },
        onToggleReminderCompleted = { viewModel.toggleReminderCompleted(it) },
        onDeleteReminder = { viewModel.deleteReminder(it) },
        onAnswerCall = { viewModel.answerIncomingCall() },
        onRejectCall = { viewModel.rejectIncomingCall() },
        currentDeviceId = com.example.di.PriyaAppGraph.get(context).remoteControllerSync.deviceId,
        currentDeviceName = com.example.di.PriyaAppGraph.get(context).remoteControllerSync.deviceName,
        isScreenSharingLocally = isScreenSharingLocally,
        onStartLocalScreenShare = startMediaProjectionCapture,
        onStopLocalScreenShare = { viewModel.stopLocalScreenShare() },
        onSendRemoteCommand = { targetId, action, x, y, extra -> viewModel.sendRemoteControlCommand(targetId, action, x, y, extra) },
        requestedSection = requestedSection,
        onClearRequestedSection = onClearRequestedSection,
        liveState = liveState,
        speechLevel = speechLevel,
        isTtsSpeaking = isTtsSpeaking,
        floatingCharacterVisible = floatingCharacterVisible,
        onSelectAvatarOutfit = { viewModel.setAvatarOutfit(it) },
        onImportCustomOutfit = { slot, uri -> viewModel.importCustomOutfitPhoto(slot, uri) },
        onToggleHomeAnimation = { viewModel.setAvatarHomeAnimEnabled(it) },
        onToggleFloatingCharacter = { viewModel.setFloatingCharacterEnabled(it) },
        onPinHomeWidget = { viewModel.requestPinPriyaHomeWidget() },
        onSetWallpaper = { viewModel.setWallpaperFromSelectedAvatar(it) },
        onTestCharacterMotion = { viewModel.testAvatarSpeechAndMotion() },
        omnichannelMessages = omnichannelMessages,
        onAddOmnichannelMessage = { p, s, t -> viewModel.addOmnichannelMessage(p, s, t) },
        savedAiKeys = savedAiKeys,
        isCheckingAiKey = isCheckingAiKey,
        lastKeyInspection = lastKeyInspection,
        isSandboxTestingKey = isSandboxTestingKey,
        sandboxTestReply = sandboxTestReply,
        onDetectAiKeyHint = { key, url -> viewModel.detectAiKeyHint(key, url) },
        onInspectAndAddAiKey = { key, label, url, prov -> viewModel.inspectAndAddAiKey(key, label, url, prov) },
        onReverifyAiKey = { viewModel.reverifySavedAiKey(it) },
        onSetActiveCustomAiKey = { viewModel.setActiveCustomAiKey(it) },
        onUpdateAiKeyModel = { id, m -> viewModel.updateSavedAiKeyModel(id, m) },
        onDeleteAiKey = { viewModel.deleteSavedAiKey(it) },
        onTestSandboxWithKey = { item, p -> viewModel.testSandboxWithSavedKey(item, p) },
        onClearKeyInspection = { viewModel.clearKeyInspectionState() },
        onSelectBuiltInFreeModel = { viewModel.selectBuiltInFreeModel(it) },
        onToggleAlwaysLiveWebSearch = { viewModel.setAlwaysLiveWebSearch(it) },
        onActivateExternalPreset = { viewModel.activateExternalPresetIfAvailable(it) },
        workflowPipelines = workflowPipelines,
        isWorkflowBusy = isWorkflowBusy,
        onSaveWorkflowPipeline = { n, t, kw, ai, instr, act ->
            viewModel.saveWorkflowPipeline(n, t, kw, ai, instr, act)
        },
        onToggleWorkflowPipeline = { viewModel.toggleWorkflowPipeline(it) },
        onDeleteWorkflowPipeline = { viewModel.deleteWorkflowPipeline(it) },
        onRunWorkflowPipelineNow = { wf, inp -> viewModel.runWorkflowPipelineNow(wf, inp) },
        customAiBots = customAiBots,
        isCustomBotBusy = isCustomBotBusy,
        onCreateCustomAiBot = { n, r, tag, prompt, col ->
            viewModel.createCustomAiBot(n, r, tag, prompt, col)
        },
        onDeleteCustomAiBot = { viewModel.deleteCustomAiBot(it) },
        onRunCustomAiBotTask = { bot, p -> viewModel.runCustomAiBotTask(bot, p) },
        scamAlerts = scamAlerts,
        isScamScanBusy = isScamScanBusy,
        lastScamScanResult = lastScamScanResult,
        onToggleScamShield = { viewModel.setScamShieldEnabled(it) },
        onScanTextOrUrlForScam = { viewModel.scanTextOrUrlForScam(it) },
        onDeleteScamAlert = { viewModel.deleteScamAlert(it) },
        onClearScamAlerts = { viewModel.clearScamAlerts() },
        dailyBriefings = dailyBriefings,
        isBriefingBusy = isBriefingBusy,
        onGenerateDailyBriefingNow = { period, speak -> viewModel.generateDailyBriefingNow(period, speak) },
        onSpeakDailyBriefing = { viewModel.speakDailyBriefing(it) },
        onDeleteDailyBriefing = { viewModel.deleteDailyBriefing(it) },
        onUpdateBriefingSchedule = { mEn, mHr, nEn, nHr ->
            viewModel.updateBriefingSchedule(mEn, mHr, nEn, nHr)
        },
        videoStudioProjects = videoStudioProjects,
        activeVideoProjectId = activeVideoProjectId,
        videoStudioBusyRoles = videoStudioBusyRoles,
        isVideoStudioPipelineBusy = isVideoStudioPipelineBusy,
        isVideoThumbBusy = isVideoThumbBusy,
        isVideoExportingMp4 = isVideoExportingMp4,
        videoExportProgress = videoExportProgress,
        activeCharacterVoices = activeCharacterVoices,
        onExportVideoMp4 = { viewModel.exportProjectToMp4(it) },
        onSaveVideoMp4ToGallery = { viewModel.saveExportedVideoToGallery(it) },
        onShareVideoMp4 = { viewModel.shareExportedVideo(it) },
        onCreateAndStartVideoProject = { topic, plat, dur, mood, chars ->
            viewModel.createAndStartVideoProject(topic, plat, dur, mood, chars)
        },
        onSelectVideoProject = { viewModel.selectVideoProject(it) },
        onDeleteVideoProject = { viewModel.deleteVideoProject(it) },
        onRunVideoCrewBatch = { id, phase -> viewModel.runVideoCrewBatch(id, phase) },
        onRunVideoCrewAgent = { id, role -> viewModel.runVideoCrewAgent(id, role) },
        onApplyVideoCrewCorrection = { id, role, note ->
            viewModel.applyVideoCrewCorrection(id, role, note)
        },
        onGenerateVideoThumbnail = { viewModel.generateVideoThumbnail(it) },
        onSpeakCharacterVoiceLine = { viewModel.speakCharacterVoiceLine(it) },
        onPlayAllCharacterVoices = { viewModel.playAllCharacterVoiceovers(it) },
        onStopVoiceoverPlayback = { viewModel.stopVoiceoverPlayback() },
        isAnalyzingRefVideo = isAnalyzingRefVideo,
        pendingRefAnalysis = pendingRefAnalysis,
        refVideoErrorBn = refVideoErrorBn,
        onAnalyzeReferenceLink = { url, notes, projectId ->
            viewModel.analyzeReferenceVideoLink(url, notes, projectId)
        },
        onClearPendingRefAnalysis = { viewModel.clearReferenceVideoDraft() },
        elevenLabsVoices = elevenLabsVoices,
        elevenLabsQuota = elevenLabsQuota,
        isElevenLabsBusy = isElevenLabsBusy,
        isElevenLabsSfxBusy = isElevenLabsSfxBusy,
        elevenLabsStatusBn = elevenLabsStatusBn,
        elevenLabsErrorBn = elevenLabsErrorBn,
        onConnectElevenLabs = { viewModel.connectElevenLabsKey(it) },
        onRefreshElevenLabsVoices = { viewModel.refreshElevenLabsVoices() },
        onSelectElevenLabsVoice = { viewModel.selectElevenLabsVoice(it) },
        onSelectElevenLabsModel = { viewModel.selectElevenLabsModel(it) },
        onToggleElevenLabsEnabled = { viewModel.setElevenLabsEnabled(it) },
        onDisconnectElevenLabs = { viewModel.disconnectElevenLabs() },
        onPreviewElevenLabsVoice = { viewModel.previewElevenLabsVoice(it) },
        onGenerateElevenLabsSfx = { prompt, dur -> viewModel.generateElevenLabsSfx(prompt, dur) },
        liveMonitor2D = liveMonitor2D,
        modifier = modifier
    )
}
