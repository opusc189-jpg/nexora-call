package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.AppSettings

class CallNotificationManager(private val context: Context) {

    companion object {
        const val CHANNEL_MESSAGES = "nexora_messages"
        const val CHANNEL_CALLS = "nexora_calls"
        const val CHANNEL_MISSED = "nexora_missed_calls"
        const val CHANNEL_ACCOUNT = "nexora_account"

        const val EXTRA_CALL_ID = "extra_call_id"
        const val EXTRA_CALL_ACTION = "extra_call_action"
        const val EXTRA_CHAT_ID = "extra_chat_id"
        const val ACTION_ACCEPT = "accept"
        const val ACTION_DECLINE = "decline"
        const val ACTION_OPEN_CALL = "open_call"
    }

    init {
        ensureChannels()
    }

    private fun ensureChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val ringtoneUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        val audioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_MESSAGES, "Messages", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "New real-time chat messages"
                enableVibration(true)
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_CALLS, "Incoming Calls", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Incoming voice and video call alerts"
                setSound(ringtoneUri, audioAttrs)
                enableVibration(true)
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_MISSED, "Missed Calls", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Missed voice and video call notices"
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ACCOUNT, "Account & Security", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Security and account alerts"
            }
        )
    }

    private fun canPost(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showMessageNotification(
        chatId: String,
        senderName: String,
        messageText: String,
        settings: AppSettings,
    ) {
        if (!canPost() || !settings.messageNotifications || settings.dndEnabled) return
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_CHAT_ID, chatId)
        }
        val pi = PendingIntent.getActivity(
            context,
            chatId.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val preview = if (settings.notificationPreviews) messageText else "New message"
        val builder = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(senderName)
            .setContentText(preview)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .setVisibility(
                if (settings.notificationPreviews) NotificationCompat.VISIBILITY_PRIVATE
                else NotificationCompat.VISIBILITY_SECRET
            )
        if (!settings.notificationSound) builder.setSilent(true)
        if (!settings.notificationVibration) builder.setVibrate(longArrayOf(0L))

        runCatching { NotificationManagerCompat.from(context).notify(chatId.hashCode(), builder.build()) }
    }

    fun showIncomingCallNotification(
        callId: String,
        callerName: String,
        isVideo: Boolean,
        settings: AppSettings,
    ) {
        if (!canPost() || !settings.callNotifications || settings.dndEnabled) return

        val openPi = PendingIntent.getActivity(
            context,
            callId.hashCode(),
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_CALL_ID, callId)
                putExtra(EXTRA_CALL_ACTION, ACTION_OPEN_CALL)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val acceptPi = PendingIntent.getActivity(
            context,
            callId.hashCode() + 1,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_CALL_ID, callId)
                putExtra(EXTRA_CALL_ACTION, ACTION_ACCEPT)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val declinePi = PendingIntent.getActivity(
            context,
            callId.hashCode() + 2,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_CALL_ID, callId)
                putExtra(EXTRA_CALL_ACTION, ACTION_DECLINE)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val label = if (isVideo) "Incoming video call" else "Incoming voice call"
        val builder = NotificationCompat.Builder(context, CHANNEL_CALLS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(callerName)
            .setContentText(label)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)
            .setAutoCancel(false)
            .setFullScreenIntent(openPi, true)
            .setContentIntent(openPi)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Decline", declinePi)
            .addAction(android.R.drawable.ic_menu_call, "Accept", acceptPi)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

        if (!settings.callVibration) builder.setVibrate(longArrayOf(0L))

        runCatching { NotificationManagerCompat.from(context).notify(callId.hashCode() + 99, builder.build()) }
    }

    fun cancelCallNotification(callId: String) {
        NotificationManagerCompat.from(context).cancel(callId.hashCode() + 99)
    }

    fun showMissedCallNotification(callerName: String, isVideo: Boolean, settings: AppSettings) {
        if (!canPost() || !settings.callNotifications) return
        val text = if (isVideo) "Missed video call" else "Missed voice call"
        val builder = NotificationCompat.Builder(context, CHANNEL_MISSED)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(callerName)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
        runCatching { NotificationManagerCompat.from(context).notify(callerName.hashCode() + 777, builder.build()) }
    }
}
