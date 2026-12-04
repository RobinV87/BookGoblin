package com.bookgoblin

import android.content.SharedPreferences
import android.content.Context
import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import org.json.JSONObject
import org.json.JSONArray

internal object BookCodec {
    fun decode(raw: String): List<Book> {
        val array = JSONArray(raw)
        return List(array.length()) { Book.read(array.getJSONObject(it)) }
    }

    fun encode(books: List<Book>): String =
        JSONArray().apply { books.forEach { put(it.json()) } }.toString()
}

internal class BookRepository(context: Context, private val preferences: SharedPreferences) {
    private val database = openBookDatabase(context)

    private fun replace(db: SQLiteDatabase, raw: JSONArray) {
        db.delete("books", null, null)
        for (i in 0 until raw.length()) {
            val item = raw.getJSONObject(i)
            val id = item.getString("id")
            require(id.isNotBlank())
            db.insertOrThrow("books", null, ContentValues().apply {
                put("id", id)
                put("position", i)
                put("payload", item.toString())
            })
        }
    }

    private fun read(db: SQLiteDatabase): JSONArray = JSONArray().apply {
        db.query("books", arrayOf("payload"), null, null, null, null, "position ASC").use { cursor ->
            while (cursor.moveToNext()) put(JSONObject(cursor.getString(0)))
        }
    }

    private fun migrate(db: SQLiteDatabase) {
        val migrated = db.query("storage_meta", arrayOf("value"), "key = ?", arrayOf("legacy_import"), null, null, null).use { it.moveToFirst() }
            if (!migrated) {
                val raw = JSONArray(preferences.getString("books", "[]") ?: error("Missing legacy library"))
                val expected = BookCodec.decode(raw.toString())
                replace(db, raw)
                check(BookCodec.decode(read(db).toString()) == expected) { "Legacy migration verification failed" }
                db.insertOrThrow("storage_meta", null, ContentValues().apply {
                    put("key", "legacy_import")
                    put("value", "1")
                })
            }
    }

    @Synchronized fun exportDatabaseSnapshot(destination: java.io.File) {
        database.transaction { db -> migrate(db) }
        database.exportSnapshot(destination)
    }

    @Synchronized fun load(): List<Book> = database.transaction { db ->
        migrate(db)
        BookCodec.decode(read(db).toString())
    }

    @Synchronized fun save(books: List<Book>) {
        database.transaction { db ->
            migrate(db)
            replace(db, JSONArray(BookCodec.encode(books)))
            check(BookCodec.decode(read(db).toString()) == books) { "Library verification failed" }
        }
    }
}

internal fun createBookSchema(db: SQLiteDatabase) {
    db.execSQL("CREATE TABLE books (id TEXT PRIMARY KEY NOT NULL, position INTEGER NOT NULL, payload TEXT NOT NULL)")
    db.execSQL("CREATE TABLE storage_meta (key TEXT PRIMARY KEY NOT NULL, value TEXT NOT NULL)")
}
internal interface BookDatabase {
    fun exportSnapshot(destination: java.io.File) { error("Database snapshots require the engine pilot") }
    fun <T> transaction(block: (SQLiteDatabase) -> T): T
}
