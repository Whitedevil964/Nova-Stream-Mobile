package com.example.novastreammobile.ui.components

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.novastreammobile.BuildConfig
import com.example.novastreammobile.R
import com.example.novastreammobile.data.local.UserPreferences
import com.example.novastreammobile.data.sync.AuthManager
import com.example.novastreammobile.data.sync.AuthUserState
import com.example.novastreammobile.di.ServiceLocator
import com.example.novastreammobile.theme.NovaTheme
import com.example.novastreammobile.theme.NovaThemePreset
import com.example.novastreammobile.theme.NovaThemeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import kotlin.math.absoluteValue

enum class OnboardingMode {
    FIRST_LAUNCH,
    UPDATE
}

private val FALLBACK_POSTER_GRADIENTS = listOf(
    listOf(Color(0xFF3B0764), Color(0xFFE11D48)),
    listOf(Color(0xFF0F172A), Color(0xFF06B6D4)),
    listOf(Color(0xFF4C0519), Color(0xFFF59E0B)),
    listOf(Color(0xFF1E1B4B), Color(0xFFA855F7)),
    listOf(Color(0xFF064E3B), Color(0xFF10B981)),
    listOf(Color(0xFF312E81), Color(0xFFFB7185))
)

@Composable
fun OnboardingDialog(
    mode: OnboardingMode,
    authState: AuthUserState,
    onCompleted: () -> Unit,
    onNavigateTab: ((Int) -> Unit)? = null
) {
    val context = LocalContext.current
    val colors = NovaTheme.colors
    val scope = rememberCoroutineScope()
    var isSigningIn by remember { mutableStateOf(false) }

    var collagePosters by remember { mutableStateOf<List<String>>(emptyList()) }
    var selectedAudio by remember { mutableStateOf(UserPreferences.getPreferredAudioLanguage(context)) }
    val activePreset = NovaThemeState.preset
    var showFullTour by remember(mode) { mutableStateOf(mode == OnboardingMode.FIRST_LAUNCH) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val localUrls = mutableListOf<String>()
            try {
                ServiceLocator.animeRepository.getAllAnime().first().forEach {
                    if (!it.poster.isNullOrBlank()) localUrls.add(it.poster)
                }
                ServiceLocator.watchHistoryRepository.getAllHistory().first().forEach {
                    if (!it.posterUrl.isNullOrBlank()) localUrls.add(it.posterUrl)
                }
            } catch (_: Exception) {}

            val combined = localUrls.distinct().toMutableList()
            if (combined.size < 14) {
                try {
                    val client = OkHttpClient()
                    val req = Request.Builder()
                        .url("https://api.jikan.moe/v4/top/anime?filter=bypopularity&limit=18")
                        .build()
                    client.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful) {
                            val data = JSONObject(resp.body?.string() ?: "{}").optJSONArray("data")
                            if (data != null) {
                                for (i in 0 until data.length()) {
                                    val img = data.optJSONObject(i)
                                        ?.optJSONObject("images")
                                        ?.optJSONObject("jpg")
                                        ?.optString("large_image_url")
                                        .orEmpty()
                                    if (img.startsWith("http")) combined.add(img)
                                }
                            }
                        }
                    }
                } catch (_: Exception) {}
            }
            collagePosters = combined.distinct().take(24)
        }
    }

    val pagerState = rememberPagerState(pageCount = { 4 })
    val infinite = rememberInfiniteTransition(label = "cinemaBackdrop")
    val marqueePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(24000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "marquee"
    )
    val floatOffset by infinite.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "floatY"
    )
    val glowAlpha by infinite.animateFloat(
        initialValue = 0.22f,
        targetValue = 0.42f,
        animationSpec = infiniteRepeatable(
            animation = tween(2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowAlpha"
    )

    val googleSignInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        scope.launch {
            isSigningIn = true
            val res = AuthManager.handleSignInResult(context, result.data)
            isSigningIn = false
            res.onSuccess {
                UserPreferences.setGuestModeAccepted(context, false)
                UserPreferences.setLastSeenOnboardingVersionCode(context, BuildConfig.VERSION_CODE)
                Toast.makeText(context, "Signed in & syncing across Mobile, PC & Web!", Toast.LENGTH_SHORT).show()
                onCompleted()
            }.onFailure { err ->
                Toast.makeText(context, err.message ?: "Google Sign-In cancelled", Toast.LENGTH_LONG).show()
            }
        }
    }

    val isUpdate = mode == OnboardingMode.UPDATE

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF06060B))
        ) {
            // Full-Screen Drifting 3-Row Tilted Anime Poster Collage
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        rotationZ = -6f
                        scaleX = 1.24f
                        scaleY = 1.24f
                    }
                    .alpha(0.46f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                repeat(3) { rowIdx ->
                    val reverse = rowIdx % 2 == 1
                    val shiftPx = if (reverse) (-900f + marqueePhase * 900f) else (-marqueePhase * 900f)
                    Row(
                        modifier = Modifier
                            .wrapContentWidth(unbounded = true)
                            .graphicsLayer { translationX = shiftPx },
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        repeat(14) { colIdx ->
                            val posterUrl = if (collagePosters.isNotEmpty()) {
                                collagePosters[(rowIdx * 5 + colIdx) % collagePosters.size]
                            } else ""
                            val gradColors = FALLBACK_POSTER_GRADIENTS[(rowIdx * 2 + colIdx) % FALLBACK_POSTER_GRADIENTS.size]
                            Box(
                                modifier = Modifier
                                    .width(108.dp)
                                    .height(158.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Brush.linearGradient(gradColors))
                                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
                            ) {
                                if (posterUrl.isNotBlank()) {
                                    AsyncImage(
                                        model = posterUrl,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Frosted Cinema Vignette + Dynamic Live Theme Glow
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xCC06060B),
                                Color(0x99080811),
                                Color(0xEB06060B)
                            )
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .size(340.dp)
                    .align(Alignment.Center)
                    .alpha(glowAlpha)
                    .blur(64.dp)
                    .background(Brush.radialGradient(listOf(colors.primary, Color.Transparent)), CircleShape)
            )

            // Foreground Cinema Container
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top Brand Header + Skip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(
                            modifier = Modifier.size(36.dp),
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFF6F3FC)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_novastream_logo),
                                contentDescription = "NovaStream",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(5.dp)
                            )
                        }
                        Text("NovaStream", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = colors.primary.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = colors.primary, modifier = Modifier.size(11.dp))
                                Text(
                                    text = if (isUpdate) "v${BuildConfig.VERSION_NAME} Update" else "v${BuildConfig.VERSION_NAME}",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    if (showFullTour) {
                        if (pagerState.currentPage < 3) {
                            Surface(
                                shape = RoundedCornerShape(99.dp),
                                color = Color.White.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(99.dp))
                                    .clickable { scope.launch { pagerState.animateScrollToPage(3) } }
                            ) {
                                Text(
                                    text = "Skip →",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        } else {
                            Text(
                                text = "4 / 4",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White.copy(alpha = 0.75f)
                            )
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = Color.White.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .clickable {
                                    UserPreferences.setLastSeenOnboardingVersionCode(context, BuildConfig.VERSION_CODE)
                                    onCompleted()
                                }
                        ) {
                            Text(
                                text = "Got It →",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                // Centered Frosted Glass Interactive Card Stage
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .padding(vertical = 10.dp),
                    shape = RoundedCornerShape(28.dp),
                    color = colors.surfaceContainerLow.copy(alpha = 0.90f),
                    border = BorderStroke(1.dp, colors.outlineVariant),
                    shadowElevation = 24.dp
                ) {
                    if (!showFullTour) {
                        UpdateWhatsNewStage(
                            onReplayTour = { showFullTour = true },
                            onDone = {
                                UserPreferences.setLastSeenOnboardingVersionCode(context, BuildConfig.VERSION_CODE)
                                onCompleted()
                            },
                            onOpenTab = { tabIdx ->
                                UserPreferences.setLastSeenOnboardingVersionCode(context, BuildConfig.VERSION_CODE)
                                onCompleted()
                                onNavigateTab?.invoke(tabIdx)
                            }
                        )
                    } else {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 370.dp, max = 470.dp)
                        ) { page ->
                            val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).absoluteValue
                            val scale = (1f - (pageOffset * 0.08f)).coerceIn(0.90f, 1f)
                            val alpha = (1f - (pageOffset * 0.45f)).coerceIn(0.45f, 1f)

                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        scaleX = scale
                                        scaleY = scale
                                        this.alpha = alpha
                                    }
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 20.dp, vertical = 18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                when (page) {
                                    0 -> SlideHeroStage(isUpdate = isUpdate, floatY = floatOffset)
                                    1 -> SlideSyncShowcase(floatY = floatOffset)
                                    2 -> SlideInteractiveSetup(
                                        activePreset = activePreset,
                                        selectedAudio = selectedAudio,
                                        onSelectPreset = { preset ->
                                            NovaThemeState.selectPreset(context, preset)
                                        },
                                        onSelectAudio = { lang ->
                                            selectedAudio = lang
                                            UserPreferences.setPreferredAudioLanguage(context, lang)
                                        }
                                    )
                                    else -> SlideEntryChoice(
                                        authState = authState,
                                        isSigningIn = isSigningIn,
                                        onGoogleSignIn = {
                                            isSigningIn = true
                                            googleSignInLauncher.launch(AuthManager.buildSignInIntent(context, requestDriveScope = true))
                                        },
                                        onContinueGuest = {
                                            UserPreferences.setGuestModeAccepted(context, !authState.isSignedIn)
                                            UserPreferences.setLastSeenOnboardingVersionCode(context, BuildConfig.VERSION_CODE)
                                            if (!authState.isSignedIn) {
                                                Toast.makeText(context, "Continuing as Guest — sign in anytime in Settings", Toast.LENGTH_SHORT).show()
                                            }
                                            onCompleted()
                                        }
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = colors.outlineVariant)

                        // Bottom Animated Dots + Back / Next
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (pagerState.currentPage > 0) {
                                TextButton(onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) } }) {
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Text("Back", fontWeight = FontWeight.SemiBold)
                                }
                            } else {
                                Spacer(modifier = Modifier.width(68.dp))
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                repeat(4) { idx ->
                                    val active = idx == pagerState.currentPage
                                    val dotW by animateDpAsState(targetValue = if (active) 24.dp else 7.dp, label = "dotW")
                                    Box(
                                        modifier = Modifier
                                            .height(7.dp)
                                            .width(dotW)
                                            .clip(RoundedCornerShape(99.dp))
                                            .background(if (active) colors.primary else colors.onSurfaceVariant.copy(alpha = 0.28f))
                                            .clickable { scope.launch { pagerState.animateScrollToPage(idx) } }
                                    )
                                }
                            }

                            if (pagerState.currentPage < 3) {
                                Button(
                                    onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) } },
                                    shape = RoundedCornerShape(99.dp),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary)
                                ) {
                                    Text("Next", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                            } else {
                                Spacer(modifier = Modifier.width(68.dp))
                            }
                        }
                    }
                    }
                }

                Text(
                    text = "Free · Ad-Free · Powered by NovaStream v${BuildConfig.VERSION_NAME}",
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.5f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

private data class WhatsNewHighlight(
    val badge: String,
    val badgeColor: Color,
    val title: String,
    val desc: String,
    val actionLabel: String,
    val targetTab: Int,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

private val ANDROID_UPDATE_HIGHLIGHTS = listOf(
    WhatsNewHighlight(
        badge = "4K",
        badgeColor = Color(0xFF06B6D4),
        title = "Built-in Anime4K GPU Upscaler",
        desc = "Real-time OpenGL ES sharpening runs inside the Media3 player for crisp 4K anime lines without draining battery.",
        actionLabel = "Open player settings",
        targetTab = 3,
        icon = Icons.Filled.AutoAwesome
    ),
    WhatsNewHighlight(
        badge = "ARCS",
        badgeColor = Color(0xFFA855F7),
        title = "Arc Timeline & Watch Order",
        desc = "Filter long-running series by Story Arc, see CANON / MIXED / FILLER tags, and follow the franchise watch order.",
        actionLabel = "Explore Discover",
        targetTab = 0,
        icon = Icons.Filled.PlayArrow
    ),
    WhatsNewHighlight(
        badge = "RANK",
        badgeColor = Color(0xFFEC4899),
        title = "Proportional XP & Global Rank",
        desc = "Earn accurate XP for movies and episodes, and sign in with Google to claim your spot on the global leaderboard.",
        actionLabel = "Open Rank & Stats",
        targetTab = 2,
        icon = Icons.Filled.Star
    ),
    WhatsNewHighlight(
        badge = "SYNC",
        badgeColor = Color(0xFF10B981),
        title = "Offline Library & Cloud Sync",
        desc = "Manage downloaded episodes and keep your watchlist and watch progress synced seamlessly with NovaStream PC.",
        actionLabel = "Open Library",
        targetTab = 1,
        icon = Icons.Filled.CloudDownload
    )
)

@Composable
private fun UpdateWhatsNewStage(
    onReplayTour: () -> Unit,
    onDone: () -> Unit,
    onOpenTab: (Int) -> Unit
) {
    val colors = NovaTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Hero Banner Card
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color.Transparent,
            border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.32f)),
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            colors.primary.copy(alpha = 0.20f),
                            colors.surfaceContainer.copy(alpha = 0.85f)
                        )
                    ),
                    shape = RoundedCornerShape(18.dp)
                )
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "NovaStream ${BuildConfig.VERSION_NAME}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.primary
                    )
                }
                Text(
                    text = "What's new in ${BuildConfig.VERSION_NAME}",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.onSurface
                )
                Text(
                    text = "Built-in Anime4K GPU upscaling, arc & watch-order filters, proportional XP, and seamless cloud sync.",
                    fontSize = 12.sp,
                    color = colors.onSurfaceVariant,
                    lineHeight = 17.sp
                )
            }
        }

        // Stacked Feature Cards
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            ANDROID_UPDATE_HIGHLIGHTS.forEach { item ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surfaceContainer,
                    border = BorderStroke(1.dp, colors.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(13.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = item.badgeColor.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, item.badgeColor.copy(alpha = 0.35f)),
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = null,
                                    tint = item.badgeColor,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = item.title,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onSurface
                                )
                                Text(
                                    text = item.desc,
                                    fontSize = 11.5.sp,
                                    color = colors.onSurfaceVariant,
                                    lineHeight = 15.5.sp
                                )
                            }
                            OutlinedButton(
                                onClick = { onOpenTab(item.targetTab) },
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, colors.outlineVariant),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(30.dp)
                            ) {
                                Text(
                                    text = item.actionLabel,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = colors.outlineVariant)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onReplayTour) {
                Text("Replay Setup Tour", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurfaceVariant)
            }
            Button(
                onClick = onDone,
                shape = RoundedCornerShape(99.dp),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary)
            ) {
                Text("Awesome, Let's Watch", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.width(4.dp))
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun SlideHeroStage(isUpdate: Boolean, floatY: Float) {
    val colors = NovaTheme.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            modifier = Modifier
                .size(82.dp)
                .graphicsLayer { translationY = floatY },
            shape = RoundedCornerShape(22.dp),
            color = Color(0xFFF6F3FC),
            border = BorderStroke(1.5.dp, colors.primary.copy(alpha = 0.5f)),
            shadowElevation = 12.dp
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_novastream_logo),
                contentDescription = "NovaStream Logo",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp)
            )
        }

        Text(
            text = if (isUpdate) "What's New in NovaStream" else "Anime Streaming. Reimagined.",
            fontSize = 23.sp,
            fontWeight = FontWeight.ExtraBold,
            color = colors.onSurface,
            textAlign = TextAlign.Center
        )
        Text(
            text = if (isUpdate) {
                "Updated to v${BuildConfig.VERSION_NAME} with real-time cross-device sync, private @username profiles & this cinema walkthrough."
            } else {
                "1080p Ad-Free Sub, Dub & Hindi Dub, offline MP4 vault, XP & Wrapped, and automatic sync across your screens."
            },
            fontSize = 12.5.sp,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
            lineHeight = 17.sp
        )

        val bullets = if (isUpdate) {
            listOf(
                "Real-time Phone ↔ PC ↔ Web resume & watchlist sync",
                "Custom @username, anime avatars & hidden Google info",
                "Interactive theme & audio setup + Guest mode"
            )
        } else {
            listOf(
                "2.0x Turbo press, Tilt Auto-Rotate & Ep N+1 pre-fetch",
                "Dedicated Hindi Dub Zone + Multi-Server Sub & Dub",
                "Interactive XP Rank, 364-Day Heatmap & Wrapped"
            )
        }
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = colors.surfaceContainer,
            border = BorderStroke(1.dp, colors.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                bullets.forEach { b ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Color(0xFF10B981), modifier = Modifier.size(15.dp))
                        Text(text = b, fontSize = 11.5.sp, color = colors.onSurface)
                    }
                }
            }
        }
    }
}

@Composable
private fun SlideSyncShowcase(floatY: Float) {
    val colors = NovaTheme.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Pause on Phone. Resume on PC.",
            fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold,
            color = colors.onSurface,
            textAlign = TextAlign.Center
        )
        Text(
            text = "Exact Continue Watching timestamp, Watchlist & @username sync automatically across Mobile, PC & nova-stream.app.",
            fontSize = 12.5.sp,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
            lineHeight = 17.sp
        )

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = colors.surfaceContainer,
            border = BorderStroke(1.dp, colors.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Android Phone", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
                        Text("Paused @ 14:32", fontSize = 10.5.sp, color = colors.onSurfaceVariant)
                    }
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = colors.primary.copy(alpha = 0.16f),
                        modifier = Modifier.graphicsLayer { translationY = floatY * 0.4f }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Filled.CloudUpload, contentDescription = null, tint = colors.primary, modifier = Modifier.size(14.dp))
                            Text("Live Sync", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = colors.primary)
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("PC & Web", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
                        Text("Resumes 14:32", fontSize = 10.5.sp, color = Color(0xFF10B981), fontWeight = FontWeight.SemiBold)
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Attack on Titan · Ep 12", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                        Text("61%", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF10B981))
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(colors.onSurfaceVariant.copy(alpha = 0.2f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.61f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(99.dp))
                                .background(Brush.horizontalGradient(listOf(colors.primary, Color(0xFF06B6D4))))
                        )
                    }
                }

                HorizontalDivider(color = colors.outlineVariant)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = Color(0xFF10B981), modifier = Modifier.size(14.dp))
                    Text("Privacy Mode hides real Google email & photo", fontSize = 11.sp, color = Color(0xFF10B981), fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            listOf(
                Icons.Filled.PlayArrow to "Instant Play",
                Icons.Filled.Translate to "Hindi Dub",
                Icons.Filled.CloudDownload to "Offline Vault"
            ).forEach { (ic, lbl) ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(ic, contentDescription = null, tint = colors.primary, modifier = Modifier.size(14.dp))
                    Text(lbl, fontSize = 11.sp, color = colors.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun SlideInteractiveSetup(
    activePreset: NovaThemePreset,
    selectedAudio: String,
    onSelectPreset: (NovaThemePreset) -> Unit,
    onSelectAudio: (String) -> Unit
) {
    val colors = NovaTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Text("Make It Yours", fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, color = colors.onSurface)
            Text("Tap any theme to preview live, and pick your default audio.", fontSize = 11.5.sp, color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Filled.Palette, contentDescription = null, tint = colors.primary, modifier = Modifier.size(15.dp))
            Text("Color Theme", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
        }

        val presets = NovaThemePreset.entries
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            presets.chunked(2).forEach { pair ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { p ->
                        val active = p == activePreset
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) colors.primary.copy(alpha = 0.16f) else colors.surfaceContainer,
                            border = BorderStroke(if (active) 1.5.dp else 1.dp, if (active) p.swatchPrimary else colors.outlineVariant),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectPreset(p) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(p.swatchPrimary))
                                Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(p.swatchSecondary))
                                Text(
                                    text = p.displayName,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        Text("Default Audio", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
        val audioOptions = listOf(
            Triple("ja-JP", "Japanese", "SUB"),
            Triple("en-US", "English", "DUB"),
            Triple("hin", "Hindi", "HIN")
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            audioOptions.forEach { (id, label, badge) ->
                val active = selectedAudio == id
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (active) colors.primary.copy(alpha = 0.16f) else colors.surfaceContainer,
                    border = BorderStroke(if (active) 1.5.dp else 1.dp, if (active) colors.primary else colors.outlineVariant),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectAudio(id) }
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(badge, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = if (active) colors.primary else colors.onSurfaceVariant)
                        Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
                    }
                }
            }
        }
    }
}

@Composable
private fun SlideEntryChoice(
    authState: AuthUserState,
    isSigningIn: Boolean,
    onGoogleSignIn: () -> Unit,
    onContinueGuest: () -> Unit
) {
    val context = LocalContext.current
    val colors = NovaTheme.colors
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = if (authState.isSignedIn) "Ready to Watch!" else "Choose Your Entry",
            fontSize = 23.sp,
            fontWeight = FontWeight.ExtraBold,
            color = colors.onSurface,
            textAlign = TextAlign.Center
        )
        Text(
            text = if (authState.isSignedIn) {
                "Your Watchlist, Continue Watching & Custom Profile sync automatically with PC and nova-stream.app."
            } else {
                "Sign in with Google for automatic cross-device sync, or enter right now as a Guest."
            },
            fontSize = 12.5.sp,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
            lineHeight = 17.sp
        )

        if (authState.isSignedIn) {
            val eff = UserPreferences.resolveEffectiveProfile(
                context = context,
                uid = authState.uid,
                googleDisplayName = authState.displayName,
                googleEmail = authState.email,
                googlePhotoUrl = authState.photoUrl
            )
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surfaceContainer,
                border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Color(0xFF10B981), modifier = Modifier.size(22.dp))
                    Column {
                        Text("${eff.displayName} (${eff.handle})", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
                        Text("Auto-Sync Active", fontSize = 11.5.sp, color = Color(0xFF10B981), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Button(
                onClick = onContinueGuest,
                colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary),
                shape = RoundedCornerShape(99.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Enter NovaStream", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        } else {
            Button(
                onClick = onGoogleSignIn,
                enabled = !isSigningIn,
                colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary),
                shape = RoundedCornerShape(99.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                if (isSigningIn) {
                    CircularProgressIndicator(color = colors.onPrimary, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Signing in...", fontWeight = FontWeight.Bold)
                } else {
                    Text("Continue with Google", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }

            OutlinedButton(
                onClick = onContinueGuest,
                shape = RoundedCornerShape(99.dp),
                border = BorderStroke(1.dp, colors.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
            ) {
                Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(17.dp), tint = colors.onSurface)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Continue as Guest", fontWeight = FontWeight.SemiBold, color = colors.onSurface)
            }
        }
    }
}
