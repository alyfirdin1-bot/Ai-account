package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.provider.Settings
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.PriyaAvatarOutfit
import com.example.di.PriyaAppGraph
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File

class PriyaCharacterWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_PRIYA_WIDGET_UPDATE -> {
                val pending: PendingResult? = runCatching { goAsync() }.getOrNull()
                scope.launch {
                    try {
                        refreshAllWidgetsSync(context)
                    } catch (_: Exception) {
                    } finally {
                        runCatching { pending?.finish() }
                    }
                }
            }

            ACTION_WIDGET_TAP_POPUP -> {
                if (Settings.canDrawOverlays(context)) {
                    val graph = PriyaAppGraph.get(context)
                    scope.launch {
                        runCatching { graph.settingsRepository.setFloatingCharacterEnabled(true) }
                    }
                    graph.floatingOrbManager.showFloatingCharacter()
                } else {
                    val openIntent = Intent(context, MainActivity::class.java).apply {
                        putExtra(EXTRA_OPEN_AVATAR_STUDIO, true)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    }
                    context.startActivity(openIntent)
                }
            }

            ACTION_PRIYA_FLOATING_CHARACTER_SYNC -> {
                val show = intent.getBooleanExtra("show", true)
                val manager = PriyaAppGraph.get(context).floatingOrbManager
                if (show) manager.showFloatingCharacter() else manager.hideFloatingCharacter()
            }
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pending: PendingResult? = runCatching { goAsync() }.getOrNull()
        scope.launch {
            try {
                refreshAllWidgetsSync(context)
            } catch (_: Exception) {
            } finally {
                runCatching { pending?.finish() }
            }
        }
    }

    companion object {
        const val ACTION_PRIYA_WIDGET_UPDATE = "com.example.ACTION_PRIYA_WIDGET_UPDATE"
        const val ACTION_WIDGET_TAP_POPUP = "com.example.ACTION_WIDGET_TAP_POPUP"
        const val ACTION_PRIYA_FLOATING_CHARACTER_SYNC = "com.example.ACTION_PRIYA_FLOATING_CHARACTER_SYNC"
        const val EXTRA_OPEN_AVATAR_STUDIO = "open_avatar_studio"

        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun refreshAllWidgets(context: Context) {
            scope.launch {
                refreshAllWidgetsSync(context)
            }
        }

        private suspend fun refreshAllWidgetsSync(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, PriyaCharacterWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return

            val settings = PriyaAppGraph.get(context).settingsRepository.getCurrentSettings()
            val tapIntent = Intent(context, PriyaCharacterWidgetProvider::class.java).apply {
                action = ACTION_WIDGET_TAP_POPUP
            }
            val tapPending = PendingIntent.getBroadcast(
                context,
                4041,
                tapIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            for (appWidgetId in ids) {
                val views = RemoteViews(context.packageName, R.layout.widget_priya_character)
                views.setOnClickPendingIntent(R.id.widget_root, tapPending)
                views.setTextViewText(
                    R.id.widget_priya_badge,
                    if (settings.avatarHomeAnimEnabled) "প্রিয়া লাইভ • ট্যাপ করুন" else "প্রিয়া • ট্যাপ করুন"
                )
                views.setTextViewText(R.id.widget_priya_outfit_label, settings.avatarOutfit.shortBadgeBn)

                val customPath = when (settings.avatarOutfit) {
                    PriyaAvatarOutfit.CUSTOM_1 -> settings.customOutfit1Path
                    PriyaAvatarOutfit.CUSTOM_2 -> settings.customOutfit2Path
                    else -> ""
                }
                val customBitmap = if (customPath.isNotBlank()) decodeScaledWidgetBitmap(customPath) else null
                if (customBitmap != null) {
                    views.setImageViewBitmap(R.id.widget_priya_image, customBitmap)
                } else {
                    val resId = when (settings.avatarOutfit) {
                        PriyaAvatarOutfit.KITCHEN_APRON -> R.drawable.img_priya_outfit_apron_1797431332580
                        PriyaAvatarOutfit.COZY_CARDIGAN -> R.drawable.img_priya_outfit_cardigan_1797431334671
                        PriyaAvatarOutfit.SKETCH_APRON -> R.drawable.img_priya_colored_sketch_apron_1797433299457
                        PriyaAvatarOutfit.SKETCH_CARDIGAN -> R.drawable.img_priya_colored_sketch_cardigan_1797433299783
                        else -> R.drawable.img_priya_colored_vcut_1797409875346
                    }
                    views.setImageViewResource(R.id.widget_priya_image, resId)
                }

                manager.updateAppWidget(appWidgetId, views)
            }
        }

        private fun decodeScaledWidgetBitmap(path: String): Bitmap? {
            val file = File(path)
            if (!file.exists()) return null
            return runCatching {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(path, opts)
                val maxDim = maxOf(opts.outWidth, opts.outHeight).coerceAtLeast(1)
                var sample = 1
                while (maxDim / sample > 480) {
                    sample *= 2
                }
                val loadOpts = BitmapFactory.Options().apply { inSampleSize = sample }
                BitmapFactory.decodeFile(path, loadOpts)
            }.getOrNull()
        }
    }
}
