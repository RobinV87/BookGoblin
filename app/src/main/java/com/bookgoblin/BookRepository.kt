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

internal class BookRepository(context: android.content.Context, private val preferences: SharedPreferences) {
    private val database = androidx.room.Room.databaseBuilder(context.applicationContext, BookDatabase::class.java, "bookgoblin.db").build()
    private val dao = database.library()

    fun load(): List<Book> = kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) {
        dao.initialize(preferences.getString("books", "[]") ?: "[]")
        dao.load()
    }

    fun save(books: List<Book>) {
        kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) { dao.replace(books) }
    }

    fun close() = database.close()
}
