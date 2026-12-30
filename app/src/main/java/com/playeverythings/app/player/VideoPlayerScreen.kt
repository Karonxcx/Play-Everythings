package com.playeverythings.app.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.res.AssetFileDescriptor
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.playeverythings.app.data.AppSettings
import com.playeverythings.app.data.MediaItem
import com.playeverythings.app.data.MediaRepository
import com.playeverythings.app.data.MediaType
import com.playeverythings.app.data.OrientationMode
import com.playeverythings.app.data.PictureMode
import com.playeverythings.app.data.SettingsRepository
import com.playeverythings.app.data.SubtitleRepository
import com.playeverythings.app.ui.OnlineSubtitleDialog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.interfaces.IMedia
import org.videolan.libvlc.util.VLCVideoLayout
import java.util.Locale

private enum class PlayerDialog {
    ORIENTATION,
    PICTURE,
    SPEED,
    SUBTITLE_SYNC,
    AUDIO_SYNC,
    SLEEP,
    INFO,
    ZOOM,
    JUMP
}

private enum class VideoShape {
    LANDSCAPE,
    PORTRAIT,
    SQUARE
}

private data class VideoZoom(
    val scale: Float = 1.0f,
    val offset: Offset = Offset.Zero
)

private class AssetDescriptorHolder {
    var descriptor: AssetFileDescriptor? = null

    fun close() {
        runCatching { descriptor?.close() }
        descriptor = null
    }
}

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

private fun detectShape(width: Double, height: Double, rotated: Boolean): VideoShape? {
    if (width <= 0.0 || height <= 0.0) return null
    val effectiveWidth = if (rotated) height else width
    val effectiveHeight = if (rotated) width else height
    return when {
        effectiveWidth > effectiveHeight -> VideoShape.LANDSCAPE
        effectiveWidth < effectiveHeight -> VideoShape.PORTRAIT
        else -> VideoShape.SQUARE
    }
}

private suspend fun probeVideoShape(context: Context, uri: Uri): VideoShape? =
    withContext(Dispatchers.IO) {
        if (uri.scheme != "content" && uri.scheme != "file") return@withContext null
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toDoubleOrNull()
            val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toDoubleOrNull()
            val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (w != null && h != null) {
                detectShape(w, h, rot % 180 != 0)
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

private fun updateVideoZoom(
    current: VideoZoom,
    zoomChange: Float,
    panChange: Offset,
    centroid: Offset,
    viewport: IntSize,
    videoAspect: Float?,
    pictureMode: PictureMode
): VideoZoom {
    if (viewport.width <= 0 || viewport.height <= 0) return current
    val newScale = (current.scale * zoomChange).coerceIn(1.0f, 4.0f)
    if (newScale <= 1.001f) return VideoZoom()

    val vw = viewport.width.toFloat()
    val vh = viewport.height.toFloat()
    val aspect = when (pictureMode) {
        PictureMode.RATIO_16_9 -> 16f / 9f
        PictureMode.RATIO_4_3 -> 4f / 3f
        else -> videoAspect ?: (vw / vh)
    }
    val fitted = pictureMode == PictureMode.FIT ||
        pictureMode == PictureMode.RATIO_16_9 ||
        pictureMode == PictureMode.RATIO_4_3
    val contentWidth = if (fitted) minOf(vw, vh * aspect) else vw
    val contentHeight = if (fitted) minOf(vh, vw / aspect) else vh

    val center = Offset(vw / 2f, vh / 2f)
    val scaleRatio = newScale / current.scale
    val rawOffset = (centroid - center) - ((centroid - center) - current.offset) * scaleRatio + panChange

    val maxX = ((contentWidth * newScale) - vw).coerceAtLeast(0f) / 2f
    val maxY = ((contentHeight * newScale) - vh).coerceAtLeast(0f) / 2f

    return VideoZoom(
        scale = newScale,
        offset = Offset(
            x = rawOffset.x.coerceIn(-maxX, maxX),
            y = rawOffset.y.coerceIn(-maxY, maxY)
        )
    )
}

private fun parseJumpTimestampMs(text: String): Long? {
    val parts = text.trim().split(':')
    if (parts.size !in 2..3) return null
    if (parts.any { it.isEmpty() || it.length > 3 || it.any { ch -> !ch.isDigit() } }) return null
    val numbers = parts.map { it.toIntOrNull() ?: return null }
    val seconds = numbers.last()
    if (seconds !in 0..59) return null
    if (numbers.size == 3 && numbers[1] !in 0..59) return null
    val totalSeconds = if (numbers.size == 3) {
        numbers[0].toLong() * 3600L + numbers[1].toLong() * 60L + numbers[2].toLong()
    } else {
        numbers[0].toLong() * 60L + numbers[1].toLong()
    }
    return totalSeconds * 1000L
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoPlayerScreen(
    playlist: List<MediaItem>,
    startIndex: Int,
    settings: AppSettings,
    settingsRepository: SettingsRepository,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val subtitleRepository = remember(context) {
        SubtitleRepository(context.applicationContext)
    }
    val scope = rememberCoroutineScope()
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    val scaleMapping = remember {
        listOf(
            MediaPlayer.ScaleType.SURFACE_BEST_FIT to PictureMode.FIT.label,
            MediaPlayer.ScaleType.SURFACE_FILL to PictureMode.FILL.label,
            MediaPlayer.ScaleType.SURFACE_16_9 to PictureMode.RATIO_16_9.label,
            MediaPlayer.ScaleType.SURFACE_4_3 to PictureMode.RATIO_4_3.label,
            MediaPlayer.ScaleType.SURFACE_FIT_SCREEN to PictureMode.CROP.label
        )
    }

    var currentIndex by remember { mutableIntStateOf(startIndex.coerceIn(0, playlist.lastIndex)) }
    val currentItem = playlist[currentIndex]

    var isPlaying by remember { mutableStateOf(false) }
    var showControls by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var activeDialog by remember { mutableStateOf<PlayerDialog?>(null) }
    var showTracksSheet by remember { mutableStateOf(false) }
    var showOnlineSubtitleDialog by remember { mutableStateOf(false) }

    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(currentItem.durationMs) }
    var pendingResumeMs by remember { mutableLongStateOf(0L) }
    var playbackEnded by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var hudMessage by remember { mutableStateOf<String?>(null) }

    var orientationMode by remember { mutableStateOf(settings.defaultOrientation) }
    var videoShape by remember(currentItem.uri) { mutableStateOf<VideoShape?>(null) }
    var videoAspect by remember(currentItem.uri) { mutableStateOf<Float?>(null) }
    var pictureMode by remember { mutableStateOf(settings.defaultPictureMode) }
    var hardwareDecoder by remember { mutableStateOf(settings.defaultHardwareDecoder) }
    var playbackSpeed by remember { mutableFloatStateOf(settings.defaultPlaybackSpeed) }
    var spuDelayMs by remember { mutableLongStateOf(0L) }
    var audioDelayMs by remember { mutableLongStateOf(0L) }
    var loopStartMs by remember(currentIndex) { mutableLongStateOf(-1L) }
    var loopEndMs by remember(currentIndex) { mutableLongStateOf(-1L) }
    var sleepTimerMinutes by remember { mutableIntStateOf(0) }
    var zoom by remember { mutableStateOf(VideoZoom()) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

    val afdHolder = remember { AssetDescriptorHolder() }

    val libVLC = remember(settings.networkCachingMs) {
        LibVLC(
            context.applicationContext,
            arrayListOf(
                "--network-caching=${settings.networkCachingMs}",
                "--file-caching=600",
                "--avcodec-fast",
                "--drop-late-frames",
                "--skip-frames"
            )
        )
    }
    val mediaPlayer = remember(libVLC) { MediaPlayer(libVLC) }

    fun savePosition(item: MediaItem = currentItem) {
        if (!settings.resumePlayback || item.type == MediaType.STREAM) return
        val currentPos = mediaPlayer.time
        if (currentPos > 0L) {
            val length = mediaPlayer.length
            val toStore = if (length <= 0L || currentPos < length - 3000L) currentPos else 0L
            settingsRepository.savePlaybackPosition(item.uri.toString(), toStore)
        }
    }

    fun openMedia(item: MediaItem, useHw: Boolean, resumeMs: Long) {
        mediaPlayer.stop()
        afdHolder.close()
        errorMessage = null
        playbackEnded = false
        pendingResumeMs = resumeMs.coerceAtLeast(0L)

        val uri = item.uri
        val scheme = uri.scheme?.lowercase(Locale.ROOT)
        try {
            val media = if (item.type == MediaType.STREAM || scheme in setOf("http", "https", "rtsp", "rtmp")) {
                Media(libVLC, Uri.parse(uri.toString()))
            } else {
                val afd = if (scheme == "content") {
                    runCatching { context.contentResolver.openAssetFileDescriptor(uri, "r") }.getOrNull()
                } else {
                    null
                }
                afdHolder.descriptor = afd
                if (afd != null) Media(libVLC, afd) else Media(libVLC, uri)
            }
            media.setHWDecoderEnabled(useHw, false)
            subtitleRepository.getSavedSubtitle(uri)?.let { subFile ->
                media.addSlave(
                    IMedia.Slave(
                        IMedia.Slave.Type.Subtitle,
                        4,
                        Uri.fromFile(subFile).toString()
                    )
                )
            }
            media.addOption(":network-caching=${settings.networkCachingMs}")
            mediaPlayer.media = media
            media.release()
            mediaPlayer.play()
            mediaPlayer.rate = playbackSpeed
        } catch (_: Exception) {
            afdHolder.close()
            errorMessage = "Impossible d’ouvrir ce média."
            isPlaying = false
            showControls = true
        }
    }

    fun seekBy(deltaMs: Long) {
        if (durationMs <= 0L || !mediaPlayer.isSeekable) return
        val target = (mediaPlayer.time + deltaMs).coerceIn(0L, durationMs)
        mediaPlayer.time = target
        positionMs = target
    }

    fun applySyncDelay(newDelayMs: Long, isAudio: Boolean) {
        val clamped = newDelayMs.coerceIn(-10_000L, 10_000L)
        if (isAudio) {
            audioDelayMs = clamped
            mediaPlayer.audioDelay = clamped * 1000L
        } else {
            spuDelayMs = clamped
            mediaPlayer.spuDelay = clamped * 1000L
        }
    }

    val localSubtitleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val file = subtitleRepository.importLocalSubtitle(uri)
                    if (mediaPlayer.addSlave(IMedia.Slave.Type.Subtitle, Uri.fromFile(file), true)) {
                        subtitleRepository.saveSubtitleForMedia(currentItem.uri, file)
                        hudMessage = "Sous-titres chargés"
                    } else {
                        hudMessage = "Impossible de charger les sous-titres"
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    hudMessage = "Fichier de sous-titres inaccessible"
                }
            }
        }
    }

    // Immersive fullscreen & brightness/orientation cleanup
    DisposableEffect(activity) {
        val window = activity?.window
        val originalBrightness = window?.attributes?.screenBrightness
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        controller?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())

        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
            if (window != null && originalBrightness != null) {
                val attrs = window.attributes
                attrs.screenBrightness = originalBrightness
                window.attributes = attrs
            }
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // Keep screen on while playing
    DisposableEffect(isPlaying, activity) {
        if (isPlaying) {
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Release LibVLC and MediaPlayer on exit
    DisposableEffect(mediaPlayer, libVLC) {
        onDispose {
            mediaPlayer.setEventListener(null)
            mediaPlayer.stop()
            mediaPlayer.detachViews()
            mediaPlayer.release()
            afdHolder.close()
            libVLC.release()
        }
    }

    // Pause on lifecycle ON_STOP, resume on ON_START
    DisposableEffect(activity, currentItem) {
        val lifecycle = (activity as? LifecycleOwner)?.lifecycle
        var wasPlayingOnStop = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    savePosition(currentItem)
                    wasPlayingOnStop = mediaPlayer.isPlaying
                    if (wasPlayingOnStop) {
                        mediaPlayer.pause()
                    }
                }
                Lifecycle.Event.ON_START -> {
                    if (wasPlayingOnStop) {
                        wasPlayingOnStop = false
                        mediaPlayer.play()
                    }
                }
                else -> Unit
            }
        }
        lifecycle?.addObserver(observer)
        onDispose {
            lifecycle?.removeObserver(observer)
        }
    }

    // VLC event listener bound to current track index
    DisposableEffect(currentIndex, mediaPlayer) {
        val itemIndex = currentIndex
        val listener = MediaPlayer.EventListener { event ->
            val eventType = event.type
            mainHandler.post {
                if (currentIndex != itemIndex) return@post
                when (eventType) {
                    MediaPlayer.Event.Playing -> {
                        isPlaying = true
                        mediaPlayer.videoScale = scaleMapping[pictureMode.ordinal].first
                        mediaPlayer.spuDelay = spuDelayMs * 1000L
                        mediaPlayer.audioDelay = audioDelayMs * 1000L
                        if (pendingResumeMs > 2000L && mediaPlayer.isSeekable) {
                            mediaPlayer.time = pendingResumeMs
                            pendingResumeMs = 0L
                        }
                    }
                    MediaPlayer.Event.Paused,
                    MediaPlayer.Event.Stopped -> {
                        isPlaying = false
                    }
                    MediaPlayer.Event.EndReached -> {
                        playbackEnded = true
                        if (settings.resumePlayback && currentItem.type != MediaType.STREAM) {
                            settingsRepository.savePlaybackPosition(currentItem.uri.toString(), 0L)
                        }
                        if (settings.autoPlayNext && currentIndex + 1 < playlist.size) {
                            currentIndex++
                        } else {
                            isPlaying = false
                            showControls = true
                        }
                    }
                    MediaPlayer.Event.EncounteredError -> {
                        isPlaying = false
                        errorMessage = "Lecture impossible. Vérifiez le fichier ou la connexion."
                        showControls = true
                    }
                }
            }
        }
        mediaPlayer.setEventListener(listener)
        onDispose {
            mediaPlayer.setEventListener(null)
        }
    }

    // Open media when track changes
    LaunchedEffect(currentIndex) {
        positionMs = 0L
        durationMs = currentItem.durationMs
        val savedPos = if (settings.resumePlayback && currentItem.type != MediaType.STREAM) {
            settingsRepository.getPlaybackPosition(currentItem.uri.toString())
        } else {
            0L
        }
        openMedia(currentItem, hardwareDecoder, savedPos)
    }

    // Probe initial video dimensions via MediaMetadataRetriever
    LaunchedEffect(currentItem.uri) {
        if (currentItem.type == MediaType.VIDEO) {
            val detected = probeVideoShape(context, currentItem.uri)
            if (videoShape == null && detected != null) {
                videoShape = detected
            }
        }
    }

    // Apply requested screen orientation
    LaunchedEffect(orientationMode, videoShape, currentItem.type) {
        activity?.let { act ->
            val targetOrientation = if (orientationMode == OrientationMode.AUTO) {
                if (currentItem.type != MediaType.AUDIO) {
                    when (videoShape) {
                        VideoShape.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        VideoShape.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                        VideoShape.SQUARE, null -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    }
                } else {
                    ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                }
            } else {
                orientationMode.requestedOrientation
            }
            act.requestedOrientation = targetOrientation
        }
    }

    // Reset zoom on track, picture mode, or orientation change
    LaunchedEffect(currentIndex, pictureMode, orientationMode) {
        zoom = VideoZoom()
    }

    // 400ms playback polling loop
    LaunchedEffect(currentIndex, mediaPlayer) {
        while (true) {
            if (mediaPlayer.isPlaying) {
                val track = runCatching { mediaPlayer.currentVideoTrack }.getOrNull()
                if (track != null && track.width > 0 && track.height > 0) {
                    val sar = if (track.sarNum > 0 && track.sarDen > 0) {
                        track.sarNum.toFloat() / track.sarDen.toFloat()
                    } else {
                        1.0f
                    }
                    val rawAspect = (track.width * sar) / track.height
                    val rotated = track.orientation in 4..7
                    videoAspect = if (rotated) 1.0f / rawAspect else rawAspect

                    if (orientationMode == OrientationMode.AUTO && currentItem.type != MediaType.AUDIO) {
                        val liveShape = detectShape(
                            track.width.toDouble() * sar.toDouble(),
                            track.height.toDouble(),
                            rotated
                        )
                        if (liveShape != null && liveShape != videoShape) {
                            videoShape = liveShape
                        }
                    }
                }

                if (pendingResumeMs > 2000L && mediaPlayer.isSeekable) {
                    mediaPlayer.time = pendingResumeMs
                    pendingResumeMs = 0L
                }

                val now = mediaPlayer.time.coerceAtLeast(0L)
                positionMs = now
                if (loopStartMs >= 0L && loopEndMs > loopStartMs && now >= loopEndMs && mediaPlayer.isSeekable) {
                    mediaPlayer.time = loopStartMs
                    positionMs = loopStartMs
                }

                val len = mediaPlayer.length
                if (len > 0L) {
                    durationMs = len
                }
            }
            delay(400L)
        }
    }

    // 8s watchdog when playing without any video track
    LaunchedEffect(currentIndex, isPlaying) {
        if (isPlaying) {
            delay(8000L)
            if (mediaPlayer.isPlaying) {
                val track = runCatching { mediaPlayer.currentVideoTrack }.getOrNull()
                if (track == null) {
                    mediaPlayer.stop()
                    errorMessage = "Aucune piste vidéo détectée."
                    isPlaying = false
                    showControls = true
                }
            }
        }
    }

    // Auto-hide controls after 4s
    LaunchedEffect(
        showControls,
        isPlaying,
        isLocked,
        showOverflowMenu,
        showTracksSheet,
        activeDialog,
        showOnlineSubtitleDialog,
        errorMessage
    ) {
        if (
            showControls &&
            isPlaying &&
            !isLocked &&
            !showOverflowMenu &&
            !showTracksSheet &&
            activeDialog == null &&
            !showOnlineSubtitleDialog &&
            errorMessage == null
        ) {
            delay(4000L)
            showControls = false
        }
    }

    // Auto-hide HUD badge after 1.1s
    LaunchedEffect(hudMessage) {
        if (hudMessage != null) {
            delay(1100L)
            hudMessage = null
        }
    }

    // Sleep timer countdown
    LaunchedEffect(sleepTimerMinutes) {
        if (sleepTimerMinutes > 0) {
            delay(sleepTimerMinutes * 60_000L)
            savePosition(currentItem)
            onClose()
        }
    }

    BackHandler(enabled = true) {
        if (isLocked) {
            hudMessage = "Écran verrouillé — appuyez sur le cadenas"
        } else {
            savePosition(currentItem)
            onClose()
        }
    }

    val seekStepMs = settings.seekStepSeconds * 1000L

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { viewportSize = it }
            // Pinch-to-zoom and single-finger pan when zoomed
            .pointerInput(currentItem.type, isLocked) {
                if (!isLocked && currentItem.type != MediaType.AUDIO) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent()
                            val downCount = event.changes.count { it.pressed }
                            if (downCount >= 2 || (downCount == 1 && zoom.scale > 1.001f)) {
                                val zoomChange = if (downCount >= 2) event.calculateZoom() else 1f
                                val panChange = event.calculatePan()
                                val centroid = event.calculateCentroid(useCurrent = false)
                                if (centroid != Offset.Unspecified && (zoomChange != 1f || panChange != Offset.Zero)) {
                                    zoom = updateVideoZoom(
                                        current = zoom,
                                        zoomChange = zoomChange,
                                        panChange = panChange,
                                        centroid = centroid,
                                        viewport = size,
                                        videoAspect = videoAspect,
                                        pictureMode = pictureMode
                                    )
                                    event.changes.forEach { change ->
                                        if (change.positionChanged()) change.consume()
                                    }
                                }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }
            }
            // Tap to toggle controls & double-tap to seek or reset zoom
            .pointerInput(isLocked, settings.doubleTapSeekEnabled, settings.seekStepSeconds) {
                detectTapGestures(
                    onDoubleTap = { tapOffset ->
                        if (!isLocked) {
                            if (zoom.scale > 1.0f) {
                                zoom = VideoZoom()
                            } else if (settings.doubleTapSeekEnabled) {
                                if (tapOffset.x < size.width / 2f) {
                                    seekBy(-seekStepMs)
                                    hudMessage = "-${settings.seekStepSeconds}s"
                                } else {
                                    seekBy(seekStepMs)
                                    hudMessage = "+${settings.seekStepSeconds}s"
                                }
                            }
                        }
                    },
                    onTap = {
                        if (!isLocked) {
                            showControls = !showControls
                        }
                    }
                )
            }
            // Vertical drag: brightness (left) / volume (right)
            .pointerInput(isLocked, settings.gesturesEnabled, zoom.scale > 1.001f) {
                if (!isLocked && settings.gesturesEnabled && zoom.scale <= 1.001f) {
                    var isLeftSide = true
                    var currentLevel = 0.5f
                    val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)

                    detectVerticalDragGestures(
                        onDragStart = { startOffset ->
                            isLeftSide = startOffset.x < size.width / 2f
                            if (isLeftSide) {
                                val winBright = activity?.window?.attributes?.screenBrightness ?: -1f
                                currentLevel = if (winBright >= 0f) {
                                    winBright
                                } else {
                                    runCatching {
                                        Settings.System.getInt(
                                            context.contentResolver,
                                            Settings.System.SCREEN_BRIGHTNESS
                                        ) / 255f
                                    }.getOrDefault(0.5f)
                                }
                            } else {
                                currentLevel = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVol
                            }
                        },
                        onVerticalDrag = { _, dragAmount ->
                            val height = size.height.coerceAtLeast(1)
                            currentLevel = (currentLevel - (dragAmount / height)).coerceIn(0f, 1f)
                            if (isLeftSide && activity != null) {
                                val attrs = activity.window.attributes
                                attrs.screenBrightness = currentLevel.coerceAtLeast(0.05f)
                                activity.window.attributes = attrs
                                hudMessage = "Luminosité : ${(currentLevel * 100).toInt()}%"
                            } else if (!isLeftSide) {
                                val vol = (currentLevel * maxVol).toInt().coerceIn(0, maxVol)
                                runCatching {
                                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, vol, 0)
                                }
                                hudMessage = "Volume : ${(vol * 100) / maxVol}%"
                            }
                        }
                    )
                }
            }
            // Horizontal drag: seek 60s across screen width
            .pointerInput(isLocked, settings.gesturesEnabled, durationMs, zoom.scale > 1.001f) {
                if (!isLocked && settings.gesturesEnabled && durationMs > 0L && zoom.scale <= 1.001f) {
                    var dragTargetMs = 0L
                    detectHorizontalDragGestures(
                        onDragStart = {
                            dragTargetMs = mediaPlayer.time.coerceAtLeast(0L)
                        },
                        onDragEnd = {
                            if (mediaPlayer.isSeekable) {
                                mediaPlayer.time = dragTargetMs
                                positionMs = dragTargetMs
                            }
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            val width = size.width.coerceAtLeast(1)
                            val delta = ((dragAmount / width) * 60_000f).toLong()
                            dragTargetMs = (dragTargetMs + delta).coerceIn(0L, durationMs)
                            hudMessage = "${MediaRepository.formatTime(dragTargetMs)} / ${MediaRepository.formatTime(durationMs)}"
                        }
                    )
                }
            }
    ) {
        // LibVLC video surface
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                FrameLayout(ctx).apply {
                    clipChildren = true
                    val vlcLayout = VLCVideoLayout(ctx)
                    addView(
                        vlcLayout,
                        FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT,
                            FrameLayout.LayoutParams.MATCH_PARENT
                        )
                    )
                    mediaPlayer.attachViews(vlcLayout, null, true, true)
                }
            },
            update = { frame ->
                val child = frame.getChildAt(0)
                if (child != null) {
                    child.scaleX = zoom.scale
                    child.scaleY = zoom.scale
                    child.translationX = zoom.offset.x
                    child.translationY = zoom.offset.y
                }
            }
        )

        // Audio-only placeholder icon
        if (currentItem.type == MediaType.AUDIO) {
            Surface(
                modifier = Modifier.align(Alignment.Center),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
            ) {
                Icon(
                    imageVector = Icons.Default.MusicNote,
                    contentDescription = null,
                    modifier = Modifier.padding(36.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Center HUD pill (brightness / volume / seek / status)
        hudMessage?.let { message ->
            Surface(
                modifier = Modifier.align(Alignment.Center),
                shape = RoundedCornerShape(12.dp),
                color = Color.Black.copy(alpha = 0.72f)
            ) {
                Text(
                    text = message,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }

        // Error card with Retry
        errorMessage?.let { error ->
            Surface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                shape = RoundedCornerShape(16.dp),
                color = Color.Black.copy(alpha = 0.82f)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(text = error, color = Color.White)
                    TextButton(
                        onClick = {
                            openMedia(currentItem, hardwareDecoder, 0L)
                        }
                    ) {
                        Text("Réessayer")
                    }
                }
            }
        }

        // Zoom reset pill when zoomed in
        if (!isLocked && zoom.scale > 1.001f) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 60.dp)
                    .clickable { zoom = VideoZoom() },
                shape = RoundedCornerShape(20.dp),
                color = Color.Black.copy(alpha = 0.70f)
            ) {
                Text(
                    text = String.format(Locale.getDefault(), "%.1f× · Réinitialiser", zoom.scale),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        // Locked screen unlock button
        if (isLocked) {
            Surface(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(16.dp),
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.65f)
            ) {
                IconButton(
                    onClick = {
                        isLocked = false
                        showControls = true
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Déverrouiller",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Controls overlay
        if (showControls && !isLocked) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent)
                        )
                    )
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        savePosition(currentItem)
                        onClose()
                    }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Retour",
                        tint = Color.White
                    )
                }
                Text(
                    text = currentItem.title,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box {
                    IconButton(onClick = { showOverflowMenu = true }) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Options de lecture",
                            tint = Color.White
                        )
                    }
                    DropdownMenu(
                        expanded = showOverflowMenu,
                        onDismissRequest = { showOverflowMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Orientation : ${orientationMode.label}") },
                            onClick = {
                                showOverflowMenu = false
                                activeDialog = PlayerDialog.ORIENTATION
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Image : ${pictureMode.label}") },
                            onClick = {
                                showOverflowMenu = false
                                activeDialog = PlayerDialog.PICTURE
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Zoom") },
                            onClick = {
                                showOverflowMenu = false
                                activeDialog = PlayerDialog.ZOOM
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Aller à un instant") },
                            enabled = durationMs > 0L && mediaPlayer.isSeekable,
                            onClick = {
                                showOverflowMenu = false
                                activeDialog = PlayerDialog.JUMP
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    when {
                                        loopStartMs < 0L -> "Répétition A–B · définir A"
                                        loopEndMs < 0L -> "Répétition A–B · définir B"
                                        else -> "Répétition A–B · désactiver"
                                    }
                                )
                            },
                            enabled = durationMs > 0L && mediaPlayer.isSeekable,
                            onClick = {
                                if (loopStartMs < 0L) {
                                    loopStartMs = mediaPlayer.time.coerceAtLeast(0L)
                                } else if (loopEndMs < 0L && mediaPlayer.time > loopStartMs + 500L) {
                                    loopEndMs = mediaPlayer.time
                                } else {
                                    loopStartMs = -1L
                                    loopEndMs = -1L
                                }
                                showOverflowMenu = false
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (hardwareDecoder) {
                                        "Décodeur : matériel"
                                    } else {
                                        "Décodeur : logiciel"
                                    }
                                )
                            },
                            onClick = {
                                val currentTime = mediaPlayer.time
                                hardwareDecoder = !hardwareDecoder
                                openMedia(currentItem, hardwareDecoder, currentTime)
                                showOverflowMenu = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Vitesse : ${playbackSpeed}×") },
                            onClick = {
                                showOverflowMenu = false
                                activeDialog = PlayerDialog.SPEED
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Pistes audio et sous-titres") },
                            onClick = {
                                showOverflowMenu = false
                                showTracksSheet = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Chercher des sous-titres en ligne") },
                            onClick = {
                                showOverflowMenu = false
                                showOnlineSubtitleDialog = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Ouvrir des sous-titres locaux") },
                            onClick = {
                                showOverflowMenu = false
                                localSubtitleLauncher.launch(
                                    arrayOf("text/*", "application/x-subrip", "*/*")
                                )
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Synchronisation des sous-titres") },
                            onClick = {
                                showOverflowMenu = false
                                activeDialog = PlayerDialog.SUBTITLE_SYNC
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Synchronisation audio") },
                            onClick = {
                                showOverflowMenu = false
                                activeDialog = PlayerDialog.AUDIO_SYNC
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Informations sur le média") },
                            onClick = {
                                showOverflowMenu = false
                                activeDialog = PlayerDialog.INFO
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    "Minuterie : " + if (sleepTimerMinutes == 0) {
                                        "désactivée"
                                    } else {
                                        "$sleepTimerMinutes min"
                                    }
                                )
                            },
                            onClick = {
                                showOverflowMenu = false
                                activeDialog = PlayerDialog.SLEEP
                            }
                        )
                    }
                }
            }

            // Bottom transport controls
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = MediaRepository.formatTime(positionMs),
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium
                    )
                    Slider(
                        value = if (durationMs > 0L) {
                            (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                        } else {
                            0f
                        },
                        onValueChange = { fraction ->
                            if (durationMs > 0L) {
                                val target = (fraction * durationMs).toLong()
                                positionMs = target
                                mediaPlayer.time = target
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp)
                    )
                    Text(
                        text = MediaRepository.formatTime(durationMs),
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            isLocked = true
                            showControls = false
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.LockOpen,
                            contentDescription = "Verrouiller",
                            tint = Color.White
                        )
                    }

                    if (playlist.size > 1) {
                        IconButton(
                            onClick = {
                                val prev = currentIndex - 1
                                if (prev in playlist.indices && prev != currentIndex) {
                                    savePosition(currentItem)
                                    currentIndex = prev
                                }
                            },
                            enabled = currentIndex > 0
                        ) {
                            Icon(
                                imageVector = Icons.Default.SkipPrevious,
                                contentDescription = "Précédent",
                                tint = if (currentIndex > 0) Color.White else Color.White.copy(alpha = 0.35f)
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            seekBy(-seekStepMs)
                            hudMessage = "-${settings.seekStepSeconds}s"
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Replay,
                            contentDescription = "Reculer de ${settings.seekStepSeconds} s",
                            tint = Color.White
                        )
                    }

                    FloatingActionButton(
                        onClick = {
                            if (mediaPlayer.isPlaying) {
                                mediaPlayer.pause()
                                isPlaying = false
                            } else if (errorMessage != null || playbackEnded) {
                                openMedia(currentItem, hardwareDecoder, 0L)
                            } else {
                                mediaPlayer.play()
                            }
                        },
                        modifier = Modifier.size(54.dp),
                        shape = CircleShape,
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = "Lecture / Pause",
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            seekBy(seekStepMs)
                            hudMessage = "+${settings.seekStepSeconds}s"
                        }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Forward,
                            contentDescription = "Avancer de ${settings.seekStepSeconds} s",
                            tint = Color.White
                        )
                    }

                    if (playlist.size > 1) {
                        IconButton(
                            onClick = {
                                val next = currentIndex + 1
                                if (next in playlist.indices && next != currentIndex) {
                                    savePosition(currentItem)
                                    currentIndex = next
                                }
                            },
                            enabled = currentIndex + 1 < playlist.size
                        ) {
                            Icon(
                                imageVector = Icons.Default.SkipNext,
                                contentDescription = "Suivant",
                                tint = if (currentIndex + 1 < playlist.size) {
                                    Color.White
                                } else {
                                    Color.White.copy(alpha = 0.35f)
                                }
                            )
                        }
                    }

                    IconButton(onClick = { activeDialog = PlayerDialog.PICTURE }) {
                        Icon(
                            imageVector = Icons.Default.AspectRatio,
                            contentDescription = "Format",
                            tint = Color.White
                        )
                    }
                }
            }
        }
    }

    // Active dialog handling
    when (activeDialog) {
        PlayerDialog.ORIENTATION -> {
            val options = OrientationMode.entries
            OptionChoiceDialog(
                title = "Orientation",
                options = options.map { it.label },
                selectedIndex = options.indexOf(orientationMode),
                onSelect = { idx ->
                    orientationMode = options[idx]
                    activeDialog = null
                },
                onDismiss = { activeDialog = null }
            )
        }

        PlayerDialog.PICTURE -> {
            val options = PictureMode.entries
            OptionChoiceDialog(
                title = "Format de l’image",
                options = options.map { it.label },
                selectedIndex = options.indexOf(pictureMode),
                onSelect = { idx ->
                    pictureMode = options[idx]
                    mediaPlayer.videoScale = scaleMapping[idx].first
                    activeDialog = null
                },
                onDismiss = { activeDialog = null }
            )
        }

        PlayerDialog.SPEED -> {
            val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f)
            OptionChoiceDialog(
                title = "Vitesse de lecture",
                options = speeds.map { "${it}×" },
                selectedIndex = speeds.indexOf(playbackSpeed),
                onSelect = { idx ->
                    playbackSpeed = speeds[idx]
                    mediaPlayer.rate = playbackSpeed
                    activeDialog = null
                },
                onDismiss = { activeDialog = null }
            )
        }

        PlayerDialog.ZOOM -> {
            val zoomLevels = listOf(1.0f, 1.5f, 2.0f, 3.0f, 4.0f)
            OptionChoiceDialog(
                title = "Zoom",
                options = zoomLevels.map { "${it}×" },
                selectedIndex = zoomLevels.indexOf(zoom.scale),
                onSelect = { idx ->
                    val targetScale = zoomLevels[idx]
                    zoom = if (targetScale <= 1.0f) {
                        VideoZoom()
                    } else {
                        val center = Offset(viewportSize.width / 2f, viewportSize.height / 2f)
                        updateVideoZoom(
                            current = VideoZoom(),
                            zoomChange = targetScale,
                            panChange = Offset.Zero,
                            centroid = center,
                            viewport = viewportSize,
                            videoAspect = videoAspect,
                            pictureMode = pictureMode
                        )
                    }
                    activeDialog = null
                },
                onDismiss = { activeDialog = null }
            )
        }

        PlayerDialog.JUMP -> {
            var jumpInput by remember { mutableStateOf("") }
            var invalidJump by remember { mutableStateOf(false) }

            AlertDialog(
                onDismissRequest = { activeDialog = null },
                title = { Text("Aller à un instant") },
                text = {
                    OutlinedTextField(
                        value = jumpInput,
                        onValueChange = {
                            jumpInput = it
                            invalidJump = false
                        },
                        label = { Text("MM:SS ou HH:MM:SS") },
                        isError = invalidJump,
                        supportingText = {
                            if (invalidJump) {
                                Text("Instant invalide ou hors de la vidéo.")
                            }
                        },
                        singleLine = true
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            val parsed = parseJumpTimestampMs(jumpInput)
                            if (parsed != null && parsed <= durationMs) {
                                mediaPlayer.time = parsed
                                positionMs = parsed
                                activeDialog = null
                            } else {
                                invalidJump = true
                            }
                        }
                    ) {
                        Text("Aller")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { activeDialog = null }) {
                        Text("Annuler")
                    }
                }
            )
        }

        PlayerDialog.SLEEP -> {
            val sleepOptions = listOf(0, 15, 30, 45, 60, 90)
            OptionChoiceDialog(
                title = "Arrêt automatique",
                options = sleepOptions.map { if (it == 0) "Désactivé" else "$it min" },
                selectedIndex = sleepOptions.indexOf(sleepTimerMinutes),
                onSelect = { idx ->
                    sleepTimerMinutes = sleepOptions[idx]
                    activeDialog = null
                },
                onDismiss = { activeDialog = null }
            )
        }

        PlayerDialog.INFO -> {
            val videoTrack = remember(activeDialog) {
                runCatching { mediaPlayer.currentVideoTrack }.getOrNull()
            }
            AlertDialog(
                onDismissRequest = { activeDialog = null },
                title = { Text("Informations sur le média") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(currentItem.title)
                        Text("Durée · ${MediaRepository.formatTime(durationMs)}")
                        if (videoTrack != null) {
                            Text("Vidéo · ${videoTrack.width} × ${videoTrack.height}")
                            Text("Codec · ${videoTrack.codec}")
                            if (videoTrack.frameRateDen > 0) {
                                Text("Images/s · ${videoTrack.frameRateNum / videoTrack.frameRateDen}")
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { activeDialog = null }) {
                        Text("Fermer")
                    }
                }
            )
        }

        PlayerDialog.SUBTITLE_SYNC, PlayerDialog.AUDIO_SYNC -> {
            val isAudio = activeDialog == PlayerDialog.AUDIO_SYNC
            val delayMs = if (isAudio) audioDelayMs else spuDelayMs
            AlertDialog(
                onDismissRequest = { activeDialog = null },
                title = {
                    Text(
                        if (isAudio) "Synchronisation audio" else "Synchronisation des sous-titres"
                    )
                },
                text = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Un décalage positif retarde la piste.")
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = String.format(Locale.getDefault(), "%+.2f s", delayMs / 1000.0),
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { applySyncDelay(delayMs - 250L, isAudio) }) {
                                Text("− 0,25 s")
                            }
                            TextButton(onClick = { applySyncDelay(0L, isAudio) }) {
                                Text("Réinitialiser")
                            }
                            TextButton(onClick = { applySyncDelay(delayMs + 250L, isAudio) }) {
                                Text("+ 0,25 s")
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { activeDialog = null }) {
                        Text("Terminé")
                    }
                }
            )
        }

        null -> Unit
    }

    // Audio & Subtitle tracks ModalBottomSheet
    if (showTracksSheet) {
        val audioTracks = remember(showTracksSheet) {
            mediaPlayer.audioTracks?.toList().orEmpty()
        }
        val subtitleTracks = remember(showTracksSheet) {
            mediaPlayer.spuTracks?.toList().orEmpty()
        }
        ModalBottomSheet(onDismissRequest = { showTracksSheet = false }) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Text(
                        text = "Pistes Audio",
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.titleLarge
                    )
                }
                if (audioTracks.isEmpty()) {
                    item {
                        Text(
                            text = "Aucune piste audio détectée",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(audioTracks) { track ->
                        val selected = mediaPlayer.audioTrack == track.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    mediaPlayer.audioTrack = track.id
                                    showTracksSheet = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (selected) {
                                    Icons.Default.RadioButtonChecked
                                } else {
                                    Icons.Default.RadioButtonUnchecked
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(track.name ?: "Piste ${track.id}")
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Sous-titres",
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.titleLarge
                    )
                }
                if (subtitleTracks.isEmpty()) {
                    item {
                        Text(
                            text = "Aucun sous-titre intégré",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(subtitleTracks) { track ->
                        val selected = mediaPlayer.spuTrack == track.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    mediaPlayer.spuTrack = track.id
                                    showTracksSheet = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (selected) {
                                    Icons.Default.RadioButtonChecked
                                } else {
                                    Icons.Default.RadioButtonUnchecked
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(track.name ?: "Sous-titre ${track.id}")
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(20.dp))
                }
            }
        }
    }

    // Online OpenSubtitles search dialog
    if (showOnlineSubtitleDialog) {
        OnlineSubtitleDialog(
            title = currentItem.title,
            videoUri = currentItem.uri,
            onDismiss = { showOnlineSubtitleDialog = false },
            onLoaded = { file ->
                val added = mediaPlayer.addSlave(
                    IMedia.Slave.Type.Subtitle,
                    Uri.fromFile(file),
                    true
                )
                if (added) {
                    subtitleRepository.saveSubtitleForMedia(currentItem.uri, file)
                    hudMessage = "Sous-titres chargés"
                }
                added
            }
        )
    }
}

@Composable
private fun OptionChoiceDialog(
    title: String,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                itemsIndexed(options) { index, label ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(index) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = index == selectedIndex,
                            onClick = null
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(label)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Fermer")
            }
        }
    )
}
