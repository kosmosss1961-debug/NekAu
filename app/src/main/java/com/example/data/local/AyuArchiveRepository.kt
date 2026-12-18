package com.example.data.local

import kotlinx.coroutines.flow.Flow

class AyuArchiveRepository(private val dao: AyuArchiveDao) {

    fun observeMessagesForChat(chatId: Long): Flow<List<SavedMessageEntity>> =
        dao.observeMessagesForChat(chatId)

    fun observeDeletedMessages(): Flow<List<SavedMessageEntity>> =
        dao.observeDeletedMessages()

    fun observeDeletedCount(): Flow<Int> = dao.observeDeletedCount()

    fun observeChatEditHistory(chatId: Long): Flow<List<MessageEditHistoryEntity>> =
        dao.observeChatEditHistory(chatId)

    fun observeEditHistory(chatId: Long, messageId: Long): Flow<List<MessageEditHistoryEntity>> =
        dao.observeEditHistory(chatId, messageId)

    suspend fun cacheIncomingOrLoadedMessage(
        chatId: Long,
        messageId: Long,
        senderId: Long,
        senderName: String,
        textContent: String,
        mediaType: String,
        timestampSeconds: Int,
        isOutgoing: Boolean,
        replyToMessageId: Long?
    ) {
        val key = compositeKey(chatId, messageId)
        val existing = dao.getMessageByKey(key)
        if (existing == null) {
            dao.upsertMessage(
                SavedMessageEntity(
                    compositeKey = key,
                    chatId = chatId,
                    messageId = messageId,
                    senderId = senderId,
                    senderName = senderName,
                    textContent = textContent,
                    mediaType = mediaType,
                    timestampSeconds = timestampSeconds,
                    isOutgoing = isOutgoing,
                    isDeleted = false,
                    replyToMessageId = replyToMessageId
                )
            )
        } else if (!existing.isDeleted && existing.textContent != textContent && textContent.isNotBlank()) {
            dao.upsertMessage(
                existing.copy(
                    senderName = senderName.ifBlank { existing.senderName },
                    textContent = textContent,
                    mediaType = mediaType
                )
            )
        }
    }

    suspend fun recordMessageEdited(
        chatId: Long,
        messageId: Long,
        newText: String,
        mediaType: String,
        saveHistory: Boolean
    ) {
        val key = compositeKey(chatId, messageId)
        val existing = dao.getMessageByKey(key)
        val now = System.currentTimeMillis()
        if (existing != null) {
            if (existing.textContent == newText && existing.mediaType == mediaType) return
            if (saveHistory && existing.textContent.isNotBlank() && existing.textContent != newText) {
                dao.insertEditHistory(
                    MessageEditHistoryEntity(
                        chatId = chatId,
                        messageId = messageId,
                        previousText = existing.textContent,
                        editedAtMillis = now
                    )
                )
            }
            dao.upsertMessage(
                existing.copy(
                    textContent = newText,
                    mediaType = mediaType,
                    editCount = existing.editCount + 1,
                    lastEditedAtMillis = now
                )
            )
        }
    }

    suspend fun markMessagesDeleted(chatId: Long, messageIds: LongArray) {
        val now = System.currentTimeMillis()
        for (msgId in messageIds) {
            dao.markMessageDeleted(chatId = chatId, messageId = msgId, deletedAtMillis = now)
        }
    }

    suspend fun clearDeletedArchive() {
        dao.clearDeletedMessages()
    }

    companion object {
        fun compositeKey(chatId: Long, messageId: Long): String = "${chatId}_${messageId}"
    }
}
