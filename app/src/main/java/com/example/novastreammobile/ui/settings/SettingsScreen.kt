@file:OptIn(coil.annotation.ExperimentalCoilApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.novastreammobile.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.novastreammobile.BuildConfig
import com.example.novastreammobile.R
import com.example.novastreammobile.data.backup.BackupManager
import com.example.novastreammobile.data.backup.DriveBackupManager
import com.example.novastreammobile.data.download.EpisodeDownloadManager
import com.example.novastreammobile.data.local.AppDatabase
import com.example.novastreammobile.data.local.UserPreferences
import com.example.novastreammobile.data.sync.AppDiagnosticsLog
import com.example.novastreammobile.data.sync.AuthManager
import com.example.novastreammobile.data.sync.DriveConsentRequiredException
import com.example.novastreammobile.data.sync.StatsLeaderboardManager
import com.example.novastreammobile.theme.CinemaAccent
import com.example.novastreammobile.theme.CinemaBorder
import com.example.novastreammobile.theme.CinemaElevated
import com.example.novastreammobile.theme.NovaTheme
import com.example.novastreammobile.theme.NovaThemePreset
import com.example.novastreammobile.theme.NovaThemeState
import com.example.novastreammobile.ui.components.SubtitlePreviewBox
import com.example.novastreammobile.ui.components.bounceClick
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    val colors = NovaTheme.colors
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
    var smartDownloadsEnabled by remember {
        mutableStateOf(UserPreferences.getSmartDownloadsEnabled(context))
    }
    var autoDeleteDownloadsMode by remember {
        mutableStateOf(UserPreferences.getAutoDeleteDownloadsMode(context))
    }
    var spoilerFreeMode by remember {
        mutableStateOf(UserPreferences.getSpoilerFreeMode(context))
    }
    var showMatureHindi by remember {
        mutableStateOf(UserPreferences.getShowMatureHindi(context))
    }
    var lowRamMode by remember {
        mutableStateOf(UserPreferences.getLowRamMode(context))
    }
    var playerAutoRotate by remember {
        mutableStateOf(UserPreferences.getPlayerAutoRotate(context))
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
    var showWhatsNewSheet by remember { mutableStateOf(false) }
    var showAudioQualitySheet by remember { mutableStateOf(false) }
    var showUpscalerSheet by remember { mutableStateOf(false) }
    var anime4kMode by remember { mutableStateOf(UserPreferences.getAnime4KMode(context)) }
    var showPlayerSubtitlesSheet by remember { mutableStateOf(false) }
    var showStorageSheet by remember { mutableStateOf(false) }
    var showBackupTrackersSheet by remember { mutableStateOf(false) }
    var showBugReportSheet by remember { mutableStateOf(false) }
    var bugReportNotes by remember { mutableStateOf("") }
    var showCreatorNoteDialog by remember { mutableStateOf(false) }

    // Google Sign-In, Drive Cloud Backup & Sync Code States
    val authState by AuthManager.userState.collectAsState()
    var autoCloudBackup by remember { mutableStateOf(UserPreferences.getAutoCloudBackupEnabled(context)) }
    var shareLeaderboard by remember { mutableStateOf(UserPreferences.getShareStatsLeaderboard(context)) }
    var lastCloudBackupTs by remember { mutableLongStateOf(UserPreferences.getLastCloudBackupTimestamp(context)) }
    var lastCloudBackupSummary by remember { mutableStateOf(UserPreferences.getLastCloudBackupSummary(context)) }
    var isCloudBusy by remember { mutableStateOf(false) }
    var isSigningIn by remember { mutableStateOf(false) }
    var showDriveRestoreDialog by remember { mutableStateOf(false) }
    var showProfileEditorDialog by remember { mutableStateOf(false) }
    var userProfile by remember { mutableStateOf(UserPreferences.getUserProfile(context)) }
    val rtCloudStatus by com.example.novastreammobile.data.sync.RealtimeCloudSyncManager.status.collectAsState()
    LaunchedEffect(rtCloudStatus.lastSyncAt) {
        userProfile = UserPreferences.getUserProfile(context)
    }
    var showSyncCodeImportDialog by remember { mutableStateOf(false) }
    var syncCodeInput by remember { mutableStateOf("") }
    var pendingDriveAction by remember { mutableStateOf<String?>(null) }

    // Backup & Tracker Sync states
    var importReplaceMode by remember { mutableStateOf(false) }
    var showImportModeDialog by remember { mutableStateOf(false) }
    var showAniListDialog by remember { mutableStateOf(false) }
    var showMalDialog by remember { mutableStateOf(false) }
    var isSyncBusy by remember { mutableStateOf(false) }
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var settingsUpdateInfo by remember { mutableStateOf<com.example.novastreammobile.data.sync.AppUpdateInfo?>(null) }

    fun refreshUiPreferencesAfterRestore() {
        preferredAudio = UserPreferences.getPreferredAudioLanguage(context)
        selectedQuality = UserPreferences.getDefaultQuality(context)
        seekDuration = UserPreferences.getSeekDuration(context)
        autoSkipIntro = UserPreferences.getAutoSkipIntro(context)
        autoPlayNext = UserPreferences.getAutoPlayNext(context)
        hardwareAccel = UserPreferences.getHardwareAcceleration(context)
        wifiOnlyDownloads = UserPreferences.getDownloadOverWifiOnly(context)
        oledMode = UserPreferences.getPureBlackOledMode(context)
        NovaThemeState.setOled(context, oledMode)
        NovaThemeState.selectPreset(context, NovaThemePreset.fromId(UserPreferences.getThemePreset(context)))
        subtitleFontSize = UserPreferences.getSubtitleFontSize(context)
        subtitleTextColor = UserPreferences.getSubtitleTextColor(context)
        subtitleBgStyle = UserPreferences.getSubtitleBgStyle(context)
        subtitleEdgeStyle = UserPreferences.getSubtitleEdgeStyle(context)
        autoCloudBackup = UserPreferences.getAutoCloudBackupEnabled(context)
        shareLeaderboard = UserPreferences.getShareStatsLeaderboard(context)
    }

    fun formatSyncTime(ts: Long): String {
        if (ts <= 0L) return "Not backed up yet"
        val fmt = java.text.SimpleDateFormat("MMM d · h:mm a", java.util.Locale.getDefault())
        return fmt.format(java.util.Date(ts))
    }

    val driveConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        val action = pendingDriveAction
        pendingDriveAction = null
        AuthManager.refreshState(context)
        if (res.resultCode == android.app.Activity.RESULT_OK && action != null) {
            coroutineScope.launch {
                isCloudBusy = true
                if (action == "backup") {
                    DriveBackupManager.backupNow(context).onSuccess { info ->
                        lastCloudBackupTs = info.modifiedTimeMs
                        lastCloudBackupSummary = "${info.libraryCount} anime · ${info.historyCount} episodes"
                        Toast.makeText(context, "Backed up to Google Drive!", Toast.LENGTH_LONG).show()
                    }.onFailure { err ->
                        Toast.makeText(context, err.message ?: "Drive backup failed", Toast.LENGTH_LONG).show()
                    }
                } else if (action.startsWith("restore:")) {
                    val replace = action.endsWith("replace")
                    DriveBackupManager.restoreLatest(context, replaceExisting = replace).onSuccess { summary ->
                        refreshUiPreferencesAfterRestore()
                        lastCloudBackupTs = UserPreferences.getLastCloudBackupTimestamp(context)
                        lastCloudBackupSummary = UserPreferences.getLastCloudBackupSummary(context)
                        Toast.makeText(
                            context,
                            "Restored ${summary.libraryImported} anime & ${summary.historyImported} history records from Drive!",
                            Toast.LENGTH_LONG
                        ).show()
                    }.onFailure { err ->
                        Toast.makeText(context, err.message ?: "Drive restore failed", Toast.LENGTH_LONG).show()
                    }
                }
                isCloudBusy = false
            }
        }
    }

    fun runDriveBackup() {
        coroutineScope.launch {
            isCloudBusy = true
            DriveBackupManager.backupNow(context).onSuccess { info ->
                lastCloudBackupTs = info.modifiedTimeMs
                lastCloudBackupSummary = "${info.libraryCount} anime · ${info.historyCount} episodes"
                Toast.makeText(
                    context,
                    "Cloud backup saved (${info.libraryCount} anime · ${info.historyCount} eps)",
                    Toast.LENGTH_LONG
                ).show()
            }.onFailure { err ->
                if (err is DriveConsentRequiredException && err.recoveryIntent != null) {
                    pendingDriveAction = "backup"
                    driveConsentLauncher.launch(err.recoveryIntent)
                } else {
                    Toast.makeText(context, err.message ?: "Drive backup failed", Toast.LENGTH_LONG).show()
                }
            }
            isCloudBusy = false
        }
    }

    fun runDriveRestore(replaceExisting: Boolean) {
        coroutineScope.launch {
            isCloudBusy = true
            DriveBackupManager.restoreLatest(context, replaceExisting = replaceExisting).onSuccess { summary ->
                refreshUiPreferencesAfterRestore()
                lastCloudBackupTs = UserPreferences.getLastCloudBackupTimestamp(context)
                lastCloudBackupSummary = UserPreferences.getLastCloudBackupSummary(context)
                Toast.makeText(
                    context,
                    "Restored ${summary.libraryImported} anime & ${summary.historyImported} history records!",
                    Toast.LENGTH_LONG
                ).show()
            }.onFailure { err ->
                if (err is DriveConsentRequiredException && err.recoveryIntent != null) {
                    pendingDriveAction = if (replaceExisting) "restore:replace" else "restore:merge"
                    driveConsentLauncher.launch(err.recoveryIntent)
                } else {
                    Toast.makeText(context, err.message ?: "Drive restore failed", Toast.LENGTH_LONG).show()
                }
            }
            isCloudBusy = false
        }
    }

    val googleSignInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        coroutineScope.launch {
            isSigningIn = true
            val res = AuthManager.handleSignInResult(context, result.data)
            isSigningIn = false
            res.onSuccess { user ->
                Toast.makeText(context, "Signed in as ${user.displayName}", Toast.LENGTH_SHORT).show()
                DriveBackupManager.getCloudBackupMetadata(context).getOrNull()?.let { meta ->
                    lastCloudBackupTs = meta.modifiedTimeMs
                    lastCloudBackupSummary = "${meta.libraryCount} anime · ${meta.historyCount} episodes"
                    UserPreferences.setLastCloudBackupTimestamp(context, meta.modifiedTimeMs)
                    UserPreferences.setLastCloudBackupSummary(context, lastCloudBackupSummary)
                }
            }.onFailure { err ->
                Toast.makeText(context, err.message ?: "Google Sign-In failed", Toast.LENGTH_LONG).show()
            }
        }
    }

    LaunchedEffect(authState.isSignedIn) {
        if (authState.isSignedIn && authState.hasDriveScope) {
            DriveBackupManager.getCloudBackupMetadata(context).getOrNull()?.let { meta ->
                lastCloudBackupTs = meta.modifiedTimeMs
                lastCloudBackupSummary = "${meta.libraryCount} anime · ${meta.historyCount} episodes"
                UserPreferences.setLastCloudBackupTimestamp(context, meta.modifiedTimeMs)
                UserPreferences.setLastCloudBackupSummary(context, lastCloudBackupSummary)
            }
        }
    }

    if (showProfileEditorDialog) {
        var editUsername by remember { mutableStateOf(userProfile.username) }
        var editName by remember { mutableStateOf(userProfile.displayName) }
        var editBio by remember { mutableStateOf(userProfile.bio) }
        var editAvatarId by remember { mutableStateOf(userProfile.avatarId) }
        var editColor by remember { mutableStateOf(userProfile.avatarColor) }
        var editHidePersonal by remember { mutableStateOf(userProfile.hidePersonalInfo) }
        val avatarChoices = listOf(
            "torii" to "⛩️ Torii",
            "kitsune" to "🦊 Kitsune",
            "katana" to "⚔️ Ronin",
            "shinobi" to "🥷 Shinobi",
            "dragon" to "🐉 Dragon",
            "sakura" to "🌸 Sakura",
            "mecha" to "🤖 Mecha",
            "monogram" to "Aa Initial"
        )
        val colorChoices = listOf("#A855F7", "#FB7185", "#06B6D4", "#F59E0B", "#10B981", "#6366F1")

        AlertDialog(
            onDismissRequest = { showProfileEditorDialog = false },
            containerColor = colors.surfaceContainerLow,
            title = { Text("Profile & Privacy", fontWeight = FontWeight.Bold, color = colors.onSurface) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = editUsername,
                        onValueChange = { editUsername = UserPreferences.sanitizeUsername(it) },
                        label = { Text("Username (@handle)") },
                        placeholder = { Text("shadow_otaku") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it.take(32) },
                        label = { Text("Display Nickname") },
                        placeholder = { Text("Crimson Hashira") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editBio,
                        onValueChange = { editBio = it.take(80) },
                        label = { Text("Bio / Tagline") },
                        placeholder = { Text("Watching Sub & Dub") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Avatar Preset", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurfaceVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        avatarChoices.forEach { (id, label) ->
                            val selected = editAvatarId == id
                            FilterChip(
                                selected = selected,
                                onClick = { editAvatarId = id },
                                label = { Text(label, fontSize = 12.sp) }
                            )
                        }
                        if (!editHidePersonal) {
                            FilterChip(
                                selected = editAvatarId == "google",
                                onClick = { editAvatarId = "google" },
                                label = { Text("Google Photo", fontSize = 12.sp) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Accent:", fontSize = 12.sp, color = colors.onSurfaceVariant)
                        colorChoices.forEach { hex ->
                            val parsedColor = try {
                                Color(android.graphics.Color.parseColor(hex))
                            } catch (_: Exception) {
                                colors.primary
                            }
                            Box(
                                modifier = Modifier
                                    .size(if (editColor == hex) 26.dp else 22.dp)
                                    .clip(CircleShape)
                                    .background(parsedColor)
                                    .border(
                                        width = if (editColor == hex) 2.5.dp else 0.dp,
                                        color = Color.White,
                                        shape = CircleShape
                                    )
                                    .clickable { editColor = hex }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                editHidePersonal = !editHidePersonal
                                if (editHidePersonal && editAvatarId == "google") editAvatarId = "torii"
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Hide Personal Info", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                            Text("Masks real Google name, email & photo everywhere", fontSize = 11.sp, color = colors.onSurfaceVariant)
                        }
                        Switch(
                            checked = editHidePersonal,
                            onCheckedChange = { next ->
                                editHidePersonal = next
                                if (next && editAvatarId == "google") editAvatarId = "torii"
                            }
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val saved = UserPreferences.saveUserProfile(
                            context,
                            userProfile.copy(
                                username = editUsername,
                                displayName = editName,
                                bio = editBio,
                                avatarId = editAvatarId,
                                avatarColor = editColor,
                                hidePersonalInfo = editHidePersonal
                            )
                        )
                        userProfile = saved
                        com.example.novastreammobile.data.sync.RealtimeCloudSyncManager.pushProfileUpdate(saved)
                        StatsLeaderboardManager.updateLeaderboardProfileIfPresent(context)
                        showProfileEditorDialog = false
                        Toast.makeText(context, "Profile saved & synced!", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary)
                ) {
                    Text("Save & Sync", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showProfileEditorDialog = false }) {
                    Text("Cancel", color = colors.onSurfaceVariant)
                }
            }
        )
    }

    if (showDriveRestoreDialog) {
        AlertDialog(
            onDismissRequest = { showDriveRestoreDialog = false },
            containerColor = colors.surfaceContainerLow,
            title = { Text("Restore from Google Drive", fontWeight = FontWeight.Bold, color = colors.onSurface) },
            text = {
                Text(
                    "Merge your Drive cloud backup with local tracking data, or replace local Watchlist & History completely.",
                    color = colors.onSurfaceVariant,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDriveRestoreDialog = false
                        runDriveRestore(replaceExisting = false)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary)
                ) {
                    Text("Merge & Restore", fontWeight = FontWeight.Bold, color = colors.onSurface)
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(
                        onClick = {
                            showDriveRestoreDialog = false
                            runDriveRestore(replaceExisting = true)
                        }
                    ) {
                        Text("Replace All", color = Color(0xFFEF4444), fontWeight = FontWeight.SemiBold)
                    }
                    TextButton(onClick = { showDriveRestoreDialog = false }) {
                        Text("Cancel", color = colors.onSurfaceVariant)
                    }
                }
            }
        )
    }

    if (showSyncCodeImportDialog) {
        AlertDialog(
            onDismissRequest = { showSyncCodeImportDialog = false },
            containerColor = colors.surfaceContainerLow,
            title = { Text("Restore NOVA2 Sync Code", fontWeight = FontWeight.Bold, color = colors.onSurface) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Paste a NOVA2:... sync code generated from another NovaStream device.",
                        color = colors.onSurfaceVariant,
                        fontSize = 12.sp
                    )
                    OutlinedTextField(
                        value = syncCodeInput,
                        onValueChange = { syncCodeInput = it },
                        placeholder = { Text("NOVA2:...", color = colors.onSurfaceVariant) },
                        maxLines = 4,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.primary,
                            unfocusedBorderColor = colors.outlineVariant,
                            focusedTextColor = colors.onSurface,
                            unfocusedTextColor = colors.onSurface
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val raw = syncCodeInput.trim()
                        showSyncCodeImportDialog = false
                        coroutineScope.launch {
                            BackupManager.decodeAndImportSyncCode(context, raw, replaceExisting = false).onSuccess { sum ->
                                refreshUiPreferencesAfterRestore()
                                Toast.makeText(
                                    context,
                                    "Restored ${sum.libraryImported} anime & ${sum.historyImported} episodes!",
                                    Toast.LENGTH_LONG
                                ).show()
                            }.onFailure { err ->
                                Toast.makeText(context, err.message ?: "Invalid sync code", Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    enabled = syncCodeInput.trim().startsWith("NOVA2:"),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary)
                ) {
                    Text("Merge Restore", color = colors.onSurface, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSyncCodeImportDialog = false }) {
                    Text("Cancel", color = colors.onSurfaceVariant)
                }
            }
        )
    }

    settingsUpdateInfo?.let { update ->
        com.example.novastreammobile.ui.components.AppUpdateDialog(
            update = update,
            onDismiss = { settingsUpdateInfo = null },
            onSkipVersion = {
                UserPreferences.setSkippedUpdateVersion(context, update.tagName)
                settingsUpdateInfo = null
            }
        )
    }

    var aniListUsername by remember { mutableStateOf(UserPreferences.getAniListUsername(context)) }
    var aniListToken by remember { mutableStateOf(UserPreferences.getAniListToken(context)) }
    var aniListClientId by remember { mutableStateOf(UserPreferences.getAniListClientId(context)) }
    var autoSyncAniList by remember { mutableStateOf(UserPreferences.getAutoSyncAniList(context)) }

    var malUsername by remember { mutableStateOf(UserPreferences.getMalUsername(context)) }
    var malToken by remember { mutableStateOf(UserPreferences.getMalToken(context)) }
    var malClientId by remember { mutableStateOf(UserPreferences.getMalClientId(context)) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                val res = com.example.novastreammobile.data.backup.BackupManager.exportToUri(context, uri)
                res.onSuccess { summary ->
                    Toast.makeText(
                        context,
                        "Exported ${summary.libraryCount} anime & ${summary.historyCount} history items!",
                        Toast.LENGTH_LONG
                    ).show()
                }.onFailure { err ->
                    Toast.makeText(context, "Export failed: ${err.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                val res = com.example.novastreammobile.data.backup.BackupManager.importFromUri(
                    context = context,
                    uri = uri,
                    replaceExisting = importReplaceMode
                )
                res.onSuccess { summary ->
                    preferredAudio = UserPreferences.getPreferredAudioLanguage(context)
                    selectedQuality = UserPreferences.getDefaultQuality(context)
                    seekDuration = UserPreferences.getSeekDuration(context)
                    autoSkipIntro = UserPreferences.getAutoSkipIntro(context)
                    autoPlayNext = UserPreferences.getAutoPlayNext(context)
                    hardwareAccel = UserPreferences.getHardwareAcceleration(context)
                    wifiOnlyDownloads = UserPreferences.getDownloadOverWifiOnly(context)
                    oledMode = UserPreferences.getPureBlackOledMode(context)
        NovaThemeState.setOled(context, oledMode)
        NovaThemeState.selectPreset(context, NovaThemePreset.fromId(UserPreferences.getThemePreset(context)))
                    subtitleFontSize = UserPreferences.getSubtitleFontSize(context)
                    subtitleTextColor = UserPreferences.getSubtitleTextColor(context)
                    subtitleBgStyle = UserPreferences.getSubtitleBgStyle(context)
                    subtitleEdgeStyle = UserPreferences.getSubtitleEdgeStyle(context)
                    Toast.makeText(
                        context,
                        "Restored ${summary.libraryImported} anime & ${summary.historyImported} history records!",
                        Toast.LENGTH_LONG
                    ).show()
                }.onFailure { err ->
                    Toast.makeText(context, "Import failed: ${err.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    if (showImportModeDialog) {
        AlertDialog(
            onDismissRequest = { showImportModeDialog = false },
            containerColor = colors.surfaceContainerLow,
            title = { Text("Restore Backup Mode", fontWeight = FontWeight.Bold, color = colors.onSurface) },
            text = {
                Text(
                    "Choose whether to merge backup entries with your current Library & History, or replace local tracking data completely.",
                    color = colors.onSurfaceVariant,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        importReplaceMode = false
                        showImportModeDialog = false
                        importBackupLauncher.launch(arrayOf("application/json", "*/*"))
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary)
                ) {
                    Text("Merge & Restore", fontWeight = FontWeight.Bold, color = colors.onSurface)
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(
                        onClick = {
                            importReplaceMode = true
                            showImportModeDialog = false
                            importBackupLauncher.launch(arrayOf("application/json", "*/*"))
                        }
                    ) {
                        Text("Replace All", color = Color(0xFFEF4444), fontWeight = FontWeight.SemiBold)
                    }
                    TextButton(onClick = { showImportModeDialog = false }) {
                        Text("Cancel", color = colors.onSurfaceVariant)
                    }
                }
            }
        )
    }

    if (showAniListDialog) {
        AlertDialog(
            onDismissRequest = { showAniListDialog = false },
            containerColor = colors.surfaceContainerLow,
            title = { Text("AniList Sync Setup", fontWeight = FontWeight.Bold, color = colors.onSurface) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Pull your public AniList watchlist by username, or connect a token / Client ID for two-way episode progress sync.",
                        color = colors.onSurfaceVariant,
                        fontSize = 12.sp
                    )
                    OutlinedTextField(
                        value = aniListUsername,
                        onValueChange = { aniListUsername = it },
                        label = { Text("AniList Username", fontSize = 12.sp) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.primary,
                            unfocusedBorderColor = colors.outlineVariant,
                            focusedTextColor = colors.onSurface,
                            unfocusedTextColor = colors.onSurface
                        )
                    )
                    OutlinedTextField(
                        value = aniListToken,
                        onValueChange = { aniListToken = it },
                        label = { Text("Personal Access Token (Optional 2-Way)", fontSize = 11.sp) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.primary,
                            unfocusedBorderColor = colors.outlineVariant,
                            focusedTextColor = colors.onSurface,
                            unfocusedTextColor = colors.onSurface
                        )
                    )
                    OutlinedTextField(
                        value = aniListClientId,
                        onValueChange = { aniListClientId = it },
                        label = { Text("OAuth Client ID (Optional Browser Login)", fontSize = 11.sp) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.primary,
                            unfocusedBorderColor = colors.outlineVariant,
                            focusedTextColor = colors.onSurface,
                            unfocusedTextColor = colors.onSurface
                        )
                    )
                    if (aniListClientId.isNotBlank()) {
                        OutlinedButton(
                            onClick = {
                                UserPreferences.setAniListClientId(context, aniListClientId)
                                val url = com.example.novastreammobile.data.sync.TrackerSyncManager.buildAniListOAuthUrl(aniListClientId)
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                showAniListDialog = false
                            },
                            border = androidx.compose.foundation.BorderStroke(1.dp, CinemaAccent)
                        ) {
                            Text("Authorize via AniList Browser", fontSize = 12.sp, color = colors.primary)
                        }
                    }
                    if (aniListToken.isNotBlank() || aniListUsername.isNotBlank()) {
                        TextButton(
                            onClick = {
                                aniListUsername = ""
                                aniListToken = ""
                                UserPreferences.setAniListUsername(context, "")
                                UserPreferences.setAniListToken(context, "")
                                Toast.makeText(context, "AniList disconnected", Toast.LENGTH_SHORT).show()
                                showAniListDialog = false
                            }
                        ) {
                            Text("Disconnect AniList", color = Color(0xFFEF4444), fontSize = 12.sp)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isSyncBusy,
                    onClick = {
                        isSyncBusy = true
                        UserPreferences.setAniListUsername(context, aniListUsername)
                        UserPreferences.setAniListToken(context, aniListToken)
                        UserPreferences.setAniListClientId(context, aniListClientId)
                        coroutineScope.launch {
                            val res = com.example.novastreammobile.data.sync.TrackerSyncManager.syncWithAniList(
                                context = context,
                                userNameOverride = aniListUsername
                            )
                            isSyncBusy = false
                            res.onSuccess { s ->
                                aniListUsername = s.accountName
                                Toast.makeText(
                                    context,
                                    "AniList synced (${s.accountName}): pulled ${s.pulledCount}, pushed ${s.pushedCount}",
                                    Toast.LENGTH_LONG
                                ).show()
                                showAniListDialog = false
                            }.onFailure { err ->
                                Toast.makeText(context, "AniList error: ${err.message}", Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary)
                ) {
                    Text(if (isSyncBusy) "Syncing..." else "Save & Sync", color = colors.onSurface, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAniListDialog = false }) {
                    Text("Close", color = colors.onSurfaceVariant)
                }
            }
        )
    }

    if (showMalDialog) {
        AlertDialog(
            onDismissRequest = { showMalDialog = false },
            containerColor = colors.surfaceContainerLow,
            title = { Text("MyAnimeList Sync Setup", fontWeight = FontWeight.Bold, color = colors.onSurface) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Authenticate with your MyAnimeList OAuth Client ID (PKCE redirect: novastream://auth/mal) or paste a MAL Bearer token.",
                        color = colors.onSurfaceVariant,
                        fontSize = 12.sp
                    )
                    OutlinedTextField(
                        value = malClientId,
                        onValueChange = { malClientId = it },
                        label = { Text("MAL Client ID (OAuth PKCE)", fontSize = 12.sp) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.primary,
                            unfocusedBorderColor = colors.outlineVariant,
                            focusedTextColor = colors.onSurface,
                            unfocusedTextColor = colors.onSurface
                        )
                    )
                    if (malClientId.isNotBlank()) {
                        OutlinedButton(
                            onClick = {
                                UserPreferences.setMalClientId(context, malClientId)
                                val url = com.example.novastreammobile.data.sync.TrackerSyncManager.buildMalOAuthUrl(context, malClientId)
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                showMalDialog = false
                            },
                            border = androidx.compose.foundation.BorderStroke(1.dp, CinemaAccent)
                        ) {
                            Text("Authorize via MyAnimeList Browser", fontSize = 12.sp, color = colors.primary)
                        }
                    }
                    OutlinedTextField(
                        value = malToken,
                        onValueChange = { malToken = it },
                        label = { Text("MAL Access Token", fontSize = 12.sp) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.primary,
                            unfocusedBorderColor = colors.outlineVariant,
                            focusedTextColor = colors.onSurface,
                            unfocusedTextColor = colors.onSurface
                        )
                    )
                    if (malToken.isNotBlank()) {
                        TextButton(
                            onClick = {
                                malUsername = ""
                                malToken = ""
                                UserPreferences.setMalUsername(context, "")
                                UserPreferences.setMalToken(context, "")
                                Toast.makeText(context, "MyAnimeList disconnected", Toast.LENGTH_SHORT).show()
                                showMalDialog = false
                            }
                        ) {
                            Text("Disconnect MyAnimeList", color = Color(0xFFEF4444), fontSize = 12.sp)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isSyncBusy && malToken.isNotBlank(),
                    onClick = {
                        isSyncBusy = true
                        UserPreferences.setMalClientId(context, malClientId)
                        UserPreferences.setMalToken(context, malToken)
                        coroutineScope.launch {
                            val res = com.example.novastreammobile.data.sync.TrackerSyncManager.syncWithMal(context)
                            isSyncBusy = false
                            res.onSuccess { s ->
                                malUsername = s.accountName
                                Toast.makeText(
                                    context,
                                    "MAL synced (${s.accountName}): pulled ${s.pulledCount}, pushed ${s.pushedCount}",
                                    Toast.LENGTH_LONG
                                ).show()
                                showMalDialog = false
                            }.onFailure { err ->
                                Toast.makeText(context, "MAL sync error: ${err.message}", Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary)
                ) {
                    Text(if (isSyncBusy) "Syncing..." else "Sync MAL", color = colors.onSurface, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showMalDialog = false }) {
                    Text("Close", color = colors.onSurfaceVariant)
                }
            }
        )
    }

    // Reset Confirmation Dialog
    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = colors.surfaceContainerLow,
            titleContentColor = colors.onSurface,
            textContentColor = colors.onSurfaceVariant,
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
                    Text("Reset Everything", fontWeight = FontWeight.Bold, color = colors.onSurface)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Cancel", color = colors.onSurfaceVariant)
                }
            }
        )
    }

    // Location Picker Bottom Sheet
    if (showLocationSheet) {
        ModalBottomSheet(
            onDismissRequest = { showLocationSheet = false },
            containerColor = colors.surfaceContainerLow,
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

    if (showWhatsNewSheet) {
        ModalBottomSheet(
            onDismissRequest = { showWhatsNewSheet = false },
            containerColor = colors.surfaceContainerLow,
            dragHandle = { BottomSheetDefaults.DragHandle(color = colors.onSurfaceVariant.copy(alpha = 0.4f)) }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Filled.SystemUpdate, contentDescription = null, tint = colors.primary)
                    Text(
                        text = "What's New in NovaStream",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                }

                listOf(
                    "v2.6.5 — Arc Timeline, Filler Badges & Live Countdowns" to listOf(
                        "• Arc Timeline pills (East Blue, Alabasta, Marineford, Wano, etc.) + CANON / MIXED / FILLER episode badges & Skip Fillers toggle",
                        "• Live '⏱ Ep N in Xd Xh' countdown badges on airing cards, Weekly Schedule & Anime Detail headers",
                        "• Dedicated What's New screen on updates separate from the 4-step new-user setup tour"
                    ),
                    "v2.6.4 — Unified Discover + Hindi Dub & 18+ Toggle" to listOf(
                        "• Merged Hindi Dub directly into Discover alongside the 'Newly Dubbed in Hindi' shelf & Anime Detail cross-links",
                        "• Added Series / Movies / 18+ Mature filters inside Hindi Dub with a Settings toggle (default OFF)"
                    ),
                    "v2.6.3 — Season 2 Leaderboard Reset & Stricter Anti-Cheat" to listOf(
                        "• Fresh Season 2 Leaderboard (leaderboard_v2) clearing legacy inflated scores",
                        "• Stricter 5-minute real playback verification, 24 eps/day XP cap & upper-bound sanity checks"
                    ),
                    "v2.6.2 — 4 New Anime Themes & Custom Theme Studio" to listOf(
                        "• Added Shadow Monarch, Sakura Blossom, Cyberpunk Neon, and Nichirin Gold presets",
                        "• Added Custom Theme Studio so you can craft your own live palette across PC & Mobile"
                    ),
                    "v2.6.1 — Verified Anti-Cheat XP, 100K Ranks & Rare Drops" to listOf(
                        "• Anti-cheat XP & leaderboard verification (manual Mark Watched no longer farms XP or hours)",
                        "• Mid-Hard 12-tier rank ladder up to 100,000 XP (Eternal Otaku God)",
                        "• 5% Rare Drop cosmetics, Streak Freezes, Weekend 2x XP, Near-Miss Discover bar, Heatmap Palettes & Streak Reminder alerts"
                    ),
                    "v2.6.0 — Watch Party, Local Subtitles & 1-Tap Handoff" to listOf(
                        "• Live Watch Party Rooms with 6-char codes, @username chat & synced Play/Pause/Seek across PC & Mobile",
                        "• Open Local Video (.mp4/.mkv) with external .srt/.ass/.vtt subtitles in Library",
                        "• Active 1-tap Send to PC / Resume from PC handoff right inside the player"
                    ),
                    "v2.5.1 — Polished In-App Updater & Clean Release Notes" to listOf(
                        "• Redesigned Update Available dialog with formatted release notes (no raw Markdown)",
                        "• Prevented update popup from overlapping first-launch & update onboarding"
                    ),
                    "v2.5.0 — Torii Emblem, Collage Onboarding & Cloud Profiles" to listOf(
                        "• New signature Torii gate app icon, splash logo & monochrome themed icon",
                        "• Full-screen animated anime poster collage onboarding & What's New tour",
                        "• Live first-run Theme & Audio setup plus Google Sign-In or Guest mode",
                        "• Cross-device sync across NovaStream PC, Mobile & nova-stream.app with custom @username privacy profiles"
                    ),
                    "v2.0.0 — Vivid Prism Redesign, Wrapped & Cloud Sync" to listOf(
                        "• 6 Stitch Color Themes + Pure OLED Black mode with live switching",
                        "• Hold any anime tile for desktop-style quick shortcuts (Play, Details, Watchlist, Download, Share)",
                        "• Player upgrades: Auto-Rotate on tilt, long-press 2.0x Turbo, pinch-to-zoom, 5 crop presets & Ep N+1 pre-fetch",
                        "• WatchAnimeWorld-first multi-site Hindi Dub search & fixed Japanese Sub soft subtitles",
                        "• Smart Downloads on Wi-Fi, Auto-Delete watched, Download audio badges & Remaining watchlist time",
                        "• Interactive 2026 NovaStream Wrapped, Google Drive Cloud Backup, Leaderboard & Discord bug reporter"
                    ),
                    "v1.5.9.1 — Playback & HTTP/2 Hotfix" to listOf(
                        "• Fixed ExoPlayer 'Source error' (HTTP 403) by upgrading video transport to OkHttp HTTP/2",
                        "• Added segment health verification & automatic fallback across stream servers"
                    ),
                    "v1.5.9 — Player Overlay Cleanup" to listOf(
                        "• Removed the overlapping bottom Prev/Next episode pill so the seekbar stays clear"
                    ),
                    "v1.5.8 — Player Controls & Keep-Awake Fix" to listOf(
                        "• Fixed Play/Pause, -10s/+10s, and Prev/Next Episode controls in Player",
                        "• Fixed display turning off mid-episode when system timeout is short",
                        "• Added responsive bottom seekbar with YouTube-style live time preview"
                    ),
                    "v1.5.7 — Cinema Polish & Movies" to listOf(
                        "• Floating Glass Cinema Dock & branded Settings header card",
                        "• Anime Movies filter (All | Series | Movies) + Top Anime Movies shelf",
                        "• Center horizontal swipe-to-seek gesture with live time preview HUD",
                        "• Sticky translucent detail header, quick Share, and Mark All Watched",
                        "• Library quick filters across Downloads & Watch History"
                    ),
                    "v1.5.6 — Stats, Achievements & Auto-Updater" to listOf(
                        "• Expanded mid-hard Anime Stats achievements & shareable Stats Card",
                        "• Auto-update dialog pop-up check on app launch + live Firebase presence"
                    ),
                    "v1.5.5 — Stats & Hindi Dub Polish" to listOf(
                        "• Interactive Watch Stats & Ranks with genre mastery insights",
                        "• Isolated Hindi Dub tab with multi-season support & downloads"
                    )
                ).forEachIndexed { idx, (versionTitle, bullets) ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (idx == 0) colors.primaryContainer.copy(alpha = 0.28f) else colors.surfaceContainer)
                            .border(
                                1.dp,
                                if (idx == 0) colors.primary else colors.outlineVariant,
                                RoundedCornerShape(14.dp)
                            )
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = versionTitle,
                            color = if (idx == 0) colors.onSurface else colors.primary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        bullets.forEach { line ->
                            Text(
                                text = line,
                                color = colors.onSurfaceVariant,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }
    }


    // Sheet 1: Audio & Streaming Quality
    if (showAudioQualitySheet) {
        ModalBottomSheet(
            onDismissRequest = { showAudioQualitySheet = false },
            containerColor = colors.surfaceContainerLow,
            dragHandle = { BottomSheetDefaults.DragHandle(color = colors.onSurfaceVariant.copy(alpha = 0.4f)) }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Audio & Video Quality",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.onSurface
                )

                Text(
                    text = "Default Audio Language",
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                    fontSize = 14.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val isSub = preferredAudio == UserPreferences.AUDIO_SUB
                    AudioOptionCard(
                        modifier = Modifier.weight(1f),
                        emoji = "🇯🇵",
                        title = "Sub (Japanese)",
                        badge = "ORIGINAL",
                        subtitle = "Original voice with subtitles",
                        isSelected = isSub,
                        onClick = {
                            if (!isSub) {
                                preferredAudio = UserPreferences.AUDIO_SUB
                                UserPreferences.setPreferredAudioLanguage(context, UserPreferences.AUDIO_SUB)
                                Toast.makeText(context, "Default audio set to Japanese Sub", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                    val isDub = preferredAudio == UserPreferences.AUDIO_DUB
                    AudioOptionCard(
                        modifier = Modifier.weight(1f),
                        emoji = "🇺🇸",
                        title = "Dub (English)",
                        badge = "DUB",
                        subtitle = "English voiceover (falls back to Sub)",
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

                HorizontalDivider(color = colors.outlineVariant)

                Text(
                    text = "Default Video Resolution",
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                    fontSize = 14.sp
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QualityCard(
                            modifier = Modifier.weight(1f),
                            label = "Auto (Adaptive)",
                            desc = "Best quality for connection",
                            isSelected = selectedQuality == UserPreferences.QUALITY_AUTO,
                            onClick = {
                                selectedQuality = UserPreferences.QUALITY_AUTO
                                UserPreferences.setDefaultQuality(context, UserPreferences.QUALITY_AUTO)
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
                            }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QualityCard(
                            modifier = Modifier.weight(1f),
                            label = "720p HD",
                            desc = "Balanced data usage",
                            isSelected = selectedQuality == UserPreferences.QUALITY_720,
                            onClick = {
                                selectedQuality = UserPreferences.QUALITY_720
                                UserPreferences.setDefaultQuality(context, UserPreferences.QUALITY_720)
                            }
                        )
                        QualityCard(
                            modifier = Modifier.weight(1f),
                            label = "480p Saver",
                            desc = "Lowest data usage",
                            isSelected = selectedQuality == UserPreferences.QUALITY_480,
                            onClick = {
                                selectedQuality = UserPreferences.QUALITY_480
                                UserPreferences.setDefaultQuality(context, UserPreferences.QUALITY_480)
                            }
                        )
                    }
                }
            }
        }
    }

    // Sheet 1.5: 4K Anime Upscaler (Anime4K GPU)
    if (showUpscalerSheet) {
        ModalBottomSheet(
            onDismissRequest = { showUpscalerSheet = false },
            containerColor = colors.surfaceContainerLow,
            dragHandle = { BottomSheetDefaults.DragHandle(color = colors.onSurfaceVariant.copy(alpha = 0.4f)) }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "4K Anime Upscaler (GPU)",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface
                )
                Text(
                    text = "Real-time OpenGL ES Anime4K sharpening inside the Media3 video player.",
                    fontSize = 12.5.sp,
                    color = colors.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QualityCard(
                        modifier = Modifier.weight(1f),
                        label = "Off",
                        desc = "Original stream",
                        isSelected = anime4kMode.equals("off", ignoreCase = true),
                        onClick = {
                            anime4kMode = "off"
                            UserPreferences.setAnime4KMode(context, "off")
                        }
                    )
                    QualityCard(
                        modifier = Modifier.weight(1f),
                        label = "4K Fast",
                        desc = "Light sharpen",
                        isSelected = anime4kMode.equals("fast", ignoreCase = true),
                        onClick = {
                            anime4kMode = "fast"
                            UserPreferences.setAnime4KMode(context, "fast")
                        }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QualityCard(
                        modifier = Modifier.weight(1f),
                        label = "4K Crisp",
                        desc = "Balanced (Default)",
                        isSelected = anime4kMode.equals("crisp", ignoreCase = true),
                        onClick = {
                            anime4kMode = "crisp"
                            UserPreferences.setAnime4KMode(context, "crisp")
                        }
                    )
                    QualityCard(
                        modifier = Modifier.weight(1f),
                        label = "4K HQ",
                        desc = "Maximum clarity",
                        isSelected = anime4kMode.equals("hq", ignoreCase = true),
                        onClick = {
                            anime4kMode = "hq"
                            UserPreferences.setAnime4KMode(context, "hq")
                        }
                    )
                }
            }
        }
    }

    // Sheet 2: Player Controls & Subtitles
    if (showPlayerSubtitlesSheet) {
        ModalBottomSheet(
            onDismissRequest = { showPlayerSubtitlesSheet = false },
            containerColor = colors.surfaceContainerLow,
            dragHandle = { BottomSheetDefaults.DragHandle(color = colors.onSurfaceVariant.copy(alpha = 0.4f)) }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Player & Subtitles",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.onSurface
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Seek Jump Duration", fontWeight = FontWeight.Bold, color = colors.onSurface, fontSize = 14.sp)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5, 10, 15, 30).forEach { sec ->
                            val isSelected = seekDuration == sec
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) colors.primaryContainer else colors.surfaceContainer,
                                border = BorderStroke(1.dp, if (isSelected) colors.primary else colors.outlineVariant),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        seekDuration = sec
                                        UserPreferences.setSeekDuration(context, sec)
                                    }
                            ) {
                                Box(modifier = Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "${sec}s",
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) colors.onPrimaryContainer else colors.onSurface,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surfaceContainer,
                    border = BorderStroke(1.dp, colors.outlineVariant)
                ) {
                    Column {
                        SettingSwitchRow(
                            title = "Auto-Skip Openings",
                            subtitle = "Shows quick Skip Intro button during openings",
                            checked = autoSkipIntro,
                            onCheckedChange = {
                                autoSkipIntro = it
                                UserPreferences.setAutoSkipIntro(context, it)
                            }
                        )
                        HorizontalDivider(color = colors.outlineVariant)
                        SettingSwitchRow(
                            title = "Auto-Play Next Episode",
                            subtitle = "Automatically starts the next episode",
                            checked = autoPlayNext,
                            onCheckedChange = {
                                autoPlayNext = it
                                UserPreferences.setAutoPlayNext(context, it)
                            }
                        )
                        HorizontalDivider(color = colors.outlineVariant)
                        SettingSwitchRow(
                            title = "Hardware Acceleration",
                            subtitle = "Smooth GPU video decoding",
                            checked = hardwareAccel,
                            onCheckedChange = {
                                hardwareAccel = it
                                UserPreferences.setHardwareAcceleration(context, it)
                            }
                        )
                        HorizontalDivider(color = colors.outlineVariant)
                        SettingSwitchRow(
                            title = "Auto Fullscreen Landscape",
                            subtitle = "Starts episodes in fullscreen landscape (Netflix style) and exits to portrait",
                            checked = playerAutoRotate,
                            onCheckedChange = {
                                playerAutoRotate = it
                                UserPreferences.setPlayerAutoRotate(context, it)
                            }
                        )
                        HorizontalDivider(color = colors.outlineVariant)
                        SettingSwitchRow(
                            title = "Spoiler-Free Seek & Thumbnails",
                            subtitle = "Hides episode preview thumbnails for unwatched episodes",
                            checked = spoilerFreeMode,
                            onCheckedChange = {
                                spoilerFreeMode = it
                                UserPreferences.setSpoilerFreeMode(context, it)
                            }
                        )
                    }
                }

                Text("Subtitle Preview & Style", fontWeight = FontWeight.Bold, color = colors.onSurface, fontSize = 14.sp)
                SubtitlePreviewBox(
                    fontSizeSp = subtitleFontSize,
                    textColorKey = subtitleTextColor,
                    bgStyleKey = subtitleBgStyle,
                    edgeStyleKey = subtitleEdgeStyle
                )

                Text("Text Size", fontWeight = FontWeight.SemiBold, color = colors.onSurfaceVariant, fontSize = 12.5.sp)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "Small" to UserPreferences.SUBTITLE_SIZE_SMALL,
                        "Medium" to UserPreferences.SUBTITLE_SIZE_MEDIUM,
                        "Large" to UserPreferences.SUBTITLE_SIZE_LARGE,
                        "XL" to UserPreferences.SUBTITLE_SIZE_XLARGE
                    ).forEach { (label, sz) ->
                        val isSelected = subtitleFontSize == sz
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) colors.primaryContainer else colors.surfaceContainer,
                            border = BorderStroke(1.dp, if (isSelected) colors.primary else colors.outlineVariant),
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    subtitleFontSize = sz
                                    UserPreferences.setSubtitleFontSize(context, sz)
                                }
                        ) {
                            Box(modifier = Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (isSelected) colors.onPrimaryContainer else colors.onSurface)
                            }
                        }
                    }
                }

                Text("Text Color", fontWeight = FontWeight.SemiBold, color = colors.onSurfaceVariant, fontSize = 12.5.sp)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        Triple("White", UserPreferences.SUBTITLE_COLOR_WHITE, Color.White),
                        Triple("Gold", UserPreferences.SUBTITLE_COLOR_YELLOW, Color(0xFFFFE600)),
                        Triple("Cyan", UserPreferences.SUBTITLE_COLOR_CYAN, Color(0xFF00E5FF)),
                        Triple("Green", UserPreferences.SUBTITLE_COLOR_GREEN, Color(0xFF10B981))
                    ).forEach { (label, key, swatch) ->
                        val isSelected = subtitleTextColor == key
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) colors.primaryContainer else colors.surfaceContainer,
                            border = BorderStroke(1.dp, if (isSelected) colors.primary else colors.outlineVariant),
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    subtitleTextColor = key
                                    UserPreferences.setSubtitleTextColor(context, key)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(swatch).border(0.5.dp, colors.outlineVariant, CircleShape))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = if (isSelected) colors.onPrimaryContainer else colors.onSurface)
                            }
                        }
                    }
                }

                Text("Background & Edge", fontWeight = FontWeight.SemiBold, color = colors.onSurfaceVariant, fontSize = 12.5.sp)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "None" to UserPreferences.SUBTITLE_BG_NONE,
                        "50%" to UserPreferences.SUBTITLE_BG_SEMI,
                        "Solid" to UserPreferences.SUBTITLE_BG_SOLID
                    ).forEach { (label, key) ->
                        val isSelected = subtitleBgStyle == key
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) colors.primaryContainer else colors.surfaceContainer,
                            border = BorderStroke(1.dp, if (isSelected) colors.primary else colors.outlineVariant),
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    subtitleBgStyle = key
                                    UserPreferences.setSubtitleBgStyle(context, key)
                                }
                        ) {
                            Box(modifier = Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (isSelected) colors.onPrimaryContainer else colors.onSurface)
                            }
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "Outline" to UserPreferences.SUBTITLE_EDGE_OUTLINE,
                        "Shadow" to UserPreferences.SUBTITLE_EDGE_SHADOW,
                        "Clean" to UserPreferences.SUBTITLE_EDGE_NONE
                    ).forEach { (label, key) ->
                        val isSelected = subtitleEdgeStyle == key
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) colors.primaryContainer else colors.surfaceContainer,
                            border = BorderStroke(1.dp, if (isSelected) colors.primary else colors.outlineVariant),
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    subtitleEdgeStyle = key
                                    UserPreferences.setSubtitleEdgeStyle(context, key)
                                }
                        ) {
                            Box(modifier = Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (isSelected) colors.onPrimaryContainer else colors.onSurface)
                            }
                        }
                    }
                }
            }
        }
    }

    // Sheet 3: Downloads & Storage
    if (showStorageSheet) {
        ModalBottomSheet(
            onDismissRequest = { showStorageSheet = false },
            containerColor = colors.surfaceContainerLow,
            dragHandle = { BottomSheetDefaults.DragHandle(color = colors.onSurfaceVariant.copy(alpha = 0.4f)) }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Downloads & Storage", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = colors.onSurface)

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surfaceContainer,
                    border = BorderStroke(1.dp, colors.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Save Folder", fontWeight = FontWeight.Bold, color = colors.onSurface, fontSize = 14.sp)
                                Text(
                                    text = when (downloadLocationType) {
                                        UserPreferences.LOCATION_MOVIES -> "Movies Folder"
                                        UserPreferences.LOCATION_DOWNLOADS -> "Downloads Folder"
                                        UserPreferences.LOCATION_SD_CARD -> "SD Card"
                                        else -> "App Storage (Default)"
                                    },
                                    color = colors.primary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            FilledTonalButton(
                                onClick = { showLocationSheet = true },
                                shape = RoundedCornerShape(99.dp)
                            ) {
                                Text("Change", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = colors.surfaceContainerHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(ClipData.newPlainText("NovaStream Path", currentDownloadDir.absolutePath))
                                    Toast.makeText(context, "Path copied", Toast.LENGTH_SHORT).show()
                                }
                        ) {
                            Text(
                                text = currentDownloadDir.absolutePath,
                                color = colors.onSurfaceVariant,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.padding(10.dp)
                            )
                        }

                        if (totalSpace > 0) {
                            Text(
                                text = "${UserPreferences.formatStorageSize(freeSpace)} free of ${UserPreferences.formatStorageSize(totalSpace)}",
                                fontSize = 11.5.sp,
                                color = colors.onSurfaceVariant
                            )
                            LinearProgressIndicator(
                                progress = { usedPercent },
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(99.dp)),
                                color = if (usedPercent > 0.9f) colors.error else colors.primary,
                                trackColor = colors.surfaceContainerHighest
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surfaceContainer,
                    border = BorderStroke(1.dp, colors.outlineVariant)
                ) {
                    Column {
                        SettingSwitchRow(
                            title = "Download Over Wi-Fi Only",
                            subtitle = "Saves mobile data by pausing downloads off Wi-Fi",
                            checked = wifiOnlyDownloads,
                            onCheckedChange = {
                                wifiOnlyDownloads = it
                                UserPreferences.setDownloadOverWifiOnly(context, it)
                            }
                        )
                        HorizontalDivider(color = colors.outlineVariant)
                        SettingSwitchRow(
                            title = "Smart Downloads (Wi-Fi)",
                            subtitle = "Auto-downloads next 2 unwatched episodes on Wi-Fi",
                            checked = smartDownloadsEnabled,
                            onCheckedChange = {
                                smartDownloadsEnabled = it
                                UserPreferences.setSmartDownloadsEnabled(context, it)
                            }
                        )
                        HorizontalDivider(color = colors.outlineVariant)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Auto-Delete Watched Downloads",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                color = colors.onSurface
                            )
                            Text(
                                text = "Automatically removes completed files after watching",
                                fontSize = 12.sp,
                                color = colors.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    UserPreferences.AUTO_DELETE_OFF to "Off",
                                    UserPreferences.AUTO_DELETE_KEEP_LAST_1 to "Keep Last 1",
                                    UserPreferences.AUTO_DELETE_AFTER_24H to "After 24h"
                                ).forEach { (mode, label) ->
                                    val selected = autoDeleteDownloadsMode == mode
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            autoDeleteDownloadsMode = mode
                                            UserPreferences.setAutoDeleteDownloadsMode(context, mode)
                                            if (mode != UserPreferences.AUTO_DELETE_OFF) {
                                                EpisodeDownloadManager.cleanupWatchedDownloadsAsync(context)
                                            }
                                        },
                                        label = { Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold) }
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = colors.outlineVariant)
                        SettingSwitchRow(
                            title = "Low-RAM Device Optimization",
                            subtitle = "Disables heavy blur effects and caps image memory cache",
                            checked = lowRamMode,
                            onCheckedChange = {
                                lowRamMode = it
                                UserPreferences.setLowRamMode(context, it)
                            }
                        )
                        HorizontalDivider(color = colors.outlineVariant)
                        SettingActionRow(
                            icon = Icons.Filled.Delete,
                            iconTint = colors.primary,
                            title = "Clear Video & Image Cache",
                            subtitle = "Frees temporary buffer and poster cache",
                            onClick = {
                                try {
                                    coil.Coil.imageLoader(context).diskCache?.clear()
                                    coil.Coil.imageLoader(context).memoryCache?.clear()
                                    context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
                                } catch (_: Exception) {}
                                Toast.makeText(context, "Cache cleared", Toast.LENGTH_SHORT).show()
                            }
                        )
                        HorizontalDivider(color = colors.outlineVariant)
                        SettingActionRow(
                            icon = Icons.Filled.Warning,
                            iconTint = colors.error,
                            title = "Reset Watch History & Library",
                            subtitle = "Permanently erase local history, streaks, and watchlist",
                            onClick = { showResetDialog = true }
                        )
                    }
                }
            }
        }
    }

    // Sheet 4: Transfer Codes, Local Backups & Trackers
    if (showBackupTrackersSheet) {
        ModalBottomSheet(
            onDismissRequest = { showBackupTrackersSheet = false },
            containerColor = colors.surfaceContainerLow,
            dragHandle = { BottomSheetDefaults.DragHandle(color = colors.onSurfaceVariant.copy(alpha = 0.4f)) }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Backups & Trackers", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = colors.onSurface)

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surfaceContainer,
                    border = BorderStroke(1.dp, colors.outlineVariant)
                ) {
                    Column {
                        SettingActionRow(
                            icon = Icons.Filled.ContentCopy,
                            iconTint = colors.primary,
                            title = "Copy NOVA2 Sync Code",
                            subtitle = "Copy compressed backup string for another phone",
                            onClick = {
                                coroutineScope.launch {
                                    BackupManager.encodeSyncCode(context).onSuccess { (code, sum) ->
                                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cb.setPrimaryClip(ClipData.newPlainText("NovaStream Sync Code", code))
                                        Toast.makeText(context, "Copied NOVA2 code (${sum.libraryCount} anime · ${sum.historyCount} eps)", Toast.LENGTH_LONG).show()
                                    }.onFailure { err ->
                                        Toast.makeText(context, "Sync code failed: ${err.message}", Toast.LENGTH_LONG).show()
                                    }
                                }
                            }
                        )
                        HorizontalDivider(color = colors.outlineVariant)
                        SettingActionRow(
                            icon = Icons.Filled.QrCode,
                            iconTint = colors.primary,
                            title = "Paste NOVA2 Sync Code",
                            subtitle = "Restore from another device without signing in",
                            onClick = {
                                syncCodeInput = ""
                                showSyncCodeImportDialog = true
                            }
                        )
                        HorizontalDivider(color = colors.outlineVariant)
                        SettingActionRow(
                            icon = Icons.Filled.Upload,
                            iconTint = colors.primary,
                            title = "Export Backup File (.json)",
                            subtitle = "Save a copy to your phone storage",
                            onClick = { exportBackupLauncher.launch("novastream_backup_v2.json") }
                        )
                        HorizontalDivider(color = colors.outlineVariant)
                        SettingActionRow(
                            icon = Icons.Filled.Restore,
                            iconTint = colors.primary,
                            title = "Restore from File (.json)",
                            subtitle = "Merge or replace data from a backup file",
                            onClick = { showImportModeDialog = true }
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surfaceContainer,
                    border = BorderStroke(1.dp, colors.outlineVariant)
                ) {
                    Column {
                        SettingActionRow(
                            icon = Icons.Filled.Sync,
                            iconTint = if (aniListUsername.isNotBlank()) colors.tertiary else colors.primary,
                            title = "AniList Sync",
                            subtitle = if (aniListUsername.isNotBlank()) "Connected: $aniListUsername" else "Link AniList account for watchlist sync",
                            onClick = { showAniListDialog = true }
                        )
                        HorizontalDivider(color = colors.outlineVariant)
                        SettingActionRow(
                            icon = Icons.Filled.CloudDone,
                            iconTint = if (malToken.isNotBlank()) colors.tertiary else colors.primary,
                            title = "MyAnimeList (MAL) Sync",
                            subtitle = if (malToken.isNotBlank()) "Connected: ${malUsername.ifBlank { "MAL" }}" else "Link MyAnimeList account",
                            onClick = { showMalDialog = true }
                        )
                        HorizontalDivider(color = colors.outlineVariant)
                        SettingSwitchRow(
                            title = "Auto-Sync Episode Progress",
                            subtitle = "Updates AniList / MAL automatically after watching",
                            checked = autoSyncAniList,
                            onCheckedChange = {
                                autoSyncAniList = it
                                UserPreferences.setAutoSyncAniList(context, it)
                            }
                        )
                    }
                }
            }
        }
    }

    // Main Simplified Stitch Settings Scroll
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 6.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Account & Cloud Backup Hero Card
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surfaceContainerLow,
                border = BorderStroke(1.dp, if (authState.isSignedIn) colors.tertiary.copy(alpha = 0.6f) else colors.outlineVariant)
            ) {
                if (!authState.isSignedIn) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.Person, contentDescription = null, tint = colors.onPrimaryContainer)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Sign in with Google", color = colors.onSurface, fontWeight = FontWeight.Bold, fontSize = 15.5.sp)
                                Text(
                                    "Automatically sync Continue Watching & Watchlist across Mobile, PC, and Web",
                                    color = colors.onSurfaceVariant,
                                    fontSize = 12.sp
                                )
                            }
                        }

                        Button(
                            onClick = {
                                isSigningIn = true
                                googleSignInLauncher.launch(AuthManager.buildSignInIntent(context, requestDriveScope = true))
                            },
                            enabled = !isSigningIn,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.primary,
                                contentColor = colors.onPrimary
                            ),
                            shape = RoundedCornerShape(99.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (isSigningIn) {
                                CircularProgressIndicator(color = colors.onPrimary, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Connecting...", fontWeight = FontWeight.Bold)
                            } else {
                                Text("Continue with Google", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    val effectiveProf = UserPreferences.resolveEffectiveProfile(
                        context = context,
                        uid = authState.uid,
                        googleDisplayName = authState.displayName,
                        googleEmail = authState.email,
                        googlePhotoUrl = authState.photoUrl
                    )
                    val ringColor = try {
                        Color(android.graphics.Color.parseColor(effectiveProf.avatarColor))
                    } catch (_: Exception) {
                        colors.primary
                    }
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (!effectiveProf.photoUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = effectiveProf.photoUrl,
                                    contentDescription = effectiveProf.displayName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .border(2.dp, ringColor, CircleShape)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(ringColor.copy(alpha = 0.22f))
                                        .border(2.dp, ringColor, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = effectiveProf.avatarEmoji ?: "⛩️",
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.onSurface
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${effectiveProf.displayName}  ${effectiveProf.handle}",
                                    color = colors.onSurface,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    maxLines = 1
                                )
                                val subtitleInfo = when {
                                    rtCloudStatus.permissionDenied -> "RTDB /users rule needed for live sync"
                                    rtCloudStatus.lastSyncAt > 0L -> "Auto-Sync Live · ${formatSyncTime(rtCloudStatus.lastSyncAt)}"
                                    rtCloudStatus.active -> "Auto-Sync Active · ${if (effectiveProf.hidePersonalInfo) "Privacy On" else (effectiveProf.maskedEmail ?: "Google")}"
                                    lastCloudBackupTs > 0L -> "Synced ${formatSyncTime(lastCloudBackupTs)}"
                                    else -> if (effectiveProf.hidePersonalInfo) "Personal info hidden" else (effectiveProf.maskedEmail ?: "Google Account Ready")
                                }
                                Text(
                                    text = subtitleInfo,
                                    color = when {
                                        rtCloudStatus.permissionDenied -> colors.error
                                        rtCloudStatus.active || lastCloudBackupTs > 0L -> colors.tertiary
                                        else -> colors.onSurfaceVariant
                                    },
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            IconButton(
                                onClick = {
                                    coroutineScope.launch {
                                        AuthManager.signOut(context)
                                        Toast.makeText(context, "Signed out", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign Out", tint = colors.onSurfaceVariant)
                            }
                        }

                        HorizontalDivider(color = colors.outlineVariant)

                        SettingActionRow(
                            icon = Icons.Filled.Person,
                            iconTint = colors.primary,
                            title = "Customize Profile & Privacy",
                            subtitle = "${effectiveProf.handle} · ${if (userProfile.hidePersonalInfo) "Google email & photo hidden" else "Google info visible"}",
                            onClick = { showProfileEditorDialog = true }
                        )

                        HorizontalDivider(color = colors.outlineVariant)

                        SettingActionRow(
                            icon = Icons.Filled.CloudUpload,
                            iconTint = colors.primary,
                            title = if (isCloudBusy) "Backing up to Drive..." else "Back Up Now to Google Drive",
                            subtitle = "Saves library, history, XP & theme privately",
                            onClick = { if (!isCloudBusy) runDriveBackup() }
                        )

                        HorizontalDivider(color = colors.outlineVariant)

                        SettingActionRow(
                            icon = Icons.Filled.Person,
                            iconTint = colors.primary,
                            title = "Customize Profile & Privacy",
                            subtitle = "${effectiveProf.handle} · ${if (userProfile.hidePersonalInfo) "Google email & photo hidden" else "Google info visible"}",
                            onClick = { showProfileEditorDialog = true }
                        )

                        HorizontalDivider(color = colors.outlineVariant)

                        SettingActionRow(
                            icon = Icons.Filled.CloudDownload,
                            iconTint = colors.primary,
                            title = "Restore from Google Drive",
                            subtitle = "Pull saved Watchlist & History onto this phone",
                            onClick = { if (!isCloudBusy) showDriveRestoreDialog = true }
                        )

                        HorizontalDivider(color = colors.outlineVariant)

                        SettingSwitchRow(
                            title = "Auto-Backup",
                            subtitle = "Quietly backs up when closing the app",
                            checked = autoCloudBackup,
                            onCheckedChange = {
                                autoCloudBackup = it
                                UserPreferences.setAutoCloudBackupEnabled(context, it)
                            }
                        )

                        HorizontalDivider(color = colors.outlineVariant)

                        SettingSwitchRow(
                            title = "Show Me on Leaderboard",
                            subtitle = "Share rank & stats for community Compare",
                            checked = shareLeaderboard,
                            onCheckedChange = { enabled ->
                                shareLeaderboard = enabled
                                UserPreferences.setShareStatsLeaderboard(context, enabled)
                                if (!enabled) {
                                    coroutineScope.launch {
                                        StatsLeaderboardManager.removeCurrentUserFromLeaderboard(context)
                                        Toast.makeText(context, "Hidden from public leaderboard", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }

        // 2. Theme & Appearance Picker (All Stitch Palettes)
        item {
            Text(
                text = "THEME & APPEARANCE",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
                color = colors.primary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surfaceContainerLow,
                border = BorderStroke(1.dp, colors.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Palette, contentDescription = null, tint = colors.primary, modifier = Modifier.size(18.dp))
                        Text("Color Theme", fontWeight = FontWeight.Bold, color = colors.onSurface, fontSize = 14.5.sp)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        NovaThemePreset.entries.forEach { preset ->
                            val selected = preset == NovaThemeState.preset
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) colors.primaryContainer.copy(alpha = 0.25f) else colors.surfaceContainer,
                                border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) colors.primary else colors.outlineVariant),
                                modifier = Modifier
                                    .width(136.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { NovaThemeState.selectPreset(context, preset) }
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(preset.swatchSurface).border(1.dp, colors.outlineVariant, CircleShape))
                                            Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(preset.swatchPrimary))
                                            Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(preset.swatchSecondary))
                                        }
                                        if (selected) {
                                            Icon(Icons.Filled.Check, contentDescription = null, tint = colors.primary, modifier = Modifier.size(15.dp))
                                        }
                                    }
                                    Text(
                                        text = preset.displayName,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.onSurface,
                                        maxLines = 1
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

                    if (NovaThemeState.preset == com.example.novastreammobile.theme.NovaThemePreset.CUSTOM) {
                        val spec = NovaThemeState.customSpec
                        val accentSwatches = listOf("#8B5CF6", "#EC4899", "#E11D48", "#38BDF8", "#10B981", "#F59E0B", "#EF4444", "#A855F7")
                        val bgSwatches = listOf("#090910", "#05070D", "#120A14", "#0A120E", "#120E0A", "#F8F7FC")
                        val surfSwatches = listOf("#12121D", "#0E1424", "#1D101E", "#12211A", "#1E1610", "#FFFFFF")
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = colors.surfaceContainer,
                            border = BorderStroke(1.dp, colors.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Custom Theme Studio", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = colors.onSurface)
                                Text("Primary Accent", fontSize = 11.sp, color = colors.onSurfaceVariant)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    accentSwatches.forEach { hex ->
                                        val col = Color(android.graphics.Color.parseColor(hex))
                                        val sel = spec.primaryHex.equals(hex, ignoreCase = true)
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(col)
                                                .border(if (sel) 2.5.dp else 1.dp, if (sel) Color.White else colors.outlineVariant, CircleShape)
                                                .clickable {
                                                    NovaThemeState.updateCustomTheme(context, spec.copy(primaryHex = hex))
                                                }
                                        )
                                    }
                                }
                                Text("Secondary Accent", fontSize = 11.sp, color = colors.onSurfaceVariant)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    accentSwatches.forEach { hex ->
                                        val col = Color(android.graphics.Color.parseColor(hex))
                                        val sel = spec.secondaryHex.equals(hex, ignoreCase = true)
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(col)
                                                .border(if (sel) 2.5.dp else 1.dp, if (sel) Color.White else colors.outlineVariant, CircleShape)
                                                .clickable {
                                                    NovaThemeState.updateCustomTheme(context, spec.copy(secondaryHex = hex))
                                                }
                                        )
                                    }
                                }
                                Text("Background & Surface", fontSize = 11.sp, color = colors.onSurfaceVariant)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    bgSwatches.forEachIndexed { idx, hex ->
                                        val col = Color(android.graphics.Color.parseColor(hex))
                                        val surfHex = surfSwatches[idx]
                                        val isLightBg = idx == bgSwatches.lastIndex
                                        val sel = spec.bgHex.equals(hex, ignoreCase = true)
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(col)
                                                .border(if (sel) 2.5.dp else 1.dp, if (sel) colors.primary else colors.outlineVariant, CircleShape)
                                                .clickable {
                                                    NovaThemeState.updateCustomTheme(
                                                        context,
                                                        spec.copy(bgHex = hex, surfaceHex = surfHex, isLight = isLightBg)
                                                    )
                                                }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (!NovaThemeState.preset.isLight) {
                        HorizontalDivider(color = colors.outlineVariant)
                        SettingSwitchRow(
                            title = "Pure Black OLED Mode",
                            subtitle = "True #000000 background for AMOLED battery savings",
                            checked = oledMode,
                            onCheckedChange = {
                                oledMode = it
                                NovaThemeState.setOled(context, it)
                            }
                        )
                    }
                }
            }
        }

        // 3. Playback & Subtitles Grouped Card
        item {
            Text(
                text = "PLAYBACK & QUALITY",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
                color = colors.primary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surfaceContainerLow,
                border = BorderStroke(1.dp, colors.outlineVariant)
            ) {
                Column {
                    SettingChevronRow(
                        icon = Icons.Filled.PlayArrow,
                        title = "Audio & Video Quality",
                        subtitle = "Language track and default stream resolution",
                        badgeText = "${if (preferredAudio == UserPreferences.AUDIO_DUB) "Dub" else "Sub"} · ${selectedQuality.uppercase()}",
                        onClick = { showAudioQualitySheet = true }
                    )
                    HorizontalDivider(color = colors.outlineVariant)
                    SettingChevronRow(
                        icon = Icons.Filled.AutoAwesome,
                        title = "4K Anime Upscaler (GPU)",
                        subtitle = "Real-time Anime4K OpenGL shader inside the player",
                        badgeText = anime4kMode.uppercase(),
                        onClick = { showUpscalerSheet = true }
                    )
                    HorizontalDivider(color = colors.outlineVariant)
                    SettingChevronRow(
                        icon = Icons.Filled.Subtitles,
                        title = "Player Controls & Subtitles",
                        subtitle = "Seek jump (${seekDuration}s), Auto-Skip, subtitle styling",
                        badgeText = if (autoSkipIntro) "Auto-Skip" else "Custom",
                        onClick = { showPlayerSubtitlesSheet = true }
                    )
                    HorizontalDivider(color = colors.outlineVariant)
                    SettingSwitchRow(
                        title = "Show 18+ / Mature Hindi Content",
                        subtitle = "Shows the 18+ filter & mature titles in Hindi Dub (default off)",
                        checked = showMatureHindi,
                        onCheckedChange = {
                            showMatureHindi = it
                            UserPreferences.setShowMatureHindi(context, it)
                        }
                    )
                }
            }
        }

        // 4. Storage, Backups & Trackers Grouped Card
        item {
            Text(
                text = "STORAGE & INTEGRATIONS",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
                color = colors.primary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surfaceContainerLow,
                border = BorderStroke(1.dp, colors.outlineVariant)
            ) {
                Column {
                    val folderLabel = when (downloadLocationType) {
                        UserPreferences.LOCATION_MOVIES -> "Movies"
                        UserPreferences.LOCATION_DOWNLOADS -> "Downloads"
                        UserPreferences.LOCATION_SD_CARD -> "SD Card"
                        else -> "App Storage"
                    }
                    SettingChevronRow(
                        icon = Icons.Filled.Folder,
                        title = "Downloads & Storage",
                        subtitle = "Save folder ($folderLabel), Wi-Fi rule & cache",
                        badgeText = UserPreferences.formatStorageSize(freeSpace) + " free",
                        onClick = { showStorageSheet = true }
                    )
                    HorizontalDivider(color = colors.outlineVariant)
                    val trackerLabel = when {
                        aniListUsername.isNotBlank() && malToken.isNotBlank() -> "AL + MAL"
                        aniListUsername.isNotBlank() -> "AniList"
                        malToken.isNotBlank() -> "MAL"
                        else -> "Transfer"
                    }
                    SettingChevronRow(
                        icon = Icons.Filled.Tune,
                        title = "Backups, NOVA2 Codes & Trackers",
                        subtitle = "JSON export/import, AniList & MyAnimeList sync",
                        badgeText = trackerLabel,
                        onClick = { showBackupTrackersSheet = true }
                    )
                }
            }
        }

        // 5. About & App Updates Card
        item {
            Text(
                text = "UPDATES & ABOUT",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
                color = colors.primary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surfaceContainerLow,
                border = BorderStroke(1.dp, colors.outlineVariant)
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_novastream_logo),
                            contentDescription = "NovaStream Logo",
                            modifier = Modifier.size(42.dp).clip(RoundedCornerShape(10.dp))
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = if (BuildConfig.IS_BETA) "NovaStream Beta" else "NovaStream Mobile",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = colors.onSurface
                                )
                                if (BuildConfig.IS_BETA) {
                                    Surface(shape = RoundedCornerShape(6.dp), color = colors.secondaryContainer) {
                                        Text(
                                            text = "BETA",
                                            color = colors.onSecondaryContainer,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "Version v${BuildConfig.VERSION_NAME}",
                                color = colors.onSurfaceVariant,
                                fontSize = 12.sp
                            )
                        }
                        FilledTonalButton(
                            onClick = { showWhatsNewSheet = true },
                            shape = RoundedCornerShape(99.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Text("Changelog", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    HorizontalDivider(color = colors.outlineVariant)

                    SettingActionRow(
                        icon = Icons.Filled.SystemUpdate,
                        iconTint = colors.primary,
                        title = if (isCheckingUpdate) "Checking for Updates..." else "Check for App Updates",
                        subtitle = "Official GitHub Releases (${BuildConfig.GITHUB_RELEASE_REPO.substringAfter('/')})",
                        onClick = {
                            if (!isCheckingUpdate) {
                                isCheckingUpdate = true
                                coroutineScope.launch {
                                    val res = com.example.novastreammobile.data.sync.AppUpdateManager.checkForUpdate(
                                        context = context,
                                        ignoreSkipped = true
                                    )
                                    isCheckingUpdate = false
                                    res.onSuccess { info ->
                                        if (info != null) {
                                            settingsUpdateInfo = info
                                        } else {
                                            Toast.makeText(
                                                context,
                                                "You're on the latest version (v${BuildConfig.VERSION_NAME})",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }.onFailure { err ->
                                        Toast.makeText(context, "Update check failed: ${err.message}", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        }
                    )

                    HorizontalDivider(color = colors.outlineVariant)

                    // #456: Report Bug to Discord
                    SettingActionRow(
                        icon = Icons.Filled.BugReport,
                        iconTint = Color(0xFF5865F2),
                        title = "Report Bug to Discord",
                        subtitle = "Pre-fills version, Android OS, device model & error log",
                        onClick = { showBugReportSheet = true }
                    )

                    HorizontalDivider(color = colors.outlineVariant)

                    // #482: Direct Discord Support Launcher
                    SettingActionRow(
                        icon = Icons.Filled.Forum,
                        iconTint = Color(0xFF5865F2),
                        title = "Discord Community & #support-help",
                        subtitle = "Open Discord for quick troubleshooting and feature ideas",
                        onClick = {
                            if (!AppDiagnosticsLog.launchDiscord(context)) {
                                Toast.makeText(context, "Could not open Discord on this device", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                }
            }
        }

        // 6. Quiet, unobtrusive Creator Dedication Footer Card at very bottom of Settings
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.Transparent,
                border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.28f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { showCreatorNoteDialog = true }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    colors.primaryContainer.copy(alpha = 0.35f),
                                    colors.surfaceContainerLow,
                                    colors.tertiaryContainer.copy(alpha = 0.25f)
                                )
                            )
                        )
                        .padding(horizontal = 18.dp, vertical = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(colors.primary.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Favorite,
                                contentDescription = "Built with care",
                                tint = colors.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "Built by Me, For You",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp,
                                color = colors.onSurface
                            )
                            Text(
                                text = "Crafted without ads, paywalls, or noise — made by an anime fan so every episode feels yours. Tap to read a note.",
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreatorNoteDialog) {
        AlertDialog(
            onDismissRequest = { showCreatorNoteDialog = false },
            containerColor = colors.surfaceContainerLow,
            titleContentColor = colors.onSurface,
            textContentColor = colors.onSurfaceVariant,
            icon = {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(colors.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Favorite,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            },
            title = {
                Text(
                    text = "Built by Me, For You",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp
                )
            },
            text = {
                Text(
                    text = "Hey there!\n\nNovaStream was built by me for you — because watching anime should feel calm, fast, ad-free, and genuinely joyful.\n\nNo popups getting in your way, no paywalls, just clean design, smooth playback, offline downloads, and thoughtful shortcuts whenever you need them.\n\nEnjoy every episode!\n— Zaid (Whitedevil964)",
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = { showCreatorNoteDialog = false },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary
                    ),
                    shape = RoundedCornerShape(99.dp)
                ) {
                    Text("Keep Watching", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showCreatorNoteDialog = false
                        AppDiagnosticsLog.launchDiscord(context)
                    }
                ) {
                    Text("Say Hi on Discord", color = colors.primary, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }

    // #456: Report Bug to Discord Bottom Sheet
    if (showBugReportSheet) {
        val prefilledReport = remember(bugReportNotes, showBugReportSheet) {
            AppDiagnosticsLog.buildCurrentDeviceBugReport(bugReportNotes)
        }
        ModalBottomSheet(
            onDismissRequest = { showBugReportSheet = false },
            containerColor = colors.surfaceContainerLow,
            dragHandle = { BottomSheetDefaults.DragHandle(color = colors.onSurfaceVariant.copy(alpha = 0.4f)) }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.BugReport,
                        contentDescription = null,
                        tint = Color(0xFF5865F2),
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "Report Bug to Discord",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.onSurface
                    )
                }
                Text(
                    text = "Includes app version, Android OS, device model, active theme, and recent session logs.",
                    fontSize = 12.sp,
                    color = colors.onSurfaceVariant
                )
                OutlinedTextField(
                    value = bugReportNotes,
                    onValueChange = { bugReportNotes = it },
                    label = { Text("What went wrong? (optional)") },
                    placeholder = { Text("e.g., Subtitles missing on Ep 5...") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.surfaceContainer,
                    border = BorderStroke(1.dp, colors.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = prefilledReport,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = colors.onSurfaceVariant,
                        lineHeight = 16.sp,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                Button(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("NovaStream Bug Report", prefilledReport))
                        Toast.makeText(context, "Bug report copied! Paste in Discord #support-help", Toast.LENGTH_LONG).show()
                        AppDiagnosticsLog.launchDiscord(context)
                        showBugReportSheet = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF5865F2))
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Copy Report & Open Discord", fontWeight = FontWeight.Bold, color = Color.White)
                }
                OutlinedButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("NovaStream Bug Report", prefilledReport))
                        Toast.makeText(context, "Bug report copied to clipboard", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Copy Report Only", color = colors.onSurface, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
fun SettingChevronRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badgeText: String,
    onClick: () -> Unit
) {
    val colors = NovaTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = colors.onPrimaryContainer, modifier = Modifier.size(19.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold, color = colors.onSurface, fontSize = 14.sp)
            Text(subtitle, color = colors.onSurfaceVariant, fontSize = 11.5.sp)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Surface(
            shape = RoundedCornerShape(99.dp),
            color = colors.surfaceContainerHigh
        ) {
            Text(
                text = badgeText,
                color = colors.primary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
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
    val colors = NovaTheme.colors
    Surface(
        modifier = modifier.bounceClick(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) colors.primaryContainer else colors.surfaceContainer,
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) colors.primary else colors.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = emoji, fontSize = 20.sp)
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = if (isSelected) colors.primary else colors.surfaceContainerHigh
                ) {
                    Text(
                        text = if (isSelected) "ACTIVE" else badge,
                        color = if (isSelected) colors.onPrimary else colors.onSurfaceVariant,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = title,
                fontWeight = FontWeight.Bold,
                color = if (isSelected) colors.onPrimaryContainer else colors.onSurface,
                fontSize = 13.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                color = if (isSelected) colors.onPrimaryContainer.copy(alpha = 0.85f) else colors.onSurfaceVariant,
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
    val colors = NovaTheme.colors
    Surface(
        modifier = modifier.bounceClick(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) colors.primaryContainer else colors.surfaceContainer,
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) colors.primary else colors.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    fontWeight = FontWeight.Bold,
                    color = if (isSelected) colors.onPrimaryContainer else colors.onSurface,
                    fontSize = 12.5.sp,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isSelected) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = colors.onPrimaryContainer, modifier = Modifier.size(16.dp))
                }
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = desc,
                color = if (isSelected) colors.onPrimaryContainer.copy(alpha = 0.85f) else colors.onSurfaceVariant,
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
    val colors = NovaTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold, color = colors.onSurface, fontSize = 14.sp)
            Text(subtitle, color = colors.onSurfaceVariant, fontSize = 12.sp)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
fun SettingActionRow(
    icon: ImageVector,
    iconTint: Color? = null,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val colors = NovaTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = iconTint ?: colors.primary)
        Spacer(modifier = Modifier.width(14.dp))
        Column {
            Text(title, fontWeight = FontWeight.Bold, color = colors.onSurface, fontSize = 14.sp)
            Text(subtitle, color = colors.onSurfaceVariant, fontSize = 12.sp)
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
    val colors = NovaTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) colors.primaryContainer else colors.surfaceContainer,
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) colors.primary else colors.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isSelected) colors.primary else colors.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isSelected) colors.onPrimary else colors.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontWeight = FontWeight.Bold,
                    color = if (isSelected) colors.onPrimaryContainer else colors.onSurface,
                    fontSize = 13.5.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = if (isSelected) colors.onPrimaryContainer.copy(alpha = 0.85f) else colors.onSurfaceVariant,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = path,
                    color = if (isSelected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1
                )
            }
        }
    }
}
