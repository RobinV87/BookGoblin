package com.bookgoblin

import java.util.Locale

internal object CollectionImport {
    data class Preview(val books: List<Book>, val duplicates: Int, val invalid: Int, val warnings: Int)
    private fun key(value: String) = value.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")
    private fun isbn(value: String) = value.filter { it.isDigit() || it == 'X' || it == 'x' }.uppercase(Locale.ROOT)
    fun parse(text: String): List<List<String>> {
        require(text.length <= 8_000_000) { "CSV exceeds size limit" }
        val rows = mutableListOf<List<String>>()
        val row = mutableListOf<String>()
        val field = StringBuilder()
        var quoted = false
        var closed = false
        val input = text.removePrefix("\uFEFF")
        fun endField() { row.add(field.toString()); field.setLength(0); closed = false; require(row.size <= 200) { "Too many columns" } }
        fun endRow() { endField(); if (row.any { it.isNotBlank() }) rows.add(row.toList()); row.clear(); require(rows.size <= 50001) { "Too many rows" } }
        var i = 0
        while (i < input.length) {
            val c = input[i++]
            if (quoted) {
                if (c == '"') {
                    if (i < input.length && input[i] == '"') { field.append('"'); i++ }
                    else { quoted = false; closed = true }
                } else field.append(c)
            } else when (c) {
                '"' -> { require(field.isEmpty() && !closed) { "Invalid CSV quote" }; quoted = true }
                ',' -> endField()
                '\r', '\n' -> { if (c == '\r' && i < input.length && input[i] == '\n') i++; endRow() }
                else -> { require(!closed) { "Unexpected text after quote" }; field.append(c) }
            }
        }
        require(!quoted) { "Unclosed CSV quote" }
        if (field.isNotEmpty() || row.isNotEmpty() || closed) endRow()
        return rows
    }

    fun preview(text: String, existing: List<Book>): Preview {
        val rows = parse(text)
        require(rows.isNotEmpty()) { "CSV is empty" }
        val headers = rows.first().map(::key)
        require("title" in headers || "book title" in headers) { "CSV needs a Title column" }
        val knownIsbns = existing.map { isbn(it.isbn) }.filter { it.length == 10 || it.length == 13 }.toMutableSet()
        fun work(title: String, author: String) = key(title) + "\u0000" + key(author)
        val knownWorks = existing.filter { it.author.isNotBlank() }.map { work(it.title, it.author) }.toMutableSet()
        val books = mutableListOf<Book>()
        var duplicates = 0
        var invalid = 0
        var warnings = 0
        for (row in rows.drop(1)) {
            if (row.size != headers.size) { invalid++; continue }
            fun get(vararg names: String): String = names.asSequence().mapNotNull { name -> headers.indexOf(name).takeIf { it >= 0 }?.let { row[it].trim() } }.firstOrNull { it.isNotBlank() }.orEmpty()
            val title = get("title", "book title")
            if (title.isBlank()) { invalid++; continue }
            val author = get("author", "authors")
            val code = isbn(get("isbn13", "isbn/uid", "isbn", "isbn10")).takeIf { it.length == 10 || it.length == 13 }.orEmpty()
            val identity = work(title, author)
            if ((code.isNotBlank() && code in knownIsbns) || (author.isNotBlank() && identity in knownWorks)) { duplicates++; continue }
            val rawStatus = key(get("exclusive shelf", "read status", "status"))
            val status = when (rawStatus) {
                "read", "finished", "completed" -> "Finished"
                "currently-reading", "currently reading", "reading", "in progress" -> "Reading"
                "on hold", "paused", "did not finish", "dnf" -> "On hold"
                else -> "Want to read"
            }
            if (rawStatus !in setOf("", "read", "finished", "completed", "currently-reading", "currently reading", "reading", "in progress", "on hold", "paused", "did not finish", "dnf", "to-read", "to read", "want to read")) warnings++
            val format = key(get("binding", "format"))
            val audio = format.contains("audio")
            val owned = when {
                audio -> setOf("Audiobook")
                format.contains("paperback") -> setOf("Paperback")
                format.contains("hardcover") || format.contains("hardback") -> setOf("Hardcover")
                format == "epub" -> setOf("EPUB")
                format == "pdf" -> setOf("PDF")
                format.contains("kindle") -> setOf("Kindle")
                format.contains("ebook") || format.contains("digital") -> setOf("Other digital")
                else -> emptySet()
            }
            val total = if (audio) 0 else get("number of pages", "pages", "page count").toIntOrNull()?.coerceAtLeast(0) ?: 0
            val rating = get("my rating", "star rating", "rating").toDoubleOrNull()?.takeIf { it.isFinite() && it in 0.0..5.0 }?.let { kotlin.math.round(it).toInt() } ?: 0
            val review = get("my review", "review", "notes")
            val dateRead = get("date read", "dates read", "date finished")
            val dateAdded = get("date added")
            val notes = listOf(review, format.takeIf { it.isNotBlank() }?.let { "Imported edition format: " + it }.orEmpty(), dateRead.takeIf { it.isNotBlank() }?.let { "Imported date read: " + it }.orEmpty(), dateAdded.takeIf { it.isNotBlank() }?.let { "Imported date added: " + it }.orEmpty()).filter { it.isNotBlank() }.joinToString("\n\n")
            books.add(Book(title = title, author = author, type = if (audio) "Audiobook" else "Book",
                status = status, progress = 0, total = total, notes = notes, isbn = code,
                rating = rating, year = get("original publication year", "year published", "publication year").toIntOrNull()?.coerceIn(0,9999) ?: 0,
                genre = get("genres", "genre"), lists = get("bookshelves", "tags"), ownedFormats = if (key(get("owned?", "owned")) in setOf("yes", "true", "1")) owned else emptySet(),
                series = get("series")))
            if (code.isNotBlank()) knownIsbns.add(code)
            if (author.isNotBlank()) knownWorks.add(identity)
        }
        return Preview(books, duplicates, invalid, warnings)
    }
}
