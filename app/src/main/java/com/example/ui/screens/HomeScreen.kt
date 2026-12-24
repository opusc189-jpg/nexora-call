package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ChatThread
import com.example.data.PublicProfile
import com.example.ui.NexoraViewModel
import com.example.ui.components.NexoraBrandMark
import com.example.ui.components.UserAvatar

private data class HomeNavTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String,
)

private val HomeTabs = listOf(
    HomeNavTab("Chats", Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline, "tab_chats"),
    HomeNavTab("Calls", Icons.Rounded.Call, Icons.Outlined.Call, "tab_calls"),
    HomeNavTab("Contacts", Icons.Rounded.Contacts, Icons.Outlined.Contacts, "tab_contacts"),
    HomeNavTab("Settings", Icons.Rounded.Settings, Icons.Outlined.Settings, "tab_settings"),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: NexoraViewModel,
    onOpenChat: (chatId: String, peerUid: String, peerName: String) -> Unit,
    onStartVoiceCall: (peerUid: String, name: String, username: String, photo: String) -> Unit,
    onStartVideoCall: (peerUid: String, name: String, username: String, photo: String) -> Unit,
) {
    val privateUser by viewModel.privateUser.collectAsStateWithLifecycle()
    val publicProfile by viewModel.publicProfile.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val chatsState by viewModel.chatsState.collectAsStateWithLifecycle()
    val contactsState by viewModel.contactsState.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val callLogsState by viewModel.callLogsState.collectAsStateWithLifecycle()
    val blockedUsers by viewModel.blockedUsers.collectAsStateWithLifecycle()
    val cacheStats by viewModel.cacheStats.collectAsStateWithLifecycle()
    val unreadCount by viewModel.totalUnreadCount.collectAsStateWithLifecycle()
    val statusMsg by viewModel.statusMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var selectedTab by remember { mutableIntStateOf(0) }
    var searchExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    LaunchedEffect(statusMsg) {
        statusMsg?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusMessage()
        }
    }

    val myName = publicProfile?.displayName ?: privateUser?.displayName ?: "Me"
    val myPhoto = publicProfile?.photoUrl ?: privateUser?.photoUrl ?: ""
    val blockedIds = remember(blockedUsers) { blockedUsers.map { it.blockedUid }.toSet() }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxHeight(),
                ) {
                    Spacer(Modifier.size(16.dp))
                    NexoraBrandMark(size = 36.dp)
                    Spacer(Modifier.size(20.dp))
                    HomeTabs.forEachIndexed { idx, tab ->
                        NavigationRailItem(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            icon = {
                                BadgedBox(badge = {
                                    if (idx == 0 && unreadCount > 0) {
                                        Badge { Text(if (unreadCount > 99) "99+" else unreadCount.toString()) }
                                    }
                                }) {
                                    Icon(if (selectedTab == idx) tab.selectedIcon else tab.unselectedIcon, tab.label)
                                }
                            },
                            label = { Text(tab.label) },
                            modifier = Modifier.testTag(tab.tag),
                        )
                    }
                }
            }

            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                containerColor = MaterialTheme.colorScheme.background,
                topBar = {
                    Column {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                            title = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    NexoraBrandMark(size = 32.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = when (selectedTab) {
                                            0 -> "Nexora Call"
                                            1 -> "Calls"
                                            2 -> "Contacts"
                                            else -> "Settings"
                                        },
                                        style = MaterialTheme.typography.titleLarge,
                                    )
                                }
                            },
                            actions = {
                                if (selectedTab == 0 || selectedTab == 1) {
                                    IconButton(
                                        onClick = {
                                            searchExpanded = !searchExpanded
                                            if (!searchExpanded) searchQuery = ""
                                        },
                                        modifier = Modifier.testTag("home_search_button"),
                                    ) {
                                        Icon(
                                            if (searchExpanded) Icons.Rounded.Close else Icons.Rounded.Search,
                                            contentDescription = "Search",
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { selectedTab = 3 },
                                    modifier = Modifier.testTag("home_notifications_button"),
                                ) {
                                    BadgedBox(badge = {
                                        if (settings.dndEnabled) {
                                            Box(
                                                Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.error)
                                            )
                                        }
                                    }) {
                                        Icon(Icons.Rounded.Notifications, contentDescription = "Notification settings")
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .padding(end = 10.dp)
                                        .clickable { selectedTab = 3 }
                                        .testTag("home_profile_avatar"),
                                ) {
                                    UserAvatar(myName, myPhoto, size = 34.dp, online = true, showOnlineBadge = true)
                                }
                            },
                        )

                        AnimatedVisibility(visible = searchExpanded && (selectedTab == 0 || selectedTab == 1)) {
                            Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = { Text(if (selectedTab == 0) "Search chats or messages…" else "Search call history…") },
                                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                            HomeTabs.forEachIndexed { idx, tab ->
                                NavigationBarItem(
                                    selected = selectedTab == idx,
                                    onClick = { selectedTab = idx; searchExpanded = false; searchQuery = "" },
                                    icon = {
                                        BadgedBox(badge = {
                                            if (idx == 0 && unreadCount > 0) {
                                                Badge { Text(if (unreadCount > 99) "99+" else unreadCount.toString()) }
                                            }
                                        }) {
                                            Icon(if (selectedTab == idx) tab.selectedIcon else tab.unselectedIcon, tab.label)
                                        }
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag(tab.tag),
                                )
                            }
                        }
                    }
                },
                floatingActionButton = {
                    if (selectedTab == 0 || selectedTab == 1) {
                        FloatingActionButton(
                            onClick = { selectedTab = 2 },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.testTag("home_new_chat_fab"),
                        ) {
                            Icon(
                                if (selectedTab == 0) Icons.Rounded.AddComment else Icons.Rounded.PersonAdd,
                                contentDescription = if (selectedTab == 0) "New chat" else "Find user to call",
                            )
                        }
                    }
                },
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    when (selectedTab) {
                        0 -> ChatListTab(
                            currentUserId = viewModel.currentUserId,
                            chatsState = chatsState,
                            searchQuery = searchQuery,
                            showMessagePreviews = settings.chatMessagePreview,
                            onOpenChat = { thread: ChatThread ->
                                onOpenChat(thread.id, thread.peerUid(viewModel.currentUserId), thread.peerName(viewModel.currentUserId))
                            },
                            onPinToggle = viewModel::togglePin,
                            onArchiveToggle = viewModel::toggleArchive,
                            onMuteToggle = viewModel::toggleMute,
                            onClearChat = { viewModel.clearChatHistory(it.id) },
                            onStartNewChat = { selectedTab = 2 },
                        )
                        1 -> CallsTab(
                            callLogsState = callLogsState,
                            searchQuery = searchQuery,
                            onRedialVoice = { log -> onStartVoiceCall(log.peerUid, log.peerName, log.peerUsername, log.peerPhotoUrl) },
                            onRedialVideo = { log -> onStartVideoCall(log.peerUid, log.peerName, log.peerUsername, log.peerPhotoUrl) },
                            onDeleteLog = viewModel::deleteCallLog,
                        )
                        2 -> ContactsTab(
                            contactsState = contactsState,
                            searchResultsState = searchResults,
                            blockedIds = blockedIds,
                            onSearchUsername = viewModel::searchUsers,
                            onAddContact = viewModel::addContact,
                            onRemoveContact = viewModel::removeContact,
                            onStartChat = { peer: PublicProfile ->
                                viewModel.openChatWith(peer) { chatId ->
                                    onOpenChat(chatId, peer.userId, peer.displayName)
                                }
                            },
                            onStartVoiceCall = { peer -> onStartVoiceCall(peer.userId, peer.displayName, peer.username, peer.photoUrl) },
                            onStartVideoCall = { peer -> onStartVideoCall(peer.userId, peer.displayName, peer.username, peer.photoUrl) },
                            onBlockUser = { peer -> viewModel.blockUser(peer.userId, peer.displayName, peer.username) },
                            onReportUser = viewModel::reportUser,
                        )
                        3 -> SettingsTab(
                            viewModel = viewModel,
                            privateUser = privateUser,
                            publicProfile = publicProfile,
                            settings = settings,
                            blockedUsers = blockedUsers,
                            cacheStats = cacheStats,
                        )
                    }
                }
            }
        }
    }
}
