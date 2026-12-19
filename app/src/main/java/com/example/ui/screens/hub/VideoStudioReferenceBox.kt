package com.example.ui.screens.hub

import android.content.ClipboardManager
import android.content.Context
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.ReferenceVideoAnalysisResult
import com.example.data.VideoCrewRole
import com.example.data.VideoStudioProject
import com.example.ui.theme.MidnightCard
import com.example.ui.theme.MidnightOutline
import com.example.ui.theme.MidnightVoid
import com.example.ui.theme.PriyaAmber
import com.example.ui.theme.PriyaEmerald
import com.example.ui.theme.PriyaRose
import com.example.ui.theme.PriyaSky
import com.example.ui.theme.PriyaTeal
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.io.File

private fun readClipboardUrl(context: Context): String {
    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    val clip = cb?.primaryClip ?: return ""
    if (clip.itemCount <= 0) return ""
    return clip.getItemAt(0).coerceToText(context)?.toString()?.trim().orEmpty()
}

@Composable
fun ReferenceVideoComposerBox(
    isAnalyzing: Boolean,
    pendingAnalysis: ReferenceVideoAnalysisResult?,
    errorTextBn: String,
    onAnalyzeLink: (String, String) -> Unit,
    onClearPending: () -> Unit
) {
    val context = LocalContext.current
    var refUrl by remember { mutableStateOf("") }
    var refNotes by remember { mutableStateOf("") }
    var previewExpanded by remember(pendingAnalysis?.url) { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = PriyaSky,
        unfocusedBorderColor = MidnightOutline,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MidnightVoid.copy(alpha = 0.55f),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, PriyaSky.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Link, contentDescription = null, tint = PriyaSky, modifier = Modifier.size(20.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "রেফারেন্স YouTube / Facebook লিংক (ঐচ্ছিক)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary
                    )
                    Text(
                        "লিংক দিলে ভিডিওর লুক, ক্যারেক্টার ও স্টাইল দেখে ১৮ জন AI-কে আলাদা কাজ বুঝিয়ে দেবে",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = refUrl,
                    onValueChange = { refUrl = it },
                    placeholder = { Text("https://youtube.com/... বা Facebook লিংক") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("vs_ref_url_input")
                )
                IconButton(
                    onClick = {
                        val pasted = readClipboardUrl(context)
                        if (pasted.isNotBlank()) {
                            refUrl = pasted
                        } else {
                            Toast.makeText(context, "ক্লিপবোর্ডে কোনো লিংক পাওয়া যায়নি", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("vs_ref_paste_button")
                ) {
                    Icon(Icons.Filled.ContentPaste, contentDescription = "লিংক পেস্ট করুন", tint = PriyaSky)
                }
            }

            OutlinedTextField(
                value = refNotes,
                onValueChange = { refNotes = it },
                placeholder = { Text("অতিরিক্ত নোট (যেমন: কার্টুন/৩ডি ক্যারেক্টার, দ্রুত কাট, ফানি টোন...)") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vs_ref_notes_input")
            )

            Button(
                onClick = {
                    val clean = refUrl.trim()
                    if (clean.isNotBlank()) {
                        onAnalyzeLink(clean, refNotes.trim())
                    }
                },
                enabled = refUrl.isNotBlank() && !isAnalyzing,
                colors = ButtonDefaults.buttonColors(containerColor = PriyaSky, contentColor = MidnightVoid),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("vs_analyze_ref_button")
            ) {
                if (isAnalyzing) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MidnightVoid)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("লিংক ও থাম্বনেইল বিশ্লেষণ হচ্ছে...")
                } else {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("লিংক বিশ্লেষণ ও ১৮ AI-কে বুঝিয়ে দাও")
                }
            }

            if (errorTextBn.isNotBlank()) {
                Text(
                    text = errorTextBn,
                    style = MaterialTheme.typography.bodySmall,
                    color = PriyaRose
                )
            }

            if (pendingAnalysis != null) {
                val thumbBitmap = remember(pendingAnalysis.localThumbPath) {
                    if (pendingAnalysis.localThumbPath.isNotBlank() && File(pendingAnalysis.localThumbPath).exists()) {
                        runCatching { BitmapFactory.decodeFile(pendingAnalysis.localThumbPath) }.getOrNull()
                    } else null
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MidnightCard,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, PriyaEmerald.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (thumbBitmap != null) {
                                Image(
                                    bitmap = thumbBitmap.asImageBitmap(),
                                    contentDescription = "রেফারেন্স ভিডিও থাম্বনেইল",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(width = 76.dp, height = 48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    pendingAnalysis.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${pendingAnalysis.authorOrPlatform} • ${pendingAnalysis.roleBriefs.size}/18 AI প্রস্তুত",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PriyaEmerald
                                )
                            }
                            IconButton(
                                onClick = onClearPending,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("vs_clear_ref_button")
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "রেফারেন্স সরান", tint = TextSecondary)
                            }
                        }

                        Text(
                            text = pendingAnalysis.summaryBlueprintBn,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = if (previewExpanded) Int.MAX_VALUE else 4,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { previewExpanded = !previewExpanded }
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = PriyaEmerald, modifier = Modifier.size(14.dp))
                            Text(
                                "নতুন প্রোডাকশন চালু করলেই সব ১৮ জন AI এই নির্দেশনা মেনে কাজ করবে।",
                                style = MaterialTheme.typography.labelSmall,
                                color = PriyaEmerald
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ReferenceVideoBlueprintCard(
    project: VideoStudioProject,
    isAnalyzing: Boolean,
    errorTextBn: String,
    onAttachOrReanalyze: (String, String) -> Unit
) {
    val context = LocalContext.current
    val hasReference = project.referenceVideoUrl.isNotBlank() || project.referenceBlueprintBn.isNotBlank()
    var cardExpanded by remember(project.id, hasReference) { mutableStateOf(hasReference) }
    var briefsExpanded by remember(project.id) { mutableStateOf(false) }
    var showAttachForm by remember(project.id, hasReference) { mutableStateOf(!hasReference) }
    var urlDraft by remember(project.id, project.referenceVideoUrl) { mutableStateOf(project.referenceVideoUrl) }
    var notesDraft by remember(project.id) { mutableStateOf("") }

    val thumbBitmap = remember(project.referenceThumbPath) {
        if (project.referenceThumbPath.isNotBlank() && File(project.referenceThumbPath).exists()) {
            runCatching { BitmapFactory.decodeFile(project.referenceThumbPath) }.getOrNull()
        } else null
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = PriyaSky,
        unfocusedBorderColor = MidnightOutline,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MidnightCard,
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxWidth()
            .border(
                1.dp,
                if (hasReference) PriyaSky.copy(alpha = 0.55f) else MidnightOutline,
                RoundedCornerShape(20.dp)
            )
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { cardExpanded = !cardExpanded },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(PriyaSky.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Link, contentDescription = null, tint = PriyaSky, modifier = Modifier.size(20.dp))
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "রেফারেন্স ভিডিও ব্লুপ্রিন্ট ও ১৮-AI কাজ বণ্টন",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        if (hasReference) {
                            "${project.referenceVideoTitle.ifBlank { "যুক্ত রেফারেন্স ভিডিও" }} • ${project.referenceRoleBriefs.size}/18 AI নির্দেশিত"
                        } else {
                            "এই প্রজেক্টে এখনো YouTube/Facebook রেফারেন্স লিংক যুক্ত করা হয়নি"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (hasReference) PriyaSky else TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = if (cardExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = "ব্লুপ্রিন্ট খুলুন বা বন্ধ করুন",
                    tint = PriyaSky
                )
            }

            AnimatedVisibility(visible = cardExpanded) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (hasReference) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (thumbBitmap != null) {
                                Image(
                                    bitmap = thumbBitmap.asImageBitmap(),
                                    contentDescription = "রেফারেন্স থাম্বনেইল",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(width = 104.dp, height = 64.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                if (project.referenceVideoTitle.isNotBlank()) {
                                    Text(
                                        project.referenceVideoTitle,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TextPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (project.referenceVideoUrl.isNotBlank()) {
                                    Text(
                                        project.referenceVideoUrl,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PriyaSky,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        if (project.referenceBlueprintBn.isNotBlank()) {
                            Text(
                                text = project.referenceBlueprintBn,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MidnightVoid.copy(alpha = 0.5f))
                                    .padding(10.dp)
                            )
                        }

                        if (project.referenceRoleBriefs.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(PriyaSky.copy(alpha = 0.12f))
                                    .clickable { briefsExpanded = !briefsExpanded }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "১৮ জন AI-এর প্রত্যেকের সুনির্দিষ্ট কাজ দেখুন (${project.referenceRoleBriefs.size}/18)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = PriyaSky,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Icon(
                                    imageVector = if (briefsExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                    contentDescription = "১৮ AI তালিকা খুলুন",
                                    tint = PriyaSky
                                )
                            }

                            AnimatedVisibility(visible = briefsExpanded) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    VideoCrewRole.entries.forEach { role ->
                                        val brief = project.referenceBriefFor(role)
                                        if (brief.isNotBlank()) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(MidnightVoid.copy(alpha = 0.45f))
                                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.Top,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(8.dp)
                                                        .padding(top = 5.dp)
                                                        .clip(CircleShape)
                                                        .background(Color(role.accentHex))
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        "${role.nameBn} — ${role.shortRoleBn}",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = Color(role.accentHex)
                                                    )
                                                    Text(
                                                        brief,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = TextPrimary
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showAttachForm = !showAttachForm }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = PriyaAmber, modifier = Modifier.size(16.dp))
                            Text(
                                if (showAttachForm) "লিংক বদলানোর ফর্ম লুকান" else "অন্য রেফারেন্স লিংক যুক্ত বা পুনরায় বিশ্লেষণ করুন",
                                style = MaterialTheme.typography.labelMedium,
                                color = PriyaAmber
                            )
                        }
                    }

                    AnimatedVisibility(visible = showAttachForm) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(
                                    value = urlDraft,
                                    onValueChange = { urlDraft = it },
                                    placeholder = { Text("YouTube / Facebook / TikTok ভিডিও লিংক...") },
                                    singleLine = true,
                                    colors = fieldColors,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("vs_project_ref_url_input")
                                )
                                IconButton(
                                    onClick = {
                                        val pasted = readClipboardUrl(context)
                                        if (pasted.isNotBlank()) urlDraft = pasted
                                        else Toast.makeText(context, "ক্লিপবোর্ডে কোনো লিংক নেই", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("vs_project_ref_paste_button")
                                ) {
                                    Icon(Icons.Filled.ContentPaste, contentDescription = "লিংক পেস্ট করুন", tint = PriyaSky)
                                }
                            }
                            OutlinedTextField(
                                value = notesDraft,
                                onValueChange = { notesDraft = it },
                                placeholder = { Text("ঐচ্ছিক নোট (লগইন-ওয়াল্ড Facebook হলে ক্যারেক্টার/স্টাইল লিখুন)") },
                                singleLine = true,
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    if (urlDraft.isNotBlank()) {
                                        onAttachOrReanalyze(urlDraft.trim(), notesDraft.trim())
                                    }
                                },
                                enabled = urlDraft.isNotBlank() && !isAnalyzing,
                                colors = ButtonDefaults.buttonColors(containerColor = PriyaSky, contentColor = MidnightVoid),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("vs_project_analyze_ref_button")
                            ) {
                                if (isAnalyzing) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MidnightVoid)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("বিশ্লেষণ চলছে...")
                                } else {
                                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (hasReference) "নতুন লিংক দিয়ে ১৮ AI আপডেট করুন" else "এই প্রজেক্টে রেফারেন্স লিংক যুক্ত করুন")
                                }
                            }
                            if (errorTextBn.isNotBlank()) {
                                Text(errorTextBn, style = MaterialTheme.typography.bodySmall, color = PriyaRose)
                            }
                        }
                    }
                }
            }
        }
    }
}
