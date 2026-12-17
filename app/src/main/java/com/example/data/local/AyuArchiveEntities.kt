package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "saved_messages",
    indices = [Index(value = ["chatId", "timestampSeconds"])]
)
data class SavedMessageEntity(
    @PrimaryKey val compositeKey: String,
    val chatId: Long,
    val messageId: Long,
    val senderId: Long,
    val senderName: String,
    val textContent: String,
    val mediaType: String,
    val timestampSeconds: Int,
    val isOutgoing: Boolean,
    val isDeleted: Boolean = false,
    val deletedAtMillis: Long? = null,
    val editCount: Int = 0,
    val lastEditedAtMillis: Long? = null,
    val replyToMessageId: Long? = null
)

@Entity(
    tableName = "message_edit_history",
    indices = [Index(value = ["chatId", "messageId"])]
)
data class MessageEditHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val chatId: Long,
    val messageId: Long,
    val previousText: String,
    val editedAtMillis: Long
)
