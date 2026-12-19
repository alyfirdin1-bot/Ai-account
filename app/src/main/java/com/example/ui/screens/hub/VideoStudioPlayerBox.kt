package com.example.ui.screens.hub

import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ai.VideoPreviewScene
import com.example.ai.VideoStudioSceneRenderer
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
import kotlinx.coroutines.delay
import java.io.File

/**
 * Dedicated gallery box displaying every created video project with thumbnail preview,
 * MP4 status badge, and one-tap play selection.
 */
@Composable
fun VideoGalleryShelfBox(
    projects: List<VideoStudioProject>,
    activeProjectId: String?,
    onSelectAndPlay: (String) -> Unit
) {
    if (projects.isEmpty()) return

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MidnightCard,
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxWidth()
            .border(1.dp, PriyaTeal.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.VideoFile, contentDescription = null, tint = PriyaTeal)
                    Text(
                        "তৈরি ভিডিওর বক্স (${projects.size}টি ভিডিও)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                }
                Text("ট্যাপ করে প্লে করুন", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                projects.forEach { proj ->
                    val isSelected = proj.id == activeProjectId
                    val hasMp4 = proj.exportedVideoPath.isNotBlank() && File(proj.exportedVideoPath).exists()
                    val thumbBmp = remember(proj.thumbnailPath) {
                        proj.thumbnailPath.takeIf { it.isNotBlank() && File(it).exists() }
                            ?.let { runCatching { BitmapFactory.decodeFile(it) }.getOrNull() }
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MidnightVoid.copy(alpha = 0.72f),
                        modifier = Modifier
                            .width(172.dp)
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) PriyaTeal else MidnightOutline,
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clickable { onSelectAndPlay(proj.id) }
                            .testTag("vs_gallery_item_${proj.id}")
                    ) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(96.dp)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Color(0xFF0A1426), Color(0xFF152946), PriyaTeal.copy(alpha = 0.35f))
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (thumbBmp != null) {
                                    Image(
                                        bitmap = thumbBmp.asImageBitmap(),
                                        contentDescription = proj.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color.Black.copy(alpha = 0.32f))
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) PriyaTeal else Color.Black.copy(alpha = 0.65f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Filled.PlayArrow,
                                        contentDescription = "প্লে করুন",
                                        tint = if (isSelected) MidnightVoid else Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (hasMp4) PriyaEmerald else PriyaSky,
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(6.dp)
                                ) {
                                    Text(
                                        text = if (hasMp4) "MP4 প্রস্তুত" else "প্রিভিউ",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MidnightVoid,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    proj.title,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${proj.platform.labelBn} • ${proj.durationSeconds}s • ${proj.completedCount}/18",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Interactive dark-cinema Video Player Box supporting both:
 * 1) Live Preview playback (animated Ken Burns visuals + Bengali subtitles + voiceover sync)
 * 2) Native MP4 Video playback (real rendered H.264 MP4 played via Android VideoView inside the box)
 */
@Composable
fun VideoTheaterPlayerBox(
    project: VideoStudioProject,
    characterVoices: List<VideoStudioCharacterVoice>,
    isExportingMp4: Boolean,
    exportProgress: Float,
    onSpeakLine: (VideoStudioCharacterVoice) -> Unit,
    onStopVoice: () -> Unit,
    onExportMp4: (String) -> Unit,
    onSaveMp4ToGallery: (String) -> Unit,
    onShareMp4: (String) -> Unit
) {
    val scenes = remember(project.id, project.updatedAtMillis, project.thumbnailPath, characterVoices.size) {
        VideoStudioSceneRenderer.buildScenes(project, characterVoices)
    }
    val hasMp4 = project.exportedVideoPath.isNotBlank() && File(project.exportedVideoPath).exists()
    val isPortrait = project.platform == VideoPlatform.SHORTS_REELS || project.platform == VideoPlatform.TIKTOK

    var useMp4Mode by remember(project.id, hasMp4) { mutableStateOf(hasMp4) }
    var isPlaying by remember(project.id) { mutableStateOf(false) }
    var currentSceneIdx by remember(project.id) { mutableIntStateOf(0) }
    var voiceEnabled by remember { mutableStateOf(true) }
    var mp4ReplaySignal by remember(project.id, project.exportedVideoPath) { mutableIntStateOf(0) }

    val safeSceneIdx = currentSceneIdx.coerceIn(0, (scenes.size - 1).coerceAtLeast(0))
    val activeScene = scenes.getOrNull(safeSceneIdx)

    // Auto-switch to MP4 player right after a successful render finishes
    LaunchedEffect(project.exportedVideoPath) {
        if (project.exportedVideoPath.isNotBlank() && File(project.exportedVideoPath).exists()) {
            isPlaying = false
            onStopVoice()
            useMp4Mode = true
        }
    }

    // Live Preview sequential playback + optional voiceover sync
    LaunchedEffect(isPlaying, safeSceneIdx, useMp4Mode, voiceEnabled, scenes.size) {
        if (!isPlaying || useMp4Mode || activeScene == null) return@LaunchedEffect

        if (voiceEnabled) {
            val matchedVoice = characterVoices.firstOrNull { it.characterName == activeScene.speakerName }
                ?: VideoStudioCharacterVoice(
                    characterName = activeScene.speakerName,
                    dialogueText = activeScene.narrationText,
                    pitch = 1.04f,
                    speechRate = 1.02f,
                    toneLabelBn = "ন্যারেটর"
                )
            onSpeakLine(matchedVoice)
        }
        delay(activeScene.durationMs)
        if (safeSceneIdx + 1 < scenes.size) {
            currentSceneIdx = safeSceneIdx + 1
        } else {
            isPlaying = false
            currentSceneIdx = 0
        }
    }

    DisposableEffect(project.id) {
        onDispose {
            onStopVoice()
        }
    }

    val thumbBmp = remember(project.thumbnailPath) {
        project.thumbnailPath.takeIf { it.isNotBlank() && File(it).exists() }
            ?.let { runCatching { BitmapFactory.decodeFile(it) }.getOrNull() }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "ken_burns")
    val kenBurnsScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale"
    )

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MidnightCard,
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxWidth()
            .border(1.5.dp, PriyaTeal.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Header & Mode Switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.MovieCreation, contentDescription = null, tint = PriyaTeal)
                    Text(
                        "ভিডিও প্লেয়ার বক্স",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = !useMp4Mode,
                        onClick = { useMp4Mode = false },
                        label = { Text("লাইভ প্রিভিউ") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PriyaTeal,
                            selectedLabelColor = MidnightVoid,
                            containerColor = MidnightSurfaceVariant,
                            labelColor = TextSecondary
                        ),
                        modifier = Modifier.testTag("vs_mode_preview")
                    )
                    FilterChip(
                        selected = useMp4Mode,
                        onClick = {
                            isPlaying = false
                            onStopVoice()
                            useMp4Mode = true
                        },
                        enabled = hasMp4,
                        label = { Text(if (hasMp4) "MP4 ভিডিও" else "MP4 নেই") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PriyaEmerald,
                            selectedLabelColor = MidnightVoid,
                            containerColor = MidnightSurfaceVariant,
                            labelColor = TextSecondary
                        ),
                        modifier = Modifier.testTag("vs_mode_mp4")
                    )
                }
            }

            // Main Video Screen Box
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (isPortrait) {
                            Modifier.heightIn(min = 240.dp, max = 380.dp)
                        } else {
                            Modifier.aspectRatio(16f / 9f)
                        }
                    )
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF050B16))
                    .border(1.dp, MidnightOutline, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (useMp4Mode && hasMp4) {
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                val controller = MediaController(ctx)
                                controller.setAnchorView(this)
                                setMediaController(controller)
                                setOnPreparedListener { mp ->
                                    mp.isLooping = false
                                    start()
                                }
                            }
                        },
                        update = { videoView ->
                            val targetUri = Uri.fromFile(File(project.exportedVideoPath))
                            val currentTag = videoView.tag as? String
                            val desiredTag = "${project.exportedVideoPath}|$mp4ReplaySignal"
                            if (currentTag != desiredTag) {
                                videoView.tag = desiredTag
                                videoView.setVideoURI(targetUri)
                                videoView.start()
                            }
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("vs_native_video_view")
                    )
                } else if (activeScene != null) {
                    val accent = Color(activeScene.accentHex)
                    Box(modifier = Modifier.fillMaxSize()) {
                        // Base cinematic gradient
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFF07101E), Color(0xFF10203A), accent.copy(alpha = 0.4f))
                                    )
                                )
                        )

                        // Animated AI thumbnail visual when generated
                        if (thumbBmp != null) {
                            Image(
                                bitmap = thumbBmp.asImageBitmap(),
                                contentDescription = activeScene.titleBn,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        val s = if (isPlaying) kenBurnsScale else 1.0f
                                        scaleX = s
                                        scaleY = s
                                    }
                            )
                        }

                        // Cinematic dark scrim so Bengali text always pops
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        0f to Color.Black.copy(alpha = 0.55f),
                                        0.4f to Color.Black.copy(alpha = 0.25f),
                                        1f to Color.Black.copy(alpha = 0.88f)
                                    )
                                )
                        )

                        // Top overlay pills
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp)
                                .align(Alignment.TopCenter),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(99.dp),
                                color = accent
                            ) {
                                Text(
                                    "${activeScene.index + 1}/${scenes.size} • ${activeScene.titleBn}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MidnightVoid,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(99.dp),
                                color = Color.Black.copy(alpha = 0.55f)
                            ) {
                                Text(
                                    activeScene.motionLabelBn,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        // Center Play button overlay when paused
                        if (!isPlaying) {
                            Box(
                                modifier = Modifier
                                    .size(62.dp)
                                    .align(Alignment.Center)
                                    .clip(CircleShape)
                                    .background(PriyaTeal.copy(alpha = 0.92f))
                                    .clickable { isPlaying = true }
                                    .testTag("vs_center_play_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Filled.PlayArrow,
                                    contentDescription = "ভিডিও প্লে করুন",
                                    tint = MidnightVoid,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }

                        // Bottom live animated Bengali subtitle overlay
                        AnimatedContent(
                            targetState = activeScene,
                            transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(180)) },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(10.dp),
                            label = "scene_subtitle"
                        ) { scene ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xCC07101E),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        scene.speakerName,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = accent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        scene.narrationText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Timeline progress bar for live preview
            if (!useMp4Mode && scenes.isNotEmpty()) {
                LinearProgressIndicator(
                    progress = { ((safeSceneIdx + 1).toFloat() / scenes.size.toFloat()).coerceIn(0f, 1f) },
                    color = PriyaTeal,
                    trackColor = MidnightSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(5.dp))
                )

                // Transport Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    IconButton(
                        onClick = {
                            if (safeSceneIdx > 0) currentSceneIdx = safeSceneIdx - 1
                        },
                        enabled = safeSceneIdx > 0,
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("vs_prev_scene")
                    ) {
                        Icon(Icons.Filled.SkipPrevious, contentDescription = "আগের সিন", tint = TextPrimary)
                    }
                    Surface(
                        shape = CircleShape,
                        color = PriyaTeal,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable {
                                if (isPlaying) {
                                    isPlaying = false
                                    onStopVoice()
                                } else {
                                    isPlaying = true
                                }
                            }
                            .testTag("vs_play_pause_button")
                    ) {
                        Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (isPlaying) "পজ" else "প্লে",
                                tint = MidnightVoid,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            if (safeSceneIdx + 1 < scenes.size) currentSceneIdx = safeSceneIdx + 1
                        },
                        enabled = safeSceneIdx + 1 < scenes.size,
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("vs_next_scene")
                    ) {
                        Icon(Icons.Filled.SkipNext, contentDescription = "পরের সিন", tint = TextPrimary)
                    }
                    IconButton(
                        onClick = {
                            isPlaying = false
                            currentSceneIdx = 0
                            onStopVoice()
                        },
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("vs_stop_preview")
                    ) {
                        Icon(Icons.Filled.Stop, contentDescription = "বন্ধ করুন", tint = PriyaRose)
                    }
                    IconButton(
                        onClick = {
                            voiceEnabled = !voiceEnabled
                            if (!voiceEnabled) onStopVoice()
                        },
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("vs_voice_mute_toggle")
                    ) {
                        Icon(
                            imageVector = if (voiceEnabled) Icons.Filled.VolumeUp else Icons.Filled.VolumeOff,
                            contentDescription = if (voiceEnabled) "ভয়েস বন্ধ করুন" else "ভয়েস চালু করুন",
                            tint = if (voiceEnabled) PriyaEmerald else TextSecondary
                        )
                    }
                }

                // Quick jump scene chips
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    scenes.forEach { sc ->
                        FilterChip(
                            selected = sc.index == safeSceneIdx,
                            onClick = { currentSceneIdx = sc.index },
                            label = { Text("${sc.index + 1}. ${sc.titleBn}") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(sc.accentHex),
                                selectedLabelColor = MidnightVoid,
                                containerColor = MidnightSurfaceVariant,
                                labelColor = TextSecondary
                            )
                        )
                    }
                }
            }

            // Export Progress Bar while encoding MP4
            if (isExportingMp4) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "MP4 ভিডিও তৈরি হচ্ছে...",
                            style = MaterialTheme.typography.labelMedium,
                            color = PriyaAmber
                        )
                        Text(
                            "${(exportProgress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = PriyaAmber,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    LinearProgressIndicator(
                        progress = { exportProgress.coerceIn(0f, 1f) },
                        color = PriyaAmber,
                        trackColor = MidnightSurfaceVariant,
                        modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(7.dp))
                    )
                }
            }

            // Action row: Render MP4 + Save to Gallery + Share MP4
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { onExportMp4(project.id) },
                    enabled = !isExportingMp4,
                    colors = ButtonDefaults.buttonColors(containerColor = PriyaEmerald, contentColor = MidnightVoid),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("vs_export_mp4_button")
                ) {
                    if (isExportingMp4) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MidnightVoid)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("রেন্ডার হচ্ছে...")
                    } else {
                        Icon(Icons.Filled.VideoFile, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (hasMp4) "MP4 পুনরায় বানান" else "MP4 ভিডিও তৈরি করুন", maxLines = 1)
                    }
                }

                if (hasMp4 && useMp4Mode) {
                    IconButton(
                        onClick = { mp4ReplaySignal++ },
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("vs_replay_mp4_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = "আবার প্লে করুন", tint = PriyaTeal)
                    }
                }

                if (hasMp4) {
                    OutlinedButton(
                        onClick = { onSaveMp4ToGallery(project.id) },
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("vs_save_mp4_button")
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = "গ্যালারিতে সেভ", tint = PriyaSky, modifier = Modifier.size(18.dp))
                    }
                    OutlinedButton(
                        onClick = { onShareMp4(project.id) },
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("vs_share_mp4_button")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = "শেয়ার করুন", tint = PriyaAmber, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}
