package com.example.device

import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.example.data.AutoReplyMediaItem
import com.example.data.AutoReplyMediaType
import java.io.File
import java.util.UUID

object GalleryMediaHelper {
    data class VideoInfo(val uriString: String, val title: String)

    data class ResolvedGalleryMedia(
        val uri: Uri,
        val mimeType: String,
        val title: String,
        val type: AutoReplyMediaType
    )

    private val videoCallIgnoreRegex = Regex(
        """(ভিডিও\s*কল|video\s*call|কল\s*দাও|call\s*dao|call\s*me)""",
        RegexOption.IGNORE_CASE
    )

    private val videoRequestRegex = Regex(
        """(ভিডিও\s*(দাও|দে|দেও|পাঠা|পাঠাও|পাঠিয়ে|পাঠিয়ে|দিও|দেন|দিন)|একটি\s*ভিডিও|একটা\s*ভিডিও|গ্যালারি\s*(থেকে|থেকা|থাইকা).{0,25}ভিডিও|তোমার\s*(গ্যালারি|ফোন).{0,25}ভিডিও|video\s*(dao|de|deo|patha|pathao|send|give|share|plz|please)|send\s*(me\s*)?(a\s*)?video|give\s*(me\s*)?(a\s*)?video|any\s*video)""",
        RegexOption.IGNORE_CASE
    )

    private val photoRequestRegex = Regex(
        """((ছবি|ফটো|পিক|পিকচার|ইমেজ)\s*(দাও|দে|দেও|পাঠা|পাঠাও|পাঠিয়ে|পাঠিয়ে|দিও|দেন|দিন)|একটি\s*(ছবি|ফটো|পিক)|একটা\s*(ছবি|ফটো|পিক)|গ্যালারি\s*(থেকে|থেকা|থাইকা).{0,25}(ছবি|ফটো|পিক)|তোমার\s*(ছবি|ফটো|পিক)|তোমার\s*(গ্যালারি|ফোন).{0,25}(ছবি|ফটো|পিক)|(photo|pic|picture|image|chobi|selfie)\s*(dao|de|deo|patha|pathao|send|give|share|plz|please)|send\s*(me\s*)?(a\s*)?(photo|pic|picture|image)|give\s*(me\s*)?(a\s*)?(photo|pic|picture|image))""",
        RegexOption.IGNORE_CASE
    )

    fun detectRequestedMediaType(messageText: String): AutoReplyMediaType? {
        val clean = messageText.trim()
        if (clean.isEmpty()) return null
        if (videoCallIgnoreRegex.containsMatchIn(clean) &&
            !clean.contains("পাঠা", ignoreCase = true) &&
            !clean.contains("গ্যালারি", ignoreCase = true)
        ) {
            return null
        }

        // Check video first if user explicitly asks for video
        if (videoRequestRegex.containsMatchIn(clean) ||
            (clean.contains("ভিডিও", ignoreCase = true) &&
                (clean.contains("দাও", ignoreCase = true) ||
                    clean.contains("পাঠা", ignoreCase = true) ||
                    clean.contains("একটি", ignoreCase = true) ||
                    clean.contains("একটা", ignoreCase = true) ||
                    clean.contains("গ্যালারি", ignoreCase = true)))
        ) {
            return AutoReplyMediaType.VIDEO
        }

        if (photoRequestRegex.containsMatchIn(clean) ||
            ((clean.contains("ছবি", ignoreCase = true) ||
                clean.contains("ফটো", ignoreCase = true) ||
                clean.contains("পিক", ignoreCase = true)) &&
                (clean.contains("দাও", ignoreCase = true) ||
                    clean.contains("পাঠা", ignoreCase = true) ||
                    clean.contains("একটি", ignoreCase = true) ||
                    clean.contains("একটা", ignoreCase = true) ||
                    clean.contains("গ্যালারি", ignoreCase = true)))
        ) {
            return AutoReplyMediaType.PHOTO
        }

        return null
    }

    fun importMediaFromUri(
        context: Context,
        uri: Uri,
        type: AutoReplyMediaType
    ): AutoReplyMediaItem? {
        val mediaDir = File(context.filesDir, "auto_reply_media").apply { mkdirs() }
        val displayName = resolveDisplayName(context, uri)
            ?: if (type == AutoReplyMediaType.VIDEO) "gallery_video.mp4" else "gallery_photo.jpg"
        val ext = when {
            displayName.contains('.') -> displayName.substringAfterLast('.', "").lowercase()
            type == AutoReplyMediaType.VIDEO -> "mp4"
            else -> "jpg"
        }.ifBlank { if (type == AutoReplyMediaType.VIDEO) "mp4" else "jpg" }

        val id = UUID.randomUUID().toString()
        val prefix = if (type == AutoReplyMediaType.VIDEO) "vid" else "img"
        val targetFile = File(mediaDir, "${prefix}_${System.currentTimeMillis()}_${id.take(6)}.$ext")

        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                targetFile.outputStream().use { output ->
                    input.copyTo(output, bufferSize = 32 * 1024)
                }
            } ?: return null

            if (!targetFile.exists() || targetFile.length() <= 0L) {
                targetFile.delete()
                return null
            }

            AutoReplyMediaItem(
                id = id,
                type = type,
                fileName = displayName,
                localPath = targetFile.absolutePath,
                addedAtMillis = System.currentTimeMillis()
            )
        }.getOrNull()
    }

    fun resolveRandomMediaForAutoReply(
        context: Context,
        type: AutoReplyMediaType,
        savedPool: List<AutoReplyMediaItem>
    ): ResolvedGalleryMedia? {
        // 1. Prefer permanent zero-permission vault files picked by the user via Android Photo Picker
        val validSaved = savedPool.filter {
            it.type == type && File(it.localPath).let { f -> f.exists() && f.length() > 0L }
        }
        val chosenSaved = validSaved.randomOrNull()
        if (chosenSaved != null) {
            val file = File(chosenSaved.localPath)
            val contentUri = runCatching {
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            }.getOrNull()
            if (contentUri != null) {
                val mime = context.contentResolver.getType(contentUri)
                    ?: if (type == AutoReplyMediaType.VIDEO) "video/mp4" else "image/jpeg"
                return ResolvedGalleryMedia(
                    uri = contentUri,
                    mimeType = mime,
                    title = chosenSaved.fileName,
                    type = type
                )
            }
        }

        // 2. Fallback to MediaStore (works for app-owned media or devices allowing collection access)
        val mediaStoreMatch = if (type == AutoReplyMediaType.VIDEO) {
            queryMediaStoreVideos(context).randomOrNull()
        } else {
            queryMediaStoreImages(context).randomOrNull()
        }
        if (mediaStoreMatch != null) return mediaStoreMatch

        // 3. For photos, also check Priya's locally generated image gallery
        if (type == AutoReplyMediaType.PHOTO) {
            val genDir = File(context.filesDir, "generated_images")
            val genFile = genDir.listFiles()?.filter {
                it.isFile && it.length() > 0L &&
                    (it.extension.equals("png", true) || it.extension.equals("jpg", true) || it.extension.equals("jpeg", true))
            }?.randomOrNull()
            if (genFile != null) {
                val uri = runCatching {
                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", genFile)
                }.getOrNull()
                if (uri != null) {
                    return ResolvedGalleryMedia(
                        uri = uri,
                        mimeType = if (genFile.extension.equals("png", true)) "image/png" else "image/jpeg",
                        title = genFile.name,
                        type = AutoReplyMediaType.PHOTO
                    )
                }
            }
        }

        return null
    }

    fun getRandomVideoFromGallery(context: Context): VideoInfo? {
        return queryMediaStoreVideos(context).randomOrNull()?.let {
            VideoInfo(uriString = it.uri.toString(), title = it.title)
        }
    }

    private fun queryMediaStoreVideos(context: Context): List<ResolvedGalleryMedia> {
        val list = mutableListOf<ResolvedGalleryMedia>()
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.MIME_TYPE
        )
        runCatching {
            context.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                "${MediaStore.Video.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndex(MediaStore.Video.Media.MIME_TYPE)
                while (cursor.moveToNext() && list.size < 30) {
                    val id = cursor.getLong(idCol)
                    val name = cursor.getString(nameCol) ?: "video.mp4"
                    val mime = (if (mimeCol >= 0) cursor.getString(mimeCol) else null) ?: "video/mp4"
                    val uri = Uri.withAppendedPath(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id.toString())
                    list.add(ResolvedGalleryMedia(uri = uri, mimeType = mime, title = name, type = AutoReplyMediaType.VIDEO))
                }
            }
        }
        return list
    }

    private fun queryMediaStoreImages(context: Context): List<ResolvedGalleryMedia> {
        val list = mutableListOf<ResolvedGalleryMedia>()
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.MIME_TYPE
        )
        runCatching {
            context.contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                "${MediaStore.Images.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndex(MediaStore.Images.Media.MIME_TYPE)
                while (cursor.moveToNext() && list.size < 30) {
                    val id = cursor.getLong(idCol)
                    val name = cursor.getString(nameCol) ?: "photo.jpg"
                    val mime = (if (mimeCol >= 0) cursor.getString(mimeCol) else null) ?: "image/jpeg"
                    val uri = Uri.withAppendedPath(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id.toString())
                    list.add(ResolvedGalleryMedia(uri = uri, mimeType = mime, title = name, type = AutoReplyMediaType.PHOTO))
                }
            }
        }
        return list
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        }.getOrNull()
    }
}

