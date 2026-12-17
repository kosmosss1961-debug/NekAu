package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AyuArchiveDao {

    @Query("SELECT * FROM saved_messages WHERE chatId = :chatId ORDER BY timestampSeconds DESC, messageId DESC")
    fun observeMessagesForChat(chatId: Long): Flow<List<SavedMessageEntity>>

    @Query("SELECT * FROM saved_messages WHERE isDeleted = 1 ORDER BY deletedAtMillis DESC")
    fun observeDeletedMessages(): Flow<List<SavedMessageEntity>>

    @Query("SELECT COUNT(*) FROM saved_messages WHERE isDeleted = 1")
    fun observeDeletedCount(): Flow<Int>

    @Query("SELECT * FROM saved_messages WHERE compositeKey = :compositeKey LIMIT 1")
    suspend fun getMessageByKey(compositeKey: String): SavedMessageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessage(entity: SavedMessageEntity)

    @Query("UPDATE saved_messages SET isDeleted = 1, deletedAtMillis = :deletedAtMillis WHERE chatId = :chatId AND messageId = :messageId")
    suspend fun markMessageDeleted(chatId: Long, messageId: Long, deletedAtMillis: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEditHistory(entry: MessageEditHistoryEntity)

    @Query("SELECT * FROM message_edit_history WHERE chatId = :chatId AND messageId = :messageId ORDER BY editedAtMillis DESC")
    fun observeEditHistory(chatId: Long, messageId: Long): Flow<List<MessageEditHistoryEntity>>

    @Query("SELECT * FROM message_edit_history WHERE chatId = :chatId ORDER BY editedAtMillis DESC")
    fun observeChatEditHistory(chatId: Long): Flow<List<MessageEditHistoryEntity>>

    @Query("DELETE FROM saved_messages WHERE isDeleted = 1")
    suspend fun clearDeletedMessages()
}
