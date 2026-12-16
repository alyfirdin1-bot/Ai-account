package com.example.ui.screens.hub

import androidx.compose.foundation.lazy.LazyListScope
import com.example.ui.components.RemoteControlHubCard

fun LazyListScope.smartHubRemoteControlSection(
    currentDeviceId: String,
    currentDeviceName: String,
    isScreenSharingLocally: Boolean,
    onStartLocalScreenShare: () -> Unit,
    onStopLocalScreenShare: () -> Unit,
    onSendCommand: (String, String, Float, Float, String) -> Unit
) {
    item {
        RemoteControlHubCard(
            currentDeviceId = currentDeviceId,
            currentDeviceName = currentDeviceName,
            isScreenSharingLocally = isScreenSharingLocally,
            onStartLocalScreenShare = onStartLocalScreenShare,
            onStopLocalScreenShare = onStopLocalScreenShare,
            onSendCommand = onSendCommand
        )
    }
}
