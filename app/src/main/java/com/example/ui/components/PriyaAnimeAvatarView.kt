package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.LiveVoiceState
import com.example.ui.theme.MidnightCard
import com.example.ui.theme.MidnightVoid
import com.example.ui.theme.PriyaAmber
import com.example.ui.theme.PriyaRose
import com.example.ui.theme.PriyaTeal
import kotlinx.coroutines.delay

@Composable
fun PriyaAnimeAvatarView(
    liveState: LiveVoiceState,
    modifier: Modifier = Modifier,
    size: Dp = 100.dp,
    showMicBadge: Boolean = false,
    hasMicPermission: Boolean = true
) {
    val isSpeaking = liveState is LiveVoiceState.Speaking
    val isListening = liveState is LiveVoiceState.Listening
    val isThinking = liveState is LiveVoiceState.ProcessingTool || liveState is LiveVoiceState.Connecting
    val isLive = liveState !is LiveVoiceState.Idle && liveState !is LiveVoiceState.Error

    val blinkAnim = remember { Animatable(1f) }
    val speakAnim = remember { Animatable(0f) }
    val breathAnim = remember { Animatable(0f) }

    // Breathing wave
    LaunchedEffect(Unit) {
        breathAnim.animateTo(
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            )
        )
    }

    // Natural occasional blinking
    LaunchedEffect(Unit) {
        while (true) {
            delay(3200)
            blinkAnim.animateTo(0.08f, animationSpec = tween(85))
            blinkAnim.animateTo(1f, animationSpec = tween(110))
            delay(1600)
            blinkAnim.animateTo(0.08f, animationSpec = tween(85))
            blinkAnim.animateTo(1f, animationSpec = tween(110))
        }
    }

    // Speaking lip-sync animation
    LaunchedEffect(isSpeaking) {
        if (isSpeaking) {
            speakAnim.animateTo(
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(190, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                )
            )
        } else {
            speakAnim.animateTo(0f, animationSpec = tween(150))
        }
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        // Main Avatar Circle
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color(0xFF2C194D), Color(0xFF100720)),
                        radius = size.value * 2f
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(size * 0.92f)) {
                val w = this.size.width
                val h = this.size.height
                val cx = w / 2f
                val cy = h / 2f
                val breath = breathAnim.value

                // 1. Magical Aura Glow
                val auraRadius = (w * 0.46f) + (breath * 4f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            if (isSpeaking) PriyaAmber.copy(alpha = 0.32f) else PriyaTeal.copy(alpha = 0.28f),
                            Color(0xFF8B5CF6).copy(alpha = 0.18f),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = auraRadius
                    ),
                    radius = auraRadius,
                    center = Offset(cx, cy)
                )

                // 2. Anime Back Hair (Flowing Twin Hair locks)
                val hairDark = Color(0xFF3B2064)
                val hairBackL = Path().apply {
                    moveTo(cx - w * 0.32f, cy - h * 0.05f)
                    cubicTo(cx - w * 0.44f, cy + h * 0.22f, cx - w * 0.36f, cy + h * 0.44f, cx - w * 0.25f, cy + h * 0.46f)
                    cubicTo(cx - w * 0.20f, cy + h * 0.26f, cx - w * 0.26f, cy + h * 0.06f, cx - w * 0.32f, cy - h * 0.05f)
                    close()
                }
                drawPath(hairBackL, hairDark)

                val hairBackR = Path().apply {
                    moveTo(cx + w * 0.32f, cy - h * 0.05f)
                    cubicTo(cx + w * 0.44f, cy + h * 0.22f, cx + w * 0.36f, cy + h * 0.44f, cx + w * 0.25f, cy + h * 0.46f)
                    cubicTo(cx + w * 0.20f, cy + h * 0.26f, cx + w * 0.26f, cy + h * 0.06f, cx + w * 0.32f, cy - h * 0.05f)
                    close()
                }
                drawPath(hairBackR, hairDark)

                // 3. Anime Head / Face Shape (Cute pointed chin & cheeks)
                val facePath = Path().apply {
                    moveTo(cx, cy - h * 0.32f)
                    cubicTo(cx + w * 0.30f, cy - h * 0.32f, cx + w * 0.28f, cy + h * 0.08f, cx + w * 0.15f, cy + h * 0.27f)
                    cubicTo(cx + w * 0.04f, cy + h * 0.37f, cx - w * 0.04f, cy + h * 0.37f, cx - w * 0.15f, cy + h * 0.27f)
                    cubicTo(cx - w * 0.28f, cy + h * 0.08f, cx - w * 0.30f, cy - h * 0.32f, cx, cy - h * 0.32f)
                    close()
                }
                drawPath(
                    path = facePath,
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFFFFEEED), Color(0xFFFFDCD8))
                    )
                )

                // 4. Cheerful Anime Blush Cheeks
                drawCircle(
                    color = Color(0xFFFF859B).copy(alpha = 0.42f),
                    radius = w * 0.085f,
                    center = Offset(cx - w * 0.16f, cy + h * 0.11f)
                )
                drawCircle(
                    color = Color(0xFFFF859B).copy(alpha = 0.42f),
                    radius = w * 0.085f,
                    center = Offset(cx + w * 0.16f, cy + h * 0.11f)
                )

                // 5. Big Expressive Anime Eyes
                val eyeY = cy - h * 0.04f
                val eyeWidth = w * 0.11f
                val eyeHeight = h * 0.13f * blinkAnim.value

                // Left Eye Base
                val leftCenter = Offset(cx - w * 0.14f, eyeY)
                drawOval(
                    color = Color(0xFF191024),
                    topLeft = Offset(leftCenter.x - eyeWidth / 2f, leftCenter.y - eyeHeight / 2f),
                    size = Size(eyeWidth, eyeHeight)
                )
                if (blinkAnim.value > 0.35f) {
                    // Iris Gradient
                    drawOval(
                        brush = Brush.verticalGradient(
                            listOf(Color(0xFF00E5FF), Color(0xFF00B0FF), Color(0xFF651FFF))
                        ),
                        topLeft = Offset(leftCenter.x - eyeWidth * 0.38f, leftCenter.y - eyeHeight * 0.36f),
                        size = Size(eyeWidth * 0.76f, eyeHeight * 0.74f)
                    )
                    // Pupil
                    drawCircle(
                        color = Color(0xFF0C0714),
                        radius = w * 0.024f,
                        center = leftCenter
                    )
                    // Sparkle Highlights
                    drawCircle(
                        color = Color.White,
                        radius = w * 0.016f,
                        center = Offset(leftCenter.x - w * 0.02f, leftCenter.y - h * 0.024f)
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.8f),
                        radius = w * 0.009f,
                        center = Offset(leftCenter.x + w * 0.02f, leftCenter.y + h * 0.018f)
                    )
                }

                // Right Eye Base
                val rightCenter = Offset(cx + w * 0.14f, eyeY)
                drawOval(
                    color = Color(0xFF191024),
                    topLeft = Offset(rightCenter.x - eyeWidth / 2f, rightCenter.y - eyeHeight / 2f),
                    size = Size(eyeWidth, eyeHeight)
                )
                if (blinkAnim.value > 0.35f) {
                    // Iris Gradient
                    drawOval(
                        brush = Brush.verticalGradient(
                            listOf(Color(0xFF00E5FF), Color(0xFF00B0FF), Color(0xFF651FFF))
                        ),
                        topLeft = Offset(rightCenter.x - eyeWidth * 0.38f, rightCenter.y - eyeHeight * 0.36f),
                        size = Size(eyeWidth * 0.76f, eyeHeight * 0.74f)
                    )
                    // Pupil
                    drawCircle(
                        color = Color(0xFF0C0714),
                        radius = w * 0.024f,
                        center = rightCenter
                    )
                    // Sparkle Highlights
                    drawCircle(
                        color = Color.White,
                        radius = w * 0.016f,
                        center = Offset(rightCenter.x - w * 0.02f, rightCenter.y - h * 0.024f)
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.8f),
                        radius = w * 0.009f,
                        center = Offset(rightCenter.x + w * 0.02f, rightCenter.y + h * 0.018f)
                    )
                }

                // Eyelash Lines
                drawLine(
                    color = Color(0xFF2E174D),
                    start = Offset(leftCenter.x - eyeWidth * 0.6f, leftCenter.y - eyeHeight * 0.55f),
                    end = Offset(leftCenter.x + eyeWidth * 0.6f, leftCenter.y - eyeHeight * 0.55f),
                    strokeWidth = 3f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = Color(0xFF2E174D),
                    start = Offset(rightCenter.x - eyeWidth * 0.6f, rightCenter.y - eyeHeight * 0.55f),
                    end = Offset(rightCenter.x + eyeWidth * 0.6f, rightCenter.y - eyeHeight * 0.55f),
                    strokeWidth = 3f,
                    cap = StrokeCap.Round
                )

                // 6. Reactive Mouth
                val mouthY = cy + h * 0.17f
                if (isSpeaking) {
                    val mouthH = h * 0.045f + (speakAnim.value * h * 0.055f)
                    drawOval(
                        color = Color(0xFFE11D48),
                        topLeft = Offset(cx - w * 0.052f, mouthY - mouthH / 2f),
                        size = Size(w * 0.104f, mouthH)
                    )
                } else if (isThinking) {
                    drawCircle(
                        color = Color(0xFFE11D48),
                        radius = w * 0.026f,
                        center = Offset(cx, mouthY)
                    )
                } else {
                    val smilePath = Path().apply {
                        moveTo(cx - w * 0.052f, mouthY)
                        quadraticBezierTo(cx, mouthY + h * 0.038f, cx + w * 0.052f, mouthY)
                    }
                    drawPath(
                        path = smilePath,
                        color = Color(0xFFBE123C),
                        style = Stroke(width = 3.5f, cap = StrokeCap.Round)
                    )
                }

                // 7. Anime Front Bangs & Side Locks
                val hairFrontColor = Color(0xFF5B21B6)
                val bangs = Path().apply {
                    moveTo(cx - w * 0.32f, cy - h * 0.30f)
                    cubicTo(cx - w * 0.20f, cy - h * 0.12f, cx - w * 0.05f, cy - h * 0.18f, cx, cy - h * 0.07f)
                    cubicTo(cx + w * 0.05f, cy - h * 0.18f, cx + w * 0.20f, cy - h * 0.12f, cx + w * 0.32f, cy - h * 0.30f)
                    cubicTo(cx + w * 0.25f, cy - h * 0.38f, cx - w * 0.25f, cy - h * 0.38f, cx - w * 0.32f, cy - h * 0.30f)
                    close()
                }
                drawPath(bangs, hairFrontColor)

                // Side framing strands
                val lockL = Path().apply {
                    moveTo(cx - w * 0.30f, cy - h * 0.25f)
                    cubicTo(cx - w * 0.37f, cy - h * 0.05f, cx - w * 0.33f, cy + h * 0.24f, cx - w * 0.25f, cy + h * 0.33f)
                    cubicTo(cx - w * 0.27f, cy + h * 0.14f, cx - w * 0.29f, cy - h * 0.05f, cx - w * 0.30f, cy - h * 0.25f)
                    close()
                }
                drawPath(lockL, hairFrontColor)

                val lockR = Path().apply {
                    moveTo(cx + w * 0.30f, cy - h * 0.25f)
                    cubicTo(cx + w * 0.37f, cy - h * 0.05f, cx + w * 0.33f, cy + h * 0.24f, cx + w * 0.25f, cy + h * 0.33f)
                    cubicTo(cx + w * 0.27f, cy + h * 0.14f, cx + w * 0.29f, cy - h * 0.05f, cx + w * 0.30f, cy - h * 0.25f)
                    close()
                }
                drawPath(lockR, hairFrontColor)
            }
        }

        // Optional Mic badge at bottom-right corner when placed in mic position
        if (showMicBadge) {
            Surface(
                shape = CircleShape,
                color = if (isLive) PriyaRose else PriyaTeal,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .size(size * 0.32f)
                    .align(Alignment.BottomEnd)
                    .offset(x = 2.dp, y = 2.dp)
                    .border(2.dp, MidnightVoid, CircleShape)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = when {
                            !hasMicPermission -> Icons.Filled.MicOff
                            isLive -> Icons.Filled.Stop
                            else -> Icons.Filled.Mic
                        },
                        contentDescription = if (isLive) "লাইভ সেশন থামান" else "লাইভ ভয়েস শুরু করুন",
                        tint = MidnightVoid,
                        modifier = Modifier.size(size * 0.18f)
                    )
                }
            }
        }
    }
}

