package com.example.novastreammobile.ui.main

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.zIndex
import com.example.novastreammobile.data.hindi.HindiAnimeItem
import com.example.novastreammobile.data.hindi.HindiEpisode
import com.example.novastreammobile.data.network.NetworkMonitor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.novastreammobile.BuildConfig
import com.example.novastreammobile.data.local.UserPreferences
import com.example.novastreammobile.theme.NovaTheme
import com.example.novastreammobile.ui.components.AmbientBackground
import com.example.novastreammobile.ui.components.NovaBottomNavBar
import com.example.novastreammobile.ui.components.NovaQuickProfileThemeSheet
import com.example.novastreammobile.ui.components.NovaTopBar
import com.example.novastreammobile.ui.components.OnboardingDialog
import com.example.novastreammobile.ui.components.OnboardingMode
import com.example.novastreammobile.ui.detail.AnimeDetailScreen
import kotlinx.coroutines.launch
import com.example.novastreammobile.ui.community.CommunityScreen
import com.example.novastreammobile.ui.discover.DiscoverScreen
import com.example.novastreammobile.ui.hindi.HindiDetailScreen
import com.example.novastreammobile.ui.library.LibraryScreen
import com.example.novastreammobile.ui.player.PlayerScreen
import com.example.novastreammobile.ui.settings.SettingsScreen
import com.example.novastreammobile.ui.stats.StatsScreen
import com.example.novastreammobile.ui.stats.WrappedScreen

sealed class AppScreen {
    object MainFeed : AppScreen()
    object Wrapped : AppScreen()
    data class Detail(val animeId: String, val title: String, val poster: String) : AppScreen()
    data class Player(
        val animeId: String,
        val title: String,
        val episodeNumber: Int,
        val localFilePath: String? = null,
        val externalSubtitleUri: String? = null,
        val posterUrl: String? = null,
        val initialSeekMs: Long = 0L,
        val alternativeTitle: String? = null
    ) : AppScreen()
    data class HindiDetail(val item: HindiAnimeItem) : AppScreen()
    data class HindiPlayer(
        val animeId: String,
        val episodes: List<HindiEpisode>,
        val currentIndex: Int,
        val animeTitle: String,
        val posterUrl: String,
        val localFilePath: String? = null
    ) : AppScreen()
}

@Composable
fun MainScreen(
    modifier: Modifier = Modifier
) {
    val initialDeepLink = com.example.novastreammobile.MainActivity.pendingDeepLink.value
    var currentScreen by remember { mutableStateOf<AppScreen>(initialDeepLink ?: AppScreen.MainFeed) }
    var selectedItem by remember { mutableIntStateOf(0) }
    val items = listOf("Discover", "Library", "Community", "Stats", "Settings")
    val icons = listOf(Icons.Filled.Home, Icons.AutoMirrored.Filled.List, Icons.Filled.Forum, Icons.Filled.Star, Icons.Filled.Settings)

    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val colors = NovaTheme.colors
    val authState by com.example.novastreammobile.data.sync.AuthManager.userState.collectAsState()
    val signedInUser = authState.takeIf { it.isSignedIn }
    val networkMonitor = remember { NetworkMonitor(context) }
    val isOnline by networkMonitor.isOnline.collectAsState(initial = true)

    // Ensure exiting any Player screen smoothly returns the app to Portrait (Netflix-style)
    var wasInPlayer by remember { mutableStateOf(false) }
    LaunchedEffect(currentScreen) {
        val inPlayer = currentScreen is AppScreen.Player || currentScreen is AppScreen.HindiPlayer
        if (inPlayer) {
            wasInPlayer = true
        } else if (wasInPlayer) {
            wasInPlayer = false
            val act = context as? android.app.Activity
            act?.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            kotlinx.coroutines.delay(900)
            if (currentScreen !is AppScreen.Player && currentScreen !is AppScreen.HindiPlayer) {
                act?.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    var showProfileThemeSheet by remember { mutableStateOf(false) }
    var discoverSearchVisible by remember { mutableStateOf(false) }

    // Current selected anime details for back navigation from Player
    var currentDetailAnime by remember { mutableStateOf<AppScreen.Detail?>(initialDeepLink) }
    var currentHindiDetail by remember { mutableStateOf<AppScreen.HindiDetail?>(null) }

    var availableUpdate by remember { mutableStateOf<com.example.novastreammobile.data.sync.AppUpdateInfo?>(null) }
    var hasPendingUpdateBadge by remember { mutableStateOf(false) }
    val openUpdateCheckRequested by com.example.novastreammobile.MainActivity.openUpdateCheckRequested

    val initialSeenCode = remember { UserPreferences.getLastSeenOnboardingVersionCode(context) }
    val guestAlreadyAccepted = remember { UserPreferences.getGuestModeAccepted(context) }
    var showOnboarding by remember {
        mutableStateOf(initialSeenCode == 0 || initialSeenCode < BuildConfig.VERSION_CODE)
    }
    val onboardingMode = remember(initialSeenCode, authState.isSignedIn, guestAlreadyAccepted) {
        if (initialSeenCode == 0 && !authState.isSignedIn && !guestAlreadyAccepted) OnboardingMode.FIRST_LAUNCH else OnboardingMode.UPDATE
    }

    if (showOnboarding) {
        OnboardingDialog(
            mode = onboardingMode,
            authState = authState,
            onCompleted = { showOnboarding = false },
            onNavigateTab = { tabIdx ->
                selectedItem = tabIdx
                currentScreen = AppScreen.MainFeed
            }
        )
    }

    // Show cached pending update immediately on launch + check GitHub Releases every launch (5 min cooldown)
    LaunchedEffect(Unit) {
        com.example.novastreammobile.data.sync.AppUpdateManager.getCachedUpdateIfValid(context)?.let {
            availableUpdate = it
            hasPendingUpdateBadge = true
        }
        val lastCheck = com.example.novastreammobile.data.local.UserPreferences.getLastUpdateCheckTimestamp(context)
        val elapsedMs = System.currentTimeMillis() - lastCheck
        if (elapsedMs > 5 * 60 * 1000L) {
            val res = com.example.novastreammobile.data.sync.AppUpdateManager.checkForUpdate(
                context = context,
                ignoreSkipped = false
            )
            res.getOrNull()?.let {
                availableUpdate = it
                hasPendingUpdateBadge = true
            }
        }
    }

    if (showProfileThemeSheet) {
        NovaQuickProfileThemeSheet(
            signedInUser = signedInUser,
            onOpenAccountSettings = {
                selectedItem = 3
                currentScreen = AppScreen.MainFeed
            },
            onOpenStats = {
                selectedItem = 2
                currentScreen = AppScreen.MainFeed
            },
            onDismiss = { showProfileThemeSheet = false }
        )
    }

    // Handle explicit tap from update notification without cancelling mid-coroutine
    LaunchedEffect(openUpdateCheckRequested) {
        if (!openUpdateCheckRequested) return@LaunchedEffect
        com.example.novastreammobile.data.sync.AppUpdateManager.getCachedUpdateIfValid(
            context = context,
            ignoreSkipped = true
        )?.let { availableUpdate = it }
        val res = com.example.novastreammobile.data.sync.AppUpdateManager.checkForUpdate(
            context = context,
            ignoreSkipped = true
        )
        res.getOrNull()?.let { availableUpdate = it }
        com.example.novastreammobile.MainActivity.openUpdateCheckRequested.value = false
    }

    val pendingHandoff by com.example.novastreammobile.data.sync.RealtimeCloudSyncManager.pendingHandoff.collectAsState()
    val notInPlayer = currentScreen !is AppScreen.Player && currentScreen !is AppScreen.HindiPlayer
    if (!showOnboarding && notInPlayer) {
        pendingHandoff?.let { ho ->
            androidx.compose.material3.AlertDialog(
                onDismissRequest = {
                    com.example.novastreammobile.data.sync.RealtimeCloudSyncManager.dismissHandoff()
                },
                title = {
                    androidx.compose.material3.Text("Resume from ${ho.fromDevice.ifBlank { "PC" }}?")
                },
                text = {
                    val mins = ho.position / 60
                    val secs = ho.position % 60
                    androidx.compose.material3.Text(
                        "${ho.animeTitle} • Episode ${ho.episodeNumber} (${mins}:${secs.toString().padStart(2, '0')})"
                    )
                },
                confirmButton = {
                    androidx.compose.material3.Button(
                        onClick = {
                            com.example.novastreammobile.data.sync.RealtimeCloudSyncManager.dismissHandoff()
                            currentScreen = AppScreen.Player(
                                animeId = ho.animeId,
                                title = ho.animeTitle,
                                episodeNumber = ho.episodeNumber,
                                localFilePath = null,
                                posterUrl = ho.poster,
                                alternativeTitle = ""
                            )
                        }
                    ) {
                        androidx.compose.material3.Text("Resume Now")
                    }
                },
                dismissButton = {
                    androidx.compose.material3.TextButton(
                        onClick = {
                            com.example.novastreammobile.data.sync.RealtimeCloudSyncManager.dismissHandoff()
                        }
                    ) {
                        androidx.compose.material3.Text("Dismiss")
                    }
                }
            )
        }
    }

    if (!showOnboarding) {
        availableUpdate?.let { update ->
            com.example.novastreammobile.ui.components.AppUpdateDialog(
                update = update,
                onDismiss = { availableUpdate = null },
                onSkipVersion = {
                    com.example.novastreammobile.data.local.UserPreferences.setSkippedUpdateVersion(context, update.tagName)
                    availableUpdate = null
                }
            )
        }
    }

    val pendingDeepLink by com.example.novastreammobile.MainActivity.pendingDeepLink
    LaunchedEffect(pendingDeepLink) {
        val link = pendingDeepLink
        if (link != null) {
            currentDetailAnime = link
            currentScreen = link
            com.example.novastreammobile.MainActivity.pendingDeepLink.value = null
        }
    }

    AmbientBackground {
        Box(modifier = Modifier.fillMaxSize()) {
            AnimatedVisibility(
                visible = !isOnline && currentScreen !is AppScreen.Player && currentScreen !is AppScreen.HindiPlayer,
                enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .zIndex(20f)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.surfaceContainerHigh,
                    border = androidx.compose.foundation.BorderStroke(1.dp, colors.secondary),
                    shadowElevation = 6.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WifiOff,
                            contentDescription = "Offline",
                            tint = colors.secondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "You are offline",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface
                            )
                            Text(
                                text = "Showing downloaded episodes",
                                fontSize = 11.sp,
                                color = colors.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = {
                                selectedItem = 1
                                currentScreen = AppScreen.MainFeed
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.secondary,
                                contentColor = colors.onSecondary
                            ),
                            shape = RoundedCornerShape(99.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Text(
                                text = "Downloads",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            AnimatedContent(
            targetState = currentScreen,
            transitionSpec = {
                when {
                    // MainFeed -> Detail: slide in from right
                    initialState is AppScreen.MainFeed && targetState is AppScreen.Detail -> {
                        (slideInHorizontally(animationSpec = tween(320), initialOffsetX = { it }) + fadeIn(tween(280)))
                            .togetherWith(slideOutHorizontally(animationSpec = tween(300), targetOffsetX = { -it / 3 }) + fadeOut(tween(200)))
                    }
                    // Detail -> MainFeed: slide out to right
                    initialState is AppScreen.Detail && targetState is AppScreen.MainFeed -> {
                        (slideInHorizontally(animationSpec = tween(300), initialOffsetX = { -it / 3 }) + fadeIn(tween(280)))
                            .togetherWith(slideOutHorizontally(animationSpec = tween(320), targetOffsetX = { it }) + fadeOut(tween(200)))
                    }
                    // Any -> Player / Wrapped: slide up from bottom
                    targetState is AppScreen.Player || targetState is AppScreen.Wrapped -> {
                        (slideInVertically(animationSpec = tween(320), initialOffsetY = { it / 2 }) + fadeIn(tween(280)))
                            .togetherWith(fadeOut(animationSpec = tween(200)))
                    }
                    // Player / Wrapped -> Any: slide down to bottom
                    initialState is AppScreen.Player || initialState is AppScreen.Wrapped -> {
                        fadeIn(animationSpec = tween(220))
                            .togetherWith(slideOutVertically(animationSpec = tween(300), targetOffsetY = { it / 2 }) + fadeOut(tween(220)))
                    }
                    // Default fallback
                    else -> {
                        fadeIn(animationSpec = tween(250)).togetherWith(fadeOut(animationSpec = tween(250)))
                    }
                }
            },
            label = "ScreenNavigationTransition"
        ) { screen ->
            when (screen) {
                is AppScreen.Wrapped -> {
                    WrappedScreen(
                        onClose = {
                            selectedItem = 2
                            currentScreen = AppScreen.MainFeed
                        }
                    )
                }

                is AppScreen.Detail -> {
                    key(screen.animeId) {
                        AnimeDetailScreen(
                            animeId = screen.animeId,
                            initialTitle = screen.title,
                            initialPoster = screen.poster,
                            onBackClick = {
                                currentDetailAnime = null
                                currentScreen = AppScreen.MainFeed
                            },
                            onPlayEpisode = { ep, resolvedTitle, romajiTitle, localPath ->
                                currentDetailAnime = screen
                                currentScreen = AppScreen.Player(
                                    animeId = screen.animeId,
                                    title = resolvedTitle.ifBlank { screen.title },
                                    episodeNumber = ep,
                                    localFilePath = localPath,
                                    posterUrl = screen.poster,
                                    alternativeTitle = romajiTitle
                                )
                            },
                            onOpenAnime = { nextId, nextTitle, nextPoster ->
                                val nextDetail = AppScreen.Detail(nextId, nextTitle, nextPoster)
                                currentDetailAnime = nextDetail
                                currentScreen = nextDetail
                            },
                            onSwitchToHindi = { hItem ->
                                val hDetail = AppScreen.HindiDetail(hItem)
                                currentHindiDetail = hDetail
                                currentScreen = hDetail
                            }
                        )
                    }
                }

                is AppScreen.Player -> {
                    key(screen.animeId, screen.episodeNumber) {
                        PlayerScreen(
                            animeId = screen.animeId,
                            title = screen.title,
                            episodeNumber = screen.episodeNumber,
                            localFilePath = screen.localFilePath,
                            externalSubtitleUri = screen.externalSubtitleUri,
                            posterUrl = screen.posterUrl,
                            initialSeekMs = screen.initialSeekMs,
                            alternativeTitle = screen.alternativeTitle,
                            onBackClick = {
                                currentScreen = currentDetailAnime ?: AppScreen.MainFeed
                            }
                        )
                    }
                }

                is AppScreen.HindiDetail -> {
                    key(screen.item.id) {
                        HindiDetailScreen(
                            item = screen.item,
                            onBackClick = {
                                currentHindiDetail = null
                                currentScreen = AppScreen.MainFeed
                            },
                            onPlayEpisode = { episodes, idx, animeTitle, poster, hindiAnimeId, offlinePath ->
                                currentHindiDetail = screen
                                currentScreen = AppScreen.HindiPlayer(
                                    animeId = hindiAnimeId,
                                    episodes = episodes,
                                    currentIndex = idx,
                                    animeTitle = animeTitle,
                                    posterUrl = poster,
                                    localFilePath = offlinePath
                                )
                            }
                        )
                    }
                }

                is AppScreen.HindiPlayer -> {
                    val startEp = screen.episodes.getOrNull(screen.currentIndex)?.number ?: 1
                    key(screen.animeId, startEp, screen.currentIndex) {
                        PlayerScreen(
                            animeId = screen.animeId,
                            title = screen.animeTitle,
                            episodeNumber = startEp,
                            localFilePath = screen.localFilePath,
                            posterUrl = screen.posterUrl,
                            hindiEpisodes = screen.episodes,
                            hindiInitialIndex = screen.currentIndex,
                            onBackClick = {
                                currentScreen = currentHindiDetail ?: AppScreen.MainFeed
                            }
                        )
                    }
                }

                is AppScreen.MainFeed -> {
                    Scaffold(
                        containerColor = Color.Transparent,
                        topBar = {
                            NovaTopBar(
                                hasUpdateBadge = hasPendingUpdateBadge,
                                isSearchActive = selectedItem == 0 && discoverSearchVisible,
                                signedInUser = signedInUser,
                                onSearchClick = {
                                    if (selectedItem != 0) {
                                        selectedItem = 0
                                        discoverSearchVisible = true
                                    } else {
                                        discoverSearchVisible = !discoverSearchVisible
                                    }
                                },
                                onNotificationsClick = {
                                    val cached = com.example.novastreammobile.data.sync.AppUpdateManager.getCachedUpdateIfValid(
                                        context = context,
                                        ignoreSkipped = true
                                    )
                                    if (cached != null) {
                                        availableUpdate = cached
                                    } else {
                                        coroutineScope.launch {
                                            val res = com.example.novastreammobile.data.sync.AppUpdateManager.checkForUpdate(
                                                context = context,
                                                ignoreSkipped = true
                                            )
                                            val found = res.getOrNull()
                                            if (found != null) {
                                                availableUpdate = found
                                                hasPendingUpdateBadge = true
                                            } else {
                                                hasPendingUpdateBadge = false
                                                android.widget.Toast.makeText(
                                                    context,
                                                    "You're up to date on v${com.example.novastreammobile.BuildConfig.VERSION_NAME}",
                                                    android.widget.Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        }
                                    }
                                },
                                onProfileClick = { showProfileThemeSheet = true }
                            )
                        },
                        bottomBar = {
                            NovaBottomNavBar(
                                items = items,
                                icons = icons,
                                selectedIndex = selectedItem,
                                onSelect = { index ->
                                    if (selectedItem != index) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        selectedItem = index
                                    }
                                }
                            )
                        }
                    ) { innerPadding ->
                        Box(modifier = Modifier.padding(innerPadding)) {
                            AnimatedContent(
                                targetState = selectedItem,
                                transitionSpec = {
                                    fadeIn(animationSpec = tween(220)).togetherWith(fadeOut(animationSpec = tween(180)))
                                },
                                label = "TabSwitchTransition"
                            ) { tabIndex ->
                                when (tabIndex) {
                                    0 -> DiscoverScreen(
                                        isSearchExpanded = discoverSearchVisible,
                                        onSearchExpandedChange = { discoverSearchVisible = it },
                                        onOpenHindiItem = { hItem ->
                                            val hDetail = AppScreen.HindiDetail(hItem)
                                            currentHindiDetail = hDetail
                                            currentScreen = hDetail
                                        },
                                        onAnimeClick = { id, title, image ->
                                            val detail = AppScreen.Detail(
                                                animeId = id,
                                                title = title,
                                                poster = image
                                            )
                                            currentDetailAnime = detail
                                            currentScreen = detail
                                        },
                                        onResumeEpisode = { id, title, ep, poster, seekMs ->
                                            currentDetailAnime = null
                                            currentScreen = AppScreen.Player(
                                                animeId = id,
                                                title = title,
                                                episodeNumber = ep,
                                                posterUrl = poster,
                                                initialSeekMs = seekMs
                                            )
                                        }
                                    )
                                    1 -> LibraryScreen(
                                        onAnimeClick = { id, title, image ->
                                            if (id.startsWith("hindi_")) {
                                                val cached = com.example.novastreammobile.data.local.UserPreferences.getHindiItemMeta(context, id)
                                                if (cached != null) {
                                                    val hDetail = AppScreen.HindiDetail(cached)
                                                    currentHindiDetail = hDetail
                                                    currentScreen = hDetail
                                                } else {
                                                    selectedItem = 0
                                                    currentScreen = AppScreen.MainFeed
                                                }
                                            } else {
                                                val detail = AppScreen.Detail(
                                                    animeId = id,
                                                    title = title,
                                                    poster = image
                                                )
                                                currentDetailAnime = detail
                                                currentScreen = detail
                                            }
                                        },
                                        onPlayOffline = { id, title, ep, path ->
                                            currentDetailAnime = null
                                            currentScreen = AppScreen.Player(
                                                animeId = id,
                                                title = title,
                                                episodeNumber = ep,
                                                localFilePath = path
                                            )
                                        },
                                        onPlayLocalVideo = { localTitle, videoUri, subUri ->
                                            currentDetailAnime = null
                                            currentScreen = AppScreen.Player(
                                                animeId = "local_media",
                                                title = localTitle,
                                                episodeNumber = 1,
                                                localFilePath = videoUri,
                                                externalSubtitleUri = subUri
                                            )
                                        },
                                        onPlayEpisode = { id, title, ep, poster, seekMs ->
                                            if (id.startsWith("hindi_")) {
                                                val cached = com.example.novastreammobile.data.local.UserPreferences.getHindiItemMeta(context, id)
                                                if (cached != null) {
                                                    val hDetail = AppScreen.HindiDetail(cached)
                                                    currentHindiDetail = hDetail
                                                    currentScreen = hDetail
                                                } else {
                                                    selectedItem = 0
                                                    currentScreen = AppScreen.MainFeed
                                                }
                                            } else {
                                                currentDetailAnime = null
                                                currentScreen = AppScreen.Player(
                                                    animeId = id,
                                                    title = title,
                                                    episodeNumber = ep,
                                                    posterUrl = poster,
                                                    initialSeekMs = seekMs
                                                )
                                            }
                                        }
                                    )
                                    2 -> CommunityScreen()
                                    3 -> StatsScreen(
                                        onOpenWrapped = {
                                            currentScreen = AppScreen.Wrapped
                                        },
                                        onAnimeClick = { id, title, image ->
                                            if (id.startsWith("hindi_")) {
                                                val cached = com.example.novastreammobile.data.local.UserPreferences.getHindiItemMeta(context, id)
                                                if (cached != null) {
                                                    val hDetail = AppScreen.HindiDetail(cached)
                                                    currentHindiDetail = hDetail
                                                    currentScreen = hDetail
                                                } else {
                                                    selectedItem = 0
                                                    currentScreen = AppScreen.MainFeed
                                                }
                                            } else {
                                                val detail = AppScreen.Detail(
                                                    animeId = id,
                                                    title = title,
                                                    poster = image
                                                )
                                                currentDetailAnime = detail
                                                currentScreen = detail
                                            }
                                        }
                                    )
                                    4 -> SettingsScreen()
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

