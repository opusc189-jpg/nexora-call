package com.example.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallMissed
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CallLogEntry
import com.example.data.UiState
import com.example.ui.components.EmptyStateView
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatCallDuration
import com.example.ui.components.formatFullTimestamp
import com.example.ui.theme.CoralError
import com.example.ui.theme.SignalEmerald

@Composable
fun CallsTab(
    callLogsState: UiState<List<CallLogEntry>>,
    searchQuery: String,
    onRedialVoice: (CallLogEntry) -> Unit,
    onRedialVideo: (CallLogEntry) -> Unit,
    onDeleteLog: (String) -> Unit,
) {
    when (callLogsState) {
        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
        is UiState.Error -> EmptyStateView(
            title = "Unable to load calls",
            subtitle = callLogsState.message,
            showIllustration = false,
        )
        is UiState.Success -> {
            val filtered = callLogsState.data.filter {
                val q = searchQuery.trim().lowercase()
                q.isEmpty() || it.peerName.lowercase().contains(q) || it.peerUsername.lowercase().contains(q)
            }
            if (filtered.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyStateView(
                        title = "No call history yet",
                        subtitle = "Make HD WebRTC voice or video calls directly from any chat or contact.",
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 96.dp),
                ) {
                    items(filtered, key = { it.id }) { log ->
                        val isMissed = log.status == "missed" || log.direction == "missed"
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            UserAvatar(log.peerName, log.peerPhotoUrl, size = 50.dp)
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = log.peerName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isMissed) CoralError else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(3.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val arrow = when {
                                        isMissed -> Icons.AutoMirrored.Rounded.CallMissed
                                        log.direction == "incoming" -> Icons.AutoMirrored.Rounded.CallReceived
                                        else -> Icons.AutoMirrored.Rounded.CallMade
                                    }
                                    Icon(
                                        imageVector = arrow,
                                        contentDescription = null,
                                        tint = if (isMissed) CoralError else SignalEmerald,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    val detail = if (log.durationSec > 0L) {
                                        "${formatCallDuration(log.durationSec.toInt())} · ${formatFullTimestamp(log.createdAt)}"
                                    } else {
                                        "${log.status.replaceFirstChar { it.uppercase() }} · ${formatFullTimestamp(log.createdAt)}"
                                    }
                                    Text(
                                        text = detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            IconButton(onClick = { onRedialVoice(log) }) {
                                Icon(Icons.Rounded.Call, contentDescription = "Voice call", tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(onClick = { onRedialVideo(log) }) {
                                Icon(Icons.Rounded.Videocam, contentDescription = "Video call", tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(onClick = { onDeleteLog(log.id) }) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete call log",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 80.dp, end = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        )
                    }
                }
            }
        }
    }
}
