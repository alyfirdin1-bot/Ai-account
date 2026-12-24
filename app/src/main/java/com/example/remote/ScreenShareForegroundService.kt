package com.example.remote

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.util.Base64
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.di.PriyaAppGraph
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.ByteArrayOutputStream

private const val TAG = "ScreenShareFGService"
private const val CHANNEL_ID = "priya_screen_share_channel"
private const val NOTIFICATION_ID = 7002

class ScreenShareForegroundService : Service() {

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var captureThread: HandlerThread? = null
    private var captureHandler: Handler? = null
    private var lastFrameUploadMs = 0L

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            Log.d(TAG, "MediaProjection stopped by system or user")
            stopCaptureAndService()
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopCaptureAndService()
            return START_NOT_STICKY
        }

        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
            ?: Activity.RESULT_CANCELED
        val resultData: Intent? = if (intent == null) {
            null
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(EXTRA_RESULT_DATA)
        }

        if (resultCode != Activity.RESULT_OK || resultData == null) {
            Log.w(TAG, "Missing valid MediaProjection result; stopping service")
            stopSelf()
            return START_NOT_STICKY
        }

        startAsProjectionForegroundService()
        startScreenCapture(resultCode, resultData)
        return START_NOT_STICKY
    }

    private fun startAsProjectionForegroundService() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun startScreenCapture(resultCode: Int, data: Intent) {
        releaseCaptureResources()

        val projectionManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val projection = projectionManager.getMediaProjection(resultCode, data)
        if (projection == null) {
            stopCaptureAndService()
            return
        }
        mediaProjection = projection

        val thread = HandlerThread("ScreenShareCaptureThread").apply { start() }
        captureThread = thread
        val handler = Handler(thread.looper)
        captureHandler = handler

        projection.registerCallback(projectionCallback, handler)

        val dm = resources.displayMetrics
        val rawW = dm.widthPixels.coerceAtLeast(1)
        val rawH = dm.heightPixels.coerceAtLeast(1)
        val aspectRatio = rawW.toFloat() / rawH.toFloat()

        val targetW = 360
        val targetH = (targetW / aspectRatio).toInt().coerceIn(320, 900)
        val densityDpi = dm.densityDpi

        val reader = ImageReader.newInstance(targetW, targetH, PixelFormat.RGBA_8888, 2)
        imageReader = reader

        val sync = PriyaAppGraph.get(applicationContext).remoteControllerSync
        _isSharing.value = true
        sync.setScreenShareState(requested = false, accepted = true, active = true)

        reader.setOnImageAvailableListener({ r ->
            val now = System.currentTimeMillis()
            val image = try {
                r.acquireLatestImage()
            } catch (_: Exception) {
                null
            } ?: return@setOnImageAvailableListener

            try {
                if (now - lastFrameUploadMs < 450L) {
                    return@setOnImageAvailableListener
                }
                lastFrameUploadMs = now

                val plane = image.planes.firstOrNull() ?: return@setOnImageAvailableListener
                val buffer = plane.buffer
                val pixelStride = plane.pixelStride
                val rowStride = plane.rowStride
                val rowPadding = rowStride - pixelStride * targetW

                val rawBitmap = Bitmap.createBitmap(
                    targetW + rowPadding / pixelStride,
                    targetH,
                    Bitmap.Config.ARGB_8888
                )
                rawBitmap.copyPixelsFromBuffer(buffer)

                val croppedBitmap = if (rowPadding > 0) {
                    Bitmap.createBitmap(rawBitmap, 0, 0, targetW, targetH).also {
                        rawBitmap.recycle()
                    }
                } else {
                    rawBitmap
                }

                val baos = ByteArrayOutputStream()
                croppedBitmap.compress(Bitmap.CompressFormat.JPEG, 48, baos)
                croppedBitmap.recycle()

                val jpegBytes = baos.toByteArray()
                _latestFrameJpeg.value = jpegBytes
                val base64 = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
                sync.pushScreenFrame(base64, aspectRatio)
            } catch (e: Exception) {
                Log.w(TAG, "Frame encode/upload error", e)
            } finally {
                image.close()
            }
        }, handler)

        virtualDisplay = projection.createVirtualDisplay(
            "PriyaRemoteScreenMirror",
            targetW,
            targetH,
            densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            reader.surface,
            null,
            handler
        )
    }

    private fun stopCaptureAndService() {
        _isSharing.value = false
        _latestFrameJpeg.value = null
        releaseCaptureResources()
        try {
            PriyaAppGraph.get(applicationContext).remoteControllerSync
                .setScreenShareState(requested = false, accepted = false, active = false, clearFrame = true)
        } catch (_: Exception) {
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun releaseCaptureResources() {
        try {
            virtualDisplay?.release()
        } catch (_: Exception) {
        }
        virtualDisplay = null

        try {
            imageReader?.setOnImageAvailableListener(null, null)
            imageReader?.close()
        } catch (_: Exception) {
        }
        imageReader = null

        try {
            mediaProjection?.unregisterCallback(projectionCallback)
            mediaProjection?.stop()
        } catch (_: Exception) {
        }
        mediaProjection = null

        try {
            captureThread?.quitSafely()
        } catch (_: Exception) {
        }
        captureThread = null
        captureHandler = null
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "লাইভ স্ক্রিন শেয়ার",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "অন্য ডিভাইসের সাথে লাইভ স্ক্রিন মিররিং চালু আছে"
                setShowBadge(false)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val pendingOpen = PendingIntent.getActivity(
            this,
            10,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, ScreenShareForegroundService::class.java).apply {
            action = ACTION_STOP
        }
        val pendingStop = PendingIntent.getService(
            this,
            11,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("লাইভ স্ক্রিন শেয়ার চালু আছে")
            .setContentText("অ্যাডমিন ডিভাইস থেকে স্ক্রিন দেখা ও কন্ট্রোল করা যাচ্ছে")
            .setContentIntent(pendingOpen)
            .setOngoing(true)
            .setSilent(true)
            .addAction(0, "শেয়ার বন্ধ করুন", pendingStop)
            .build()
    }

    override fun onDestroy() {
        _isSharing.value = false
        _latestFrameJpeg.value = null
        releaseCaptureResources()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "com.example.remote.ACTION_START_SCREEN_SHARE"
        const val ACTION_STOP = "com.example.remote.ACTION_STOP_SCREEN_SHARE"
        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_RESULT_DATA = "extra_result_data"

        private val _isSharing = MutableStateFlow(false)
        val isSharing: StateFlow<Boolean> = _isSharing.asStateFlow()

        private val _latestFrameJpeg = MutableStateFlow<ByteArray?>(null)
        val latestFrameJpeg: StateFlow<ByteArray?> = _latestFrameJpeg.asStateFlow()

        fun decodeLatestScreenBitmap(): Bitmap? {
            val bytes = _latestFrameJpeg.value ?: return null
            if (bytes.isEmpty()) return null
            return runCatching {
                android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }.getOrNull()
        }

        fun start(context: Context, resultCode: Int, data: Intent) {
            val intent = Intent(context, ScreenShareForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, data)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, ScreenShareForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            try {
                context.startService(intent)
            } catch (_: Exception) {
            }
        }
    }
}
