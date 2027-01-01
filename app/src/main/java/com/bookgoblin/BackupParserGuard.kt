package com.bookgoblin

import com.goblinengine.security.JsonGuard
import com.goblinengine.security.JsonLimits
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

/** Validate external backup syntax and resource budgets before allocating an org.json tree. */
internal object BackupParserGuard {
    private const val MAX_BYTES = 50 * 1024 * 1024
    private val limits = JsonLimits(maxChars = MAX_BYTES, maxTokens = 4_000_000,
        maxStringChars = 10 * 1024 * 1024, maxNameChars = 4096)

    fun parse(bytes: ByteArray): JSONObject {
        require(bytes.size in 1..MAX_BYTES) { "Invalid backup size." }
        return try {
            val text = Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes)).toString().removePrefix("\uFEFF")
            JsonGuard.inspect(text, limits)
            JSONObject(text)
        } catch (_: Exception) {
            throw IllegalArgumentException("Invalid or oversized backup JSON.")
        }
    }
}
