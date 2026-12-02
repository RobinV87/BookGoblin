package com.bookgoblin

import android.content.SharedPreferences
import org.json.JSONArray

internal object BookCodec {
    fun decode(raw: String): List<Book> {
        val array = JSONArray(raw)
        return List(array.length()) { Book.read(array.getJSONObject(it)) }.also { validate(it) }
    }

    fun validate(books: List<Book>) {
        val ids = HashSet<String>()
        books.forEach { require(it.id.isNotBlank() && ids.add(it.id) && it.title.isNotBlank()) { "Invalid or duplicate book record." } }
    }
    fun encode(books: List<Book>): String {
        validate(books)
        return JSONArray().apply { books.forEach { put(it.json()) } }.toString()
    }
}

internal class BookRepository(private val preferences: SharedPreferences) {
    fun load(): List<Book> = BookCodec.decode(preferences.getString("books", "[]") ?: "[]")

    fun previous(): List<Book>? = preferences.getString("books_previous", null)?.let(BookCodec::decode)

    fun save(books: List<Book>) {
        val encoded = BookCodec.encode(books)
        val old = preferences.getString("books", null)
        val edit = preferences.edit().putString("books", encoded)
        if (old != null && old != encoded && runCatching { BookCodec.decode(old) }.isSuccess) edit.putString("books_previous", old)
        check(edit.commit()) {
            "Could not save library"
        }
    }
}
