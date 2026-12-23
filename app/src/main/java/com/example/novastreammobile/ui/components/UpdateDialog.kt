package com.example.novastreammobile.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.novastreammobile.BuildConfig
import com.example.novastreammobile.data.local.UserPreferences
import com.example.novastreammobile.data.sync.AppUpdateInfo
import com.example.novastreammobile.data.sync.AppUpdateManager
import com.example.novastreammobile.theme.NovaTheme
import kotlinx.coroutines.launch

private sealed class ParsedReleaseLine {
    data class Heading(val text: String) : ParsedReleaseLine()
    data class Bullet(val label: String?, val body: String) : ParsedReleaseLine()
    data class Paragraph(val text: String) : ParsedReleaseLine()
}

private fun cleanMarkdownInline(raw: String): String {
    return raw
        .replace(Regex("""\[([^\]]+)\]\([^)]+\)"""), "$1")
        .replace("`", "")
        .replace("**", "")
        .trim()
}

private fun parseReleaseNotes(markdown: String): List<ParsedReleaseLine> {
    val result = mutableListOf<ParsedReleaseLine>()
    for (rawLine in markdown.lines()) {
        val line = rawLine.trim()
        if (line.isBlank() || line.matches(Regex("^[-_=]{3,}$"))) continue

        if (line.startsWith("#")) {
            val heading = cleanMarkdownInline(line.trimStart('#', ' '))
            if (heading.isNotBlank()) result.add(ParsedReleaseLine.Heading(heading))
            continue
        }

        if (line.startsWith("- ") || line.startsWith("* ") || line.startsWith("• ")) {
            val itemRaw = line.substring(2).trim()
            val boldPrefixMatch = Regex("""^\*\*(.+?)\*\*\s*(.*)$""").find(itemRaw)
            if (boldPrefixMatch != null) {
                val label = cleanMarkdownInline(boldPrefixMatch.groupValues[1])
                val rest = cleanMarkdownInline(boldPrefixMatch.groupValues[2])
                result.add(ParsedReleaseLine.Bullet(label = label, body = rest))
            } else {
                result.add(ParsedReleaseLine.Bullet(label = null, body = cleanMarkdownInline(itemRaw)))
            }
            continue
        }

        result.add(ParsedReleaseLine.Paragraph(cleanMarkdownInline(line)))
    }
    return result
}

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
    val parsedLines = remember(update.releaseNotes) {
        parseReleaseNotes(update.releaseNotes)
    }

    AlertDialog(
        onDismissRequest = { if (!isDownloading) onDismiss() },
        containerColor = colors.surfaceContainerLow,
        shape = RoundedCornerShape(24.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.primaryContainer,
                    border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.SystemUpdate,
                            contentDescription = "Update Available",
                            tint = colors.onPrimaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Update Available",
                            color = colors.onSurface,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 17.sp
                        )
                        Surface(
                            shape = CircleShape,
                            color = colors.primary.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "NEW",
                                color = colors.primary,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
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
                    fontSize = 14.sp
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 240.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.surfaceContainerHigh)
                        .padding(14.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (parsedLines.isEmpty()) {
                            Text(
                                text = "Bug fixes, UI improvements, and performance upgrades.",
                                color = colors.onSurfaceVariant,
                                fontSize = 12.5.sp,
                                lineHeight = 18.sp
                            )
                        } else {
                            parsedLines.forEach { item ->
                                when (item) {
                                    is ParsedReleaseLine.Heading -> {
                                        Text(
                                            text = item.text,
                                            color = colors.onSurface,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.5.sp,
                                            modifier = Modifier.padding(top = 2.dp)
                                        )
                                    }
                                    is ParsedReleaseLine.Bullet -> {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .padding(top = 6.dp)
                                                    .size(5.dp)
                                                    .clip(CircleShape)
                                                    .background(colors.primary)
                                            )
                                            Text(
                                                text = buildAnnotatedString {
                                                    if (!item.label.isNullOrBlank()) {
                                                        withStyle(
                                                            SpanStyle(
                                                                fontWeight = FontWeight.Bold,
                                                                color = colors.onSurface
                                                            )
                                                        ) {
                                                            append(item.label)
                                                            if (item.body.isNotBlank()) append(" ")
                                                        }
                                                    }
                                                    withStyle(SpanStyle(color = colors.onSurfaceVariant)) {
                                                        append(item.body)
                                                    }
                                                },
                                                fontSize = 12.sp,
                                                lineHeight = 17.5.sp
                                            )
                                        }
                                    }
                                    is ParsedReleaseLine.Paragraph -> {
                                        Text(
                                            text = item.text,
                                            color = colors.onSurfaceVariant,
                                            fontSize = 12.sp,
                                            lineHeight = 17.5.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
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
