package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class PrivateUser(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val username: String = "",
    val photoUrl: String = "",
    val about: String = "Available on Nexora Call",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PublicProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val username: String = "",
    val photoUrl: String = "",
    val about: String = "Available on Nexora Call",
    val online: Boolean = false,
    val lastSeenVisibility: String = "everyone",
    val onlineVisibility: Boolean = true,
    val photoVisibility: String = "everyone",
    val aboutVisibility: String = "everyone",
    val readReceiptsEnabled: Boolean = true,
    @ServerTimestamp val lastSeenAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ContactItem(
    @DocumentId val id: String = "",
    val contactUid: String = "",
    val displayName: String = "",
    val username: String = "",
    val photoUrl: String = "",
    val about: String = "",
    @ServerTimestamp val addedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class BlockedUser(
    @DocumentId val id: String = "",
    val blockedUid: String = "",
    val displayName: String = "",
    val username: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CallLogEntry(
    @DocumentId val id: String = "",
    val peerUid: String = "",
    val peerName: String = "",
    val peerUsername: String = "",
    val peerPhotoUrl: String = "",
    val callType: String = "voice",
    val direction: String = "outgoing",
    val status: String = "completed",
    val durationSec: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChatThread(
    @DocumentId val id: String = "",
    val participants: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val participantUsernames: Map<String, String> = emptyMap(),
    val participantPhotos: Map<String, String> = emptyMap(),
    val lastMessageText: String = "",
    val lastMessageType: String = "text",
    val lastMessageSenderId: String = "",
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    val unreadCounts: Map<String, Long> = emptyMap(),
    val typing: Map<String, Boolean> = emptyMap(),
    val pinnedBy: List<String> = emptyList(),
    val archivedBy: List<String> = emptyList(),
    val mutedBy: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun peerUid(myUid: String): String = participants.firstOrNull { it != myUid } ?: ""
    fun peerName(myUid: String): String = participantNames[peerUid(myUid)].orEmpty().ifBlank { "Nexora User" }
    fun peerUsername(myUid: String): String = participantUsernames[peerUid(myUid)].orEmpty()
    fun peerPhoto(myUid: String): String = participantPhotos[peerUid(myUid)].orEmpty()
    fun unreadCount(myUid: String): Int = (unreadCounts[myUid] ?: 0L).toInt()
    fun peerTyping(myUid: String): Boolean = typing[peerUid(myUid)] == true
    fun pinnedFor(myUid: String): Boolean = myUid in pinnedBy
    fun archivedFor(myUid: String): Boolean = myUid in archivedBy
    fun mutedFor(myUid: String): Boolean = myUid in mutedBy
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val participants: List<String> = emptyList(),
    val senderId: String = "",
    val recipientId: String = "",
    val type: String = "text",
    val text: String = "",
    val mediaData: String = "",
    val fileName: String = "",
    val fileSizeBytes: Long = 0L,
    val mimeType: String = "",
    val replyToId: String = "",
    val replyToPreview: String = "",
    val replyToSender: String = "",
    val status: String = "sent",
    val forwarded: Boolean = false,
    val deletedForAll: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CallSession(
    @DocumentId val id: String = "",
    val callerId: String = "",
    val callerName: String = "",
    val callerUsername: String = "",
    val callerPhotoUrl: String = "",
    val calleeId: String = "",
    val calleeName: String = "",
    val calleeUsername: String = "",
    val calleePhotoUrl: String = "",
    val participants: List<String> = emptyList(),
    val callType: String = "voice",
    val status: String = "ringing",
    val offerSdp: String = "",
    val offerType: String = "",
    val answerSdp: String = "",
    val answerType: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class IceCandidateDoc(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val participants: List<String> = emptyList(),
    val sdpMid: String = "",
    val sdpMLineIndex: Long = 0L,
    val candidate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

fun buildChatId(uidA: String, uidB: String): String =
    if (uidA <= uidB) "${uidA}_${uidB}" else "${uidB}_${uidA}"
