package com.playeverythings.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.playeverythings.app.data.MediaItem
import com.playeverythings.app.data.MediaRepository
import com.playeverythings.app.data.MediaType
import com.playeverythings.app.data.SettingsRepository
import com.playeverythings.app.player.VideoPlayerScreen
import com.playeverythings.app.ui.HomeScreen
import com.playeverythings.app.ui.theme.PlayEverythingsTheme

data class LibraryAccess(
    val video: Boolean,
    val limited: Boolean
)

class MainActivity : ComponentActivity() {

    private val pendingExternalMedia = mutableStateOf<MediaItem?>(null)
    private val resumeTick = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIntent(intent)

        setContent {
            val settingsRepository = remember { SettingsRepository(this) }
            var settings by remember { mutableStateOf(settingsRepository.load()) }
            var activePlaylist by remember {
                mutableStateOf(pendingExternalMedia.value?.let { listOf(it) })
            }
            var activeStartIndex by remember { mutableIntStateOf(0) }
            var libraryAccess by remember { mutableStateOf(checkLibraryAccess()) }
            var refreshTick by remember { mutableIntStateOf(0) }
            var videos by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
            val favoritesPrefs = remember {
                getSharedPreferences("video_favorites", Context.MODE_PRIVATE)
            }
            var favoriteUris by remember {
                mutableStateOf(
                    favoritesPrefs.getStringSet("uris", emptySet())?.toSet() ?: emptySet()
                )
            }
            var hasRequestedPermissions by remember { mutableStateOf(false) }
            val saveableStateHolder = rememberSaveableStateHolder()

            val permissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestMultiplePermissions()
            ) {
                libraryAccess = checkLibraryAccess()
                refreshTick++
            }

            fun requestVideoAccess(userInitiated: Boolean) {
                val permissions = when {
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> arrayOf(
                        Manifest.permission.READ_MEDIA_VIDEO,
                        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
                    )
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
                        Manifest.permission.READ_MEDIA_VIDEO
                    )
                    else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
                }

                val missingPrimary = permissions.filter { perm ->
                    perm != Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED &&
                        ContextCompat.checkSelfPermission(this, perm) != PackageManager.PERMISSION_GRANTED
                }

                if (
                    userInitiated &&
                    hasRequestedPermissions &&
                    !libraryAccess.limited &&
                    missingPrimary.isNotEmpty() &&
                    missingPrimary.none { shouldShowRequestPermissionRationale(it) }
                ) {
                    startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:$packageName")
                        )
                    )
                    return
                }

                hasRequestedPermissions = true
                permissionLauncher.launch(permissions)
            }

            LaunchedEffect(pendingExternalMedia.value) {
                val media = pendingExternalMedia.value
                if (media != null) {
                    activePlaylist = listOf(media)
                    activeStartIndex = 0
                    pendingExternalMedia.value = null
                }
            }

            LaunchedEffect(Unit) {
                if (!libraryAccess.video && activePlaylist == null) {
                    requestVideoAccess(userInitiated = false)
                }
            }

            LaunchedEffect(resumeTick.intValue, refreshTick) {
                libraryAccess = checkLibraryAccess()
            }

            LaunchedEffect(libraryAccess, refreshTick, resumeTick.intValue) {
                videos = if (libraryAccess.video) {
                    MediaRepository.loadVideos(this@MainActivity)
                } else {
                    emptyList()
                }
            }

            PlayEverythingsTheme(palette = settings.palette) {
                val playlist = activePlaylist
                if (playlist.isNullOrEmpty()) {
                    saveableStateHolder.SaveableStateProvider("home") {
                        HomeScreen(
                            videos = videos,
                            settings = settings,
                            favorites = favoriteUris,
                            onToggleFavorite = { uriString ->
                                favoriteUris = if (uriString in favoriteUris) {
                                    favoriteUris - uriString
                                } else {
                                    favoriteUris + uriString
                                }
                                favoritesPrefs.edit().putStringSet("uris", favoriteUris).apply()
                            },
                            onUpdateSettings = { updated ->
                                settings = updated
                                settingsRepository.save(updated)
                            },
                            onClearResumeHistory = {
                                settingsRepository.clearResumeHistory()
                            },
                            onRefresh = {
                                refreshTick++
                            },
                            onPlayMedia = { list, index ->
                                if (list.isNotEmpty()) {
                                    activeStartIndex = index.coerceIn(0, list.lastIndex)
                                    activePlaylist = list
                                }
                            },
                            libraryAccess = libraryAccess,
                            onRequestAccess = {
                                requestVideoAccess(userInitiated = true)
                            }
                        )
                    }
                } else {
                    key(playlist) {
                        VideoPlayerScreen(
                            playlist = playlist,
                            startIndex = activeStartIndex,
                            settings = settings,
                            settingsRepository = settingsRepository,
                            onClose = { activePlaylist = null }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        resumeTick.intValue++
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        val data = intent.data ?: return
        val resolved = MediaRepository.resolveExternalMedia(this, data, intent.type)
        if (resolved.type != MediaType.AUDIO && intent.type?.startsWith("audio/") != true) {
            pendingExternalMedia.value = resolved
        }
    }

    private fun checkLibraryAccess(): LibraryAccess {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
            return LibraryAccess(video = granted, limited = false)
        }
        val userSelected = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
            ) == PackageManager.PERMISSION_GRANTED
        val fullVideo = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.READ_MEDIA_VIDEO
        ) == PackageManager.PERMISSION_GRANTED
        return LibraryAccess(
            video = fullVideo || userSelected,
            limited = userSelected && !fullVideo
        )
    }
}
