package com.bookgoblin

import androidx.room.*
import org.json.JSONArray
import org.json.JSONObject

@Entity(tableName = "books", indices = [Index("title"), Index("author"), Index("wanted"), Index("isbn")])
internal data class BookRow(@PrimaryKey val id: String, val position: Int, val title: String, val author: String, val wanted: Boolean, val isbn: String, val payload: String)

@Entity(tableName = "reading_entries", primaryKeys = ["bookId", "position"],
    foreignKeys = [ForeignKey(entity = BookRow::class, parentColumns = ["id"], childColumns = ["bookId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("date")])
internal data class ReadingRow(val bookId: String, val position: Int, val date: String, val amount: Int, val unit: String)

@Entity(tableName = "journal_notes", primaryKeys = ["bookId", "position"],
    foreignKeys = [ForeignKey(entity = BookRow::class, parentColumns = ["id"], childColumns = ["bookId"], onDelete = ForeignKey.CASCADE)])
internal data class JournalRow(val bookId: String, val position: Int, val payload: String)

@Entity(tableName = "library_state")
internal data class LibraryState(@PrimaryKey val id: Int = 1)

@Dao
internal interface LibraryDao {
    @Query("SELECT * FROM library_state WHERE id = 1") suspend fun state(): LibraryState?
    @Insert suspend fun markInitialized(state: LibraryState)
    @Query("SELECT * FROM books ORDER BY position") suspend fun books(): List<BookRow>
    @Query("SELECT * FROM reading_entries ORDER BY position") suspend fun history(): List<ReadingRow>
    @Query("SELECT * FROM journal_notes ORDER BY position") suspend fun notes(): List<JournalRow>
    @Insert suspend fun insertBooks(rows: List<BookRow>)
    @Insert suspend fun insertHistory(rows: List<ReadingRow>)
    @Insert suspend fun insertNotes(rows: List<JournalRow>)
    @Query("DELETE FROM books") suspend fun clearBooks()

    @Transaction
    suspend fun initialize(raw: String) {
        if (state() != null) return
        replace(BookCodec.decode(raw))
        markInitialized(LibraryState())
    }

    @Transaction
    suspend fun replace(books: List<Book>) {
        require(books.map { it.id }.distinct().size == books.size) { "Duplicate book IDs" }
        clearBooks()
        insertBooks(books.mapIndexed { i, book ->
            val json = book.json().apply { remove("history"); remove("journal") }
            BookRow(book.id, i, book.title, book.author, book.wanted, book.isbn, json.toString())
        })
        insertHistory(books.flatMap { book -> book.history.mapIndexed { i, entry ->
            ReadingRow(book.id, i, entry.date, entry.amount, entry.unit)
        } })
        insertNotes(books.flatMap { book -> book.journal.mapIndexed { i, note ->
            JournalRow(book.id, i, note.json().toString())
        } })
    }

    @Transaction
    suspend fun load(): List<Book> {
        val history = history().groupBy { it.bookId }
        val notes = notes().groupBy { it.bookId }
        return books().map { row ->
            val json = JSONObject(row.payload)
            json.put("history", JSONArray().apply {
                history[row.id].orEmpty().forEach { put(ReadingEntry(it.date, it.amount, it.unit).json()) }
            })
            json.put("journal", JSONArray().apply {
                notes[row.id].orEmpty().forEach { put(JSONObject(it.payload)) }
            })
            Book.read(json)
        }
    }
}

@Database(entities = [BookRow::class, ReadingRow::class, JournalRow::class, LibraryState::class], version = 1, exportSchema = true)
internal abstract class BookDatabase : RoomDatabase() {
    abstract fun library(): LibraryDao
}
