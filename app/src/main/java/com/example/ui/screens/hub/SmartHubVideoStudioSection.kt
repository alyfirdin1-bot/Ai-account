package com.example.ui.screens.hub

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.ELEVENLABS_MODEL_OPTIONS
import com.example.ai.ElevenLabsQuota
import com.example.ai.ELEVENLABS_MODEL_OPTIONS
import com.example.ai.ElevenLabsQuota
import com.example.ai.ElevenLabsVoice
import com.example.data.AssistantSettings
import com.example.data.VideoCrewAgentStatus
import com.example.data.VideoCrewPhase
import com.example.data.VideoCrewRole
import com.example.data.VideoPlatform
import com.example.data.VideoStudioCharacterVoice
import com.example.data.VideoStudioProject
import com.example.ui.theme.MidnightCard
import com.example.ui.theme.MidnightOutline
import com.example.ui.theme.MidnightSurfaceVariant
import com.example.ui.theme.MidnightVoid
import com.example.ui.theme.PriyaAmber
import com.example.ui.theme.PriyaEmerald
import com.example.ui.theme.PriyaRose
import com.example.ui.theme.PriyaSky
import com.example.ui.theme.PriyaTeal
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.io.File

private val durationChoices = listOf(30 to "৩০ সেকেন্ড", 60 to "৬০ সেকেন্ড", 180 to "৩ মিনিট", 300 to "৫ মিনিট", 600 to "১০ মিনিট")
private val styleMoodChoices = listOf("সিনেমাটিক ও প্রাণবন্ত", "শিক্ষামূলক ও সহজ", "ফানি ও ভাইরাল", "ডকুমেন্টারি ও সিরিয়াস", "টেক রিভিউ")
private val quickFixChips = listOf(
    "হুকটা আরও ছোট ও শক্তিশালী করো",
    "থাম্বনেইল আরও উজ্জ্বল ও আকর্ষণীয় করো",
    "চরিত্রের ভয়েসওভারে আবেগ বাড়াও",
    "এনিমেশন ও জুম-কাট আরও দ্রুত করো",
    "তথ্যের ভুল ও ফ্যাক্ট যাচাই করো"
)

fun LazyListScope.smartHubVideoStudioSection(
    settings: AssistantSettings,
    elevenLabsVoices: List<ElevenLabsVoice>,
    elevenLabsQuota: ElevenLabsQuota?,
    isElevenLabsBusy: Boolean,
    isElevenLabsSfxBusy: Boolean,
    elevenLabsStatusBn: String,
    elevenLabsErrorBn: String,
    onConnectElevenLabs: (String) -> Unit,
    onRefreshElevenLabsVoices: () -> Unit,
    onSelectElevenLabsVoice: (String) -> Unit,
    onSelectElevenLabsModel: (String) -> Unit,
    onToggleElevenLabsEnabled: (Boolean) -> Unit,
    onDisconnectElevenLabs: () -> Unit,
    onPreviewElevenLabsVoice: (String) -> Unit,
    onGenerateElevenLabsSfx: (String, Float) -> Unit,
    projects: List<VideoStudioProject>,
    activeProjectId: String?,
    busyRoles: Set<String>,
    isPipelineBusy: Boolean,
    isThumbBusy: Boolean,
    activeCharacterVoices: List<VideoStudioCharacterVoice>,
    onCreateAndRunProject: (String, VideoPlatform, Int, String, Int) -> Unit,
    onSelectProject: (String) -> Unit,
    onDeleteProject: (String) -> Unit,
    onRunFullCrew: (String, VideoCrewPhase?) -> Unit,
    onRunSingleAgent: (String, VideoCrewRole) -> Unit,
    onApplyCorrection: (String, VideoCrewRole?, String) -> Unit,
    onGenerateThumbnail: (String) -> Unit,
    onSpeakCharacterLine: (VideoStudioCharacterVoice) -> Unit,
    onPlayAllVoices: (String) -> Unit,
    onStopVoicePlayback: () -> Unit
) {
    val activeProject = projects.firstOrNull { it.id == activeProjectId } ?: projects.firstOrNull()

    // 1. Hero Header & Project Composer
    item(key = "vs_composer") {
        val fieldColors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = PriyaTeal,
            unfocusedBorderColor = MidnightOutline,
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary
        )
        var topicInput by remember { mutableStateOf("") }
        var platform by remember { mutableStateOf(VideoPlatform.YOUTUBE) }
        var durationSec by remember { mutableIntStateOf(60) }
        var mood by remember { mutableStateOf(styleMoodChoices.first()) }
        var charCount by remember { mutableIntStateOf(2) }
        var composerExpanded by remember(activeProject?.id) { mutableStateOf(activeProject == null) }

        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MidnightCard,
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth()
                .border(1.dp, PriyaTeal.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { composerExpanded = !composerExpanded },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(PriyaTeal.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.MovieCreation, contentDescription = null, tint = PriyaTeal)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Auto-Editor & Video Script Director",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            "১৮ জন বিশেষজ্ঞ AI ক্রু • থাম্বনেইল • ক্যারেক্টার • এনিমেশন • এডিট • ভয়েসওভার • ভুল সংশোধন",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Icon(
                        imageVector = if (composerExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = "ফর্ম খুলুন/বন্ধ করুন",
                        tint = PriyaTeal
                    )
                }

                AnimatedVisibility(visible = composerExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = topicInput,
                            onValueChange = { topicInput = it },
                            label = { Text("ভিডিওর বিষয় / আইডিয়া লিখুন") },
                            placeholder = { Text("যেমন: ২০২৬ সালে AI দিয়ে মাসে আয় করার ৫টি উপায়") },
                            colors = fieldColors,
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth().testTag("vs_topic_input")
                        )

                        Text("প্ল্যাটফর্ম নির্বাচন করুন", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            VideoPlatform.entries.forEach { p ->
                                FilterChip(
                                    selected = platform == p,
                                    onClick = { platform = p },
                                    label = { Text(p.labelBn) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = PriyaTeal,
                                        selectedLabelColor = MidnightVoid,
                                        containerColor = MidnightSurfaceVariant,
                                        labelColor = TextSecondary
                                    )
                                )
                            }
                        }

                        Text("দৈর্ঘ্য ও মুড", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            durationChoices.forEach { (sec, label) ->
                                FilterChip(
                                    selected = durationSec == sec,
                                    onClick = { durationSec = sec },
                                    label = { Text(label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = PriyaAmber,
                                        selectedLabelColor = MidnightVoid,
                                        containerColor = MidnightSurfaceVariant,
                                        labelColor = TextSecondary
                                    )
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            styleMoodChoices.forEach { m ->
                                FilterChip(
                                    selected = mood == m,
                                    onClick = { mood = m },
                                    label = { Text(m) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = PriyaSky,
                                        selectedLabelColor = MidnightVoid,
                                        containerColor = MidnightSurfaceVariant,
                                        labelColor = TextSecondary
                                    )
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("ভিডিওতে চরিত্র সংখ্যা (আলাদা ভয়েসওভারসহ):", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = { if (charCount > 1) charCount-- },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) { Text("-") }
                                Text("$charCount জন", color = PriyaTeal, fontWeight = FontWeight.Bold)
                                OutlinedButton(
                                    onClick = { if (charCount < 6) charCount++ },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) { Text("+") }
                            }
                        }

                        Button(
                            onClick = {
                                val clean = topicInput.trim()
                                if (clean.isNotBlank()) {
                                    onCreateAndRunProject(clean, platform, durationSec, mood, charCount)
                                    topicInput = ""
                                    composerExpanded = false
                                }
                            },
                            enabled = topicInput.isNotBlank() && !isPipelineBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = PriyaTeal, contentColor = MidnightVoid),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("vs_start_production_button")
                        ) {
                            if (isPipelineBusy) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MidnightVoid)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("১৮ জন AI কাজ করছে...")
                            } else {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("১৮ জন AI দিয়ে প্রোডাকশন চালু করুন")
                            }
                        }
                    }
                }
            }
        }
    }

    // 1.5 ElevenLabs Real Voiceover Connector Card (user-supplied API key stored locally in DataStore)
    item(key = "vs_elevenlabs_connector") {
        ElevenLabsConnectorCard(
            settings = settings,
            voices = elevenLabsVoices,
            quota = elevenLabsQuota,
            isBusy = isElevenLabsBusy,
            isSfxBusy = isElevenLabsSfxBusy,
            statusTextBn = elevenLabsStatusBn,
            errorTextBn = elevenLabsErrorBn,
            onConnect = onConnectElevenLabs,
            onRefreshVoices = onRefreshElevenLabsVoices,
            onSelectVoice = onSelectElevenLabsVoice,
            onSelectModel = onSelectElevenLabsModel,
            onToggleEnabled = onToggleElevenLabsEnabled,
            onDisconnect = onDisconnectElevenLabs,
            onPreviewVoice = onPreviewElevenLabsVoice,
            onGenerateSfx = onGenerateElevenLabsSfx
        )
    }

    // 2. Saved Projects Switcher
    if (projects.isNotEmpty()) {
        item(key = "vs_projects_bar") {
            Column(
                modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("সংরক্ষিত ভিডিও প্রজেক্ট (${projects.size}টি)", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    projects.forEach { proj ->
                        FilterChip(
                            selected = activeProject?.id == proj.id,
                            onClick = { onSelectProject(proj.id) },
                            label = {
                                Text(
                                    "${proj.title.take(20)} (${proj.completedCount}/18)",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PriyaEmerald,
                                selectedLabelColor = MidnightVoid,
                                containerColor = MidnightSurfaceVariant,
                                labelColor = TextPrimary
                            )
                        )
                    }
                }
            }
        }
    }

    if (activeProject == null) {
        item(key = "vs_empty_hint") {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MidnightCard,
                modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth().border(1.dp, MidnightOutline, RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("কোনো প্রজেক্ট এখনো তৈরি হয়নি", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Text(
                        "উপরের বক্সে আপনার ভিডিওর আইডিয়া লিখে বাটন চাপলেই রাফি (রিসার্চ), তানভীর (স্ক্রিপ্ট), নাদিয়া (হুক), জেরিন (থাম্বনেইল), সাজিদ (ক্যারেক্টার), মাহির (এনিমেশন), রাহাত (এডিট), সুমাইয়া ও কবীর (ভয়েসওভার) সহ মোট ১৮ জন AI একসাথে কাজ শুরু করবে!",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }
        return
    }

    // 3. Active Project Progress + Export + Delete
    item(key = "vs_active_summary_${activeProject.id}") {
        val context = LocalContext.current
        val progress = activeProject.completedCount.toFloat() / VideoCrewRole.entries.size.toFloat()
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MidnightCard,
            modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth().border(1.dp, MidnightOutline, RoundedCornerShape(20.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(activeProject.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TextPrimary)
                        Text(
                            "${activeProject.platform.labelBn} • ${activeProject.durationSeconds}s • ${activeProject.characterCount} চরিত্র • ${activeProject.completedCount}/18 সম্পন্ন",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    IconButton(
                        onClick = {
                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cb.setPrimaryClip(ClipData.newPlainText("Video Studio Plan", activeProject.exportAllTextBn()))
                            Toast.makeText(context, "সম্পূর্ণ ১৮-AI প্রোডাকশন প্ল্যান কপি হয়েছে!", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("vs_copy_all_button")
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "সব কপি করুন", tint = PriyaTeal)
                    }
                    IconButton(
                        onClick = { onDeleteProject(activeProject.id) },
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("vs_delete_project_button")
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = "প্রজেক্ট মুছুন", tint = PriyaRose)
                    }
                }

                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    color = PriyaEmerald,
                    trackColor = MidnightSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(8.dp))
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onRunFullCrew(activeProject.id, null) },
                        enabled = !isPipelineBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = PriyaTeal, contentColor = MidnightVoid),
                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("vs_run_all_crew_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isPipelineBusy) "চলছে..." else "সব ১৮টি রান করুন")
                    }
                    OutlinedButton(
                        onClick = { onGenerateThumbnail(activeProject.id) },
                        enabled = !isThumbBusy,
                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("vs_gen_thumb_button")
                    ) {
                        if (isThumbBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = PriyaAmber)
                        } else {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = PriyaAmber, modifier = Modifier.size(16.dp))
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("AI থাম্বনেইল বানান", color = PriyaAmber, maxLines = 1)
                    }
                }
            }
        }
    }

    // 4. Real AI Generated Thumbnail Preview
    if (activeProject.thumbnailPath.isNotBlank() && File(activeProject.thumbnailPath).exists()) {
        item(key = "vs_thumb_preview_${activeProject.id}_${activeProject.thumbnailPath}") {
            val bitmap = remember(activeProject.thumbnailPath) {
                runCatching { BitmapFactory.decodeFile(activeProject.thumbnailPath) }.getOrNull()
            }
            if (bitmap != null) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MidnightCard,
                    modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth().border(1.dp, PriyaAmber.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("জেরিন (থাম্বনেইল ডিজাইনার) — তৈরি করা AI থাম্বনেইল", style = MaterialTheme.typography.labelLarge, color = PriyaAmber)
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = "AI জেনারেটেড থাম্বনেইল",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(190.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                    }
                }
            }
        }
    }

    // 5. Global Director Mistake-Fix Bar ("ভুল বললে কিছুক্ষণের মধ্যে ঠিক করে দেবে")
    item(key = "vs_global_fix_${activeProject.id}") {
        var fixInput by remember(activeProject.id) { mutableStateOf("") }
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MidnightCard,
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth()
                .border(1.dp, PriyaAmber.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Build, contentDescription = null, tint = PriyaAmber)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "ডিরেক্টর ভুল সংশোধন বার (যেকোনো ভুল বললেই ঠিক হবে)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                }
                Text(
                    "যেমন: \"থাম্বনেইল লাল রঙ করো\", \"রহিমের ভয়েস গম্ভীর করো\", \"হুকটা ছোট করো\", \"এনিমেশন দ্রুত করো\" — লিখলেই সংশ্লিষ্ট AI এজেন্ট সাথে সাথে ঠিক করে দেবে।",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickFixChips.forEach { suggestion ->
                        FilterChip(
                            selected = false,
                            onClick = { fixInput = suggestion },
                            label = { Text(suggestion, maxLines = 1) }
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = fixInput,
                        onValueChange = { fixInput = it },
                        placeholder = { Text("কোন জায়গায় ভুল হয়েছে বা কী বদলাবেন লিখুন...") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PriyaAmber,
                            unfocusedBorderColor = MidnightOutline,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier.weight(1f).testTag("vs_global_fix_input")
                    )
                    Button(
                        onClick = {
                            if (fixInput.isNotBlank()) {
                                onApplyCorrection(activeProject.id, null, fixInput.trim())
                                fixInput = ""
                            }
                        },
                        enabled = fixInput.isNotBlank() && !isPipelineBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = PriyaAmber, contentColor = MidnightVoid),
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("vs_global_fix_button")
                    ) {
                        Text("ঠিক করো")
                    }
                }
            }
        }
    }

    // 6. Multi-Character Voiceover Studio Card
    if (activeCharacterVoices.isNotEmpty()) {
        item(key = "vs_voice_studio_${activeProject.id}") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MidnightCard,
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .border(1.dp, PriyaSky.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = PriyaSky)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "মাল্টি-ক্যারেক্টার ভয়েসওভার স্টুডিও (${activeCharacterVoices.size} লাইন)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { onPlayAllVoices(activeProject.id) },
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("vs_play_all_voices_button")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = "সব ভয়েসওভার চালান", tint = PriyaEmerald)
                        }
                        IconButton(
                            onClick = onStopVoicePlayback,
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("vs_stop_voices_button")
                        ) {
                            Icon(Icons.Filled.Stop, contentDescription = "ভয়েসওভার বন্ধ করুন", tint = PriyaRose)
                        }
                    }

                    activeCharacterVoices.take(8).forEachIndexed { idx, line ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MidnightVoid.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "${line.characterName} • ${line.toneLabelBn}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = PriyaSky
                                    )
                                    Text(
                                        line.dialogueText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { onSpeakCharacterLine(line) },
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("vs_voice_play_$idx")
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = "ভয়েসওভার শুনুন", tint = PriyaTeal)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // 7. Crew Phase Header + All 18 Specialized AI Cards grouped cleanly
    VideoCrewPhase.entries.forEach { phase ->
        val phaseRoles = VideoCrewRole.entries.filter { it.phase == phase }
        item(key = "vs_phase_hdr_${phase.id}") {
            Row(
                modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth().padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "${phase.labelBn} (${phaseRoles.size} জন AI)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = PriyaTeal
                )
                OutlinedButton(
                    onClick = { onRunFullCrew(activeProject.id, phase) },
                    enabled = !isPipelineBusy,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("এই গ্রুপ চালান", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        items(items = phaseRoles, key = { "vs_role_${activeProject.id}_${it.id}" }) { role ->
            VideoCrewAgentCard(
                projectId = activeProject.id,
                role = role,
                deliverable = activeProject.deliverableFor(role),
                isBusy = role.id in busyRoles,
                onRunSingle = { onRunSingleAgent(activeProject.id, role) },
                onFixMistake = { note -> onApplyCorrection(activeProject.id, role, note) }
            )
        }
    }
}

@Composable
private fun VideoCrewAgentCard(
    projectId: String,
    role: VideoCrewRole,
    deliverable: com.example.data.VideoCrewDeliverable,
    isBusy: Boolean,
    onRunSingle: () -> Unit,
    onFixMistake: (String) -> Unit
) {
    val context = LocalContext.current
    val accent = Color(role.accentHex)
    var expanded by remember(projectId, role.id) {
        mutableStateOf(deliverable.outputText.isNotBlank() && (role == VideoCrewRole.SCRIPT_DIRECTOR || role == VideoCrewRole.THUMBNAIL_DESIGNER))
    }
    var inlineFixNote by remember(projectId, role.id) { mutableStateOf("") }
    var showFixBox by remember(projectId, role.id) { mutableStateOf(false) }

    val statusColor = when {
        isBusy -> PriyaSky
        deliverable.status == VideoCrewAgentStatus.DONE -> PriyaEmerald
        deliverable.status == VideoCrewAgentStatus.FIXED -> PriyaAmber
        deliverable.status == VideoCrewAgentStatus.ERROR -> PriyaRose
        else -> TextSecondary
    }
    val statusLabel = when {
        isBusy -> "কাজ করছে..."
        deliverable.status == VideoCrewAgentStatus.FIXED -> "সংশোধিত v${deliverable.revisionCount + 1}"
        else -> deliverable.status.labelBn
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MidnightCard,
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxWidth()
            .border(1.dp, if (isBusy) accent else MidnightOutline, RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        role.nameBn.take(1),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(role.nameBn, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                    Text(
                        "${role.shortRoleBn} • ${if (role.needsLiveResearch) "লাইভ রিসার্চ সহ" else role.specialtySummaryBn}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = statusColor.copy(alpha = 0.15f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(10.dp), strokeWidth = 1.5.dp, color = statusColor)
                        } else if (deliverable.status == VideoCrewAgentStatus.DONE || deliverable.status == VideoCrewAgentStatus.FIXED) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = statusColor, modifier = Modifier.size(12.dp))
                        } else if (deliverable.status == VideoCrewAgentStatus.ERROR) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = statusColor, modifier = Modifier.size(12.dp))
                        }
                        Text(statusLabel, style = MaterialTheme.typography.labelSmall, color = statusColor)
                    }
                }
            }

            if (deliverable.errorText.isNotBlank()) {
                Text(deliverable.errorText, style = MaterialTheme.typography.bodySmall, color = PriyaRose)
            }

            if (deliverable.outputText.isNotBlank()) {
                Text(
                    text = deliverable.outputText,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextPrimary,
                    maxLines = if (expanded) Int.MAX_VALUE else 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MidnightVoid.copy(alpha = 0.45f))
                        .clickable { expanded = !expanded }
                        .padding(10.dp)
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onRunSingle,
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("vs_run_${role.id}")
                ) {
                    Icon(
                        if (deliverable.outputText.isBlank()) Icons.Filled.Add else Icons.Filled.Refresh,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (deliverable.outputText.isBlank()) "কাজ শুরু" else "পুনরায় করুন", color = accent, maxLines = 1)
                }

                OutlinedButton(
                    onClick = { showFixBox = !showFixBox },
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("vs_fix_toggle_${role.id}")
                ) {
                    Icon(Icons.Filled.Build, contentDescription = null, tint = PriyaAmber, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("ভুল সংশোধন", color = PriyaAmber, maxLines = 1)
                }

                if (deliverable.outputText.isNotBlank()) {
                    IconButton(
                        onClick = {
                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cb.setPrimaryClip(ClipData.newPlainText(role.nameBn, deliverable.outputText))
                            Toast.makeText(context, "${role.nameBn}-এর আউটপুট কপি হয়েছে", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "কপি করুন", tint = TextSecondary, modifier = Modifier.size(18.dp))
                    }
                }
            }

            AnimatedVisibility(visible = showFixBox) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = inlineFixNote,
                        onValueChange = { inlineFixNote = it },
                        placeholder = { Text("কী ভুল হয়েছে বা কীভাবে বদলাবে...") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PriyaAmber,
                            unfocusedBorderColor = MidnightOutline,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (inlineFixNote.isNotBlank()) {
                                onFixMistake(inlineFixNote.trim())
                                inlineFixNote = ""
                                showFixBox = false
                            }
                        },
                        enabled = inlineFixNote.isNotBlank() && !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = PriyaAmber, contentColor = MidnightVoid),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text("ঠিক করো")
                    }
                }
            }
        }
    }
}

private val sfxPresetPrompts = listOf(
    "Cinematic whoosh transition" to "ওয়াউশ ট্রানজিশন",
    "Heavy rain and distant thunder" to "বৃষ্টি ও বজ্রপাত",
    "Dramatic deep drum hit" to "ড্রাম হিট",
    "Soft keyboard typing" to "টাইপিং সাউন্ড"
)

@Composable
private fun ElevenLabsConnectorCard(
    settings: AssistantSettings,
    voices: List<ElevenLabsVoice>,
    quota: ElevenLabsQuota?,
    isBusy: Boolean,
    isSfxBusy: Boolean,
    statusTextBn: String,
    errorTextBn: String,
    onConnect: (String) -> Unit,
    onRefreshVoices: () -> Unit,
    onSelectVoice: (String) -> Unit,
    onSelectModel: (String) -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onDisconnect: () -> Unit,
    onPreviewVoice: (String) -> Unit,
    onGenerateSfx: (String, Float) -> Unit
) {
    val isConnected = settings.elevenLabsApiKey.isNotBlank()
    val activeVoice = voices.firstOrNull { it.voiceId == settings.elevenLabsVoiceId } ?: voices.firstOrNull()
    val activeModelLabel = ELEVENLABS_MODEL_OPTIONS.firstOrNull { it.id == settings.elevenLabsModelId }?.labelBn ?: "Multilingual v2"
    var expanded by remember { mutableStateOf(!isConnected) }
    var keyDraft by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }
    var sfxPrompt by remember { mutableStateOf("") }
    var sfxDurationSec by remember { mutableIntStateOf(3) }

    LaunchedEffect(isConnected) {
        if (isConnected && voices.isEmpty() && !isBusy) {
            onRefreshVoices()
        }
    }

    val badgeColor = if (isConnected && settings.elevenLabsEnabled) PriyaEmerald else PriyaAmber
    val badgeLabel = when {
        isConnected && settings.elevenLabsEnabled -> "সংযুক্ত"
        isConnected -> "পজ করা"
        else -> "সংযুক্ত নয়"
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MidnightCard,
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxWidth()
            .border(1.dp, PriyaSky.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(PriyaSky.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = PriyaSky)
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "ElevenLabs AI ভয়েস কানেক্টর",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = if (isConnected) {
                            "ভয়েস: ${activeVoice?.name ?: "প্রস্তুত"} • মডেল: $activeModelLabel"
                        } else {
                            "মাল্টি-ক্যারেক্টার রিয়ালিস্টিক ভয়েসওভারের জন্য আপনার API কী দিন"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = badgeColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = badgeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = "খুলুন বা বন্ধ করুন",
                    tint = PriyaSky
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "নিরাপত্তা নির্দেশনা: কখনো স্ক্রিনশট বা চ্যাটে API কী শেয়ার করবেন না। ElevenLabs ড্যাশবোর্ডে গিয়ে পুরনো কী ডিলিট করে নতুন কী এখানে পেস্ট করুন — এটি শুধু আপনার ফোনেই সেভ থাকবে।",
                        style = MaterialTheme.typography.bodySmall,
                        color = PriyaAmber
                    )

                    OutlinedTextField(
                        value = keyDraft,
                        onValueChange = { keyDraft = it },
                        label = {
                            Text(if (isConnected) "নতুন API কী দিন (বদলাতে চাইলে)" else "ElevenLabs API Key (sk_...)")
                        },
                        placeholder = { Text("sk_...") },
                        singleLine = true,
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(
                                onClick = { showKey = !showKey },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = if (showKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (showKey) "API কী লুকান" else "API কী দেখুন",
                                    tint = TextSecondary
                                )
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PriyaSky,
                            unfocusedBorderColor = MidnightOutline,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("el_api_key_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                if (keyDraft.isNotBlank()) {
                                    onConnect(keyDraft.trim())
                                    keyDraft = ""
                                } else if (isConnected) {
                                    onRefreshVoices()
                                }
                            },
                            enabled = !isBusy && (keyDraft.isNotBlank() || isConnected),
                            colors = ButtonDefaults.buttonColors(containerColor = PriyaSky, contentColor = MidnightVoid),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("el_connect_button")
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MidnightVoid)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("যাচাই হচ্ছে...")
                            } else {
                                Text(if (keyDraft.isNotBlank() || !isConnected) "সংযোগ ও টেস্ট করুন" else "ভয়েস রিফ্রেশ করুন")
                            }
                        }

                        if (isConnected) {
                            OutlinedButton(
                                onClick = onDisconnect,
                                enabled = !isBusy,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("el_disconnect_button")
                            ) {
                                Icon(Icons.Filled.Delete, contentDescription = null, tint = PriyaRose, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("মুছুন", color = PriyaRose)
                            }
                        }
                    }

                    if (isConnected) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "ভয়েসওভারে ElevenLabs ব্যবহার করুন",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary
                            )
                            Switch(
                                checked = settings.elevenLabsEnabled,
                                onCheckedChange = onToggleEnabled,
                                colors = SwitchDefaults.colors(checkedTrackColor = PriyaEmerald),
                                modifier = Modifier.testTag("el_enabled_switch")
                            )
                        }
                    }

                    if (statusTextBn.isNotBlank()) {
                        Text(statusTextBn, style = MaterialTheme.typography.bodySmall, color = PriyaEmerald)
                    }
                    if (errorTextBn.isNotBlank()) {
                        Text(errorTextBn, style = MaterialTheme.typography.bodySmall, color = PriyaRose)
                    }

                    if (voices.isNotEmpty()) {
                        Text(
                            "ভয়েস নির্বাচন করুন (মাল্টি-ক্যারেক্টার সংলাপে অটোমেটিক আলাদা ভয়েস বসবে):",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            voices.forEach { voice ->
                                val selected = voice.voiceId == (settings.elevenLabsVoiceId.ifBlank { voices.first().voiceId })
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectVoice(voice.voiceId) },
                                    label = {
                                        Text(
                                            text = if (voice.descriptorLabel.isNotBlank()) "${voice.name} (${voice.descriptorLabel})" else voice.name,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = PriyaSky,
                                        selectedLabelColor = MidnightVoid,
                                        containerColor = MidnightSurfaceVariant,
                                        labelColor = TextSecondary
                                    )
                                )
                            }
                        }
                        activeVoice?.let { chosen ->
                            OutlinedButton(
                                onClick = { onPreviewVoice(chosen.voiceId) },
                                enabled = !isBusy,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("el_preview_button")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = PriyaTeal, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("${chosen.name} — টেস্ট শুনুন", color = PriyaTeal)
                            }
                        }
                    }

                    if (isConnected && quota != null && quota.limitCharacters > 0) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MidnightVoid.copy(alpha = 0.5f))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "বাকি ক্রেডিট: ${quota.remainingCharacters} / ${quota.limitCharacters} অক্ষর",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextPrimary
                                )
                                if (quota.tier.isNotBlank()) {
                                    Text(
                                        quota.tier.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PriyaSky
                                    )
                                }
                            }
                            LinearProgressIndicator(
                                progress = { quota.usageFraction },
                                color = if (quota.usageFraction > 0.85f) PriyaRose else PriyaEmerald,
                                trackColor = MidnightSurfaceVariant,
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(6.dp))
                            )
                        }
                    }

                    if (isConnected) {
                        Text("মডেল নির্বাচন করুন:", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ELEVENLABS_MODEL_OPTIONS.forEach { opt ->
                                FilterChip(
                                    selected = settings.elevenLabsModelId == opt.id,
                                    onClick = { onSelectModel(opt.id) },
                                    label = { Text("${opt.labelBn} (${opt.noteBn})") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = PriyaTeal,
                                        selectedLabelColor = MidnightVoid,
                                        containerColor = MidnightSurfaceVariant,
                                        labelColor = TextSecondary
                                    )
                                )
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MidnightVoid.copy(alpha = 0.48f))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "Sound Effects (SFX v2) স্টুডিও",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = PriyaAmber
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                sfxPresetPrompts.forEach { (promptEn, labelBn) ->
                                    FilterChip(
                                        selected = sfxPrompt == promptEn,
                                        onClick = { sfxPrompt = promptEn },
                                        label = { Text(labelBn) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = PriyaAmber,
                                            selectedLabelColor = MidnightVoid,
                                            containerColor = MidnightSurfaceVariant,
                                            labelColor = TextSecondary
                                        )
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = sfxPrompt,
                                onValueChange = { sfxPrompt = it },
                                placeholder = { Text("ইংরেজিতে লিখুন: যেমন epic thunder boom") },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = PriyaAmber,
                                    unfocusedBorderColor = MidnightOutline,
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary
                                ),
                                modifier = Modifier.fillMaxWidth().testTag("el_sfx_input")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(2, 4, 6).forEach { sec ->
                                    FilterChip(
                                        selected = sfxDurationSec == sec,
                                        onClick = { sfxDurationSec = sec },
                                        label = { Text("${sec}s") }
                                    )
                                }
                                Spacer(modifier = Modifier.weight(1f))
                                Button(
                                    onClick = { onGenerateSfx(sfxPrompt.trim(), sfxDurationSec.toFloat()) },
                                    enabled = sfxPrompt.isNotBlank() && !isSfxBusy,
                                    colors = ButtonDefaults.buttonColors(containerColor = PriyaAmber, contentColor = MidnightVoid),
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("el_sfx_generate_button")
                                ) {
                                    if (isSfxBusy) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MidnightVoid)
                                    } else {
                                        Text("SFX শুনুন")
                                    }
                                }
                            }
                        }
                    }

                    if (isConnected && quota != null && quota.limitCharacters > 0) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MidnightVoid.copy(alpha = 0.5f))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "বাকি ক্রেডিট: ${quota.remainingCharacters} / ${quota.limitCharacters} অক্ষর",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextPrimary
                                )
                                if (quota.tier.isNotBlank()) {
                                    Text(
                                        quota.tier.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PriyaSky
                                    )
                                }
                            }
                            LinearProgressIndicator(
                                progress = { quota.usageFraction },
                                color = if (quota.usageFraction > 0.85f) PriyaRose else PriyaEmerald,
                                trackColor = MidnightSurfaceVariant,
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(6.dp))
                            )
                        }
                    }

                    if (isConnected) {
                        Text("মডেল নির্বাচন করুন:", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ELEVENLABS_MODEL_OPTIONS.forEach { opt ->
                                FilterChip(
                                    selected = settings.elevenLabsModelId == opt.id,
                                    onClick = { onSelectModel(opt.id) },
                                    label = { Text("${opt.labelBn} (${opt.noteBn})") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = PriyaTeal,
                                        selectedLabelColor = MidnightVoid,
                                        containerColor = MidnightSurfaceVariant,
                                        labelColor = TextSecondary
                                    )
                                )
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MidnightVoid.copy(alpha = 0.48f))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "Sound Effects (SFX v2) স্টুডিও",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = PriyaAmber
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                sfxPresetPrompts.forEach { (promptEn, labelBn) ->
                                    FilterChip(
                                        selected = sfxPrompt == promptEn,
                                        onClick = { sfxPrompt = promptEn },
                                        label = { Text(labelBn) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = PriyaAmber,
                                            selectedLabelColor = MidnightVoid,
                                            containerColor = MidnightSurfaceVariant,
                                            labelColor = TextSecondary
                                        )
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = sfxPrompt,
                                onValueChange = { sfxPrompt = it },
                                placeholder = { Text("ইংরেজিতে লিখুন: যেমন epic thunder boom") },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = PriyaAmber,
                                    unfocusedBorderColor = MidnightOutline,
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary
                                ),
                                modifier = Modifier.fillMaxWidth().testTag("el_sfx_input")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(2, 4, 6).forEach { sec ->
                                    FilterChip(
                                        selected = sfxDurationSec == sec,
                                        onClick = { sfxDurationSec = sec },
                                        label = { Text("${sec}s") }
                                    )
                                }
                                Spacer(modifier = Modifier.weight(1f))
                                Button(
                                    onClick = { onGenerateSfx(sfxPrompt.trim(), sfxDurationSec.toFloat()) },
                                    enabled = sfxPrompt.isNotBlank() && !isSfxBusy,
                                    colors = ButtonDefaults.buttonColors(containerColor = PriyaAmber, contentColor = MidnightVoid),
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("el_sfx_generate_button")
                                ) {
                                    if (isSfxBusy) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MidnightVoid)
                                    } else {
                                        Text("SFX শুনুন")
                                    }
                                }
                            }
                        }
                    }

                    Text(
                        "টিপস: ফ্রি প্ল্যানে মাসিক ক্যারেক্টার লিমিট থাকে। ক্রেডিট শেষ বা অফলাইন হলে অ্যাপ স্বয়ংক্রিয়ভাবে built-in অ্যান্ড্রয়েড ভয়েস ব্যবহার করবে।",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}
