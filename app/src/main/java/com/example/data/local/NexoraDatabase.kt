package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "cached_messages")
data class CachedMessageEntity(
    @PrimaryKey val id: String,
    val chatId: String,
    val senderId: String,
    val text: String,
    val type: String,
    val status: String,
    val createdAtMs: Long,
)

@Entity(tableName = "cached_chats")
data class CachedChatEntity(
    @PrimaryKey val chatId: String,
    val peerName: String,
    val lastMessageText: String,
    val lastMessageAtMs: Long,
    val unreadCount: Int,
)

@Dao
interface CacheDao {
    @Query("SELECT * FROM cached_chats ORDER BY lastMessageAtMs DESC")
    fun observeChats(): Flow<List<CachedChatEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChats(chats: List<CachedChatEntity>)

    @Query("SELECT * FROM cached_messages WHERE chatId = :chatId ORDER BY createdAtMs ASC")
    fun observeMessages(chatId: String): Flow<List<CachedMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessages(messages: List<CachedMessageEntity>)

    @Query("SELECT COUNT(*) FROM cached_messages")
    fun observeMessageCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM cached_chats")
    fun observeChatCount(): Flow<Int>

    @Query("DELETE FROM cached_messages")
    suspend fun clearMessages()

    @Query("DELETE FROM cached_chats")
    suspend fun clearChats()

    @Query("DELETE FROM cached_messages WHERE chatId = :chatId")
    suspend fun clearChatMessages(chatId: String)
}

@Database(
    entities = [CachedMessageEntity::class, CachedChatEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class NexoraDatabase : RoomDatabase() {
    abstract fun cacheDao(): CacheDao

    companion object {
        @Volatile
        private var instance: NexoraDatabase? = null

        fun getInstance(context: Context): NexoraDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    NexoraDatabase::class.java,
                    "nexora_cache.db",
                ).fallbackToDestructiveMigration(true).build().also { instance = it }
            }
    }
}
