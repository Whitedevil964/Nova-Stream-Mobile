package com.example.novastreammobile.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.novastreammobile.BuildConfig
import com.example.novastreammobile.R
import com.example.novastreammobile.data.download.NovaStreamDownloadService
import com.example.novastreammobile.data.hindi.HindiAnimeItem
import com.example.novastreammobile.data.hindi.HindiAnimeRepository
import com.example.novastreammobile.data.local.AnimeEntity
import com.example.novastreammobile.data.local.UserPreferences
import com.example.novastreammobile.data.sync.AuthUserState
import com.example.novastreammobile.di.ServiceLocator
import com.example.novastreammobile.theme.NovaTheme
import com.example.novastreammobile.theme.NovaThemePreset
import com.example.novastreammobile.theme.NovaThemeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Stitch App Shell Top Header consistent across all primary tabs.
 */
@Composable
fun NovaTopBar(
    hasUpdateBadge: Boolean,
    isSearchActive: Boolean,
    signedInUser: AuthUserState?,
    onSearchClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    onProfileClick: () -> Unit
) {
    val colors = NovaTheme.colors
    Surface(
        color = colors.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left: App brand mark + title
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_novastream_logo),
                    contentDescription = "NovaStream",
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, colors.outlineVariant, RoundedCornerShape(8.dp))
                )
                Text(
                    text = "NovaStream",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.onSurface,
                    letterSpacing = (-0.3).sp
                )
                if (BuildConfig.IS_BETA) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = colors.secondaryContainer
                    ) {
                        Text(
                            text = "BETA",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = colors.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Right: Search toggle, Update/Notification Bell, Account & Theme Chip
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (isSearchActive) colors.primaryContainer else Color.Transparent,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onSearchClick)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = "Search",
                            tint = if (isSearchActive) colors.onPrimaryContainer else colors.onSurface,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onNotificationsClick),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Notifications,
                        contentDescription = "Updates & Notifications",
                        tint = colors.onSurface,
                        modifier = Modifier.size(21.dp)
                    )
                    if (hasUpdateBadge) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 6.dp, end = 6.dp)
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(colors.secondary)
                                .border(1.5.dp, colors.surface, CircleShape)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surfaceContainerHigh,
                    border = BorderStroke(1.dp, colors.outlineVariant),
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onProfileClick)
                ) {
                    Row(
                        modifier = Modifier.padding(start = 5.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val photo = signedInUser?.photoUrl
                        if (!photo.isNullOrBlank()) {
                            AsyncImage(
                                model = photo,
                                contentDescription = "Profile",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.tertiary),
                                contentAlignment = Alignment.Center
                            ) {
                                val initial = signedInUser?.displayName?.firstOrNull()?.uppercaseChar()?.toString()
                                if (initial != null) {
                                    Text(
                                        text = initial,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.onTertiary
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.Person,
                                        contentDescription = "Account",
                                        tint = colors.onTertiary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                        Icon(
                            imageVector = Icons.Filled.ArrowDropDown,
                            contentDescription = "Theme & Account",
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Clean Material-3 Stitch bottom navigation bar with active tonal pill indicator.
 */
@Composable
fun NovaBottomNavBar(
    items: List<String>,
    icons: List<ImageVector>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    val colors = NovaTheme.colors
    Surface(
        color = colors.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            HorizontalDivider(thickness = 1.dp, color = colors.outlineVariant.copy(alpha = 0.7f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .height(66.dp)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                items.forEachIndexed { index, label ->
                    val isSelected = selectedIndex == index
                    val pillColor by animateColorAsState(
                        targetValue = if (isSelected) colors.primary.copy(alpha = 0.16f) else Color.Transparent,
                        animationSpec = tween(180),
                        label = "navPill"
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(onClick = { onSelect(index) }),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .background(pillColor)
                                .padding(horizontal = 14.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icons[index],
                                contentDescription = label,
                                tint = if (isSelected) colors.primary else colors.onSurfaceVariant,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = label,
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            softWrap = false,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) colors.onSurface else colors.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

/**
 * Stitch Segmented Pill Tab Row (max 3-4 options, used across Library, Stats, and Discover).
 */
@Composable
fun NovaSegmentedTabs(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NovaTheme.colors
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.surfaceContainerHigh,
        border = BorderStroke(1.dp, colors.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            options.forEachIndexed { idx, label ->
                val active = idx == selectedIndex
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (active) colors.surfaceContainerLowest else Color.Transparent,
                    shadowElevation = if (active) 1.dp else 0.dp,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelect(idx) }
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            fontSize = 12.5.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = if (active) colors.onSurface else colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * Clean Stitch Section Header with optional "See all" action or accent tag.
 */
@Composable
fun NovaSectionHeader(
    title: String,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = NovaTheme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!actionLabel.isNullOrBlank()) {
            Text(
                text = actionLabel,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.primary,
                modifier = if (onActionClick != null) {
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onActionClick)
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                } else Modifier
            )
        }
    }
}

/**
 * Minimalist 2:3 Poster Card following Stitch rules: 1px hairline border + max 2 text lines below.
 */
@Composable
fun NovaPosterCard(
    title: String,
    subtitle: String,
    posterUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    countdownBadge: String? = null
) {
    val colors = NovaTheme.colors
    Column(
        modifier = modifier
            .bounceClick(onLongClick = onLongClick) { onClick() }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surfaceContainer)
                .border(1.dp, colors.outlineVariant, RoundedCornerShape(10.dp))
        ) {
            AsyncImage(
                model = posterUrl,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            // Subtle bottom gradient only to frame the image cleanly
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(28.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.25f))
                        )
                    )
            )
            // Live next-episode countdown pill
            if (!countdownBadge.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xE6059669),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(6.dp)
                ) {
                    Text(
                        text = countdownBadge,
                        color = Color.White,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = title,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            fontSize = 11.sp,
            color = colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Quick Theme & Profile Switcher Modal Bottom Sheet opened from the top-right profile chip.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NovaQuickProfileThemeSheet(
    signedInUser: AuthUserState?,
    onOpenAccountSettings: () -> Unit,
    onOpenStats: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = NovaTheme.colors
    val context = LocalContext.current
    val currentPreset = NovaThemeState.preset
    val oledEnabled = NovaThemeState.oledBlack

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceContainerLow,
        contentColor = colors.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Profile Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surfaceContainer,
                border = BorderStroke(1.dp, colors.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (!signedInUser?.photoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = signedInUser?.photoUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Person,
                                contentDescription = null,
                                tint = colors.onPrimaryContainer
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = signedInUser?.displayName ?: "Local Guest Profile",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = signedInUser?.email ?: "Sign in inside Settings for Google Drive backup",
                            fontSize = 12.sp,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    FilledTonalButton(
                        onClick = {
                            onDismiss()
                            onOpenAccountSettings()
                        },
                        shape = RoundedCornerShape(99.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = if (signedInUser != null) "Manage" else "Sign In",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Stitch Theme Picker
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "App Theme",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    NovaThemePreset.entries.forEach { preset ->
                        val selected = preset == currentPreset
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) colors.primaryContainer.copy(alpha = 0.25f) else colors.surfaceContainer,
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) colors.primary else colors.outlineVariant
                            ),
                            modifier = Modifier
                                .width(136.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { NovaThemeState.selectPreset(context, preset) }
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clip(CircleShape)
                                                .background(preset.swatchSurface)
                                                .border(1.dp, colors.outlineVariant, CircleShape)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clip(CircleShape)
                                                .background(preset.swatchPrimary)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clip(CircleShape)
                                                .background(preset.swatchSecondary)
                                        )
                                    }
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = "Selected",
                                            tint = colors.primary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = preset.displayName,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (preset.isLight) "Light" else "Dark",
                                    fontSize = 10.5.sp,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (!currentPreset.isLight) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.surfaceContainer,
                        border = BorderStroke(1.dp, colors.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "Pure Black (AMOLED)",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.onSurface
                                )
                                Text(
                                    text = "Saves battery on OLED screens",
                                    fontSize = 11.sp,
                                    color = colors.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = oledEnabled,
                                onCheckedChange = { NovaThemeState.setOled(context, it) }
                            )
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenStats()
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(99.dp)
                ) {
                    Text("My Stats & Wrapped", fontSize = 12.5.sp)
                }
                Button(
                    onClick = {
                        onDismiss()
                        onOpenAccountSettings()
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(99.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary
                    )
                ) {
                    Text("All Settings", fontSize = 12.5.sp)
                }
            }
        }
    }
}

/**
 * Target payload for the desktop right-click style hold menu on any anime tile.
 */
data class AnimeContextMenuTarget(
    val animeId: String,
    val title: String,
    val subtitle: String = "",
    val posterUrl: String? = null,
    val totalEpisodes: Int = 0,
    val isHindi: Boolean = false,
    val hindiItem: HindiAnimeItem? = null
)

/**
 * Desktop right-click style quick-action context menu triggered by holding any anime tile.
 */
@Composable
fun NovaAnimeContextMenu(
    target: AnimeContextMenuTarget,
    onDismiss: () -> Unit,
    onOpenDetails: () -> Unit,
    onPlayEpisode: ((episodeNumber: Int, seekMs: Long) -> Unit)? = null,
    onRemoveFromContinueWatching: (() -> Unit)? = null
) {
    val colors = NovaTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val savedEntry by ServiceLocator.animeRepository.getAnimeFlow(target.animeId).collectAsState(initial = null)
    var suggestedEpisode by remember(target.animeId) { mutableIntStateOf(1) }
    var suggestedSeekMs by remember(target.animeId) { mutableLongStateOf(0L) }

    LaunchedEffect(target.animeId, savedEntry?.watchedEpisodes) {
        withContext(Dispatchers.IO) {
            try {
                val allHistory = com.example.novastreammobile.data.local.AppDatabase
                    .getDatabase(context)
                    .watchHistoryDao()
                    .getAllHistorySnapshot()
                    .filter { it.animeId == target.animeId }
                    .sortedByDescending { it.updatedAt }
                val latest = allHistory.firstOrNull()
                if (latest != null) {
                    if (!latest.isWatched && latest.progressTime > 5f) {
                        suggestedEpisode = latest.episodeNumber.coerceAtLeast(1)
                        suggestedSeekMs = (latest.progressTime * 1000L).toLong()
                    } else {
                        val nextEp = latest.episodeNumber + 1
                        val cap = savedEntry?.totalEpisodes?.takeIf { it > 0 } ?: target.totalEpisodes
                        suggestedEpisode = if (cap > 0) nextEp.coerceAtMost(cap) else nextEp
                        suggestedSeekMs = 0L
                    }
                } else if ((savedEntry?.watchedEpisodes ?: 0) > 0) {
                    val watched = savedEntry!!.watchedEpisodes
                    val cap = savedEntry!!.totalEpisodes
                    suggestedEpisode = if (cap > 0) (watched + 1).coerceAtMost(cap) else (watched + 1)
                    suggestedSeekMs = 0L
                }
            } catch (_: Exception) {}
        }
    }

    fun saveWatchlistStatus(statusKey: String, label: String) {
        scope.launch(Dispatchers.IO) {
            target.hindiItem?.let {
                UserPreferences.saveHindiItemMeta(context, it)
            }
            val current = ServiceLocator.animeRepository.getAnime(target.animeId)
            val entry = current?.copy(
                status = statusKey,
                updatedAt = System.currentTimeMillis()
            ) ?: AnimeEntity(
                id = target.animeId,
                title = target.title,
                provider = target.hindiItem?.let { HindiAnimeRepository.encodeProviderMeta(it) } ?: "jikan",
                poster = target.posterUrl,
                status = statusKey,
                totalEpisodes = target.totalEpisodes,
                watchedEpisodes = 0,
                genres = null,
                addedAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
            ServiceLocator.animeRepository.upsertAnime(entry)
            withContext(Dispatchers.Main) {
                Toast.makeText(context, "${target.title} → $label", Toast.LENGTH_SHORT).show()
            }
        }
        onDismiss()
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = colors.surfaceContainerLow,
            border = BorderStroke(1.dp, colors.outlineVariant),
            tonalElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 340.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header: Compact Poster + Title + Library Status Pill
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surfaceContainer)
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AsyncImage(
                        model = target.posterUrl,
                        contentDescription = target.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .width(46.dp)
                            .height(66.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.dp, colors.outlineVariant, RoundedCornerShape(8.dp))
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = target.title,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (target.subtitle.isNotBlank()) {
                            Text(
                                text = target.subtitle,
                                fontSize = 11.5.sp,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        val statusBadge = when (savedEntry?.status?.lowercase()) {
                            "watching" -> "In Library · Watching"
                            "completed" -> "In Library · Completed"
                            "plan_to_watch" -> "In Library · Plan to Watch"
                            else -> if (target.isHindi) "Hindi Dub" else "Quick Actions"
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (savedEntry != null) colors.primaryContainer else colors.surfaceContainerHigh
                        ) {
                            Text(
                                text = statusBadge,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (savedEntry != null) colors.onPrimaryContainer else colors.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close",
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                HorizontalDivider(color = colors.outlineVariant)

                // Play / Resume Action
                if (!target.isHindi && onPlayEpisode != null) {
                    ContextMenuActionRow(
                        icon = Icons.Filled.PlayArrow,
                        iconTint = colors.primary,
                        title = if (suggestedSeekMs > 0L) "Resume Episode $suggestedEpisode" else if (suggestedEpisode > 1) "Play Episode $suggestedEpisode" else "Watch Episode 1",
                        subtitle = if (suggestedSeekMs > 0L) "Continues from saved timestamp" else "Start streaming immediately",
                        onClick = {
                            onDismiss()
                            onPlayEpisode(suggestedEpisode, suggestedSeekMs)
                        }
                    )
                    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.55f))
                }

                // View Details
                ContextMenuActionRow(
                    icon = Icons.Filled.Info,
                    iconTint = colors.onSurface,
                    title = if (target.isHindi) "Open Episodes & Hindi Streams" else "View Anime Details",
                    subtitle = "Synopsis, episodes & cast/servers",
                    onClick = {
                        onDismiss()
                        onOpenDetails()
                    }
                )

                if (onRemoveFromContinueWatching != null) {
                    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.55f))
                    ContextMenuActionRow(
                        icon = Icons.Filled.Close,
                        iconTint = colors.error,
                        title = "Remove from Continue Watching",
                        subtitle = "Clears resume progress from this shelf",
                        onClick = {
                            onDismiss()
                            onRemoveFromContinueWatching()
                        }
                    )
                }

                // Download Ep Action (for standard catalog titles)
                if (!target.isHindi) {
                    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.55f))
                    ContextMenuActionRow(
                        icon = Icons.Filled.Download,
                        iconTint = colors.tertiary,
                        title = "Download Episode $suggestedEpisode",
                        subtitle = "Save offline in background",
                        onClick = {
                            NovaStreamDownloadService.startDownload(
                                context = context,
                                animeId = target.animeId,
                                animeTitle = target.title,
                                episodeNumber = suggestedEpisode,
                                posterUrl = target.posterUrl,
                                audioLanguage = UserPreferences.getPreferredAudioLanguage(context)
                            )
                            Toast.makeText(context, "Downloading ${target.title} Ep $suggestedEpisode", Toast.LENGTH_SHORT).show()
                            onDismiss()
                        }
                    )
                }

                HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.55f))

                // Quick Status Switcher Row (PC right-click style quick tags)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                imageVector = if (savedEntry != null) Icons.Filled.BookmarkAdded else Icons.Filled.BookmarkBorder,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (savedEntry != null) "Watchlist Status" else "Add to Watchlist",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onSurface
                            )
                        }
                        if (savedEntry != null) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        scope.launch(Dispatchers.IO) {
                                            ServiceLocator.animeRepository.deleteAnime(target.animeId)
                                            withContext(Dispatchers.Main) {
                                                Toast.makeText(context, "Removed from Watchlist", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                        onDismiss()
                                    }
                                    .padding(horizontal = 6.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteOutline,
                                    contentDescription = "Remove",
                                    tint = colors.error,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text("Remove", fontSize = 11.sp, color = colors.error, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            Triple("watching", "Watching", colors.primaryContainer),
                            Triple("plan_to_watch", "Plan", colors.secondaryContainer),
                            Triple("completed", "Completed", colors.tertiaryContainer)
                        ).forEach { (statusKey, label, activeBg) ->
                            val isSelected = savedEntry?.status?.equals(statusKey, ignoreCase = true) == true
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) activeBg else colors.surfaceContainer,
                                border = BorderStroke(1.dp, if (isSelected) colors.primary else colors.outlineVariant),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { saveWatchlistStatus(statusKey, label) }
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.55f))

                // Bottom Footer: Copy Title & Share
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Anime Title", target.title))
                            Toast.makeText(context, "Copied \"${target.title}\"", Toast.LENGTH_SHORT).show()
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy Title", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    TextButton(
                        onClick = {
                            val shareText = "Check out \"${target.title}\" on NovaStream!"
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share Anime"))
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ContextMenuActionRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val colors = NovaTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(colors.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(18.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface
            )
            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = colors.onSurfaceVariant
            )
        }
    }
}
