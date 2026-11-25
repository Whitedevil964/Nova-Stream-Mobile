@file:OptIn(
    androidx.media3.common.util.UnstableApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class
)

package com.example.novastreammobile.ui.player

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.net.Uri
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.novastreammobile.ui.components.bounceClick
import com.example.novastreammobile.ui.components.bounceScale
import com.example.novastreammobile.ui.components.SubtitlePreviewBox
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.ui.PlayerView
import androidx.media3.ui.CaptionStyleCompat
import android.widget.Toast
import com.example.novastreammobile.data.hindi.HindiAnimeRepository
import com.example.novastreammobile.data.hindi.HindiEpisode
import com.example.novastreammobile.data.local.AppDatabase
import com.example.novastreammobile.data.local.UserPreferences
import com.example.novastreammobile.data.local.WatchHistoryEntity
import com.example.novastreammobile.data.scraper.AnimeStreamResolver
import com.example.novastreammobile.data.scraper.ResolvedStream
import com.example.novastreammobile.data.scraper.SubtitleTrack
import com.example.novastreammobile.theme.CinemaAccent
import com.example.novastreammobile.theme.CinemaBorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun applyAudioTrackSelection(player: Player?, audioLang: String): Boolean {
    if (player == null) return false
    val isHindi = audioLang.equals("hi-IN", ignoreCase = true) || audioLang.equals("hi", ignoreCase = true) || audioLang.equals("hin", ignoreCase = true)
    val isEnglish = audioLang.equals("en-US", ignoreCase = true) || audioLang.startsWith("en", ignoreCase = true)
    val preferredLang3 = when {
        isHindi -> "hin"
        isEnglish -> "eng"
        else -> "jpn"
    }

    val tracks = player.currentTracks
    for (group in tracks.groups) {
        if (group.type == C.TRACK_TYPE_AUDIO) {
            val mediaTrackGroup = group.mediaTrackGroup
            for (i in 0 until group.length) {
                val format = group.getTrackFormat(i)
                val lang = format.language?.lowercase() ?: ""
                val label = format.label?.lowercase() ?: ""

                val matches = when {
                    isHindi -> lang == "hin" || lang == "hi" || lang.startsWith("hi") || label.contains("hindi", ignoreCase = true)
                    isEnglish -> lang == "eng" || lang == "en" || lang.startsWith("en") || label.contains("english", ignoreCase = true) || label.contains("dub", ignoreCase = true)
                    else -> lang == "jpn" || lang == "ja" || lang.startsWith("ja") || label.contains("japanese", ignoreCase = true) || label.contains("sub", ignoreCase = true) || label.contains("original", ignoreCase = true)
                }

                if (matches) {
                    if (group.isTrackSelected(i)) {
                        android.util.Log.d("PlayerScreen", "Target audio track $i (${format.label ?: format.language}) already active.")
                        return true
                    }
                    android.util.Log.i("PlayerScreen", "Applying audio override for $audioLang to track $i: lang=${format.language}, label=${format.label}")
                    player.trackSelectionParameters = player.trackSelectionParameters
                        .buildUpon()
                        .setOverrideForType(TrackSelectionOverride(mediaTrackGroup, i))
                        .setPreferredAudioLanguage(preferredLang3)
                        .build()
                    return true
                }
            }
        }
    }

    android.util.Log.d("PlayerScreen", "No matching audio track group found for $audioLang; applying preferredAudioLanguage: $preferredLang3")
    player.trackSelectionParameters = player.trackSelectionParameters
        .buildUpon()
        .setPreferredAudioLanguage(preferredLang3)
        .build()
    return false
}

@OptIn(UnstableApi::class, ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PlayerScreen(
    animeId: String,
    title: String,
    episodeNumber: Int,
    localFilePath: String? = null,
    posterUrl: String? = null,
    initialSeekMs: Long = 0L,
    alternativeTitle: String? = null,
    hindiEpisodes: List<HindiEpisode>? = null,
    hindiInitialIndex: Int = 0,
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val activity = remember { context.findActivity() }

    var isFullscreen by remember { mutableStateOf(false) }
    var isControlsLocked by remember { mutableStateOf(false) }
    var showControls by remember { mutableStateOf(true) }
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }

    fun setFullscreenMode(fullscreen: Boolean) {
        isFullscreen = fullscreen
        android.util.Log.d("PlayerScreen", "setFullscreenMode: $fullscreen, activity: $activity")
        activity?.let { act ->
            val window = act.window
            val insetsController = WindowCompat.getInsetsController(window, window.decorView)
            if (fullscreen) {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                insetsController.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                insetsController.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // Smart Back Button: Exit lock / fullscreen first if active, else exit player
    BackHandler {
        if (isControlsLocked) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            isControlsLocked = false
            showControls = true
            playerViewRef?.showController()
            Toast.makeText(context, "Controls Unlocked", Toast.LENGTH_SHORT).show()
        } else if (isFullscreen) {
            setFullscreenMode(false)
        } else {
            onBackClick()
        }
    }

    // Restore orientation and system bars when leaving PlayerScreen
    DisposableEffect(Unit) {
        onDispose {
            activity?.let { act ->
                val window = act.window
                val insetsController = WindowCompat.getInsetsController(window, window.decorView)
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                insetsController.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    val isHindiSection = !hindiEpisodes.isNullOrEmpty()
    var currentHindiIndex by remember { mutableIntStateOf(hindiInitialIndex.coerceIn(0, (hindiEpisodes?.size ?: 1) - 1)) }
    var currentEpisode by remember { mutableIntStateOf(hindiEpisodes?.getOrNull(currentHindiIndex)?.number ?: episodeNumber) }
    var currentInitialSeekMs by remember { mutableLongStateOf(initialSeekMs) }
    var activeLocalFilePath by remember { mutableStateOf(localFilePath) }
    var isOfflineMode by remember { mutableStateOf(!isHindiSection && localFilePath != null && java.io.File(localFilePath).exists()) }
    var selectedAudioLang by remember { mutableStateOf(if (isHindiSection) "hi-IN" else UserPreferences.getPreferredAudioLanguage(context)) }

    val canAdvanceNext = if (isHindiSection) {
        currentHindiIndex + 1 < (hindiEpisodes?.size ?: 0)
    } else {
        true
    }

    fun advanceToNextEpisode() {
        currentInitialSeekMs = 0L
        if (isHindiSection && hindiEpisodes != null) {
            if (currentHindiIndex + 1 < hindiEpisodes.size) {
                currentHindiIndex += 1
                currentEpisode = hindiEpisodes[currentHindiIndex].number
                Toast.makeText(context, "Playing Episode $currentEpisode", Toast.LENGTH_SHORT).show()
            }
        } else {
            currentEpisode += 1
            Toast.makeText(context, "Playing Episode $currentEpisode", Toast.LENGTH_SHORT).show()
        }
    }
    var playbackPosMs by remember { mutableLongStateOf(initialSeekMs) }
    val qualityPref = remember { UserPreferences.getDefaultQuality(context) }
    val seekDuration = remember { UserPreferences.getSeekDuration(context) }
    val autoSkipIntro = remember { UserPreferences.getAutoSkipIntro(context) }
    var resolveTrigger by remember { mutableIntStateOf(0) }
    var playerTracks by remember { mutableStateOf<Tracks?>(null) }
    var isResolving by remember { mutableStateOf(true) }
    var statusText by remember { mutableStateOf("Initializing video player...") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var resolvedStream by remember { mutableStateOf<ResolvedStream?>(null) }
    var exoPlayer by remember { mutableStateOf<ExoPlayer?>(null) }
    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
        var useWebFallback by remember { mutableStateOf(false) }

    // Audio & Subtitle bottom sheet state
    var showTrackSettingsSheet by remember { mutableStateOf(false) }
    var selectedSubtitleTrackUrl by remember { mutableStateOf<String?>("default") }
    var trackSheetTab by remember { mutableIntStateOf(0) } // 0: Audio Tracks, 1: Subtitles & Style

    var subtitleFontSize by remember { mutableFloatStateOf(UserPreferences.getSubtitleFontSize(context)) }
    var subtitleTextColor by remember { mutableStateOf(UserPreferences.getSubtitleTextColor(context)) }
    var subtitleBgStyle by remember { mutableStateOf(UserPreferences.getSubtitleBgStyle(context)) }
    var subtitleEdgeStyle by remember { mutableStateOf(UserPreferences.getSubtitleEdgeStyle(context)) }

    fun applySubtitleStyleToView(view: PlayerView?) {
        view?.subtitleView?.let { subView ->
            val captionStyle = UserPreferences.getCaptionStyle(context)
            subView.setStyle(captionStyle)
            subView.setFixedTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, subtitleFontSize)
        }
    }

    LaunchedEffect(subtitleFontSize, subtitleTextColor, subtitleBgStyle, subtitleEdgeStyle, playerViewRef) {
        applySubtitleStyleToView(playerViewRef)
    }

    val isInPipMode by com.example.novastreammobile.MainActivity.isInPipMode

    LaunchedEffect(isPlaying) {
        com.example.novastreammobile.MainActivity.canAutoEnterPip.value = isPlaying
    }
    DisposableEffect(Unit) {
        onDispose {
            com.example.novastreammobile.MainActivity.canAutoEnterPip.value = false
        }
    }
    LaunchedEffect(isInPipMode) {
        if (isInPipMode) {
            showControls = false
            playerViewRef?.hideController()
            playerViewRef?.useController = false
        } else {
            playerViewRef?.useController = true
        }
    }

    // Playback Speed & Screen Controls Lock
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var showSpeedSheet by remember { mutableStateOf(false) }
        var showUnlockPill by remember { mutableStateOf(false) }

    // Episode Completion Auto-Advance States
    var showAutoAdvanceOverlay by remember { mutableStateOf(false) }
    var autoAdvanceCountdown by remember { mutableIntStateOf(5) }
    var autoAdvanceCancelled by remember { mutableStateOf(false) }
    
    // Double-tap Seek Animation States
    var showLeftSeekAnim by remember { mutableStateOf(false) }
    var leftSeekAccumulated by remember { mutableIntStateOf(0) }
    var showRightSeekAnim by remember { mutableStateOf(false) }
    var rightSeekAccumulated by remember { mutableIntStateOf(0) }

    LaunchedEffect(showLeftSeekAnim, leftSeekAccumulated) {
        if (showLeftSeekAnim) {
            delay(750)
            showLeftSeekAnim = false
            leftSeekAccumulated = 0
        }
    }

    LaunchedEffect(showRightSeekAnim, rightSeekAccumulated) {
        if (showRightSeekAnim) {
            delay(750)
            showRightSeekAnim = false
            rightSeekAccumulated = 0
        }
    }

    LaunchedEffect(showUnlockPill) {
        if (showUnlockPill) {
            delay(2500)
            showUnlockPill = false
        }
    }

    LaunchedEffect(showAutoAdvanceOverlay) {
        if (showAutoAdvanceOverlay) {
            autoAdvanceCountdown = 5
            while (autoAdvanceCountdown > 0 && showAutoAdvanceOverlay) {
                delay(1000L)
                autoAdvanceCountdown--
            }
            if (showAutoAdvanceOverlay && !autoAdvanceCancelled && canAdvanceNext) {
                showAutoAdvanceOverlay = false
                advanceToNextEpisode()
            } else {
                showAutoAdvanceOverlay = false
            }
        }
    }

    // Check offline database for this episode
    LaunchedEffect(currentEpisode, currentHindiIndex) {
        if (isHindiSection) {
            isOfflineMode = false
            activeLocalFilePath = null
            autoAdvanceCancelled = false
            showAutoAdvanceOverlay = false
            return@LaunchedEffect
        }
        if (currentEpisode != episodeNumber) {
            currentInitialSeekMs = 0L
        }
        autoAdvanceCancelled = false
        showAutoAdvanceOverlay = false
        if (activeLocalFilePath != null && java.io.File(activeLocalFilePath!!).exists()) {
            isOfflineMode = true
            isResolving = false
            return@LaunchedEffect
        }
        kotlinx.coroutines.withContext(Dispatchers.IO) {
            val download = com.example.novastreammobile.di.ServiceLocator.downloadRepository.getDownloadForEpisode(animeId, currentEpisode)
            if (download != null && download.status == "COMPLETED" && java.io.File(download.filePath).exists()) {
                activeLocalFilePath = download.filePath
                isOfflineMode = true
                isResolving = false
            } else {
                isOfflineMode = false
                activeLocalFilePath = null
            }
        }
    }

    // Coroutine to resolve stream when episode or resolveTrigger changes
    LaunchedEffect(currentEpisode, currentHindiIndex, resolveTrigger, useWebFallback, isOfflineMode) {
        if (isOfflineMode) {
            isResolving = false
            return@LaunchedEffect
        }
        if (useWebFallback) {
            isResolving = false
            return@LaunchedEffect
        }

        isResolving = true
        errorMessage = null

        val result = if (isHindiSection && hindiEpisodes != null) {
            val targetEp = hindiEpisodes.getOrNull(currentHindiIndex)
            statusText = "Connecting to Hindi Dub stream servers..."
            if (targetEp != null) {
                HindiAnimeRepository.resolveHindiEpisodeStream(targetEp.episodeUrl)
            } else {
                Result.failure(Exception("Episode not found in Hindi playlist"))
            }
        } else {
            val langLabel = if (selectedAudioLang == "en-US") "English Dub" else "Japanese Sub"
            statusText = "Searching streaming servers ($langLabel)..."
            AnimeStreamResolver.resolve(
                title = title,
                episodeNumber = currentEpisode,
                audioLanguage = selectedAudioLang,
                alternativeTitle = alternativeTitle,
                animeId = animeId,
                context = context,
                onStatusUpdate = { update -> statusText = update }
            )
        }

        result.fold(
            onSuccess = { stream ->
                resolvedStream = stream
                isResolving = false
                errorMessage = null
                if (!isHindiSection && stream.isFallback && selectedAudioLang == "en-US") {
                    selectedAudioLang = stream.audioLanguage
                    Toast.makeText(
                        context,
                        "English Dub unavailable on primary server. Playing Japanese Sub (Use Web Mirror for Dub).",
                        Toast.LENGTH_LONG
                    ).show()
                }
            },
            onFailure = { err ->
                isResolving = false
                errorMessage = err.message ?: "Failed to find working stream"
            }
        )
    }

    // Auto-hide controls timer
    LaunchedEffect(showControls, isPlaying) {
        if (showControls && isPlaying) {
            delay(4000)
            showControls = false
        }
    }

    // Record watch history and sync anime library in Room DB
    LaunchedEffect(currentEpisode) {
        coroutineScope.launch(Dispatchers.IO) {
            try {
                val animeRepo = com.example.novastreammobile.di.ServiceLocator.animeRepository
                val historyRepo = com.example.novastreammobile.di.ServiceLocator.watchHistoryRepository
                val existingAnime = animeRepo.getAnime(animeId)
                val existingHistory = historyRepo.getWatchHistory("$animeId-ep$currentEpisode")
                val resolvedPoster = posterUrl ?: existingAnime?.poster
                val initialProgress = if (initialSeekMs > 0L) (initialSeekMs / 1000f) else 1.0f
                if (existingHistory == null) {
                    historyRepo.updateProgress(
                        WatchHistoryEntity(
                            videoId = "$animeId-ep$currentEpisode",
                            animeId = animeId,
                            animeTitle = title,
                            episodeNumber = currentEpisode,
                            posterUrl = resolvedPoster,
                            progressTime = initialProgress,
                            duration = 1440f,
                            isWatched = false,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                } else {
                    historyRepo.updateProgress(
                        existingHistory.copy(
                            animeId = if (existingHistory.animeId.isNotBlank()) existingHistory.animeId else animeId,
                            animeTitle = if (existingHistory.animeTitle.isNotBlank()) existingHistory.animeTitle else title,
                            episodeNumber = if (existingHistory.episodeNumber > 0) existingHistory.episodeNumber else currentEpisode,
                            posterUrl = existingHistory.posterUrl ?: resolvedPoster,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }

                // Sync with anime library if bookmarked or watching
                if (existingAnime != null) {
                    val newWatched = maxOf(existingAnime.watchedEpisodes, currentEpisode)
                    val newStatus = if (existingAnime.totalEpisodes > 0 && newWatched >= existingAnime.totalEpisodes) "completed" else "watching"
                    animeRepo.upsertAnime(
                        existingAnime.copy(
                            watchedEpisodes = newWatched,
                            status = newStatus,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }
            } catch (_: Exception) {}
        }
    }

    // Continuously sync playback position & duration to Room DB while playing
    LaunchedEffect(exoPlayer, isPlaying) {
        var counter = 0
        while (isPlaying && exoPlayer != null) {
            delay(1000)
            val player = exoPlayer ?: break
            playbackPosMs = player.currentPosition
            val dur = player.duration
            if (dur > 30_000L && playbackPosMs >= (dur - 15_000L) && canAdvanceNext && !autoAdvanceCancelled && !showAutoAdvanceOverlay) {
                showAutoAdvanceOverlay = true
                autoAdvanceCountdown = 5
            }
            counter++
            if (counter >= 5 && !isHindiSection) {
                counter = 0
                val posSec = (player.currentPosition / 1000f).coerceAtLeast(0f)
                val durSec = if (player.duration > 0) player.duration / 1000f else 1440f
                val isWatched = durSec > 0 && (posSec / durSec >= 0.80f)
                withContext(Dispatchers.IO) {
                    try {
                        val historyRepo = com.example.novastreammobile.di.ServiceLocator.watchHistoryRepository
                        val existing = historyRepo.getWatchHistory("$animeId-ep$currentEpisode")
                        historyRepo.updateProgress(
                            WatchHistoryEntity(
                                videoId = "$animeId-ep$currentEpisode",
                                animeId = animeId,
                                animeTitle = title,
                                episodeNumber = currentEpisode,
                                posterUrl = posterUrl ?: existing?.posterUrl,
                                progressTime = posSec,
                                duration = durSec,
                                isWatched = isWatched,
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                    } catch (_: Exception) {}
                }
            }
        }
    }

    // Setup ExoPlayer when stream is resolved or offline file is ready
    DisposableEffect(resolvedStream, activeLocalFilePath, isOfflineMode) {
        if (isOfflineMode && activeLocalFilePath != null) {
            val file = java.io.File(activeLocalFilePath!!)
            if (file.exists()) {
                val mediaItem = MediaItem.fromUri(Uri.fromFile(file))
                val seekStepMs = UserPreferences.getSeekDuration(context) * 1000L
                val targetLangCode = when (selectedAudioLang) {
                    "hi-IN" -> "hin"
                    "en-US" -> "eng"
                    else -> "jpn"
                }
                val player = ExoPlayer.Builder(context)
                    .setSeekBackIncrementMs(seekStepMs)
                    .setSeekForwardIncrementMs(seekStepMs)
                    .build().apply {
                    trackSelectionParameters = trackSelectionParameters
                        .buildUpon()
                        .setPreferredAudioLanguage(targetLangCode)
                        .build()
                    setMediaItem(mediaItem)
                    if (currentInitialSeekMs > 0L) {
                        seekTo(currentInitialSeekMs)
                    }
                    prepare()
                    playWhenReady = true
                    addListener(object : Player.Listener {
                        override fun onPlaybackStateChanged(playbackState: Int) {
                            isBuffering = playbackState == Player.STATE_BUFFERING
                            if (playbackState == Player.STATE_ENDED) {
                                val durSec = if (this@apply.duration > 0) this@apply.duration / 1000f else 1440f
                                if (!autoAdvanceCancelled) {
                                    showAutoAdvanceOverlay = true
                                    autoAdvanceCountdown = 5
                                }
                                coroutineScope.launch(Dispatchers.IO) {
                                    try {
                                        val historyRepo = com.example.novastreammobile.di.ServiceLocator.watchHistoryRepository
                                        val animeRepo = com.example.novastreammobile.di.ServiceLocator.animeRepository
                                        val existing = historyRepo.getWatchHistory("$animeId-ep$currentEpisode")
                                        historyRepo.updateProgress(
                                            WatchHistoryEntity(
                                                videoId = "$animeId-ep$currentEpisode",
                                                animeId = animeId,
                                                animeTitle = title,
                                                episodeNumber = currentEpisode,
                                                posterUrl = posterUrl ?: existing?.posterUrl,
                                                progressTime = durSec,
                                                duration = durSec,
                                                isWatched = true,
                                                updatedAt = System.currentTimeMillis()
                                            )
                                        )
                                        val existingAnime = animeRepo.getAnime(animeId)
                                        if (existingAnime != null) {
                                            val newWatched = maxOf(existingAnime.watchedEpisodes, currentEpisode)
                                            val newStatus = if (existingAnime.totalEpisodes in 1..newWatched) "completed" else "watching"
                                            animeRepo.upsertAnime(
                                                existingAnime.copy(
                                                    watchedEpisodes = newWatched,
                                                    status = newStatus,
                                                    updatedAt = System.currentTimeMillis()
                                                )
                                            )
                                        }
                                    } catch (_: Exception) {}
                                }
                            }
                        }

                        override fun onTracksChanged(tracks: Tracks) {
                            playerTracks = tracks
                            applyAudioTrackSelection(this@apply, selectedAudioLang)
                        }

                        override fun onIsPlayingChanged(playing: Boolean) {
                            isPlaying = playing
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }

                        override fun onPlayerError(error: PlaybackException) {
                            android.util.Log.e("PlayerScreen", "Offline error, switching online: ${error.message}")
                            isOfflineMode = false
                            activeLocalFilePath = null
                        }
                    })
                }
                exoPlayer = player
                onDispose {
                    try {
                        val posSec = (player.currentPosition / 1000f).coerceAtLeast(0f)
                        val durSec = if (player.duration > 0) player.duration / 1000f else 1440f
                        val isWatched = durSec > 0 && (posSec / durSec >= 0.80f)
                        coroutineScope.launch(Dispatchers.IO) {
                            try {
                                val historyRepo = com.example.novastreammobile.di.ServiceLocator.watchHistoryRepository
                                val animeRepo = com.example.novastreammobile.di.ServiceLocator.animeRepository
                                val existing = historyRepo.getWatchHistory("$animeId-ep$currentEpisode")
                                val finalWatched = isWatched || (existing?.isWatched == true)
                                historyRepo.updateProgress(
                                    WatchHistoryEntity(
                                        videoId = "$animeId-ep$currentEpisode",
                                        animeId = animeId,
                                        animeTitle = title,
                                        episodeNumber = currentEpisode,
                                        posterUrl = posterUrl ?: existing?.posterUrl,
                                        progressTime = posSec,
                                        duration = durSec,
                                        isWatched = finalWatched,
                                        updatedAt = System.currentTimeMillis()
                                    )
                                )
                                if (finalWatched) {
                                    val existingAnime = animeRepo.getAnime(animeId)
                                    if (existingAnime != null) {
                                        val newWatched = maxOf(existingAnime.watchedEpisodes, currentEpisode)
                                        val newStatus = if (existingAnime.totalEpisodes in 1..newWatched) "completed" else "watching"
                                        animeRepo.upsertAnime(
                                            existingAnime.copy(
                                                watchedEpisodes = newWatched,
                                                status = newStatus,
                                                updatedAt = System.currentTimeMillis()
                                            )
                                        )
                                    }
                                }
                            } catch (_: Exception) {}
                        }
                    } catch (_: Exception) {}
                    player.release()
                    exoPlayer = null
                    playerTracks = null
                }
            } else {
                isOfflineMode = false
                activeLocalFilePath = null
                onDispose {}
            }
        } else if (resolvedStream != null && resolvedStream!!.sources.isNotEmpty()) {
            val stream = resolvedStream!!
            val sourceUrl = stream.sources.first().url
            val reqReferer = stream.referer.ifBlank { "https://krussdomi.com/" }
            val reqOrigin = try {
                val parsed = Uri.parse(reqReferer)
                if (!parsed.scheme.isNullOrBlank() && !parsed.host.isNullOrBlank()) {
                    "${parsed.scheme}://${parsed.host}"
                } else {
                    "https://krussdomi.com"
                }
            } catch (_: Exception) {
                if (reqReferer.contains("kaa")) "https://kaa.lt" else "https://krussdomi.com"
            }
            val httpDataSourceFactory = DefaultHttpDataSource.Factory()
                .setUserAgent(stream.userAgent.ifBlank { "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36" })
                .setDefaultRequestProperties(
                    mapOf(
                        "Referer" to reqReferer,
                        "Origin" to reqOrigin
                    )
                )
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(20000)
                .setReadTimeoutMs(20000)

            val dataSourceFactory = DefaultDataSource.Factory(context, httpDataSourceFactory)

            // Inject subtitle configurations into MediaItem
            val subtitleConfigs = stream.subtitles.map { sub ->
                MediaItem.SubtitleConfiguration.Builder(Uri.parse(sub.url))
                    .setMimeType(MimeTypes.TEXT_VTT)
                    .setLanguage(sub.lang)
                    .setLabel(sub.lang)
                    .setSelectionFlags(if (sub.lang.contains("English", ignoreCase = true)) C.SELECTION_FLAG_DEFAULT else 0)
                    .build()
            }

            val mediaItem = MediaItem.Builder()
                .setUri(sourceUrl)
                .setMimeType(MimeTypes.APPLICATION_M3U8)
                .setSubtitleConfigurations(subtitleConfigs)
                .build()

            val hlsMediaSource = HlsMediaSource.Factory(dataSourceFactory)
                .setAllowChunklessPreparation(true)
                .setAllowChunklessPreparation(false)
                .createMediaSource(mediaItem)

            val qualityPref = UserPreferences.getDefaultQuality(context)
            val maxRes = when (qualityPref) {
                UserPreferences.QUALITY_1080 -> 1920 to 1080
                UserPreferences.QUALITY_720 -> 1280 to 720
                UserPreferences.QUALITY_480 -> 854 to 480
                else -> Int.MAX_VALUE to Int.MAX_VALUE
            }
            val seekStepMs = UserPreferences.getSeekDuration(context) * 1000L
            val targetLangCode = when (selectedAudioLang) {
                "hi-IN" -> "hin"
                "en-US" -> "eng"
                else -> "jpn"
            }
            val player = ExoPlayer.Builder(context)
                .setSeekBackIncrementMs(seekStepMs)
                .setSeekForwardIncrementMs(seekStepMs)
                .build().apply {
                trackSelectionParameters = trackSelectionParameters
                    .buildUpon()
                    .setPreferredAudioLanguage(targetLangCode)
                    .setMaxVideoSize(maxRes.first, maxRes.second)
                    .build()
                setMediaSource(hlsMediaSource)
                if (currentInitialSeekMs > 0L) {
                    seekTo(currentInitialSeekMs)
                }
                prepare()
                playWhenReady = true
                addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        isBuffering = playbackState == Player.STATE_BUFFERING
                        if (playbackState == Player.STATE_ENDED) {
                            val durSec = if (this@apply.duration > 0) this@apply.duration / 1000f else 1440f
                            if (!autoAdvanceCancelled && canAdvanceNext) {
                                showAutoAdvanceOverlay = true
                                autoAdvanceCountdown = 5
                            }
                            if (!isHindiSection) {
                                coroutineScope.launch(Dispatchers.IO) {
                                    try {
                                        val historyRepo = com.example.novastreammobile.di.ServiceLocator.watchHistoryRepository
                                        val animeRepo = com.example.novastreammobile.di.ServiceLocator.animeRepository
                                        val existing = historyRepo.getWatchHistory("$animeId-ep$currentEpisode")
                                        historyRepo.updateProgress(
                                            WatchHistoryEntity(
                                                videoId = "$animeId-ep$currentEpisode",
                                                animeId = animeId,
                                                animeTitle = title,
                                                episodeNumber = currentEpisode,
                                                posterUrl = posterUrl ?: existing?.posterUrl,
                                                progressTime = durSec,
                                                duration = durSec,
                                                isWatched = true,
                                                updatedAt = System.currentTimeMillis()
                                            )
                                        )
                                        val existingAnime = animeRepo.getAnime(animeId)
                                        if (existingAnime != null) {
                                            val newWatched = maxOf(existingAnime.watchedEpisodes, currentEpisode)
                                            val newStatus = if (existingAnime.totalEpisodes in 1..newWatched) "completed" else "watching"
                                            animeRepo.upsertAnime(
                                                existingAnime.copy(
                                                    watchedEpisodes = newWatched,
                                                    status = newStatus,
                                                    updatedAt = System.currentTimeMillis()
                                                )
                                            )
                                        }
                                    } catch (_: Exception) {}
                                }
                            }
                        }
                    }

                    override fun onTracksChanged(tracks: Tracks) {
                        playerTracks = tracks
                        applyAudioTrackSelection(this@apply, selectedAudioLang)
                    }

                    override fun onIsPlayingChanged(playing: Boolean) {
                        isPlaying = playing
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        errorMessage = "Player error: ${error.message}"
                    }
                })
            }
            exoPlayer = player
            onDispose {
                if (!isHindiSection) {
                    try {
                        val posSec = (player.currentPosition / 1000f).coerceAtLeast(0f)
                        val durSec = if (player.duration > 0) player.duration / 1000f else 1440f
                        val isWatched = durSec > 0 && (posSec / durSec >= 0.80f)
                        coroutineScope.launch(Dispatchers.IO) {
                            try {
                                val historyRepo = com.example.novastreammobile.di.ServiceLocator.watchHistoryRepository
                                val animeRepo = com.example.novastreammobile.di.ServiceLocator.animeRepository
                                val existing = historyRepo.getWatchHistory("$animeId-ep$currentEpisode")
                                val finalWatched = isWatched || (existing?.isWatched == true)
                                historyRepo.updateProgress(
                                    WatchHistoryEntity(
                                        videoId = "$animeId-ep$currentEpisode",
                                        animeId = animeId,
                                        animeTitle = title,
                                        episodeNumber = currentEpisode,
                                        posterUrl = posterUrl ?: existing?.posterUrl,
                                        progressTime = posSec,
                                        duration = durSec,
                                        isWatched = finalWatched,
                                        updatedAt = System.currentTimeMillis()
                                    )
                                )
                                if (finalWatched) {
                                    val existingAnime = animeRepo.getAnime(animeId)
                                    if (existingAnime != null) {
                                        val newWatched = maxOf(existingAnime.watchedEpisodes, currentEpisode)
                                        val newStatus = if (existingAnime.totalEpisodes in 1..newWatched) "completed" else "watching"
                                        animeRepo.upsertAnime(
                                            existingAnime.copy(
                                                watchedEpisodes = newWatched,
                                                status = newStatus,
                                                updatedAt = System.currentTimeMillis()
                                            )
                                        )
                                    }
                                }
                            } catch (_: Exception) {}
                        }
                    } catch (_: Exception) {}
                }
                player.release()
                exoPlayer = null
                playerTracks = null
            }
        } else {
            onDispose {}
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF020203))
    ) {
        when {
            // State 1: Resolving Stream Loader
            isResolving -> {
                CinemaResolvingLoader(
                    title = title,
                    episodeNumber = currentEpisode,
                    statusText = statusText,
                    onBackClick = onBackClick
                )
            }

            // State 2: Error State with Retry & Fallback
            errorMessage != null -> {
                CinemaErrorView(
                    title = title,
                    episode = currentEpisode,
                    errorMessage = errorMessage ?: "Unknown error",
                    onRetry = {
                        errorMessage = null
                        isResolving = true
                        resolveTrigger++
                    },
                    onUseWebFallback = {
                        useWebFallback = true
                        errorMessage = null
                    },
                    onBackClick = onBackClick
                )
            }

            // State 3: Web Fallback Mode
            useWebFallback -> {
                var embedUrl by remember(title, currentEpisode, currentHindiIndex, selectedAudioLang) { mutableStateOf<String?>(null) }
                LaunchedEffect(useWebFallback, title, currentEpisode, currentHindiIndex, selectedAudioLang) {
                    embedUrl = if (isHindiSection && hindiEpisodes != null) {
                        hindiEpisodes.getOrNull(currentHindiIndex)?.episodeUrl
                    } else {
                        AnimeStreamResolver.getWebMirrorUrl(
                            title = title,
                            episodeNumber = currentEpisode,
                            audioLanguage = selectedAudioLang,
                            animeId = animeId,
                            alternativeTitle = alternativeTitle
                        )
                    }
                }
                Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                    if (embedUrl != null) {
                        AndroidView(
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                    settings.javaScriptEnabled = true
                                    settings.domStorageEnabled = true
                                    settings.mediaPlaybackRequiresUserGesture = false
                                    webChromeClient = WebChromeClient()
                                    webViewClient = WebViewClient()
                                    loadUrl(embedUrl!!, mapOf("Referer" to "https://megaplay.buzz/"))
                                }
                            },
                            update = { view ->
                                if (view.url != embedUrl) {
                                    view.loadUrl(embedUrl!!, mapOf("Referer" to "https://megaplay.buzz/"))
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        CircularProgressIndicator(
                            color = CinemaAccent,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }

                    // Top Bar Overlay for Web Fallback Mode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 20.dp)
                            .align(Alignment.TopCenter),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onBackClick,
                            modifier = Modifier
                                .background(Color.Black.copy(alpha = 0.65f), CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White
                            )
                        }

                        Button(
                            onClick = {
                                useWebFallback = false
                                isResolving = true
                                resolveTrigger++
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CinemaAccent),
                            shape = RoundedCornerShape(20.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = Color.White
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Return to Native Player",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            // State 4: Native ExoPlayer Playback
            exoPlayer != null -> {
                Box(modifier = Modifier.fillMaxSize()) {
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                player = exoPlayer
                                layoutParams = FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                useController = true
                                setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                                controllerShowTimeoutMs = 5000
                                setControllerVisibilityListener(PlayerView.ControllerVisibilityListener { visibility ->
                                    if (!isControlsLocked) {
                                        showControls = (visibility == android.view.View.VISIBLE)
                                    }
                                })
                                applySubtitleStyleToView(this)
                                playerViewRef = this
                            }
                        },
                        update = { view ->
                            view.player = exoPlayer
                            applySubtitleStyleToView(view)
                            playerViewRef = view
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    // Lock Shield: Intercepts all touches when screen is locked
                    if (isControlsLocked) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(Unit) {
                                    detectTapGestures(
                                        onTap = { showUnlockPill = true },
                                        onDoubleTap = { showUnlockPill = true }
                                    )
                                }
                        )
                    } else if (!isInPipMode) {
                        // Left Seek Area (Left 35%)
                        Box(
                            modifier = Modifier
                                .fillMaxHeight(0.75f)
                                .fillMaxWidth(0.35f)
                                .align(Alignment.CenterStart)
                                .pointerInput(exoPlayer, seekDuration) {
                                    detectTapGestures(
                                        onTap = {
                                            if (showControls) {
                                                playerViewRef?.hideController()
                                                showControls = false
                                            } else {
                                                playerViewRef?.showController()
                                                showControls = true
                                            }
                                        },
                                        onDoubleTap = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            val stepSec = seekDuration
                                            exoPlayer?.let { player ->
                                                val current = player.currentPosition
                                                val target = (current - stepSec * 1000L).coerceAtLeast(0L)
                                                player.seekTo(target)
                                                leftSeekAccumulated += stepSec
                                                showLeftSeekAnim = true
                                                showRightSeekAnim = false
                                            }
                                        }
                                    )
                                }
                        )

                        // Right Seek Area (Right 35%)
                        Box(
                            modifier = Modifier
                                .fillMaxHeight(0.75f)
                                .fillMaxWidth(0.35f)
                                .align(Alignment.CenterEnd)
                                .pointerInput(exoPlayer, seekDuration) {
                                    detectTapGestures(
                                        onTap = {
                                            if (showControls) {
                                                playerViewRef?.hideController()
                                                showControls = false
                                            } else {
                                                playerViewRef?.showController()
                                                showControls = true
                                            }
                                        },
                                        onDoubleTap = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            val stepSec = seekDuration
                                            exoPlayer?.let { player ->
                                                val current = player.currentPosition
                                                val duration = player.duration.coerceAtLeast(0L)
                                                val target = if (duration > 0) (current + stepSec * 1000L).coerceAtMost(duration) else current + stepSec * 1000L
                                                player.seekTo(target)
                                                rightSeekAccumulated += stepSec
                                                showRightSeekAnim = true
                                                showLeftSeekAnim = false
                                            }
                                        }
                                    )
                                }
                        )
                    }

                    // Left Seek Animated Ripple Indicator (Netflix / YouTube Style)
                    AnimatedVisibility(
                        visible = showLeftSeekAnim,
                        enter = fadeIn() + scaleIn(),
                        exit = fadeOut() + scaleOut(),
                        modifier = Modifier.align(Alignment.CenterStart)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight(0.55f)
                                .fillMaxWidth(0.38f)
                                .clip(RoundedCornerShape(topEnd = 120.dp, bottomEnd = 120.dp))
                                .background(Color.White.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Filled.FastRewind,
                                    contentDescription = "Rewind",
                                    tint = Color.White,
                                    modifier = Modifier.size(38.dp)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "-${leftSeekAccumulated}s",
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp
                                )
                            }
                        }
                    }

                    // Right Seek Animated Ripple Indicator
                    AnimatedVisibility(
                        visible = showRightSeekAnim,
                        enter = fadeIn() + scaleIn(),
                        exit = fadeOut() + scaleOut(),
                        modifier = Modifier.align(Alignment.CenterEnd)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight(0.55f)
                                .fillMaxWidth(0.38f)
                                .clip(RoundedCornerShape(topStart = 120.dp, bottomStart = 120.dp))
                                .background(Color.White.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Filled.FastForward,
                                    contentDescription = "Fast Forward",
                                    tint = Color.White,
                                    modifier = Modifier.size(38.dp)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "+${rightSeekAccumulated}s",
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp
                                )
                            }
                        }
                    }

                    // Buffering indicator
                    if (isBuffering) {
                        CircularProgressIndicator(
                            color = CinemaAccent,
                            strokeWidth = 3.dp,
                            modifier = Modifier
                                .size(54.dp)
                                .align(Alignment.Center)
                        )
                    }
                }
            }
        }

        // Overlay: Top Bar (Accessible when controls visible)
        AnimatedVisibility(
            visible = showControls && !isControlsLocked && !isResolving && errorMessage == null && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.85f),
                                Color.Transparent
                            )
                        )
                    )
                    .then(if (!isFullscreen) Modifier.statusBarsPadding() else Modifier.padding(top = 16.dp))
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                if (isFullscreen) {
                    // Fullscreen Landscape: Spacious Single-Row Top Bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Left: Back & Title
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            IconButton(
                                onClick = { setFullscreenMode(false) },
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x990E0F17))
                                    .border(1.dp, CinemaBorder, CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = Color.White
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column {
                                Text(
                                    text = title,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "Episode $currentEpisode",
                                        color = CinemaAccent,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "• " + when (selectedAudioLang) {
                                            "hi-IN" -> "Hindi"
                                            "en-US" -> "Dub"
                                            else -> "Sub"
                                        },
                                        color = Color.White.copy(alpha = 0.6f),
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(16.dp))

                        // Right: Actions
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // PiP Mode Button
                            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                                IconButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        val act = activity ?: (context as? android.app.Activity)
                                        val params = android.app.PictureInPictureParams.Builder()
                                            .setAspectRatio(android.util.Rational(16, 9))
                                            .build()
                                        act?.enterPictureInPictureMode(params)
                                    },
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xCC0E0F17))
                                        .border(1.dp, CinemaBorder, CircleShape)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PictureInPictureAlt,
                                        contentDescription = "PiP Mode",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            // Controls Lock Button
                            IconButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    isControlsLocked = true
                                    showControls = false
                                    playerViewRef?.hideController()
                                    Toast.makeText(context, "Controls Locked", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xCC0E0F17))
                                    .border(1.dp, CinemaBorder, CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LockOpen,
                                    contentDescription = "Lock Controls",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            // Playback Speed Selector Button
                            Surface(
                                onClick = { showSpeedSheet = true },
                                shape = RoundedCornerShape(20.dp),
                                color = Color(0xCC0E0F17),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (playbackSpeed != 1.0f) CinemaAccent else CinemaBorder
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Speed,
                                        contentDescription = "Speed",
                                        tint = if (playbackSpeed != 1.0f) CinemaAccent else Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (playbackSpeed == 1.0f) "1x" else "${playbackSpeed}x",
                                        fontSize = 11.sp,
                                        color = if (playbackSpeed != 1.0f) CinemaAccent else Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            // Sub/Dub & CC Button
                            IconButton(
                                onClick = { showTrackSettingsSheet = true },
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xCC0E0F17))
                                    .border(1.dp, CinemaBorder, CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ClosedCaption,
                                    contentDescription = "Audio & Subtitles",
                                    tint = if (selectedSubtitleTrackUrl != null) CinemaAccent else Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            // Exit Fullscreen Button
                            IconButton(
                                onClick = { setFullscreenMode(false) },
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xCC0E0F17))
                                    .border(1.dp, CinemaBorder, CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.FullscreenExit,
                                    contentDescription = "Exit Fullscreen",
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }

                            // Quality / Offline Badge
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = Color(0xCC0E0F17),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (isOfflineMode) Color(0xFF10B981).copy(alpha = 0.6f) else CinemaAccent.copy(alpha = 0.5f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(if (isOfflineMode) Color(0xFF10B981) else Color(0xFF22C55E))
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isOfflineMode) "Offline" else if (useWebFallback) "Mirror" else if (qualityPref == UserPreferences.QUALITY_720) "720p" else if (qualityPref == UserPreferences.QUALITY_480) "480p" else "1080p",
                                        fontSize = 11.sp,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // Portrait Mode: Clean 2-Row Top Bar with full title space!
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Row 1: Back + Full Title + Fullscreen Toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { onBackClick() },
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x990E0F17))
                                    .border(1.dp, CinemaBorder, CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = Color.White
                                )
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "Episode $currentEpisode",
                                        color = CinemaAccent,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "• " + when (selectedAudioLang) {
                                            "hi-IN" -> "Hindi"
                                            "en-US" -> "Dub"
                                            else -> "Sub"
                                        },
                                        color = Color.White.copy(alpha = 0.6f),
                                        fontSize = 11.sp
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            IconButton(
                                onClick = { setFullscreenMode(true) },
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xCC0E0F17))
                                    .border(1.dp, CinemaBorder, CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Fullscreen,
                                    contentDescription = "Enter Fullscreen",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        // Row 2: Secondary Controls Pill Bar (Lock, Speed, CC, Quality)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // PiP Mode Pill
                            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                                Surface(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        val act = activity ?: (context as? android.app.Activity)
                                        val params = android.app.PictureInPictureParams.Builder()
                                            .setAspectRatio(android.util.Rational(16, 9))
                                            .build()
                                        act?.enterPictureInPictureMode(params)
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color(0xCC0E0F17),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, CinemaBorder)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.PictureInPictureAlt,
                                            contentDescription = "PiP",
                                            tint = Color.White,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("PiP", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Medium)
                                    }
                                }
                            }

                            // Lock Pill
                            Surface(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    isControlsLocked = true
                                    showControls = false
                                    playerViewRef?.hideController()
                                    Toast.makeText(context, "Controls Locked", Toast.LENGTH_SHORT).show()
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xCC0E0F17),
                                border = androidx.compose.foundation.BorderStroke(1.dp, CinemaBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.LockOpen,
                                        contentDescription = "Lock",
                                        tint = Color.White,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Lock", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Medium)
                                }
                            }

                            // Speed Selector Pill
                            Surface(
                                onClick = { showSpeedSheet = true },
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xCC0E0F17),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (playbackSpeed != 1.0f) CinemaAccent else CinemaBorder
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Speed,
                                        contentDescription = "Speed",
                                        tint = if (playbackSpeed != 1.0f) CinemaAccent else Color.White,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (playbackSpeed == 1.0f) "1x" else "${playbackSpeed}x",
                                        fontSize = 11.sp,
                                        color = if (playbackSpeed != 1.0f) CinemaAccent else Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            // CC / Sub & Dub Pill
                            Surface(
                                onClick = { showTrackSettingsSheet = true },
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xCC0E0F17),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (selectedSubtitleTrackUrl != null) CinemaAccent else CinemaBorder
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ClosedCaption,
                                        contentDescription = "Audio & Subs",
                                        tint = if (selectedSubtitleTrackUrl != null) CinemaAccent else Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Audio/Subs", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Medium)
                                }
                            }

                            Spacer(modifier = Modifier.weight(1f))

                            // Quality Badge Pill
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xCC0E0F17),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (isOfflineMode) Color(0xFF10B981).copy(alpha = 0.6f) else CinemaAccent.copy(alpha = 0.5f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(if (isOfflineMode) Color(0xFF10B981) else Color(0xFF22C55E))
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = if (isOfflineMode) "Offline" else if (useWebFallback) "Mirror" else if (qualityPref == UserPreferences.QUALITY_720) "720p" else if (qualityPref == UserPreferences.QUALITY_480) "480p" else "1080p",
                                        fontSize = 11.sp,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Floating "Skip Intro (+85s)" pill button
        AnimatedVisibility(
            visible = autoSkipIntro && playbackPosMs in 2000L..100000L && exoPlayer != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = if (isFullscreen) 85.dp else 120.dp)
        ) {
            Button(
                onClick = {
                    exoPlayer?.let { player ->
                        player.seekTo(player.currentPosition + 85_000L)
                        Toast.makeText(context, "Skipped intro (+85s)", Toast.LENGTH_SHORT).show()
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xDD0E0F17)
                ),
                shape = RoundedCornerShape(20.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, CinemaAccent),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.FastForward,
                        contentDescription = "Skip Intro",
                        tint = CinemaAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Skip Intro",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "+85s",
                        fontSize = 10.sp,
                        color = CinemaAccent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Overlay: Bottom Episode Bar
        AnimatedVisibility(
            visible = showControls && !isControlsLocked && !isResolving && errorMessage == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.9f)
                            )
                        )
                    )
                    .then(if (!isFullscreen) Modifier.navigationBarsPadding() else Modifier.padding(bottom = 12.dp))
                    .padding(bottom = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(28.dp))
                        .background(Color(0xEE0E0F17))
                        .border(1.dp, CinemaBorder, RoundedCornerShape(28.dp))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "◀ Prev Ep",
                        color = if (currentEpisode > 1) Color.White else Color.White.copy(alpha = 0.3f),
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        modifier = Modifier.bounceClick(enabled = currentEpisode > 1) {
                            currentEpisode -= 1
                        }
                    )

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = CinemaAccent.copy(alpha = 0.2f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, CinemaAccent)
                    ) {
                        Text(
                            text = "EP $currentEpisode",
                            color = CinemaAccent,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }

                    Text(
                        text = "Next Ep ▶",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        modifier = Modifier.bounceClick {
                            currentEpisode += 1
                        }
                    )
                }
            }
        }

        // Floating Screen Lock / Unlock Pill
        AnimatedVisibility(
            visible = isControlsLocked && !isInPipMode,
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut(),
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(16.dp)
        ) {
            Surface(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    isControlsLocked = false
                    showControls = true
                    playerViewRef?.showController()
                    Toast.makeText(context, "Controls Unlocked", Toast.LENGTH_SHORT).show()
                },
                shape = RoundedCornerShape(22.dp),
                color = Color(0xEE0E0F17),
                border = androidx.compose.foundation.BorderStroke(1.5.dp, CinemaAccent)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "Unlock Controls",
                        tint = CinemaAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Locked",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "• Tap to Unlock",
                        color = CinemaAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Episode Completion Auto-Advance Overlay
        AnimatedVisibility(
            visible = showAutoAdvanceOverlay && !isControlsLocked && !isInPipMode,
            enter = fadeIn() + scaleIn(initialScale = 0.9f),
            exit = fadeOut() + scaleOut(targetScale = 0.9f),
            modifier = Modifier
                .align(Alignment.Center)
                .padding(24.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xEE0E101A))
                    .border(1.dp, CinemaBorder, RoundedCornerShape(24.dp))
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = CinemaAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Episode $currentEpisode Completed",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = Color.White
                        )
                    }

                    Text(
                        text = "Next episode starting in ${autoAdvanceCountdown}s",
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center
                    )

                    LinearProgressIndicator(
                        progress = { (autoAdvanceCountdown / 5f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth(0.85f)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp)),
                        color = CinemaAccent,
                        trackColor = Color.White.copy(alpha = 0.15f)
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val playNextInteraction = remember { MutableInteractionSource() }
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showAutoAdvanceOverlay = false
                                advanceToNextEpisode()
                            },
                            interactionSource = playNextInteraction,
                            modifier = Modifier.bounceScale(playNextInteraction),
                            colors = ButtonDefaults.buttonColors(containerColor = CinemaAccent),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.SkipNext,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Play Next Now",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = Color.White
                                )
                            }
                        }

                        val replayInteraction = remember { MutableInteractionSource() }
                        OutlinedButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showAutoAdvanceOverlay = false
                                autoAdvanceCancelled = true
                                exoPlayer?.seekTo(0L)
                                exoPlayer?.play()
                            },
                            interactionSource = replayInteraction,
                            modifier = Modifier.bounceScale(replayInteraction),
                            shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.Replay,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Replay",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    color = Color.White
                                )
                            }
                        }

                        TextButton(
                            onClick = {
                                showAutoAdvanceOverlay = false
                                autoAdvanceCancelled = true
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "Cancel",
                                fontSize = 12.sp,
                                color = Color.White.copy(alpha = 0.6f)
                            )
                        }
                    }
                }
            }
        }

        // Floating "Next Episode ▶" Quick Button (appears near end of episode)
        val isNearEpisodeEnd = remember(playbackPosMs, exoPlayer?.duration) {
            val dur = exoPlayer?.duration ?: 0L
            dur > 30_000L && playbackPosMs > 0 && (dur - playbackPosMs) in 1L..90_000L
        }

        AnimatedVisibility(
            visible = isNearEpisodeEnd && !isControlsLocked && canAdvanceNext,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = if (isFullscreen) 85.dp else 120.dp)
        ) {
            val nearEndNextInteraction = remember { MutableInteractionSource() }
            Button(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    advanceToNextEpisode()
                },
                interactionSource = nearEndNextInteraction,
                modifier = Modifier.bounceScale(nearEndNextInteraction),
                colors = ButtonDefaults.buttonColors(containerColor = CinemaAccent),
                shape = RoundedCornerShape(20.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val nextEpNum = if (isHindiSection && hindiEpisodes != null) {
                        hindiEpisodes.getOrNull(currentHindiIndex + 1)?.number ?: (currentEpisode + 1)
                    } else {
                        currentEpisode + 1
                    }
                    Text(
                        text = "Next Ep ($nextEpNum)",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Filled.SkipNext,
                        contentDescription = "Next Episode",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Modal Bottom Sheet: Playback Speed Selector
        if (showSpeedSheet) {
            val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
            ModalBottomSheet(
                onDismissRequest = { showSpeedSheet = false },
                containerColor = Color(0xFF0E0F17),
                tonalElevation = 0.dp,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                dragHandle = {
                    Box(
                        modifier = Modifier
                            .padding(vertical = 12.dp)
                            .size(width = 36.dp, height = 4.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.2f))
                    )
                }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .padding(bottom = 36.dp)
                ) {
                    Text(
                        text = "Playback Speed",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    speeds.forEach { spd ->
                        val isSelected = playbackSpeed == spd
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .bounceClick {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    playbackSpeed = spd
                                    exoPlayer?.setPlaybackSpeed(spd)
                                    showSpeedSheet = false
                                    Toast.makeText(context, "Playback speed: ${spd}x", Toast.LENGTH_SHORT).show()
                                }
                                .background(if (isSelected) CinemaAccent.copy(alpha = 0.15f) else Color.Transparent)
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (spd == 1.0f) "1.0x (Normal)" else "${spd}x",
                                color = if (isSelected) CinemaAccent else Color.White,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 15.sp
                            )
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = CinemaAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom Sheet: Audio & Subtitle Switcher
        // Bottom Sheet: Audio & Subtitle Studio
        if (showTrackSettingsSheet) {
            ModalBottomSheet(
                onDismissRequest = { showTrackSettingsSheet = false },
                containerColor = Color(0xFF0E0F17),
                tonalElevation = 0.dp,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                dragHandle = {
                    Box(
                        modifier = Modifier
                            .padding(vertical = 12.dp)
                            .size(width = 36.dp, height = 4.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.2f))
                    )
                }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 36.dp)
                ) {
                    // Header Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Audio & Subtitle Studio",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        IconButton(
                            onClick = { showTrackSettingsSheet = false },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close",
                                tint = Color.White.copy(alpha = 0.7f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Tab Segmented Selector
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF161822))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        // Audio Tab
                        val isAudioTab = trackSheetTab == 0
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    trackSheetTab = 0
                                },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isAudioTab) CinemaAccent else Color.Transparent
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Audiotrack,
                                    contentDescription = null,
                                    tint = if (isAudioTab) Color.White else Color.White.copy(alpha = 0.6f),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Audio Tracks",
                                    fontWeight = if (isAudioTab) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 13.sp,
                                    color = if (isAudioTab) Color.White else Color.White.copy(alpha = 0.6f)
                                )
                            }
                        }

                        // Subtitles Tab
                        val isSubTab = trackSheetTab == 1
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    trackSheetTab = 1
                                },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSubTab) CinemaAccent else Color.Transparent
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Subtitles,
                                    contentDescription = null,
                                    tint = if (isSubTab) Color.White else Color.White.copy(alpha = 0.6f),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Subtitles & Style",
                                    fontWeight = if (isSubTab) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 13.sp,
                                    color = if (isSubTab) Color.White else Color.White.copy(alpha = 0.6f)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    if (trackSheetTab == 0) {
                        // --- TAB 0: AUDIO TRACKS ---
                        if (!isHindiSection) {
                            Text(
                                text = "AUDIO STREAM SOURCE",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = CinemaAccent,
                                letterSpacing = 1.sp
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                // Japanese Sub Chip
                                val isSubSelected = selectedAudioLang == "ja-JP"
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            if (selectedAudioLang != "ja-JP") {
                                                selectedAudioLang = "ja-JP"
                                                val switched = applyAudioTrackSelection(exoPlayer, "ja-JP")
                                                if (switched) {
                                                    Toast.makeText(context, "Switched to Japanese Original", Toast.LENGTH_SHORT).show()
                                                } else if (!isOfflineMode) {
                                                    resolveTrigger++
                                                }
                                            }
                                        },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isSubSelected) CinemaAccent.copy(alpha = 0.2f) else Color(0x661A1C28),
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        if (isSubSelected) CinemaAccent else CinemaBorder
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("🇯🇵", fontSize = 20.sp)
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text(
                                                text = "Japanese",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                color = Color.White
                                            )
                                            Text(
                                                text = "Original Sub",
                                                fontSize = 11.sp,
                                                color = if (isSubSelected) CinemaAccent else Color.White.copy(alpha = 0.5f)
                                            )
                                        }
                                    }
                                }

                                // English Dub Chip
                                val isDubSelected = selectedAudioLang == "en-US"
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            if (selectedAudioLang != "en-US") {
                                                selectedAudioLang = "en-US"
                                                val switched = applyAudioTrackSelection(exoPlayer, "en-US")
                                                if (switched) {
                                                    Toast.makeText(context, "Switched to English Dub", Toast.LENGTH_SHORT).show()
                                                } else {
                                                    if (isOfflineMode) {
                                                        Toast.makeText(context, "Offline file is Japanese only. Switching to online Dub...", Toast.LENGTH_SHORT).show()
                                                        isOfflineMode = false
                                                        activeLocalFilePath = null
                                                        resolveTrigger++
                                                    } else {
                                                        Toast.makeText(context, "Resolving English Dub stream...", Toast.LENGTH_SHORT).show()
                                                        resolveTrigger++
                                                    }
                                                }
                                            } else {
                                                val switched = applyAudioTrackSelection(exoPlayer, "en-US")
                                                if (!switched && resolvedStream?.isFallback == true) {
                                                    Toast.makeText(context, "Dub unavailable on primary server. Use Web Mirror below.", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isDubSelected) CinemaAccent.copy(alpha = 0.2f) else Color(0x661A1C28),
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        if (isDubSelected) CinemaAccent else CinemaBorder
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("🇺🇸", fontSize = 20.sp)
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text(
                                                text = "English",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                color = Color.White
                                            )
                                            Text(
                                                text = "English Dub",
                                                fontSize = 11.sp,
                                                color = if (isDubSelected) CinemaAccent else Color.White.copy(alpha = 0.5f)
                                            )
                                        }
                                    }
                                }
                            }

                            // Notice when Dub is unavailable on primary server
                            if (resolvedStream?.isFallback == true || (resolvedStream?.audioLanguage == "ja-JP" && selectedAudioLang != "en-US")) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFF261D15),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFF9800).copy(alpha = 0.4f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.Info,
                                                contentDescription = null,
                                                tint = Color(0xFFFFB74D),
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "English Dub Source Notice",
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 12.sp,
                                                color = Color(0xFFFFB74D)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "Primary server does not host a native Dub stream for this title. You can watch the dubbed version via the Web Mirror player.",
                                            fontSize = 11.sp,
                                            color = Color.White.copy(alpha = 0.75f),
                                            lineHeight = 15.sp
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Button(
                                            onClick = {
                                                showTrackSettingsSheet = false
                                                useWebFallback = true
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE65100)),
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            modifier = Modifier.align(Alignment.End)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Language,
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp),
                                                tint = Color.White
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "Switch to Web Mirror (Dub)",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        }

                        // In-Stream Audio Tracks detected by ExoPlayer
                        val allAudioTracks = remember(playerTracks) {
                            val list = mutableListOf<Triple<androidx.media3.common.TrackGroup, Int, String>>()
                            playerTracks?.groups?.forEach { group ->
                                if (group.type == C.TRACK_TYPE_AUDIO) {
                                    for (i in 0 until group.length) {
                                        val f = group.getTrackFormat(i)
                                        val lang = f.language?.uppercase() ?: ""
                                        val langFlag = when {
                                            lang == "HIN" || lang == "HI" || f.label?.contains("hindi", ignoreCase = true) == true -> "🇮🇳 "
                                            lang in setOf("TAM", "TEL", "MAL", "BEN", "MAR", "KAN") -> "🇮🇳 "
                                            lang == "ENG" || lang == "EN" || f.label?.contains("english", ignoreCase = true) == true -> "🇺🇸 "
                                            lang == "JPN" || lang == "JA" || f.label?.contains("japanese", ignoreCase = true) == true -> "🇯🇵 "
                                            else -> "🎵 "
                                        }
                                        val cleanTitle = when {
                                            lang == "HIN" || lang == "HI" || f.label?.contains("hindi", ignoreCase = true) == true -> "Hindi"
                                            lang == "ENG" || lang == "EN" || f.label?.contains("english", ignoreCase = true) == true -> "English"
                                            lang == "JPN" || lang == "JA" || f.label?.contains("japanese", ignoreCase = true) == true -> "Japanese"
                                            !f.label.isNullOrBlank() -> f.label!!
                                            lang.isNotBlank() -> "Track ($lang)"
                                            else -> "Audio Track ${i + 1}"
                                        }
                                        val details = buildString {
                                            append(langFlag)
                                            append(cleanTitle)
                                            if (f.channelCount > 0) {
                                                append(" • ")
                                                append(if (f.channelCount == 6) "5.1 Surround" else "${f.channelCount}.0 Stereo")
                                            }
                                            if (f.sampleRate > 0) {
                                                append(" • ")
                                                append("${f.sampleRate / 1000}kHz")
                                            }
                                        }
                                        list.add(Triple(group.mediaTrackGroup, i, details))
                                    }
                                }
                            }
                            list
                        }

                        if (allAudioTracks.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(18.dp))
                            Text(
                                text = "IN-STREAM AUDIO TRACKS (${allAudioTracks.size})",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = CinemaAccent,
                                letterSpacing = 1.sp
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            LazyColumn(
                                modifier = Modifier.fillMaxWidth().heightIn(max = 180.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                items(allAudioTracks) { (mediaTrackGroup, idx, label) ->
                                    val isSelected = playerTracks?.groups
                                        ?.firstOrNull { it.mediaTrackGroup == mediaTrackGroup }
                                        ?.isTrackSelected(idx) == true
                                    TrackOptionRow(
                                        label = label,
                                        isSelected = isSelected,
                                        onClick = {
                                            exoPlayer?.trackSelectionParameters = exoPlayer?.trackSelectionParameters
                                                ?.buildUpon()
                                                ?.setOverrideForType(TrackSelectionOverride(mediaTrackGroup, idx))
                                                ?.build() ?: return@TrackOptionRow
                                            Toast.makeText(context, "Audio switched to $label", Toast.LENGTH_SHORT).show()
                                        }
                                    )
                                }
                            }
                        }
                    } else {
                        // --- TAB 1: SUBTITLES & STYLING ---
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            // Subtitle Track Selection
                            item {
                                val subtitleList = resolvedStream?.subtitles ?: emptyList()
                                Text(
                                    text = "SELECT SUBTITLE TRACK (${if (subtitleList.isEmpty()) "NONE AVAILABLE" else "${subtitleList.size} TRACKS"})",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CinemaAccent,
                                    letterSpacing = 1.sp
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                TrackOptionRow(
                                    label = "Off (Subtitles Disabled)",
                                    isSelected = selectedSubtitleTrackUrl == null,
                                    onClick = {
                                        selectedSubtitleTrackUrl = null
                                        exoPlayer?.trackSelectionParameters = exoPlayer?.trackSelectionParameters
                                            ?.buildUpon()
                                            ?.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                                            ?.build() ?: return@TrackOptionRow
                                    }
                                )
                                subtitleList.forEach { track ->
                                    val isSelected = selectedSubtitleTrackUrl == track.url ||
                                        (selectedSubtitleTrackUrl == "default" && track.lang.contains("English", ignoreCase = true))
                                    TrackOptionRow(
                                        label = track.lang,
                                        isSelected = isSelected,
                                        onClick = {
                                            selectedSubtitleTrackUrl = track.url
                                            exoPlayer?.trackSelectionParameters = exoPlayer?.trackSelectionParameters
                                                ?.buildUpon()
                                                ?.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                                ?.setPreferredTextLanguage(track.lang)
                                                ?.build() ?: return@TrackOptionRow
                                        }
                                    )
                                }
                            }

                            // Live Subtitle Preview Box
                            item {
                                Text(
                                    text = "LIVE SUBTITLE PREVIEW",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CinemaAccent,
                                    letterSpacing = 1.sp
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                SubtitlePreviewBox(
                                    fontSizeSp = subtitleFontSize,
                                    textColorKey = subtitleTextColor,
                                    bgStyleKey = subtitleBgStyle,
                                    edgeStyleKey = subtitleEdgeStyle
                                )
                            }

                            // Font Size Controls
                            item {
                                Text(
                                    text = "FONT SIZE",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White.copy(alpha = 0.8f)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val sizes = listOf(
                                        "Small" to UserPreferences.SUBTITLE_SIZE_SMALL,
                                        "Medium" to UserPreferences.SUBTITLE_SIZE_MEDIUM,
                                        "Large" to UserPreferences.SUBTITLE_SIZE_LARGE,
                                        "X-Large" to UserPreferences.SUBTITLE_SIZE_XLARGE
                                    )
                                    sizes.forEach { (label, sz) ->
                                        val isSelected = subtitleFontSize == sz
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    subtitleFontSize = sz
                                                    UserPreferences.setSubtitleFontSize(context, sz)
                                                    applySubtitleStyleToView(playerViewRef)
                                                },
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (isSelected) CinemaAccent.copy(alpha = 0.25f) else Color(0x661A1C28),
                                            border = androidx.compose.foundation.BorderStroke(
                                                1.dp,
                                                if (isSelected) CinemaAccent else CinemaBorder
                                            )
                                        ) {
                                            Text(
                                                text = label,
                                                fontSize = 11.5.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                color = if (isSelected) CinemaAccent else Color.White.copy(alpha = 0.7f),
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.padding(vertical = 8.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // Text Color Controls
                            item {
                                Text(
                                    text = "TEXT COLOR",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White.copy(alpha = 0.8f)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val colors = listOf(
                                        Triple("White", UserPreferences.SUBTITLE_COLOR_WHITE, Color.White),
                                        Triple("Gold", UserPreferences.SUBTITLE_COLOR_YELLOW, Color(0xFFFFE600)),
                                        Triple("Cyan", UserPreferences.SUBTITLE_COLOR_CYAN, Color(0xFF00E5FF)),
                                        Triple("Emerald", UserPreferences.SUBTITLE_COLOR_GREEN, Color(0xFF10B981))
                                    )
                                    colors.forEach { (label, key, swatchColor) ->
                                        val isSelected = subtitleTextColor == key
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    subtitleTextColor = key
                                                    UserPreferences.setSubtitleTextColor(context, key)
                                                    applySubtitleStyleToView(playerViewRef)
                                                },
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (isSelected) CinemaAccent.copy(alpha = 0.25f) else Color(0x661A1C28),
                                            border = androidx.compose.foundation.BorderStroke(
                                                1.dp,
                                                if (isSelected) CinemaAccent else CinemaBorder
                                            )
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.Center
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(10.dp)
                                                        .clip(CircleShape)
                                                        .background(swatchColor)
                                                )
                                                Spacer(modifier = Modifier.width(5.dp))
                                                Text(
                                                    text = label,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (isSelected) CinemaAccent else Color.White.copy(alpha = 0.7f)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Background Style Controls
                            item {
                                Text(
                                    text = "BACKGROUND STYLE",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White.copy(alpha = 0.8f)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val bgStyles = listOf(
                                        "None" to UserPreferences.SUBTITLE_BG_NONE,
                                        "50% Black" to UserPreferences.SUBTITLE_BG_SEMI,
                                        "Solid Black" to UserPreferences.SUBTITLE_BG_SOLID
                                    )
                                    bgStyles.forEach { (label, key) ->
                                        val isSelected = subtitleBgStyle == key
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    subtitleBgStyle = key
                                                    UserPreferences.setSubtitleBgStyle(context, key)
                                                    applySubtitleStyleToView(playerViewRef)
                                                },
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (isSelected) CinemaAccent.copy(alpha = 0.25f) else Color(0x661A1C28),
                                            border = androidx.compose.foundation.BorderStroke(
                                                1.dp,
                                                if (isSelected) CinemaAccent else CinemaBorder
                                            )
                                        ) {
                                            Text(
                                                text = label,
                                                fontSize = 11.5.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                color = if (isSelected) CinemaAccent else Color.White.copy(alpha = 0.7f),
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.padding(vertical = 8.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // Edge Effect Controls
                            item {
                                Text(
                                    text = "OUTLINE / EDGE STYLE",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White.copy(alpha = 0.8f)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val edgeStyles = listOf(
                                        "Outline" to UserPreferences.SUBTITLE_EDGE_OUTLINE,
                                        "Shadow" to UserPreferences.SUBTITLE_EDGE_SHADOW,
                                        "None" to UserPreferences.SUBTITLE_EDGE_NONE
                                    )
                                    edgeStyles.forEach { (label, key) ->
                                        val isSelected = subtitleEdgeStyle == key
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    subtitleEdgeStyle = key
                                                    UserPreferences.setSubtitleEdgeStyle(context, key)
                                                    applySubtitleStyleToView(playerViewRef)
                                                },
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (isSelected) CinemaAccent.copy(alpha = 0.25f) else Color(0x661A1C28),
                                            border = androidx.compose.foundation.BorderStroke(
                                                1.dp,
                                                if (isSelected) CinemaAccent else CinemaBorder
                                            )
                                        ) {
                                            Text(
                                                text = label,
                                                fontSize = 11.5.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                color = if (isSelected) CinemaAccent else Color.White.copy(alpha = 0.7f),
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.padding(vertical = 8.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackOptionRow(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .background(if (isSelected) CinemaAccent.copy(alpha = 0.15f) else Color.Transparent)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = if (isSelected) Color.White else Color.White.copy(alpha = 0.7f),
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            fontSize = 14.sp
        )
        if (isSelected) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = CinemaAccent,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun CinemaResolvingLoader(
    title: String,
    episodeNumber: Int,
    statusText: String,
    onBackClick: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val scale by infiniteTransition.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = EaseInOutCubic),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF020203))
    ) {
        IconButton(
            onClick = onBackClick,
            modifier = Modifier
                .statusBarsPadding()
                .padding(16.dp)
                .size(42.dp)
                .clip(CircleShape)
                .background(Color(0x990E0F17))
                .border(1.dp, CinemaBorder, CircleShape)
                .align(Alignment.TopStart)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = Color.White
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(90.dp)
                    .scale(scale)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                CinemaAccent.copy(alpha = 0.35f),
                                Color.Transparent
                            )
                        )
                    )
                    .border(2.dp, CinemaAccent.copy(alpha = 0.8f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = CinemaAccent,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(50.dp)
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            Text(
                text = title,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                textAlign = TextAlign.Center,
                maxLines = 2
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Connecting Episode $episodeNumber",
                color = CinemaAccent,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = statusText,
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun CinemaErrorView(
    title: String,
    episode: Int,
    errorMessage: String,
    onRetry: () -> Unit,
    onUseWebFallback: () -> Unit,
    onBackClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF020203))
    ) {
        IconButton(
            onClick = onBackClick,
            modifier = Modifier
                .statusBarsPadding()
                .padding(16.dp)
                .size(42.dp)
                .clip(CircleShape)
                .background(Color(0x990E0F17))
                .border(1.dp, CinemaBorder, CircleShape)
                .align(Alignment.TopStart)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = Color.White
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = CircleShape,
                color = Color(0x33EF4444),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFEF4444)),
                modifier = Modifier.size(64.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = null,
                        tint = Color(0xFFEF4444),
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Stream Connection Issue",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = errorMessage,
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(24.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(containerColor = CinemaAccent),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Text("Retry Stream", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onUseWebFallback,
                    shape = RoundedCornerShape(20.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, CinemaBorder)
                ) {
                    Text("Try Web Mirror", color = Color.White)
                }
            }
        }
    }
}
