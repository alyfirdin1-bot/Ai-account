package com.example.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Swipe
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.remote.RemoteSession
import com.example.ui.theme.MidnightCard
import com.example.ui.theme.MidnightOutline
import com.example.ui.theme.MidnightSurfaceVariant
import com.example.ui.theme.MidnightVoid
import com.example.ui.theme.PriyaAmber
import com.example.ui.theme.PriyaEmerald
import com.example.ui.theme.PriyaSky
import com.example.ui.theme.PriyaTeal
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

@Composable
fun RemoteControlHubCard(
    currentDeviceId: String,
    currentDeviceName: String,
    onSendCommand: (String, String, Float, Float, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val db = remember {
        FirebaseFirestore.getInstance(context.getString(com.example.R.string.firestore_database_id))
    }

    val sessions by produceState<List<RemoteSession>>(initialValue = emptyList(), db) {
        val listener = db.collection("remote_sessions").addSnapshotListener { snapshot, _ ->
            if (snapshot != null) {
                value = snapshot.toObjects(RemoteSession::class.java)
            }
        }
        awaitDispose { listener.remove() }
    }

    var textInput by remember { mutableStateOf("") }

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
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.CastConnected,
                    contentDescription = null,
                    tint = PriyaSky
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "অ্যান্ড্রয়েড রিমোট কন্ট্রোল ও স্ক্রিন নেভিগেশন",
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

            Text(
                text = "সংযুক্ত ক্লায়েন্ট ডিভাইসসমূহ (রিমোট টাচ ও সোয়াইপ):",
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
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MidnightSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, if (session.isOnline) PriyaEmerald.copy(alpha = 0.5f) else MidnightOutline, RoundedCornerShape(16.dp))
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
                                                text = if (session.isOnline) "● অনলাইন ও ফুল কন্ট্রোল রেডি" else "○ অফলাইন",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (session.isOnline) PriyaEmerald else TextSecondary
                                            )
                                        }
                                    }
                                }

                                // Row 1: Navigation Actions (Tap, Swipe, Home, Back, Recents)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Button(
                                        onClick = { onSendCommand(session.deviceId, "TAP", 0.5f, 0.5f, "") },
                                        colors = ButtonDefaults.buttonColors(containerColor = PriyaTeal, contentColor = MidnightVoid),
                                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("remote_tap_${session.deviceId}")
                                    ) {
                                        Icon(Icons.Filled.TouchApp, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("মাঝখানে ট্যাপ")
                                    }
                                    OutlinedButton(
                                        onClick = { onSendCommand(session.deviceId, "SWIPE", 0.5f, 0.75f, "0.5,0.25") },
                                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("remote_swipe_${session.deviceId}")
                                    ) {
                                        Icon(Icons.Filled.Swipe, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("উপরে সোয়াইপ")
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { onSendCommand(session.deviceId, "BACK", 0f, 0f, "") },
                                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                                    ) {
                                        Text("ব্যাক", color = PriyaSky)
                                    }
                                    OutlinedButton(
                                        onClick = { onSendCommand(session.deviceId, "HOME", 0f, 0f, "") },
                                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                                    ) {
                                        Text("হোম", color = PriyaEmerald)
                                    }
                                    OutlinedButton(
                                        onClick = { onSendCommand(session.deviceId, "RECENTS", 0f, 0f, "") },
                                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                                    ) {
                                        Text("রিসেন্ট", color = PriyaAmber)
                                    }
                                }

                                // Row 3: Remote Typing Input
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
