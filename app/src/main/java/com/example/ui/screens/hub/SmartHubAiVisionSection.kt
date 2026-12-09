package com.example.ui.screens.hub

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BubbleChart
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.ai.ImageAspectOption
import com.example.data.AssistantSettings
import com.example.data.DocumentScanResult
import com.example.data.ImageGenUiState
import com.example.data.InterpreterLanguage
import com.example.data.InterpreterTurn
import com.example.data.MeetingSummaryResult
import com.example.ui.SystemPermissionsStatus
import com.example.ui.theme.MidnightCard
import com.example.ui.theme.MidnightOutline
import com.example.ui.theme.MidnightSurfaceVariant
import com.example.ui.theme.MidnightVoid
import com.example.ui.theme.PriyaAmber
import com.example.ui.theme.PriyaEmerald
import com.example.ui.theme.PriyaRose
import com.example.ui.theme.PriyaSky
import com.example.ui.theme.PriyaTeal
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
fun LazyListScope.smartHubAiVisionSection(
    settings: AssistantSettings,
    permissions: SystemPermissionsStatus,
    floatingOrbVisible: Boolean,
    isVisionBusy: Boolean,
    lastVisionResult: String?,
    isDocBusy: Boolean,
    lastDocumentScan: DocumentScanResult?,
    imageGenState: ImageGenUiState,
    interpreterTurns: List<InterpreterTurn>,
    isInterpreterBusy: Boolean,
    isRecordingMeeting: Boolean,
    meetingElapsedSeconds: Int,
    isMeetingBusy: Boolean,
    lastMeetingSummary: MeetingSummaryResult?,
    onToggleFloatingOrb: (Boolean) -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onTranslateCurrentScreen: () -> Unit,
    onAnalyzeCameraBitmap: (Bitmap, String) -> Unit,
    onAnalyzePickedUri: (Uri, String) -> Unit,
    onClearVisionResult: () -> Unit,
    onScanDocumentBitmap: (Bitmap) -> Unit,
    onScanDocumentUri: (Uri) -> Unit,
    onSaveScannedBillToFinance: (DocumentScanResult) -> Unit,
    onCreateReminderFromScan: (String, Int) -> Unit,
    onClearDocumentScan: () -> Unit,
    onGenerateAiImage: (String, ImageAspectOption) -> Unit,
    onSaveGeneratedImage: (Bitmap) -> Unit,
    onShareGeneratedImage: (Bitmap, String) -> Unit,
    onTranslateInterpreterTurn: (String, InterpreterLanguage, InterpreterLanguage) -> Unit,
    onClearInterpreterTurns: () -> Unit,
    onToggleMeetingRecording: () -> Unit,
    onSaveMeetingSummaryToNotes: (MeetingSummaryResult) -> Unit,
    onClearMeetingSummary: () -> Unit
) {
    // 1. Floating AI Orb
    item {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MidnightCard,
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth()
                .border(1.dp, MidnightOutline, RoundedCornerShape(22.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.BubbleChart, contentDescription = null, tint = PriyaTeal)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("ফ্লোটিং এআই অর্ব", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                if (floatingOrbVisible) "যেকোনো অ্যাপের উপরে বাবল ভাসছে"
                                else "অন্য অ্যাপে থেকেই এক ট্যাপে ভয়েস ও অনুবাদ",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                    Switch(
                        checked = settings.floatingOrbEnabled && floatingOrbVisible,
                        onCheckedChange = onToggleFloatingOrb,
                        colors = SwitchDefaults.colors(checkedTrackColor = PriyaTeal),
                        modifier = Modifier.testTag("floating_orb_switch")
                    )
                }
                if (!permissions.overlayGranted) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onOpenOverlaySettings,
                        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize()
                    ) {
                        Text("Display Over Other Apps অনুমতি দিন", color = PriyaAmber)
                    }
                }
            }
        }
    }

    // 2. Vision, Screen Translator & AI Document/Prescription/Bill Scanner
    item {
        VisionAndDocScannerCard(
            isVisionBusy = isVisionBusy,
            lastVisionResult = lastVisionResult,
            isDocBusy = isDocBusy,
            lastDocumentScan = lastDocumentScan,
            onTranslateCurrentScreen = onTranslateCurrentScreen,
            onAnalyzeCameraBitmap = onAnalyzeCameraBitmap,
            onAnalyzePickedUri = onAnalyzePickedUri,
            onClearVisionResult = onClearVisionResult,
            onScanDocumentBitmap = onScanDocumentBitmap,
            onScanDocumentUri = onScanDocumentUri,
            onSaveScannedBillToFinance = onSaveScannedBillToFinance,
            onCreateReminderFromScan = onCreateReminderFromScan,
            onClearDocumentScan = onClearDocumentScan
        )
    }

    // 3. AI Image Generator & Smart Status Maker (gemini-nano-banana-2.1)
    item {
        AiImageGeneratorCard(
            imageGenState = imageGenState,
            onGenerateAiImage = onGenerateAiImage,
            onSaveGeneratedImage = onSaveGeneratedImage,
            onShareGeneratedImage = onShareGeneratedImage
        )
    }

    // 4. Real-Time Live Interpreter
    item {
        LiveInterpreterCard(
            turns = interpreterTurns,
            isBusy = isInterpreterBusy,
            onTranslate = onTranslateInterpreterTurn,
            onClear = onClearInterpreterTurns
        )
    }

    // 5. AI Audio / Meeting Recorder & Smart Summary
    item {
        MeetingRecorderCard(
            isRecording = isRecordingMeeting,
            elapsedSeconds = meetingElapsedSeconds,
            isBusy = isMeetingBusy,
            summary = lastMeetingSummary,
            onToggleRecording = onToggleMeetingRecording,
            onSaveToNotes = onSaveMeetingSummaryToNotes,
            onClearSummary = onClearMeetingSummary
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VisionAndDocScannerCard(
    isVisionBusy: Boolean,
    lastVisionResult: String?,
    isDocBusy: Boolean,
    lastDocumentScan: DocumentScanResult?,
    onTranslateCurrentScreen: () -> Unit,
    onAnalyzeCameraBitmap: (Bitmap, String) -> Unit,
    onAnalyzePickedUri: (Uri, String) -> Unit,
    onClearVisionResult: () -> Unit,
    onScanDocumentBitmap: (Bitmap) -> Unit,
    onScanDocumentUri: (Uri) -> Unit,
    onSaveScannedBillToFinance: (DocumentScanResult) -> Unit,
    onCreateReminderFromScan: (String, Int) -> Unit,
    onClearDocumentScan: () -> Unit
) {
    val context = LocalContext.current
    var visionQuestion by remember { mutableStateOf("") }
    var docModePending by remember { mutableStateOf(false) }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp ->
        if (bmp != null) {
            if (docModePending) onScanDocumentBitmap(bmp) else onAnalyzeCameraBitmap(bmp, visionQuestion)
        }
    }
    val camPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) cameraLauncher.launch(null)
    }
    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            if (docModePending) onScanDocumentUri(uri) else onAnalyzePickedUri(uri, visionQuestion)
        }
    }

    fun launchCamera(isDoc: Boolean) {
        docModePending = isDoc
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            cameraLauncher.launch(null)
        } else {
            camPermLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    fun launchGallery(isDoc: Boolean) {
        docModePending = isDoc
        galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MidnightCard,
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxWidth()
            .border(1.dp, MidnightOutline, RoundedCornerShape(22.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.DocumentScanner, contentDescription = null, tint = PriyaSky)
                Spacer(modifier = Modifier.width(8.dp))
                Text("AI ডকুমেন্ট, প্রেসক্রিপশন ও স্ক্রিন ভিশন", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            }

            OutlinedTextField(
                value = visionQuestion,
                onValueChange = { visionQuestion = it },
                label = { Text("প্রশ্ন (ঐচ্ছিক - যেমন: এটি বাংলায় বুঝিয়ে বলো)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PriyaTeal,
                    unfocusedBorderColor = MidnightOutline,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier.fillMaxWidth().testTag("vision_question_input")
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { launchCamera(isDoc = false) },
                    enabled = !isVisionBusy && !isDocBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = PriyaTeal, contentColor = MidnightVoid),
                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("vision_camera_button")
                ) {
                    Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("ক্যামেরা Q&A")
                }
                OutlinedButton(
                    onClick = { launchGallery(isDoc = false) },
                    enabled = !isVisionBusy && !isDocBusy,
                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("vision_gallery_button")
                ) {
                    Icon(Icons.Filled.Image, contentDescription = null, tint = PriyaSky, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("ছবি বাছুন", color = PriyaSky)
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { launchCamera(isDoc = true) },
                    enabled = !isVisionBusy && !isDocBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = PriyaAmber, contentColor = MidnightVoid),
                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("scan_doc_camera_button")
                ) {
                    Icon(Icons.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("বিল/প্রেসক্রিপশন")
                }
                OutlinedButton(
                    onClick = { launchGallery(isDoc = true) },
                    enabled = !isVisionBusy && !isDocBusy,
                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("scan_doc_gallery_button")
                ) {
                    Text("গ্যালারি স্ক্যান", color = PriyaAmber)
                }
            }

            OutlinedButton(
                onClick = onTranslateCurrentScreen,
                enabled = !isVisionBusy && !isDocBusy,
                modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("vision_translate_screen_button")
            ) {
                Icon(Icons.Filled.Translate, contentDescription = null, tint = PriyaTeal, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("স্ক্রিনের লেখা বাংলায় অনুবাদ করুন", color = PriyaTeal)
            }

            if (isVisionBusy || isDocBusy) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator(color = PriyaTeal, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                    Text("প্রিয়া ছবি/ডকুমেন্ট বিশ্লেষণ করছে...", color = TextSecondary)
                }
            }

            if (lastDocumentScan != null) {
                Surface(shape = RoundedCornerShape(14.dp), color = MidnightSurfaceVariant, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${lastDocumentScan.docType}: ${lastDocumentScan.title}", style = MaterialTheme.typography.titleSmall, color = PriyaAmber)
                            IconButton(onClick = onClearDocumentScan, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Filled.Close, contentDescription = "বন্ধ করুন", tint = TextSecondary, modifier = Modifier.size(16.dp))
                            }
                        }
                        Text(lastDocumentScan.summaryBn, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if ((lastDocumentScan.totalAmountBdt ?: 0.0) > 0.0) {
                                OutlinedButton(onClick = { onSaveScannedBillToFinance(lastDocumentScan) }) {
                                    Text("খরচে সেভ (${lastDocumentScan.totalAmountBdt?.toInt()}৳)", color = PriyaEmerald)
                                }
                            }
                            if (!lastDocumentScan.suggestedReminderTitle.isNullOrBlank()) {
                                OutlinedButton(onClick = {
                                    onCreateReminderFromScan(
                                        lastDocumentScan.suggestedReminderTitle,
                                        lastDocumentScan.suggestedReminderMinutes ?: 60
                                    )
                                }) {
                                    Text("রিমাইন্ডার সেট করুন", color = PriyaSky)
                                }
                            }
                        }
                    }
                }
            }

            if (!lastVisionResult.isNullOrBlank()) {
                Surface(shape = RoundedCornerShape(14.dp), color = MidnightSurfaceVariant, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("প্রিয়ার ভিশন বিশ্লেষণ", style = MaterialTheme.typography.labelLarge, color = PriyaTeal)
                            IconButton(onClick = onClearVisionResult, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Filled.Close, contentDescription = "মুছুন", tint = TextSecondary, modifier = Modifier.size(16.dp))
                            }
                        }
                        Text(lastVisionResult, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiImageGeneratorCard(
    imageGenState: ImageGenUiState,
    onGenerateAiImage: (String, ImageAspectOption) -> Unit,
    onSaveGeneratedImage: (Bitmap) -> Unit,
    onShareGeneratedImage: (Bitmap, String) -> Unit
) {
    var prompt by remember { mutableStateOf("") }
    var aspect by remember { mutableStateOf(ImageAspectOption.SQUARE) }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MidnightCard,
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxWidth()
            .border(1.dp, MidnightOutline, RoundedCornerShape(22.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = PriyaAmber)
                Spacer(modifier = Modifier.width(8.dp))
                Text("AI ইমেজ জেনারেটর ও স্ট্যাটাস মেকার", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            }

            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                label = { Text("কেমন ছবি বানাব? (যেমন: বৃষ্টির রাতে ঢাকার রাস্তা, সিনেম্যাটিক)") },
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PriyaTeal,
                    unfocusedBorderColor = MidnightOutline,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier.fillMaxWidth().testTag("image_gen_prompt_input")
            )

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ImageAspectOption.entries.forEach { opt ->
                    FilterChip(
                        selected = aspect == opt,
                        onClick = { aspect = opt },
                        label = { Text(opt.labelBn) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PriyaTeal,
                            selectedLabelColor = MidnightVoid,
                            labelColor = TextSecondary
                        )
                    )
                }
            }

            Button(
                onClick = { if (prompt.isNotBlank()) onGenerateAiImage(prompt, aspect) },
                enabled = imageGenState !is ImageGenUiState.Loading && prompt.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = PriyaTeal, contentColor = MidnightVoid),
                modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("generate_ai_image_button")
            ) {
                Text(if (imageGenState is ImageGenUiState.Loading) "ছবি তৈরি হচ্ছে (৩০-৬০ সে.)..." else "AI ছবি তৈরি করুন")
            }

            when (imageGenState) {
                is ImageGenUiState.Loading -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(color = PriyaAmber, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                        Text("Nano Banana 2.1 ছবি আঁকছে, একটু অপেক্ষা করুন...", color = TextSecondary)
                    }
                }
                is ImageGenUiState.Error -> {
                    Text(imageGenState.message, style = MaterialTheme.typography.bodySmall, color = PriyaRose)
                }
                is ImageGenUiState.Success -> {
                    Image(
                        bitmap = imageGenState.bitmap.asImageBitmap(),
                        contentDescription = "AI জেনারেটেড ছবি",
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .border(1.dp, MidnightOutline, RoundedCornerShape(16.dp))
                    )
                    if (imageGenState.captionBn.isNotBlank()) {
                        Text(
                            text = "স্ট্যাটাস ক্যাপশন: ${imageGenState.captionBn}",
                            style = MaterialTheme.typography.bodySmall,
                            color = PriyaAmber
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onSaveGeneratedImage(imageGenState.bitmap) },
                            modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, tint = PriyaEmerald, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("গ্যালারিতে সেভ", color = PriyaEmerald)
                        }
                        OutlinedButton(
                            onClick = { onShareGeneratedImage(imageGenState.bitmap, imageGenState.captionBn) },
                            modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, tint = PriyaSky, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("শেয়ার করুন", color = PriyaSky)
                        }
                    }
                }
                ImageGenUiState.Idle -> Unit
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LiveInterpreterCard(
    turns: List<InterpreterTurn>,
    isBusy: Boolean,
    onTranslate: (String, InterpreterLanguage, InterpreterLanguage) -> Unit,
    onClear: () -> Unit
) {
    val context = LocalContext.current
    var sourceLang by remember { mutableStateOf(InterpreterLanguage.BENGALI) }
    var targetLang by remember { mutableStateOf(InterpreterLanguage.ENGLISH) }
    var textInput by remember { mutableStateOf("") }
    var isListeningSpeech by remember { mutableStateOf(false) }

    val recognizer = remember {
        if (SpeechRecognizer.isRecognitionAvailable(context)) SpeechRecognizer.createSpeechRecognizer(context) else null
    }
    DisposableEffect(Unit) {
        onDispose { runCatching { recognizer?.destroy() } }
    }

    fun listenAndTranslate(from: InterpreterLanguage, to: InterpreterLanguage) {
        if (recognizer == null || ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        isListeningSpeech = true
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { isListeningSpeech = false }
            override fun onError(error: Int) { isListeningSpeech = false }
            override fun onResults(results: Bundle?) {
                isListeningSpeech = false
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (spoken.isNotBlank()) onTranslate(spoken, from, to)
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, from.bcp47)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        recognizer.startListening(intent)
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MidnightCard,
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxWidth()
            .border(1.dp, MidnightOutline, RoundedCornerShape(22.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Translate, contentDescription = null, tint = PriyaTeal)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("রিয়েল-টাইম লাইভ ইন্টারপ্রিটার (দোভাষী)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                if (turns.isNotEmpty()) {
                    OutlinedButton(onClick = onClear) { Text("মুছুন", color = TextSecondary) }
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                InterpreterLanguage.entries.filter { it != InterpreterLanguage.BENGALI }.forEach { lang ->
                    FilterChip(
                        selected = targetLang == lang,
                        onClick = { targetLang = lang },
                        label = { Text("বাংলা ↔ ${lang.labelBn}") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PriyaSky,
                            selectedLabelColor = MidnightVoid,
                            labelColor = TextSecondary
                        )
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { listenAndTranslate(sourceLang, targetLang) },
                    enabled = !isBusy && !isListeningSpeech,
                    colors = ButtonDefaults.buttonColors(containerColor = PriyaTeal, contentColor = MidnightVoid),
                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("interp_speak_source")
                ) {
                    Icon(Icons.Filled.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("${sourceLang.labelBn} বলুন")
                }
                Button(
                    onClick = { listenAndTranslate(targetLang, sourceLang) },
                    enabled = !isBusy && !isListeningSpeech,
                    colors = ButtonDefaults.buttonColors(containerColor = PriyaAmber, contentColor = MidnightVoid),
                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("interp_speak_target")
                ) {
                    Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("${targetLang.labelBn} বলুন")
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = textInput,
                    onValueChange = { textInput = it },
                    label = { Text("লিখে অনুবাদ + মুখে শোনান") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PriyaTeal,
                        unfocusedBorderColor = MidnightOutline,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = {
                        if (textInput.isNotBlank()) {
                            onTranslate(textInput, sourceLang, targetLang)
                            textInput = ""
                        }
                    },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("অনুবাদ", color = PriyaTeal)
                }
            }

            if (isListeningSpeech || isBusy) {
                Text(
                    if (isListeningSpeech) "কথা শুনছি..." else "অনুবাদ ও উচ্চারণ তৈরি হচ্ছে...",
                    style = MaterialTheme.typography.bodySmall,
                    color = PriyaAmber
                )
            }

            turns.take(4).forEach { turn ->
                Surface(shape = RoundedCornerShape(12.dp), color = MidnightSurfaceVariant, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("${turn.sourceLangLabel}: ${turn.originalText}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Text("${turn.targetLangLabel}: ${turn.translatedText}", style = MaterialTheme.typography.bodyMedium, color = PriyaTeal)
                    }
                }
            }
        }
    }
}

@Composable
private fun MeetingRecorderCard(
    isRecording: Boolean,
    elapsedSeconds: Int,
    isBusy: Boolean,
    summary: MeetingSummaryResult?,
    onToggleRecording: () -> Unit,
    onSaveToNotes: (MeetingSummaryResult) -> Unit,
    onClearSummary: () -> Unit
) {
    val mins = elapsedSeconds / 60
    val secs = elapsedSeconds % 60
    val timeText = String.format("%02d:%02d", mins, secs)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MidnightCard,
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxWidth()
            .border(1.dp, MidnightOutline, RoundedCornerShape(22.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = PriyaRose)
                Spacer(modifier = Modifier.width(8.dp))
                Text("AI মিটিং/লেকচার রেকর্ডার ও সামারি", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            }

            Button(
                onClick = onToggleRecording,
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isRecording) PriyaRose else PriyaSky,
                    contentColor = MidnightVoid
                ),
                modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("meeting_record_toggle")
            ) {
                Icon(if (isRecording) Icons.Filled.Stop else Icons.Filled.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isRecording) "থামান ও সামারি তৈরি করুন ($timeText)" else "মিটিং/লেকচার রেকর্ড শুরু করুন")
            }

            if (isBusy) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator(color = PriyaSky, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                    Text("প্রিয়া সম্পূর্ণ অডিও শুনে বাংলা সামারি ও করণীয় তালিকা বানাচ্ছে...", color = TextSecondary)
                }
            }

            if (summary != null) {
                Surface(shape = RoundedCornerShape(14.dp), color = MidnightSurfaceVariant, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(summary.title, style = MaterialTheme.typography.titleSmall, color = PriyaAmber)
                            IconButton(onClick = onClearSummary, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Filled.Close, contentDescription = "বন্ধ করুন", tint = TextSecondary, modifier = Modifier.size(16.dp))
                            }
                        }
                        Text(summary.summaryBn, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        if (summary.actionItems.isNotEmpty()) {
                            Text("করণীয় কাজ:", style = MaterialTheme.typography.labelLarge, color = PriyaTeal)
                            summary.actionItems.forEach { item ->
                                Text("• $item", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                            }
                        }
                        OutlinedButton(
                            onClick = { onSaveToNotes(summary) },
                            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize()
                        ) {
                            Text("ভয়েস নোটে সেভ করুন", color = PriyaEmerald)
                        }
                    }
                }
            }
        }
    }
}
