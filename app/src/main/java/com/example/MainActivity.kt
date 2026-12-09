package com.example

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import com.example.service.PriyaVoiceForegroundService
import com.example.ui.PriyaViewModel
import com.example.ui.screens.AppLockScreen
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
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Mandatory Step 1: Configure Firebase App Check with launch intent before UI/ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            PriyaAssistantTheme {
                PriyaAssistantApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PriyaAssistantApp(viewModel: PriyaViewModel = viewModel()) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val voiceNotes by viewModel.voiceNotes.collectAsStateWithLifecycle()
    val reminders by viewModel.reminders.collectAsStateWithLifecycle()
    val liveState by viewModel.liveState.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val capturedMessages by viewModel.capturedMessages.collectAsStateWithLifecycle()
    val wakeWordServiceRunning by viewModel.wakeWordServiceRunning.collectAsStateWithLifecycle()
    val wakeWordListening by viewModel.wakeWordListening.collectAsStateWithLifecycle()
    val floatingOrbVisible by viewModel.floatingOrbVisible.collectAsStateWithLifecycle()
    val isVisionBusy by viewModel.isVisionBusy.collectAsStateWithLifecycle()
    val lastVisionResult by viewModel.lastVisionResult.collectAsStateWithLifecycle()
    val incomingCallerLabel by viewModel.incomingCallerLabel.collectAsStateWithLifecycle()
    val isTextBusy by viewModel.isTextBusy.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val permissions by viewModel.permissionsStatus.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(PriyaTab.VOICE) }
    val snackbarHostState = remember { SnackbarHostState() }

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

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasMicPermission = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                hasCallContactsPermission = checkCallAndContactsGranted()
                viewModel.onCallPermissionsGranted()
                viewModel.refreshSystemPermissions()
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
                        conversations = conversations,
                        wakeWordServiceRunning = wakeWordServiceRunning,
                        wakeWordListening = wakeWordListening,
                        isTextBusy = isTextBusy,
                        hasMicPermission = hasMicPermission,
                        onRequestMicPermission = requestMicAndNotif,
                        onToggleLiveVoice = { viewModel.toggleLiveVoiceSession() },
                        onSendTextCommand = { viewModel.sendTextCommand(it) },
                        onClearConversations = { viewModel.clearConversations() },
                        onOpenSettings = { currentTab = PriyaTab.SETTINGS },
                        modifier = Modifier.weight(1f)
                    )

                    PriyaTab.HUB -> SmartHubScreen(
                        settings = settings,
                        permissions = permissions,
                        floatingOrbVisible = floatingOrbVisible,
                        isVisionBusy = isVisionBusy,
                        lastVisionResult = lastVisionResult,
                        incomingCallerLabel = incomingCallerLabel,
                        memories = memories,
                        voiceNotes = voiceNotes,
                        reminders = reminders,
                        onToggleFloatingOrb = { viewModel.setFloatingOrbEnabled(it) },
                        onOpenOverlaySettings = openOverlaySettings,
                        onTranslateCurrentScreen = { viewModel.translateCurrentScreen() },
                        onAnalyzeCameraBitmap = { bitmap, q -> viewModel.analyzeBitmap(bitmap, q) },
                        onAnalyzePickedUri = { uri, q -> viewModel.analyzePickedImageUri(uri, q) },
                        onClearVisionResult = { viewModel.clearVisionResult() },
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
                        modifier = Modifier.weight(1f)
                    )

                    PriyaTab.MESSAGES -> MessagesScreen(
                        settings = settings,
                        notificationAccessEnabled = permissions.notificationAccessEnabled,
                        capturedMessages = capturedMessages,
                        onOpenNotificationSettings = openNotificationAccess,
                        onToggleWhatsAppAutoReply = { viewModel.setAutoReplyWhatsApp(it) },
                        onToggleMessengerAutoReply = { viewModel.setAutoReplyMessenger(it) },
                        onSaveAutoReplyInstruction = { viewModel.setAutoReplyInstruction(it) },
                        onSendAiReply = { viewModel.sendAiDraftedReply(it) },
                        onSendManualReply = { id, body -> viewModel.sendManualReply(id, body) },
                        modifier = Modifier.weight(1f)
                    )

                    PriyaTab.APPLOCK -> AppLockScreen(
                        settings = settings,
                        permissions = permissions,
                        installedApps = installedApps,
                        onToggleAppLockMaster = { viewModel.setAppLockEnabled(it) },
                        onUpdatePin = { viewModel.updateAppLockPin(it) },
                        onTogglePackageLocked = { viewModel.toggleLockedPackage(it) },
                        onOpenAccessibilitySettings = openAccessibility,
                        onOpenOverlaySettings = openOverlaySettings,
                        modifier = Modifier.weight(1f)
                    )

                    PriyaTab.SETTINGS -> SettingsScreen(
                        settings = settings,
                        permissions = permissions,
                        hasMicPermission = hasMicPermission,
                        hasContactsCallPermission = hasCallContactsPermission,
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
                        onRequestMicAndNotifPermissions = requestMicAndNotif,
                        onRequestCallContactsPermissions = requestCallContacts,
                        onOpenAccessibilitySettings = openAccessibility,
                        onOpenNotificationSettings = openNotificationAccess,
                        onOpenOverlaySettings = openOverlaySettings,
                        onRequestBatteryUnrestricted = requestBatteryUnrestricted,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
