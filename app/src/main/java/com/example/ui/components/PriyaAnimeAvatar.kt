package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.LiveVoiceState
import kotlinx.coroutines.delay

@Composable
fun PriyaAnimeAvatar(
    liveState: LiveVoiceState,
    modifier: Modifier = Modifier,
    avatarSize: Dp = 130.dp
) {
    val breatheAnim = remember { Animatable(0f) }
    val blinkAnim = remember { Animatable(1f) }
    val speakAnim = remember { Animatable(0f) }

    // Breathing loop
    LaunchedEffect(Unit) {
        breatheAnim.animateTo(
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(2000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            )
        )
    }

    // Blinking loop (occasional random blinks)
    LaunchedEffect(Unit) {
        while (true) {
            delay(3200)
            blinkAnim.animateTo(0.1f, animationSpec = tween(90))
            blinkAnim.animateTo(1f, animationSpec = tween(110))
            delay(1500)
            blinkAnim.animateTo(0.1f, animationSpec = tween(90))
            blinkAnim.animateTo(1f, animationSpec = tween(110))
        }
    }

    // Speaking mouth animation loop when speaking or thinking
    val isSpeaking = liveState is LiveVoiceState.Speaking
    val isThinking = liveState is LiveVoiceState.Listening || liveState is LiveVoiceState.Connecting || liveState is LiveVoiceState.ProcessingTool
    
    LaunchedEffect(isSpeaking) {
        if (isSpeaking) {
            speakAnim.animateTo(
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(180, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                )
            )
        } else {
            speakAnim.animateTo(0f, animationSpec = tween(200))
        }
    }

    Box(
        modifier = modifier.size(avatarSize),
        contentAlignment = Alignment.Center
    ) {
        val breathVal = breatheAnim.value
        val blinkVal = blinkAnim.value
        val speakVal = speakAnim.value

        Canvas(modifier = Modifier.size(avatarSize)) {

            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h / 2f

            // 1. Magical Aura Glow background
            val auraRadius = (w * 0.44f) + (breathVal * 6f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF00E676).copy(alpha = 0.35f),
                        Color(0xFF00B0FF).copy(alpha = 0.18f),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = auraRadius
                ),
                radius = auraRadius,
                center = Offset(cx, cy)
            )

            // 2. Anime Hair Back Layer (Dark Indigo/Violet flowing strands)
            val hairBackPath = Path().apply {
                moveTo(cx - w * 0.32f, cy - h * 0.05f)
                cubicTo(cx - w * 0.45f, cy + h * 0.2f, cx - w * 0.38f, cy + h * 0.42f, cx - w * 0.28f, cy + h * 0.45f)
                cubicTo(cx - w * 0.22f, cy + h * 0.25f, cx - w * 0.28f, cy + h * 0.05f, cx - w * 0.32f, cy - h * 0.05f)
                close()
            }
            drawPath(hairBackPath, color = Color(0xFF281C4A))

            val hairBackPathRight = Path().apply {
                moveTo(cx + w * 0.32f, cy - h * 0.05f)
                cubicTo(cx + w * 0.45f, cy + h * 0.2f, cx + w * 0.38f, cy + h * 0.42f, cx + w * 0.28f, cy + h * 0.45f)
                cubicTo(cx + w * 0.22f, cy + h * 0.25f, cx + w * 0.28f, cy + h * 0.05f, cx + w * 0.32f, cy - h * 0.05f)
                close()
            }
            drawPath(hairBackPathRight, color = Color(0xFF281C4A))

            // 3. Face Base (Soft Anime Chin & Cheeks)
            val facePath = Path().apply {
                moveTo(cx, cy - h * 0.32f) // top head
                cubicTo(cx + w * 0.32f, cy - h * 0.32f, cx + w * 0.30f, cy + h * 0.08f, cx + w * 0.16f, cy + h * 0.28f) // right cheek to chin
                cubicTo(cx + w * 0.05f, cy + h * 0.38f, cx - w * 0.05f, cy + h * 0.38f, cx - w * 0.16f, cy + h * 0.28f) // chin curve
                cubicTo(cx - w * 0.30f, cy + h * 0.08f, cx - w * 0.32f, cy - h * 0.32f, cx, cy - h * 0.32f) // left cheek to top
                close()
            }
            drawPath(
                path = facePath,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFFFEEED), Color(0xFFFFD8D5))
                )
            )
            // Soft Blush on Cheeks
            drawCircle(
                color = Color(0xFFFF8A80).copy(alpha = 0.32f),
                radius = w * 0.09f,
                center = Offset(cx - w * 0.16f, cy + h * 0.11f)
            )
            drawCircle(
                color = Color(0xFFFF8A80).copy(alpha = 0.32f),
                radius = w * 0.09f,
                center = Offset(cx + w * 0.16f, cy + h * 0.11f)
            )

            // 4. Anime Eyes (Big Expressive Cyan/Teal Eyes with Sparkle)
            val eyeY = cy - h * 0.03f
            val eyeWidth = w * 0.11f
            val eyeHeight = h * 0.14f * blinkVal

            // Left Eye
            val leftEyeCenter = Offset(cx - w * 0.14f, eyeY)
            drawOval(
                color = Color(0xFF1A1A1A),
                topLeft = Offset(leftEyeCenter.x - eyeWidth / 2f, leftEyeCenter.y - eyeHeight / 2f),
                size = Size(eyeWidth, eyeHeight)
            )
            if (blinkVal > 0.3f) {
                // Iris Gradient
                drawOval(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFF00E676), Color(0xFF0091EA))
                    ),
                    topLeft = Offset(leftEyeCenter.x - eyeWidth * 0.38f, leftEyeCenter.y - eyeHeight * 0.38f),
                    size = Size(eyeWidth * 0.76f, eyeHeight * 0.76f)
                )
                // Pupil
                drawCircle(
                    color = Color(0xFF0A0A0A),
                    radius = w * 0.025f,
                    center = leftEyeCenter
                )
                // Eye Sparkle
                drawCircle(
                    color = Color.White,
                    radius = w * 0.015f,
                    center = Offset(leftEyeCenter.x - w * 0.02f, leftEyeCenter.y - h * 0.025f)
                )
            }

            // Right Eye
            val rightEyeCenter = Offset(cx + w * 0.14f, eyeY)
            drawOval(
                color = Color(0xFF1A1A1A),
                topLeft = Offset(rightEyeCenter.x - eyeWidth / 2f, rightEyeCenter.y - eyeHeight / 2f),
                size = Size(eyeWidth, eyeHeight)
            )
            if (blinkVal > 0.3f) {
                // Iris Gradient
                drawOval(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFF00E676), Color(0xFF0091EA))
                    ),
                    topLeft = Offset(rightEyeCenter.x - eyeWidth * 0.38f, rightEyeCenter.y - eyeHeight * 0.38f),
                    size = Size(eyeWidth * 0.76f, eyeHeight * 0.76f)
                )
                // Pupil
                drawCircle(
                    color = Color(0xFF0A0A0A),
                    radius = w * 0.025f,
                    center = rightEyeCenter
                )
                // Eye Sparkle
                drawCircle(
                    color = Color.White,
                    radius = w * 0.015f,
                    center = Offset(rightEyeCenter.x - w * 0.02f, rightEyeCenter.y - h * 0.025f)
                )
            }

            // Eyelashes & Brows
            drawLine(
                color = Color(0xFF281C4A),
                start = Offset(leftEyeCenter.x - eyeWidth * 0.6f, leftEyeCenter.y - eyeHeight * 0.55f),
                end = Offset(leftEyeCenter.x + eyeWidth * 0.6f, leftEyeCenter.y - eyeHeight * 0.55f),
                strokeWidth = 3f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color(0xFF281C4A),
                start = Offset(rightEyeCenter.x - eyeWidth * 0.6f, rightEyeCenter.y - eyeHeight * 0.55f),
                end = Offset(rightEyeCenter.x + eyeWidth * 0.6f, rightEyeCenter.y - eyeHeight * 0.55f),
                strokeWidth = 3f,
                cap = StrokeCap.Round
            )

            // 5. Anime Mouth (Reacts to thinking vs speaking)
            val mouthY = cy + h * 0.16f
            if (isSpeaking) {
                val mouthH = h * 0.04f + (speakVal * h * 0.05f)
                drawOval(
                    color = Color(0xFFD32F2F),
                    topLeft = Offset(cx - w * 0.05f, mouthY - mouthH / 2f),
                    size = Size(w * 0.10f, mouthH)
                )
            } else if (isThinking) {
                // Curious small 'o' mouth
                drawCircle(
                    color = Color(0xFFD32F2F),
                    radius = w * 0.025f,
                    center = Offset(cx, mouthY)
                )
            } else {
                // Cute smiling anime cat mouth (3 shape)
                val smilePath = Path().apply {
                    moveTo(cx - w * 0.05f, mouthY)
                    quadraticBezierTo(cx, mouthY + h * 0.04f, cx + w * 0.05f, mouthY)
                }
                drawPath(
                    path = smilePath,
                    color = Color(0xFFB71C1C),
                    style = Stroke(width = 3.5f, cap = StrokeCap.Round)
                )
            }

            // 6. Anime Front Bangs & Hair Over Face
            val hairFront = Path().apply {
                moveTo(cx - w * 0.33f, cy - h * 0.30f)
                cubicTo(cx - w * 0.20f, cy - h * 0.12f, cx - w * 0.05f, cy - h * 0.18f, cx, cy - h * 0.08f)
                cubicTo(cx + w * 0.05f, cy - h * 0.18f, cx + w * 0.20f, cy - h * 0.12f, cx + w * 0.33f, cy - h * 0.30f)
                cubicTo(cx + w * 0.25f, cy - h * 0.38f, cx - w * 0.25f, cy - h * 0.38f, cx - w * 0.33f, cy - h * 0.30f)
                close()
            }
            drawPath(hairFront, color = Color(0xFF38256F))

            // Side hair locks framing face
            val leftLock = Path().apply {
                moveTo(cx - w * 0.31f, cy - h * 0.25f)
                cubicTo(cx - w * 0.38f, cy - h * 0.05f, cx - w * 0.34f, cy + h * 0.25f, cx - w * 0.26f, cy + h * 0.35f)
                cubicTo(cx - w * 0.28f, cy + h * 0.15f, cx - w * 0.30f, cy - h * 0.05f, cx - w * 0.31f, cy - h * 0.25f)
                close()
            }
            drawPath(leftLock, color = Color(0xFF38256F))

            val rightLock = Path().apply {
                moveTo(cx + w * 0.31f, cy - h * 0.25f)
                cubicTo(cx + w * 0.38f, cy - h * 0.05f, cx + w * 0.34f, cy + h * 0.25f, cx + w * 0.26f, cy + h * 0.35f)
                cubicTo(cx + w * 0.28f, cy + h * 0.15f, cx + w * 0.30f, cy - h * 0.05f, cx + w * 0.31f, cy - h * 0.25f)
                close()
            }
            drawPath(rightLock, color = Color(0xFF38256F))
        }
    }
}
