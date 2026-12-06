package com.bookgoblin

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

internal fun hoardMatches(book: Book, query: String, format: String): Boolean {
    val matches = query.isBlank() || listOf(book.title, book.author, book.series, book.genre).any { it.contains(query.trim(), true) }
    return matches && when (format) {
        "Physical" -> book.ownedFormats.any { it in setOf("Paperback", "Hardcover", "Physical (other)") }
        "Digital" -> book.ownedFormats.any { it in setOf("EPUB", "PDF", "Kindle", "Audiobook", "Other digital") }
        else -> true
    }
}

internal fun hoardPrefix(books: List<Book>): LongArray {
    val sums = LongArray(books.size + 1)
    books.forEachIndexed { index, book -> sums[index + 1] = sums[index] + book.appraisalCents }
    return sums
}

internal object HoardHistory {
    private fun prefs(context: Context) = context.getSharedPreferences("hoard_history_v1", Context.MODE_PRIVATE)
    fun read(context: Context): List<JSONObject> = runCatching {
        val array = JSONArray(prefs(context).getString("entries", "[]"))
        (0 until array.length()).mapNotNull { array.optJSONObject(it) }
    }.getOrDefault(emptyList())

    fun record(context: Context, total: Long, priced: Int, selected: Int, wholeLibrary: Boolean) {
        val entry = JSONObject().put("time", System.currentTimeMillis()).put("total", total)
            .put("priced", priced).put("selected", selected).put("wholeLibrary", wholeLibrary)
        val entries = (listOf(entry) + read(context)).take(100)
        prefs(context).edit().putString("entries", JSONArray(entries).toString()).apply()
    }

    fun clear(context: Context) { prefs(context).edit().remove("entries").apply() }
}
