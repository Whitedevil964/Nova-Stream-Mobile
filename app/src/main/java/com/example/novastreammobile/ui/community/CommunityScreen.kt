package com.example.novastreammobile.ui.community

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.novastreammobile.data.sync.CommunityManager
import com.example.novastreammobile.data.sync.CommunityMessage
import com.example.novastreammobile.theme.NovaTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val CHANNELS = listOf(
    "general" to "general",
    "anime-talk" to "anime-talk",
    "recommendations" to "recommendations",
    "manga-spoilers" to "manga-spoilers",
    "fan-art" to "fan-art"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunityScreen() {
    val context = LocalContext.current
    val colors = NovaTheme.colors
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var channel by remember { mutableStateOf("general") }
    var alias by remember { mutableStateOf(CommunityManager.getOrCreateAlias(context)) }
    val mySenderId = remember { CommunityManager.getSenderId(context) }
    var messages by remember { mutableStateOf<List<CommunityMessage>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var sending by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var draft by remember { mutableStateOf("") }

    var showChannelSheet by remember { mutableStateOf(false) }
    var showMembersSheet by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val timeFmt = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()) }

    LaunchedEffect(channel) {
        loading = true
        errorMsg = null
        CommunityManager.fetchMessages(channel)
            .onSuccess {
                messages = it
                errorMsg = null
            }
            .onFailure { err ->
                errorMsg = err.message ?: "Failed to connect"
            }
        loading = false
        while (true) {
            delay(3000L)
            CommunityManager.fetchMessages(channel)
                .onSuccess {
                    messages = it
                    errorMsg = null
                }
                .onFailure { err ->
                    if (messages.isEmpty()) errorMsg = err.message ?: "Connection error"
                }
        }
    }

    val filteredMessages = remember(messages, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) messages
        else messages.filter { it.text.lowercase().contains(q) || it.alias.lowercase().contains(q) }
    }

    val activeMembers = remember(messages) {
        val seen = LinkedHashMap<String, CommunityMessage>()
        for (i in messages.indices.reversed()) {
            val m = messages[i]
            if (!seen.containsKey(m.senderId)) {
                seen[m.senderId] = m
            }
        }
        seen.values.toList()
    }

    LaunchedEffect(filteredMessages.size, channel) {
        if (filteredMessages.isNotEmpty() && searchQuery.isBlank()) {
            listState.animateScrollToItem(filteredMessages.size - 1)
        }
    }

    fun sendNow() {
        val text = draft.trim()
        if (text.isEmpty() || sending) return
        sending = true
        scope.launch {
            val res = CommunityManager.sendMessage(context, channel, text)
            res.onSuccess { updated ->
                draft = ""
                if (updated.isNotEmpty()) messages = updated
            }.onFailure { err ->
                Toast.makeText(context, err.message ?: "Failed to send", Toast.LENGTH_SHORT).show()
            }
            sending = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
    ) {
    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        // Top Channel App Bar
        Surface(
            color = colors.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = { showChannelSheet = true },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Menu,
                            contentDescription = "Channels",
                            tint = colors.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "#",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.primary
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = channel,
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            showSearchBar = !showSearchBar
                            if (!showSearchBar) searchQuery = ""
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = if (showSearchBar) Icons.Filled.Close else Icons.Filled.Search,
                            contentDescription = "Search messages",
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = { showMembersSheet = true },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Group,
                            contentDescription = "Active members",
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // Optional Search Bar
        if (showSearchBar) {
            Surface(
                color = colors.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text("Search #$channel...", fontSize = 12.5.sp, color = colors.onSurfaceVariant)
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(12.dp)
                )
            }
        }

        // Compact Live Status & Anonymous Alias Banner
        Surface(
            color = colors.surfaceContainer.copy(alpha = 0.92f),
            border = BorderStroke(0.5.dp, colors.outlineVariant.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF10B981))
                    )
                    Text(
                        text = "$alias · PC + Android Live",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = colors.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .clickable {
                            alias = CommunityManager.rerollAlias(context)
                            Toast.makeText(context, "New alias: $alias", Toast.LENGTH_SHORT).show()
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Shuffle alias",
                            tint = colors.onPrimary,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "Shuffle",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onPrimary
                        )
                    }
                }
            }
        }

        // Scrollable Chat Feed
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (loading && messages.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = colors.primary, modifier = Modifier.size(28.dp))
                }
            } else if (errorMsg != null && messages.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Could not load #$channel",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface
                        )
                        Text(
                            text = errorMsg ?: "Network error",
                            fontSize = 12.sp,
                            color = Color(0xFFF87171)
                        )
                    }
                }
            } else if (filteredMessages.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (searchQuery.isNotBlank()) "No matching messages" else "Welcome to #$channel",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface
                        )
                        Text(
                            text = "Chat anonymously with PC & Android users in real time.",
                            fontSize = 12.sp,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HorizontalDivider(
                                modifier = Modifier.weight(1f),
                                color = colors.outlineVariant.copy(alpha = 0.4f)
                            )
                            Text(
                                text = "Today",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onSurfaceVariant
                            )
                            HorizontalDivider(
                                modifier = Modifier.weight(1f),
                                color = colors.outlineVariant.copy(alpha = 0.4f)
                            )
                        }
                    }

                    items(filteredMessages, key = { it.id }) { msg ->
                        val isMine = msg.senderId == mySenderId
                        val isAndroid = msg.platform.equals("android", ignoreCase = true)
                        val platformColor = if (isAndroid) Color(0xFF10B981) else Color(0xFF06B6D4)
                        val timeText = if (msg.createdAt > 0L) timeFmt.format(Date(msg.createdAt)) else ""

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(11.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            // Avatar Circle
                            Surface(
                                shape = CircleShape,
                                color = if (isMine) colors.primary.copy(alpha = 0.22f) else colors.surfaceContainerHigh,
                                border = BorderStroke(
                                    1.dp,
                                    if (isMine) colors.primary.copy(alpha = 0.5f) else colors.outlineVariant
                                ),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = msg.alias.take(1).uppercase(),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isMine) colors.primary else colors.onSurface
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = msg.alias,
                                        fontSize = 13.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isMine) colors.primary else colors.onSurface
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(99.dp),
                                        color = platformColor.copy(alpha = 0.16f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (isAndroid) Icons.Filled.Smartphone else Icons.Filled.Computer,
                                                contentDescription = null,
                                                tint = platformColor,
                                                modifier = Modifier.size(10.dp)
                                            )
                                            Text(
                                                text = if (isAndroid) "Android" else "PC",
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = platformColor
                                            )
                                        }
                                    }
                                    if (timeText.isNotEmpty()) {
                                        Text(
                                            text = timeText,
                                            fontSize = 10.5.sp,
                                            color = colors.onSurfaceVariant
                                        )
                                    }
                                }

                                Text(
                                    text = msg.text,
                                    fontSize = 13.5.sp,
                                    color = colors.onSurface.copy(alpha = 0.94f),
                                    lineHeight = 19.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // Sticky Rounded Pill Composer Bar
        Surface(
            color = colors.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Surface(
                shape = RoundedCornerShape(99.dp),
                color = colors.surfaceContainerHigh,
                border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { if (it.length <= 400) draft = it },
                        placeholder = {
                            Text(
                                text = "Message #$channel",
                                fontSize = 13.sp,
                                color = colors.onSurfaceVariant
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { sendNow() }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedTextColor = colors.onSurface,
                            unfocusedTextColor = colors.onSurface
                        ),
                        modifier = Modifier.weight(1f)
                    )

                    IconButton(
                        onClick = { sendNow() },
                        enabled = draft.isNotBlank() && !sending,
                        modifier = Modifier
                            .size(36.dp)
                            .background(
                                color = if (draft.isNotBlank() && !sending) colors.primary else colors.surfaceContainer,
                                shape = CircleShape
                            )
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send",
                            tint = if (draft.isNotBlank() && !sending) colors.onPrimary else colors.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }

        // Slide-over Left Channel Drawer (matching screenshot)
        AnimatedVisibility(
            visible = showChannelSheet,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.62f))
                    .clickable { showChannelSheet = false }
            )
        }

        AnimatedVisibility(
            visible = showChannelSheet,
            enter = slideInHorizontally(initialOffsetX = { -it }),
            exit = slideOutHorizontally(targetOffsetX = { -it })
        ) {
            Surface(
                color = colors.surfaceContainerLow,
                border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.35f)),
                shadowElevation = 18.dp,
                modifier = Modifier
                    .fillMaxHeight()
                    .width(260.dp)
                    .clickable(enabled = false) {}
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "NovaStream",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface
                        )
                        IconButton(
                            onClick = { showChannelSheet = false },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close drawer",
                                tint = colors.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Text(
                        text = "TEXT CHANNELS",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurfaceVariant.copy(alpha = 0.75f),
                        letterSpacing = 0.7.sp,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        CHANNELS.forEach { (id, label) ->
                            val active = channel == id
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (active) colors.surfaceContainerHigh else Color.Transparent,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        channel = id
                                        showChannelSheet = false
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "#",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (active) colors.primary else colors.onSurfaceVariant
                                    )
                                    Text(
                                        text = label,
                                        fontSize = 13.5.sp,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        color = if (active) colors.onSurface else colors.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Active Members Bottom Sheet
    if (showMembersSheet) {
        ModalBottomSheet(
            onDismissRequest = { showMembersSheet = false },
            containerColor = colors.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "ACTIVE IN #$channel (${activeMembers.size})",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurfaceVariant,
                    letterSpacing = 0.6.sp
                )
                if (activeMembers.isEmpty()) {
                    Text(
                        text = "No recent messages in this channel yet.",
                        fontSize = 13.sp,
                        color = colors.onSurfaceVariant
                    )
                } else {
                    activeMembers.forEach { mem ->
                        val isAndroid = mem.platform.equals("android", ignoreCase = true)
                        val platformColor = if (isAndroid) Color(0xFF10B981) else Color(0xFF06B6D4)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = platformColor.copy(alpha = 0.18f),
                                modifier = Modifier.size(32.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = mem.alias.take(1).uppercase(),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = platformColor
                                    )
                                }
                            }
                            Text(
                                text = mem.alias,
                                fontSize = 13.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = if (isAndroid) "ANDROID" else "PC",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = platformColor
                            )
                        }
                    }
                }
            }
        }
    }
}
