package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AyuArchiveRepository
import com.example.data.local.NekoAyuDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [19])
class AyuArchiveTest {

    private lateinit var db: NekoAyuDatabase
    private lateinit var repo: AyuArchiveRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, NekoAyuDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = AyuArchiveRepository(db.ayuArchiveDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `anti delete keeps message and marks deleted`() = runBlocking {
        repo.cacheIncomingOrLoadedMessage(
            chatId = 100L,
            messageId = 1L,
            senderId = 42L,
            senderName = "Алиса",
            textContent = "Секретное сообщение",
            mediaType = "TEXT",
            timestampSeconds = 1700000000,
            isOutgoing = false,
            replyToMessageId = null
        )

        repo.markMessagesDeleted(chatId = 100L, messageIds = longArrayOf(1L))

        val deleted = repo.observeDeletedMessages().first()
        assertEquals(1, deleted.size)
        assertTrue(deleted.first().isDeleted)
        assertEquals("Секретное сообщение", deleted.first().textContent)
    }

    @Test
    fun `edit history preserves previous text versions`() = runBlocking {
        repo.cacheIncomingOrLoadedMessage(
            chatId = 200L,
            messageId = 10L,
            senderId = 99L,
            senderName = "Борис",
            textContent = "Первая версия",
            mediaType = "TEXT",
            timestampSeconds = 1700000100,
            isOutgoing = false,
            replyToMessageId = null
        )

        repo.recordMessageEdited(
            chatId = 200L,
            messageId = 10L,
            newText = "Исправленная версия",
            mediaType = "TEXT",
            saveHistory = true
        )

        val messages = repo.observeMessagesForChat(200L).first()
        assertEquals("Исправленная версия", messages.first().textContent)
        assertEquals(1, messages.first().editCount)

        val history = repo.observeEditHistory(200L, 10L).first()
        assertEquals(1, history.size)
        assertEquals("Первая версия", history.first().previousText)
    }

    @Test
    fun `duplicate content update does not create a fake edit`() = runBlocking {
        repo.cacheIncomingOrLoadedMessage(
            chatId = 300L,
            messageId = 20L,
            senderId = 99L,
            senderName = "Борис",
            textContent = "Без изменений",
            mediaType = "TEXT",
            timestampSeconds = 1700000200,
            isOutgoing = false,
            replyToMessageId = null
        )

        repo.recordMessageEdited(300L, 20L, "Без изменений", "TEXT", saveHistory = true)

        val message = repo.observeMessagesForChat(300L).first().single()
        assertEquals(0, message.editCount)
        assertTrue(repo.observeEditHistory(300L, 20L).first().isEmpty())
    }
}
