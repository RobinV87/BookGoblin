package com.bookgoblin

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun ImportScreen(existing: List<Book>, onBack: () -> Unit, onImport: (List<Book>) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var raw by remember { mutableStateOf<String?>(null) }
    var preview by remember { mutableStateOf<CollectionImport.Preview?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            busy = true; preview = null; raw = null; message = ""
            scope.launch {
                try {
                    val text = withContext(Dispatchers.IO) {
                        val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                            val out = java.io.ByteArrayOutputStream()
                            val buffer = ByteArray(8192)
                            while (true) {
                                val n = stream.read(buffer)
                                if (n < 0) break
                                require(out.size() + n <= 8_000_000) { "CSV exceeds 8 MB" }
                                out.write(buffer, 0, n)
                            }
                            out.toByteArray()
                        } ?: error("Cannot open file")
                        Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString()
                    }
                    val result = withContext(Dispatchers.Default) { CollectionImport.preview(text, existing) }
                    raw = text; preview = result
                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (e: Exception) { message = e.message ?: "Cannot read CSV" }
                finally { busy = false }
            }
        }
    }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TextButton(onClick = onBack) { Text("Back to library") }
        SectionTitle("Import collection")
        Text("Choose a Goodreads, StoryGraph or comma-separated UTF-8 CSV export.", color = Muted)
        Text("Existing books and wishlist entries are never overwritten. Imported rows are library records, not proof of ownership. Dates are retained in notes; no reading sessions are created.", color = Muted)
        Button(onClick = { picker.launch(arrayOf("text/*", "application/csv", "application/octet-stream")) }, enabled = !busy) { Text("Choose CSV") }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (message.isNotBlank()) Text(message, color = Orange)
        preview?.let { result ->
            Text("${result.books.size} new · ${result.duplicates} duplicates · ${result.invalid} invalid · ${result.warnings} status warnings")
            Text("Review the first 100 new records below. Unknown statuses become Want to read.", color = Muted)
            Button(enabled = !busy && result.books.isNotEmpty(), onClick = {
                val source = raw ?: return@Button
                busy = true
                scope.launch {
                    try {
                        val latest = withContext(Dispatchers.Default) { CollectionImport.preview(source, existing) }
                        if (latest.books.size != result.books.size || latest.duplicates != result.duplicates) {
                            preview = latest; message = "Library changed. Review the updated preview."
                        } else {
                            onImport(latest.books)
                        }
                    } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (e: Exception) { message = e.message ?: "Import failed" }
                    finally { busy = false }
                }
            }) { Text("Import ${result.books.size} books") }
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(result.books.take(100), key = { it.id }) { book ->
                    Text(book.title)
                    Text("${book.author} · ${book.status}", color = Muted)
                }
            }
        }
    }
}
