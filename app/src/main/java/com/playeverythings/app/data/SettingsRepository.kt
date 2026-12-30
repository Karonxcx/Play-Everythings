package com.playeverythings.app.data

import android.content.Context
import com.playeverythings.app.ui.theme.AccentPalette

class SettingsRepository(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): AppSettings {
        val paletteName = prefs.getString(KEY_PALETTE, AccentPalette.CYAN.name)
        val palette = AccentPalette.entries.firstOrNull { it.name == paletteName }
            ?: AccentPalette.CYAN

        val orientationName = prefs.getString(KEY_DEFAULT_ORIENTATION, OrientationMode.AUTO.name)
        val orientation = OrientationMode.entries.firstOrNull { it.name == orientationName }
            ?: OrientationMode.AUTO

        val pictureName = prefs.getString(KEY_PICTURE_MODE, null)
        val pictureMode = PictureMode.entries.firstOrNull { it.name == pictureName }
            ?: PictureMode.FIT

        val rawSpeed = prefs.getFloat(KEY_PLAYBACK_SPEED, 1.0f)
        val speed = rawSpeed.takeIf { it in 0.5f..3.0f } ?: 1.0f

        return AppSettings(
            palette = palette,
            defaultHardwareDecoder = prefs.getBoolean(KEY_DEFAULT_HW, true),
            defaultOrientation = orientation,
            showFoldersFirst = prefs.getBoolean(KEY_SHOW_FOLDERS_FIRST, true),
            resumePlayback = prefs.getBoolean(KEY_RESUME_PLAYBACK, true),
            autoPlayNext = prefs.getBoolean(KEY_AUTO_PLAY_NEXT, true),
            gesturesEnabled = prefs.getBoolean(KEY_GESTURES_ENABLED, true),
            doubleTapSeekEnabled = prefs.getBoolean(KEY_DOUBLE_TAP_SEEK, true),
            seekStepSeconds = prefs.getInt(KEY_SEEK_STEP_SECONDS, 10),
            networkCachingMs = prefs.getInt(KEY_NETWORK_CACHING_MS, 1500),
            defaultPictureMode = pictureMode,
            defaultPlaybackSpeed = speed
        )
    }

    fun save(settings: AppSettings) {
        prefs.edit()
            .putString(KEY_PALETTE, settings.palette.name)
            .putBoolean(KEY_DEFAULT_HW, settings.defaultHardwareDecoder)
            .putString(KEY_DEFAULT_ORIENTATION, settings.defaultOrientation.name)
            .putBoolean(KEY_SHOW_FOLDERS_FIRST, settings.showFoldersFirst)
            .putBoolean(KEY_RESUME_PLAYBACK, settings.resumePlayback)
            .putBoolean(KEY_AUTO_PLAY_NEXT, settings.autoPlayNext)
            .putBoolean(KEY_GESTURES_ENABLED, settings.gesturesEnabled)
            .putBoolean(KEY_DOUBLE_TAP_SEEK, settings.doubleTapSeekEnabled)
            .putInt(KEY_SEEK_STEP_SECONDS, settings.seekStepSeconds)
            .putInt(KEY_NETWORK_CACHING_MS, settings.networkCachingMs)
            .putString(KEY_PICTURE_MODE, settings.defaultPictureMode.name)
            .putFloat(KEY_PLAYBACK_SPEED, settings.defaultPlaybackSpeed)
            .apply()
    }

    fun getPlaybackPosition(uriString: String): Long {
        return prefs.getLong(PREFIX_POS + uriString, 0L)
    }

    fun savePlaybackPosition(uriString: String, positionMs: Long) {
        prefs.edit().putLong(PREFIX_POS + uriString, positionMs).apply()
    }

    fun clearResumeHistory() {
        val editor = prefs.edit()
        for (key in prefs.all.keys) {
            if (key.startsWith(PREFIX_POS)) {
                editor.remove(key)
            }
        }
        editor.apply()
    }

    companion object {
        private const val PREFS_NAME = "play_everythings_v2_prefs"
        private const val PREFIX_POS = "pos_"
        private const val KEY_PALETTE = "palette"
        private const val KEY_DEFAULT_HW = "default_hw"
        private const val KEY_DEFAULT_ORIENTATION = "default_orientation"
        private const val KEY_SHOW_FOLDERS_FIRST = "show_folders_first"
        private const val KEY_RESUME_PLAYBACK = "resume_playback"
        private const val KEY_AUTO_PLAY_NEXT = "auto_play_next"
        private const val KEY_GESTURES_ENABLED = "gestures_enabled"
        private const val KEY_DOUBLE_TAP_SEEK = "double_tap_seek"
        private const val KEY_SEEK_STEP_SECONDS = "seek_step_seconds"
        private const val KEY_NETWORK_CACHING_MS = "network_caching_ms"
        private const val KEY_PICTURE_MODE = "picture_mode"
        private const val KEY_PLAYBACK_SPEED = "playback_speed"
    }
}
