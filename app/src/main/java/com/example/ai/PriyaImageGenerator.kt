package com.example.ai

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.FileProvider
import com.example.data.ImageGenUiState
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withTimeout
import java.io.File
import java.io.FileOutputStream

private const val TAG = "PriyaImageGen"

enum class ImageAspectOption(
    val labelBn: String,
    val aspectRatio: AspectRatio
) {
    SQUARE("১:১ স্কয়ার", AspectRatio.SQUARE_1x1),
    PORTRAIT("৯:১৬ স্ট্যাটাস", AspectRatio.PORTRAIT_9x16),
    LANDSCAPE("১৬:৯ ওয়ালপেপার", AspectRatio.LANDSCAPE_16x9)
}

class PriyaImageGenerator(private val context: Context) {

    private val _uiState = MutableStateFlow<ImageGenUiState>(ImageGenUiState.Idle)
    val uiState: StateFlow<ImageGenUiState> = _uiState.asStateFlow()

    private val captionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
                maxOutputTokens = 200
            }
        )
    }

    private fun createImageModel(aspectOption: ImageAspectOption) =
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(aspectOption.aspectRatio)
                    .setImageSize(ImageSize.SIZE_1K)
                    .build()
            }
        )

    suspend fun generateImage(prompt: String, aspectOption: ImageAspectOption = ImageAspectOption.SQUARE): ImageGenUiState {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty()) {
            val err = ImageGenUiState.Error("ছবি তৈরি করার জন্য একটি বর্ণনা লিখুন বা বলুন।")
            _uiState.value = err
            return err
        }

        _uiState.value = ImageGenUiState.Loading
        return try {
            val model = createImageModel(aspectOption)
            val bitmap = withTimeout(60_000L) {
                val response = model.generateContent(cleanPrompt)
                val imagePart = response.candidates.firstOrNull()
                    ?.content?.parts?.filterIsInstance<ImagePart>()
                    ?.firstOrNull()
                imagePart?.image
            }

            if (bitmap == null) {
                val err = ImageGenUiState.Error("মডেল থেকে কোনো ছবি পাওয়া যায়নি।")
                _uiState.value = err
                err
            } else {
                val caption = runCatching {
                    withTimeout(10_000L) {
                        captionModel.generateContent(
                            "নিচের ছবির প্রম্পটের জন্য ১ লাইনে সুন্দর একটি বাংলা ফেসবুক/হোয়াটসঅ্যাপ স্ট্যাটাস ক্যাপশন লিখে দাও:\n\"$cleanPrompt\""
                        ).text?.trim().orEmpty()
                    }
                }.getOrDefault("")

                val success = ImageGenUiState.Success(
                    bitmap = bitmap,
                    prompt = cleanPrompt,
                    captionBn = caption
                )
                _uiState.value = success
                success
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Image generation timed out", e)
            val err = ImageGenUiState.Error("ছবি তৈরি হতে ৬০ সেকেন্ডের বেশি সময় লেগেছে। আবার চেষ্টা করুন।")
            _uiState.value = err
            err
        } catch (e: QuotaExceededException) {
            Log.e(TAG, "Quota exceeded for image generation", e)
            val err = ImageGenUiState.Error("ছবি তৈরির কোটা বা লিমিট অতিক্রম করেছে। Firebase Blaze প্ল্যান ও কোটা চেক করুন।")
            _uiState.value = err
            err
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Image generation failed", e)
            val err = ImageGenUiState.Error(e.localizedMessage ?: "ছবি তৈরি ব্যর্থ হয়েছে।")
            _uiState.value = err
            err
        }
    }

    fun reset() {
        _uiState.value = ImageGenUiState.Idle
    }

    fun saveBitmapToGallery(bitmap: Bitmap): Result<String> {
        return try {
            val filename = "PriyaAI_${System.currentTimeMillis()}.png"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/PriyaAI")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return Result.failure(IllegalStateException("গ্যালারিতে ফাইল তৈরি করা যায়নি।"))

            context.contentResolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                context.contentResolver.update(uri, values, null, null)
            }
            Result.success("ছবি গ্যালারিতে (Pictures/PriyaAI) সেভ হয়েছে।")
        } catch (e: Exception) {
            Log.e(TAG, "Failed saving image to MediaStore", e)
            Result.failure(e)
        }
    }

    fun shareBitmap(bitmap: Bitmap, caption: String) {
        try {
            val dir = File(context.filesDir, "generated_images").apply { mkdirs() }
            val file = File(dir, "share_${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                if (caption.isNotBlank()) putExtra(Intent.EXTRA_TEXT, caption)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(shareIntent, "ছবি শেয়ার করুন").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        } catch (e: Exception) {
            Log.e(TAG, "Failed sharing generated image", e)
        }
    }
}
