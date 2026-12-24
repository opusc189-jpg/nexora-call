package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.AccentPreset
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.nexoraSettingsStore: DataStore<Preferences> by preferencesDataStore(name = "nexora_settings")

enum class ChatWallpaper(val id: String, val label: String) {
    AURORA("aurora", "Midnight Aurora"),
    OBSIDIAN("obsidian", "Pure Obsidian"),
    SLATE_GRID("slate_grid", "Teal Horizon"),
    DEEP_OCEAN("deep_ocean", "Deep Ocean"),
    SOFT_CLOUD("soft_cloud", "Crisp Cloud");

    companion object {
        fun fromId(id: String): ChatWallpaper = entries.firstOrNull { it.id == id } ?: AURORA
    }
}

data class AppSettings(
    // Privacy
    val lastSeenVisibility: String = "everyone",
    val onlineStatusVisibility: Boolean = true,
    val profilePhotoVisibility: String = "everyone",
    val aboutVisibility: String = "everyone",
    val readReceiptsEnabled: Boolean = true,
    val messagePrivacy: String = "everyone",
    val linkPreviewsEnabled: Boolean = true,
    // Chats
    val chatWallpaper: ChatWallpaper = ChatWallpaper.AURORA,
    val fontScale: Float = 1.0f,
    val chatMessagePreview: Boolean = true,
    val enterToSend: Boolean = false,
    val mediaAutoDownload: String = "wifi",
    val chatBackupFrequency: String = "daily",
    val keepChatsArchived: Boolean = true,
    val defaultSwipeAction: String = "archive",
    // Calling
    val defaultCallQuality: String = "hd",
    val defaultCamera: String = "front",
    val speakerDefault: Boolean = false,
    val noiseSuppression: Boolean = true,
    val callNotifications: Boolean = true,
    val ringtoneName: String = "Nexora Pulse",
    val callVibration: Boolean = true,
    val lowBandwidthMode: Boolean = false,
    val backgroundCallsEnabled: Boolean = true,
    // Notifications
    val messageNotifications: Boolean = true,
    val groupNotifications: Boolean = true,
    val notificationSound: Boolean = true,
    val notificationVibration: Boolean = true,
    val notificationPreviews: Boolean = true,
    val dndEnabled: Boolean = false,
    // Appearance
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accentPreset: AccentPreset = AccentPreset.CYAN,
    val animationsEnabled: Boolean = true,
    val appIconStyle: String = "obsidian",
    // Storage & Data
    val wifiOnlyMedia: Boolean = true,
    val reduceMobileData: Boolean = false,
    val uploadQuality: String = "balanced",
    // Security
    val appLockEnabled: Boolean = false,
    val biometricUnlockEnabled: Boolean = true,
    val screenPrivacyEnabled: Boolean = false,
)

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val lastSeen = stringPreferencesKey("last_seen_visibility")
        val onlineVis = booleanPreferencesKey("online_status_visibility")
        val photoVis = stringPreferencesKey("profile_photo_visibility")
        val aboutVis = stringPreferencesKey("about_visibility")
        val readReceipts = booleanPreferencesKey("read_receipts_enabled")
        val messagePrivacy = stringPreferencesKey("message_privacy")
        val linkPreviews = booleanPreferencesKey("link_previews_enabled")

        val wallpaper = stringPreferencesKey("chat_wallpaper")
        val fontScale = floatPreferencesKey("font_scale")
        val chatPreview = booleanPreferencesKey("chat_message_preview")
        val enterToSend = booleanPreferencesKey("enter_to_send")
        val autoDownload = stringPreferencesKey("media_auto_download")
        val backupFreq = stringPreferencesKey("chat_backup_frequency")
        val keepArchived = booleanPreferencesKey("keep_chats_archived")
        val swipeAction = stringPreferencesKey("default_swipe_action")

        val callQuality = stringPreferencesKey("default_call_quality")
        val defaultCamera = stringPreferencesKey("default_camera")
        val speakerDefault = booleanPreferencesKey("speaker_default")
        val noiseSuppression = booleanPreferencesKey("noise_suppression")
        val callNotifications = booleanPreferencesKey("call_notifications")
        val ringtone = stringPreferencesKey("ringtone_name")
        val callVibration = booleanPreferencesKey("call_vibration")
        val lowBandwidth = booleanPreferencesKey("low_bandwidth_mode")
        val bgCalls = booleanPreferencesKey("background_calls_enabled")

        val msgNotif = booleanPreferencesKey("message_notifications")
        val groupNotif = booleanPreferencesKey("group_notifications")
        val notifSound = booleanPreferencesKey("notification_sound")
        val notifVibration = booleanPreferencesKey("notification_vibration")
        val notifPreviews = booleanPreferencesKey("notification_previews")
        val dnd = booleanPreferencesKey("dnd_enabled")

        val themeMode = stringPreferencesKey("theme_mode")
        val accentPreset = stringPreferencesKey("accent_preset")
        val animations = booleanPreferencesKey("animations_enabled")
        val iconStyle = stringPreferencesKey("app_icon_style")

        val wifiOnly = booleanPreferencesKey("wifi_only_media")
        val reduceMobileData = booleanPreferencesKey("reduce_mobile_data")
        val uploadQuality = stringPreferencesKey("upload_quality")

        val appLock = booleanPreferencesKey("app_lock_enabled")
        val biometric = booleanPreferencesKey("biometric_unlock_enabled")
        val screenPrivacy = booleanPreferencesKey("screen_privacy_enabled")
    }

    val settingsFlow: Flow<AppSettings> = context.nexoraSettingsStore.data.map { p ->
        AppSettings(
            lastSeenVisibility = p[Keys.lastSeen] ?: "everyone",
            onlineStatusVisibility = p[Keys.onlineVis] ?: true,
            profilePhotoVisibility = p[Keys.photoVis] ?: "everyone",
            aboutVisibility = p[Keys.aboutVis] ?: "everyone",
            readReceiptsEnabled = p[Keys.readReceipts] ?: true,
            messagePrivacy = p[Keys.messagePrivacy] ?: "everyone",
            linkPreviewsEnabled = p[Keys.linkPreviews] ?: true,
            chatWallpaper = ChatWallpaper.fromId(p[Keys.wallpaper] ?: "aurora"),
            fontScale = p[Keys.fontScale] ?: 1.0f,
            chatMessagePreview = p[Keys.chatPreview] ?: true,
            enterToSend = p[Keys.enterToSend] ?: false,
            mediaAutoDownload = p[Keys.autoDownload] ?: "wifi",
            chatBackupFrequency = p[Keys.backupFreq] ?: "daily",
            keepChatsArchived = p[Keys.keepArchived] ?: true,
            defaultSwipeAction = p[Keys.swipeAction] ?: "archive",
            defaultCallQuality = p[Keys.callQuality] ?: "hd",
            defaultCamera = p[Keys.defaultCamera] ?: "front",
            speakerDefault = p[Keys.speakerDefault] ?: false,
            noiseSuppression = p[Keys.noiseSuppression] ?: true,
            callNotifications = p[Keys.callNotifications] ?: true,
            ringtoneName = p[Keys.ringtone] ?: "Nexora Pulse",
            callVibration = p[Keys.callVibration] ?: true,
            lowBandwidthMode = p[Keys.lowBandwidth] ?: false,
            backgroundCallsEnabled = p[Keys.bgCalls] ?: true,
            messageNotifications = p[Keys.msgNotif] ?: true,
            groupNotifications = p[Keys.groupNotif] ?: true,
            notificationSound = p[Keys.notifSound] ?: true,
            notificationVibration = p[Keys.notifVibration] ?: true,
            notificationPreviews = p[Keys.notifPreviews] ?: true,
            dndEnabled = p[Keys.dnd] ?: false,
            themeMode = ThemeMode.fromId(p[Keys.themeMode] ?: "dark"),
            accentPreset = AccentPreset.fromId(p[Keys.accentPreset] ?: "cyan"),
            animationsEnabled = p[Keys.animations] ?: true,
            appIconStyle = p[Keys.iconStyle] ?: "obsidian",
            wifiOnlyMedia = p[Keys.wifiOnly] ?: true,
            reduceMobileData = p[Keys.reduceMobileData] ?: false,
            uploadQuality = p[Keys.uploadQuality] ?: "balanced",
            appLockEnabled = p[Keys.appLock] ?: false,
            biometricUnlockEnabled = p[Keys.biometric] ?: true,
            screenPrivacyEnabled = p[Keys.screenPrivacy] ?: false,
        )
    }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.nexoraSettingsStore.edit { p ->
            val current = AppSettings(
                lastSeenVisibility = p[Keys.lastSeen] ?: "everyone",
                onlineStatusVisibility = p[Keys.onlineVis] ?: true,
                profilePhotoVisibility = p[Keys.photoVis] ?: "everyone",
                aboutVisibility = p[Keys.aboutVis] ?: "everyone",
                readReceiptsEnabled = p[Keys.readReceipts] ?: true,
                messagePrivacy = p[Keys.messagePrivacy] ?: "everyone",
                linkPreviewsEnabled = p[Keys.linkPreviews] ?: true,
                chatWallpaper = ChatWallpaper.fromId(p[Keys.wallpaper] ?: "aurora"),
                fontScale = p[Keys.fontScale] ?: 1.0f,
                chatMessagePreview = p[Keys.chatPreview] ?: true,
                enterToSend = p[Keys.enterToSend] ?: false,
                mediaAutoDownload = p[Keys.autoDownload] ?: "wifi",
                chatBackupFrequency = p[Keys.backupFreq] ?: "daily",
                keepChatsArchived = p[Keys.keepArchived] ?: true,
                defaultSwipeAction = p[Keys.swipeAction] ?: "archive",
                defaultCallQuality = p[Keys.callQuality] ?: "hd",
                defaultCamera = p[Keys.defaultCamera] ?: "front",
                speakerDefault = p[Keys.speakerDefault] ?: false,
                noiseSuppression = p[Keys.noiseSuppression] ?: true,
                callNotifications = p[Keys.callNotifications] ?: true,
                ringtoneName = p[Keys.ringtone] ?: "Nexora Pulse",
                callVibration = p[Keys.callVibration] ?: true,
                lowBandwidthMode = p[Keys.lowBandwidth] ?: false,
                backgroundCallsEnabled = p[Keys.bgCalls] ?: true,
                messageNotifications = p[Keys.msgNotif] ?: true,
                groupNotifications = p[Keys.groupNotif] ?: true,
                notificationSound = p[Keys.notifSound] ?: true,
                notificationVibration = p[Keys.notifVibration] ?: true,
                notificationPreviews = p[Keys.notifPreviews] ?: true,
                dndEnabled = p[Keys.dnd] ?: false,
                themeMode = ThemeMode.fromId(p[Keys.themeMode] ?: "dark"),
                accentPreset = AccentPreset.fromId(p[Keys.accentPreset] ?: "cyan"),
                animationsEnabled = p[Keys.animations] ?: true,
                appIconStyle = p[Keys.iconStyle] ?: "obsidian",
                wifiOnlyMedia = p[Keys.wifiOnly] ?: true,
                reduceMobileData = p[Keys.reduceMobileData] ?: false,
                uploadQuality = p[Keys.uploadQuality] ?: "balanced",
                appLockEnabled = p[Keys.appLock] ?: false,
                biometricUnlockEnabled = p[Keys.biometric] ?: true,
                screenPrivacyEnabled = p[Keys.screenPrivacy] ?: false,
            )
            val next = transform(current)
            p[Keys.lastSeen] = next.lastSeenVisibility
            p[Keys.onlineVis] = next.onlineStatusVisibility
            p[Keys.photoVis] = next.profilePhotoVisibility
            p[Keys.aboutVis] = next.aboutVisibility
            p[Keys.readReceipts] = next.readReceiptsEnabled
            p[Keys.messagePrivacy] = next.messagePrivacy
            p[Keys.linkPreviews] = next.linkPreviewsEnabled
            p[Keys.wallpaper] = next.chatWallpaper.id
            p[Keys.fontScale] = next.fontScale
            p[Keys.chatPreview] = next.chatMessagePreview
            p[Keys.enterToSend] = next.enterToSend
            p[Keys.autoDownload] = next.mediaAutoDownload
            p[Keys.backupFreq] = next.chatBackupFrequency
            p[Keys.keepArchived] = next.keepChatsArchived
            p[Keys.swipeAction] = next.defaultSwipeAction
            p[Keys.callQuality] = next.defaultCallQuality
            p[Keys.defaultCamera] = next.defaultCamera
            p[Keys.speakerDefault] = next.speakerDefault
            p[Keys.noiseSuppression] = next.noiseSuppression
            p[Keys.callNotifications] = next.callNotifications
            p[Keys.ringtone] = next.ringtoneName
            p[Keys.callVibration] = next.callVibration
            p[Keys.lowBandwidth] = next.lowBandwidthMode
            p[Keys.bgCalls] = next.backgroundCallsEnabled
            p[Keys.msgNotif] = next.messageNotifications
            p[Keys.groupNotif] = next.groupNotifications
            p[Keys.notifSound] = next.notificationSound
            p[Keys.notifVibration] = next.notificationVibration
            p[Keys.notifPreviews] = next.notificationPreviews
            p[Keys.dnd] = next.dndEnabled
            p[Keys.themeMode] = next.themeMode.id
            p[Keys.accentPreset] = next.accentPreset.id
            p[Keys.animations] = next.animationsEnabled
            p[Keys.iconStyle] = next.appIconStyle
            p[Keys.wifiOnly] = next.wifiOnlyMedia
            p[Keys.reduceMobileData] = next.reduceMobileData
            p[Keys.uploadQuality] = next.uploadQuality
            p[Keys.appLock] = next.appLockEnabled
            p[Keys.biometric] = next.biometricUnlockEnabled
            p[Keys.screenPrivacy] = next.screenPrivacyEnabled
        }
    }
}
