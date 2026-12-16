package com.example.ui.components

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material.icons.filled.StopScreenShare
import androidx.compose.material.icons.filled.Swipe
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.remote.RemoteSession
import com.example.ui.theme.MidnightCard
import com.example.ui.theme.MidnightOutline
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.MidnightSurfaceVariant
import com.example.ui.theme.MidnightVoid
import com.example.ui.theme.PriyaAmber
import com.example.ui.theme.PriyaEmerald
import com.example.ui.theme.PriyaRose
import com.example.ui.theme.PriyaSky
import com.example.ui.theme.PriyaTeal
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlin.math.hypot

@Composable
fun RemoteControlHubCard(
    currentDeviceId: String,
    currentDeviceName: String,
    isScreenSharingLocally: Boolean = false,
    onStartLocalScreenShare: () -> Unit = {},
    onStopLocalScreenShare: () -> Unit = {},
    onSendCommand: (String, String, Float, Float, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val db = remember {
        FirebaseFirestore.getInstance(context.getString(com.example.R.string.firestore_database_id))
    }

    var refreshTick by remember { mutableIntStateOf(0) }
    var fullscreenSessionId by remember { mutableStateOf<String?>(null) }

    val sessions by produceState<List<RemoteSession>>(initialValue = emptyList(), db, refreshTick) {
        db.collection("remote_sessions").get().addOnSuccessListener { snap ->
            if (snap != null) {
                value = snap.toObjects(RemoteSession::class.java)
            }
        }
        val listener = db.collection("remote_sessions").addSnapshotListener { snapshot, _ ->
            if (snapshot != null) {
                value = snapshot.toObjects(RemoteSession::class.java)
            }
        }
        awaitDispose { listener.remove() }
    }

    val fullscreenSession = sessions.find { it.deviceId == fullscreenSessionId }
    if (fullscreenSession != null) {
        FullscreenRemoteMirrorDialog(
            session = fullscreenSession,
            onSendCommand = onSendCommand,
            onDismiss = { fullscreenSessionId = null }
        )
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MidnightCard,
        modifier = modifier
            .widthIn(max = 680.dp)
            .fillMaxWidth()
            .border(1.dp, MidnightOutline, RoundedCornerShape(22.dp))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CastConnected,
                        contentDescription = null,
                        tint = PriyaSky
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "লাইভ স্ক্রিন মিররিং ও রিমোট টাচ",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "আপনার আইডি: $currentDeviceName ($currentDeviceId)",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
                IconButton(
                    onClick = { refreshTick++ },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("refresh_devices_btn")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "রিফ্রেশ", tint = PriyaTeal)
                }
            }

            // Local device MediaProjection quick share card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isScreenSharingLocally) PriyaEmerald.copy(alpha = 0.14f) else MidnightSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        if (isScreenSharingLocally) PriyaEmerald.copy(alpha = 0.6f) else MidnightOutline,
                        RoundedCornerShape(14.dp)
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isScreenSharingLocally) "● এই ফোনের লাইভ স্ক্রিন শেয়ার হচ্ছে" else "এই ফোনের লাইভ স্ক্রিন শেয়ার করুন",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isScreenSharingLocally) PriyaEmerald else TextPrimary
                        )
                        Text(
                            text = if (isScreenSharingLocally) "অন্য ডিভাইস রিয়েল-টাইমে স্ক্রিন দেখতে ও টাচ করতে পারছে" else "সরাসরি স্ক্রিন ব্রডকাস্ট শুরু করতে ক্লিক করুন",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    if (isScreenSharingLocally) {
                        Button(
                            onClick = onStopLocalScreenShare,
                            colors = ButtonDefaults.buttonColors(containerColor = PriyaRose, contentColor = MidnightVoid),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("stop_local_screen_share_btn")
                        ) {
                            Icon(Icons.Filled.StopScreenShare, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("বন্ধ")
                        }
                    } else {
                        Button(
                            onClick = onStartLocalScreenShare,
                            colors = ButtonDefaults.buttonColors(containerColor = PriyaTeal, contentColor = MidnightVoid),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("start_local_screen_share_btn")
                        ) {
                            Icon(Icons.Filled.ScreenShare, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("শেয়ার")
                        }
                    }
                }
            }

            Text(
                text = "সংযুক্ত ক্লায়েন্ট ডিভাইসসমূহ (লাইভ স্ক্রিন ও ডিরেক্ট টাচ):",
                style = MaterialTheme.typography.labelMedium,
                color = PriyaTeal
            )

            if (sessions.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MidnightSurfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "কোনো ক্লায়েন্ট ডিভাইস অনলাইনে নেই। এই অ্যাপটি অন্য ফোনে ইনস্টল করলেই এখানে দেখা যাবে।",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    sessions.forEach { session ->
                        val isSelf = session.deviceId == currentDeviceId
                        var textInput by remember(session.deviceId) { mutableStateOf("") }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MidnightSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    if (session.isOnline) PriyaEmerald.copy(alpha = 0.5f) else MidnightOutline,
                                    RoundedCornerShape(16.dp)
                                )
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Filled.PhoneAndroid,
                                            contentDescription = null,
                                            tint = if (session.isOnline) PriyaEmerald else TextSecondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column {
                                            Text(
                                                text = session.deviceName.ifBlank { session.deviceId } + if (isSelf) " (এই ডিভাইস)" else "",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = TextPrimary
                                            )
                                            Text(
                                                text = if (session.isOnline) {
                                                    if (session.screenShareActive && session.screenFrameBase64.isNotBlank()) {
                                                        "● লাইভ স্ক্রিন মিররিং চালু আছে"
                                                    } else if (session.screenShareAccepted) {
                                                        "● অনলাইন • অনুমতি পাওয়া গেছে"
                                                    } else {
                                                        "● অনলাইন • রিমোট রেডি"
                                                    }
                                                } else "○ অফলাইন",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (session.isOnline) PriyaEmerald else TextSecondary
                                            )
                                        }
                                    }

                                    if (session.screenFrameBase64.isNotBlank()) {
                                        IconButton(
                                            onClick = { fullscreenSessionId = session.deviceId },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("fullscreen_mirror_${session.deviceId}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Fullscreen,
                                                contentDescription = "বড় স্ক্রিনে দেখুন",
                                                tint = PriyaSky
                                            )
                                        }
                                    }
                                }

                                // Live Interactive Screen Canvas when frames are streaming
                                if (session.screenFrameBase64.isNotBlank() && !isSelf) {
                                    LiveRemoteScreenCanvas(
                                        session = session,
                                        onSendCommand = onSendCommand,
                                        onOpenFullscreen = { fullscreenSessionId = session.deviceId },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 420.dp)
                                    )
                                }

                                // Screen Share Request / Stop Buttons
                                if (!isSelf) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Button(
                                            onClick = { onSendCommand(session.deviceId, "REQUEST_SCREEN_SHARE", 0f, 0f, "") },
                                            colors = ButtonDefaults.buttonColors(containerColor = PriyaSky, contentColor = MidnightVoid),
                                            modifier = Modifier
                                                .weight(1f)
                                                .minimumInteractiveComponentSize()
                                                .testTag("request_mirror_${session.deviceId}")
                                        ) {
                                            Icon(Icons.Filled.ScreenShare, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(if (session.screenShareActive) "পুনরায় অনুরোধ" else "লাইভ স্ক্রিন দেখুন")
                                        }
                                        if (session.screenShareActive || session.screenShareAccepted) {
                                            OutlinedButton(
                                                onClick = { onSendCommand(session.deviceId, "STOP_SCREEN_SHARE", 0f, 0f, "") },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .minimumInteractiveComponentSize()
                                            ) {
                                                Text("শেয়ার বন্ধ করুন", color = PriyaAmber)
                                            }
                                        }
                                    }
                                }

                                // Quick Touch / Swipe Row
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Button(
                                        onClick = { onSendCommand(session.deviceId, "TAP", 0.5f, 0.5f, "") },
                                        colors = ButtonDefaults.buttonColors(containerColor = PriyaTeal, contentColor = MidnightVoid),
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .testTag("remote_tap_${session.deviceId}")
                                    ) {
                                        Icon(Icons.Filled.TouchApp, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("মাঝখানে ট্যাপ")
                                    }
                                    OutlinedButton(
                                        onClick = { onSendCommand(session.deviceId, "SWIPE", 0.5f, 0.75f, "0.5,0.25") },
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .testTag("remote_swipe_${session.deviceId}")
                                    ) {
                                        Icon(Icons.Filled.Swipe, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("উপরে সোয়াইপ")
                                    }
                                }

                                // System Navigation Row
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { onSendCommand(session.deviceId, "BACK", 0f, 0f, "") },
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                    ) {
                                        Text("ব্যাক", color = PriyaSky)
                                    }
                                    OutlinedButton(
                                        onClick = { onSendCommand(session.deviceId, "HOME", 0f, 0f, "") },
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                    ) {
                                        Text("হোম", color = PriyaEmerald)
                                    }
                                    OutlinedButton(
                                        onClick = { onSendCommand(session.deviceId, "RECENTS", 0f, 0f, "") },
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                    ) {
                                        Text("রিসেন্ট", color = PriyaAmber)
                                    }
                                }

                                // Volume & Notification Controls Row
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { onSendCommand(session.deviceId, "VOLUME_DOWN", 0f, 0f, "") },
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.VolumeDown, contentDescription = null, modifier = Modifier.size(16.dp), tint = TextPrimary)
                                        Spacer(modifier = Modifier.width(2.dp))
                                        Text("Vol-", color = TextPrimary)
                                    }
                                    OutlinedButton(
                                        onClick = { onSendCommand(session.deviceId, "VOLUME_UP", 0f, 0f, "") },
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp), tint = TextPrimary)
                                        Spacer(modifier = Modifier.width(2.dp))
                                        Text("Vol+", color = TextPrimary)
                                    }
                                    OutlinedButton(
                                        onClick = { onSendCommand(session.deviceId, "NOTIFICATIONS", 0f, 0f, "") },
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Filled.Notifications, contentDescription = null, modifier = Modifier.size(16.dp), tint = PriyaTeal)
                                        Spacer(modifier = Modifier.width(2.dp))
                                        Text("নোটিফ", color = PriyaTeal)
                                    }
                                }

                                // Remote Typing Input
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = textInput,
                                        onValueChange = { textInput = it },
                                        placeholder = { Text("অন্য ফোনে টাইপ করুন...", color = TextSecondary) },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = PriyaTeal,
                                            unfocusedBorderColor = MidnightOutline,
                                            focusedTextColor = TextPrimary,
                                            unfocusedTextColor = TextPrimary
                                        ),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Button(
                                        onClick = {
                                            if (textInput.isNotBlank()) {
                                                onSendCommand(session.deviceId, "TYPE", 0f, 0f, textInput)
                                                textInput = ""
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = PriyaSky, contentColor = MidnightVoid),
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Filled.Keyboard, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("পাঠান")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveRemoteScreenCanvas(
    session: RemoteSession,
    onSendCommand: (String, String, Float, Float, String) -> Unit,
    onOpenFullscreen: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val frameBitmap: ImageBitmap? = remember(session.screenFrameBase64) {
        decodeBase64ToImageBitmap(session.screenFrameBase64)
    }

    var touchIndicator by remember { mutableStateOf<Offset?>(null) }
    var dragEndIndicator by remember { mutableStateOf<Offset?>(null) }

    LaunchedEffect(touchIndicator) {
        if (touchIndicator != null) {
            delay(550L)
            touchIndicator = null
            dragEndIndicator = null
        }
    }

    val safeAspect = session.screenAspectRatio.coerceIn(0.35f, 1.5f)

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .aspectRatio(safeAspect)
                .clip(RoundedCornerShape(14.dp))
                .background(MidnightVoid)
                .border(1.5.dp, PriyaSky.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                .pointerInput(session.deviceId) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startPos = down.position
                        var lastPos = startPos

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change != null) {
                                lastPos = change.position
                                change.consume()
                                if (!change.pressed) break
                            } else {
                                break
                            }
                        }

                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        val dist = hypot((lastPos.x - startPos.x), (lastPos.y - startPos.y))

                        if (dist < 18f) {
                            val normX = (startPos.x / w).coerceIn(0.01f, 0.99f)
                            val normY = (startPos.y / h).coerceIn(0.01f, 0.99f)
                            touchIndicator = Offset(normX, normY)
                            dragEndIndicator = null
                            onSendCommand(session.deviceId, "TAP", normX, normY, "")
                        } else {
                            val sX = (startPos.x / w).coerceIn(0.01f, 0.99f)
                            val sY = (startPos.y / h).coerceIn(0.01f, 0.99f)
                            val eX = (lastPos.x / w).coerceIn(0.01f, 0.99f)
                            val eY = (lastPos.y / h).coerceIn(0.01f, 0.99f)
                            touchIndicator = Offset(sX, sY)
                            dragEndIndicator = Offset(eX, eY)
                            onSendCommand(session.deviceId, "SWIPE", sX, sY, "$eX,$eY")
                        }
                    }
                }
        ) {
            if (frameBitmap != null) {
                Image(
                    bitmap = frameBitmap,
                    contentDescription = "লাইভ মিরর করা স্ক্রিন — টাচ বা সোয়াইপ করুন",
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Touch / Swipe visual feedback overlay
            val activeTouch = touchIndicator
            if (activeTouch != null) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = activeTouch.x * size.width
                    val cy = activeTouch.y * size.height
                    val end = dragEndIndicator
                    if (end != null) {
                        val ex = end.x * size.width
                        val ey = end.y * size.height
                        drawLine(
                            color = PriyaAmber,
                            start = Offset(cx, cy),
                            end = Offset(ex, ey),
                            strokeWidth = 4.dp.toPx()
                        )
                        drawCircle(
                            color = PriyaAmber.copy(alpha = 0.7f),
                            radius = 12.dp.toPx(),
                            center = Offset(ex, ey)
                        )
                    } else {
                        drawCircle(
                            color = PriyaTeal.copy(alpha = 0.35f),
                            radius = 20.dp.toPx(),
                            center = Offset(cx, cy)
                        )
                        drawCircle(
                            color = PriyaTeal,
                            radius = 12.dp.toPx(),
                            center = Offset(cx, cy),
                            style = Stroke(width = 3.dp.toPx())
                        )
                    }
                }
            }

            // Live badge overlay
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MidnightVoid.copy(alpha = 0.75f))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(PriyaEmerald)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "LIVE TOUCH",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = PriyaEmerald
                )
            }

            if (onOpenFullscreen != null) {
                IconButton(
                    onClick = onOpenFullscreen,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .clip(CircleShape)
                        .background(MidnightVoid.copy(alpha = 0.7f))
                        .minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Filled.Fullscreen,
                        contentDescription = "বড় স্ক্রিন",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FullscreenRemoteMirrorDialog(
    session: RemoteSession,
    onSendCommand: (String, String, Float, Float, String) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MidnightVoid,
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = session.deviceName.ifBlank { session.deviceId },
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "স্ক্রিনে যেকোনো জায়গায় সরাসরি টাচ বা সোয়াইপ করুন",
                            style = MaterialTheme.typography.labelSmall,
                            color = PriyaTeal
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "বন্ধ করুন", tint = PriyaRose)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                LiveRemoteScreenCanvas(
                    session = session,
                    onSendCommand = onSendCommand,
                    onOpenFullscreen = null,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MidnightSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MidnightOutline, RoundedCornerShape(18.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { onSendCommand(session.deviceId, "BACK", 0f, 0f, "") },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "ব্যাক", tint = PriyaSky)
                        }
                        IconButton(
                            onClick = { onSendCommand(session.deviceId, "HOME", 0f, 0f, "") },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Filled.Home, contentDescription = "হোম", tint = PriyaEmerald)
                        }
                        IconButton(
                            onClick = { onSendCommand(session.deviceId, "RECENTS", 0f, 0f, "") },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Filled.ViewAgenda, contentDescription = "রিসেন্ট", tint = PriyaAmber)
                        }
                        IconButton(
                            onClick = { onSendCommand(session.deviceId, "VOLUME_DOWN", 0f, 0f, "") },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.AutoMirrored.Filled.VolumeDown, contentDescription = "ভলিউম কমান", tint = TextPrimary)
                        }
                        IconButton(
                            onClick = { onSendCommand(session.deviceId, "VOLUME_UP", 0f, 0f, "") },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "ভলিউম বাড়ান", tint = TextPrimary)
                        }
                        IconButton(
                            onClick = {
                                onSendCommand(session.deviceId, "STOP_SCREEN_SHARE", 0f, 0f, "")
                                onDismiss()
                            },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Filled.StopScreenShare, contentDescription = "শেয়ার বন্ধ করুন", tint = PriyaRose)
                        }
                    }
                }
            }
        }
    }
}

private fun decodeBase64ToImageBitmap(base64: String): ImageBitmap? {
    if (base64.isBlank()) return null
    return try {
        val bytes = Base64.decode(base64, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    } catch (_: Exception) {
        null
    }
}
