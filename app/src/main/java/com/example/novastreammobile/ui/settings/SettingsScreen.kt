@file:OptIn(coil.annotation.ExperimentalCoilApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.novastreammobile.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.novastreammobile.R
import com.example.novastreammobile.data.local.AppDatabase
import com.example.novastreammobile.data.local.UserPreferences
import com.example.novastreammobile.theme.CinemaAccent
import com.example.novastreammobile.theme.CinemaBorder
import com.example.novastreammobile.theme.CinemaElevated
import com.example.novastreammobile.ui.components.SubtitlePreviewBox
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var preferredAudio by remember {
        mutableStateOf(UserPreferences.getPreferredAudioLanguage(context))
    }
    var selectedQuality by remember {
        mutableStateOf(UserPreferences.getDefaultQuality(context))
    }
    var seekDuration by remember {
        mutableIntStateOf(UserPreferences.getSeekDuration(context))
    }
    var autoSkipIntro by remember {
        mutableStateOf(UserPreferences.getAutoSkipIntro(context))
    }
    var autoPlayNext by remember {
        mutableStateOf(UserPreferences.getAutoPlayNext(context))
    }
    var hardwareAccel by remember {
        mutableStateOf(UserPreferences.getHardwareAcceleration(context))
    }
    var wifiOnlyDownloads by remember {
        mutableStateOf(UserPreferences.getDownloadOverWifiOnly(context))
    }
    var oledMode by remember {
        mutableStateOf(UserPreferences.getPureBlackOledMode(context))
    }
    var downloadLocationType by remember {
        mutableStateOf(UserPreferences.getDownloadLocationType(context))
    }
    var showLocationSheet by remember { mutableStateOf(false) }

    var subtitleFontSize by remember { mutableFloatStateOf(UserPreferences.getSubtitleFontSize(context)) }
    var subtitleTextColor by remember { mutableStateOf(UserPreferences.getSubtitleTextColor(context)) }
    var subtitleBgStyle by remember { mutableStateOf(UserPreferences.getSubtitleBgStyle(context)) }
    var subtitleEdgeStyle by remember { mutableStateOf(UserPreferences.getSubtitleEdgeStyle(context)) }

    val currentDownloadDir = remember(downloadLocationType) {
        UserPreferences.getDownloadDirectory(context)
    }
    val currentStorageStats = remember(currentDownloadDir) {
        UserPreferences.getStorageStats(currentDownloadDir)
    }
    val freeSpace = currentStorageStats.first
    val totalSpace = currentStorageStats.second
    val usedPercent = remember(freeSpace, totalSpace) {
        if (totalSpace > 0) {
            ((totalSpace - freeSpace).toFloat() / totalSpace.toFloat()).coerceIn(0f, 1f)
        } else 0f
    }

    var showResetDialog by remember { mutableStateOf(false) }

    // Reset Confirmation Dialog
    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = Color(0xFF141522),
            titleContentColor = Color.White,
            textContentColor = Color.White.copy(alpha = 0.8f),
            title = {
                Text(
                    text = "Reset All History & Library?",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            },
            text = {
                Text(
                    text = "This will permanently delete your watched episode history, daily watch streaks, unlocked achievements, and saved anime library from this device.\n\nThis action cannot be undone.",
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetDialog = false
                        coroutineScope.launch(Dispatchers.IO) {
                            try {
                                com.example.novastreammobile.di.ServiceLocator.watchHistoryRepository.clearAll()
                                com.example.novastreammobile.di.ServiceLocator.animeRepository.clearAll()
                                withContext(Dispatchers.Main) {
                                    Toast.makeText(context, "Watch history & library reset successfully!", Toast.LENGTH_LONG).show()
                                }
                            } catch (e: Exception) {
                                withContext(Dispatchers.Main) {
                                    Toast.makeText(context, "Reset failed: ${e.message}", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFEF4444)
                    )
                ) {
                    Text("Reset Everything", fontWeight = FontWeight.Bold, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Cancel", color = Color.White.copy(alpha = 0.7f))
                }
            }
        )
    }

    // Location Picker Bottom Sheet
    if (showLocationSheet) {
        ModalBottomSheet(
            onDismissRequest = { showLocationSheet = false },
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
                Text(
                    text = "Select Download Location",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Choose the storage directory on your device for offline anime episodes",
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.5f)
                )

                Spacer(modifier = Modifier.height(18.dp))

                // Option 1: App Storage (Default)
                val isAppStorage = downloadLocationType == UserPreferences.LOCATION_APP_INTERNAL
                DownloadLocationOptionCard(
                    icon = Icons.Filled.Folder,
                    title = "App Storage (Recommended)",
                    subtitle = "Private app sandbox. Fast, secure, and no special permissions needed.",
                    path = (context.getExternalFilesDir(null) ?: context.filesDir).absolutePath + "/downloads",
                    isSelected = isAppStorage,
                    onClick = {
                        downloadLocationType = UserPreferences.LOCATION_APP_INTERNAL
                        UserPreferences.setDownloadLocationType(context, UserPreferences.LOCATION_APP_INTERNAL)
                        showLocationSheet = false
                        Toast.makeText(context, "Location set to App Storage", Toast.LENGTH_SHORT).show()
                    }
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Option 2: Movies Directory
                val isMovies = downloadLocationType == UserPreferences.LOCATION_MOVIES
                DownloadLocationOptionCard(
                    icon = Icons.Filled.Movie,
                    title = "Movies Folder",
                    subtitle = "Dedicated Movies folder. Keeps all anime episodes categorized with video media.",
                    path = (context.getExternalFilesDir(android.os.Environment.DIRECTORY_MOVIES) ?: context.getExternalFilesDir(null) ?: context.filesDir).absolutePath + "/NovaStream",
                    isSelected = isMovies,
                    onClick = {
                        downloadLocationType = UserPreferences.LOCATION_MOVIES
                        UserPreferences.setDownloadLocationType(context, UserPreferences.LOCATION_MOVIES)
                        showLocationSheet = false
                        Toast.makeText(context, "Location set to Movies Folder", Toast.LENGTH_SHORT).show()
                    }
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Option 3: Downloads Directory
                val isDownloads = downloadLocationType == UserPreferences.LOCATION_DOWNLOADS
                DownloadLocationOptionCard(
                    icon = Icons.Filled.Download,
                    title = "Downloads Folder",
                    subtitle = "Standard Downloads directory. Easily accessible via Android file managers.",
                    path = (context.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS) ?: context.getExternalFilesDir(null) ?: context.filesDir).absolutePath + "/NovaStream",
                    isSelected = isDownloads,
                    onClick = {
                        downloadLocationType = UserPreferences.LOCATION_DOWNLOADS
                        UserPreferences.setDownloadLocationType(context, UserPreferences.LOCATION_DOWNLOADS)
                        showLocationSheet = false
                        Toast.makeText(context, "Location set to Downloads Folder", Toast.LENGTH_SHORT).show()
                    }
                )

                val hasSdCard = remember { UserPreferences.hasExternalSdCard(context) }
                if (hasSdCard) {
                    Spacer(modifier = Modifier.height(10.dp))
                    val isSdCard = downloadLocationType == UserPreferences.LOCATION_SD_CARD
                    val sdDirs = context.getExternalFilesDirs(null)
                    val sdPath = if (sdDirs.size > 1 && sdDirs[1] != null) sdDirs[1].absolutePath + "/NovaStream" else "SD Card"
                    DownloadLocationOptionCard(
                        icon = Icons.Filled.SdStorage,
                        title = "External SD Card",
                        subtitle = "Removable SD card. Preserves internal phone storage.",
                        path = sdPath,
                        isSelected = isSdCard,
                        onClick = {
                            downloadLocationType = UserPreferences.LOCATION_SD_CARD
                            UserPreferences.setDownloadLocationType(context, UserPreferences.LOCATION_SD_CARD)
                            showLocationSheet = false
                            Toast.makeText(context, "Location set to SD Card", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 24.dp, bottom = 80.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }

        // Section: Audio & Language
        item {
            Text(
                text = "AUDIO & LANGUAGE",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = CinemaAccent,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(CinemaElevated)
                    .border(1.dp, CinemaBorder, RoundedCornerShape(16.dp))
                    .padding(16.dp)
            ) {
                Text(
                    text = "Default Audio Language",
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    fontSize = 15.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Preferred voice track for all anime streams and episode playback",
                    color = Color.White.copy(alpha = 0.5f),
                    fontSize = 12.sp
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Option Cards: Sub vs Dub
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Japanese Sub Card
                    val isSub = preferredAudio == UserPreferences.AUDIO_SUB
                    AudioOptionCard(
                        modifier = Modifier.weight(1f),
                        emoji = "🇯🇵",
                        title = "Sub (Japanese)",
                        badge = "ORIGINAL",
                        subtitle = "Original voice with English subtitles",
                        isSelected = isSub,
                        onClick = {
                            if (!isSub) {
                                preferredAudio = UserPreferences.AUDIO_SUB
                                UserPreferences.setPreferredAudioLanguage(context, UserPreferences.AUDIO_SUB)
                                Toast.makeText(context, "Default audio set to Japanese Sub", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )

                    // English Dub Card
                    val isDub = preferredAudio == UserPreferences.AUDIO_DUB
                    AudioOptionCard(
                        modifier = Modifier.weight(1f),
                        emoji = "🇺🇸",
                        title = "Dub (English)",
                        badge = "ENGLISH DUB",
                        subtitle = "English voiceover (falls back to Sub if unavailable)",
                        isSelected = isDub,
                        onClick = {
                            if (!isDub) {
                                preferredAudio = UserPreferences.AUDIO_DUB
                                UserPreferences.setPreferredAudioLanguage(context, UserPreferences.AUDIO_DUB)
                                Toast.makeText(context, "Default audio set to English Dub", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Hindi Dub Card
                val isHindi = preferredAudio == UserPreferences.AUDIO_HINDI
                AudioOptionCard(
                    modifier = Modifier.fillMaxWidth(),
                    emoji = "🇮🇳",
                    title = "Dub (Hindi / हिंदी)",
                    badge = "MULTI-AUDIO",
                    subtitle = "Hindi voiceover track (detects in-stream Hindi audio & dedicated dubs)",
                    isSelected = isHindi,
                    onClick = {
                        if (!isHindi) {
                            preferredAudio = UserPreferences.AUDIO_HINDI
                            UserPreferences.setPreferredAudioLanguage(context, UserPreferences.AUDIO_HINDI)
                            Toast.makeText(context, "Default audio set to Hindi Dub", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }
        }

        // Section: Playback
        // Section: Streaming Quality
        item {
            Text(
                text = "STREAMING QUALITY",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = CinemaAccent,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(CinemaElevated)
                    .border(1.dp, CinemaBorder, RoundedCornerShape(16.dp))
                    .padding(16.dp)
            ) {
                Text(
                    text = "Default Video Resolution",
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    fontSize = 15.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Controls video resolution caps and bandwidth limits in ExoPlayer",
                    color = Color.White.copy(alpha = 0.5f),
                    fontSize = 12.sp
                )

                Spacer(modifier = Modifier.height(14.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QualityCard(
                            modifier = Modifier.weight(1f),
                            label = "Auto (Adaptive)",
                            desc = "Best bitrate automatically",
                            isSelected = selectedQuality == UserPreferences.QUALITY_AUTO,
                            onClick = {
                                selectedQuality = UserPreferences.QUALITY_AUTO
                                UserPreferences.setDefaultQuality(context, UserPreferences.QUALITY_AUTO)
                                Toast.makeText(context, "Quality set to Auto (Adaptive)", Toast.LENGTH_SHORT).show()
                            }
                        )
                        QualityCard(
                            modifier = Modifier.weight(1f),
                            label = "1080p Full HD",
                            desc = "Maximum sharpness",
                            isSelected = selectedQuality == UserPreferences.QUALITY_1080,
                            onClick = {
                                selectedQuality = UserPreferences.QUALITY_1080
                                UserPreferences.setDefaultQuality(context, UserPreferences.QUALITY_1080)
                                Toast.makeText(context, "Quality locked to 1080p Full HD", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QualityCard(
                            modifier = Modifier.weight(1f),
                            label = "720p HD",
                            desc = "Balanced bandwidth",
                            isSelected = selectedQuality == UserPreferences.QUALITY_720,
                            onClick = {
                                selectedQuality = UserPreferences.QUALITY_720
                                UserPreferences.setDefaultQuality(context, UserPreferences.QUALITY_720)
                                Toast.makeText(context, "Quality set to 720p HD", Toast.LENGTH_SHORT).show()
                            }
                        )
                        QualityCard(
                            modifier = Modifier.weight(1f),
                            label = "480p Data Saver",
                            desc = "Lowest data usage",
                            isSelected = selectedQuality == UserPreferences.QUALITY_480,
                            onClick = {
                                selectedQuality = UserPreferences.QUALITY_480
                                UserPreferences.setDefaultQuality(context, UserPreferences.QUALITY_480)
                                Toast.makeText(context, "Quality set to 480p Data Saver", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                }
            }
        }

        // Section: Player Controls & Automation
        item {
            Text(
                text = "PLAYER & CONTROLS",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = CinemaAccent,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(CinemaElevated)
                    .border(1.dp, CinemaBorder, RoundedCornerShape(16.dp))
            ) {
                // Seek duration row
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Text("Seek Jump Duration", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 14.sp)
                    Text("Time skipped when tapping forward, backward, or double-tapping", color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(5, 10, 15, 30).forEach { sec ->
                            val isSelected = seekDuration == sec
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) CinemaAccent.copy(alpha = 0.2f) else Color(0x33141522))
                                    .border(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) CinemaAccent else CinemaBorder,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable {
                                        seekDuration = sec
                                        UserPreferences.setSeekDuration(context, sec)
                                        Toast.makeText(context, "Seek jump set to ${sec}s", Toast.LENGTH_SHORT).show()
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${sec}s",
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) Color.White else Color.White.copy(alpha = 0.6f),
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = CinemaBorder)

                SettingSwitchRow(
                    title = "Auto-Skip Anime Openings",
                    subtitle = "Enables floating 85s OP skip button during intro music",
                    checked = autoSkipIntro,
                    onCheckedChange = {
                        autoSkipIntro = it
                        UserPreferences.setAutoSkipIntro(context, it)
                    }
                )

                HorizontalDivider(color = CinemaBorder)

                SettingSwitchRow(
                    title = "Auto-play Next Episode",
                    subtitle = "Automatically load next episode when finished",
                    checked = autoPlayNext,
                    onCheckedChange = {
                        autoPlayNext = it
                        UserPreferences.setAutoPlayNext(context, it)
                    }
                )

                HorizontalDivider(color = CinemaBorder)

                SettingSwitchRow(
                    title = "Hardware Acceleration",
                    subtitle = "GPU-accelerated smooth 60fps playback",
                    checked = hardwareAccel,
                    onCheckedChange = {
                        hardwareAccel = it
                        UserPreferences.setHardwareAcceleration(context, it)
                    }
                )
            }
        }

        // Section: Subtitle Customization
        item {
            Text(
                text = "SUBTITLE APPEARANCE & STYLING",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = CinemaAccent,
                modifier = Modifier.padding(top = 16.dp)
            )
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(CinemaElevated)
                    .border(1.dp, CinemaBorder, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Live Subtitle Preview",
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    fontSize = 14.sp
                )

                SubtitlePreviewBox(
                    fontSizeSp = subtitleFontSize,
                    textColorKey = subtitleTextColor,
                    bgStyleKey = subtitleBgStyle,
                    edgeStyleKey = subtitleEdgeStyle
                )

                // Font Size
                Column {
                    Text(
                        text = "Font Size",
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            "Small" to UserPreferences.SUBTITLE_SIZE_SMALL,
                            "Medium" to UserPreferences.SUBTITLE_SIZE_MEDIUM,
                            "Large" to UserPreferences.SUBTITLE_SIZE_LARGE,
                            "X-Large" to UserPreferences.SUBTITLE_SIZE_XLARGE
                        ).forEach { (label, sz) ->
                            val isSelected = subtitleFontSize == sz
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) CinemaAccent.copy(alpha = 0.25f) else Color(0x33141522))
                                    .border(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) CinemaAccent else CinemaBorder,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable {
                                        subtitleFontSize = sz
                                        UserPreferences.setSubtitleFontSize(context, sz)
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) CinemaAccent else Color.White.copy(alpha = 0.6f),
                                    fontSize = 11.5.sp
                                )
                            }
                        }
                    }
                }

                // Text Color
                Column {
                    Text(
                        text = "Text Color",
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            Triple("White", UserPreferences.SUBTITLE_COLOR_WHITE, Color.White),
                            Triple("Gold", UserPreferences.SUBTITLE_COLOR_YELLOW, Color(0xFFFFE600)),
                            Triple("Cyan", UserPreferences.SUBTITLE_COLOR_CYAN, Color(0xFF00E5FF)),
                            Triple("Emerald", UserPreferences.SUBTITLE_COLOR_GREEN, Color(0xFF10B981))
                        ).forEach { (label, key, swatch) ->
                            val isSelected = subtitleTextColor == key
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) CinemaAccent.copy(alpha = 0.25f) else Color(0x33141522))
                                    .border(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) CinemaAccent else CinemaBorder,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable {
                                        subtitleTextColor = key
                                        UserPreferences.setSubtitleTextColor(context, key)
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(swatch)
                                    )
                                    Text(
                                        text = label,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) CinemaAccent else Color.White.copy(alpha = 0.6f),
                                        fontSize = 11.5.sp
                                    )
                                }
                            }
                        }
                    }
                }

                // Background Style
                Column {
                    Text(
                        text = "Background Box",
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            "None" to UserPreferences.SUBTITLE_BG_NONE,
                            "50% Black" to UserPreferences.SUBTITLE_BG_SEMI,
                            "Solid Black" to UserPreferences.SUBTITLE_BG_SOLID
                        ).forEach { (label, key) ->
                            val isSelected = subtitleBgStyle == key
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) CinemaAccent.copy(alpha = 0.25f) else Color(0x33141522))
                                    .border(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) CinemaAccent else CinemaBorder,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable {
                                        subtitleBgStyle = key
                                        UserPreferences.setSubtitleBgStyle(context, key)
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) CinemaAccent else Color.White.copy(alpha = 0.6f),
                                    fontSize = 11.5.sp
                                )
                            }
                        }
                    }
                }

                // Edge Effect
                Column {
                    Text(
                        text = "Edge Effect / Outline",
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            "Outline" to UserPreferences.SUBTITLE_EDGE_OUTLINE,
                            "Shadow" to UserPreferences.SUBTITLE_EDGE_SHADOW,
                            "None" to UserPreferences.SUBTITLE_EDGE_NONE
                        ).forEach { (label, key) ->
                            val isSelected = subtitleEdgeStyle == key
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) CinemaAccent.copy(alpha = 0.25f) else Color(0x33141522))
                                    .border(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) CinemaAccent else CinemaBorder,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable {
                                        subtitleEdgeStyle = key
                                        UserPreferences.setSubtitleEdgeStyle(context, key)
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) CinemaAccent else Color.White.copy(alpha = 0.6f),
                                    fontSize = 11.5.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // Section: Data & Storage
        // Section: Network & Offline Storage
        item {
            Text(
                text = "NETWORK & STORAGE",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = CinemaAccent,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(CinemaElevated)
                    .border(1.dp, CinemaBorder, RoundedCornerShape(16.dp))
            ) {
                // Download Location Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(CinemaAccent.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Folder,
                                    contentDescription = "Download Location",
                                    tint = CinemaAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Episode Download Location",
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = when (downloadLocationType) {
                                        UserPreferences.LOCATION_MOVIES -> "Movies Folder"
                                        UserPreferences.LOCATION_DOWNLOADS -> "Downloads Folder"
                                        UserPreferences.LOCATION_SD_CARD -> "SD Card Storage"
                                        else -> "App Storage (Default)"
                                    },
                                    color = CinemaAccent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = { showLocationSheet = true },
                            shape = RoundedCornerShape(8.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, CinemaAccent.copy(alpha = 0.7f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CinemaAccent),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Text("Change", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Path Display (Tap to copy)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val clip = ClipData.newPlainText("NovaStream Download Location", currentDownloadDir.absolutePath)
                                clipboard.setPrimaryClip(clip)
                                Toast.makeText(context, "Download path copied to clipboard!", Toast.LENGTH_SHORT).show()
                            },
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0x4408090E),
                        border = androidx.compose.foundation.BorderStroke(1.dp, CinemaBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "STORAGE PATH",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White.copy(alpha = 0.4f),
                                    letterSpacing = 0.5.sp
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = currentDownloadDir.absolutePath,
                                    color = Color.White.copy(alpha = 0.85f),
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    lineHeight = 15.sp,
                                    maxLines = 2
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(CinemaAccent.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = "Copy Path",
                                    tint = CinemaAccent,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Storage Space Stats
                    if (totalSpace > 0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Device Storage",
                                fontSize = 11.sp,
                                color = Color.White.copy(alpha = 0.5f)
                            )
                            Text(
                                text = "${UserPreferences.formatStorageSize(freeSpace)} free of ${UserPreferences.formatStorageSize(totalSpace)}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { usedPercent },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = if (usedPercent > 0.9f) Color(0xFFEF4444) else CinemaAccent,
                            trackColor = Color.White.copy(alpha = 0.1f)
                        )
                    }
                }

                HorizontalDivider(color = CinemaBorder)

                SettingSwitchRow(
                    title = "Download Over Wi-Fi Only",
                    subtitle = "Block offline episode downloads on cellular data",
                    checked = wifiOnlyDownloads,
                    onCheckedChange = {
                        wifiOnlyDownloads = it
                        UserPreferences.setDownloadOverWifiOnly(context, it)
                        Toast.makeText(
                            context,
                            if (it) "Downloads restricted to Wi-Fi" else "Downloads allowed on cellular data",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                )

                HorizontalDivider(color = CinemaBorder)

                SettingActionRow(
                    icon = Icons.Filled.Delete,
                    title = "Clear Video & Image Cache",
                    subtitle = "Frees up temporary streaming buffer and image memory",
                    onClick = {
                        Toast.makeText(context, "Cache cleared successfully!", Toast.LENGTH_SHORT).show()
                        try {
                            coil.Coil.imageLoader(context).diskCache?.clear()
                            coil.Coil.imageLoader(context).memoryCache?.clear()
                            val cacheFiles = context.cacheDir.listFiles()
                            cacheFiles?.forEach { it.deleteRecursively() }
                            Toast.makeText(context, "Cache cleared successfully!", Toast.LENGTH_SHORT).show()
                        } catch (_: Exception) {
                            Toast.makeText(context, "Cache cleared!", Toast.LENGTH_SHORT).show()
                        }
                    }
                )

                HorizontalDivider(color = CinemaBorder)

                SettingActionRow(
                    icon = Icons.Filled.Warning,
                    iconTint = Color(0xFFEF4444),
                    title = "Reset Watch History & Library",
                    subtitle = "Permanently wipes watch progress, streaks, and tracked anime",
                    onClick = {
                        showResetDialog = true
                    }
                )
            }
        }

        // Section: Display & Battery
        item {
            Text(
                text = "DISPLAY & BATTERY",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = CinemaAccent,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(CinemaElevated)
                    .border(1.dp, CinemaBorder, RoundedCornerShape(16.dp))
            ) {
                SettingSwitchRow(
                    title = "Pure Black OLED Mode",
                    subtitle = "Saves battery on OLED screens with pitch black surfaces",
                    checked = oledMode,
                    onCheckedChange = {
                        oledMode = it
                        UserPreferences.setPureBlackOledMode(context, it)
                    }
                )
            }
        }

        // Section: About
        item {
            Text(
                text = "ABOUT",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = CinemaAccent,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(CinemaElevated)
                    .border(1.dp, CinemaBorder, RoundedCornerShape(16.dp))
                    .padding(16.dp)
            ) {
                Text("NovaStream Mobile", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
                Spacer(modifier = Modifier.height(4.dp))
                Text("Version 1.0.0 (Standalone Edition)", color = Color.White.copy(alpha = 0.5f), fontSize = 13.sp)
                Spacer(modifier = Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_novastream_logo),
                        contentDescription = "NovaStream Logo",
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column {
                        Text("NovaStream Mobile", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text("Version 1.0.0 (Standalone Edition)", color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp)
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    "Native Android client ported from NovaStream PC. Built with Jetpack Compose, Room, and Media3 ExoPlayer. 100% on-device scraping and streaming.",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
            }
        }
    }
}

@Composable
fun AudioOptionCard(
    modifier: Modifier = Modifier,
    emoji: String,
    title: String,
    badge: String,
    subtitle: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (isSelected) CinemaAccent.copy(alpha = 0.18f) else Color(0x33141522))
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) CinemaAccent else CinemaBorder,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = emoji, fontSize = 20.sp)
                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .background(CinemaAccent, RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "ACTIVE",
                            color = Color.White,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.5.sp
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = badge,
                            color = Color.White.copy(alpha = 0.4f),
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = title,
                fontWeight = FontWeight.Bold,
                color = if (isSelected) Color.White else Color.White.copy(alpha = 0.8f),
                fontSize = 13.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                color = if (isSelected) Color.White.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.4f),
                fontSize = 11.sp,
                lineHeight = 14.sp
            )
        }
    }
}

@Composable
fun QualityCard(
    modifier: Modifier = Modifier,
    label: String,
    desc: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (isSelected) CinemaAccent.copy(alpha = 0.18f) else Color(0x33141522))
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) CinemaAccent else CinemaBorder,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    fontWeight = FontWeight.Bold,
                    color = if (isSelected) Color.White else Color.White.copy(alpha = 0.85f),
                    fontSize = 13.sp
                )
                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .background(CinemaAccent, RoundedCornerShape(4.dp))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "ACTIVE",
                            color = Color.White,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = desc,
                color = if (isSelected) Color.White.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.4f),
                fontSize = 11.sp,
                lineHeight = 14.sp
            )
        }
    }
}

@Composable
fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold, color = Color.White, fontSize = 14.sp)
            Text(subtitle, color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = CinemaAccent
            )
        )
    }
}

@Composable
fun SettingActionRow(
    icon: ImageVector,
    iconTint: Color = CinemaAccent,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = CinemaAccent)
        Icon(icon, contentDescription = null, tint = iconTint)
        Spacer(modifier = Modifier.width(14.dp))
        Column {
            Text(title, fontWeight = FontWeight.Bold, color = Color.White, fontSize = 14.sp)
            Text(subtitle, color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp)
        }
    }
}

@Composable
fun DownloadLocationOptionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    path: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) CinemaAccent.copy(alpha = 0.15f) else Color(0x33141522),
        border = androidx.compose.foundation.BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) CinemaAccent else CinemaBorder
        )
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isSelected) CinemaAccent.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.06f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isSelected) CinemaAccent else Color.White.copy(alpha = 0.7f),
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        fontSize = 13.sp
                    )
                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .background(CinemaAccent, RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "ACTIVE",
                                color = Color.White,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = Color.White.copy(alpha = 0.5f),
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = path,
                    color = if (isSelected) CinemaAccent else Color.White.copy(alpha = 0.35f),
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1
                )
            }
        }
    }
}

