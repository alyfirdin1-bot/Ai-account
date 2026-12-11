package com.example.ui.screens.hub

import androidx.compose.foundation.lazy.LazyListScope
import com.example.ui.components.RemoteControlHubCard

fun LazyListScope.smartHubRemoteControlSection(
    currentDeviceId: String,
    currentDeviceName: String,
    onSendCommand: (String, String, Float, Float, String) -> Unit
) {
    item {
        RemoteControlHubCard(
            currentDeviceId = currentDeviceId,
            currentDeviceName = currentDeviceName,
            onSendCommand = onSendCommand
        )
    }
}
