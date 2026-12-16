package com.example.remote

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.ServerTimestamp

data class RemoteSession(
    @DocumentId val deviceId: String = "",
    val deviceName: String = "",
    val isOnline: Boolean = true,
    val screenShareActive: Boolean = false,
    val remoteControlActive: Boolean = false,
    val screenShareRequested: Boolean = false,
    val screenShareAccepted: Boolean = false,
    val screenFrameBase64: String = "",
    val screenAspectRatio: Float = 0.5f,
    val frameTimestampMillis: Long = 0L,
    val lastAction: String = "NONE",
    val touchX: Float = 0f,
    val touchY: Float = 0f,
    val extraText: String = "",
    val actionTimestampMillis: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class RemoteCommand(
    @DocumentId val commandId: String = "",
    val action: String = "TAP", // TAP, SWIPE, BACK, HOME, RECENTS, TYPE, NOTIFICATIONS, QUICK_SETTINGS, VOLUME_UP, VOLUME_DOWN, OPEN_APP, REQUEST_SCREEN_SHARE, ACCEPT_SCREEN_SHARE, DENY_SCREEN_SHARE, STOP_SCREEN_SHARE
    val x: Float = 0f,
    val y: Float = 0f,
    val extraText: String = "",
    val timestampMillis: Long = 0L
)
