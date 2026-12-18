package com.example

import com.example.data.telegram.TelegramInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TelegramInputTest {
    @Test
    fun `phone number is normalized without changing country code`() {
        assertEquals("+79991234567", TelegramInput.normalizePhoneNumber(" +7 (999) 123-45-67 "))
        assertEquals("+14155552671", TelegramInput.normalizePhoneNumber("+1 415 555 2671"))
    }

    @Test
    fun `empty and malformed phone numbers are rejected`() {
        assertNull(TelegramInput.normalizePhoneNumber(""))
        assertNull(TelegramInput.normalizePhoneNumber("   "))
        assertNull(TelegramInput.normalizePhoneNumber("79991234567"))
        assertNull(TelegramInput.normalizePhoneNumber("+"))
        assertNull(TelegramInput.normalizePhoneNumber("+1"))
        assertNull(TelegramInput.normalizePhoneNumber("+7999abc"))
        assertNull(TelegramInput.normalizePhoneNumber("+7999١"))
        assertNull(TelegramInput.normalizePhoneNumber("+1234567890123456"))
    }

    @Test
    fun `api credentials reject placeholders and invalid ids`() {
        assertFalse(TelegramInput.isValidApiId(0))
        assertFalse(TelegramInput.isValidApiId(-1))
        assertTrue(TelegramInput.isValidApiId(12345))
        assertFalse(TelegramInput.isValidApiHash(""))
        assertFalse(TelegramInput.isValidApiHash("  "))
        assertFalse(TelegramInput.isValidApiHash(TelegramInput.API_HASH_PLACEHOLDER))
        assertFalse(TelegramInput.isValidApiHash(TelegramInput.API_HASH_PLACEHOLDER.lowercase()))
        assertTrue(TelegramInput.isValidApiHash("new-api-hash"))
    }

    @Test
    fun `tdlib error 406 never exposes server message`() {
        assertEquals(
            TelegramInput.SERVER_ERROR_MESSAGE,
            TelegramInput.errorMessage(406, "sensitive server detail")
        )
        assertEquals("invalid phone number", TelegramInput.errorMessage(400, "invalid phone number"))
        assertEquals(
            "Telegram вернул неизвестную ошибку. Попробуйте позже.",
            TelegramInput.errorMessage(400, "")
        )
    }
}
