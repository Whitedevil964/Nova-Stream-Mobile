package com.example.novastreammobile.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.novastreammobile.BuildConfig
import com.example.novastreammobile.data.local.UserPreferences
import com.example.novastreammobile.data.sync.AppUpdateInfo
import com.example.novastreammobile.data.sync.AppUpdateManager
import com.example.novastreammobile.theme.NovaTheme
import kotlinx.coroutines.launch

@Composable
fun AppUpdateDialog(
    update: AppUpdateInfo,
    onDismiss: () -> Unit,
    onSkipVersion: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var isDownloading by remember { mutableStateOf(false) }
    var downloadPercent by remember { mutableIntStateOf(0) }

    val colors = NovaTheme.colors
    val formattedSize = remember(update.apkSizeBytes) {
        if (update.apkSizeBytes > 0L) UserPreferences.formatStorageSize(update.apkSizeBytes) else null
    }

    AlertDialog(
        onDismissRequest = { if (!isDownloading) onDismiss() },
        containerColor = colors.surfaceContainerLow,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.primaryContainer,
                    border = BorderStroke(1.dp, colors.outlineVariant),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.SystemUpdate,
                            contentDescription = "Update Available",
                            tint = colors.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Update Available",
                        color = colors.onSurface,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 17.sp
                    )
                    Text(
                        text = "v${BuildConfig.VERSION_NAME} → ${update.tagName}" +
                            (formattedSize?.let { " • $it" } ?: ""),
                        color = colors.primary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = update.title,
                    color = colors.onSurface,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.5.sp
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 200.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surfaceContainerHigh)
                        .padding(12.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = update.releaseNotes,
                        color = colors.onSurfaceVariant,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }

                if (isDownloading) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Downloading APK...",
                                color = colors.onSurfaceVariant,
                                fontSize = 11.5.sp
                            )
                            Text(
                                text = "$downloadPercent%",
                                color = colors.primary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (downloadPercent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = colors.primary,
                            trackColor = colors.surfaceContainerHighest
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isDownloading,
                onClick = {
                    val apkUrl = update.apkDownloadUrl
                    if (apkUrl.isNullOrBlank()) {
                        try {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(update.releasePageUrl)))
                        } catch (_: Exception) {}
                        onDismiss()
                    } else {
                        isDownloading = true
                        downloadPercent = 0
                        coroutineScope.launch {
                            val res = AppUpdateManager.downloadApk(
                                context = context,
                                apkUrl = apkUrl,
                                versionName = update.versionName,
                                onProgress = { pct -> downloadPercent = pct }
                            )
                            isDownloading = false
                            res.onSuccess { file ->
                                val launched = AppUpdateManager.launchApkInstaller(context, file)
                                if (!launched) {
                                    try {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(update.releasePageUrl)))
                                    } catch (_: Exception) {}
                                }
                                onDismiss()
                            }.onFailure { err ->
                                Toast.makeText(
                                    context,
                                    "Download failed: ${err.message}. Opening release page...",
                                    Toast.LENGTH_LONG
                                ).show()
                                try {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(update.releasePageUrl)))
                                } catch (_: Exception) {}
                                onDismiss()
                            }
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary
                ),
                shape = RoundedCornerShape(99.dp)
            ) {
                Text(
                    text = if (isDownloading) "Downloading..." else "Update Now",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    enabled = !isDownloading,
                    onClick = onSkipVersion
                ) {
                    Text("Skip", color = colors.onSurfaceVariant, fontSize = 12.sp)
                }
                TextButton(
                    enabled = !isDownloading,
                    onClick = onDismiss
                ) {
                    Text("Later", color = colors.onSurface, fontSize = 12.sp)
                }
            }
        }
    )
}
