package com.example.service

import android.os.Build
import android.telecom.Call
import android.telecom.CallScreeningService
import androidx.annotation.RequiresApi
import com.example.di.PriyaAppGraph

/**
 * Receives the exact incoming SIM phone number on Android 10+ (API 29+) without needing
 * Google Play-restricted READ_CALL_LOG permission, and hands it immediately to PriyaCallManager
 * for contact-name lookup, Bengali voice announcement, and optional auto-answer.
 */
@RequiresApi(Build.VERSION_CODES.Q)
class PriyaCallScreeningService : CallScreeningService() {

    override fun onScreenCall(callDetails: Call.Details) {
        if (callDetails.callDirection == Call.Details.DIRECTION_INCOMING) {
            val number = callDetails.handle?.schemeSpecificPart?.trim().orEmpty()
            if (number.isNotEmpty()) {
                PriyaAppGraph.get(applicationContext).callManager.onIncomingCallSignal(
                    rawNumber = number,
                    rawLabel = null
                )
            }
        }
        respondToCall(callDetails, CallResponse.Builder().build())
    }
}
