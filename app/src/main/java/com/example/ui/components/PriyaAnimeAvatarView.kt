package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.LiveVoiceState
import com.example.data.PriyaBehaviorMode
import com.example.ui.theme.MidnightCard
import com.example.ui.theme.MidnightVoid
import com.example.ui.theme.PriyaAmber
import com.example.ui.theme.PriyaEmerald
import com.example.ui.theme.PriyaRose
import com.example.ui.theme.PriyaSky
import com.example.ui.theme.PriyaTeal
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun PriyaFullBodyCharacterStage(
    liveState: LiveVoiceState,
    behaviorMode: PriyaBehaviorMode = PriyaBehaviorMode.WIFE,
    speechLevel: Float = 0f,
    isTtsSpeaking: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showExpressionTag: Boolean = true
) {
    val isSpeaking = (liveState is LiveVoiceState.Speaking) || isTtsSpeaking || (speechLevel > 0.05f)
    val isListening = liveState is LiveVoiceState.Listening
    val isThinking = liveState is LiveVoiceState.ProcessingTool || liveState is LiveVoiceState.Connecting

    val breathAnim = remember { Animatable(0f) }
    val leftBlinkAnim = remember { Animatable(0f) }  // 0 = open, 1 = closed
    val rightBlinkAnim = remember { Animatable(0f) } // 0 = open, 1 = closed
    var speechPhase by remember { mutableFloatStateOf(0f) }

    // Continuous gentle breathing wave
    LaunchedEffect(Unit) {
        breathAnim.animateTo(
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(2200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            )
        )
    }

    // Natural eye blinking + occasional affectionate wink in playful/friendly modes
    LaunchedEffect(behaviorMode) {
        var cycle = 0
        while (isActive) {
            delay(2900)
            cycle++
            val doWink = (cycle % 4 == 0) &&
                (behaviorMode == PriyaBehaviorMode.PLAYFUL ||
                    behaviorMode == PriyaBehaviorMode.BEST_FRIEND ||
                    behaviorMode == PriyaBehaviorMode.GIRLFRIEND)
            if (doWink) {
                rightBlinkAnim.animateTo(1f, animationSpec = tween(90))
                delay(180)
                rightBlinkAnim.animateTo(0f, animationSpec = tween(120))
            } else {
                leftBlinkAnim.animateTo(1f, animationSpec = tween(80))
                rightBlinkAnim.snapTo(leftBlinkAnim.value)
                delay(35)
                leftBlinkAnim.animateTo(0f, animationSpec = tween(105))
                rightBlinkAnim.snapTo(leftBlinkAnim.value)
                // Occasional natural double-blink
                if (cycle % 3 == 0) {
                    delay(140)
                    leftBlinkAnim.animateTo(1f, animationSpec = tween(75))
                    rightBlinkAnim.snapTo(1f)
                    leftBlinkAnim.animateTo(0f, animationSpec = tween(95))
                    rightBlinkAnim.snapTo(0f)
                }
            }
        }
    }

    // Smooth syllable-rate speech phase while speaking
    LaunchedEffect(isSpeaking) {
        if (!isSpeaking) {
            speechPhase = 0f
            return@LaunchedEffect
        }
        var lastNs = 0L
        while (isActive) {
            withFrameNanos { frameNs ->
                if (lastNs != 0L) {
                    val dt = (frameNs - lastNs) / 1_000_000_000f
                    speechPhase += dt * 15f
                }
                lastNs = frameNs
            }
        }
    }

    val targetMouthOpen = when {
        speechLevel > 0.05f -> {
            val cadence = 0.72f + 0.28f * abs(sin(speechPhase))
            (speechLevel * 1.25f * cadence).coerceIn(0.18f, 1f)
        }
        isSpeaking -> {
            val wave = abs(sin(speechPhase)) * (0.65f + 0.35f * cos(speechPhase * 1.65f))
            (0.22f + 0.72f * wave).coerceIn(0.15f, 0.96f)
        }
        else -> 0f
    }

    val smoothMouthOpen by animateFloatAsState(
        targetValue = targetMouthOpen,
        animationSpec = tween(durationMillis = 55),
        label = "mouth_open"
    )

    val auraColor = when {
        isSpeaking -> PriyaAmber
        liveState is LiveVoiceState.Listening -> PriyaTeal
        liveState is LiveVoiceState.Connecting || liveState is LiveVoiceState.ProcessingTool -> PriyaSky
        liveState is LiveVoiceState.Error -> PriyaRose
        else -> PriyaTeal
    }

    val expressionLabel = when {
        isSpeaking -> "কথা বলছে"
        isThinking -> "ভাবছে..."
        isListening -> "মন দিয়ে শুনছে"
        behaviorMode == PriyaBehaviorMode.WIFE || behaviorMode == PriyaBehaviorMode.GIRLFRIEND -> "আদুরে হাসি"
        behaviorMode == PriyaBehaviorMode.PLAYFUL -> "দুষ্টুমি হাসি"
        behaviorMode == PriyaBehaviorMode.BEST_FRIEND -> "হাসিখুশি"
        else -> "প্রস্তুত"
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF040B1B), Color(0xFF061026))
                )
            )
            .border(
                width = 1.4.dp,
                color = auraColor.copy(alpha = if (isSpeaking || isListening) 0.85f else 0.42f),
                shape = RoundedCornerShape(18.dp)
            )
            .clickable { onClick() }
            .testTag("priya_fullbody_portrait"),
        contentAlignment = Alignment.Center
    ) {
        // Animated Aura Glow behind character
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pulseBoost = smoothMouthOpen * 0.08f
            val r = size.maxDimension * (0.44f + (breathAnim.value * 0.04f) + pulseBoost)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        auraColor.copy(alpha = if (isSpeaking) 0.34f else if (isListening) 0.24f else 0.14f),
                        Color.Transparent
                    ),
                    center = Offset(size.width / 2f, size.height * 0.44f),
                    radius = r
                ),
                radius = r,
                center = Offset(size.width / 2f, size.height * 0.44f)
            )
        }

        // Exact 896:1200 aspect-ratio locked container matching the colored anime image pixel-for-pixel
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .aspectRatio(896f / 1200f, matchHeightConstraintsFirst = true)
                .padding(top = 2.dp)
                .graphicsLayer {
                    val s = 1f + (breathAnim.value * 0.014f) + (smoothMouthOpen * 0.012f)
                    scaleX = s
                    scaleY = s
                    translationY = (-breathAnim.value * 2.5f - smoothMouthOpen * 1.3f).dp.toPx()
                    rotationZ = when {
                        isSpeaking -> sin(speechPhase * 0.28f) * 0.85f
                        isListening -> -0.65f + (breathAnim.value * 0.35f)
                        isThinking -> 0.85f
                        else -> 0f
                    }
                }
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_priya_colored_vcut_1797409875346),
                contentDescription = "প্রিয়া AI পূর্ণাঙ্গ চরিত্র (ট্যাপ করে বড় করে দেখুন)",
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize()
            )

            // Pixel-accurate Facial Animation Rig (Eyes, Blush, Lip-sync Mouth)
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawPriyaFacialExpressions(
                    leftBlink = leftBlinkAnim.value,
                    rightBlink = rightBlinkAnim.value,
                    mouthOpen = smoothMouthOpen,
                    speechPhase = speechPhase,
                    isSpeaking = isSpeaking,
                    isListening = isListening,
                    isThinking = isThinking,
                    behaviorMode = behaviorMode
                )
            }
        }

        if (showExpressionTag) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MidnightVoid.copy(alpha = 0.80f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 5.dp)
            ) {
                Text(
                    text = expressionLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = if (isSpeaking) PriyaAmber else if (isListening) PriyaEmerald else PriyaTeal,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }
    }
}

private fun DrawScope.drawPriyaFacialExpressions(
    leftBlink: Float,
    rightBlink: Float,
    mouthOpen: Float,
    speechPhase: Float,
    isSpeaking: Boolean,
    isListening: Boolean,
    isThinking: Boolean,
    behaviorMode: PriyaBehaviorMode
) {
    val w = size.width
    val h = size.height

    // 1. Mood-responsive cheek blush calibrated to 896x1200 face
    val blushAlpha = when (behaviorMode) {
        PriyaBehaviorMode.WIFE, PriyaBehaviorMode.GIRLFRIEND -> if (isSpeaking) 0.34f else 0.24f
        PriyaBehaviorMode.PLAYFUL, PriyaBehaviorMode.BEST_FRIEND -> if (isSpeaking) 0.26f else 0.16f
        else -> if (isSpeaking) 0.16f else 0.08f
    }
    if (blushAlpha > 0f) {
        val leftCheek = Offset(0.460f * w, 0.336f * h)
        val rightCheek = Offset(0.588f * w, 0.329f * h)
        val blushR = 0.032f * w
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFF6E91).copy(alpha = blushAlpha), Color.Transparent),
                center = leftCheek,
                radius = blushR
            ),
            radius = blushR,
            center = leftCheek
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFF6E91).copy(alpha = blushAlpha), Color.Transparent),
                center = rightCheek,
                radius = blushR
            ),
            radius = blushR,
            center = rightCheek
        )
    }

    // 2. Natural Eyelid Blinking & Eye Sparkle Catchlights calibrated to 896x1200
    drawAnimatedEyeLid(
        center = Offset(0.4866f * w, 0.3138f * h),
        eyeW = 0.044f * w,
        eyeH = 0.014f * h,
        blinkProgress = leftBlink,
        eyelidColor = Color(0xFFEAC0B4),
        showSparkle = isListening || isSpeaking
    )
    drawAnimatedEyeLid(
        center = Offset(0.5681f * w, 0.3058f * h),
        eyeW = 0.044f * w,
        eyeH = 0.014f * h,
        blinkProgress = rightBlink,
        eyelidColor = Color(0xFFEAC0B4),
        showSparkle = isListening || isSpeaking
    )

    // 3. Dynamic Lip-Sync Mouth & Expression calibrated to 896x1200
    val mouthCenter = Offset(0.5290f * w, 0.3525f * h)
    val baseMouthW = 0.043f * w

    if (mouthOpen > 0.05f) {
        // Blend out static closed lip line smoothly with surrounding fair skin tone (#F3C1AE)
        val patchR = baseMouthW * 0.68f
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFF3C1AE),
                    Color(0xFFF3C1AE).copy(alpha = 0.92f),
                    Color.Transparent
                ),
                center = mouthCenter,
                radius = patchR
            ),
            topLeft = Offset(mouthCenter.x - patchR, mouthCenter.y - patchR * 0.62f),
            size = Size(patchR * 2f, patchR * 1.24f)
        )

        val vowelWidthFactor = 0.86f + 0.24f * (0.5f + 0.5f * cos(speechPhase * 1.3f))
        val mw = baseMouthW * 0.80f * vowelWidthFactor
        val mh = (0.0055f + mouthOpen * 0.0155f) * h
        val topY = mouthCenter.y - mh * 0.42f

        // Warm rosy coral lip contour
        drawOval(
            color = Color(0xFFD46B65),
            topLeft = Offset(mouthCenter.x - mw * 0.56f, topY - mh * 0.14f),
            size = Size(mw * 1.12f, mh * 1.28f)
        )

        // Warm dark mouth interior
        drawOval(
            color = Color(0xFF561422),
            topLeft = Offset(mouthCenter.x - mw * 0.46f, topY),
            size = Size(mw * 0.92f, mh)
        )

        // Upper pearl teeth visible when speaking
        if (mouthOpen > 0.24f) {
            drawOval(
                color = Color(0xFFFFF8F5),
                topLeft = Offset(mouthCenter.x - mw * 0.32f, topY + mh * 0.08f),
                size = Size(mw * 0.64f, mh * 0.28f)
            )
        }

        // Soft rosy tongue curve inside lower mouth
        if (mouthOpen > 0.40f) {
            drawOval(
                color = Color(0xFFE56B7C),
                topLeft = Offset(mouthCenter.x - mw * 0.26f, topY + mh * 0.56f),
                size = Size(mw * 0.52f, mh * 0.36f)
            )
        }
    } else if (isThinking) {
        val smileShift = 0.0018f * h
        val thinkingPath = Path().apply {
            moveTo(mouthCenter.x - baseMouthW * 0.32f, mouthCenter.y + smileShift)
            quadraticBezierTo(
                mouthCenter.x,
                mouthCenter.y,
                mouthCenter.x + baseMouthW * 0.32f,
                mouthCenter.y - smileShift * 0.5f
            )
        }
        drawPath(
            path = thinkingPath,
            color = Color(0xFF8C4642).copy(alpha = 0.45f),
            style = Stroke(width = (w * 0.003f).coerceAtLeast(1.2f), cap = StrokeCap.Round)
        )
    } else if (isListening || behaviorMode == PriyaBehaviorMode.PLAYFUL || behaviorMode == PriyaBehaviorMode.BEST_FRIEND) {
        val smileW = baseMouthW * 0.46f
        val happyPath = Path().apply {
            moveTo(mouthCenter.x - smileW, mouthCenter.y - 0.001f * h)
            quadraticBezierTo(
                mouthCenter.x,
                mouthCenter.y + 0.0035f * h,
                mouthCenter.x + smileW,
                mouthCenter.y - 0.0015f * h
            )
        }
        drawPath(
            path = happyPath,
            color = Color(0xFF7D3430).copy(alpha = 0.45f),
            style = Stroke(width = (w * 0.003f).coerceAtLeast(1.1f), cap = StrokeCap.Round)
        )
    }
}

private fun DrawScope.drawAnimatedEyeLid(
    center: Offset,
    eyeW: Float,
    eyeH: Float,
    blinkProgress: Float,
    eyelidColor: Color,
    showSparkle: Boolean
) {
    if (blinkProgress > 0.05f) {
        val topY = center.y - eyeH * 0.62f
        val coverH = eyeH * 1.32f * blinkProgress
        // Soft skin eyelid descending from top
        drawOval(
            color = eyelidColor,
            topLeft = Offset(center.x - eyeW * 0.58f, topY),
            size = Size(eyeW * 1.16f, coverH)
        )
        // Curved expressive dark eyelash edge
        val lashY = topY + coverH * 0.82f
        val lashPath = Path().apply {
            moveTo(center.x - eyeW * 0.52f, lashY - eyeH * 0.14f)
            quadraticBezierTo(center.x, lashY + eyeH * 0.22f, center.x + eyeW * 0.52f, lashY - eyeH * 0.12f)
        }
        drawPath(
            path = lashPath,
            color = Color(0xFF2B1917),
            style = Stroke(width = (eyeH * 0.24f).coerceAtLeast(1.8f), cap = StrokeCap.Round)
        )
    } else if (showSparkle) {
        // Subtle bright anime eye catchlight when listening or speaking
        drawCircle(
            color = Color.White.copy(alpha = 0.72f),
            radius = (eyeW * 0.09f).coerceAtLeast(1.2f),
            center = Offset(center.x - eyeW * 0.14f, center.y - eyeH * 0.18f)
        )
    }
}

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

