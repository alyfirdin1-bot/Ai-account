package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CameraFront
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.IntruderLogEntry
import com.example.security.IntruderCameraCapture
import com.example.ui.theme.MidnightCard
import com.example.ui.theme.MidnightOutline
import com.example.ui.theme.MidnightSurfaceVariant
import com.example.ui.theme.MidnightVoid
import com.example.ui.theme.PriyaAmber
import com.example.ui.theme.PriyaRose
import com.example.ui.theme.PriyaSky
import com.example.ui.theme.PriyaTeal
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun IntruderSelfieVaultCard(
    intruderSelfieEnabled: Boolean,
    cameraGranted: Boolean,
    intruderLogs: List<IntruderLogEntry>,
    onToggleIntruderSelfie: (Boolean) -> Unit,
    onDeleteIntruderLog: (String) -> Unit,
    onClearIntruderLogs: () -> Unit,
    onTestIntruderCapture: () -> Unit,
    onRequestCameraPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedEntry by remember { mutableStateOf<IntruderLogEntry?>(null) }
    val fmt = remember { SimpleDateFormat("dd MMM hh:mm a", Locale.getDefault()) }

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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.CameraFront,
                        contentDescription = null,
                        tint = PriyaSky
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "ইন্ট্রুডার সেলফি গার্ড (${intruderLogs.size}টি ছবি)",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "অ্যাপ লকে ভুল পিন দিলে ফ্রন্ট ক্যামেরায় ছবি তুলবে",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
                Switch(
                    checked = intruderSelfieEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled && !cameraGranted) {
                            onRequestCameraPermission()
                        }
                        onToggleIntruderSelfie(enabled)
                    },
                    colors = SwitchDefaults.colors(checkedTrackColor = PriyaTeal),
                    modifier = Modifier.testTag("intruder_selfie_switch")
                )
            }

            if (!cameraGranted) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = PriyaAmber.copy(alpha = 0.14f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, PriyaAmber.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Warning,
                                contentDescription = null,
                                tint = PriyaAmber,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "ভুল পিনের ছবি তুলতে ক্যামেরা পারমিশন চালু করুন।",
                                style = MaterialTheme.typography.bodySmall,
                                color = PriyaAmber
                            )
                        }
                        Button(
                            onClick = onRequestCameraPermission,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PriyaAmber,
                                contentColor = MidnightVoid
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("intruder_camera_permission_button")
                        ) {
                            Text("ক্যামেরা পারমিশন দিন")
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        if (!cameraGranted) {
                            onRequestCameraPermission()
                        } else {
                            onTestIntruderCapture()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("test_intruder_capture_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.CameraAlt,
                        contentDescription = null,
                        tint = PriyaTeal,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("টেস্ট ছবি তুলুন", color = PriyaTeal)
                }

                if (intruderLogs.isNotEmpty()) {
                    OutlinedButton(
                        onClick = onClearIntruderLogs,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("clear_intruder_logs_button")
                    ) {
                        Text("সব মুছুন", color = PriyaRose)
                    }
                }
            }

            if (intruderLogs.isEmpty()) {
                Text(
                    text = "এখনো কোনো ভুল পিনের ছবি পাওয়া যায়নি। পিন ভুল করলে বা টেস্ট ছবি তুললে এখানে দেখা যাবে।",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(intruderLogs, key = { it.id }) { entry ->
                        val bmp = remember(entry.imagePath) {
                            IntruderCameraCapture.decodeIntruderBitmap(entry.imagePath)
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MidnightSurfaceVariant,
                            modifier = Modifier
                                .width(148.dp)
                                .border(1.dp, MidnightOutline, RoundedCornerShape(14.dp))
                                .clickable { selectedEntry = entry }
                                .testTag("intruder_photo_card_${entry.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(120.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MidnightVoid)
                                ) {
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = "অনুপ্রবেশকারীর ছবি (${entry.appLabel})",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.matchParentSize()
                                        )
                                    } else {
                                        Column(
                                            modifier = Modifier.align(Alignment.Center),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.BrokenImage,
                                                contentDescription = null,
                                                tint = TextSecondary,
                                                modifier = Modifier.size(28.dp)
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = "ছবি লোড হয়নি",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary
                                            )
                                        }
                                    }

                                    IconButton(
                                        onClick = { onDeleteIntruderLog(entry.id) },
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(48.dp)
                                            .testTag("delete_intruder_${entry.id}")
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(MidnightVoid.copy(alpha = 0.72f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.DeleteOutline,
                                                contentDescription = "ছবি মুছুন",
                                                tint = PriyaRose,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = entry.appLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PriyaAmber,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = fmt.format(Date(entry.timestampMillis)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val activeEntry = selectedEntry
    if (activeEntry != null) {
        val fullBmp = remember(activeEntry.imagePath) {
            IntruderCameraCapture.decodeIntruderBitmap(activeEntry.imagePath)
        }
        Dialog(
            onDismissRequest = { selectedEntry = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MidnightCard,
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .padding(20.dp)
                    .border(1.dp, MidnightOutline, RoundedCornerShape(22.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeEntry.appLabel,
                                style = MaterialTheme.typography.titleMedium,
                                color = PriyaAmber,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = fmt.format(Date(activeEntry.timestampMillis)),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        IconButton(
                            onClick = { selectedEntry = null },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("dialog_close_intruder_icon")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "বন্ধ করুন",
                                tint = TextPrimary
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 240.dp, max = 440.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MidnightVoid),
                        contentAlignment = Alignment.Center
                    ) {
                        if (fullBmp != null) {
                            Image(
                                bitmap = fullBmp.asImageBitmap(),
                                contentDescription = "অনুপ্রবেশকারীর বড় ছবি (${activeEntry.appLabel})",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 240.dp, max = 440.dp)
                            )
                        } else {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Filled.BrokenImage,
                                    contentDescription = null,
                                    tint = TextSecondary,
                                    modifier = Modifier.size(40.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "ছবিটি ফোনে পাওয়া যায়নি",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                onDeleteIntruderLog(activeEntry.id)
                                selectedEntry = null
                            },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("dialog_delete_intruder_button")
                        ) {
                            Text("মুছুন", color = PriyaRose)
                        }
                        Button(
                            onClick = { selectedEntry = null },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PriyaTeal,
                                contentColor = MidnightVoid
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("dialog_close_intruder_button")
                        ) {
                            Text("বন্ধ করুন")
                        }
                    }
                }
            }
        }
    }
}
