package com.bookgoblin

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

internal object ArtworkRevision {
    var value by mutableIntStateOf(0)
}

private data class ArtworkStatus(val book: Book, val stored: Boolean, val reason: String)
private fun inspectArtwork(context: Context, book: Book): ArtworkStatus {
    val source = book.cover
    val remote = source.startsWith("https://covers.openlibrary.org/")
    val file = if (remote) CoverStorage.cached(context, source) else if (source.isNotBlank() && !source.contains("://")) File(source) else null
    val stored = file?.let { it.isFile && it.length() > 0 } == true
    return ArtworkStatus(book, stored, when {
        stored -> "Stored locally"
        remote -> CoverStorage.diagnostic(source)
        source.isBlank() -> "No cover reference; select a cover in book editor"
        else -> "Missing local file or unsupported source; select a cover in book editor"
    })
}

internal fun missingArtworkIds(context: Context, books: List<Book>): Set<String> =
    books.filterNot { inspectArtwork(context, it).stored }.map { it.id }.toSet()

@Composable internal fun ArtworkPanel(books: List<Book>) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var rows by remember { mutableStateOf(emptyList<ArtworkStatus>()) }
    var busy by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf("") }
    suspend fun scan() { rows = withContext(Dispatchers.IO) { books.map { inspectArtwork(context, it) } } }
    LaunchedEffect(books, ArtworkRevision.value) { scan() }
    SectionTitle("Artwork manager")
    Text("Library browsing reads local files only. Download missing artwork here.")
    Stat("Books and wishlist", books.size.toString())
    Stat("Stored covers", rows.count { it.stored }.toString())
    Stat("Missing covers", rows.count { !it.stored }.toString())
    OutlinedButton(enabled = !busy, onClick = { scope.launch { scan(); ArtworkRevision.value++ } }, modifier = Modifier.fillMaxWidth()) { Text("Scan artwork storage") }
    Button(enabled = !busy, onClick = {
        busy = true
        scope.launch {
            try {
                val missing = withContext(Dispatchers.IO) { books.filter { !inspectArtwork(context, it).stored && it.cover.startsWith("https://covers.openlibrary.org/") }.distinctBy { it.cover } }
                missing.forEachIndexed { index, book ->
                    progress = "${index + 1} / ${missing.size}: ${book.title}"
                    withContext(Dispatchers.IO) { CoverStorage.download(context, book.cover) }
                    scan()
                    ArtworkRevision.value++
                }
                progress = "Finished. Remaining missing covers are listed below."
            } finally { busy = false }
        }
    }, modifier = Modifier.fillMaxWidth()) { Text("Download missing covers") }
    if (progress.isNotBlank()) Text(progress)
    HorizontalDivider()
    SectionTitle("Missing artwork diagnostics")
    rows.filterNot { it.stored }.forEach { row ->
        Text(row.book.title)
        Text(row.reason, color = Muted)
        HorizontalDivider()
    }
}
