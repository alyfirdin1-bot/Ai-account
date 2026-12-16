package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.example.data.PriyaAvatarOutfit
import com.example.data.PriyaBehaviorMode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

data class PriyaAvatarRigProfile(
    val hasCalibratedFace: Boolean,
    val faceCenterX: Float,
    val faceCenterY: Float,
    val neckY: Float,
    val leftEyeX: Float,
    val leftEyeY: Float,
    val rightEyeX: Float,
    val rightEyeY: Float,
    val eyeWidthRatio: Float,
    val eyeHeightRatio: Float,
    val mouthX: Float,
    val mouthY: Float,
    val mouthWidthRatio: Float,
    val mouthHeightScale: Float,
    val leftCheekX: Float,
    val leftCheekY: Float,
    val rightCheekX: Float,
    val rightCheekY: Float,
    val leftHandX: Float,
    val leftHandY: Float,
    val rightHandX: Float,
    val rightHandY: Float,
    val skinPatchColor: Int,
    val eyelidColor: Int,
    val lipContourColor: Int
)

object PriyaCharacterLiveRenderer {

    private const val MESH_COLS = 16
    private const val MESH_ROWS = 20
    const val MESH_VERT_FLOATS = (MESH_COLS + 1) * (MESH_ROWS + 1) * 2

    fun profileFor(outfit: PriyaAvatarOutfit): PriyaAvatarRigProfile = when (outfit) {
        PriyaAvatarOutfit.CLASSIC -> PriyaAvatarRigProfile(
            hasCalibratedFace = true,
            faceCenterX = 0.530f,
            faceCenterY = 0.320f,
            neckY = 0.390f,
            leftEyeX = 0.485f,
            leftEyeY = 0.315f,
            rightEyeX = 0.565f,
            rightEyeY = 0.306f,
            eyeWidthRatio = 0.050f,
            eyeHeightRatio = 0.018f,
            mouthX = 0.530f,
            mouthY = 0.354f,
            mouthWidthRatio = 0.046f,
            mouthHeightScale = 1.0f,
            leftCheekX = 0.460f,
            leftCheekY = 0.336f,
            rightCheekX = 0.588f,
            rightCheekY = 0.329f,
            leftHandX = 0.34f,
            leftHandY = 0.64f,
            rightHandX = 0.70f,
            rightHandY = 0.78f,
            skinPatchColor = Color.parseColor("#F3C1AE"),
            eyelidColor = Color.parseColor("#EAC0B4"),
            lipContourColor = Color.parseColor("#D46B65")
        )

        PriyaAvatarOutfit.KITCHEN_APRON -> PriyaAvatarRigProfile(
            hasCalibratedFace = true,
            faceCenterX = 0.530f,
            faceCenterY = 0.320f,
            neckY = 0.390f,
            leftEyeX = 0.485f,
            leftEyeY = 0.315f,
            rightEyeX = 0.565f,
            rightEyeY = 0.306f,
            eyeWidthRatio = 0.050f,
            eyeHeightRatio = 0.018f,
            mouthX = 0.530f,
            mouthY = 0.354f,
            mouthWidthRatio = 0.046f,
            mouthHeightScale = 1.0f,
            leftCheekX = 0.460f,
            leftCheekY = 0.336f,
            rightCheekX = 0.588f,
            rightCheekY = 0.329f,
            leftHandX = 0.34f,
            leftHandY = 0.64f,
            rightHandX = 0.81f,
            rightHandY = 0.43f,
            skinPatchColor = Color.parseColor("#F3C1AE"),
            eyelidColor = Color.parseColor("#EAC0B4"),
            lipContourColor = Color.parseColor("#D46B65")
        )

        PriyaAvatarOutfit.COZY_CARDIGAN -> PriyaAvatarRigProfile(
            hasCalibratedFace = true,
            faceCenterX = 0.530f,
            faceCenterY = 0.320f,
            neckY = 0.390f,
            leftEyeX = 0.485f,
            leftEyeY = 0.315f,
            rightEyeX = 0.565f,
            rightEyeY = 0.306f,
            eyeWidthRatio = 0.050f,
            eyeHeightRatio = 0.018f,
            mouthX = 0.530f,
            mouthY = 0.354f,
            mouthWidthRatio = 0.046f,
            mouthHeightScale = 1.0f,
            leftCheekX = 0.460f,
            leftCheekY = 0.336f,
            rightCheekX = 0.588f,
            rightCheekY = 0.329f,
            leftHandX = 0.43f,
            leftHandY = 0.63f,
            rightHandX = 0.63f,
            rightHandY = 0.63f,
            skinPatchColor = Color.parseColor("#F3C1AE"),
            eyelidColor = Color.parseColor("#EAC0B4"),
            lipContourColor = Color.parseColor("#D46B65")
        )

        PriyaAvatarOutfit.SKETCH_APRON -> PriyaAvatarRigProfile(
            hasCalibratedFace = true,
            faceCenterX = 0.485f,
            faceCenterY = 0.190f,
            neckY = 0.280f,
            leftEyeX = 0.420f,
            leftEyeY = 0.188f,
            rightEyeX = 0.535f,
            rightEyeY = 0.178f,
            eyeWidthRatio = 0.065f,
            eyeHeightRatio = 0.022f,
            mouthX = 0.488f,
            mouthY = 0.230f,
            mouthWidthRatio = 0.056f,
            mouthHeightScale = 1.25f,
            leftCheekX = 0.395f,
            leftCheekY = 0.210f,
            rightCheekX = 0.565f,
            rightCheekY = 0.200f,
            leftHandX = 0.23f,
            leftHandY = 0.35f,
            rightHandX = 0.77f,
            rightHandY = 0.65f,
            skinPatchColor = Color.parseColor("#F6C5AB"),
            eyelidColor = Color.parseColor("#EEC0A9"),
            lipContourColor = Color.parseColor("#C95D56")
        )

        PriyaAvatarOutfit.SKETCH_CARDIGAN -> PriyaAvatarRigProfile(
            hasCalibratedFace = true,
            faceCenterX = 0.620f,
            faceCenterY = 0.245f,
            neckY = 0.360f,
            leftEyeX = 0.530f,
            leftEyeY = 0.240f,
            rightEyeX = 0.730f,
            rightEyeY = 0.215f,
            eyeWidthRatio = 0.088f,
            eyeHeightRatio = 0.030f,
            mouthX = 0.632f,
            mouthY = 0.318f,
            mouthWidthRatio = 0.062f,
            mouthHeightScale = 1.35f,
            leftCheekX = 0.510f,
            leftCheekY = 0.275f,
            rightCheekX = 0.745f,
            rightCheekY = 0.250f,
            leftHandX = 0.64f,
            leftHandY = 0.88f,
            rightHandX = 0.80f,
            rightHandY = 0.88f,
            skinPatchColor = Color.parseColor("#F9CEB8"),
            eyelidColor = Color.parseColor("#F2C2AC"),
            lipContourColor = Color.parseColor("#C7635D")
        )

        PriyaAvatarOutfit.CUSTOM_1,
        PriyaAvatarOutfit.CUSTOM_2 -> PriyaAvatarRigProfile(
            hasCalibratedFace = true,
            faceCenterX = 0.50f,
            faceCenterY = 0.26f,
            neckY = 0.36f,
            leftEyeX = 0.44f,
            leftEyeY = 0.26f,
            rightEyeX = 0.56f,
            rightEyeY = 0.26f,
            eyeWidthRatio = 0.060f,
            eyeHeightRatio = 0.022f,
            mouthX = 0.50f,
            mouthY = 0.32f,
            mouthWidthRatio = 0.052f,
            mouthHeightScale = 1.15f,
            leftCheekX = 0.42f,
            leftCheekY = 0.29f,
            rightCheekX = 0.58f,
            rightCheekY = 0.29f,
            leftHandX = 0.28f,
            leftHandY = 0.62f,
            rightHandX = 0.72f,
            rightHandY = 0.62f,
            skinPatchColor = Color.parseColor("#F5C3B0"),
            eyelidColor = Color.parseColor("#ECC1B2"),
            lipContourColor = Color.parseColor("#D46B65")
        )
    }

    fun drawAnimatedCharacter(
        canvas: Canvas,
        bitmap: Bitmap,
        canvasW: Float,
        canvasH: Float,
        outfit: PriyaAvatarOutfit,
        behaviorMode: PriyaBehaviorMode,
        enableAnimation: Boolean,
        breathPhase: Float,
        leftBlink: Float,
        rightBlink: Float,
        mouthOpen: Float,
        speechPhase: Float,
        gesturePhase: Float,
        isSpeaking: Boolean,
        isListening: Boolean,
        isThinking: Boolean,
        vertsBuffer: FloatArray
    ) {
        if (canvasW <= 1f || canvasH <= 1f || bitmap.isRecycled) return
        val profile = profileFor(outfit)

        val bw = bitmap.width.toFloat().coerceAtLeast(1f)
        val bh = bitmap.height.toFloat().coerceAtLeast(1f)
        val scale = maxOf(canvasW / bw, canvasH / bh)
        val drawW = bw * scale
        val drawH = bh * scale
        val left = (canvasW - drawW) * 0.5f
        val top = (canvasH - drawH) * 0.5f

        val activeMotion = enableAnimation || isSpeaking || isListening || isThinking
        val motionStrength = if (!activeMotion) 0f else if (isSpeaking) 1.0f else if (isListening) 0.70f else 0.45f

        var idx = 0
        for (row in 0..MESH_ROWS) {
            val v = row.toFloat() / MESH_ROWS
            for (col in 0..MESH_COLS) {
                val u = col.toFloat() / MESH_COLS
                val (dx, dy) = if (motionStrength > 0f) {
                    computeDisplacement(
                        u = u,
                        v = v,
                        drawW = drawW,
                        drawH = drawH,
                        profile = profile,
                        breathPhase = breathPhase,
                        speechPhase = speechPhase,
                        gesturePhase = gesturePhase,
                        isSpeaking = isSpeaking,
                        isListening = isListening,
                        isThinking = isThinking,
                        motionStrength = motionStrength
                    )
                } else {
                    0f to 0f
                }
                vertsBuffer[idx++] = left + u * drawW + dx
                vertsBuffer[idx++] = top + v * drawH + dy
            }
        }

        canvas.save()
        canvas.clipRect(0f, 0f, canvasW, canvasH)

        val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmapMesh(bitmap, MESH_COLS, MESH_ROWS, vertsBuffer, 0, null, 0, bitmapPaint)

        if (profile.hasCalibratedFace) {
            drawFaceOverlay(
                canvas = canvas,
                left = left,
                top = top,
                drawW = drawW,
                drawH = drawH,
                profile = profile,
                behaviorMode = behaviorMode,
                breathPhase = breathPhase,
                leftBlink = if (activeMotion) leftBlink else 0f,
                rightBlink = if (activeMotion) rightBlink else 0f,
                mouthOpen = mouthOpen,
                speechPhase = speechPhase,
                gesturePhase = gesturePhase,
                isSpeaking = isSpeaking,
                isListening = isListening,
                isThinking = isThinking,
                motionStrength = motionStrength
            )
        }

        canvas.restore()
    }

    private fun computeDisplacement(
        u: Float,
        v: Float,
        drawW: Float,
        drawH: Float,
        profile: PriyaAvatarRigProfile,
        breathPhase: Float,
        speechPhase: Float,
        gesturePhase: Float,
        isSpeaking: Boolean,
        isListening: Boolean,
        isThinking: Boolean,
        motionStrength: Float
    ): Pair<Float, Float> {
        val borderFade = (sin(PI * u).toFloat().coerceAtLeast(0f).pow(0.5f)) *
            (sin(PI * v).toFloat().coerceAtLeast(0f).pow(0.5f))
        if (borderFade <= 0.001f) return 0f to 0f

        // 1. Head & Face zone displacement (smooth fade across neckY)
        val headFactor = smoothStep(profile.neckY + 0.06f, profile.neckY - 0.08f, v)
        val (headDx, headDy) = computeRawHeadOffset(
            u = u,
            v = v,
            drawW = drawW,
            drawH = drawH,
            profile = profile,
            breathPhase = breathPhase,
            speechPhase = speechPhase,
            gesturePhase = gesturePhase,
            isSpeaking = isSpeaking,
            isListening = isListening,
            isThinking = isThinking,
            motionStrength = motionStrength
        )

        // Mask out arm displacement near the face so facial proportions stay pristine
        val faceMask = 1f - gaussian2D(u, v, profile.faceCenterX, profile.faceCenterY, 0.17f, 0.16f)

        // 2. Left Arm & Hand gesture motion (unmistakable arm sway & talk gesture)
        val leftArmW = gaussian2D(u, v, profile.leftHandX, profile.leftHandY, 0.26f, 0.30f) * faceMask
        val leftArmDx: Float
        val leftArmDy: Float
        if (isSpeaking) {
            val waveL = sin(speechPhase * 0.42f)
            leftArmDx = -leftArmW * waveL * drawW * 0.080f
            leftArmDy = -leftArmW * (abs(waveL) * drawH * 0.090f + breathPhase * drawH * 0.012f)
        } else if (isListening) {
            val listenL = sin(gesturePhase * 1.5f)
            leftArmDx = -leftArmW * listenL * drawW * 0.045f
            leftArmDy = -leftArmW * (abs(listenL) * drawH * 0.048f)
        } else {
            val idleL = sin(gesturePhase * 1.15f)
            leftArmDx = -leftArmW * idleL * drawW * 0.030f * motionStrength
            leftArmDy = -leftArmW * cos(gesturePhase * 1.15f) * drawH * 0.032f * motionStrength
        }

        // 3. Right Arm & Hand gesture motion (spatula / sleeve / hand counter-gesture)
        val rightArmW = gaussian2D(u, v, profile.rightHandX, profile.rightHandY, 0.26f, 0.30f) * faceMask
        val rightArmDx: Float
        val rightArmDy: Float
        if (isSpeaking) {
            val waveR = cos(speechPhase * 0.38f + 0.65f)
            rightArmDx = rightArmW * waveR * drawW * 0.080f
            rightArmDy = -rightArmW * (abs(waveR) * drawH * 0.090f + breathPhase * drawH * 0.012f)
        } else if (isListening) {
            val listenR = cos(gesturePhase * 1.4f + 0.5f)
            rightArmDx = rightArmW * listenR * drawW * 0.045f
            rightArmDy = -rightArmW * (abs(listenR) * drawH * 0.048f)
        } else {
            val idleR = cos(gesturePhase * 1.05f)
            rightArmDx = rightArmW * idleR * drawW * 0.030f * motionStrength
            rightArmDy = -rightArmW * sin(gesturePhase * 1.05f) * drawH * 0.032f * motionStrength
        }

        // 4. Chest breathing motion
        val chestW = gaussian2D(u, v, profile.faceCenterX, profile.neckY + 0.15f, 0.22f, 0.15f) * faceMask
        val chestDy = -chestW * breathPhase * drawH * 0.018f * motionStrength

        val totalDx = borderFade * (headDx * headFactor + leftArmDx + rightArmDx)
        val totalDy = borderFade * (headDy * headFactor + leftArmDy + rightArmDy + chestDy)
        return totalDx to totalDy
    }

    private fun computeRawHeadOffset(
        u: Float,
        v: Float,
        drawW: Float,
        drawH: Float,
        profile: PriyaAvatarRigProfile,
        breathPhase: Float,
        speechPhase: Float,
        gesturePhase: Float,
        isSpeaking: Boolean,
        isListening: Boolean,
        isThinking: Boolean,
        motionStrength: Float
    ): Pair<Float, Float> {
        val tiltAngle = when {
            isSpeaking -> sin(speechPhase * 0.24f) * 0.042f
            isListening -> -0.024f + sin(gesturePhase * 1.1f) * 0.018f
            isThinking -> 0.030f
            else -> sin(gesturePhase * 0.7f) * 0.016f * motionStrength
        }
        val relX = (u - profile.faceCenterX) * drawW
        val relY = (v - profile.neckY) * drawH
        val rotDx = (relX * cos(tiltAngle) - relY * sin(tiltAngle)) - relX
        val rotDy = (relX * sin(tiltAngle) + relY * cos(tiltAngle)) - relY

        val nodY = if (isSpeaking) {
            sin(speechPhase * 0.48f) * drawH * 0.012f - breathPhase * drawH * 0.009f
        } else if (isListening) {
            sin(gesturePhase * 1.2f) * drawH * 0.008f
        } else {
            -breathPhase * drawH * 0.008f * motionStrength
        }
        val swayX = if (isSpeaking) {
            sin(speechPhase * 0.24f) * drawW * 0.010f
        } else if (isListening) {
            sin(gesturePhase * 0.9f) * drawW * 0.006f
        } else {
            sin(gesturePhase * 0.7f) * drawW * 0.005f * motionStrength
        }
        return (rotDx + swayX) to (rotDy + nodY)
    }

    private fun landmarkCanvasPos(
        u: Float,
        v: Float,
        left: Float,
        top: Float,
        drawW: Float,
        drawH: Float,
        profile: PriyaAvatarRigProfile,
        breathPhase: Float,
        speechPhase: Float,
        gesturePhase: Float,
        isSpeaking: Boolean,
        isListening: Boolean,
        isThinking: Boolean,
        motionStrength: Float
    ): Pair<Float, Float> {
        val (dx, dy) = if (motionStrength > 0f) {
            computeDisplacement(
                u = u,
                v = v,
                drawW = drawW,
                drawH = drawH,
                profile = profile,
                breathPhase = breathPhase,
                speechPhase = speechPhase,
                gesturePhase = gesturePhase,
                isSpeaking = isSpeaking,
                isListening = isListening,
                isThinking = isThinking,
                motionStrength = motionStrength
            )
        } else {
            0f to 0f
        }
        return (left + u * drawW + dx) to (top + v * drawH + dy)
    }

    private fun drawFaceOverlay(
        canvas: Canvas,
        left: Float,
        top: Float,
        drawW: Float,
        drawH: Float,
        profile: PriyaAvatarRigProfile,
        behaviorMode: PriyaBehaviorMode,
        breathPhase: Float,
        leftBlink: Float,
        rightBlink: Float,
        mouthOpen: Float,
        speechPhase: Float,
        gesturePhase: Float,
        isSpeaking: Boolean,
        isListening: Boolean,
        isThinking: Boolean,
        motionStrength: Float
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // 1. Mood-responsive cheek blush
        val blushAlpha = when (behaviorMode) {
            PriyaBehaviorMode.WIFE, PriyaBehaviorMode.GIRLFRIEND -> if (isSpeaking) 115 else 80
            PriyaBehaviorMode.PLAYFUL, PriyaBehaviorMode.BEST_FRIEND -> if (isSpeaking) 95 else 60
            else -> if (isSpeaking) 65 else 35
        }
        if (blushAlpha > 0) {
            val (lcx, lcy) = landmarkCanvasPos(
                profile.leftCheekX, profile.leftCheekY, left, top, drawW, drawH,
                profile, breathPhase, speechPhase, gesturePhase, isSpeaking, isListening, isThinking, motionStrength
            )
            val (rcx, rcy) = landmarkCanvasPos(
                profile.rightCheekX, profile.rightCheekY, left, top, drawW, drawH,
                profile, breathPhase, speechPhase, gesturePhase, isSpeaking, isListening, isThinking, motionStrength
            )
            val blushR = 0.040f * drawW
            paint.style = Paint.Style.FILL
            paint.shader = RadialGradient(
                lcx, lcy, blushR,
                Color.argb(blushAlpha, 255, 110, 145),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(lcx, lcy, blushR, paint)

            paint.shader = RadialGradient(
                rcx, rcy, blushR,
                Color.argb(blushAlpha, 255, 110, 145),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(rcx, rcy, blushR, paint)
            paint.shader = null
        }

        // 2. Animated Eyes (natural blinking + subtle animated iris/sparkle gaze)
        val (lex, ley) = landmarkCanvasPos(
            profile.leftEyeX, profile.leftEyeY, left, top, drawW, drawH,
            profile, breathPhase, speechPhase, gesturePhase, isSpeaking, isListening, isThinking, motionStrength
        )
        val (rex, rey) = landmarkCanvasPos(
            profile.rightEyeX, profile.rightEyeY, left, top, drawW, drawH,
            profile, breathPhase, speechPhase, gesturePhase, isSpeaking, isListening, isThinking, motionStrength
        )
        val eyeW = profile.eyeWidthRatio * drawW
        val eyeH = profile.eyeHeightRatio * drawH
        val gazeShiftX = if (isSpeaking || isListening) {
            sin(gesturePhase * 1.5f) * eyeW * 0.16f
        } else {
            sin(gesturePhase * 0.7f) * eyeW * 0.08f
        }
        drawNativeEyeLid(canvas, paint, lex, ley, eyeW, eyeH, leftBlink, profile.eyelidColor, gazeShiftX, isSpeaking || isListening)
        drawNativeEyeLid(canvas, paint, rex, rey, eyeW, eyeH, rightBlink, profile.eyelidColor, gazeShiftX, isSpeaking || isListening)

        // 3. Dynamic Lip-Sync Mouth & Speaking Motion
        val (mx, my) = landmarkCanvasPos(
            profile.mouthX, profile.mouthY, left, top, drawW, drawH,
            profile, breathPhase, speechPhase, gesturePhase, isSpeaking, isListening, isThinking, motionStrength
        )
        val baseMouthW = profile.mouthWidthRatio * drawW

        if (mouthOpen > 0.05f) {
            val patchR = baseMouthW * 0.82f
            val skin = profile.skinPatchColor
            val softSkin = Color.argb(240, Color.red(skin), Color.green(skin), Color.blue(skin))
            paint.style = Paint.Style.FILL
            paint.shader = RadialGradient(
                mx, my, patchR,
                intArrayOf(skin, softSkin, Color.TRANSPARENT),
                floatArrayOf(0f, 0.62f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawOval(RectF(mx - patchR, my - patchR * 0.70f, mx + patchR, my + patchR * 0.70f), paint)
            paint.shader = null

            val vowelFactor = 0.85f + 0.30f * (0.5f + 0.5f * cos(speechPhase * 1.35f))
            val mw = baseMouthW * 0.90f * vowelFactor
            val mh = ((0.010f + mouthOpen * 0.038f) * profile.mouthHeightScale) * drawH
            val topY = my - mh * 0.44f

            // Lip contour
            paint.color = profile.lipContourColor
            canvas.drawOval(RectF(mx - mw * 0.58f, topY - mh * 0.16f, mx + mw * 0.58f, topY + mh * 1.16f), paint)

            // Mouth interior
            paint.color = Color.parseColor("#521220")
            canvas.drawOval(RectF(mx - mw * 0.48f, topY, mx + mw * 0.48f, topY + mh), paint)

            // Upper teeth
            if (mouthOpen > 0.15f) {
                paint.color = Color.parseColor("#FFF8F5")
                canvas.drawOval(RectF(mx - mw * 0.34f, topY + mh * 0.06f, mx + mw * 0.34f, topY + mh * 0.38f), paint)
            }

            // Tongue curve
            if (mouthOpen > 0.28f) {
                paint.color = Color.parseColor("#E56B7C")
                canvas.drawOval(RectF(mx - mw * 0.28f, topY + mh * 0.50f, mx + mw * 0.28f, topY + mh * 0.94f), paint)
            }
        } else if (isThinking) {
            val smileShift = 0.003f * drawH
            val path = Path().apply {
                moveTo(mx - baseMouthW * 0.34f, my + smileShift)
                quadTo(mx, my, mx + baseMouthW * 0.34f, my - smileShift * 0.6f)
            }
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = (drawW * 0.0035f).coerceAtLeast(1.4f)
            paint.strokeCap = Paint.Cap.ROUND
            paint.color = Color.argb(140, 140, 70, 66)
            canvas.drawPath(path, paint)
            paint.style = Paint.Style.FILL
        } else {
            val smileW = baseMouthW * 0.50f
            val path = Path().apply {
                moveTo(mx - smileW, my - 0.001f * drawH)
                quadTo(mx, my + 0.0048f * drawH, mx + smileW, my - 0.0015f * drawH)
            }
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = (drawW * 0.0035f).coerceAtLeast(1.4f)
            paint.strokeCap = Paint.Cap.ROUND
            paint.color = Color.argb(140, 125, 52, 48)
            canvas.drawPath(path, paint)
            paint.style = Paint.Style.FILL
        }
    }

    private fun drawNativeEyeLid(
        canvas: Canvas,
        paint: Paint,
        cx: Float,
        cy: Float,
        eyeW: Float,
        eyeH: Float,
        blinkProgress: Float,
        eyelidColor: Int,
        gazeShiftX: Float,
        isAttentive: Boolean
    ) {
        if (blinkProgress > 0.05f) {
            val topY = cy - eyeH * 0.70f
            val coverH = eyeH * 1.55f * blinkProgress
            paint.style = Paint.Style.FILL
            paint.color = eyelidColor
            canvas.drawOval(RectF(cx - eyeW * 0.62f, topY, cx + eyeW * 0.62f, topY + coverH), paint)

            val lashY = topY + coverH * 0.86f
            val lashPath = Path().apply {
                moveTo(cx - eyeW * 0.58f, lashY - eyeH * 0.16f)
                quadTo(cx, lashY + eyeH * 0.28f, cx + eyeW * 0.58f, lashY - eyeH * 0.14f)
            }
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = (eyeH * 0.30f).coerceAtLeast(2.4f)
            paint.strokeCap = Paint.Cap.ROUND
            paint.color = Color.parseColor("#2B1917")
            canvas.drawPath(lashPath, paint)
            paint.style = Paint.Style.FILL
        } else {
            // Luminous animated eye catchlight showing active gaze
            paint.style = Paint.Style.FILL
            paint.color = Color.argb(if (isAttentive) 225 else 145, 255, 255, 255)
            val radius = (eyeW * 0.12f).coerceAtLeast(1.8f)
            canvas.drawCircle(cx - eyeW * 0.13f + gazeShiftX, cy - eyeH * 0.18f, radius, paint)
        }
    }

    private fun smoothStep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun gaussian2D(u: Float, v: Float, cx: Float, cy: Float, sx: Float, sy: Float): Float {
        val dx = (u - cx) / sx
        val dy = (v - cy) / sy
        val d2 = dx * dx + dy * dy
        return if (d2 > 6f) 0f else exp(-d2)
    }
}
