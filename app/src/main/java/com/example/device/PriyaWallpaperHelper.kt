package com.example.device

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import com.example.R
import com.example.data.AssistantSettings
import com.example.data.PriyaAvatarOutfit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

enum class PriyaWallpaperTarget(val labelBn: String) {
    HOME("হোম স্ক্রিন"),
    LOCK("লক স্ক্রিন"),
    BOTH("হোম ও লক উভয় স্ক্রিন")
}

object PriyaWallpaperHelper {

    suspend fun setPriyaAsWallpaper(
        context: Context,
        settings: AssistantSettings,
        target: PriyaWallpaperTarget
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val sourceBitmap = decodeSelectedAvatarBitmap(context, settings)
                ?: throw IllegalStateException("নির্বাচিত ছবিটি লোড করা যায়নি।")

            val dm = context.resources.displayMetrics
            val screenW = dm.widthPixels.coerceAtLeast(720)
            val screenH = dm.heightPixels.coerceAtLeast(1280)
            val targetW = screenW.coerceIn(900, 1440)
            val aspect = screenH.toFloat() / screenW.toFloat()
            val targetH = (targetW * aspect).toInt().coerceIn(1600, 3120)

            val wallpaperBitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
            try {
                composeStudioWallpaperBitmap(wallpaperBitmap, sourceBitmap)
                val manager = WallpaperManager.getInstance(context.applicationContext)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    val flags = when (target) {
                        PriyaWallpaperTarget.HOME -> WallpaperManager.FLAG_SYSTEM
                        PriyaWallpaperTarget.LOCK -> WallpaperManager.FLAG_LOCK
                        PriyaWallpaperTarget.BOTH -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
                    }
                    manager.setBitmap(wallpaperBitmap, null, true, flags)
                } else {
                    manager.setBitmap(wallpaperBitmap)
                }
            } finally {
                wallpaperBitmap.recycle()
                sourceBitmap.recycle()
            }

            "'${settings.avatarOutfit.shortBadgeBn}' ছবিটি আপনার ফোনের ${target.labelBn}-এ ওয়ালপেপার হিসেবে সেট করা হয়েছে।"
        }
    }

    private fun composeStudioWallpaperBitmap(canvasBmp: Bitmap, portrait: Bitmap) {
        val canvas = Canvas(canvasBmp)
        val w = canvasBmp.width.toFloat()
        val h = canvasBmp.height.toFloat()

        // 1. Deep midnight gradient background seamless with Priya artwork
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, h,
                intArrayOf(
                    Color.parseColor("#030816"),
                    Color.parseColor("#051029"),
                    Color.parseColor("#040B1B")
                ),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, bgPaint)

        // 2. Subtle atmospheric teal radial glow behind character
        val glowCenterY = h * 0.50f
        val glowRadius = w * 0.85f
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w / 2f, glowCenterY, glowRadius,
                intArrayOf(
                    Color.argb(46, 45, 212, 191),
                    Color.argb(18, 56, 189, 248),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(w / 2f, glowCenterY, glowRadius, glowPaint)

        // 3. Center character cleanly leaving subtle breathing space at top for Lock Screen clock
        val srcAspect = portrait.width.toFloat() / portrait.height.toFloat().coerceAtLeast(1f)
        val availableW = w * 0.96f
        val availableH = h * 0.80f

        var drawW = availableW
        var drawH = drawW / srcAspect
        if (drawH > availableH) {
            drawH = availableH
            drawW = drawH * srcAspect
        }

        val left = (w - drawW) / 2f
        val top = ((h - drawH) * 0.62f).coerceAtLeast(h * 0.10f)
        val destRect = RectF(left, top, left + drawW, top + drawH)

        val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(portrait, null, destRect, imgPaint)

        // 4. Soft edge fade at bottom so home dock icons look super crisp
        val fadePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, h * 0.84f, 0f, h,
                Color.TRANSPARENT,
                Color.argb(190, 4, 11, 27),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, h * 0.84f, w, h, fadePaint)
    }

    private fun decodeSelectedAvatarBitmap(context: Context, settings: AssistantSettings): Bitmap? {
        val customPath = when (settings.avatarOutfit) {
            PriyaAvatarOutfit.CUSTOM_1 -> settings.customOutfit1Path
            PriyaAvatarOutfit.CUSTOM_2 -> settings.customOutfit2Path
            else -> ""
        }
        if (customPath.isNotBlank() && File(customPath).exists()) {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(customPath, bounds)
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
            var sample = 1
            while (maxDim / sample > 2200) sample *= 2
            return BitmapFactory.decodeFile(customPath, BitmapFactory.Options().apply { inSampleSize = sample })
        }

        val resId = when (settings.avatarOutfit) {
            PriyaAvatarOutfit.KITCHEN_APRON -> R.drawable.img_priya_outfit_apron_1797431332580
            PriyaAvatarOutfit.COZY_CARDIGAN -> R.drawable.img_priya_outfit_cardigan_1797431334671
            PriyaAvatarOutfit.SKETCH_APRON -> R.drawable.img_priya_colored_sketch_apron_1797433299457
            PriyaAvatarOutfit.SKETCH_CARDIGAN -> R.drawable.img_priya_colored_sketch_cardigan_1797433299783
            else -> R.drawable.img_priya_colored_vcut_1797409875346
        }
        return BitmapFactory.decodeResource(context.resources, resId)
    }
}
