package com.bookgoblin

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal object LibraryExport {
    private fun cell(value: String): String {
        val safe = if (value.trimStart().firstOrNull() in listOf('=', '+', '-', '@') || value.firstOrNull() in listOf('\t','\r','\n')) "'" + value else value
        return "\"" + safe.replace("\"", "\"\"") + "\""
    }
    fun csv(books: List<Book>): String = buildString {
        append("Title,Author,ISBN,Type,Status,Progress,Total,Unit,Rating,Year,Series,Series number,Genre,Lists,Owned formats,Wishlist,Notes\r\n")
        books.forEach { b ->
            append(listOf(b.title,b.author,b.isbn,b.type,b.status,b.progress.toString(),b.total.toString(),if(b.type=="Audiobook") "minutes" else "pages",b.rating.toString(),b.year.toString(),b.series,b.seriesNumber.toString(),b.genre,b.lists,b.ownedFormats.sorted().joinToString("; "),b.wanted.toString(),b.notes).joinToString(",") { cell(it) })
            append("\r\n")
        }
    }
}

@Composable
internal fun LibraryExportPanel(books: List<Book>) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val current by rememberUpdatedState(books)
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            val snapshot = current
            busy = true
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        val data = LibraryExport.csv(snapshot)
                        (context.contentResolver.openOutputStream(uri, "wt") ?: error("Cannot open destination")).bufferedWriter(Charsets.UTF_8).use { it.write(data) }
                    }
                    message = "Exported ${snapshot.size} records."
                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (e: Exception) { message = e.message ?: "Export failed." }
                finally { busy = false }
            }
        }
    }
    SectionTitle("Export library")
    Text("Save a spreadsheet-compatible CSV of books and wishlist entries. Use JSON backup for complete recovery, including journal, history and covers.", color = Muted)
    OutlinedButton(enabled = !busy, onClick = { picker.launch("BookGoblin-library.csv") }) { Text("Export CSV") }
    if (message.isNotBlank()) Text(message)
}
