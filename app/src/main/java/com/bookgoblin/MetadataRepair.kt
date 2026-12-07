package com.bookgoblin

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*

internal fun needsMetadata(book: Book) = validIsbn(book.isbn) == null || book.author.isBlank() || book.language.isBlank() || book.publisher.isBlank() || book.year <= 0 || book.editionKey.isBlank() || book.workKey.isBlank()

internal fun applyMetadata(book: Book, result: BookResult, suggested: Boolean = false): Book {
    val existing = HoardPriceLookup.isbn(book.isbn)
    val candidate = HoardPriceLookup.isbn(result.isbn)
    require(candidate != null && (existing == null || existing == candidate || book.editionSuggested))
    return book.copy(isbn = candidate, editionSuggested = suggested,
        author = book.author.ifBlank { result.author },
        language = book.language.ifBlank { result.language },
        publisher = book.publisher.ifBlank { result.publisher },
        year = if (book.year > 0) book.year else result.year ?: 0,
        editionKey = book.editionKey.ifBlank { result.editionKey },
        workKey = book.workKey.ifBlank { result.workKey.orEmpty() })
}

@Composable
internal fun MetadataRepairPanel(books: List<Book>, autoScan: Boolean = false, onApply: (String, BookResult, Boolean) -> Unit) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }
    var status by remember { mutableStateOf("") }
    var suggestions by remember { mutableStateOf<Map<String, List<BookResult>>>(emptyMap()) }
    var diagnostics by remember { mutableStateOf<Map<String, List<String>>>(emptyMap()) }
    var reviewing by remember { mutableStateOf<Book?>(null) }
    val missing = books.filter(::needsMetadata)
    Text("Library maintenance", style = MaterialTheme.typography.headlineSmall)
    Text("${missing.size} of ${books.size} books have incomplete metadata")
    Text("Search online using ISBN, title and author. Suggested editions are saved automatically and can be changed later. Existing covers, reading history and manual prices stay unchanged.")
    fun startScan() {
        if (busy || missing.isEmpty()) return
        val targets = missing.toList()
        busy = true
        suggestions = emptyMap()
        diagnostics = emptyMap()
        job = scope.launch {
            var errors = 0
            try {
                for ((index, book) in targets.withIndex()) {
                    status = "Checking ${index + 1} of ${targets.size}"
                    try {
                        val result = withContext(Dispatchers.IO) { metadataDebug(book) }
                        val known = HoardPriceLookup.isbn(book.isbn)
                        val exact = result.candidates.firstOrNull { known != null && HoardPriceLookup.isbn(it.isbn) == known }
                        if (exact != null) onApply(book.id, exact, book.editionSuggested)
                        else if (known == null) {
                            val best = result.candidates.filter { HoardPriceLookup.isbn(it.isbn) != null }.maxByOrNull { candidate ->
                                (if (book.language.isNotBlank() && candidate.language == book.language) 8 else 0) +
                                (if (book.year > 0 && candidate.year == book.year) 4 else 0) +
                                (if (book.publisher.isNotBlank() && candidate.publisher.equals(book.publisher, true)) 4 else 0) +
                                (if (book.editionKey.isNotBlank() && candidate.editionKey == book.editionKey) 16 else 0)
                            }
                            if (best != null) onApply(book.id, best, true)
                        }
                        suggestions = suggestions + (book.id to result.candidates)
                        diagnostics = diagnostics + (book.id to result.diagnostics)
                        if (result.failed) errors++
                    } catch (e: CancellationException) { throw e }
                    catch (e: Exception) { errors++; diagnostics = diagnostics + (book.id to listOf("${e.javaClass.simpleName}: ${e.message.orEmpty()}")) }
                    if (errors >= 5) { status = "Paused after five failed books; see diagnostics below"; break }
                    delay(1100)
                }
                status = "${suggestions.values.count { it.isNotEmpty() }} books with suggestions · $errors service errors"
            } finally { busy = false }
        }
    }
    LaunchedEffect(autoScan) { if (autoScan) startScan() }
    Button(enabled = !busy && missing.isNotEmpty(), onClick = { startScan() }) { Text("Scan library") }
    if (busy) TextButton(onClick = { job?.cancel(); status = "Scan cancelled" }) { Text("Cancel") }
    Text(status)
    Text("DEBUG: provider responses and errors")
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    TextButton(enabled = diagnostics.isNotEmpty(), onClick = { clipboard.setText(androidx.compose.ui.text.AnnotatedString(books.joinToString("\n") { book -> book.title + ": " + diagnostics[book.id].orEmpty().joinToString(" | ") })) }) { Text("Copy diagnostic report") }
    books.filter { needsMetadata(it) || it.editionSuggested || suggestions.containsKey(it.id) }.forEach { book ->
        val matches = suggestions[book.id]
        OutlinedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text(book.title)
                if (book.editionSuggested) Text("Suggested edition · unconfirmed")
                Text(book.author.ifBlank { "Missing author" })
                Text(if (validIsbn(book.isbn) == null) "Missing or invalid ISBN" else book.isbn)
                diagnostics[book.id].orEmpty().forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                if (matches != null) Text(if (matches.isEmpty()) "No matching edition found" else "${matches.size} possible editions")
                if (!matches.isNullOrEmpty()) TextButton(onClick = { reviewing = book }) { Text("Change edition") }
            }
        }
    }
    reviewing?.let { book ->
        AlertDialog(onDismissRequest = { reviewing = null }, title = { Text("Confirm exact edition") }, text = {
            Column(Modifier.heightIn(max = 360.dp).then(Modifier)) {
                androidx.compose.foundation.lazy.LazyColumn {
                    items(suggestions[book.id].orEmpty().size) { i ->
                        val candidate = suggestions[book.id].orEmpty()[i]
                        TextButton(onClick = { onApply(book.id, candidate, false); suggestions = suggestions - book.id; reviewing = null }) {
                            Text(listOf(candidate.title, candidate.author, candidate.isbn, candidate.publisher, candidate.language, candidate.year?.toString().orEmpty()).filter { it.isNotBlank() }.joinToString(" · "))
                        }
                    }
                }
            }
        }, confirmButton = { TextButton(onClick = { reviewing = null }) { Text("Close") } })
    }
}
