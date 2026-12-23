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
import android.content.res.Configuration
import android.media.AudioManager
import android.net.Uri
import android.provider.Settings
import android.view.ViewGroup
import android.view.WindowManager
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
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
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
import androidx.compose.ui.platform.LocalConfiguration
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
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.media3.ui.CaptionStyleCompat
import android.widget.Toast
import com.example.novastreammobile.data.download.EpisodeDownloadManager
import com.example.novastreammobile.data.hindi.HindiAnimeRepository
import com.example.novastreammobile.data.hindi.HindiEpisode
import com.example.novastreammobile.data.local.AppDatabase
import com.example.novastreammobile.data.local.UserPreferences
import com.example.novastreammobile.data.local.WatchHistoryEntity
import com.example.novastreammobile.data.scraper.AniSkipClient
import com.example.novastreammobile.data.scraper.AnimeStreamResolver
import com.example.novastreammobile.data.scraper.ResolvedStream
import com.example.novastreammobile.data.scraper.SkipTimes
import com.example.novastreammobile.data.scraper.SubtitleTrack
import com.example.novastreammobile.data.sync.AppDiagnosticsLog
import com.example.novastreammobile.theme.NovaTheme
import com.example.novastreammobile.theme.CinemaBorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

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

private fun subtitleMimeTypeForUrl(url: String): String {
    val cleanPath = url.substringBefore('?').substringBefore('#').lowercase()
    return when {
        cleanPath.endsWith(".srt") -> MimeTypes.APPLICATION_SUBRIP
        cleanPath.endsWith(".ass") || cleanPath.endsWith(".ssa") -> MimeTypes.TEXT_SSA
        else -> MimeTypes.TEXT_VTT
    }
}

private fun normalizeSubtitleLangCode(labelOrCode: String): String {
    val lower = labelOrCode.trim().lowercase()
    return when {
        lower == "en" || lower == "eng" || lower.contains("english") -> "en"
        lower == "es" || lower == "spa" || lower.contains("spanish") || lower.contains("español") -> "es"
        lower == "fr" || lower == "fre" || lower == "fra" || lower.contains("french") || lower.contains("français") -> "fr"
        lower == "de" || lower == "ger" || lower == "deu" || lower.contains("german") || lower.contains("deutsch") -> "de"
        lower == "pt" || lower == "por" || lower.contains("portuguese") || lower.contains("português") -> "pt"
        lower == "th" || lower == "tha" || lower.contains("thai") -> "th"
        lower == "vi" || lower == "vie" || lower.contains("vietnamese") || lower.contains("tiếng việt") -> "vi"
        lower == "id" || lower == "ind" || lower.contains("indonesian") || lower.contains("bahasa") -> "id"
        lower == "hi" || lower == "hin" || lower.contains("hindi") -> "hi"
        lower == "ja" || lower == "jpn" || lower.contains("japanese") -> "ja"
        lower.length in 2..3 && lower.all { it.isLetter() } -> lower
        else -> "en"
    }
}

private fun applySubtitleTrackSelection(
    player: Player?,
    selectedSubtitleUrl: String?,
    subtitles: List<SubtitleTrack>
): Boolean {
    if (player == null) return false

    if (selectedSubtitleUrl == null) {
        if (!player.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT)) {
            player.trackSelectionParameters = player.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                .build()
        }
        return true
    }

    val desiredSub = if (selectedSubtitleUrl == "default") {
        subtitles.firstOrNull {
            it.lang.contains("english", ignoreCase = true) ||
                it.lang.equals("en", ignoreCase = true) ||
                it.lang.equals("eng", ignoreCase = true)
        } ?: subtitles.firstOrNull()
    } else {
        subtitles.firstOrNull { it.url == selectedSubtitleUrl }
    }

    val desiredCode = normalizeSubtitleLangCode(desiredSub?.lang ?: "en")
    val desiredLabel = desiredSub?.lang ?: "English"

    val textGroups = player.currentTracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
    var bestMatch: Pair<androidx.media3.common.TrackGroup, Int>? = null
    var firstFallback: Pair<androidx.media3.common.TrackGroup, Int>? = null

    for (group in textGroups) {
        val mediaGroup = group.mediaTrackGroup
        for (i in 0 until group.length) {
            if (!group.isTrackSupported(i)) continue
            if (firstFallback == null) firstFallback = mediaGroup to i

            val format = group.getTrackFormat(i)
            val fId = format.id ?: ""
            val fLabel = format.label ?: ""
            val fLang = format.language ?: ""

            val exactIdMatch = desiredSub != null && fId == desiredSub.url
            val labelMatch = fLabel.equals(desiredLabel, ignoreCase = true)
            val langMatch = normalizeSubtitleLangCode(fLang.ifBlank { fLabel }) == desiredCode ||
                (desiredCode == "en" && (fLang.equals("en", ignoreCase = true) || fLang.equals("eng", ignoreCase = true) || fLabel.contains("english", ignoreCase = true)))

            if (exactIdMatch) {
                bestMatch = mediaGroup to i
                break
            } else if (labelMatch && bestMatch == null) {
                bestMatch = mediaGroup to i
            } else if (langMatch && bestMatch == null) {
                bestMatch = mediaGroup to i
            }
        }
        if (bestMatch != null && desiredSub != null && textGroups.any { g ->
                (0 until g.length).any { idx -> g.mediaTrackGroup == bestMatch!!.first && g.getTrackFormat(idx).id == desiredSub.url }
            }
        ) {
            break
        }
    }

    val chosen = bestMatch ?: firstFallback
    if (chosen != null) {
        val (targetGroup, targetIndex) = chosen
        val alreadySelected = textGroups.any {
            it.mediaTrackGroup == targetGroup && it.isTrackSelected(targetIndex)
        } && !player.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT)

        if (alreadySelected) return true

        android.util.Log.i("PlayerScreen", "Selecting subtitle track index=$targetIndex label=$desiredLabel lang=$desiredCode")
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .setSelectUndeterminedTextLanguage(true)
            .setPreferredTextLanguage(desiredCode)
            .setOverrideForType(TrackSelectionOverride(targetGroup, targetIndex))
            .build()
        return true
    }

    // Tracks not populated yet; ensure text track type is enabled with preferred language
    player.trackSelectionParameters = player.trackSelectionParameters
        .buildUpon()
        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
        .setSelectUndeterminedTextLanguage(true)
        .setPreferredTextLanguage(desiredCode)
        .build()
    return false
}

private fun persistEpisodeProgress(
    scope: CoroutineScope,
    videoId: String,
    animeId: String,
    animeTitle: String,
    episodeNumber: Int,
    posterUrl: String?,
    progressSec: Float,
    durationSec: Float,
    markWatched: Boolean
) {
    scope.launch(Dispatchers.IO) {
        try {
            val historyRepo = com.example.novastreammobile.di.ServiceLocator.watchHistoryRepository
            val animeRepo = com.example.novastreammobile.di.ServiceLocator.animeRepository
            val existing = historyRepo.getWatchHistory(videoId)
            val finalWatched = markWatched || (existing?.isWatched == true)
            historyRepo.updateProgress(
                WatchHistoryEntity(
                    videoId = videoId,
                    animeId = animeId,
                    animeTitle = animeTitle,
                    episodeNumber = episodeNumber,
                    posterUrl = posterUrl ?: existing?.posterUrl,
                    progressTime = progressSec,
                    duration = durationSec,
                    isWatched = finalWatched,
                    updatedAt = System.currentTimeMillis()
                )
            )
            if (finalWatched) {
                val existingAnime = animeRepo.getAnime(animeId)
                if (existingAnime != null) {
                    val newWatched = maxOf(existingAnime.watchedEpisodes, episodeNumber)
                    val newStatus = if (existingAnime.totalEpisodes in 1..newWatched) "completed" else "watching"
                    animeRepo.upsertAnime(
                        existingAnime.copy(
                            watchedEpisodes = newWatched,
                            status = newStatus,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                    com.example.novastreammobile.data.sync.TrackerSyncManager.pushProgressFireAndForget(
                        context = com.example.novastreammobile.NovaStreamApp.instance,
                        animeId = animeId,
                        watchedEpisode = newWatched,
                        totalEpisodes = existingAnime.totalEpisodes
                    )
                }
                val appCtx = com.example.novastreammobile.NovaStreamApp.instance
                if (markWatched) {
                    val drop = com.example.novastreammobile.data.local.UserPreferences.rollRareDrop(appCtx)
                    if (drop != null) {
                        android.os.Handler(android.os.Looper.getMainLooper()).post {
                            android.widget.Toast.makeText(
                                appCtx,
                                "✨ RARE DROP UNLOCKED: ${drop.emoji} ${drop.label}!",
                                android.widget.Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }
                EpisodeDownloadManager.cleanupWatchedDownloadsAsync(appCtx)
                EpisodeDownloadManager.triggerSmartDownloadsIfEnabled(
                    context = appCtx,
                    animeId = animeId,
                    animeTitle = animeTitle,
                    completedEpisode = episodeNumber,
                    totalEpisodes = existingAnime?.totalEpisodes,
                    posterUrl = posterUrl ?: existingAnime?.poster,
                    audioLanguage = if (animeId.startsWith("hindi_")) "hi-IN" else UserPreferences.getPreferredAudioLanguage(appCtx)
                )
            }
        } catch (_: Exception) {}
    }
}

/**
 * #004: Video crop & aspect ratio presets mapped to Media3 AspectRatioFrameLayout + extra scale.
 */
private enum class PlayerCropMode(
    val label: String,
    val shortLabel: String,
    val resizeMode: Int,
    val extraScale: Float = 1f
) {
    FIT("Fit (16:9)", "Fit", AspectRatioFrameLayout.RESIZE_MODE_FIT, 1f),
    FILL("Fill Screen", "Fill", AspectRatioFrameLayout.RESIZE_MODE_FILL, 1f),
    ZOOM("Zoom Crop", "Zoom", AspectRatioFrameLayout.RESIZE_MODE_ZOOM, 1f),
    ORIGINAL("Original Width", "Orig", AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH, 1f),
    ULTRA_WIDE("Ultra-Wide 21:9", "21:9", AspectRatioFrameLayout.RESIZE_MODE_ZOOM, 1.18f)
}

@OptIn(UnstableApi::class, ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PlayerScreen(
    animeId: String,
    title: String,
    episodeNumber: Int,
    localFilePath: String? = null,
    externalSubtitleUri: String? = null,
    posterUrl: String? = null,
    initialSeekMs: Long = 0L,
    alternativeTitle: String? = null,
    hindiEpisodes: List<HindiEpisode>? = null,
    hindiInitialIndex: Int = 0,
    onBackClick: () -> Unit
) {
    val playerAccent = if (NovaTheme.colors.isLight) NovaTheme.colors.primaryContainer else NovaTheme.colors.primary
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val activity = remember { context.findActivity() }

    var autoLandscapeEnabled by remember { mutableStateOf(UserPreferences.getPlayerAutoRotate(context)) }
    var manuallyCollapsedToPortrait by remember { mutableStateOf(false) }
    val configuration = LocalConfiguration.current
    var isFullscreen by remember {
        mutableStateOf(
            autoLandscapeEnabled || configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        )
    }
    var isControlsLocked by remember { mutableStateOf(false) }
    var showControls by remember { mutableStateOf(true) }
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }

    // Sync fullscreen state & immersive system bars whenever configuration orientation changes
    LaunchedEffect(configuration.orientation, autoLandscapeEnabled) {
        val landscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        if (landscape || !autoLandscapeEnabled || manuallyCollapsedToPortrait) {
            isFullscreen = landscape
        }
        activity?.let { act ->
            val window = act.window
            val insetsController = WindowCompat.getInsetsController(window, window.decorView)
            if (landscape || (autoLandscapeEnabled && !manuallyCollapsedToPortrait)) {
                insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                insetsController.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                insetsController.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // Netflix-style auto fullscreen landscape immediately when entering PlayerScreen (unless disabled in Settings)
    LaunchedEffect(autoLandscapeEnabled, manuallyCollapsedToPortrait) {
        activity?.let { act ->
            if (autoLandscapeEnabled && !manuallyCollapsedToPortrait) {
                isFullscreen = true
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else if (!autoLandscapeEnabled && !isFullscreen) {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }
        }
    }

    fun setFullscreenMode(fullscreen: Boolean) {
        isFullscreen = fullscreen
        android.util.Log.d("PlayerScreen", "setFullscreenMode: $fullscreen, activity: $activity")
        activity?.let { act ->
            val window = act.window
            val insetsController = WindowCompat.getInsetsController(window, window.decorView)
            if (fullscreen) {
                manuallyCollapsedToPortrait = false
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                insetsController.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                manuallyCollapsedToPortrait = true
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                insetsController.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // Smart Back Button: Unlock first; in Netflix mode return straight to Portrait outside player
    BackHandler {
        if (isControlsLocked) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            isControlsLocked = false
            showControls = true
            playerViewRef?.showController()
            Toast.makeText(context, "Controls Unlocked", Toast.LENGTH_SHORT).show()
        } else if (isFullscreen && !autoLandscapeEnabled) {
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
    val activeHindiSeason = hindiEpisodes?.getOrNull(currentHindiIndex)?.seasonNumber ?: 1
    val historyVideoId = remember(animeId, isHindiSection, activeHindiSeason, currentEpisode) {
        if (isHindiSection) HindiAnimeRepository.toVideoId(animeId, activeHindiSeason, currentEpisode) else "$animeId-ep$currentEpisode"
    }
    var currentInitialSeekMs by remember { mutableLongStateOf(initialSeekMs) }
    var activeLocalFilePath by remember { mutableStateOf(localFilePath) }
    var isOfflineMode by remember {
        mutableStateOf(
            localFilePath != null &&
                (localFilePath.startsWith("content://") || java.io.File(localFilePath).exists())
        )
    }
    var selectedAudioLang by remember { mutableStateOf(if (isHindiSection) "hi-IN" else UserPreferences.getPreferredAudioLanguage(context)) }

    val canAdvanceNext = if (isHindiSection) {
        currentHindiIndex + 1 < (hindiEpisodes?.size ?: 0)
    } else {
        true
    }
    val canGoPrev = if (isHindiSection) {
        currentHindiIndex > 0
    } else {
        currentEpisode > 1
    }

    fun advanceToNextEpisode() {
        currentInitialSeekMs = 0L
        activeLocalFilePath = null
        isOfflineMode = false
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

    fun goToPreviousEpisode() {
        if (!canGoPrev) return
        currentInitialSeekMs = 0L
        activeLocalFilePath = null
        isOfflineMode = false
        if (isHindiSection && hindiEpisodes != null) {
            if (currentHindiIndex > 0) {
                currentHindiIndex -= 1
                currentEpisode = hindiEpisodes[currentHindiIndex].number
                Toast.makeText(context, "Playing Episode $currentEpisode", Toast.LENGTH_SHORT).show()
            }
        } else if (currentEpisode > 1) {
            currentEpisode -= 1
            Toast.makeText(context, "Playing Episode $currentEpisode", Toast.LENGTH_SHORT).show()
        }
    }

    var playbackPosMs by remember { mutableLongStateOf(initialSeekMs) }
    var playbackDurationMs by remember { mutableLongStateOf(0L) }
    var controlsInteractTrigger by remember { mutableIntStateOf(0) }
    var isBarScrubbing by remember { mutableStateOf(false) }
    var barScrubPosMs by remember { mutableLongStateOf(0L) }

    fun formatPlayerTime(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val hours = totalSec / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        return if (hours > 0L) {
            String.format(java.util.Locale.US, "%d:%02d:%02d", hours, mins, secs)
        } else {
            String.format(java.util.Locale.US, "%02d:%02d", mins, secs)
        }
    }
    val qualityPref = remember { UserPreferences.getDefaultQuality(context) }
    var selectedQualityLabel by remember(qualityPref) {
        mutableStateOf(
            when (qualityPref) {
                UserPreferences.QUALITY_1080 -> "1080p"
                UserPreferences.QUALITY_720 -> "720p"
                UserPreferences.QUALITY_480 -> "480p"
                else -> "Auto"
            }
        )
    }
    var showQualitySheet by remember { mutableStateOf(false) }
    var upscaleMode by remember {
        mutableStateOf(MobileUpscaleMode.fromId(UserPreferences.getAnime4KMode(context)))
    }
    var skipTimes by remember(animeId, currentEpisode) { mutableStateOf<SkipTimes?>(null) }

    LaunchedEffect(animeId, title, currentEpisode) {
        skipTimes = AniSkipClient.getSkipTimes(animeId, title, currentEpisode)
    }

    // Gesture Brightness / Volume HUD
    var showGestureHud by remember { mutableStateOf(false) }
    var gestureHudIsBrightness by remember { mutableStateOf(true) }
    var gestureHudPercent by remember { mutableIntStateOf(50) }
    var gestureHudTrigger by remember { mutableIntStateOf(0) }
    LaunchedEffect(gestureHudTrigger) {
        if (gestureHudTrigger > 0) {
            delay(850)
            showGestureHud = false
        }
    }

    // Horizontal Swipe-to-Seek HUD
    var showScrubHud by remember { mutableStateOf(false) }
    var scrubDeltaSec by remember { mutableIntStateOf(0) }
    var scrubTargetMs by remember { mutableLongStateOf(0L) }
    var scrubDurationMs by remember { mutableLongStateOf(0L) }

    val seekDuration = remember { UserPreferences.getSeekDuration(context) }
    val autoSkipIntro = remember { UserPreferences.getAutoSkipIntro(context) }
    var resolveTrigger by remember { mutableIntStateOf(0) }
    var playerTracks by remember { mutableStateOf<Tracks?>(null) }
    var isResolving by remember { mutableStateOf(true) }
    var statusText by remember { mutableStateOf("Initializing video player...") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var resolvedStream by remember { mutableStateOf<ResolvedStream?>(null) }
    var activeSourceIndex by remember { mutableIntStateOf(0) }
    val playerHttpClient = remember {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }
    var exoPlayer by remember { mutableStateOf<ExoPlayer?>(null) }
    var appliedUpscaleMode by remember(exoPlayer) { mutableStateOf<MobileUpscaleMode?>(null) }
    LaunchedEffect(exoPlayer, upscaleMode) {
        val player = exoPlayer ?: return@LaunchedEffect
        if (appliedUpscaleMode == null) {
            appliedUpscaleMode = upscaleMode
            return@LaunchedEffect
        }
        if (appliedUpscaleMode == upscaleMode) return@LaunchedEffect
        appliedUpscaleMode = upscaleMode
        try {
            val effects = if (upscaleMode == MobileUpscaleMode.OFF) {
                emptyList<androidx.media3.common.Effect>()
            } else {
                listOf(Anime4KGlEffect(upscaleMode))
            }
            val pos = player.currentPosition.coerceAtLeast(0L)
            val wasPlaying = player.playWhenReady
            player.stop()
            player.setVideoEffects(effects)
            player.prepare()
            if (pos > 0L) player.seekTo(pos)
            player.playWhenReady = wasPlaying
        } catch (t: Throwable) {
            android.util.Log.w("PlayerScreen", "setVideoEffects failed: ${t.message}")
        }
    }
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
            subView.visibility = android.view.View.VISIBLE
            subView.setApplyEmbeddedStyles(true)
            subView.setApplyEmbeddedFontSizes(false)
            subView.setBottomPaddingFraction(0.08f)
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
    // Keep display awake while playing, buffering, or loading stream even if system timeout is short (e.g. 10s)
    DisposableEffect(activity, isPlaying, isResolving, isBuffering) {
        val window = activity?.window
        val keepAwake = isPlaying || isResolving || isBuffering
        if (keepAwake) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            com.example.novastreammobile.MainActivity.canAutoEnterPip.value = false
        }
    }
    LaunchedEffect(isInPipMode) {
        if (isInPipMode) {
            showControls = false
        }
        playerViewRef?.useController = false
    }

    // Playback Speed, Long-Press 2.0x Turbo (#003), Crop & Pinch Zoom (#004), Screen Lock
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var isTurboSpeedActive by remember { mutableStateOf(false) }
    var preTurboSpeed by remember { mutableFloatStateOf(1.0f) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showUnlockPill by remember { mutableStateOf(false) }

    var cropMode by remember { mutableStateOf(PlayerCropMode.FIT) }
    var showCropSheet by remember { mutableStateOf(false) }
    var pinchScale by remember { mutableFloatStateOf(1f) }
    var pinchPanX by remember { mutableFloatStateOf(0f) }
    var pinchPanY by remember { mutableFloatStateOf(0f) }
    var showPinchZoomHud by remember { mutableStateOf(false) }
    var pinchZoomHudTrigger by remember { mutableIntStateOf(0) }
    LaunchedEffect(pinchZoomHudTrigger) {
        if (pinchZoomHudTrigger > 0) {
            delay(1000)
            showPinchZoomHud = false
        }
    }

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
            if (currentHindiIndex != hindiInitialIndex) {
                currentInitialSeekMs = 0L
                activeLocalFilePath = null
            }
            autoAdvanceCancelled = false
            showAutoAdvanceOverlay = false
            val existingLocal = activeLocalFilePath
            if (existingLocal != null && java.io.File(existingLocal).exists()) {
                isOfflineMode = true
                isResolving = false
                return@LaunchedEffect
            }
            val dlId = com.example.novastreammobile.data.download.EpisodeDownloadManager.getDownloadId(
                animeId = animeId,
                episodeNumber = currentEpisode,
                seasonNumber = activeHindiSeason
            )
            kotlinx.coroutines.withContext(Dispatchers.IO) {
                val download = com.example.novastreammobile.di.ServiceLocator.downloadRepository.getDownload(dlId)
                if (download != null && download.status == "COMPLETED" && java.io.File(download.filePath).exists()) {
                    activeLocalFilePath = download.filePath
                    isOfflineMode = true
                    isResolving = false
                } else {
                    isOfflineMode = false
                    activeLocalFilePath = null
                }
            }
            return@LaunchedEffect
        }
        if (currentEpisode != episodeNumber) {
            currentInitialSeekMs = 0L
        }
        autoAdvanceCancelled = false
        showAutoAdvanceOverlay = false
        if (activeLocalFilePath != null && (activeLocalFilePath!!.startsWith("content://") || java.io.File(activeLocalFilePath!!).exists())) {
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
                activeSourceIndex = 0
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
                val msg = err.message ?: "Failed to find working stream"
                errorMessage = msg
                AppDiagnosticsLog.recordError("PlayerScreen", "Stream resolve failed ($title Ep$currentEpisode): $msg")
            }
        )
    }

    // Auto-hide controls timer (never hides while dragging seek bar)
    LaunchedEffect(showControls, isPlaying, controlsInteractTrigger, isBarScrubbing) {
        if (showControls && isPlaying && !isBarScrubbing) {
            delay(4500)
            showControls = false
        }
    }

    // Live position & duration poll for seekbar & timer even when paused/scrubbed
    LaunchedEffect(exoPlayer, isPlaying, showControls) {
        while (exoPlayer != null && (isPlaying || showControls)) {
            val player = exoPlayer ?: break
            if (!isBarScrubbing) {
                playbackPosMs = player.currentPosition.coerceAtLeast(0L)
            }
            val dur = player.duration
            if (dur > 0L) {
                playbackDurationMs = dur
            }
            delay(500)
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

    // Continuously sync playback position & duration to Room DB while playing + #498 Smart Pre-fetch Ep N+1
    var prefetchedNextKey by remember(currentEpisode, currentHindiIndex, selectedAudioLang) { mutableStateOf<String?>(null) }
    LaunchedEffect(exoPlayer, isPlaying) {
        var counter = 0
        while (isPlaying && exoPlayer != null) {
            delay(1000)
            val player = exoPlayer ?: break
            playbackPosMs = player.currentPosition
            val dur = player.duration
            if (dur > 30_000L && (playbackPosMs.toFloat() / dur >= 0.85f || dur - playbackPosMs <= 120_000L) && canAdvanceNext) {
                val targetKey = if (isHindiSection) "hindi_${currentHindiIndex + 1}" else "$animeId-${currentEpisode + 1}-$selectedAudioLang"
                if (prefetchedNextKey != targetKey) {
                    prefetchedNextKey = targetKey
                    coroutineScope.launch(Dispatchers.IO) {
                        if (isHindiSection && hindiEpisodes != null) {
                            val nextEp = hindiEpisodes.getOrNull(currentHindiIndex + 1)
                            if (nextEp != null) {
                                HindiAnimeRepository.prefetchHindiEpisodeStream(nextEp.episodeUrl)
                            }
                        } else {
                            AnimeStreamResolver.prefetchEpisode(
                                title = title,
                                episodeNumber = currentEpisode + 1,
                                audioLanguage = selectedAudioLang,
                                alternativeTitle = alternativeTitle,
                                animeId = animeId,
                                context = context
                            )
                        }
                    }
                }
            }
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

    var showWatchPartyOverlay by remember { mutableStateOf(false) }
    var wpJoinCodeInput by remember { mutableStateOf("") }
    var wpChatInput by remember { mutableStateOf("") }
    val realWatchedSecRef = remember { java.util.concurrent.atomic.AtomicInteger(0) }
    LaunchedEffect(currentEpisode) { realWatchedSecRef.set(0) }
    LaunchedEffect(exoPlayer, currentEpisode) {
        while (true) {
            kotlinx.coroutines.delay(1000L)
            if (exoPlayer?.isPlaying == true) {
                realWatchedSecRef.incrementAndGet()
            }
        }
    }
    val wpRoom by com.example.novastreammobile.data.sync.WatchPartyManager.room.collectAsState()
    val currentFirebaseUid = remember {
        try { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid } catch (_: Exception) { null }
    }

    LaunchedEffect(wpRoom) {
        val room = wpRoom ?: return@LaunchedEffect
        val isHost = currentFirebaseUid != null && room.hostUid == currentFirebaseUid
        if (isHost) {
            while (wpRoom != null) {
                kotlinx.coroutines.delay(2500L)
                val p = exoPlayer ?: continue
                com.example.novastreammobile.data.sync.WatchPartyManager.syncPlayback(
                    isPlaying = p.isPlaying,
                    positionSec = (p.currentPosition / 1000L).toInt().coerceAtLeast(0),
                    episodeNumber = currentEpisode
                )
            }
        } else {
            val p = exoPlayer
            if (p != null) {
                val localSec = (p.currentPosition / 1000L).toInt()
                if (kotlin.math.abs(localSec - room.position) > 3) {
                    p.seekTo(room.position * 1000L)
                }
                if (room.isPlaying != p.playWhenReady) {
                    p.playWhenReady = room.isPlaying
                }
            }
        }
    }

    // Setup ExoPlayer when stream is resolved or offline file is ready
    DisposableEffect(resolvedStream, activeSourceIndex, activeLocalFilePath, isOfflineMode) {
        if (isOfflineMode && activeLocalFilePath != null) {
            val rawPath = activeLocalFilePath!!
            val isContentUri = rawPath.startsWith("content://")
            val file = if (isContentUri) null else java.io.File(rawPath)
            if (isContentUri || (file != null && file.exists())) {
                val videoUri = if (isContentUri) Uri.parse(rawPath) else Uri.fromFile(file)
                val mediaBuilder = MediaItem.Builder().setUri(videoUri)
                if (!externalSubtitleUri.isNullOrBlank()) {
                    val lowerSub = externalSubtitleUri.lowercase()
                    val subMime = when {
                        lowerSub.endsWith(".ass") || lowerSub.endsWith(".ssa") -> androidx.media3.common.MimeTypes.TEXT_SSA
                        lowerSub.endsWith(".vtt") -> androidx.media3.common.MimeTypes.TEXT_VTT
                        else -> androidx.media3.common.MimeTypes.APPLICATION_SUBRIP
                    }
                    val subConfig = MediaItem.SubtitleConfiguration.Builder(Uri.parse(externalSubtitleUri))
                        .setMimeType(subMime)
                        .setLanguage("en")
                        .setSelectionFlags(androidx.media3.common.C.SELECTION_FLAG_DEFAULT)
                        .build()
                    mediaBuilder.setSubtitleConfigurations(listOf(subConfig))
                }
                val mediaItem = mediaBuilder.build()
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
                    if (upscaleMode != MobileUpscaleMode.OFF) {
                        try {
                            setVideoEffects(listOf(Anime4KGlEffect(upscaleMode)))
                        } catch (_: Throwable) {}
                    }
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
                                val realWatched = realWatchedSecRef.get() >= 300 || (durSec < 600f && realWatchedSecRef.get() >= durSec * 0.5f)
                                if (!autoAdvanceCancelled && canAdvanceNext) {
                                    showAutoAdvanceOverlay = true
                                    autoAdvanceCountdown = 5
                                }
                                persistEpisodeProgress(
                                    scope = coroutineScope,
                                    videoId = historyVideoId,
                                    animeId = animeId,
                                    animeTitle = title,
                                    episodeNumber = currentEpisode,
                                    posterUrl = posterUrl,
                                    progressSec = if (realWatched) durSec else realWatchedSecRef.get().toFloat(),
                                    durationSec = durSec,
                                    markWatched = realWatched
                                )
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
                        val realWatched = realWatchedSecRef.get() >= 300 || (durSec < 600f && realWatchedSecRef.get() >= durSec * 0.5f)
                        val isWatched = durSec > 0 && (posSec / durSec >= 0.80f) && realWatched
                        persistEpisodeProgress(
                            scope = coroutineScope,
                            videoId = historyVideoId,
                            animeId = animeId,
                            animeTitle = title,
                            episodeNumber = currentEpisode,
                            posterUrl = posterUrl,
                            progressSec = if (realWatched || posSec < 60f) posSec else realWatchedSecRef.get().toFloat(),
                            durationSec = durSec,
                            markWatched = isWatched
                        )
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
            val safeSourceIndex = activeSourceIndex.coerceIn(0, stream.sources.lastIndex)
            val activeSource = stream.sources[safeSourceIndex]
            val sourceUrl = activeSource.url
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
            val httpDataSourceFactory = OkHttpDataSource.Factory(playerHttpClient)
                .setUserAgent(stream.userAgent.ifBlank { "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36" })
                .setDefaultRequestProperties(
                    mapOf(
                        "Referer" to reqReferer,
                        "Origin" to reqOrigin
                    )
                )

            val dataSourceFactory = DefaultDataSource.Factory(context, httpDataSourceFactory)

            // Inject subtitle configurations into MediaItem with ISO language codes & accurate MIME types
            val defaultSub = stream.subtitles.firstOrNull {
                it.lang.contains("English", ignoreCase = true) ||
                    it.lang.equals("en", ignoreCase = true) ||
                    it.lang.equals("eng", ignoreCase = true)
            } ?: stream.subtitles.firstOrNull()
            val subtitleConfigs = stream.subtitles.map { sub ->
                val isoCode = normalizeSubtitleLangCode(sub.lang)
                MediaItem.SubtitleConfiguration.Builder(Uri.parse(sub.url))
                    .setId(sub.url)
                    .setMimeType(subtitleMimeTypeForUrl(sub.url))
                    .setLanguage(isoCode)
                    .setLabel(sub.lang)
                    .setSelectionFlags(if (sub == defaultSub) C.SELECTION_FLAG_DEFAULT else 0)
                    .build()
            }

            val mediaItemBuilder = MediaItem.Builder()
                .setUri(sourceUrl)
                .setSubtitleConfigurations(subtitleConfigs)
            if (activeSource.isM3U8) {
                mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
            }
            val mediaItem = mediaItemBuilder.build()

            val mediaSource = if (activeSource.isM3U8) {
                HlsMediaSource.Factory(dataSourceFactory)
                    .setAllowChunklessPreparation(false)
                    .createMediaSource(mediaItem)
            } else {
                DefaultMediaSourceFactory(dataSourceFactory)
                    .createMediaSource(mediaItem)
            }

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
                    .setPreferredTextLanguage(normalizeSubtitleLangCode(defaultSub?.lang ?: "en"))
                    .setSelectUndeterminedTextLanguage(true)
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, selectedSubtitleTrackUrl == null)
                    .setMaxVideoSize(maxRes.first, maxRes.second)
                    .build()
                setMediaSource(mediaSource)
                if (upscaleMode != MobileUpscaleMode.OFF) {
                    try {
                        setVideoEffects(listOf(Anime4KGlEffect(upscaleMode)))
                    } catch (_: Throwable) {}
                }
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
                            val realWatched = realWatchedSecRef.get() >= 300 || (durSec < 600f && realWatchedSecRef.get() >= durSec * 0.5f)
                            if (!autoAdvanceCancelled && canAdvanceNext) {
                                showAutoAdvanceOverlay = true
                                autoAdvanceCountdown = 5
                            }
                            persistEpisodeProgress(
                                scope = coroutineScope,
                                videoId = historyVideoId,
                                animeId = animeId,
                                animeTitle = title,
                                episodeNumber = currentEpisode,
                                posterUrl = posterUrl,
                                progressSec = if (realWatched) durSec else realWatchedSecRef.get().toFloat(),
                                durationSec = durSec,
                                markWatched = realWatched
                            )
                        }
                    }

                    override fun onTracksChanged(tracks: Tracks) {
                        playerTracks = tracks
                        applyAudioTrackSelection(this@apply, selectedAudioLang)
                        applySubtitleTrackSelection(
                            player = this@apply,
                            selectedSubtitleUrl = selectedSubtitleTrackUrl,
                            subtitles = stream.subtitles
                        )
                    }

                    override fun onIsPlayingChanged(playing: Boolean) {
                        isPlaying = playing
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        if (safeSourceIndex + 1 < stream.sources.size) {
                            android.util.Log.w("PlayerScreen", "Source $safeSourceIndex failed (${error.message}), trying fallback source ${safeSourceIndex + 1}")
                            activeSourceIndex = safeSourceIndex + 1
                            return
                        }
                        val rootCause = generateSequence<Throwable>(error) { it.cause }
                            .filterIsInstance<HttpDataSource.InvalidResponseCodeException>()
                            .firstOrNull()
                        val codeDetail = if (rootCause != null) " (HTTP ${rootCause.responseCode})" else ""
                        val errText = "Player error: ${error.message}$codeDetail"
                        AppDiagnosticsLog.recordError("PlayerScreen", errText, error)
                        errorMessage = errText
                    }
                })
            }
            exoPlayer = player
            onDispose {
                try {
                    val posSec = (player.currentPosition / 1000f).coerceAtLeast(0f)
                    val durSec = if (player.duration > 0) player.duration / 1000f else 1440f
                    val realWatched = realWatchedSecRef.get() >= 300 || (durSec < 600f && realWatchedSecRef.get() >= durSec * 0.5f)
                    val isWatched = durSec > 0 && (posSec / durSec >= 0.80f) && realWatched
                    persistEpisodeProgress(
                        scope = coroutineScope,
                        videoId = historyVideoId,
                        animeId = animeId,
                        animeTitle = title,
                        episodeNumber = currentEpisode,
                        posterUrl = posterUrl,
                        progressSec = if (realWatched || posSec < 60f) posSec else realWatchedSecRef.get().toFloat(),
                        durationSec = durSec,
                        markWatched = isWatched
                    )
                } catch (_: Exception) {}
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
                            color = playerAccent,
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
                            colors = ButtonDefaults.buttonColors(containerColor = playerAccent),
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
                fun activateTurboSpeed() {
                    if (!isTurboSpeedActive) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        preTurboSpeed = playbackSpeed
                        isTurboSpeedActive = true
                        exoPlayer?.setPlaybackSpeed(2.0f)
                    }
                }
                fun deactivateTurboSpeed() {
                    if (isTurboSpeedActive) {
                        isTurboSpeedActive = false
                        exoPlayer?.setPlaybackSpeed(preTurboSpeed)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(exoPlayer, isControlsLocked, isInPipMode) {
                            // #003 + #004: Monitor release for long-press 2.0x Turbo and 2-finger Pinch-to-Zoom
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Final)
                                    if (isTurboSpeedActive && event.changes.all { !it.pressed }) {
                                        deactivateTurboSpeed()
                                    }
                                    val pressedCount = event.changes.count { it.pressed }
                                    if (!isControlsLocked && !isInPipMode && pressedCount >= 2) {
                                        val zoomChange = event.calculateZoom()
                                        val panChange = event.calculatePan()
                                        if (zoomChange != 1f || panChange.x != 0f || panChange.y != 0f) {
                                            val newScale = (pinchScale * zoomChange).coerceIn(1f, 2.5f)
                                            pinchScale = newScale
                                            if (newScale > 1.02f) {
                                                val maxPanX = size.width * 0.45f * (newScale - 1f)
                                                val maxPanY = size.height * 0.45f * (newScale - 1f)
                                                pinchPanX = (pinchPanX + panChange.x).coerceIn(-maxPanX, maxPanX)
                                                pinchPanY = (pinchPanY + panChange.y).coerceIn(-maxPanY, maxPanY)
                                                showPinchZoomHud = true
                                                pinchZoomHudTrigger++
                                            } else {
                                                pinchPanX = 0f
                                                pinchPanY = 0f
                                            }
                                            event.changes.forEach { it.consume() }
                                        }
                                    }
                                }
                            }
                        }
                ) {
                    val effectiveScale = (cropMode.extraScale * pinchScale).coerceIn(1f, 3f)
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                player = exoPlayer
                                layoutParams = FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                resizeMode = cropMode.resizeMode
                                useController = false
                                keepScreenOn = isPlaying || isResolving || isBuffering
                                setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                                applySubtitleStyleToView(this)
                                playerViewRef = this
                            }
                        },
                        update = { view ->
                            view.player = exoPlayer
                            view.resizeMode = cropMode.resizeMode
                            view.useController = false
                            view.keepScreenOn = isPlaying || isResolving || isBuffering
                            applySubtitleStyleToView(view)
                            playerViewRef = view
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(
                                scaleX = effectiveScale,
                                scaleY = effectiveScale,
                                translationX = pinchPanX,
                                translationY = pinchPanY
                            )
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
                        // Left Seek & Brightness Swipe Area (Left 35%)
                        Box(
                            modifier = Modifier
                                .fillMaxHeight(0.75f)
                                .fillMaxWidth(0.35f)
                                .align(Alignment.CenterStart)
                                .pointerInput(exoPlayer, seekDuration) {
                                    detectTapGestures(
                                        onTap = {
                                            showControls = !showControls
                                            if (showControls) controlsInteractTrigger++
                                        },
                                        onDoubleTap = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            val stepSec = seekDuration
                                            exoPlayer?.let { player ->
                                                val current = player.currentPosition
                                                val target = (current - stepSec * 1000L).coerceAtLeast(0L)
                                                player.seekTo(target)
                                                playbackPosMs = target
                                                leftSeekAccumulated += stepSec
                                                showLeftSeekAnim = true
                                                showRightSeekAnim = false
                                            }
                                        },
                                        onLongPress = { activateTurboSpeed() }
                                    )
                                }
                                .pointerInput(activity) {
                                    var brightnessFrac = 0.5f
                                    detectVerticalDragGestures(
                                        onDragStart = {
                                            val curAttr = activity?.window?.attributes?.screenBrightness ?: -1f
                                            brightnessFrac = if (curAttr >= 0f) {
                                                curAttr.coerceIn(0.02f, 1f)
                                            } else {
                                                val sys = try {
                                                    Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
                                                } catch (_: Exception) {
                                                    128
                                                }
                                                (sys / 255f).coerceIn(0.05f, 1f)
                                            }
                                            gestureHudIsBrightness = true
                                            gestureHudPercent = (brightnessFrac * 100).roundToInt()
                                            showGestureHud = true
                                        },
                                        onVerticalDrag = { _, dragAmount ->
                                            val step = -dragAmount / size.height.toFloat().coerceAtLeast(250f)
                                            brightnessFrac = (brightnessFrac + step).coerceIn(0.02f, 1f)
                                            activity?.window?.let { w ->
                                                w.attributes = w.attributes.apply { screenBrightness = brightnessFrac }
                                            }
                                            gestureHudIsBrightness = true
                                            gestureHudPercent = (brightnessFrac * 100).roundToInt()
                                            showGestureHud = true
                                            gestureHudTrigger++
                                        },
                                        onDragEnd = { gestureHudTrigger++ },
                                        onDragCancel = { gestureHudTrigger++ }
                                    )
                                }
                        )

                        // Right Seek & Volume Swipe Area (Right 35%)
                        Box(
                            modifier = Modifier
                                .fillMaxHeight(0.75f)
                                .fillMaxWidth(0.35f)
                                .align(Alignment.CenterEnd)
                                .pointerInput(exoPlayer, seekDuration) {
                                    detectTapGestures(
                                        onTap = {
                                            showControls = !showControls
                                            if (showControls) controlsInteractTrigger++
                                        },
                                        onDoubleTap = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            val stepSec = seekDuration
                                            exoPlayer?.let { player ->
                                                val current = player.currentPosition
                                                val duration = player.duration.coerceAtLeast(0L)
                                                val target = if (duration > 0) (current + stepSec * 1000L).coerceAtMost(duration) else current + stepSec * 1000L
                                                player.seekTo(target)
                                                playbackPosMs = target
                                                rightSeekAccumulated += stepSec
                                                showRightSeekAnim = true
                                                showLeftSeekAnim = false
                                            }
                                        },
                                        onLongPress = { activateTurboSpeed() }
                                    )
                                }
                                .pointerInput(context) {
                                    val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                                    val maxVol = audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 15
                                    var volumeFrac = 0.5f
                                    detectVerticalDragGestures(
                                        onDragStart = {
                                            val curVol = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 7
                                            volumeFrac = (curVol.toFloat() / maxVol).coerceIn(0f, 1f)
                                            gestureHudIsBrightness = false
                                            gestureHudPercent = (volumeFrac * 100).roundToInt()
                                            showGestureHud = true
                                        },
                                        onVerticalDrag = { _, dragAmount ->
                                            val step = -dragAmount / size.height.toFloat().coerceAtLeast(250f)
                                            volumeFrac = (volumeFrac + step).coerceIn(0f, 1f)
                                            val targetVol = (volumeFrac * maxVol).roundToInt().coerceIn(0, maxVol)
                                            audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                                            gestureHudIsBrightness = false
                                            gestureHudPercent = (volumeFrac * 100).roundToInt()
                                            showGestureHud = true
                                            gestureHudTrigger++
                                        },
                                        onDragEnd = { gestureHudTrigger++ },
                                        onDragCancel = { gestureHudTrigger++ }
                                    )
                                }
                        )

                        // Center Horizontal Swipe-to-Seek Zone (Center 40%)
                        Box(
                            modifier = Modifier
                                .fillMaxHeight(0.75f)
                                .fillMaxWidth(0.40f)
                                .align(Alignment.Center)
                                .pointerInput(exoPlayer) {
                                    detectTapGestures(
                                        onTap = {
                                            showControls = !showControls
                                            if (showControls) controlsInteractTrigger++
                                        },
                                        onLongPress = { activateTurboSpeed() }
                                    )
                                }
                                .pointerInput(exoPlayer) {
                                    var basePosMs = 0L
                                    var accumDx = 0f
                                    var activeTargetMs = 0L
                                    detectHorizontalDragGestures(
                                        onDragStart = {
                                            val p = exoPlayer
                                            basePosMs = p?.currentPosition?.coerceAtLeast(0L) ?: 0L
                                            scrubDurationMs = p?.duration?.coerceAtLeast(0L) ?: 0L
                                            accumDx = 0f
                                            activeTargetMs = basePosMs
                                            scrubDeltaSec = 0
                                            scrubTargetMs = basePosMs
                                            showScrubHud = true
                                        },
                                        onHorizontalDrag = { _, dragAmount ->
                                            accumDx += dragAmount
                                            val deltaSec = ((accumDx / 12f).roundToInt()).coerceIn(-300, 300)
                                            val dur = scrubDurationMs
                                            activeTargetMs = (basePosMs + deltaSec * 1000L).let {
                                                if (dur > 0L) it.coerceIn(0L, dur) else it.coerceAtLeast(0L)
                                            }
                                            scrubDeltaSec = ((activeTargetMs - basePosMs) / 1000L).toInt()
                                            scrubTargetMs = activeTargetMs
                                        },
                                        onDragEnd = {
                                            exoPlayer?.seekTo(activeTargetMs)
                                            playbackPosMs = activeTargetMs
                                            showScrubHud = false
                                        },
                                        onDragCancel = {
                                            showScrubHud = false
                                        }
                                    )
                                }
                        )

                        // Floating Gesture HUD (Brightness / Volume)
                        AnimatedVisibility(
                            visible = showGestureHud && !showScrubHud,
                            enter = fadeIn() + scaleIn(initialScale = 0.92f),
                            exit = fadeOut() + scaleOut(targetScale = 0.92f),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 74.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = Color(0xE60E0F17),
                                border = androidx.compose.foundation.BorderStroke(1.dp, playerAccent.copy(alpha = 0.5f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = if (gestureHudIsBrightness) Icons.Filled.BrightnessHigh else if (gestureHudPercent == 0) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = null,
                                        tint = playerAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    LinearProgressIndicator(
                                        progress = { (gestureHudPercent / 100f).coerceIn(0f, 1f) },
                                        modifier = Modifier
                                            .width(96.dp)
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(3.dp)),
                                        color = playerAccent,
                                        trackColor = Color.White.copy(alpha = 0.16f)
                                    )
                                    Text(
                                        text = "${gestureHudPercent}%",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        // Floating Horizontal Scrub HUD
                        AnimatedVisibility(
                            visible = showScrubHud,
                            enter = fadeIn() + scaleIn(initialScale = 0.92f),
                            exit = fadeOut() + scaleOut(targetScale = 0.92f),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 74.dp)
                        ) {
                            val targetFmt = formatPlayerTime(scrubTargetMs)
                            val durFmt = formatPlayerTime(scrubDurationMs)
                            val sign = if (scrubDeltaSec >= 0) "+" else ""
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = Color(0xE60E0F17),
                                border = androidx.compose.foundation.BorderStroke(1.dp, playerAccent.copy(alpha = 0.6f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (scrubDeltaSec >= 0) Icons.Filled.FastForward else Icons.Filled.FastRewind,
                                        contentDescription = null,
                                        tint = playerAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "${sign}${scrubDeltaSec}s",
                                        color = playerAccent,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = if (scrubDurationMs > 0L) "$targetFmt / $durFmt" else targetFmt,
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        // #003: Long-Press 2.0x Turbo Playback HUD
                        AnimatedVisibility(
                            visible = isTurboSpeedActive,
                            enter = fadeIn() + scaleIn(initialScale = 0.9f),
                            exit = fadeOut() + scaleOut(targetScale = 0.9f),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 74.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = Color(0xE60E0F17),
                                border = androidx.compose.foundation.BorderStroke(1.5.dp, playerAccent)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.FastForward,
                                        contentDescription = null,
                                        tint = playerAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "2.0x Turbo",
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }

                        // #004: Pinch-to-Zoom Percentage HUD
                        AnimatedVisibility(
                            visible = showPinchZoomHud && !isTurboSpeedActive,
                            enter = fadeIn() + scaleIn(initialScale = 0.9f),
                            exit = fadeOut() + scaleOut(targetScale = 0.9f),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 74.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = Color(0xE60E0F17),
                                border = androidx.compose.foundation.BorderStroke(1.dp, playerAccent.copy(alpha = 0.6f))
                            ) {
                                Text(
                                    text = "${cropMode.shortLabel} • ${(pinchScale * 100).toInt()}%",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                )
                            }
                        }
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

                    // Buffering indicator (Center transport bar handles spinner when controls are visible)
                    if (isBuffering && !showControls) {
                        CircularProgressIndicator(
                            color = playerAccent,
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
                                onClick = {
                                    if (autoLandscapeEnabled) onBackClick() else setFullscreenMode(false)
                                },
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
                                        color = playerAccent,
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
                            // Watch Party Button (Option A)
                            if (localFilePath.isNullOrBlank()) {
                                IconButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        showWatchPartyOverlay = !showWatchPartyOverlay
                                    },
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xCC0E0F17))
                                        .border(1.dp, if (wpRoom != null) Color(0xFF38BDF8) else CinemaBorder, CircleShape)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = "Watch Party",
                                        tint = Color(0xFF38BDF8)
                                    )
                                }
                            }

                            // Send to PC Handoff (Option C)
                            if (localFilePath.isNullOrBlank()) {
                                IconButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        val posSec = ((exoPlayer?.currentPosition ?: 0L) / 1000L).toInt().coerceAtLeast(0)
                                        com.example.novastreammobile.data.sync.RealtimeCloudSyncManager.sendHandoffToPc(
                                            animeId = animeId,
                                            animeTitle = title,
                                            poster = posterUrl ?: "",
                                            episodeNumber = currentEpisode,
                                            videoId = "${animeId}_ep_${currentEpisode}",
                                            positionSeconds = posSec,
                                            audioMode = selectedAudioLang,
                                            isHindi = selectedAudioLang == "hi-IN"
                                        ) { ok, err ->
                                            android.os.Handler(android.os.Looper.getMainLooper()).post {
                                                android.widget.Toast.makeText(
                                                    context,
                                                    if (ok) "Sent to NovaStream PC!" else (err ?: "Sign in with Google to send to PC"),
                                                    android.widget.Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xCC0E0F17))
                                        .border(1.dp, CinemaBorder, CircleShape)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = "Send to PC",
                                        tint = Color(0xFF34D399)
                                    )
                                }
                            }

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

                            // #004: Aspect Ratio / Crop Preset Selector Pill
                            Surface(
                                onClick = { showCropSheet = true },
                                shape = RoundedCornerShape(20.dp),
                                color = Color(0xCC0E0F17),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (cropMode != PlayerCropMode.FIT || pinchScale > 1.05f) playerAccent else CinemaBorder
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AspectRatio,
                                        contentDescription = "Zoom & Crop",
                                        tint = if (cropMode != PlayerCropMode.FIT || pinchScale > 1.05f) playerAccent else Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = cropMode.shortLabel,
                                        fontSize = 11.sp,
                                        color = if (cropMode != PlayerCropMode.FIT || pinchScale > 1.05f) playerAccent else Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            // Playback Speed Selector Button
                            Surface(
                                onClick = { showSpeedSheet = true },
                                shape = RoundedCornerShape(20.dp),
                                color = Color(0xCC0E0F17),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (playbackSpeed != 1.0f) playerAccent else CinemaBorder
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Speed,
                                        contentDescription = "Speed",
                                        tint = if (playbackSpeed != 1.0f) playerAccent else Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (playbackSpeed == 1.0f) "1x" else "${playbackSpeed}x",
                                        fontSize = 11.sp,
                                        color = if (playbackSpeed != 1.0f) playerAccent else Color.White,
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
                                    tint = if (selectedSubtitleTrackUrl != null) playerAccent else Color.White,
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

                            // Built-in Anime4K GPU Upscaler Pill (Landscape)
                            if (!useWebFallback) {
                                Surface(
                                    onClick = {
                                        val next = upscaleMode.next()
                                        upscaleMode = next
                                        UserPreferences.setAnime4KMode(context, next.id)
                                        android.widget.Toast.makeText(
                                            context,
                                            "Anime4K Upscaler: ${next.shortLabel}",
                                            android.widget.Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    shape = RoundedCornerShape(20.dp),
                                    color = Color(0xCC0E0F17),
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        if (upscaleMode != MobileUpscaleMode.OFF) playerAccent.copy(alpha = 0.85f) else CinemaBorder
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.AutoAwesome,
                                            contentDescription = "4K Upscaler",
                                            tint = if (upscaleMode != MobileUpscaleMode.OFF) playerAccent else Color.White.copy(alpha = 0.7f),
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = upscaleMode.shortLabel,
                                            fontSize = 11.sp,
                                            color = if (upscaleMode != MobileUpscaleMode.OFF) Color.White else Color.White.copy(alpha = 0.75f),
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            // Quality / Offline Badge
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = Color(0xCC0E0F17),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (isOfflineMode) Color(0xFF10B981).copy(alpha = 0.6f) else playerAccent.copy(alpha = 0.5f)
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
                                        color = playerAccent,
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
                                    if (playbackSpeed != 1.0f) playerAccent else CinemaBorder
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Speed,
                                        contentDescription = "Speed",
                                        tint = if (playbackSpeed != 1.0f) playerAccent else Color.White,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (playbackSpeed == 1.0f) "1x" else "${playbackSpeed}x",
                                        fontSize = 11.sp,
                                        color = if (playbackSpeed != 1.0f) playerAccent else Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            // #004: Aspect Ratio / Crop Preset Pill
                            Surface(
                                onClick = { showCropSheet = true },
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xCC0E0F17),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (cropMode != PlayerCropMode.FIT || pinchScale > 1.05f) playerAccent else CinemaBorder
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AspectRatio,
                                        contentDescription = "Crop",
                                        tint = if (cropMode != PlayerCropMode.FIT || pinchScale > 1.05f) playerAccent else Color.White,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = cropMode.shortLabel,
                                        fontSize = 11.sp,
                                        color = if (cropMode != PlayerCropMode.FIT || pinchScale > 1.05f) playerAccent else Color.White,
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
                                    if (selectedSubtitleTrackUrl != null) playerAccent else CinemaBorder
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ClosedCaption,
                                        contentDescription = "Audio & Subs",
                                        tint = if (selectedSubtitleTrackUrl != null) playerAccent else Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Audio/Subs", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Medium)
                                }
                            }

                            Spacer(modifier = Modifier.weight(1f))

                            // Built-in Anime4K GPU Upscaler Pill
                            if (!useWebFallback) {
                                Surface(
                                    onClick = {
                                        val next = upscaleMode.next()
                                        upscaleMode = next
                                        UserPreferences.setAnime4KMode(context, next.id)
                                        android.widget.Toast.makeText(
                                            context,
                                            "Anime4K Upscaler: ${next.shortLabel}",
                                            android.widget.Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color(0xCC0E0F17),
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        if (upscaleMode != MobileUpscaleMode.OFF) playerAccent.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.18f)
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.AutoAwesome,
                                            contentDescription = "4K Upscaler",
                                            tint = if (upscaleMode != MobileUpscaleMode.OFF) playerAccent else Color.White.copy(alpha = 0.65f),
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = upscaleMode.shortLabel,
                                            fontSize = 11.sp,
                                            color = if (upscaleMode != MobileUpscaleMode.OFF) Color.White else Color.White.copy(alpha = 0.7f),
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                            }

                            // Interactive Quality Badge Pill
                            Surface(
                                onClick = {
                                    if (!isOfflineMode && !useWebFallback) {
                                        showQualitySheet = true
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xCC0E0F17),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (isOfflineMode) Color(0xFF10B981).copy(alpha = 0.6f) else playerAccent.copy(alpha = 0.5f)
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
                                        text = if (isOfflineMode) "Offline" else if (useWebFallback) "Mirror" else selectedQualityLabel,
                                        fontSize = 11.sp,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (!isOfflineMode && !useWebFallback) {
                                        Spacer(modifier = Modifier.width(2.dp))
                                        Icon(
                                            imageVector = Icons.Filled.KeyboardArrowDown,
                                            contentDescription = "Select Quality",
                                            tint = Color.White.copy(alpha = 0.7f),
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Overlay: Center Transport Controls (Prev Ep | -10s | Play/Pause | +10s | Next Ep)
        AnimatedVisibility(
            visible = showControls && !isControlsLocked && !isResolving && errorMessage == null && !isInPipMode && exoPlayer != null,
            enter = fadeIn() + scaleIn(initialScale = 0.94f),
            exit = fadeOut() + scaleOut(targetScale = 0.94f),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isFullscreen) 24.dp else 14.dp)
            ) {
                // Previous Episode
                IconButton(
                    onClick = {
                        controlsInteractTrigger++
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        goToPreviousEpisode()
                    },
                    enabled = canGoPrev,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(0x990B0C14))
                        .border(1.dp, CinemaBorder, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Filled.SkipPrevious,
                        contentDescription = "Previous Episode",
                        tint = if (canGoPrev) Color.White else Color.White.copy(alpha = 0.28f),
                        modifier = Modifier.size(24.dp)
                    )
                }

                // Rewind (-seekDuration sec)
                IconButton(
                    onClick = {
                        controlsInteractTrigger++
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        exoPlayer?.let { p ->
                            val target = (p.currentPosition - seekDuration * 1000L).coerceAtLeast(0L)
                            p.seekTo(target)
                            playbackPosMs = target
                            leftSeekAccumulated += seekDuration
                            showLeftSeekAnim = true
                            showRightSeekAnim = false
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color(0x990B0C14))
                        .border(1.dp, CinemaBorder, CircleShape)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Filled.FastRewind,
                            contentDescription = "Rewind ${seekDuration}s",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "-${seekDuration}s",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Play / Pause Button
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(playerAccent)
                        .border(1.5.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                        .clickable {
                            controlsInteractTrigger++
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            exoPlayer?.let { p ->
                                if (p.isPlaying) {
                                    p.pause()
                                    isPlaying = false
                                } else {
                                    p.play()
                                    isPlaying = true
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (isBuffering) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(26.dp)
                        )
                    } else {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = Color.White,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }

                // Forward (+seekDuration sec)
                IconButton(
                    onClick = {
                        controlsInteractTrigger++
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        exoPlayer?.let { p ->
                            val dur = p.duration.coerceAtLeast(0L)
                            val raw = p.currentPosition + seekDuration * 1000L
                            val target = if (dur > 0L) raw.coerceAtMost(dur) else raw
                            p.seekTo(target)
                            playbackPosMs = target
                            rightSeekAccumulated += seekDuration
                            showRightSeekAnim = true
                            showLeftSeekAnim = false
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color(0x990B0C14))
                        .border(1.dp, CinemaBorder, CircleShape)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Filled.FastForward,
                            contentDescription = "Forward ${seekDuration}s",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "+${seekDuration}s",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Next Episode
                IconButton(
                    onClick = {
                        controlsInteractTrigger++
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        advanceToNextEpisode()
                    },
                    enabled = canAdvanceNext,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(0x990B0C14))
                        .border(1.dp, CinemaBorder, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Filled.SkipNext,
                        contentDescription = "Next Episode",
                        tint = if (canAdvanceNext) Color.White else Color.White.copy(alpha = 0.28f),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }

        // Overlay: Bottom Interactive Seekbar with YouTube-style Scrubbing Preview
        AnimatedVisibility(
            visible = showControls && !isControlsLocked && !isResolving && errorMessage == null && !isInPipMode && exoPlayer != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            val totalDur = playbackDurationMs.coerceAtLeast(0L)
            val activePos = (if (isBarScrubbing) barScrubPosMs else playbackPosMs).coerceIn(0L, totalDur.coerceAtLeast(1L))
            val sliderProgress = if (totalDur > 0L) (activePos.toFloat() / totalDur.toFloat()).coerceIn(0f, 1f) else 0f
            val deltaScrubSec = ((barScrubPosMs - playbackPosMs) / 1000L).toInt()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))
                        )
                    )
                    .then(if (!isFullscreen) Modifier.navigationBarsPadding() else Modifier.padding(bottom = 10.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (isBarScrubbing && totalDur > 0L) {
                    val deltaSign = if (deltaScrubSec >= 0) "+" else ""
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xEC0E0F17),
                        border = androidx.compose.foundation.BorderStroke(1.dp, playerAccent.copy(alpha = 0.65f)),
                        modifier = Modifier.padding(bottom = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = formatPlayerTime(barScrubPosMs),
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "(${deltaSign}${deltaScrubSec}s)",
                                color = playerAccent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Slider(
                    value = sliderProgress,
                    onValueChange = { fraction ->
                        if (totalDur > 0L) {
                            controlsInteractTrigger++
                            isBarScrubbing = true
                            barScrubPosMs = (fraction * totalDur).toLong().coerceIn(0L, totalDur)
                        }
                    },
                    onValueChangeFinished = {
                        if (totalDur > 0L && isBarScrubbing) {
                            exoPlayer?.seekTo(barScrubPosMs)
                            playbackPosMs = barScrubPosMs
                        }
                        isBarScrubbing = false
                        controlsInteractTrigger++
                    },
                    enabled = totalDur > 0L,
                    colors = SliderDefaults.colors(
                        thumbColor = playerAccent,
                        activeTrackColor = playerAccent,
                        inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${formatPlayerTime(activePos)} / ${formatPlayerTime(totalDur)}",
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Ep $currentEpisode",
                        color = playerAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Smart Community AniSkip (OP/ED) + Fallback Skip Intro Pill
        val opStart = skipTimes?.opStartMs
        val opEnd = skipTimes?.opEndMs
        val edStart = skipTimes?.edStartMs
        val edEnd = skipTimes?.edEndMs
        val inAniSkipOp = autoSkipIntro && opStart != null && opEnd != null && playbackPosMs in opStart until opEnd
        val inAniSkipEd = autoSkipIntro && edStart != null && edEnd != null && playbackPosMs in edStart until edEnd
        val inFallbackOp = autoSkipIntro && (opStart == null || opEnd == null) && playbackPosMs in 2000L..100000L

        AnimatedVisibility(
            visible = (inAniSkipOp || inAniSkipEd || inFallbackOp) && exoPlayer != null && !isControlsLocked && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = if (isFullscreen) 92.dp else 132.dp)
        ) {
            Button(
                onClick = {
                    exoPlayer?.let { player ->
                        when {
                            inAniSkipOp && opEnd != null -> {
                                player.seekTo(opEnd)
                                Toast.makeText(context, "Skipped Intro (AniSkip)", Toast.LENGTH_SHORT).show()
                            }
                            inAniSkipEd && edEnd != null -> {
                                val dur = player.duration.coerceAtLeast(0L)
                                if (dur > 0 && dur - edEnd < 6000L && canAdvanceNext) {
                                    advanceToNextEpisode()
                                } else {
                                    player.seekTo(edEnd)
                                    Toast.makeText(context, "Skipped Outro (AniSkip)", Toast.LENGTH_SHORT).show()
                                }
                            }
                            else -> {
                                player.seekTo(player.currentPosition + 85_000L)
                                Toast.makeText(context, "Skipped intro (+85s)", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xDD0E0F17)
                ),
                shape = RoundedCornerShape(20.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, playerAccent),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.FastForward,
                        contentDescription = "Skip",
                        tint = playerAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (inAniSkipEd) "Skip Outro" else "Skip Intro",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (inAniSkipOp || inAniSkipEd) "AniSkip" else "+85s",
                        fontSize = 10.sp,
                        color = playerAccent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        if (showWatchPartyOverlay && !isInPipMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(16.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xF212131E),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x33FFFFFF)),
                    modifier = Modifier.width(300.dp).fillMaxHeight(0.85f)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Watch Party", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            TextButton(onClick = { showWatchPartyOverlay = false }) { Text("Close") }
                        }
                        val room = wpRoom
                        if (room == null) {
                            Button(
                                onClick = {
                                    com.example.novastreammobile.data.sync.WatchPartyManager.createRoom(
                                        context = context,
                                        animeId = animeId,
                                        animeTitle = title,
                                        poster = posterUrl ?: "",
                                        episodeNumber = currentEpisode,
                                        audioMode = selectedAudioLang,
                                        isHindi = selectedAudioLang == "hi-IN",
                                        isPlaying = exoPlayer?.isPlaying ?: true,
                                        positionSec = ((exoPlayer?.currentPosition ?: 0L) / 1000L).toInt()
                                    ) { created, err ->
                                        if (created == null) {
                                            Toast.makeText(context, err ?: "Failed", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Start Watch Party") }
                            OutlinedTextField(
                                value = wpJoinCodeInput,
                                onValueChange = { wpJoinCodeInput = it.uppercase().take(6) },
                                label = { Text("6-char Room Code") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedButton(
                                onClick = {
                                    com.example.novastreammobile.data.sync.WatchPartyManager.joinRoom(context, wpJoinCodeInput) { joined, err ->
                                        if (joined == null) {
                                            Toast.makeText(context, err ?: "Room not found", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Join Room") }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(room.roomCode, color = Color(0xFF38BDF8), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                    Text("${room.members.size} watching", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp)
                                }
                                TextButton(onClick = { com.example.novastreammobile.data.sync.WatchPartyManager.leaveRoom() }) {
                                    Text("Leave", color = Color(0xFFF43F5E))
                                }
                            }
                            androidx.compose.foundation.lazy.LazyColumn(
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(room.chat.size) { idx ->
                                    val msg = room.chat[idx]
                                    Text(
                                        text = "${msg.username}: ${msg.text}",
                                        color = Color.White.copy(alpha = 0.9f),
                                        fontSize = 12.sp
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = wpChatInput,
                                    onValueChange = { wpChatInput = it },
                                    placeholder = { Text("Chat...") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(onClick = {
                                    com.example.novastreammobile.data.sync.WatchPartyManager.sendChat(context, wpChatInput)
                                    wpChatInput = ""
                                }) { Text("Send") }
                            }
                        }
                    }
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
                    controlsInteractTrigger++
                    Toast.makeText(context, "Controls Unlocked", Toast.LENGTH_SHORT).show()
                },
                shape = RoundedCornerShape(22.dp),
                color = Color(0xEE0E0F17),
                border = androidx.compose.foundation.BorderStroke(1.5.dp, playerAccent)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "Unlock Controls",
                        tint = playerAccent,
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
                        color = playerAccent,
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
                            tint = playerAccent,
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
                        color = playerAccent,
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
                            colors = ButtonDefaults.buttonColors(containerColor = playerAccent),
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
                colors = ButtonDefaults.buttonColors(containerColor = playerAccent),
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

        // Modal Bottom Sheet: Video Quality Selector
        if (showQualitySheet) {
            val videoVariants = remember(playerTracks) {
                val found = mutableListOf<Triple<androidx.media3.common.TrackGroup, Int, Int>>()
                playerTracks?.groups?.forEach { group ->
                    if (group.type == C.TRACK_TYPE_VIDEO) {
                        for (i in 0 until group.length) {
                            val h = group.getTrackFormat(i).height
                            if (h > 0 && found.none { it.third == h }) {
                                found.add(Triple(group.mediaTrackGroup, i, h))
                            }
                        }
                    }
                }
                found.sortedByDescending { it.third }
            }

            ModalBottomSheet(
                onDismissRequest = { showQualitySheet = false },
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
                        text = "Video Quality",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    TrackOptionRow(
                        label = "Auto (Adaptive)",
                        isSelected = selectedQualityLabel == "Auto",
                        onClick = {
                            selectedQualityLabel = "Auto"
                            exoPlayer?.let { p ->
                                p.trackSelectionParameters = p.trackSelectionParameters
                                    .buildUpon()
                                    .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                                    .setMaxVideoSize(Int.MAX_VALUE, Int.MAX_VALUE)
                                    .build()
                            }
                            showQualitySheet = false
                            Toast.makeText(context, "Quality set to Auto", Toast.LENGTH_SHORT).show()
                        }
                    )

                    if (videoVariants.size > 1) {
                        videoVariants.forEach { (group, trackIdx, height) ->
                            val label = "${height}p"
                            TrackOptionRow(
                                label = label,
                                isSelected = selectedQualityLabel == label,
                                onClick = {
                                    selectedQualityLabel = label
                                    exoPlayer?.let { p ->
                                        p.trackSelectionParameters = p.trackSelectionParameters
                                            .buildUpon()
                                            .setOverrideForType(TrackSelectionOverride(group, trackIdx))
                                            .setMaxVideoSize(Int.MAX_VALUE, Int.MAX_VALUE)
                                            .build()
                                    }
                                    showQualitySheet = false
                                    Toast.makeText(context, "Quality switched to $label", Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                    } else {
                        val presets = listOf(
                            Triple("1080p", 1920, 1080),
                            Triple("720p", 1280, 720),
                            Triple("480p", 854, 480),
                            Triple("360p", 640, 360)
                        )
                        presets.forEach { (label, w, h) ->
                            TrackOptionRow(
                                label = label,
                                isSelected = selectedQualityLabel == label,
                                onClick = {
                                    selectedQualityLabel = label
                                    exoPlayer?.let { p ->
                                        p.trackSelectionParameters = p.trackSelectionParameters
                                            .buildUpon()
                                            .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                                            .setMaxVideoSize(w, h)
                                            .build()
                                    }
                                    showQualitySheet = false
                                    Toast.makeText(context, "Max quality capped at $label", Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                    }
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
                                .background(if (isSelected) playerAccent.copy(alpha = 0.15f) else Color.Transparent)
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (spd == 1.0f) "1.0x (Normal)" else "${spd}x",
                                color = if (isSelected) playerAccent else Color.White,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 15.sp
                            )
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = playerAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // #004 + Auto-Rotate Modal Bottom Sheet: Zoom / Crop Presets & Auto-Rotate
        if (showCropSheet) {
            ModalBottomSheet(
                onDismissRequest = { showCropSheet = false },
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Screen Crop & Rotation",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        if (pinchScale > 1.02f) {
                            TextButton(
                                onClick = {
                                    pinchScale = 1f
                                    pinchPanX = 0f
                                    pinchPanY = 0f
                                }
                            ) {
                                Text("Reset ${(pinchScale * 100).toInt()}%", color = playerAccent, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Tip: Pinch with two fingers on video to zoom freely",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    PlayerCropMode.entries.forEach { preset ->
                        val isSelected = cropMode == preset
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .bounceClick {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    cropMode = preset
                                    pinchScale = 1f
                                    pinchPanX = 0f
                                    pinchPanY = 0f
                                    showCropSheet = false
                                    Toast.makeText(context, "Crop: ${preset.label}", Toast.LENGTH_SHORT).show()
                                }
                                .background(if (isSelected) playerAccent.copy(alpha = 0.15f) else Color.Transparent)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = preset.label,
                                color = if (isSelected) playerAccent else Color.White,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 15.sp
                            )
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = playerAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = Color.White.copy(alpha = 0.1f)
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                val next = !autoLandscapeEnabled
                                autoLandscapeEnabled = next
                                manuallyCollapsedToPortrait = !next
                                UserPreferences.setPlayerAutoRotate(context, next)
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Auto Fullscreen Landscape",
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "Netflix-style: open in fullscreen landscape, exit to portrait",
                                color = Color.White.copy(alpha = 0.6f),
                                fontSize = 12.sp
                            )
                        }
                        Switch(
                            checked = autoLandscapeEnabled,
                            onCheckedChange = { next ->
                                autoLandscapeEnabled = next
                                manuallyCollapsedToPortrait = !next
                                UserPreferences.setPlayerAutoRotate(context, next)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = playerAccent
                            )
                        )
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
                            color = if (isAudioTab) playerAccent else Color.Transparent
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
                            color = if (isSubTab) playerAccent else Color.Transparent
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
                                color = playerAccent,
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
                                    color = if (isSubSelected) playerAccent.copy(alpha = 0.2f) else Color(0x661A1C28),
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        if (isSubSelected) playerAccent else CinemaBorder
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
                                                color = if (isSubSelected) playerAccent else Color.White.copy(alpha = 0.5f)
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
                                    color = if (isDubSelected) playerAccent.copy(alpha = 0.2f) else Color(0x661A1C28),
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        if (isDubSelected) playerAccent else CinemaBorder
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
                                                color = if (isDubSelected) playerAccent else Color.White.copy(alpha = 0.5f)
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
                                color = playerAccent,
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
                                    color = playerAccent,
                                    letterSpacing = 1.sp
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                TrackOptionRow(
                                    label = "Off (Subtitles Disabled)",
                                    isSelected = selectedSubtitleTrackUrl == null,
                                    onClick = {
                                        selectedSubtitleTrackUrl = null
                                        applySubtitleTrackSelection(exoPlayer, null, subtitleList)
                                    }
                                )
                                val defaultSub = subtitleList.firstOrNull {
                                    it.lang.contains("English", ignoreCase = true) ||
                                        it.lang.equals("en", ignoreCase = true) ||
                                        it.lang.equals("eng", ignoreCase = true)
                                } ?: subtitleList.firstOrNull()
                                subtitleList.forEach { track ->
                                    val isSelected = selectedSubtitleTrackUrl == track.url ||
                                        (selectedSubtitleTrackUrl == "default" && track == defaultSub)
                                    TrackOptionRow(
                                        label = track.lang,
                                        isSelected = isSelected,
                                        onClick = {
                                            selectedSubtitleTrackUrl = track.url
                                            applySubtitleTrackSelection(exoPlayer, track.url, subtitleList)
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
                                    color = playerAccent,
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
                                            color = if (isSelected) playerAccent.copy(alpha = 0.25f) else Color(0x661A1C28),
                                            border = androidx.compose.foundation.BorderStroke(
                                                1.dp,
                                                if (isSelected) playerAccent else CinemaBorder
                                            )
                                        ) {
                                            Text(
                                                text = label,
                                                fontSize = 11.5.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                color = if (isSelected) playerAccent else Color.White.copy(alpha = 0.7f),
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
                                            color = if (isSelected) playerAccent.copy(alpha = 0.25f) else Color(0x661A1C28),
                                            border = androidx.compose.foundation.BorderStroke(
                                                1.dp,
                                                if (isSelected) playerAccent else CinemaBorder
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
                                                    color = if (isSelected) playerAccent else Color.White.copy(alpha = 0.7f)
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
                                            color = if (isSelected) playerAccent.copy(alpha = 0.25f) else Color(0x661A1C28),
                                            border = androidx.compose.foundation.BorderStroke(
                                                1.dp,
                                                if (isSelected) playerAccent else CinemaBorder
                                            )
                                        ) {
                                            Text(
                                                text = label,
                                                fontSize = 11.5.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                color = if (isSelected) playerAccent else Color.White.copy(alpha = 0.7f),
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
                                            color = if (isSelected) playerAccent.copy(alpha = 0.25f) else Color(0x661A1C28),
                                            border = androidx.compose.foundation.BorderStroke(
                                                1.dp,
                                                if (isSelected) playerAccent else CinemaBorder
                                            )
                                        ) {
                                            Text(
                                                text = label,
                                                fontSize = 11.5.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                color = if (isSelected) playerAccent else Color.White.copy(alpha = 0.7f),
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
    val playerAccent = if (NovaTheme.colors.isLight) NovaTheme.colors.primaryContainer else NovaTheme.colors.primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .background(if (isSelected) playerAccent.copy(alpha = 0.15f) else Color.Transparent)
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
                tint = playerAccent,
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
    val playerAccent = if (NovaTheme.colors.isLight) NovaTheme.colors.primaryContainer else NovaTheme.colors.primary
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
                                playerAccent.copy(alpha = 0.35f),
                                Color.Transparent
                            )
                        )
                    )
                    .border(2.dp, playerAccent.copy(alpha = 0.8f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = playerAccent,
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
                color = playerAccent,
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
    val playerAccent = if (NovaTheme.colors.isLight) NovaTheme.colors.primaryContainer else NovaTheme.colors.primary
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
                    colors = ButtonDefaults.buttonColors(containerColor = playerAccent),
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
