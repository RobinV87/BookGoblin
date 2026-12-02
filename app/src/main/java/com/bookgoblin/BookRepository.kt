package com.bookgoblin

import android.content.SharedPreferences
import org.json.JSONArray

internal object BookCodec {
    fun decode(raw: String): List<Book> {
        val array = JSONArray(raw)
        return List(array.length()) { Book.read(array.getJSONObject(it)) }
    }

    fun encode(books: List<Book>): String =
        JSONArray().apply { books.forEach { put(it.json()) } }.toString()
}

internal class BookRepository(private val preferences: SharedPreferences) {
    fun load(): List<Book> = BookCodec.decode(preferences.getString("books", "[]") ?: "[]")

    fun save(books: List<Book>) {
        check(preferences.edit().putString("books", BookCodec.encode(books)).commit()) {
            "Could not save library"
        }
    }
}
