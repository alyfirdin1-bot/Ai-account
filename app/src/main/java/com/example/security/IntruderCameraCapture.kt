package com.example.security

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.media.ExifInterface
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import android.util.Size
import androidx.core.content.ContextCompat
import com.example.data.AssistantSettingsRepository
import com.example.data.IntruderLogEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

private const val TAG = "IntruderCamera"

class IntruderCameraCapture(
    private val context: Context,
    private val settingsRepository: AssistantSettingsRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var lastCaptureAtMs = 0L
    private val isCapturing = AtomicBoolean(false)

    @SuppressLint("MissingPermission")
    fun captureSilentFrontPhoto(packageName: String, appLabel: String) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA)
            != PackageManager.PERMISSION_GRANTED
        ) {
            Log.w(TAG, "CAMERA permission not granted; skipping intruder capture")
            return
        }
        val now = System.currentTimeMillis()
        if (now - lastCaptureAtMs < 4_000L) return
        if (!isCapturing.compareAndSet(false, true)) return
        lastCaptureAtMs = now

        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
        if (cameraManager == null) {
            isCapturing.set(false)
            return
        }

        val frontCameraId = runCatching {
            cameraManager.cameraIdList.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_FRONT
            } ?: cameraManager.cameraIdList.firstOrNull()
        }.getOrNull()

        if (frontCameraId == null) {
            isCapturing.set(false)
            return
        }

        val chars = runCatching { cameraManager.getCameraCharacteristics(frontCameraId) }.getOrNull()
        val sensorOrientation = chars?.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 270
        val isFrontFacing = chars?.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_FRONT
        val streamMap = chars?.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)

        val previewSize = chooseOptimalSize(
            streamMap?.getOutputSizes(ImageFormat.YUV_420_888),
            targetWidth = 640,
            targetHeight = 480
        )
        val jpegSize = chooseOptimalSize(
            streamMap?.getOutputSizes(ImageFormat.JPEG),
            targetWidth = 960,
            targetHeight = 720
        )

        val thread = HandlerThread("PriyaIntruderCam").apply { start() }
        val handler = Handler(thread.looper)
        val cleanedUp = AtomicBoolean(false)

        var previewReader: ImageReader? = null
        var jpegReader: ImageReader? = null
        var activeCamera: CameraDevice? = null
        var activeSession: CameraCaptureSession? = null

        fun cleanup() {
            if (!cleanedUp.compareAndSet(false, true)) return
            try {
                activeSession?.stopRepeating()
            } catch (_: Exception) {
            }
            try {
                activeSession?.close()
            } catch (_: Exception) {
            }
            try {
                activeCamera?.close()
            } catch (_: Exception) {
            }
            try {
                previewReader?.close()
            } catch (_: Exception) {
            }
            try {
                jpegReader?.close()
            } catch (_: Exception) {
            }
            thread.quitSafely()
            isCapturing.set(false)
        }

        // Watchdog timeout so camera hardware is never held longer than 6 seconds
        handler.postDelayed({ cleanup() }, 6_000L)

        try {
            previewReader = ImageReader.newInstance(
                previewSize.width,
                previewSize.height,
                ImageFormat.YUV_420_888,
                2
            ).apply {
                setOnImageAvailableListener({ reader ->
                    try {
                        reader.acquireLatestImage()?.close()
                    } catch (_: Exception) {
                    }
                }, handler)
            }

            jpegReader = ImageReader.newInstance(
                jpegSize.width,
                jpegSize.height,
                ImageFormat.JPEG,
                2
            )

            val stillFired = AtomicBoolean(false)
            val retriedDarkFrame = AtomicBoolean(false)
            var currentSession: CameraCaptureSession? = null
            var currentCamera: CameraDevice? = null

            fun fireStillCapture() {
                val cam = currentCamera ?: return
                val session = currentSession ?: return
                val surface = jpegReader?.surface ?: return
                if (cleanedUp.get()) return
                try {
                    val stillReq = cam.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE).apply {
                        addTarget(surface)
                        set(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO)
                        set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
                        set(CaptureRequest.CONTROL_AWB_MODE, CaptureRequest.CONTROL_AWB_MODE_AUTO)
                        set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                        set(CaptureRequest.JPEG_QUALITY, 92.toByte())
                        set(CaptureRequest.JPEG_ORIENTATION, sensorOrientation)
                    }.build()
                    session.capture(stillReq, null, handler)
                } catch (e: Exception) {
                    Log.e(TAG, "Still capture request failed", e)
                    cleanup()
                }
            }

            jpegReader.setOnImageAvailableListener({ reader ->
                val image = reader.acquireLatestImage() ?: return@setOnImageAvailableListener
                try {
                    val buffer = image.planes[0].buffer
                    val bytes = ByteArray(buffer.remaining())
                    buffer.get(bytes)

                    val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    // If the frame is still pitch black and we haven't retried once yet, let AE run longer
                    if (decoded != null && isFrameTooDark(decoded) && retriedDarkFrame.compareAndSet(false, true)) {
                        Log.w(TAG, "Captured frame was dark; letting AE warm up 500ms more and retrying")
                        decoded.recycle()
                        handler.postDelayed({ fireStillCapture() }, 500L)
                        return@setOnImageAvailableListener
                    }

                    val finalBytes = if (decoded != null) {
                        val normalized = normalizeOrientationIfNeeded(decoded, bytes, isFrontFacing)
                        val out = ByteArrayOutputStream()
                        normalized.compress(Bitmap.CompressFormat.JPEG, 90, out)
                        if (normalized !== decoded) normalized.recycle()
                        decoded.recycle()
                        out.toByteArray()
                    } else {
                        bytes
                    }

                    val dir = File(context.filesDir, "intruders").apply { mkdirs() }
                    val file = File(dir, "intruder_${System.currentTimeMillis()}.jpg")
                    FileOutputStream(file).use { it.write(finalBytes) }

                    scope.launch {
                        settingsRepository.addIntruderLog(
                            IntruderLogEntry(
                                id = UUID.randomUUID().toString(),
                                packageName = packageName,
                                appLabel = appLabel,
                                imagePath = file.absolutePath
                            )
                        )
                    }
                    Log.d(TAG, "Captured intruder photo: ${file.absolutePath} (${finalBytes.size} bytes)")
                    cleanup()
                } catch (e: Exception) {
                    Log.e(TAG, "Failed saving intruder image", e)
                    cleanup()
                } finally {
                    image.close()
                }
            }, handler)

            cameraManager.openCamera(frontCameraId, object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    activeCamera = camera
                    currentCamera = camera
                    val pSurface = previewReader?.surface
                    val jSurface = jpegReader?.surface
                    if (pSurface == null || jSurface == null || cleanedUp.get()) {
                        cleanup()
                        return
                    }
                    try {
                        @Suppress("DEPRECATION")
                        camera.createCaptureSession(
                            listOf(pSurface, jSurface),
                            object : CameraCaptureSession.StateCallback() {
                                override fun onConfigured(session: CameraCaptureSession) {
                                    if (cleanedUp.get()) {
                                        cleanup()
                                        return
                                    }
                                    activeSession = session
                                    currentSession = session
                                    try {
                                        val previewReq = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                                            addTarget(pSurface)
                                            set(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO)
                                            set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
                                            set(CaptureRequest.CONTROL_AWB_MODE, CaptureRequest.CONTROL_AWB_MODE_AUTO)
                                            set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                                        }.build()

                                        var frameCount = 0
                                        val startedAtMs = System.currentTimeMillis()
                                        session.setRepeatingRequest(
                                            previewReq,
                                            object : CameraCaptureSession.CaptureCallback() {
                                                override fun onCaptureCompleted(
                                                    s: CameraCaptureSession,
                                                    request: CaptureRequest,
                                                    result: TotalCaptureResult
                                                ) {
                                                    if (stillFired.get() || cleanedUp.get()) return
                                                    frameCount++
                                                    val elapsed = System.currentTimeMillis() - startedAtMs
                                                    val aeState = result.get(CaptureResult.CONTROL_AE_STATE)
                                                    val aeReady = aeState == CaptureResult.CONTROL_AE_STATE_CONVERGED ||
                                                        aeState == CaptureResult.CONTROL_AE_STATE_LOCKED ||
                                                        aeState == CaptureResult.CONTROL_AE_STATE_FLASH_REQUIRED

                                                    // Wait for AE convergence (min 6 frames / 250ms) OR 750ms max warmup
                                                    if ((frameCount >= 6 && elapsed >= 250L && aeReady) || elapsed >= 750L) {
                                                        if (stillFired.compareAndSet(false, true)) {
                                                            fireStillCapture()
                                                        }
                                                    }
                                                }
                                            },
                                            handler
                                        )

                                        // Backup timer in case repeating callback stops early on a custom HAL
                                        handler.postDelayed({
                                            if (stillFired.compareAndSet(false, true)) {
                                                fireStillCapture()
                                            }
                                        }, 1_100L)
                                    } catch (e: Exception) {
                                        Log.e(TAG, "Repeating preview request failed, falling back to direct still capture", e)
                                        if (stillFired.compareAndSet(false, true)) {
                                            fireStillCapture()
                                        }
                                    }
                                }

                                override fun onConfigureFailed(session: CameraCaptureSession) {
                                    Log.w(TAG, "CameraCaptureSession configure failed")
                                    cleanup()
                                }
                            },
                            handler
                        )
                    } catch (e: Exception) {
                        Log.e(TAG, "createCaptureSession failed", e)
                        cleanup()
                    }
                }

                override fun onDisconnected(camera: CameraDevice) {
                    cleanup()
                }

                override fun onError(camera: CameraDevice, error: Int) {
                    Log.w(TAG, "CameraDevice error=$error")
                    cleanup()
                }
            }, handler)
        } catch (e: Exception) {
            Log.e(TAG, "Intruder front camera capture failed", e)
            cleanup()
        }
    }

    private fun chooseOptimalSize(sizes: Array<Size>?, targetWidth: Int, targetHeight: Int): Size {
        if (sizes.isNullOrEmpty()) return Size(targetWidth, targetHeight)
        return sizes.minByOrNull { size ->
            val dw = kotlin.math.abs(size.width - targetWidth)
            val dh = kotlin.math.abs(size.height - targetHeight)
            dw + dh
        } ?: Size(targetWidth, targetHeight)
    }

    private fun isFrameTooDark(bitmap: Bitmap): Boolean {
        val stepX = (bitmap.width / 16).coerceAtLeast(1)
        val stepY = (bitmap.height / 16).coerceAtLeast(1)
        var totalLuma = 0L
        var samples = 0
        var y = 0
        while (y < bitmap.height) {
            var x = 0
            while (x < bitmap.width) {
                val pixel = bitmap.getPixel(x, y)
                val r = (pixel shr 16) and 0xFF
                val g = (pixel shr 8) and 0xFF
                val b = pixel and 0xFF
                totalLuma += (r * 299 + g * 587 + b * 114) / 1000
                samples++
                x += stepX
            }
            y += stepY
        }
        val avgLuma = if (samples > 0) totalLuma.toFloat() / samples else 0f
        return avgLuma < 8f
    }

    private fun normalizeOrientationIfNeeded(bitmap: Bitmap, jpegBytes: ByteArray, mirrorHorizontal: Boolean): Bitmap {
        val orientation = runCatching {
            ExifInterface(jpegBytes.inputStream()).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val rotationDegrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }

        if (rotationDegrees == 0f && !mirrorHorizontal) return bitmap

        val matrix = Matrix().apply {
            if (rotationDegrees != 0f) postRotate(rotationDegrees)
            if (mirrorHorizontal) postScale(-1f, 1f)
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    companion object {
        fun decodeIntruderBitmap(path: String): Bitmap? {
            val file = File(path)
            if (!file.exists() || file.length() == 0L) return null
            return runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
        }
    }
}
