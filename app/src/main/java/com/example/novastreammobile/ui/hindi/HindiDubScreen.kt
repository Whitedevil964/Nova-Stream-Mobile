package com.example.novastreammobile.ui.hindi

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.novastreammobile.data.hindi.HindiAnimeItem
import com.example.novastreammobile.data.hindi.HindiAnimeRepository
import com.example.novastreammobile.theme.NovaTheme
import com.example.novastreammobile.ui.components.AnimeContextMenuTarget
import com.example.novastreammobile.ui.components.NovaAnimeContextMenu
import com.example.novastreammobile.ui.components.NovaPosterCard
import com.example.novastreammobile.ui.components.NovaSectionHeader
import com.example.novastreammobile.ui.components.HindiCatalogSkeletonGrid
import com.example.novastreammobile.ui.components.SearchSkeletonGrid
import com.example.novastreammobile.ui.components.bounceClick

@Composable
fun HindiDubScreen(
    onAnimeClick: (HindiAnimeItem) -> Unit,
    viewModel: HindiDubViewModel = viewModel()
) {
    val colors = NovaTheme.colors
    val context = LocalContext.current
    val catalogState by viewModel.catalogState.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val searchResults by viewModel.searchResults.collectAsState()
    val isSearching by viewModel.isSearching.collectAsState()
    val isLoadingMore by viewModel.isLoadingMore.collectAsState()
    val selectedFilter by viewModel.selectedFilter.collectAsState()
    val showMatureHindi = remember(selectedFilter) {
        com.example.novastreammobile.data.local.UserPreferences.getShowMatureHindi(context)
    }
    androidx.compose.runtime.LaunchedEffect(showMatureHindi, selectedFilter) {
        if (!showMatureHindi && selectedFilter == HindiFilter.MATURE) {
            viewModel.setFilter(HindiFilter.ALL)
        }
    }
    val visibleFilters = remember(showMatureHindi) {
        HindiFilter.entries.filter { showMatureHindi || it != HindiFilter.MATURE }
    }
    val continueWatchingItems by viewModel.continueWatchingItems.collectAsState()
    var contextMenuTarget by remember { mutableStateOf<AnimeContextMenuTarget?>(null) }
    var contextFromContinue by remember { mutableStateOf(false) }

    fun openContextForHindi(item: HindiAnimeItem, fromContinue: Boolean = false) {
        contextFromContinue = fromContinue
        contextMenuTarget = AnimeContextMenuTarget(
            animeId = HindiAnimeRepository.toLibraryId(item),
            title = item.title,
            subtitle = if (item.isMovie) "Movie · Hindi (${item.sourceName})" else "Series · Hindi (${item.sourceName})",
            posterUrl = item.posterUrl,
            isHindi = true,
            hindiItem = item
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Stitch Hindi Dub Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Hindi Dub",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.onSurface
                )
                Text(
                    text = "Official & fan-favorite Hindi audio",
                    fontSize = 12.sp,
                    color = colors.onSurfaceVariant
                )
            }
            val count = (catalogState as? HindiCatalogState.Success)?.items?.size
            Surface(
                shape = RoundedCornerShape(99.dp),
                color = colors.tertiaryContainer
            ) {
                Text(
                    text = if (count != null && count > 0) "$count Titles" else "Hindi Audio",
                    color = colors.onTertiaryContainer,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }

        // Clean Stitch Search Bar
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = colors.surfaceContainerHigh,
            border = BorderStroke(1.dp, if (searchQuery.isNotEmpty()) colors.primary else colors.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .height(46.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = "Search Hindi Anime",
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = "Search Hindi dubbed anime...",
                            color = colors.onSurfaceVariant,
                            fontSize = 14.sp
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { viewModel.onSearchQueryChanged(it) },
                        singleLine = true,
                        textStyle = TextStyle(color = colors.onSurface, fontSize = 14.sp),
                        cursorBrush = SolidColor(colors.primary),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (isSearching) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = colors.primary,
                        strokeWidth = 2.dp
                    )
                } else if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { viewModel.clearSearch() },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Clear Search",
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Filter Chips (All / Series / Movies / 🔞 18+ / Mature)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(bottom = 6.dp)
        ) {
            items(visibleFilters) { filter ->
                val active = selectedFilter == filter
                val isAdult = filter == HindiFilter.MATURE
                val bgColor = when {
                    active && isAdult -> Color(0xFFE11D48)
                    active -> colors.primary
                    else -> colors.surfaceContainerHigh
                }
                val fgColor = if (active) Color.White else colors.onSurfaceVariant
                val borderColor = when {
                    active && isAdult -> Color(0xFFFB7185)
                    active -> colors.primary
                    else -> colors.outlineVariant
                }
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = bgColor,
                    border = BorderStroke(1.dp, borderColor),
                    modifier = Modifier.bounceClick { viewModel.setFilter(filter) }
                ) {
                    Text(
                        text = filter.label,
                        color = fgColor,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }
        }

        if (searchQuery.trim().length >= 2) {
            when {
                isSearching && searchResults.isEmpty() -> HindiCatalogSkeletonGrid()
                searchResults.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "No Hindi titles found for \"$searchQuery\"",
                            color = colors.onSurfaceVariant,
                            fontSize = 14.sp
                        )
                    }
                }
                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(searchResults, key = { it.id }) { item ->
                            HindiAnimeGridCard(
                                item = item,
                                onClick = { onAnimeClick(item) },
                                onLongClick = { openContextForHindi(item) }
                            )
                        }
                    }
                }
            }
        } else {
            when (val state = catalogState) {
                is HindiCatalogState.Loading -> HindiCatalogSkeletonGrid()
                is HindiCatalogState.Error -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Text(
                                text = state.message,
                                color = colors.onSurfaceVariant,
                                fontSize = 14.sp
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = { viewModel.loadCatalog() },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.primary,
                                    contentColor = colors.onPrimary
                                ),
                                shape = RoundedCornerShape(99.dp)
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Retry", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                is HindiCatalogState.Success -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (continueWatchingItems.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    NovaSectionHeader(
                                        title = "Continue in Hindi",
                                        actionLabel = "${continueWatchingItems.size} active"
                                    )
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        items(continueWatchingItems, key = { it.animeId }) { cont ->
                                            Surface(
                                                shape = RoundedCornerShape(14.dp),
                                                color = colors.surfaceContainerLow,
                                                border = BorderStroke(1.dp, colors.outlineVariant),
                                                modifier = Modifier
                                                    .width(248.dp)
                                                    .bounceClick(
                                                        onLongClick = {
                                                            cont.cachedItem?.let { openContextForHindi(it, fromContinue = true) }
                                                        }
                                                    ) {
                                                        cont.cachedItem?.let(onAnimeClick)
                                                    }
                                            ) {
                                                Column {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .aspectRatio(16f / 9f)
                                                            .background(colors.surfaceContainer)
                                                    ) {
                                                        AsyncImage(
                                                            model = cont.posterUrl,
                                                            contentDescription = cont.title,
                                                            contentScale = ContentScale.Crop,
                                                            modifier = Modifier.fillMaxSize()
                                                        )
                                                        Box(
                                                            modifier = Modifier
                                                                .align(Alignment.TopEnd)
                                                                .padding(8.dp)
                                                                .size(26.dp)
                                                                .clip(CircleShape)
                                                                .background(Color.Black.copy(alpha = 0.65f))
                                                                .clickable {
                                                                    viewModel.removeFromContinueWatching(cont.animeId)
                                                                    Toast.makeText(context, "Removed \"${cont.title}\" from Continue Watching", Toast.LENGTH_SHORT).show()
                                                                },
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Filled.Close,
                                                                contentDescription = "Remove from Continue Watching",
                                                                tint = Color.White,
                                                                modifier = Modifier.size(14.dp)
                                                            )
                                                        }
                                                        LinearProgressIndicator(
                                                            progress = { cont.progressRatio },
                                                            modifier = Modifier
                                                                .align(Alignment.BottomCenter)
                                                                .fillMaxWidth()
                                                                .height(4.dp),
                                                            color = colors.tertiary,
                                                            trackColor = colors.surfaceContainerHighest
                                                        )
                                                    }
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(12.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.SpaceBetween
                                                    ) {
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                text = cont.title,
                                                                fontSize = 13.5.sp,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = colors.onSurface,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            val epLabel = if (cont.seasonNumber > 1) {
                                                                "S${cont.seasonNumber} Ep ${cont.episodeNumber} · Hindi"
                                                            } else {
                                                                "Ep ${cont.episodeNumber} · Hindi"
                                                            }
                                                            Text(
                                                                text = epLabel,
                                                                fontSize = 11.5.sp,
                                                                fontWeight = FontWeight.Medium,
                                                                color = colors.tertiary,
                                                                maxLines = 1
                                                            )
                                                        }
                                                        Spacer(modifier = Modifier.width(8.dp))
                                                        Box(
                                                            modifier = Modifier
                                                                .size(34.dp)
                                                                .clip(CircleShape)
                                                                .background(colors.primary),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Filled.PlayArrow,
                                                                contentDescription = "Resume",
                                                                tint = colors.onPrimary,
                                                                modifier = Modifier.size(18.dp)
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

                        item(span = { GridItemSpan(maxLineSpan) }) {
                            NovaSectionHeader(
                                title = if (selectedFilter == HindiFilter.MATURE) "🔞 18+ / Mature Hindi" else "Hindi Catalog",
                                actionLabel = if (selectedFilter == HindiFilter.MATURE) "Ecchi / 18+" else "Popular First"
                            )
                        }

                        items(state.items, key = { it.id }) { item ->
                            HindiAnimeGridCard(
                                item = item,
                                onClick = { onAnimeClick(item) },
                                onLongClick = { openContextForHindi(item) }
                            )
                        }

                        if (state.hasMore) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    OutlinedButton(
                                        onClick = { viewModel.loadMore() },
                                        enabled = !isLoadingMore,
                                        shape = RoundedCornerShape(99.dp),
                                        border = BorderStroke(1.dp, colors.primary),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.primary)
                                    ) {
                                        if (isLoadingMore) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                color = colors.primary,
                                                strokeWidth = 2.dp
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Loading more...", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                        } else {
                                            Text("Load More Hindi Anime", fontSize = 13.sp, fontWeight = FontWeight.Bold)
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

    contextMenuTarget?.let { target ->
        NovaAnimeContextMenu(
            target = target,
            onDismiss = { contextMenuTarget = null },
            onOpenDetails = {
                target.hindiItem?.let(onAnimeClick)
            },
            onRemoveFromContinueWatching = if (contextFromContinue) {
                {
                    viewModel.removeFromContinueWatching(target.animeId)
                    Toast.makeText(context, "Removed \"${target.title}\" from Continue Watching", Toast.LENGTH_SHORT).show()
                }
            } else null
        )
    }
}

@Composable
private fun HindiAnimeGridCard(
    item: HindiAnimeItem,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    NovaPosterCard(
        title = item.title,
        subtitle = if (item.isMovie) "Movie · Hindi" else "Series · Hindi",
        posterUrl = item.posterUrl,
        onClick = onClick,
        onLongClick = onLongClick
    )
}
