package com.example.data.telegram

/** Pure validation helpers kept separate from TDLib so they can be unit tested. */
object TelegramInput {
    const val API_HASH_PLACEHOLDER = "YOUR_TELEGRAM_API_HASH"
    const val SERVER_ERROR_MESSAGE =
        "Telegram временно не может обработать запрос. Попробуйте позже или проверьте подключение."

    fun normalizePhoneNumber(raw: String): String? {
        val clean = raw.trim().replace(Regex("[\\s()\\-]+"), "")
        if (clean.isEmpty()) return null
        if (!clean.startsWith("+")) return null
        val digits = clean.drop(1)
        // E.164 numbers contain at most 15 digits. Keep a small minimum so a
        // malformed value such as "+" or "+1" is not sent to TDLib.
        if (digits.length !in 2..15 || digits.any { it !in '0'..'9' }) return null
        return clean
    }

    fun isValidApiId(apiId: Int): Boolean = apiId > 0

    fun isValidApiHash(apiHash: String): Boolean {
        val value = apiHash.trim()
        return value.isNotEmpty() && !value.equals(API_HASH_PLACEHOLDER, ignoreCase = true)
    }

    fun errorMessage(code: Int, serverMessage: String): String {
        // TDLib schema: for error code 406 the server message must not be
        // processed or displayed. Other errors remain useful to the user.
        if (code == 406) return SERVER_ERROR_MESSAGE
        return serverMessage.ifBlank { "Telegram вернул неизвестную ошибку. Попробуйте позже." }
    }
}
