package com.example.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ContactItem
import com.example.data.PublicProfile
import com.example.data.UiState
import com.example.ui.components.EmptyStateView
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatFullTimestamp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactsTab(
    contactsState: UiState<List<ContactItem>>,
    searchResultsState: UiState<List<PublicProfile>>,
    blockedIds: Set<String>,
    onSearchUsername: (String) -> Unit,
    onAddContact: (PublicProfile) -> Unit,
    onRemoveContact: (String, String) -> Unit,
    onStartChat: (PublicProfile) -> Unit,
    onStartVoiceCall: (PublicProfile) -> Unit,
    onStartVideoCall: (PublicProfile) -> Unit,
    onBlockUser: (PublicProfile) -> Unit,
    onReportUser: (String, String) -> Unit,
) {
    var usernameQuery by remember { mutableStateOf("") }
    var inspectedProfile by remember { mutableStateOf<PublicProfile?>(null) }
    var reportTarget by remember { mutableStateOf<PublicProfile?>(null) }
    var reportReason by remember { mutableStateOf("") }

    LaunchedEffect(usernameQuery) {
        onSearchUsername(usernameQuery)
    }

    val contacts = (contactsState as? UiState.Success)?.data.orEmpty()
    val contactIds = remember(contacts) { contacts.map { it.contactUid }.toSet() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 96.dp),
    ) {
        item(key = "discovery_header") {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(
                    text = "Discover by @username",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "No phone number or phonebook permission required.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = usernameQuery,
                    onValueChange = { usernameQuery = it },
                    placeholder = { Text("Search @username…") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("contacts_username_search"),
                )
            }
        }

        // Saved Contacts
        if (contacts.isNotEmpty()) {
            item(key = "saved_header") {
                Text(
                    text = "MY CONTACTS (${contacts.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            items(contacts, key = { "c_${it.contactUid}" }) { contact ->
                val asProfile = PublicProfile(
                    userId = contact.contactUid,
                    displayName = contact.displayName,
                    username = contact.username,
                    photoUrl = contact.photoUrl,
                    about = contact.about,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { inspectedProfile = asProfile }
                        .padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    UserAvatar(contact.displayName, contact.photoUrl, size = 48.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(contact.displayName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("@${contact.username}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = { onStartChat(asProfile) }) {
                        Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = "Message", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = { onStartVoiceCall(asProfile) }) {
                        Icon(Icons.Rounded.Call, contentDescription = "Voice call", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { onStartVideoCall(asProfile) }) {
                        Icon(Icons.Rounded.Videocam, contentDescription = "Video call", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                HorizontalDivider(
                    modifier = Modifier.padding(start = 76.dp, end = 16.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                )
            }
        }

        item(key = "directory_header") {
            Text(
                text = if (usernameQuery.isBlank()) "SUGGESTED USERS" else "SEARCH RESULTS",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 8.dp),
            )
        }

        when (searchResultsState) {
            is UiState.Loading -> item(key = "loading_dir") {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
            is UiState.Error -> item(key = "err_dir") {
                EmptyStateView(title = "Search unavailable", subtitle = searchResultsState.message, showIllustration = false)
            }
            is UiState.Success -> {
                val results = searchResultsState.data.filter { it.userId !in blockedIds }
                if (results.isEmpty()) {
                    item(key = "empty_dir") {
                        EmptyStateView(
                            title = "No users found",
                            subtitle = "Share your @username with friends so they can join Nexora Call and connect instantly.",
                            showIllustration = false,
                        )
                    }
                } else {
                    items(results, key = { "p_${it.userId}" }) { user ->
                        val isSaved = user.userId in contactIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { inspectedProfile = user }
                                .padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            UserAvatar(
                                name = user.displayName,
                                photoUrl = if (user.photoVisibility == "everyone") user.photoUrl else "",
                                size = 48.dp,
                                online = user.online && user.onlineVisibility,
                                showOnlineBadge = true,
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(user.displayName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = "@${user.username}" + if (user.aboutVisibility == "everyone" && user.about.isNotBlank()) " · ${user.about}" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (!isSaved) {
                                IconButton(onClick = { onAddContact(user) }) {
                                    Icon(Icons.Rounded.PersonAdd, contentDescription = "Add contact", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                            IconButton(onClick = { onStartChat(user) }) {
                                Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = "Start chat", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 76.dp, end = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                        )
                    }
                }
            }
        }
    }

    // Profile Inspector Sheet
    inspectedProfile?.let { profile ->
        val saved = profile.userId in contactIds
        ModalBottomSheet(onDismissRequest = { inspectedProfile = null }) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp)
                    .padding(bottom = 24.dp),
            ) {
                UserAvatar(
                    name = profile.displayName,
                    photoUrl = if (profile.photoVisibility == "everyone") profile.photoUrl else "",
                    size = 82.dp,
                    online = profile.online && profile.onlineVisibility,
                    showOnlineBadge = true,
                )
                Spacer(Modifier.height(12.dp))
                Text(profile.displayName, style = MaterialTheme.typography.headlineSmall)
                Text("@${profile.username}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                if (profile.aboutVisibility == "everyone" && profile.about.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(profile.about, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                profile.createdAt?.let {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Joined ${formatFullTimestamp(it)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { inspectedProfile = null; onStartChat(profile) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Chat, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Chat")
                    }
                    OutlinedButton(
                        onClick = { inspectedProfile = null; onStartVoiceCall(profile) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Call, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Voice")
                    }
                    OutlinedButton(
                        onClick = { inspectedProfile = null; onStartVideoCall(profile) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Videocam, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Video")
                    }
                }
                Spacer(Modifier.height(12.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    inspectedProfile = null
                                    if (saved) onRemoveContact(profile.userId, profile.displayName)
                                    else onAddContact(profile)
                                }
                                .padding(14.dp),
                        ) {
                            Icon(if (saved) Icons.Rounded.PersonRemove else Icons.Rounded.PersonAdd, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Text(if (saved) "Remove from Contacts" else "Add to Contacts")
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { inspectedProfile = null; onBlockUser(profile) }
                                .padding(14.dp),
                        ) {
                            Icon(Icons.Rounded.Block, null, tint = MaterialTheme.colorScheme.error)
                            Spacer(Modifier.width(12.dp))
                            Text("Block user", color = MaterialTheme.colorScheme.error)
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { reportTarget = profile; inspectedProfile = null }
                                .padding(14.dp),
                        ) {
                            Icon(Icons.Rounded.Flag, null, tint = MaterialTheme.colorScheme.error)
                            Spacer(Modifier.width(12.dp))
                            Text("Report user", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    reportTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { reportTarget = null; reportReason = "" },
            title = { Text("Report ${target.displayName}") },
            text = {
                OutlinedTextField(
                    value = reportReason,
                    onValueChange = { reportReason = it },
                    label = { Text("Describe the issue") },
                    placeholder = { Text("Spam, harassment, impersonation…") },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = reportReason.trim().length >= 3,
                    onClick = {
                        onReportUser(target.userId, reportReason)
                        reportTarget = null
                        reportReason = ""
                    },
                ) {
                    Text("Submit Report", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { reportTarget = null; reportReason = "" }) { Text("Cancel") }
            },
        )
    }
}
