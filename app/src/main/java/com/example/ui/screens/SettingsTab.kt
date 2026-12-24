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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.AppSettingsAlt
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DataSaverOn
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Feedback
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardReturn
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MarkChatUnread
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.Preview
import androidx.compose.material.icons.rounded.ScreenLockPortrait
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppSettings
import com.example.data.BlockedUser
import com.example.data.ChatWallpaper
import com.example.data.PrivateUser
import com.example.data.PublicProfile
import com.example.ui.NexoraViewModel
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatFullTimestamp
import com.example.ui.theme.ThemeMode

private sealed interface SettingsModal {
    data object EditProfile : SettingsModal
    data object ChangeUsername : SettingsModal
    data object AccountInfo : SettingsModal
    data object ConfirmLogout : SettingsModal
    data object ConfirmDeleteAccount : SettingsModal
    data object BlockedUsers : SettingsModal
    data object LastSeenPicker : SettingsModal
    data object PhotoVisPicker : SettingsModal
    data object AboutVisPicker : SettingsModal
    data object MsgPrivacyPicker : SettingsModal
    data object WallpaperPicker : SettingsModal
    data object AutoDownloadPicker : SettingsModal
    data object BackupPicker : SettingsModal
    data object SwipePicker : SettingsModal
    data object CallQualityPicker : SettingsModal
    data object CameraPicker : SettingsModal
    data object RingtonePicker : SettingsModal
    data object ThemePicker : SettingsModal
    data object AccentPicker : SettingsModal
    data object IconStylePicker : SettingsModal
    data object UploadQualityPicker : SettingsModal
    data object Feedback : SettingsModal
    data class Info(val title: String, val body: String) : SettingsModal
}

@Composable
fun SettingsTab(
    viewModel: NexoraViewModel,
    privateUser: PrivateUser?,
    publicProfile: PublicProfile?,
    settings: AppSettings,
    blockedUsers: List<BlockedUser>,
    cacheStats: Pair<Int, Int>,
) {
    val context = LocalContext.current
    var modal by remember { mutableStateOf<SettingsModal?>(null) }

    val displayName = publicProfile?.displayName ?: privateUser?.displayName ?: "Nexora User"
    val username = publicProfile?.username ?: privateUser?.username ?: ""
    val about = publicProfile?.about ?: privateUser?.about ?: "Available on Nexora Call"
    val photoUrl = publicProfile?.photoUrl ?: privateUser?.photoUrl ?: ""
    val approxCacheKb = (cacheStats.first * 2 + cacheStats.second * 1).coerceAtLeast(0)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Profile Banner Card
        item(key = "profile_card") {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(22.dp),
                onClick = { modal = SettingsModal.EditProfile },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_profile_card"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(16.dp),
                ) {
                    UserAvatar(displayName, photoUrl, size = 64.dp, online = true, showOnlineBadge = true)
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(displayName, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = if (username.isNotBlank()) "@$username" else "Setting up handle…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(about, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit profile", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }

        // A. Account Settings
        item(key = "sec_account") {
            SettingsGroupCard("A. Account") {
                NavRow(Icons.Rounded.Person, "Edit profile", displayName) { modal = SettingsModal.EditProfile }
                GroupDivider()
                NavRow(Icons.Rounded.AlternateEmail, "Change username", if (username.isNotBlank()) "@$username" else "Not set") { modal = SettingsModal.ChangeUsername }
                GroupDivider()
                NavRow(Icons.Rounded.SwapHoriz, "Switch Google account", privateUser?.email ?: "Connected via Google") { viewModel.switchAccount(context) }
                GroupDivider()
                NavRow(Icons.Rounded.Info, "Account information", "User ID & creation date") { modal = SettingsModal.AccountInfo }
                GroupDivider()
                NavRow(Icons.AutoMirrored.Rounded.Logout, "Logout", "Sign out of this device", isDestructive = true) { modal = SettingsModal.ConfirmLogout }
                GroupDivider()
                NavRow(Icons.Rounded.DeleteForever, "Delete account", "Permanently remove profile & login", isDestructive = true) { modal = SettingsModal.ConfirmDeleteAccount }
            }
        }

        // B. Privacy Settings
        item(key = "sec_privacy") {
            SettingsGroupCard("B. Privacy") {
                NavRow(Icons.Rounded.Visibility, "Last seen", settings.lastSeenVisibility.cap()) { modal = SettingsModal.LastSeenPicker }
                GroupDivider()
                ToggleRow(Icons.Rounded.NotificationsActive, "Online status visibility", "Show when you are active", settings.onlineStatusVisibility) {
                    viewModel.updateSettings(syncPrivacy = true) { s -> s.copy(onlineStatusVisibility = it) }
                }
                GroupDivider()
                NavRow(Icons.Rounded.Photo, "Profile photo visibility", settings.profilePhotoVisibility.cap()) { modal = SettingsModal.PhotoVisPicker }
                GroupDivider()
                NavRow(Icons.Rounded.Info, "About visibility", settings.aboutVisibility.cap()) { modal = SettingsModal.AboutVisPicker }
                GroupDivider()
                ToggleRow(Icons.Rounded.DoneAll, "Read receipts", "Show blue ticks when you read messages", settings.readReceiptsEnabled) {
                    viewModel.updateSettings(syncPrivacy = true) { s -> s.copy(readReceiptsEnabled = it) }
                }
                GroupDivider()
                NavRow(Icons.Rounded.Block, "Blocked users", "${blockedUsers.size} blocked") { modal = SettingsModal.BlockedUsers }
                GroupDivider()
                NavRow(Icons.Rounded.MarkChatUnread, "Message privacy", settings.messagePrivacy.cap()) { modal = SettingsModal.MsgPrivacyPicker }
                GroupDivider()
                ToggleRow(Icons.Rounded.Link, "Link previews", "Generate previews for URLs", settings.linkPreviewsEnabled) {
                    viewModel.updateSettings { s -> s.copy(linkPreviewsEnabled = it) }
                }
            }
        }

        // C. Chat Settings
        item(key = "sec_chats") {
            SettingsGroupCard("C. Chats") {
                NavRow(Icons.Rounded.Wallpaper, "Chat wallpaper", settings.chatWallpaper.label) { modal = SettingsModal.WallpaperPicker }
                GroupDivider()
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.FontDownload, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(14.dp))
                        Text("Font size", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Text("${(settings.fontScale * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Slider(
                        value = settings.fontScale,
                        onValueChange = { scale -> viewModel.updateSettings { s -> s.copy(fontScale = scale) } },
                        valueRange = 0.85f..1.25f,
                        steps = 3,
                    )
                }
                GroupDivider()
                ToggleRow(Icons.Rounded.Preview, "Message preview in list", "Show last line inside Chats tab", settings.chatMessagePreview) {
                    viewModel.updateSettings { s -> s.copy(chatMessagePreview = it) }
                }
                GroupDivider()
                ToggleRow(Icons.Rounded.KeyboardReturn, "Enter is send", "Keyboard Enter sends message immediately", settings.enterToSend) {
                    viewModel.updateSettings { s -> s.copy(enterToSend = it) }
                }
                GroupDivider()
                NavRow(Icons.Rounded.Download, "Media auto-download", settings.mediaAutoDownload.cap()) { modal = SettingsModal.AutoDownloadPicker }
                GroupDivider()
                NavRow(Icons.Rounded.Backup, "Chat backup", "Cloud sync · ${settings.chatBackupFrequency.cap()}") { modal = SettingsModal.BackupPicker }
                GroupDivider()
                ToggleRow(Icons.Rounded.Archive, "Keep chats archived", "Stay archived when new messages arrive", settings.keepChatsArchived) {
                    viewModel.updateSettings { s -> s.copy(keepChatsArchived = it) }
                }
                GroupDivider()
                NavRow(Icons.Rounded.AppSettingsAlt, "Default chat behavior", "Quick action: ${settings.defaultSwipeAction.cap()}") { modal = SettingsModal.SwipePicker }
            }
        }

        // D. Calling Settings
        item(key = "sec_calling") {
            SettingsGroupCard("D. Calling (WebRTC)") {
                NavRow(Icons.Rounded.HighQuality, "Voice & video quality", settings.defaultCallQuality.uppercase()) { modal = SettingsModal.CallQualityPicker }
                GroupDivider()
                NavRow(Icons.Rounded.Cameraswitch, "Default camera", settings.defaultCamera.cap()) { modal = SettingsModal.CameraPicker }
                GroupDivider()
                ToggleRow(Icons.Rounded.VolumeUp, "Speaker default", "Route voice calls to loudspeaker", settings.speakerDefault) {
                    viewModel.updateSettings { s -> s.copy(speakerDefault = it) }
                }
                GroupDivider()
                ToggleRow(Icons.Rounded.GraphicEq, "Noise suppression", "WebRTC echo cancellation & AGC", settings.noiseSuppression) {
                    viewModel.updateSettings { s -> s.copy(noiseSuppression = it) }
                }
                GroupDivider()
                ToggleRow(Icons.Rounded.Call, "Call notifications", "Alert on incoming & missed calls", settings.callNotifications) {
                    viewModel.updateSettings { s -> s.copy(callNotifications = it) }
                }
                GroupDivider()
                NavRow(Icons.Rounded.MusicNote, "Incoming ringtone", settings.ringtoneName) { modal = SettingsModal.RingtonePicker }
                GroupDivider()
                ToggleRow(Icons.Rounded.Vibration, "Call vibration", "Vibrate on incoming call", settings.callVibration) {
                    viewModel.updateSettings { s -> s.copy(callVibration = it) }
                }
                GroupDivider()
                ToggleRow(Icons.Rounded.DataSaverOn, "Low bandwidth mode", "Limit video resolution to 360p / 15fps", settings.lowBandwidthMode) {
                    viewModel.updateSettings { s -> s.copy(lowBandwidthMode = it) }
                }
                GroupDivider()
                ToggleRow(Icons.Rounded.NotificationsActive, "Background call alerts", "Post full-screen incoming call banners", settings.backgroundCallsEnabled) {
                    viewModel.updateSettings { s -> s.copy(backgroundCallsEnabled = it) }
                }
            }
        }

        // E. Notification Settings
        item(key = "sec_notifications") {
            SettingsGroupCard("E. Notifications") {
                ToggleRow(Icons.Rounded.Notifications, "Message notifications", "Show alerts for incoming messages", settings.messageNotifications) {
                    viewModel.updateSettings { s -> s.copy(messageNotifications = it) }
                }
                GroupDivider()
                ToggleRow(Icons.Rounded.Group, "Group notifications", "Alerts when group chats are active", settings.groupNotifications) {
                    viewModel.updateSettings { s -> s.copy(groupNotifications = it) }
                }
                GroupDivider()
                ToggleRow(Icons.Rounded.MusicNote, "Notification sounds", "Play chime on incoming messages", settings.notificationSound) {
                    viewModel.updateSettings { s -> s.copy(notificationSound = it) }
                }
                GroupDivider()
                ToggleRow(Icons.Rounded.Vibration, "Vibration", "Haptic buzz on alerts", settings.notificationVibration) {
                    viewModel.updateSettings { s -> s.copy(notificationVibration = it) }
                }
                GroupDivider()
                ToggleRow(Icons.Rounded.Preview, "Preview message content", "Hide text on notifications when off", settings.notificationPreviews) {
                    viewModel.updateSettings { s -> s.copy(notificationPreviews = it) }
                }
                GroupDivider()
                ToggleRow(Icons.Rounded.DoNotDisturbOn, "Do Not Disturb", "Silence all Nexora alerts temporarily", settings.dndEnabled) {
                    viewModel.updateSettings { s -> s.copy(dndEnabled = it) }
                }
            }
        }

        // F. Appearance Settings
        item(key = "sec_appearance") {
            SettingsGroupCard("F. Appearance") {
                NavRow(Icons.Rounded.DarkMode, "Theme", settings.themeMode.label) { modal = SettingsModal.ThemePicker }
                GroupDivider()
                NavRow(Icons.Rounded.Palette, "Primary accent color", settings.accentPreset.label) { modal = SettingsModal.AccentPicker }
                GroupDivider()
                NavRow(Icons.Rounded.Wallpaper, "Chat wallpaper", settings.chatWallpaper.label) { modal = SettingsModal.WallpaperPicker }
                GroupDivider()
                ToggleRow(Icons.Rounded.Animation, "Animations", "Smooth transitions & call pulses", settings.animationsEnabled) {
                    viewModel.updateSettings { s -> s.copy(animationsEnabled = it) }
                }
                GroupDivider()
                NavRow(Icons.Rounded.ColorLens, "App icon style", settings.appIconStyle.cap()) { modal = SettingsModal.IconStylePicker }
            }
        }

        // G. Storage & Data
        item(key = "sec_storage") {
            SettingsGroupCard("G. Storage & Data") {
                NavRow(Icons.Rounded.Storage, "Local cache usage", "${cacheStats.first} chats · ${cacheStats.second} messages (~${approxCacheKb} KB)") {}
                GroupDivider()
                NavRow(Icons.Rounded.DeleteSweep, "Clear cache", "Remove local Room message cache") { viewModel.clearLocalCache() }
                GroupDivider()
                ToggleRow(Icons.Rounded.Wifi, "Wi-Fi only media downloads", "Conserve mobile data usage", settings.wifiOnlyMedia) {
                    viewModel.updateSettings { s -> s.copy(wifiOnlyMedia = it) }
                }
                GroupDivider()
                ToggleRow(Icons.Rounded.NetworkCheck, "Reduce mobile data", "Compress media more aggressively", settings.reduceMobileData) {
                    viewModel.updateSettings { s -> s.copy(reduceMobileData = it) }
                }
                GroupDivider()
                NavRow(Icons.Rounded.HighQuality, "Upload quality", settings.uploadQuality.cap()) { modal = SettingsModal.UploadQualityPicker }
            }
        }

        // H. Security Settings
        item(key = "sec_security") {
            SettingsGroupCard("H. Security") {
                ToggleRow(Icons.Rounded.Lock, "App Lock", "Require device authentication on launch", settings.appLockEnabled) {
                    viewModel.updateSettings { s -> s.copy(appLockEnabled = it) }
                }
                GroupDivider()
                ToggleRow(Icons.Rounded.Fingerprint, "Biometric unlock", "Use fingerprint or face when available", settings.biometricUnlockEnabled) {
                    viewModel.updateSettings { s -> s.copy(biometricUnlockEnabled = it) }
                }
                GroupDivider()
                ToggleRow(Icons.Rounded.ScreenLockPortrait, "Screen privacy (FLAG_SECURE)", "Block screenshots & recent app previews", settings.screenPrivacyEnabled) {
                    viewModel.updateSettings { s -> s.copy(screenPrivacyEnabled = it) }
                }
                GroupDivider()
                NavRow(Icons.Rounded.Security, "Session & security info", "Google OAuth + Firestore rules") {
                    modal = SettingsModal.Info(
                        "Security & Encryption",
                        "Nexora Call signs you in exclusively via Google Credential Manager without storing any passwords. Private email addresses are isolated in owner-only Firestore documents and never exposed to other users. Voice and video streams use peer-to-peer WebRTC DTLS-SRTP media encryption."
                    )
                }
            }
        }

        // I. About Section
        item(key = "sec_about") {
            SettingsGroupCard("I. About") {
                NavRow(Icons.Rounded.Info, "App version", "Nexora Call 1.0.0") {}
                GroupDivider()
                NavRow(Icons.Rounded.Gavel, "Terms & conditions", "Usage guidelines") {
                    modal = SettingsModal.Info(
                        "Terms & Conditions",
                        "By using Nexora Call you agree to communicate respectfully, refrain from spam or harassment, and comply with applicable laws. Accounts violating community safety may be reported and restricted."
                    )
                }
                GroupDivider()
                NavRow(Icons.Rounded.Policy, "Privacy policy", "How your data is protected") {
                    modal = SettingsModal.Info(
                        "Privacy Policy",
                        "Your Google email address is stored privately in an owner-only record and never displayed to other users. Discovery relies exclusively on your @username. No phone number or contact list permission is requested. You can delete your account and public profile at any time from Account Settings.\n\nNote: Cloud Firestore & Google Sign-In are active immediately. Large cloud file buckets (Firebase Storage) and killed-app push delivery (FCM) can be enabled in the Firebase Console."
                    )
                }
                GroupDivider()
                NavRow(Icons.AutoMirrored.Rounded.HelpOutline, "Help & support", "Setup & calling tips") {
                    modal = SettingsModal.Info(
                        "Help & Support",
                        "• To start a chat or call, open Contacts and search a friend's @username.\n• Voice & video calls require Microphone and Camera permissions.\n• Enable Low Bandwidth Mode in Calling Settings on weak networks.\n• Use Clear Cache under Storage & Data to free local Room storage."
                    )
                }
                GroupDivider()
                NavRow(Icons.Rounded.Feedback, "Send feedback", "Help improve Nexora Call") { modal = SettingsModal.Feedback }
                GroupDivider()
                NavRow(Icons.Rounded.Code, "Open-source licenses", "AndroidX, Compose, WebRTC, Firebase") {
                    modal = SettingsModal.Info(
                        "Open-Source Licenses",
                        "Built with:\n• Jetpack Compose & Material 3 (Apache 2.0)\n• Stream WebRTC Android (Apache 2.0)\n• Firebase Android SDKs (Apache 2.0)\n• Coil Image Loader (Apache 2.0)\n• AndroidX Room, DataStore & Biometric (Apache 2.0)\n• Space Grotesk, Plus Jakarta Sans & JetBrains Mono (SIL OFL)"
                    )
                }
            }
            Spacer(Modifier.height(88.dp))
        }
    }

    // Active Modal Routing
    when (val m = modal) {
        SettingsModal.EditProfile -> EditProfileDialog(displayName, about, photoUrl, { modal = null }) { n, a, p ->
            modal = null
            viewModel.updateProfile(n, a, p)
        }
        SettingsModal.ChangeUsername -> ChangeUsernameDialog(username, { modal = null }) { next ->
            modal = null
            viewModel.changeUsername(next)
        }
        SettingsModal.AccountInfo -> InfoModalDialog(
            "Account Information",
            "Display Name: $displayName\nUsername: @$username\nEmail (Private): ${privateUser?.email.orEmpty().ifBlank { "Hidden" }}\nUser ID: ${viewModel.currentUserId}\nCreated: ${formatFullTimestamp(privateUser?.createdAt ?: publicProfile?.createdAt)}",
        ) { modal = null }
        SettingsModal.ConfirmLogout -> AlertDialog(
            onDismissRequest = { modal = null },
            title = { Text("Logout from Nexora Call?") },
            text = { Text("You can sign right back in with Google anytime.") },
            confirmButton = { TextButton(onClick = { modal = null; viewModel.signOut(context) }) { Text("Logout", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { modal = null }) { Text("Cancel") } },
        )
        SettingsModal.ConfirmDeleteAccount -> AlertDialog(
            onDismissRequest = { modal = null },
            title = { Text("Delete account permanently?") },
            text = { Text("Your profile, @username claim, and Google login link for Nexora Call will be removed permanently.") },
            confirmButton = { TextButton(onClick = { modal = null; viewModel.deleteAccount(context) }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { modal = null }) { Text("Cancel") } },
        )
        SettingsModal.BlockedUsers -> BlockedUsersDialog(blockedUsers, { modal = null }) { u ->
            viewModel.unblockUser(u.blockedUid, u.displayName)
        }
        SettingsModal.LastSeenPicker -> OptionPickerDialog(
            "Last seen visibility",
            listOf("everyone" to "Everyone", "nobody" to "Nobody"),
            settings.lastSeenVisibility,
            { modal = null },
        ) { v -> viewModel.updateSettings(syncPrivacy = true) { it.copy(lastSeenVisibility = v) } }
        SettingsModal.PhotoVisPicker -> OptionPickerDialog(
            "Profile photo visibility",
            listOf("everyone" to "Everyone", "nobody" to "Nobody"),
            settings.profilePhotoVisibility,
            { modal = null },
        ) { v -> viewModel.updateSettings(syncPrivacy = true) { it.copy(profilePhotoVisibility = v) } }
        SettingsModal.AboutVisPicker -> OptionPickerDialog(
            "About visibility",
            listOf("everyone" to "Everyone", "nobody" to "Nobody"),
            settings.aboutVisibility,
            { modal = null },
        ) { v -> viewModel.updateSettings(syncPrivacy = true) { it.copy(aboutVisibility = v) } }
        SettingsModal.MsgPrivacyPicker -> OptionPickerDialog(
            "Message privacy",
            listOf("everyone" to "Everyone", "contacts" to "Contacts only"),
            settings.messagePrivacy,
            { modal = null },
        ) { v -> viewModel.updateSettings { it.copy(messagePrivacy = v) } }
        SettingsModal.WallpaperPicker -> OptionPickerDialog(
            "Chat wallpaper",
            ChatWallpaper.entries.map { it.id to it.label },
            settings.chatWallpaper.id,
            { modal = null },
        ) { v -> viewModel.updateSettings { it.copy(chatWallpaper = ChatWallpaper.fromId(v)) } }
        SettingsModal.AutoDownloadPicker -> OptionPickerDialog(
            "Media auto-download",
            listOf("always" to "Always", "wifi" to "Wi-Fi only", "never" to "Never"),
            settings.mediaAutoDownload,
            { modal = null },
        ) { v -> viewModel.updateSettings { it.copy(mediaAutoDownload = v) } }
        SettingsModal.BackupPicker -> OptionPickerDialog(
            "Chat backup schedule",
            listOf("daily" to "Daily", "weekly" to "Weekly", "manual" to "Manual only"),
            settings.chatBackupFrequency,
            { modal = null },
        ) { v -> viewModel.updateSettings { it.copy(chatBackupFrequency = v) } }
        SettingsModal.SwipePicker -> OptionPickerDialog(
            "Default chat action",
            listOf("archive" to "Archive", "pin" to "Pin", "mute" to "Mute"),
            settings.defaultSwipeAction,
            { modal = null },
        ) { v -> viewModel.updateSettings { it.copy(defaultSwipeAction = v) } }
        SettingsModal.CallQualityPicker -> OptionPickerDialog(
            "Call quality",
            listOf("hd" to "HD (720p)", "balanced" to "Balanced (480p)", "saver" to "Data Saver (360p)"),
            settings.defaultCallQuality,
            { modal = null },
        ) { v -> viewModel.updateSettings { it.copy(defaultCallQuality = v) } }
        SettingsModal.CameraPicker -> OptionPickerDialog(
            "Default camera",
            listOf("front" to "Front camera", "back" to "Rear camera"),
            settings.defaultCamera,
            { modal = null },
        ) { v -> viewModel.updateSettings { it.copy(defaultCamera = v) } }
        SettingsModal.RingtonePicker -> OptionPickerDialog(
            "Incoming call ringtone",
            listOf("Nexora Pulse" to "Nexora Pulse", "Signal Chime" to "Signal Chime", "Horizon" to "Horizon", "Silent" to "Silent"),
            settings.ringtoneName,
            { modal = null },
        ) { v -> viewModel.updateSettings { it.copy(ringtoneName = v) } }
        SettingsModal.ThemePicker -> OptionPickerDialog(
            "Theme mode",
            ThemeMode.entries.map { it.id to it.label },
            settings.themeMode.id,
            { modal = null },
        ) { v -> viewModel.updateSettings { it.copy(themeMode = ThemeMode.fromId(v)) } }
        SettingsModal.AccentPicker -> AccentColorPickerDialog(settings.accentPreset, { modal = null }) { preset ->
            viewModel.updateSettings { it.copy(accentPreset = preset) }
        }
        SettingsModal.IconStylePicker -> OptionPickerDialog(
            "App icon style",
            listOf("obsidian" to "Obsidian Default", "cyan" to "Electric Cyan", "minimal" to "Minimal Slate"),
            settings.appIconStyle,
            { modal = null },
        ) { v -> viewModel.updateSettings { it.copy(appIconStyle = v) } }
        SettingsModal.UploadQualityPicker -> OptionPickerDialog(
            "Media upload quality",
            listOf("high" to "High", "balanced" to "Balanced", "saver" to "Data Saver"),
            settings.uploadQuality,
            { modal = null },
        ) { v -> viewModel.updateSettings { it.copy(uploadQuality = v) } }
        SettingsModal.Feedback -> FeedbackDialog({ modal = null }) { cat, msg -> viewModel.sendFeedback(cat, msg) }
        is SettingsModal.Info -> InfoModalDialog(m.title, m.body) { modal = null }
        null -> Unit
    }
}

@Composable
private fun SettingsGroupCard(title: String, content: @Composable () -> Unit) {
    Column {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 6.dp, bottom = 8.dp),
        )
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column { content() }
        }
    }
}

@Composable
private fun GroupDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 52.dp, end = 16.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
    )
}

@Composable
private fun NavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isDestructive: Boolean = false,
    onClick: () -> Unit,
) {
    val iconTint = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val titleColor = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = titleColor)
            if (subtitle.isNotBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
    }
}

@Composable
private fun ToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private fun String.cap(): String = replaceFirstChar { it.uppercase() }
