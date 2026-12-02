package com.bookgoblin

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun LibraryImportPanel(existing: List<Book>, onImport: (List<Book>) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var raw by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    val current by rememberUpdatedState(existing)
    val commit by rememberUpdatedState(onImport)
    var preview by remember { mutableStateOf<ImportPreview?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            busy = true; message = ""; raw = null; preview = null
            scope.launch {
                try {
                    val data = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            val out = java.io.ByteArrayOutputStream()
                            val buffer = ByteArray(8192)
                            while (true) {
                                val n = stream.read(buffer)
                                if (n < 0) break
                                require(out.size() + n <= 10 * 1024 * 1024) { "CSV exceeds 10 MB." }
                                out.write(buffer,0,n)
                            }
                            Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(out.toByteArray())).toString()
                        } ?: error("Cannot open CSV.")
                    }
                    val snapshot = current
                    preview = withContext(Dispatchers.Default) { LibraryCsv.preview(data, snapshot) }
                    raw = data
                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (e: Exception) { message = e.message ?: "Could not read CSV." }
                finally { busy = false }
            }
        }
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle("Import library")
        Text("Import a Goodreads or StoryGraph CSV. Existing books are never overwritten.", color = Muted)
        OutlinedButton(onClick = { picker.launch(arrayOf("text/*", "application/csv", "application/vnd.ms-excel", "application/octet-stream")) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Choose CSV file") }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (message.isNotBlank()) Text(message)
    }
    preview?.let { plan ->
        AlertDialog(onDismissRequest = { preview = null; raw = null }, title = { Text("Import from " + plan.source) }, text = {
            Text("New books: " + plan.books.size + "\nDuplicates skipped: " + plan.duplicates + "\nInvalid rows: " + plan.invalid + "\n\nRatings are rounded to whole stars. Reading dates are preserved in notes, not activity statistics. DNF maps to On hold. Existing entries are unchanged. A safety snapshot is created before import.")
        }, confirmButton = {
            TextButton(enabled = plan.books.isNotEmpty(), onClick = {
                val data = raw ?: return@TextButton
                preview = null; raw = null; busy = true
                scope.launch {
                    try {
                        val snapshot = current
                        val fresh = withContext(Dispatchers.Default) { LibraryCsv.preview(data, snapshot) }
                        if (fresh.books.isNotEmpty()) withContext(Dispatchers.IO) { AutomaticBackups.create(context, BookCodec.encode(snapshot), "safety") }
                        if (current != snapshot) {
                            message = "Library changed. Select the CSV again."
                        } else {
                            commit(fresh.books)
                            message = "Imported " + fresh.books.size + " books; skipped " + fresh.duplicates + " duplicates."
                        }
                    } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (e: Exception) { message = e.message ?: "Import failed." }
                    finally { busy = false }
                }
            }) { Text("Import books") }
        }, dismissButton = { TextButton(onClick = { preview = null; raw = null }) { Text("Cancel") } })
    }
}
