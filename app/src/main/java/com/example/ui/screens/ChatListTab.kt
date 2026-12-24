package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ChatThread
import com.example.data.UiState
import com.example.ui.components.EmptyStateView
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatChatTime

@Composable
fun ChatListTab(
    currentUserId: String,
    chatsState: UiState<List<ChatThread>>,
    searchQuery: String,
    showMessagePreviews: Boolean,
    onOpenChat: (ChatThread) -> Unit,
    onPinToggle: (ChatThread) -> Unit,
    onArchiveToggle: (ChatThread) -> Unit,
    onMuteToggle: (ChatThread) -> Unit,
    onClearChat: (ChatThread) -> Unit,
    onStartNewChat: () -> Unit,
) {
    var showArchived by remember { mutableStateOf(false) }

    when (chatsState) {
        is UiState.Loading -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        }
        is UiState.Error -> {
            EmptyStateView(
                title = "Unable to load chats",
                subtitle = chatsState.message,
                showIllustration = false,
            )
        }
        is UiState.Success -> {
            val allChats = chatsState.data
            val filtered = remember(allChats, searchQuery, showArchived) {
                allChats.filter { chat ->
                    val archMatch = if (showArchived) chat.archivedFor(currentUserId) else !chat.archivedFor(currentUserId)
                    val q = searchQuery.trim().lowercase()
                    val queryMatch = q.isEmpty() ||
                        chat.peerName(currentUserId).lowercase().contains(q) ||
                        chat.peerUsername(currentUserId).lowercase().contains(q) ||
                        chat.lastMessageText.lowercase().contains(q)
                    archMatch && queryMatch
                }
            }
            val archivedCount = remember(allChats) { allChats.count { it.archivedFor(currentUserId) } }

            if (allChats.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyStateView(
                        title = "Start your first conversation",
                        subtitle = "Find friends using their unique @username for instant messaging and HD WebRTC calls.",
                        action = {
                            Button(
                                onClick = onStartNewChat,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.testTag("empty_start_chat_button"),
                            ) {
                                Text("Find People")
                            }
                        },
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 96.dp),
                ) {
                    if (archivedCount > 0 || showArchived) {
                        item(key = "archived_banner") {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                onClick = { showArchived = !showArchived },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                                    .clip(RoundedCornerShape(14.dp)),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                ) {
                                    Icon(
                                        imageVector = if (showArchived) Icons.Rounded.Unarchive else Icons.Rounded.Archive,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        text = if (showArchived) "Back to Active Chats" else "Archived Chats",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (!showArchived) {
                                        Text(
                                            text = archivedCount.toString(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (filtered.isEmpty()) {
                        item(key = "no_matches") {
                            EmptyStateView(
                                title = if (showArchived) "No archived chats" else "No matching chats",
                                subtitle = "Try a different search term or tap the new chat button.",
                                showIllustration = false,
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { chat ->
                            ChatRow(
                                chat = chat,
                                currentUserId = currentUserId,
                                showMessagePreviews = showMessagePreviews,
                                onClick = { onOpenChat(chat) },
                                onPin = { onPinToggle(chat) },
                                onArchive = { onArchiveToggle(chat) },
                                onMute = { onMuteToggle(chat) },
                                onClear = { onClearChat(chat) },
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 82.dp, end = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatRow(
    chat: ChatThread,
    currentUserId: String,
    showMessagePreviews: Boolean,
    onClick: () -> Unit,
    onPin: () -> Unit,
    onArchive: () -> Unit,
    onMute: () -> Unit,
    onClear: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val name = chat.peerName(currentUserId)
    val unread = chat.unreadCount(currentUserId)
    val pinned = chat.pinnedFor(currentUserId)
    val muted = chat.mutedFor(currentUserId)
    val typing = chat.peerTyping(currentUserId)

    val previewText = when {
        typing -> "typing…"
        !showMessagePreviews && chat.lastMessageText.isNotBlank() -> "Message preview hidden"
        chat.lastMessageText.isBlank() -> "Say hello to $name"
        else -> chat.lastMessageText
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = { menuExpanded = true },
            )
            .padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp)
            .testTag("chat_row_${chat.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        UserAvatar(
            name = name,
            photoUrl = chat.peerPhoto(currentUserId),
            size = 54.dp,
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = formatChatTime(chat.lastMessageAt ?: chat.updatedAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (unread > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!typing && chat.lastMessageType == "image") {
                    Icon(
                        imageVector = Icons.Rounded.Image,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(16.dp)
                            .padding(end = 2.dp),
                    )
                } else if (!typing && chat.lastMessageType == "document") {
                    Icon(
                        imageVector = Icons.Rounded.Description,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(16.dp)
                            .padding(end = 2.dp),
                    )
                }
                Text(
                    text = previewText,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = if (unread > 0 || typing) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                    color = when {
                        typing -> MaterialTheme.colorScheme.secondary
                        unread > 0 -> MaterialTheme.colorScheme.onSurface
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (pinned) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = "Pinned",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }
                if (muted) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeOff,
                        contentDescription = "Muted",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
                if (unread > 0) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .height(22.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .padding(horizontal = 7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (unread > 99) "99+" else unread.toString(),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }
            }
        }
        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Conversation actions",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                DropdownMenuItem(
                    text = { Text(if (pinned) "Unpin chat" else "Pin chat") },
                    leadingIcon = { Icon(Icons.Rounded.PushPin, contentDescription = null) },
                    onClick = { menuExpanded = false; onPin() },
                )
                DropdownMenuItem(
                    text = { Text(if (muted) "Unmute notifications" else "Mute notifications") },
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.VolumeOff, contentDescription = null) },
                    onClick = { menuExpanded = false; onMute() },
                )
                DropdownMenuItem(
                    text = { Text(if (chat.archivedFor(currentUserId)) "Unarchive chat" else "Archive chat") },
                    leadingIcon = { Icon(Icons.Rounded.Archive, contentDescription = null) },
                    onClick = { menuExpanded = false; onArchive() },
                )
                DropdownMenuItem(
                    text = { Text("Clear history") },
                    leadingIcon = { Icon(Icons.Rounded.DeleteSweep, contentDescription = null) },
                    onClick = { menuExpanded = false; onClear() },
                )
            }
        }
    }
}
