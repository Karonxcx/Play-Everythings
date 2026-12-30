package com.playeverythings.app.data

import android.content.pm.ActivityInfo
import android.net.Uri
import com.playeverythings.app.ui.theme.AccentPalette

enum class MediaType {
    VIDEO,
    AUDIO,
    STREAM
}

enum class PictureMode(val label: String) {
    FIT("Ajuster"),
    FILL("Remplir"),
    RATIO_16_9("16:9"),
    RATIO_4_3("4:3"),
    CROP("Zoom")
}

enum class OrientationMode(
    val label: String,
    val requestedOrientation: Int
) {
    AUTO("Selon la vidéo", ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED),
    LANDSCAPE("Paysage", ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE),
    PORTRAIT("Portrait", ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT),
    DEVICE("Selon le téléphone", ActivityInfo.SCREEN_ORIENTATION_SENSOR)
}

data class AppSettings(
    val palette: AccentPalette = AccentPalette.CYAN,
    val defaultHardwareDecoder: Boolean = true,
    val defaultOrientation: OrientationMode = OrientationMode.AUTO,
    val showFoldersFirst: Boolean = true,
    val resumePlayback: Boolean = true,
    val autoPlayNext: Boolean = true,
    val gesturesEnabled: Boolean = true,
    val doubleTapSeekEnabled: Boolean = true,
    val seekStepSeconds: Int = 10,
    val networkCachingMs: Int = 1500,
    val defaultPictureMode: PictureMode = PictureMode.FIT,
    val defaultPlaybackSpeed: Float = 1.0f
)

data class MediaItem(
    val id: Long,
    val title: String,
    val subtitle: String,
    val folderName: String,
    val uri: Uri,
    val durationMs: Long,
    val sizeBytes: Long,
    val type: MediaType,
    val folderKey: String
)

data class MediaFolder(
    val name: String,
    val items: List<MediaItem>,
    val key: String
)

data class SubtitleResult(
    val fileId: Long,
    val release: String,
    val language: String,
    val downloads: Int,
    val exactMatch: Boolean
)
