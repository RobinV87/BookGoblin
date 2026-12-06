package com.bookgoblin

import kotlin.math.roundToInt
import java.util.Locale

internal data class ImportPreview(val source: String, val books: List<Book>, val duplicates: Int, val invalid: Int)

internal object LibraryCsv {
    // Strict CSV quoting, escaped quotes, CRLF and multiline cells.
    fun rows(input: String): List<List<String>> {
        val result = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val field = StringBuilder()
        var quoted = false
        var closed = false
        var i = 0
        fun cell() { row.add(field.toString()); field.clear(); closed = false }
        fun line() { cell(); if (row.any { it.isNotBlank() }) result.add(row); row = mutableListOf() }
        val s = input.removePrefix("\uFEFF")
        while (i < s.length) {
            val c = s[i++]
            if (quoted) {
                if (c == '"') {
                    if (i < s.length && s[i] == '"') { field.append('"'); i++ }
                    else { quoted = false; closed = true }
                } else field.append(c)
            } else when (c) {
                ',' -> cell()
                '\r', '\n' -> { if (c == '\r' && i < s.length && s[i] == '\n') i++; line() }
                '"' -> { require(field.isEmpty() && !closed) { "Invalid CSV quoting." }; quoted = true }
                else -> { require(!closed) { "Unexpected text after quoted field." }; field.append(c) }
            }
        }
        require(!quoted) { "Unclosed CSV quote." }
        if (field.isNotEmpty() || row.isNotEmpty() || closed) line()
        return result
    }

    private fun key(value: String) = value.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")
    private fun isbn(value: String): String? {
        val clean = value.trim().removePrefix("=").trim('"')
        val valid = validIsbn(clean) ?: return null
        if (valid.length != 10) return valid
        val base = "978" + valid.take(9)
        val digit = (10 - base.mapIndexed { i, c -> c.digitToInt() * if (i % 2 == 0) 1 else 3 }.sum() % 10) % 10
        return base + digit
    }
    fun preview(input: String, existing: List<Book>): ImportPreview {
        val rows = rows(input)
        require(rows.isNotEmpty()) { "CSV is empty." }
        val headers = rows.first().map(::key)
        require(headers.distinct().size == headers.size) { "Duplicate CSV headers." }
        val story = "read status" in headers
        require("title" in headers && (story || "exclusive shelf" in headers)) { "Choose a Goodreads or StoryGraph export." }
        val seenIsbn = mutableSetOf<String>()
        val seenWork = mutableSetOf<Pair<String, String>>()
        fun work(b: Book) = key(b.title) to key(b.author)
        fun remember(b: Book) { isbn(b.isbn)?.let { seenIsbn.add(it) }; seenWork.add(work(b)) }
        existing.forEach(::remember)
        val books = mutableListOf<Book>()
        var duplicates = 0
        var invalid = 0
        for (row in rows.drop(1)) {
            if (row.size != headers.size) { invalid++; continue }
            val values = headers.zip(row).toMap()
            fun get(vararg names: String) = names.firstNotNullOfOrNull { values[it]?.trim()?.takeIf(String::isNotEmpty) }.orEmpty()
            val title = get("title")
            if (title.isBlank()) { invalid++; continue }
            val author = get("authors", "author", "author (last, first)")
            val rawStatus = get("read status", "exclusive shelf")
            val status = when (key(rawStatus).replace('-', ' ').replace('_', ' ')) {
                "read", "finished" -> "Finished"
                "currently reading", "reading", "in progress" -> "Reading"
                "did not finish", "dnf", "paused", "on hold" -> "On hold"
                else -> "Want to read"
            }
            val format = key(get("format", "binding"))
            val audio = format.contains("audio")
            val total = if (audio) 0 else get("number of pages").toIntOrNull()?.coerceAtLeast(0) ?: 0
            val rating = get("star rating", "my rating").toDoubleOrNull()?.takeIf { it.isFinite() && it in 0.0..5.0 }
            val owned = key(get("owned?")) in setOf("yes", "true", "1") || (get("owned copies").toIntOrNull() ?: 0) > 0
            val ownedFormat = when {
                audio -> "Audiobook"
                format.contains("paperback") -> "Paperback"
                format.contains("hardcover") || format.contains("hardback") -> "Hardcover"
                format.contains("kindle") -> "Kindle"
                format.contains("epub") -> "EPUB"
                format.contains("pdf") -> "PDF"
                format.contains("digital") || format.contains("ebook") || format.contains("e-book") -> "Other digital"
                else -> ""
            }
            val notes = buildList {
                get("review", "my review").takeIf { it.isNotBlank() }?.let { add(it) }
                for (name in listOf("private notes", "date added", "date read", "last date read", "dates read", "read count", "read status", "exclusive shelf", "star rating", "format", "binding", "owned?", "owned copies")) {
                    get(name).takeIf { it.isNotBlank() }?.let { add("$name: $it") }
                }
            }.joinToString("\n\n")
            val b = Book(title = title, author = author, type = if (audio) "Audiobook" else "Book",
                status = status, progress = if (status == "Finished") total else 0, total = total,
                notes = notes, rating = rating?.takeIf { it > 0 }?.roundToInt()?.coerceIn(1,5) ?: 0,
                lists = get("tags", "bookshelves"), year = get("original publication year", "year published").toIntOrNull()?.coerceIn(0,9999) ?: 0,
                ownedFormats = if (owned && ownedFormat.isNotBlank()) setOf(ownedFormat) else emptySet(),
                language = get("language", "language code").let { raw -> when (key(raw)) { "english", "en", "eng" -> "eng"; "dutch", "nederlands", "nl", "dut", "nld" -> "dut"; else -> raw } },
                publisher = get("publisher"), editionKey = get("edition key"),
                isbn = listOf("isbn13", "isbn-13", "isbn/uid", "isbn", "isbn10", "isbn-10").firstNotNullOfOrNull { isbn(get(it)) }.orEmpty())
            if (b.isbn.isNotEmpty() && b.isbn in seenIsbn || work(b) in seenWork) duplicates++
            else { books.add(b); remember(b) }
        }
        return ImportPreview(if (story) "StoryGraph" else "Goodreads", books, duplicates, invalid)
    }
}
