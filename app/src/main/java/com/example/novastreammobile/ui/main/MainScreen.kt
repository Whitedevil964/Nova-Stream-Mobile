package com.example.novastreammobile.ui.main

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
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
import com.example.novastreammobile.theme.CinemaAccent
import com.example.novastreammobile.theme.CinemaElevated
import com.example.novastreammobile.ui.components.AmbientBackground
import com.example.novastreammobile.ui.detail.AnimeDetailScreen
import com.example.novastreammobile.ui.discover.DiscoverScreen
import com.example.novastreammobile.ui.hindi.HindiDetailScreen
import com.example.novastreammobile.ui.hindi.HindiDubScreen
import com.example.novastreammobile.ui.library.LibraryScreen
import com.example.novastreammobile.ui.player.PlayerScreen
import com.example.novastreammobile.ui.settings.SettingsScreen
import com.example.novastreammobile.ui.stats.StatsScreen

sealed class AppScreen {
    object MainFeed : AppScreen()
    data class Detail(val animeId: String, val title: String, val poster: String) : AppScreen()
    data class Player(
        val animeId: String,
        val title: String,
        val episodeNumber: Int,
        val localFilePath: String? = null,
        val posterUrl: String? = null,
        val initialSeekMs: Long = 0L,
        val alternativeTitle: String? = null
    ) : AppScreen()
    data class HindiDetail(val item: HindiAnimeItem) : AppScreen()
    data class HindiPlayer(
        val episodes: List<HindiEpisode>,
        val currentIndex: Int,
        val animeTitle: String,
        val posterUrl: String
    ) : AppScreen()
}

@Composable
fun MainScreen(
    modifier: Modifier = Modifier
) {
    val initialDeepLink = com.example.novastreammobile.MainActivity.pendingDeepLink.value
    var currentScreen by remember { mutableStateOf<AppScreen>(initialDeepLink ?: AppScreen.MainFeed) }
    var selectedItem by remember { mutableIntStateOf(0) }
    val items = listOf("Discover", "Hindi", "Library", "Stats", "Settings")
    val icons = listOf(Icons.Filled.Home, Icons.Filled.Translate, Icons.AutoMirrored.Filled.List, Icons.Filled.Star, Icons.Filled.Settings)

    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val networkMonitor = remember { NetworkMonitor(context) }
    val isOnline by networkMonitor.isOnline.collectAsState(initial = true)

    // Current selected anime details for back navigation from Player
    var currentDetailAnime by remember { mutableStateOf<AppScreen.Detail?>(initialDeepLink) }
    var currentHindiDetail by remember { mutableStateOf<AppScreen.HindiDetail?>(null) }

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
                    color = Color(0xF01A150F),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFF59E0B)),
                    shadowElevation = 8.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WifiOff,
                            contentDescription = "Offline",
                            tint = Color(0xFFF59E0B),
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "You are offline",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "Showing downloaded episodes",
                                fontSize = 11.sp,
                                color = Color.White.copy(alpha = 0.7f)
                            )
                        }
                        Button(
                            onClick = {
                                selectedItem = 2
                                currentScreen = AppScreen.MainFeed
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF59E0B)),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Text(
                                text = "Downloads",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.Black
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
                    // Any -> Player: slide up from bottom
                    targetState is AppScreen.Player -> {
                        (slideInVertically(animationSpec = tween(320), initialOffsetY = { it / 2 }) + fadeIn(tween(280)))
                            .togetherWith(fadeOut(animationSpec = tween(200)))
                    }
                    // Player -> Any: slide down to bottom
                    initialState is AppScreen.Player -> {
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
                            onPlayEpisode = { episodes, idx, animeTitle, poster ->
                                currentHindiDetail = screen
                                currentScreen = AppScreen.HindiPlayer(
                                    episodes = episodes,
                                    currentIndex = idx,
                                    animeTitle = animeTitle,
                                    posterUrl = poster
                                )
                            }
                        )
                    }
                }

                is AppScreen.HindiPlayer -> {
                    val startEp = screen.episodes.getOrNull(screen.currentIndex)?.number ?: 1
                    key(screen.animeTitle, startEp) {
                        PlayerScreen(
                            animeId = "hindi_${screen.animeTitle}",
                            title = screen.animeTitle,
                            episodeNumber = startEp,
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
                        bottomBar = {
                            // Floating Cinema Navbar (Clean translucent glass with sharp icons)
                            Box(
                                modifier = Modifier
                                    .navigationBarsPadding()
                                    .padding(horizontal = 20.dp, vertical = 8.dp)
                                    .clip(RoundedCornerShape(28.dp))
                                    .background(Color(0xEE0E0F17))
                                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(28.dp))
                            ) {
                                NavigationBar(
                                    containerColor = Color.Transparent,
                                    tonalElevation = 0.dp
                                ) {
                                    items.forEachIndexed { index, item ->
                                        val isSelected = selectedItem == index
                                        val iconScale by animateFloatAsState(
                                            targetValue = if (isSelected) 1.15f else 1.0f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                stiffness = Spring.StiffnessMedium
                                            ),
                                            label = "navIconScale"
                                        )
                                        NavigationBarItem(
                                            icon = {
                                                Icon(
                                                    imageVector = icons[index],
                                                    contentDescription = item,
                                                    tint = if (isSelected) Color.White else Color.White.copy(alpha = 0.45f),
                                                    modifier = Modifier.scale(iconScale)
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = item,
                                                    fontSize = 10.sp,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (isSelected) Color.White else Color.White.copy(alpha = 0.45f)
                                                )
                                            },
                                            selected = isSelected,
                                            onClick = {
                                                if (selectedItem != index) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    selectedItem = index
                                                }
                                            },
                                            colors = NavigationBarItemDefaults.colors(
                                                indicatorColor = CinemaAccent.copy(alpha = 0.35f),
                                                selectedIconColor = Color.White,
                                                unselectedIconColor = Color.White.copy(alpha = 0.45f)
                                            )
                                        )
                                    }
                                }
                            }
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
                                    1 -> HindiDubScreen(
                                        onAnimeClick = { item ->
                                            val detail = AppScreen.HindiDetail(item)
                                            currentHindiDetail = detail
                                            currentScreen = detail
                                        }
                                    )
                                    2 -> LibraryScreen(
                                        onAnimeClick = { id, title, image ->
                                            val detail = AppScreen.Detail(
                                                animeId = id,
                                                title = title,
                                                poster = image
                                            )
                                            currentDetailAnime = detail
                                            currentScreen = detail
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
                                        onPlayEpisode = { id, title, ep, poster, seekMs ->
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
                                    3 -> StatsScreen()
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

