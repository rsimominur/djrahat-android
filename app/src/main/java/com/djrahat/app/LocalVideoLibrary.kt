package com.djrahat.app

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore

data class LocalVideo(
    val uri: Uri,
    val title: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateAdded: Long
)

fun loadDeviceVideos(context: Context): List<LocalVideo> {
    val resolver = context.contentResolver
    val collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    val projection = arrayOf(
        MediaStore.Video.Media._ID,
        MediaStore.Video.Media.DISPLAY_NAME,
        MediaStore.Video.Media.DURATION,
        MediaStore.Video.Media.SIZE,
        MediaStore.Video.Media.DATE_ADDED
    )
    val videos = mutableListOf<LocalVideo>()
    resolver.query(
        collection,
        projection,
        null,
        null,
        "\${MediaStore.Video.Media.DATE_ADDED} DESC"
    )?.use { cursor ->
        val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
        val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
        val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
        val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
        val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)

        while (cursor.moveToNext()) {
            val id = cursor.getLong(idColumn)
            val uri = Uri.withAppendedPath(collection, id.toString())
            videos += LocalVideo(
                uri = uri,
                title = cursor.getString(nameColumn) ?: "Video $id",
                durationMs = cursor.getLong(durationColumn),
                sizeBytes = cursor.getLong(sizeColumn),
                dateAdded = cursor.getLong(dateColumn)
            )
        }
    }
    return videos
}

fun loadVideoInfo(context: Context, uri: Uri): LocalVideo {
    var title = uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { "Selected video" } ?: "Selected video"
    var duration = 0L
    var size = 0L
    context.contentResolver.query(uri, arrayOf(
        MediaStore.Video.Media.DISPLAY_NAME,
        MediaStore.Video.Media.DURATION,
        MediaStore.Video.Media.SIZE
    ), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val nameIndex = cursor.getColumnIndex(MediaStore.Video.Media.DISPLAY_NAME)
            val durationIndex = cursor.getColumnIndex(MediaStore.Video.Media.DURATION)
            val sizeIndex = cursor.getColumnIndex(MediaStore.Video.Media.SIZE)
            if (nameIndex >= 0) title = cursor.getString(nameIndex) ?: title
            if (durationIndex >= 0) duration = cursor.getLong(durationIndex)
            if (sizeIndex >= 0) size = cursor.getLong(sizeIndex)
        }
    }
    return LocalVideo(uri, title, duration, size, 0L)
}

fun loadVideoFrame(context: Context, uri: Uri): android.graphics.Bitmap? {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
    } catch (_: Exception) {
        null
    } finally {
        runCatching { retriever.release() }
    }
}
