package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.example.data.local.CacheDao
import com.example.data.local.CachedChatEntity
import com.example.data.local.CachedMessageEntity
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.UUID

class NexoraRepository(
    private val db: FirebaseFirestore,
    private val cacheDao: CacheDao,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    // ---------------- Profiles & Privacy ----------------

    fun observePrivateUser(userId: String): Flow<PrivateUser?> =
        db.collection("users").document(userId)
            .snapshots()
            .map { snap -> snap.toObject(PrivateUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error -> logAndRethrow(error, OperationType.GET, "users/$userId", userId) }

    fun observePublicProfile(userId: String): Flow<PublicProfile?> =
        db.collection("public_profiles").document(userId)
            .snapshots()
            .map { snap -> snap.toObject(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error -> logAndRethrow(error, OperationType.GET, "public_profiles/$userId", userId) }

    suspend fun getPublicProfile(userId: String): PublicProfile? = try {
        db.collection("public_profiles").document(userId).get().await()
            .toObject(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.GET, "public_profiles/$userId")
        null
    }

    suspend fun setOnlineStatus(userId: String, online: Boolean): Result<Unit> = try {
        val uid = requireUserId()
        check(uid == userId)
        db.collection("public_profiles").document(userId).update(
            mapOf(
                "online" to online,
                "lastSeenAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "public_profiles/$userId")
        Result.failure(e)
    }

    suspend fun updateProfile(
        displayName: String,
        about: String,
        photoUrl: String?,
    ): Result<Unit> {
        val cleanName = displayName.trim()
        val cleanAbout = about.trim()
        if (cleanName.isEmpty() || cleanName.length > 80) {
            return Result.failure(IllegalArgumentException("Display name must be between 1 and 80 characters."))
        }
        if (cleanAbout.length > 200) {
            return Result.failure(IllegalArgumentException("About message must be 200 characters or fewer."))
        }
        return try {
            val uid = requireUserId()
            val update = mutableMapOf<String, Any>(
                "displayName" to cleanName,
                "about" to cleanAbout,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (!photoUrl.isNullOrBlank()) {
                update["photoUrl"] = photoUrl.take(1000)
            }
            val batch = db.batch()
            batch.update(db.collection("users").document(uid), update)
            batch.update(db.collection("public_profiles").document(uid), update)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "public_profiles/${auth.currentUser?.uid}")
            Result.failure(e)
        }
    }

    suspend fun changeUsername(newUsernameRaw: String, oldUsername: String): Result<String> {
        val newUsername = newUsernameRaw.trim().lowercase()
        val validRegex = Regex("^[a-z0-9_.]{3,24}$")
        if (!validRegex.matches(newUsername)) {
            return Result.failure(
                IllegalArgumentException("Username must be 3–24 characters using lowercase letters, digits, underscores, or periods.")
            )
        }
        if (newUsername == oldUsername) return Result.success(newUsername)
        return try {
            val uid = requireUserId()
            val existing = db.collection("usernames").document(newUsername).get().await()
            if (existing.exists() && existing.getString("userId") != uid) {
                return Result.failure(IllegalStateException("@$newUsername is already taken."))
            }
            val batch = db.batch()
            batch.set(
                db.collection("usernames").document(newUsername),
                mapOf(
                    "userId" to uid,
                    "username" to newUsername,
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
            if (oldUsername.isNotBlank() && oldUsername != newUsername) {
                batch.delete(db.collection("usernames").document(oldUsername))
            }
            val userUpdate = mapOf(
                "username" to newUsername,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            batch.update(db.collection("users").document(uid), userUpdate)
            batch.update(db.collection("public_profiles").document(uid), userUpdate)
            batch.commit().await()
            Result.success(newUsername)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "usernames/$newUsername")
            Result.failure(e)
        }
    }

    suspend fun syncPrivacyToPublicProfile(settings: AppSettings): Result<Unit> = try {
        val uid = requireUserId()
        db.collection("public_profiles").document(uid).update(
            mapOf(
                "lastSeenVisibility" to settings.lastSeenVisibility,
                "onlineVisibility" to settings.onlineStatusVisibility,
                "photoVisibility" to settings.profilePhotoVisibility,
                "aboutVisibility" to settings.aboutVisibility,
                "readReceiptsEnabled" to settings.readReceiptsEnabled,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "public_profiles/${auth.currentUser?.uid}")
        Result.failure(e)
    }

    // ---------------- User Discovery & Contacts ----------------

    suspend fun searchUsersByUsername(queryRaw: String): Result<List<PublicProfile>> {
        val q = queryRaw.trim().lowercase().removePrefix("@")
        val myUid = auth.currentUser?.uid ?: return Result.success(emptyList())
        return try {
            val snap = if (q.isEmpty()) {
                db.collection("public_profiles")
                    .limit(25)
                    .get()
                    .await()
            } else {
                db.collection("public_profiles")
                    .whereGreaterThanOrEqualTo("username", q)
                    .whereLessThanOrEqualTo("username", q + "\uf8ff")
                    .limit(25)
                    .get()
                    .await()
            }
            val list = snap.toObjects(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .filter { it.userId != myUid }
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "public_profiles")
            Result.failure(e)
        }
    }

    fun observeContacts(userId: String): Flow<List<ContactItem>> =
        db.collection("users").document(userId).collection("contacts")
            .snapshots()
            .map { snap ->
                snap.toObjects(ContactItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.displayName.lowercase() }
            }
            .catch { error -> logAndRethrow(error, OperationType.LIST, "users/$userId/contacts", userId) }

    suspend fun addContact(profile: PublicProfile): Result<Unit> = try {
        val uid = requireUserId()
        val payload = mutableMapOf<String, Any>(
            "contactUid" to profile.userId,
            "displayName" to profile.displayName.take(80),
            "username" to profile.username,
            "about" to profile.about.take(200),
            "addedAt" to FieldValue.serverTimestamp(),
        ).apply {
            if (profile.photoUrl.isNotBlank()) put("photoUrl", profile.photoUrl.take(1000))
        }
        db.collection("users").document(uid)
            .collection("contacts").document(profile.userId)
            .set(payload)
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "users/${auth.currentUser?.uid}/contacts/${profile.userId}")
        Result.failure(e)
    }

    suspend fun removeContact(contactUid: String): Result<Unit> = try {
        val uid = requireUserId()
        db.collection("users").document(uid).collection("contacts").document(contactUid).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "users/${auth.currentUser?.uid}/contacts/$contactUid")
        Result.failure(e)
    }

    fun observeBlockedUsers(userId: String): Flow<List<BlockedUser>> =
        db.collection("users").document(userId).collection("blocked")
            .snapshots()
            .map { snap -> snap.toObjects(BlockedUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error -> logAndRethrow(error, OperationType.LIST, "users/$userId/blocked", userId) }

    suspend fun blockUser(targetUid: String, displayName: String, username: String): Result<Unit> = try {
        val uid = requireUserId()
        db.collection("users").document(uid).collection("blocked").document(targetUid)
            .set(
                mapOf(
                    "blockedUid" to targetUid,
                    "displayName" to displayName.take(80),
                    "username" to username.ifBlank { "user" }.take(24),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "users/${auth.currentUser?.uid}/blocked/$targetUid")
        Result.failure(e)
    }

    suspend fun unblockUser(targetUid: String): Result<Unit> = try {
        val uid = requireUserId()
        db.collection("users").document(uid).collection("blocked").document(targetUid).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "users/${auth.currentUser?.uid}/blocked/$targetUid")
        Result.failure(e)
    }

    suspend fun reportUser(reportedUid: String, reason: String): Result<Unit> {
        val cleanReason = reason.trim()
        if (cleanReason.length < 3 || cleanReason.length > 500) {
            return Result.failure(IllegalArgumentException("Please enter a reason between 3 and 500 characters."))
        }
        return try {
            val uid = requireUserId()
            val reportId = UUID.randomUUID().toString().replace("-", "").take(24)
            db.collection("reports").document(reportId).set(
                mapOf(
                    "reporterId" to uid,
                    "reportedUid" to reportedUid,
                    "reason" to cleanReason,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "reports")
            Result.failure(e)
        }
    }

    suspend fun sendFeedback(category: String, message: String, appVersion: String): Result<Unit> {
        val cleanMsg = message.trim()
        if (cleanMsg.length < 3 || cleanMsg.length > 2000) {
            return Result.failure(IllegalArgumentException("Feedback message must be 3–2000 characters."))
        }
        return try {
            val uid = requireUserId()
            val id = UUID.randomUUID().toString().replace("-", "").take(24)
            db.collection("feedback").document(id).set(
                mapOf(
                    "userId" to uid,
                    "category" to category.take(60),
                    "message" to cleanMsg,
                    "appVersion" to appVersion.take(40),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "feedback")
            Result.failure(e)
        }
    }

    // ---------------- Chats & Real-Time Messaging ----------------

    fun observeChats(userId: String): Flow<List<ChatThread>> = flow {
        emitAll(
            db.collection("chats")
                .whereArrayContains("participants", userId)
                .snapshots()
                .map { snap ->
                    val threads = snap.toObjects(ChatThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<ChatThread> { it.pinnedFor(userId) }
                                .thenByDescending { (it.lastMessageAt ?: it.updatedAt ?: it.createdAt ?: Timestamp(0, 0)).toDate().time }
                        )
                    // Sync Room cache asynchronously
                    runCatching {
                        cacheDao.upsertChats(
                            threads.map {
                                CachedChatEntity(
                                    chatId = it.id,
                                    peerName = it.peerName(userId),
                                    lastMessageText = it.lastMessageText,
                                    lastMessageAtMs = (it.lastMessageAt ?: it.updatedAt ?: Timestamp(0, 0)).toDate().time,
                                    unreadCount = it.unreadCount(userId),
                                )
                            }
                        )
                    }
                    threads
                }
                .catch { error -> logAndRethrow(error, OperationType.LIST, "chats", userId) }
        )
    }

    fun observeChat(chatId: String, userId: String): Flow<ChatThread?> =
        db.collection("chats").document(chatId)
            .snapshots()
            .map { snap -> snap.toObject(ChatThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error -> logAndRethrow(error, OperationType.GET, "chats/$chatId", userId) }

    fun observeMessages(chatId: String, userId: String, limitCount: Long = 100L): Flow<List<ChatMessage>> =
        db.collection("chats").document(chatId).collection("messages")
            .whereArrayContains("participants", userId)
            .limit(limitCount)
            .snapshots()
            .map { snap ->
                val list = snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { (it.createdAt ?: Timestamp(0, 0)).toDate().time }
                runCatching {
                    cacheDao.upsertMessages(
                        list.map {
                            CachedMessageEntity(
                                id = it.id,
                                chatId = it.chatId,
                                senderId = it.senderId,
                                text = it.text,
                                type = it.type,
                                status = it.status,
                                createdAtMs = (it.createdAt ?: Timestamp(0, 0)).toDate().time,
                            )
                        }
                    )
                }
                list
            }
            .catch { error -> logAndRethrow(error, OperationType.LIST, "chats/$chatId/messages", userId) }

    suspend fun ensureChatExists(myProfile: PublicProfile, peerProfile: PublicProfile): Result<String> {
        val chatId = buildChatId(myProfile.userId, peerProfile.userId)
        val participants = listOf(myProfile.userId, peerProfile.userId).sorted()
        return try {
            val uid = requireUserId()
            val ref = db.collection("chats").document(chatId)
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(
                    mapOf(
                        "participants" to participants,
                        "participantNames" to mapOf(
                            myProfile.userId to myProfile.displayName,
                            peerProfile.userId to peerProfile.displayName,
                        ),
                        "participantUsernames" to mapOf(
                            myProfile.userId to myProfile.username,
                            peerProfile.userId to peerProfile.username,
                        ),
                        "participantPhotos" to mapOf(
                            myProfile.userId to myProfile.photoUrl,
                            peerProfile.userId to peerProfile.photoUrl,
                        ),
                        "lastMessageText" to "",
                        "lastMessageType" to "text",
                        "lastMessageSenderId" to uid,
                        "lastMessageAt" to FieldValue.serverTimestamp(),
                        "unreadCounts" to mapOf(myProfile.userId to 0, peerProfile.userId to 0),
                        "typing" to mapOf(myProfile.userId to false, peerProfile.userId to false),
                        "pinnedBy" to emptyList<String>(),
                        "archivedBy" to emptyList<String>(),
                        "mutedBy" to emptyList<String>(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "chats/$chatId")
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        chatId: String,
        recipientId: String,
        type: String = "text",
        text: String,
        mediaData: String? = null,
        fileName: String? = null,
        fileSizeBytes: Long? = null,
        mimeType: String? = null,
        replyToId: String? = null,
        replyToPreview: String? = null,
        replyToSender: String? = null,
        forwarded: Boolean = false,
    ): Result<Unit> {
        val cleanText = text.trim().take(4000)
        if (type == "text" && cleanText.isEmpty()) {
            return Result.failure(IllegalArgumentException("Message cannot be empty."))
        }
        return try {
            val uid = requireUserId()
            val participants = listOf(uid, recipientId).sorted()
            val msgId = "m_${UUID.randomUUID().toString().replace("-", "").take(20)}"
            val msgRef = db.collection("chats").document(chatId).collection("messages").document(msgId)
            val chatRef = db.collection("chats").document(chatId)

            val payload = mutableMapOf<String, Any>(
                "chatId" to chatId,
                "participants" to participants,
                "senderId" to uid,
                "recipientId" to recipientId,
                "type" to type,
                "text" to cleanText,
                "status" to "sent",
                "forwarded" to forwarded,
                "deletedForAll" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).apply {
                if (!mediaData.isNullOrBlank()) put("mediaData", mediaData.take(300000))
                if (!fileName.isNullOrBlank()) put("fileName", fileName.take(200))
                if (fileSizeBytes != null && fileSizeBytes >= 0L) put("fileSizeBytes", fileSizeBytes)
                if (!mimeType.isNullOrBlank()) put("mimeType", mimeType.take(100))
                if (!replyToId.isNullOrBlank()) put("replyToId", replyToId.take(128))
                if (!replyToPreview.isNullOrBlank()) put("replyToPreview", replyToPreview.take(240))
                if (!replyToSender.isNullOrBlank()) put("replyToSender", replyToSender.take(80))
            }

            val previewText = when (type) {
                "image" -> cleanText.ifBlank { "Photo" }
                "document" -> fileName?.let { "Document: $it" } ?: "Document"
                else -> cleanText
            }.take(300)

            val chatSnap = chatRef.get().await()
            val currentUnread = ((chatSnap.get("unreadCounts") as? Map<*, *>)?.get(recipientId) as? Number)?.toLong() ?: 0L

            val batch = db.batch()
            batch.set(msgRef, payload)
            batch.update(
                chatRef,
                mapOf(
                    "lastMessageText" to previewText,
                    "lastMessageType" to type,
                    "lastMessageSenderId" to uid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "unreadCounts.$recipientId" to (currentUnread + 1L),
                    "typing.$uid" to false,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "chats/$chatId/messages")
            Result.failure(e)
        }
    }

    suspend fun compressImageToBase64(context: Context, uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        try {
            val stream = context.contentResolver.openInputStream(uri)
                ?: return@withContext Result.failure(IllegalStateException("Unable to open image."))
            val original = stream.use { BitmapFactory.decodeStream(it) }
                ?: return@withContext Result.failure(IllegalStateException("Unsupported image format."))
            val maxDim = 640
            val scale = minOf(1f, maxDim.toFloat() / maxOf(original.width, original.height))
            val scaled = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    original,
                    (original.width * scale).toInt().coerceAtLeast(1),
                    (original.height * scale).toInt().coerceAtLeast(1),
                    true,
                )
            } else original
            var quality = 72
            val out = ByteArrayOutputStream()
            do {
                out.reset()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                quality -= 12
            } while (out.size() > 180_000 && quality >= 24)
            if (scaled != original) scaled.recycle()
            original.recycle()
            val encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            Result.success("data:image/jpeg;base64,$encoded")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun markChatRead(chatId: String, messages: List<ChatMessage>, sendReadReceipt: Boolean): Result<Unit> = try {
        val uid = requireUserId()
        val batch = db.batch()
        batch.update(
            db.collection("chats").document(chatId),
            mapOf(
                "unreadCounts.$uid" to 0L,
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        )
        if (sendReadReceipt) {
            messages.filter { it.recipientId == uid && it.status != "read" }.take(40).forEach { msg ->
                batch.update(
                    db.collection("chats").document(chatId).collection("messages").document(msg.id),
                    mapOf(
                        "status" to "read",
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
        }
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId")
        Result.failure(e)
    }

    suspend fun setTyping(chatId: String, typing: Boolean) {
        val uid = auth.currentUser?.uid ?: return
        runCatching {
            db.collection("chats").document(chatId).update(
                mapOf(
                    "typing.$uid" to typing,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        }
    }

    suspend fun deleteMessageForAll(chatId: String, messageId: String): Result<Unit> = try {
        requireUserId()
        db.collection("chats").document(chatId).collection("messages").document(messageId).update(
            mapOf(
                "text" to "This message was deleted",
                "deletedForAll" to true,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/messages/$messageId")
        Result.failure(e)
    }

    suspend fun toggleChatFlag(chatId: String, fieldName: String, currentlyOn: Boolean): Result<Unit> = try {
        val uid = requireUserId()
        val update = if (currentlyOn) FieldValue.arrayRemove(uid) else FieldValue.arrayUnion(uid)
        db.collection("chats").document(chatId).update(
            mapOf(
                fieldName to update,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId")
        Result.failure(e)
    }

    suspend fun clearChatHistory(chatId: String): Result<Unit> = try {
        val uid = requireUserId()
        val snap = db.collection("chats").document(chatId).collection("messages")
            .whereArrayContains("participants", uid)
            .limit(100)
            .get()
            .await()
        val batch = db.batch()
        snap.documents.forEach { batch.delete(it.reference) }
        batch.update(
            db.collection("chats").document(chatId),
            mapOf(
                "lastMessageText" to "",
                "lastMessageType" to "text",
                "unreadCounts.$uid" to 0L,
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        )
        batch.commit().await()
        cacheDao.clearChatMessages(chatId)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "chats/$chatId/messages")
        Result.failure(e)
    }

    // ---------------- Call Logs & WebRTC Signaling ----------------

    fun observeCallLogs(userId: String): Flow<List<CallLogEntry>> =
        db.collection("users").document(userId).collection("call_logs")
            .snapshots()
            .map { snap ->
                snap.toObjects(CallLogEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { (it.createdAt ?: Timestamp(0, 0)).toDate().time }
            }
            .catch { error -> logAndRethrow(error, OperationType.LIST, "users/$userId/call_logs", userId) }

    suspend fun recordCallLog(
        peerUid: String,
        peerName: String,
        peerUsername: String,
        peerPhotoUrl: String,
        callType: String,
        direction: String,
        status: String,
        durationSec: Int,
    ): Result<Unit> = try {
        val uid = requireUserId()
        val id = "cl_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val payload = mutableMapOf<String, Any>(
            "peerUid" to peerUid,
            "peerName" to peerName.ifBlank { "Nexora User" }.take(80),
            "peerUsername" to peerUsername.take(30),
            "callType" to callType,
            "direction" to direction,
            "status" to status,
            "durationSec" to durationSec.coerceIn(0, 86400),
            "createdAt" to FieldValue.serverTimestamp(),
        ).apply {
            if (peerPhotoUrl.isNotBlank()) put("peerPhotoUrl", peerPhotoUrl.take(1000))
        }
        db.collection("users").document(uid).collection("call_logs").document(id).set(payload).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "users/${auth.currentUser?.uid}/call_logs")
        Result.failure(e)
    }

    suspend fun deleteCallLog(logId: String): Result<Unit> = try {
        val uid = requireUserId()
        db.collection("users").document(uid).collection("call_logs").document(logId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "users/${auth.currentUser?.uid}/call_logs/$logId")
        Result.failure(e)
    }

    fun observeIncomingCalls(userId: String): Flow<List<CallSession>> =
        db.collection("calls")
            .whereArrayContains("participants", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(CallSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .filter { it.calleeId == userId && it.status == "ringing" }
                    .sortedByDescending { (it.createdAt ?: Timestamp(0, 0)).toDate().time }
            }
            .catch { error -> logAndRethrow(error, OperationType.LIST, "calls", userId) }

    fun observeCallSession(callId: String, userId: String): Flow<CallSession?> =
        db.collection("calls").document(callId)
            .snapshots()
            .map { snap -> snap.toObject(CallSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error -> logAndRethrow(error, OperationType.GET, "calls/$callId", userId) }

    fun observeIceCandidates(callId: String, userId: String): Flow<List<IceCandidateDoc>> =
        db.collection("calls").document(callId).collection("candidates")
            .whereArrayContains("participants", userId)
            .snapshots()
            .map { snap -> snap.toObjects(IceCandidateDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error -> logAndRethrow(error, OperationType.LIST, "calls/$callId/candidates", userId) }

    suspend fun createCallSession(
        callId: String,
        caller: PublicProfile,
        callee: PublicProfile,
        callType: String,
        offerSdp: String,
        offerType: String,
    ): Result<Unit> = try {
        requireUserId()
        val payload = mutableMapOf<String, Any>(
            "callerId" to caller.userId,
            "callerName" to caller.displayName.take(80),
            "callerUsername" to caller.username.take(30),
            "calleeId" to callee.userId,
            "calleeName" to callee.displayName.take(80),
            "calleeUsername" to callee.username.take(30),
            "participants" to listOf(caller.userId, callee.userId).sorted(),
            "callType" to callType,
            "status" to "ringing",
            "offerSdp" to offerSdp.take(32000),
            "offerType" to offerType.take(20),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        ).apply {
            if (caller.photoUrl.isNotBlank()) put("callerPhotoUrl", caller.photoUrl.take(1000))
            if (callee.photoUrl.isNotBlank()) put("calleePhotoUrl", callee.photoUrl.take(1000))
        }
        db.collection("calls").document(callId).set(payload).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "calls/$callId")
        Result.failure(e)
    }

    suspend fun answerCallSession(callId: String, answerSdp: String, answerType: String): Result<Unit> = try {
        requireUserId()
        db.collection("calls").document(callId).update(
            mapOf(
                "status" to "accepted",
                "answerSdp" to answerSdp.take(32000),
                "answerType" to answerType.take(20),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "calls/$callId")
        Result.failure(e)
    }

    suspend fun updateCallStatus(callId: String, status: String): Result<Unit> = try {
        requireUserId()
        db.collection("calls").document(callId).update(
            mapOf(
                "status" to status,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "calls/$callId")
        Result.failure(e)
    }

    suspend fun sendIceCandidate(
        callId: String,
        participants: List<String>,
        sdpMid: String,
        sdpMLineIndex: Int,
        candidate: String,
    ): Result<Unit> = try {
        val uid = requireUserId()
        val cid = "c_${UUID.randomUUID().toString().replace("-", "").take(18)}"
        db.collection("calls").document(callId).collection("candidates").document(cid)
            .set(
                mapOf(
                    "senderId" to uid,
                    "participants" to participants.sorted(),
                    "sdpMid" to sdpMid.ifBlank { "0" }.take(64),
                    "sdpMLineIndex" to sdpMLineIndex.coerceIn(0, 32),
                    "candidate" to candidate.take(2048),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "calls/$callId/candidates")
        Result.failure(e)
    }

    // ---------------- Local Cache & Storage ----------------

    val cachedChatCount: Flow<Int> = cacheDao.observeChatCount()
    val cachedMessageCount: Flow<Int> = cacheDao.observeMessageCount()

    suspend fun clearLocalCache() {
        cacheDao.clearMessages()
        cacheDao.clearChats()
    }

    private fun logAndRethrow(error: Throwable, op: OperationType, path: String, uid: String): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
        throw error
    }
}
