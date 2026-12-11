package com.example.remote

import android.content.Context
import android.os.Build
import android.provider.Settings
import android.util.Log
import com.example.service.PriyaAccessibilityService
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private const val TAG = "RemoteControllerSync"

class RemoteControllerSync(
    private val context: Context,
    private val db: FirebaseFirestore
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var commandListener: ListenerRegistration? = null
    private var heartbeatJob: kotlinx.coroutines.Job? = null

    val deviceId: String by lazy {
        Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
            .ifBlank { "device_${Build.MODEL.hashCode()}" }
    }

    val deviceName: String by lazy {
        "${Build.MANUFACTURER} ${Build.MODEL}"
    }

    fun startSync() {
        val docRef = db.collection("remote_sessions").document(deviceId)

        // 1. Publish online status & heartbeat
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (true) {
                try {
                    docRef.set(
                        mapOf(
                            "deviceName" to deviceName,
                            "isOnline" to true,
                            "updatedAt" to FieldValue.serverTimestamp()
                        ),
                        com.google.firebase.firestore.SetOptions.merge()
                    )
                } catch (e: Exception) {
                    Log.w(TAG, "Heartbeat failed", e)
                }
                kotlinx.coroutines.delay(10_000L)
            }
        }

        // 2. Listen to incoming commands
        commandListener?.remove()
        commandListener = db.collection("remote_sessions").document(deviceId)
            .collection("commands")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "Command listener error", error)
                    return@addSnapshotListener
                }
                if (snapshot == null) return@addSnapshotListener

                for (docChange in snapshot.documentChanges) {
                    if (docChange.type == com.google.firebase.firestore.DocumentChange.Type.ADDED) {
                        val cmd = docChange.document.toObject(RemoteCommand::class.java)
                        val service = PriyaAccessibilityService.instance
                        if (service != null) {
                            RemoteControlExecutor.executeCommand(
                                service = service,
                                action = cmd.action,
                                x = cmd.x,
                                y = cmd.y,
                                extraText = cmd.extraText
                            )
                        } else {
                            Log.w(TAG, "PriyaAccessibilityService not running; cannot execute remote command: ${cmd.action}")
                        }

                        // Delete processed command to keep subcollection clean
                        docChange.document.reference.delete()
                    }
                }
            }
    }

    fun stopSync() {
        heartbeatJob?.cancel()
        commandListener?.remove()
        commandListener = null

        scope.launch {
            try {
                db.collection("remote_sessions").document(deviceId)
                    .update(mapOf("isOnline" to false, "updatedAt" to FieldValue.serverTimestamp()))
            } catch (_: Exception) {
            }
        }
    }

    suspend fun sendAdminCommand(targetDeviceId: String, action: String, x: Float = 0f, y: Float = 0f, extraText: String = "") {
        val cmdRef = db.collection("remote_sessions").document(targetDeviceId)
            .collection("commands").document()
        val cmd = RemoteCommand(
            commandId = cmdRef.id,
            action = action,
            x = x,
            y = y,
            extraText = extraText,
            timestampMillis = System.currentTimeMillis()
        )
        cmdRef.set(cmd).awaitSafely()
    }

    private suspend fun <T> com.google.android.gms.tasks.Task<T>.awaitSafely(): T? {
        return try {
            com.google.android.gms.tasks.Tasks.await(this)
        } catch (_: Exception) {
            null
        }
    }
}
