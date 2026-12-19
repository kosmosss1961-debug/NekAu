package com.example.data.telegram

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/** Stream-copy helpers kept small and testable on the API-19 runtime. */
internal object PhotoFileUtils {
    const val MAX_PHOTO_BYTES: Long = 20L * 1024L * 1024L
    private const val BUFFER_SIZE = 16 * 1024

    @Throws(IOException::class)
    fun copyWithLimit(
        input: InputStream,
        output: OutputStream,
        maxBytes: Long = MAX_PHOTO_BYTES
    ): Long {
        require(maxBytes >= 0L) { "maxBytes must not be negative" }
        val buffer = ByteArray(BUFFER_SIZE)
        var total = 0L
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            if (count == 0) continue
            total += count
            if (total > maxBytes) {
                throw IOException("Фотография превышает лимит ${maxBytes / (1024 * 1024)} МБ")
            }
            output.write(buffer, 0, count)
        }
        output.flush()
        return total
    }
}
