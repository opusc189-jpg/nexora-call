package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Forward
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AppSettings
import com.example.data.ChatMessage
import com.example.data.ChatThread
import com.example.data.ChatWallpaper
import com.example.data.UiState
import com.example.ui.NexoraViewModel
import com.example.ui.components.Base64ImageBubble
import com.example.ui.components.MessageStatusTicks
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatChatTime
import com.example.ui.components.formatFileSize
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChatDetailScreen(
    chatId: String,
    peerUid: String,
    peerFallbackName: String,
    viewModel: NexoraViewModel,
    settings: AppSettings,
    allChats: List<ChatThread>,
    onBack: () -> Unit,
    onStartVoiceCall: (String, String, String, String) -> Unit,
    onStartVideoCall: (String, String, String, String) -> Unit,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val myUid = viewModel.currentUserId

    var messageLimit by remember { mutableLongStateOf(50L) }
    val chat by remember(chatId) { viewModel.observeChat(chatId) }.collectAsStateWithLifecycle(initialValue = null)
    val messagesState by remember(chatId, messageLimit) { viewModel.observeMessages(chatId, messageLimit) }
        .collectAsStateWithLifecycle(initialValue = UiState.Loading)
    val peerProfile by remember(peerUid) { viewModel.observePeerProfile(peerUid) }
        .collectAsStateWithLifecycle(initialValue = null)

    var draft by remember { mutableStateOf("") }
    var replyTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var selectedMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var forwardMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var menuOpen by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showAttachSheet by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()

    val peerName = peerProfile?.displayName ?: chat?.peerName(myUid) ?: peerFallbackName
    val peerUsername = peerProfile?.username ?: chat?.peerUsername(myUid).orEmpty()
    val peerPhoto = peerProfile?.photoUrl ?: chat?.peerPhoto(myUid).orEmpty()
    val peerOnline = peerProfile?.let { it.online && it.onlineVisibility } ?: false
    val peerTyping = chat?.peerTyping(myUid) == true

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            viewModel.sendImageMessage(context, chatId, peerUid, uri)
        }
    }

    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.sendDocumentMessage(context, chatId, peerUid, uri)
        }
    }

    // Typing debounce broadcast
    LaunchedEffect(draft) {
        if (draft.isNotEmpty()) {
            viewModel.setTyping(chatId, true)
            delay(2500L)
            viewModel.setTyping(chatId, false)
        } else {
            viewModel.setTyping(chatId, false)
        }
    }

    // Auto mark read & scroll to bottom on new messages
    val rawMessages = (messagesState as? UiState.Success)?.data.orEmpty()
    LaunchedEffect(rawMessages.size) {
        if (rawMessages.isNotEmpty()) {
            viewModel.markChatRead(chatId, rawMessages)
            listState.animateScrollToItem((rawMessages.size - 1).coerceAtLeast(0))
        }
    }

    val displayMessages = remember(rawMessages, searchQuery) {
        if (searchQuery.isBlank()) rawMessages
        else rawMessages.filter {
            it.text.lowercase().contains(searchQuery.lowercase()) ||
                it.fileName.lowercase().contains(searchQuery.lowercase())
        }
    }

    fun sendCurrentDraft() {
        val text = draft.trim()
        if (text.isEmpty()) return
        val replySender = replyTarget?.let { if (it.senderId == myUid) "You" else peerName }
        viewModel.sendTextMessage(
            chatId = chatId,
            recipientId = peerUid,
            text = text,
            replyTo = replyTarget,
            replySenderName = replySender,
        )
        draft = ""
        replyTarget = null
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("chat_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        UserAvatar(
                            name = peerName,
                            photoUrl = peerPhoto,
                            size = 40.dp,
                            online = peerOnline,
                            showOnlineBadge = true,
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = peerName,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = when {
                                    peerTyping -> "typing…"
                                    peerOnline -> "Online"
                                    peerProfile?.lastSeenVisibility == "everyone" && peerProfile?.lastSeenAt != null ->
                                        "Last seen ${formatChatTime(peerProfile?.lastSeenAt)}"
                                    peerUsername.isNotBlank() -> "@$peerUsername"
                                    else -> "Nexora Call"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (peerTyping || peerOnline) MaterialTheme.colorScheme.secondary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = { onStartVoiceCall(peerUid, peerName, peerUsername, peerPhoto) },
                        modifier = Modifier.testTag("chat_voice_call_button"),
                    ) {
                        Icon(Icons.Rounded.Call, contentDescription = "Start voice call", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(
                        onClick = { onStartVideoCall(peerUid, peerName, peerUsername, peerPhoto) },
                        modifier = Modifier.testTag("chat_video_call_button"),
                    ) {
                        Icon(Icons.Rounded.Videocam, contentDescription = "Start video call", tint = MaterialTheme.colorScheme.primary)
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "Chat options")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("Search messages") },
                                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                                onClick = { menuOpen = false; showSearch = !showSearch },
                            )
                            DropdownMenuItem(
                                text = { Text("Clear history") },
                                leadingIcon = { Icon(Icons.Rounded.DeleteSweep, null) },
                                onClick = { menuOpen = false; showClearConfirm = true },
                            )
                            DropdownMenuItem(
                                text = { Text("Block user") },
                                leadingIcon = { Icon(Icons.Rounded.Block, null) },
                                onClick = {
                                    menuOpen = false
                                    viewModel.blockUser(peerUid, peerName, peerUsername)
                                },
                            )
                        }
                    }
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
        ) {
            // Wallpaper Layer
            ChatWallpaperBackground(wallpaper = settings.chatWallpaper)

            Column(modifier = Modifier.fillMaxSize()) {
                // In-chat Search Bar
                AnimatedVisibility(visible = showSearch) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("Search in conversation…") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                            )
                            IconButton(onClick = { showSearch = false; searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Close search")
                            }
                        }
                    }
                }

                // Messages List
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (messagesState) {
                        is UiState.Loading -> {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.align(Alignment.Center),
                            )
                        }
                        is UiState.Error -> {
                            Text(
                                text = (messagesState as UiState.Error).message,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(24.dp),
                            )
                        }
                        is UiState.Success -> {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (rawMessages.size >= messageLimit) {
                                    item(key = "load_more") {
                                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                            TextButton(onClick = { messageLimit += 50L }) {
                                                Text("Load older messages")
                                            }
                                        }
                                    }
                                }
                                items(displayMessages, key = { it.id }) { msg ->
                                    MessageBubble(
                                        message = msg,
                                        isMine = msg.senderId == myUid,
                                        onLongPress = { selectedMessage = msg },
                                    )
                                }
                            }
                        }
                    }
                }

                // Reply Preview Bar
                AnimatedVisibility(visible = replyTarget != null) {
                    replyTarget?.let { target ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(34.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(MaterialTheme.colorScheme.primary),
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (target.senderId == myUid) "Replying to yourself" else "Replying to $peerName",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = target.text,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(onClick = { replyTarget = null }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Cancel reply")
                                }
                            }
                        }
                    }
                }

                // Composer Bar
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    tonalElevation = 3.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding(),
                ) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                    ) {
                        IconButton(
                            onClick = { showAttachSheet = true },
                            modifier = Modifier.testTag("chat_attach_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AttachFile,
                                contentDescription = "Attach image or document",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it },
                            placeholder = { Text("Message…") },
                            maxLines = 4,
                            shape = RoundedCornerShape(24.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                                focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                unfocusedBorderColor = Color.Transparent,
                            ),
                            keyboardOptions = KeyboardOptions(
                                imeAction = if (settings.enterToSend) ImeAction.Send else ImeAction.Default,
                            ),
                            keyboardActions = KeyboardActions(
                                onSend = { if (settings.enterToSend) sendCurrentDraft() },
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("chat_message_input"),
                        )
                        Spacer(Modifier.width(6.dp))
                        Surface(
                            color = if (draft.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = CircleShape,
                            onClick = { sendCurrentDraft() },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("chat_send_button"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "Send message",
                                    tint = if (draft.isNotBlank()) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Message Actions Sheet
    selectedMessage?.let { msg ->
        ModalBottomSheet(onDismissRequest = { selectedMessage = null }) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                ListActionRow(Icons.AutoMirrored.Rounded.Reply, "Reply") {
                    replyTarget = msg
                    selectedMessage = null
                }
                ListActionRow(Icons.Rounded.ContentCopy, "Copy text") {
                    clipboard.setText(AnnotatedString(msg.text))
                    selectedMessage = null
                }
                ListActionRow(Icons.AutoMirrored.Rounded.Forward, "Forward") {
                    forwardMessage = msg
                    selectedMessage = null
                }
                if (msg.senderId == myUid && !msg.deletedForAll) {
                    ListActionRow(Icons.Rounded.DeleteOutline, "Delete for everyone", isDestructive = true) {
                        viewModel.deleteMessage(chatId, msg.id)
                        selectedMessage = null
                    }
                }
            }
        }
    }

    // Attachment Picker Sheet (Zero-Permission Photo Picker + SAF Document Picker)
    if (showAttachSheet) {
        ModalBottomSheet(onDismissRequest = { showAttachSheet = false }) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                ListActionRow(Icons.Rounded.Image, "Send Photo (Photo Picker)") {
                    showAttachSheet = false
                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                ListActionRow(Icons.Rounded.Description, "Share Document") {
                    showAttachSheet = false
                    documentPicker.launch(arrayOf("*/*"))
                }
            }
        }
    }

    // Forward Destination Picker
    forwardMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { forwardMessage = null },
            title = { Text("Forward message to") },
            text = {
                Column {
                    val targets = allChats.filter { it.id != chatId }
                    if (targets.isEmpty()) {
                        Text("No other conversations available yet.")
                    } else {
                        targets.take(6).forEach { target ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.sendTextMessage(
                                            chatId = target.id,
                                            recipientId = target.peerUid(myUid),
                                            text = msg.text,
                                            forwarded = true,
                                        )
                                        forwardMessage = null
                                    }
                                    .padding(vertical = 10.dp),
                            ) {
                                UserAvatar(target.peerName(myUid), target.peerPhoto(myUid), size = 38.dp)
                                Spacer(Modifier.width(12.dp))
                                Text(target.peerName(myUid), style = MaterialTheme.typography.titleSmall)
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { forwardMessage = null }) { Text("Close") }
            },
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear chat history?") },
            text = { Text("Messages in this conversation will be permanently removed for both participants.") },
            confirmButton = {
                TextButton(onClick = {
                    showClearConfirm = false
                    viewModel.clearChatHistory(chatId)
                }) {
                    Text("Clear", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun ChatWallpaperBackground(wallpaper: ChatWallpaper) {
    when (wallpaper) {
        ChatWallpaper.AURORA -> {
            val previewPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_chat_wallpaper_aurora) else null
            AsyncImage(
                model = R.drawable.img_chat_wallpaper_aurora,
                contentDescription = null,
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.65f),
            )
        }
        ChatWallpaper.OBSIDIAN -> Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
        ChatWallpaper.SLATE_GRID -> Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFF0A1D2B), Color(0xFF0D2F3B)))),
        )
        ChatWallpaper.DEEP_OCEAN -> Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFF08142C), Color(0xFF102A43)))),
        )
        ChatWallpaper.SOFT_CLOUD -> Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFFEFF5FB), Color(0xFFDFEAFA)))),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    message: ChatMessage,
    isMine: Boolean,
    onLongPress: () -> Unit,
) {
    val bubbleColor = if (isMine) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val textColor = if (isMine) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val shape = RoundedCornerShape(
        topStart = 18.dp,
        topEnd = 18.dp,
        bottomStart = if (isMine) 18.dp else 4.dp,
        bottomEnd = if (isMine) 4.dp else 18.dp,
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            color = bubbleColor,
            shape = shape,
            tonalElevation = 1.dp,
            modifier = Modifier
                .widthIn(max = 300.dp)
                .clip(shape)
                .combinedClickable(onClick = {}, onLongClick = onLongPress),
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                if (message.forwarded) {
                    Text(
                        text = "Forwarded",
                        style = MaterialTheme.typography.labelSmall.copy(fontStyle = FontStyle.Italic),
                        color = textColor.copy(alpha = 0.65f),
                    )
                    Spacer(Modifier.height(2.dp))
                }
                if (message.replyToPreview.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                            Text(
                                text = message.replyToSender.ifBlank { "Reply" },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = message.replyToPreview,
                                style = MaterialTheme.typography.bodySmall,
                                color = textColor.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                when {
                    message.deletedForAll -> {
                        Text(
                            text = "This message was deleted",
                            style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                            color = textColor.copy(alpha = 0.6f),
                        )
                    }
                    message.type == "image" && message.mediaData.isNotBlank() -> {
                        Base64ImageBubble(
                            dataUrl = message.mediaData,
                            contentDescription = message.text.ifBlank { "Photo message" },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                                .clip(RoundedCornerShape(12.dp)),
                        )
                        if (message.text.isNotBlank() && message.text != "Photo") {
                            Spacer(Modifier.height(6.dp))
                            Text(message.text, style = MaterialTheme.typography.bodyMedium, color = textColor)
                        }
                    }
                    message.type == "document" -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 4.dp),
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.size(40.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Rounded.Description,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = message.fileName.ifBlank { message.text },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = textColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = formatFileSize(message.fileSizeBytes),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = textColor.copy(alpha = 0.7f),
                                )
                            }
                        }
                    }
                    else -> {
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyLarge,
                            color = textColor,
                        )
                    }
                }

                Spacer(Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.align(Alignment.End),
                ) {
                    Text(
                        text = formatChatTime(message.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = textColor.copy(alpha = 0.65f),
                    )
                    if (isMine && !message.deletedForAll) {
                        Spacer(Modifier.width(4.dp))
                        MessageStatusTicks(
                            status = message.status,
                            tintRead = MaterialTheme.colorScheme.primary,
                            tintNormal = textColor.copy(alpha = 0.65f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ListActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    isDestructive: Boolean = false,
    onClick: () -> Unit,
) {
    val tint = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 14.dp),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            color = tint,
        )
    }
}
