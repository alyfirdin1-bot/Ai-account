package com.example.device

import android.content.Context
import android.net.Uri
import android.provider.MediaStore

object GalleryMediaHelper {
    data class VideoInfo(val uriString: String, val title: String)

    fun getRandomVideoFromGallery(context: Context): VideoInfo? {
        val videos = mutableListOf<VideoInfo>()
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME
        )
        try {
            val cursor = context.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                "${MediaStore.Video.Media.DATE_ADDED} DESC"
            )
            cursor?.use {
                val idCol = it.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = it.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                while (it.moveToNext()) {
                    val id = it.getLong(idCol)
                    val name = it.getString(nameCol) ?: "video.mp4"
                    val uri = Uri.withAppendedPath(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id.toString())
                    videos.add(VideoInfo(uri.toString(), name))
                }
            }
        } catch (_: Exception) {
        }
        return videos.randomOrNull()
    }
}
