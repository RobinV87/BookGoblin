package com.bookgoblin

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*

internal fun needsMetadata(book: Book) = validIsbn(book.isbn) == null || book.author.isBlank() || book.language.isBlank() || book.publisher.isBlank()

internal fun applyMetadata(book: Book, result: BookResult): Book {
    val existing = HoardPriceLookup.isbn(book.isbn)
    val candidate = HoardPriceLookup.isbn(result.isbn)
    require(candidate != null && (existing == null || existing == candidate))
    return book.copy(isbn = existing ?: candidate,
        author = book.author.ifBlank { result.author },
        language = book.language.ifBlank { result.language },
        publisher = book.publisher.ifBlank { result.publisher },
        editionKey = book.editionKey.ifBlank { result.editionKey },
        workKey = book.workKey.ifBlank { result.workKey.orEmpty() })
}

@Composable
internal fun MetadataRepairPanel(books: List<Book>, onApply: (String, BookResult) -> Unit) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }
    var status by remember { mutableStateOf("") }
    var suggestions by remember { mutableStateOf<Map<String, List<BookResult>>>(emptyMap()) }
    var reviewing by remember { mutableStateOf<Book?>(null) }
    val missing = books.filter(::needsMetadata)
    Text("Library maintenance", style = MaterialTheme.typography.headlineSmall)
    Text("${missing.size} of ${books.size} books have incomplete metadata")
    Text("Search online using ISBN, title and author. Confirm the exact edition before saving. Existing covers, reading history and manual prices stay unchanged.")
    Button(enabled = !busy && missing.isNotEmpty(), onClick = {
        val targets = missing.toList()
        busy = true
        suggestions = emptyMap()
        job = scope.launch {
            var errors = 0
            try {
                for ((index, book) in targets.withIndex()) {
                    status = "Checking ${index + 1} of ${targets.size}"
                    try {
                        val matches = withContext(Dispatchers.IO) { metadataCandidates(book) }
                        suggestions = suggestions + (book.id to matches)
                    } catch (e: CancellationException) { throw e }
                    catch (_: Exception) { errors++; if (errors >= 5) break }
                    delay(1100)
                }
                status = "${suggestions.values.count { it.isNotEmpty() }} books with suggestions · $errors service errors"
            } finally { busy = false }
        }
    }) { Text("Scan library") }
    if (busy) TextButton(onClick = { job?.cancel(); status = "Scan cancelled" }) { Text("Cancel") }
    Text(status)
    missing.forEach { book ->
        val matches = suggestions[book.id]
        OutlinedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text(book.title)
                Text(book.author.ifBlank { "Missing author" })
                Text(if (validIsbn(book.isbn) == null) "Missing or invalid ISBN" else book.isbn)
                if (matches != null) Text(if (matches.isEmpty()) "No matching edition found" else "${matches.size} possible editions")
                if (!matches.isNullOrEmpty()) TextButton(onClick = { reviewing = book }) { Text("Review editions") }
            }
        }
    }
    reviewing?.let { book ->
        AlertDialog(onDismissRequest = { reviewing = null }, title = { Text("Confirm exact edition") }, text = {
            Column(Modifier.heightIn(max = 360.dp).then(Modifier)) {
                androidx.compose.foundation.lazy.LazyColumn {
                    items(suggestions[book.id].orEmpty().size) { i ->
                        val candidate = suggestions[book.id].orEmpty()[i]
                        TextButton(onClick = { onApply(book.id, candidate); suggestions = suggestions - book.id; reviewing = null }) {
                            Text(listOf(candidate.title, candidate.author, candidate.isbn, candidate.publisher, candidate.language, candidate.year?.toString().orEmpty()).filter { it.isNotBlank() }.joinToString(" · "))
                        }
                    }
                }
            }
        }, confirmButton = { TextButton(onClick = { reviewing = null }) { Text("Close") } })
    }
}
