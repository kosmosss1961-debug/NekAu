package com.example

import com.example.data.telegram.PhotoFileUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException

class PhotoFileUtilsTest {
    @Test
    fun `copyWithLimit copies the complete stream`() {
        val input = ByteArrayInputStream(byteArrayOf(1, 2, 3, 4, 5))
        val output = ByteArrayOutputStream()

        val copied = PhotoFileUtils.copyWithLimit(input, output, maxBytes = 5)

        assertEquals(5L, copied)
        assertEquals(5, output.size())
    }

    @Test
    fun `copyWithLimit rejects oversized input before writing it all`() {
        val input = ByteArrayInputStream(ByteArray(1024 * 1024) { 1 })
        val output = ByteArrayOutputStream()

        val error = runCatching {
            PhotoFileUtils.copyWithLimit(input, output, maxBytes = 1024)
        }.exceptionOrNull()

        assertTrue(error is IOException)
        assertTrue(output.size() <= 1024)
    }
}
