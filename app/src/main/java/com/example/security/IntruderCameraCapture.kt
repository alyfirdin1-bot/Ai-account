package com.example.security

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.data.AssistantSettingsRepository
import com.example.data.IntruderLogEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

private const val TAG = "IntruderCamera"

class IntruderCameraCapture(
    private val context: Context,
    private val settingsRepository: AssistantSettingsRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var lastCaptureAtMs = 0L

    @SuppressLint("MissingPermission")
    fun captureSilentFrontPhoto(packageName: String, appLabel: String) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val now = System.currentTimeMillis()
        if (now - lastCaptureAtMs < 10_000L) return
        lastCaptureAtMs = now

        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
        val frontCameraId = cameraManager.cameraIdList.firstOrNull { id ->
            val chars = cameraManager.getCameraCharacteristics(id)
            chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_FRONT
        } ?: cameraManager.cameraIdList.firstOrNull() ?: return

        val thread = HandlerThread("PriyaIntruderCam").apply { start() }
        val handler = Handler(thread.looper)

        try {
            val imageReader = ImageReader.newInstance(640, 480, ImageFormat.JPEG, 2)
            var activeCamera: CameraDevice? = null

            fun cleanup() {
                try {
                    activeCamera?.close()
                } catch (_: Exception) {
                }
                try {
                    imageReader.close()
                } catch (_: Exception) {
                }
                thread.quitSafely()
            }

            imageReader.setOnImageAvailableListener({ reader ->
                val image = reader.acquireLatestImage() ?: return@setOnImageAvailableListener
                try {
                    val buffer = image.planes[0].buffer
                    val bytes = ByteArray(buffer.remaining())
                    buffer.get(bytes)

                    val dir = File(context.filesDir, "intruders").apply { mkdirs() }
                    val file = File(dir, "intruder_${System.currentTimeMillis()}.jpg")
                    FileOutputStream(file).use { it.write(bytes) }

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
                    Log.d(TAG, "Captured intruder photo: ${file.absolutePath}")
                } catch (e: Exception) {
                    Log.e(TAG, "Failed saving intruder image", e)
                } finally {
                    image.close()
                    cleanup()
                }
            }, handler)

            cameraManager.openCamera(frontCameraId, object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    activeCamera = camera
                    try {
                        @Suppress("DEPRECATION")
                        camera.createCaptureSession(
                            listOf(imageReader.surface),
                            object : CameraCaptureSession.StateCallback() {
                                override fun onConfigured(session: CameraCaptureSession) {
                                    try {
                                        val req = camera.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE).apply {
                                            addTarget(imageReader.surface)
                                            set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                                            set(CaptureRequest.JPEG_ORIENTATION, 270)
                                        }.build()
                                        session.capture(req, null, handler)
                                    } catch (e: Exception) {
                                        Log.e(TAG, "Capture request failed", e)
                                        cleanup()
                                    }
                                }

                                override fun onConfigureFailed(session: CameraCaptureSession) {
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
            thread.quitSafely()
        }
    }
}
