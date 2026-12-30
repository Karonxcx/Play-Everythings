package com.playeverythings.app.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

object MediaRepository {

    private val AUDIO_EXTENSIONS = setOf(
        "mp3", "flac", "wav", "ogg", "m4a", "aac", "opus", "wma", "aiff"
    )

    private val STREAM_SCHEMES = setOf("http", "https", "rtsp", "rtmp")

    suspend fun loadVideos(context: Context): List<MediaItem> = withContext(Dispatchers.IO) {
        val collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        val pathColumn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.RELATIVE_PATH
        } else {
            @Suppress("DEPRECATION")
            MediaStore.Video.Media.DATA
        }
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            pathColumn
        )
        val result = mutableListOf<MediaItem>()
        try {
            context.contentResolver.query(
                collection,
                projection,
                null,
                null,
                "${MediaStore.Video.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val pathCol = cursor.getColumnIndex(pathColumn)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val sizeBytes = cursor.getLong(sizeCol).coerceAtLeast(0L)
                    val rawPath = if (pathCol >= 0) cursor.getString(pathCol) else null

                    val folderName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        rawPath?.trimEnd('/')?.substringAfterLast('/')
                    } else {
                        rawPath?.let { File(it).parentFile?.name }
                    }?.takeIf { it.isNotBlank() } ?: "Mémoire interne"

                    val title = cursor.getString(nameCol)?.takeIf { it.isNotBlank() } ?: "Vidéo"
                    val subtitle = "$folderName • ${formatFileSize(sizeBytes)}"
                    val uri = ContentUris.withAppendedId(collection, id)
                    val durationMs = cursor.getLong(durationCol).coerceAtLeast(0L)
                    val folderKey = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        rawPath?.takeIf { it.isNotBlank() } ?: folderName
                    } else {
                        rawPath?.let { File(it).parent } ?: folderName
                    }

                    result.add(
                        MediaItem(
                            id = id,
                            title = title,
                            subtitle = subtitle,
                            folderName = folderName,
                            uri = uri,
                            durationMs = durationMs,
                            sizeBytes = sizeBytes,
                            type = MediaType.VIDEO,
                            folderKey = folderKey
                        )
                    )
                }
            }
        } catch (_: SecurityException) {
        } catch (_: IllegalArgumentException) {
        }
        result
    }

    fun resolveExternalMedia(
        context: Context,
        uri: Uri,
        mimeType: String? = null
    ): MediaItem {
        val resolver = context.contentResolver
        val resolvedMime = mimeType ?: runCatching { resolver.getType(uri) }.getOrNull()

        val displayName = if (uri.scheme == "content") {
            runCatching {
                resolver.query(uri, arrayOf("_display_name"), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
            }.getOrNull()
        } else {
            null
        }

        val title = displayName?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?: "Média externe"

        val scheme = uri.scheme?.lowercase(Locale.ROOT)
        val isStream = scheme != null && scheme in STREAM_SCHEMES

        val isAudio = when {
            resolvedMime != null && resolvedMime.startsWith("audio/") -> true
            resolvedMime != null && resolvedMime.startsWith("video/") -> false
            else -> title.substringAfterLast('.', "").lowercase(Locale.ROOT) in AUDIO_EXTENSIONS
        }

        val type = when {
            isAudio -> MediaType.AUDIO
            isStream -> MediaType.STREAM
            else -> MediaType.VIDEO
        }

        return MediaItem(
            id = uri.toString().hashCode().toLong(),
            title = title,
            subtitle = if (isStream) "Flux réseau" else "Fichier externe",
            folderName = "Externe",
            uri = uri,
            durationMs = 0L,
            sizeBytes = 0L,
            type = type,
            folderKey = "Externe"
        )
    }

    fun groupByFolder(items: List<MediaItem>): List<MediaFolder> {
        return items
            .groupBy { it.folderKey }
            .map { (key, folderItems) ->
                MediaFolder(
                    name = folderItems.first().folderName,
                    items = folderItems,
                    key = key
                )
            }
            .sortedBy { it.name.lowercase(Locale.ROOT) }
    }

    fun formatFileSize(sizeBytes: Long): String {
        val safeBytes = sizeBytes.coerceAtLeast(0L)
        val mb = safeBytes / 1_048_576.0
        return when {
            mb >= 1024.0 -> String.format(Locale.getDefault(), "%.1f Go", mb / 1024.0)
            mb >= 1.0 -> String.format(Locale.getDefault(), "%.1f Mo", mb)
            else -> String.format(Locale.getDefault(), "%.0f Ko", safeBytes / 1024.0)
        }
    }

    fun formatTime(ms: Long): String {
        val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.getDefault(), "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
        }
    }
}
