package com.example.ui.screens.hub

import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VideoFile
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
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.Monitor2DCharacterMood
import com.example.data.Monitor2DDiagramType
import com.example.data.Monitor2DExplainerProject
import com.example.data.Monitor2DScene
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
import kotlinx.coroutines.delay
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun Monitor2DAnimationStage(
    project: Monitor2DExplainerProject,
    isGenerating: Boolean,
    isExportingMp4: Boolean,
    exportProgress: Float,
    isPlayingSynced: Boolean,
    syncedSceneIndex: Int,
    isVoiceSpeaking: Boolean,
    statusBn: String,
    onStartSyncedPlayback: (Int, Boolean) -> Unit,
    onSelectSceneStep: (Int) -> Unit,
    onSpeakText: (String) -> Unit,
    onPlayAllAudio: () -> Unit,
    onStopAudio: () -> Unit,
    onExportMp4: () -> Unit,
    onSaveMp4ToGallery: () -> Unit,
    onShareMp4: () -> Unit,
    onRefineExplainer: (String) -> Unit
) {
    val scenes = project.scenes
    var isMuted by remember { mutableStateOf(false) }
    var showRealMp4 by remember(project.id) { mutableStateOf(false) }
    var refineInput by remember(project.id) { mutableStateOf("") }

    val hasMp4File = project.exportedVideoPath.isNotBlank() && File(project.exportedVideoPath).exists()
    val safeIdx = syncedSceneIndex.coerceIn(0, (scenes.size - 1).coerceAtLeast(0))
    val activeScene = scenes.getOrNull(safeIdx)

    DisposableEffect(project.id) {
        onDispose { onStopAudio() }
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MidnightCard,
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxWidth()
            .border(1.dp, PriyaTeal.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = project.question,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitle = buildString {
                        append("${scenes.size}টি 2D ধাপ")
                        if (project.usedVoiceLabelBn.isNotBlank()) {
                            append(" • ").append(project.usedVoiceLabelBn)
                        }
                    }
                    Text(text = subtitle, style = MaterialTheme.typography.labelSmall, color = PriyaTeal)
                }

                if (hasMp4File) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = !showRealMp4,
                            onClick = { showRealMp4 = false },
                            label = { Text("2D স্টেজ", style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PriyaTeal,
                                selectedLabelColor = MidnightVoid,
                                containerColor = MidnightSurfaceVariant,
                                labelColor = TextPrimary
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("monitor_mode_stage_chip")
                        )
                        FilterChip(
                            selected = showRealMp4,
                            onClick = {
                                onStopAudio()
                                showRealMp4 = true
                            },
                            label = { Text("MP4 (ভয়েস সহ)", style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PriyaEmerald,
                                selectedLabelColor = MidnightVoid,
                                containerColor = MidnightSurfaceVariant,
                                labelColor = TextPrimary
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("monitor_mode_mp4_chip")
                        )
                    }
                }
            }

            if (isPlayingSynced || statusBn.isNotBlank()) {
                val frac = if (scenes.isNotEmpty()) (safeIdx + 1).toFloat() / scenes.size.toFloat() else 0f
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isPlayingSynced) {
                                "🎙️ রিয়েল-টাইমে ভয়েস + 2D চলছে (${safeIdx + 1}/${scenes.size})"
                            } else {
                                statusBn
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isPlayingSynced) PriyaEmerald else PriyaSky,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (activeScene != null && activeScene.audioDurationMs > 0L) {
                            val sec = activeScene.audioDurationMs / 1000L
                            val tenths = (activeScene.audioDurationMs % 1000L) / 100L
                            Text(
                                text = "${sec}.${tenths}s",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                    if (isPlayingSynced) {
                        LinearProgressIndicator(
                            progress = { frac.coerceIn(0f, 1f) },
                            color = PriyaEmerald,
                            trackColor = MidnightSurfaceVariant,
                            modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(4.dp))
                        )
                    }
                }
            }

            // Stage Box (Interactive 2D Vector Animator OR Native MP4 VideoView with real voice track)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MidnightVoid)
                    .border(1.dp, MidnightOutline, RoundedCornerShape(16.dp))
            ) {
                if (showRealMp4 && hasMp4File) {
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                val controller = MediaController(ctx)
                                controller.setAnchorView(this)
                                setMediaController(controller)
                                setVideoURI(Uri.fromFile(File(project.exportedVideoPath)))
                                setOnPreparedListener { mp ->
                                    mp.isLooping = false
                                    start()
                                }
                            }
                        },
                        update = { view ->
                            val targetUri = Uri.fromFile(File(project.exportedVideoPath))
                            if (view.tag != targetUri.toString()) {
                                view.tag = targetUri.toString()
                                view.setVideoURI(targetUri)
                                view.start()
                            }
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("monitor_2d_mp4_videoview")
                    )
                } else if (activeScene != null) {
                    Interactive2DAnimatorCanvas(
                        scene = activeScene,
                        totalScenes = scenes.size,
                        isPlaying = isPlayingSynced || isVoiceSpeaking,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("2D দৃশ্য লোড হচ্ছে...", color = TextSecondary)
                    }
                }
            }

            // Playback controls for Interactive 2D Stage
            if (!showRealMp4 && scenes.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                val prev = if (safeIdx - 1 >= 0) safeIdx - 1 else scenes.lastIndex
                                onSelectSceneStep(prev)
                            },
                            modifier = Modifier.testTag("monitor_2d_prev_btn")
                        ) {
                            Icon(Icons.Filled.SkipPrevious, contentDescription = "আগের ধাপ", tint = TextPrimary)
                        }
                        IconButton(
                            onClick = {
                                if (isPlayingSynced) {
                                    onStopAudio()
                                } else {
                                    onStartSyncedPlayback(safeIdx, isMuted)
                                }
                            },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(PriyaTeal)
                                .testTag("monitor_2d_play_pause_btn")
                        ) {
                            Icon(
                                imageVector = if (isPlayingSynced) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                contentDescription = if (isPlayingSynced) "থামান" else "ভয়েস ও 2D প্লে",
                                tint = MidnightVoid
                            )
                        }
                        IconButton(
                            onClick = {
                                val next = if (safeIdx + 1 < scenes.size) safeIdx + 1 else 0
                                onSelectSceneStep(next)
                            },
                            modifier = Modifier.testTag("monitor_2d_next_btn")
                        ) {
                            Icon(Icons.Filled.SkipNext, contentDescription = "পরবর্তী ধাপ", tint = TextPrimary)
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                isMuted = !isMuted
                                if (isMuted) {
                                    onStopAudio()
                                } else if (!isPlayingSynced) {
                                    onStartSyncedPlayback(safeIdx, false)
                                }
                            },
                            modifier = Modifier.testTag("monitor_2d_mute_btn")
                        ) {
                            Icon(
                                imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (isMuted) "আনমিউট" else "মিউট",
                                tint = if (isMuted) TextSecondary else PriyaTeal
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                isMuted = false
                                onStartSyncedPlayback(0, false)
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("monitor_2d_play_all_voice_btn")
                        ) {
                            Text("শুরু থেকে প্লে", style = MaterialTheme.typography.labelMedium, color = PriyaAmber)
                        }
                    }
                }

                // Step pills selector
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    scenes.forEachIndexed { idx, sc ->
                        FilterChip(
                            selected = idx == safeIdx,
                            onClick = {
                                isMuted = false
                                onStartSyncedPlayback(idx, false)
                            },
                            label = {
                                Text(
                                    text = "${sc.stepNumber}. ${sc.titleBn.take(18)}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(sc.accentHex),
                                selectedLabelColor = MidnightVoid,
                                containerColor = MidnightSurfaceVariant,
                                labelColor = TextPrimary
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("monitor_scene_chip_$idx")
                        )
                    }
                }
            }

            // Export to real H.264 MP4 + Gallery Save + Share
            if (isExportingMp4) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "2D অ্যানিমেটেড MP4 ভিডিও রেন্ডার হচ্ছে (${(exportProgress * 100).toInt()}%)...",
                        style = MaterialTheme.typography.labelMedium,
                        color = PriyaAmber
                    )
                    LinearProgressIndicator(
                        progress = { exportProgress.coerceIn(0f, 1f) },
                        color = PriyaAmber,
                        trackColor = MidnightSurfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onExportMp4,
                    enabled = !isExportingMp4 && scenes.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = PriyaAmber, contentColor = MidnightVoid),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("monitor_export_mp4_btn")
                ) {
                    if (isExportingMp4) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MidnightVoid)
                    } else {
                        Icon(Icons.Filled.MovieCreation, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (hasMp4File) "নতুন 2D MP4 বানান" else "2D MP4 ভিডিও তৈরি")
                }

                if (hasMp4File) {
                    OutlinedButton(
                        onClick = onSaveMp4ToGallery,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("monitor_save_gallery_btn")
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = "গ্যালারিতে সেভ", tint = PriyaEmerald, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("সেভ", color = PriyaEmerald)
                    }
                    OutlinedButton(
                        onClick = onShareMp4,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("monitor_share_mp4_btn")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = "শেয়ার করুন", tint = PriyaSky, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Grounded Web Sources (clickable to inspect live sources)
            if (project.webSources.isNotEmpty()) {
                val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("🌐 সূত্র:", style = MaterialTheme.typography.labelSmall, color = PriyaSky)
                    project.webSources.forEachIndexed { idx, src ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MidnightSurfaceVariant,
                            onClick = {
                                val target = if (src.startsWith("http://") || src.startsWith("https://")) {
                                    src
                                } else {
                                    "https://www.google.com/search?q=" + android.net.Uri.encode("${project.question} $src")
                                }
                                runCatching { uriHandler.openUri(target) }
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("monitor_web_source_$idx")
                        ) {
                            Text(
                                text = "🔗 $src",
                                style = MaterialTheme.typography.labelSmall,
                                color = PriyaSky,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // Follow-up AI Director Refinement Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = refineInput,
                    onValueChange = { refineInput = it },
                    placeholder = {
                        Text(
                            "যেমন: ৩ নম্বর ধাপটা আরও সহজ করে 2D ডায়াগ্রাম দেখাও",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PriyaTeal,
                        unfocusedBorderColor = MidnightOutline,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("monitor_refine_input")
                )
                Button(
                    onClick = {
                        val txt = refineInput.trim()
                        if (txt.isNotEmpty()) {
                            refineInput = ""
                            onRefineExplainer(txt)
                        }
                    },
                    enabled = !isGenerating && refineInput.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = PriyaTeal, contentColor = MidnightVoid),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("monitor_refine_submit_btn")
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("সংশোধন")
                }
            }
        }
    }
}

@Composable
private fun Interactive2DAnimatorCanvas(
    scene: Monitor2DScene,
    totalScenes: Int,
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    val accentColor = Color(scene.accentHex)
    val transition = rememberInfiniteTransition(label = "monitor2dAnim")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )
    val t = if (isPlaying) phase else 0.35f
    val nodes = scene.nodeLabels.ifEmpty { listOf(scene.titleBn, "বিশ্লেষণ", "সমাধান") }.take(4)

    Box(
        modifier = modifier.background(
            Brush.linearGradient(
                listOf(Color(0xFF050B18), Color(0xFF0C1930), accentColor.copy(alpha = 0.22f))
            )
        )
    ) {
        // Cyber grid + Animated 2D Vector Presenter Character
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = 34.dp.toPx()
            val gridColor = accentColor.copy(alpha = 0.10f)
            var x = 0f
            while (x < size.width) {
                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                x += step
            }
            var y = 0f
            while (y < size.height) {
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                y += step
            }

            // Left 2D Character Rig
            val bob = (sin(t * 2.0 * PI) * 4.dp.toPx()).toFloat()
            val cx = size.width * 0.16f
            val cy = size.height * 0.44f + bob

            drawCircle(accentColor.copy(alpha = 0.18f), radius = 44.dp.toPx(), center = Offset(cx, cy))
            drawCircle(accentColor.copy(alpha = 0.55f), radius = 34.dp.toPx(), center = Offset(cx, cy), style = Stroke(2f))

            // Torso
            drawRoundRect(
                color = Color(0xFF1E293B),
                topLeft = Offset(cx - 18.dp.toPx(), cy + 12.dp.toPx()),
                size = Size(36.dp.toPx(), 34.dp.toPx()),
                cornerRadius = CornerRadius(14.dp.toPx())
            )
            drawRoundRect(
                color = accentColor,
                topLeft = Offset(cx - 18.dp.toPx(), cy + 12.dp.toPx()),
                size = Size(36.dp.toPx(), 34.dp.toPx()),
                cornerRadius = CornerRadius(14.dp.toPx()),
                style = Stroke(2.2f)
            )

            // Animated Arm pointing toward right diagram board
            val armSwing = (sin(t * 4.0 * PI) * 5.dp.toPx()).toFloat()
            val handEnd = when (scene.characterMood) {
                Monitor2DCharacterMood.CELEBRATE, Monitor2DCharacterMood.EXCITED ->
                    Offset(cx + 30.dp.toPx(), cy - 10.dp.toPx() + armSwing)
                Monitor2DCharacterMood.THINKING ->
                    Offset(cx + 12.dp.toPx(), cy + 8.dp.toPx())
                else ->
                    Offset(cx + 36.dp.toPx(), cy + 10.dp.toPx() + armSwing * 0.6f)
            }
            drawLine(
                color = accentColor,
                start = Offset(cx + 14.dp.toPx(), cy + 20.dp.toPx()),
                end = handEnd,
                strokeWidth = 5.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(Color(0xFFFDE68A), radius = 4.dp.toPx(), center = handEnd)

            // Cute anime ears
            drawRoundRect(
                color = accentColor,
                topLeft = Offset(cx - 14.dp.toPx(), cy - 36.dp.toPx()),
                size = Size(8.dp.toPx(), 20.dp.toPx()),
                cornerRadius = CornerRadius(4.dp.toPx())
            )
            drawRoundRect(
                color = accentColor,
                topLeft = Offset(cx + 6.dp.toPx(), cy - 36.dp.toPx()),
                size = Size(8.dp.toPx(), 20.dp.toPx()),
                cornerRadius = CornerRadius(4.dp.toPx())
            )

            // Head
            drawCircle(Color(0xFFFFE4C4), radius = 19.dp.toPx(), center = Offset(cx, cy - 6.dp.toPx()))
            val hairPath = Path().apply {
                addArc(
                    Rect(cx - 19.5.dp.toPx(), cy - 26.dp.toPx(), cx + 19.5.dp.toPx(), cy + 6.dp.toPx()),
                    startAngleDegrees = 185f,
                    sweepAngleDegrees = 170f
                )
            }
            drawPath(hairPath, color = Color(0xFF0F172A))

            // Blinking Eyes
            val isBlinking = t in 0.44f..0.52f
            val eyeY = cy - 6.dp.toPx()
            if (isBlinking) {
                drawLine(Color(0xFF0F172A), Offset(cx - 10.dp.toPx(), eyeY), Offset(cx - 4.dp.toPx(), eyeY), strokeWidth = 2.5f)
                drawLine(Color(0xFF0F172A), Offset(cx + 4.dp.toPx(), eyeY), Offset(cx + 10.dp.toPx(), eyeY), strokeWidth = 2.5f)
            } else {
                drawCircle(Color(0xFF0F172A), radius = 2.6.dp.toPx(), center = Offset(cx - 7.dp.toPx(), eyeY))
                drawCircle(Color(0xFF0F172A), radius = 2.6.dp.toPx(), center = Offset(cx + 7.dp.toPx(), eyeY))
            }

            // Speaking Mouth pulse
            val mouthH = 2.dp.toPx() + abs(sin(t * 7.0 * PI)).toFloat() * 4.dp.toPx()
            drawOval(
                color = Color(0xFFFB7185),
                topLeft = Offset(cx - 4.5.dp.toPx(), cy + 2.dp.toPx()),
                size = Size(9.dp.toPx(), mouthH)
            )
        }

        // Foreground Compose Overlay: Header Pill + 2D Diagram Nodes + Bottom Bengali Subtitles
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(shape = RoundedCornerShape(12.dp), color = accentColor) {
                    Text(
                        text = "ধাপ ${scene.stepNumber}/$totalScenes • ${scene.titleBn}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MidnightVoid,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Surface(shape = RoundedCornerShape(10.dp), color = Color(0xAA0F172A)) {
                    Text(
                        text = scene.diagramType.labelBn,
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

            // Right-side 2D Interactive Flow Nodes (offset to leave space for 2D presenter on left)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 94.dp, end = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val activeNode = ((t * nodes.size).toInt()).coerceIn(0, nodes.size - 1)
                nodes.forEachIndexed { idx, label ->
                    val highlighted = idx == activeNode
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (highlighted) Color(0xE6132944) else Color(0xCC0C182E),
                        modifier = Modifier
                            .weight(1f)
                            .border(
                                width = if (highlighted) 1.8.dp else 1.dp,
                                color = if (highlighted) accentColor else Color(0x6694A3B8),
                                shape = RoundedCornerShape(12.dp)
                            )
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (highlighted) accentColor else Color(0xFF334155)
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (highlighted) MidnightVoid else TextPrimary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = TextPrimary,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (idx < nodes.lastIndex) {
                        Text(
                            text = "➜",
                            color = accentColor,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Bottom Glass Narration Subtitle Card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xD9071020),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, accentColor.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
            ) {
                Text(
                    text = scene.narrationBn,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextPrimary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }
        }
    }
}
