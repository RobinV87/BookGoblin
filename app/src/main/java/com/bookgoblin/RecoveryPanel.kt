package com.bookgoblin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

@Composable
internal fun RecoveryPanel(repository: BookRepository, onRecovered: (List<Book>) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var files by remember { mutableStateOf<List<File>>(emptyList()) }
    var previous by remember { mutableStateOf<List<Book>?>(null) }
    var candidate by remember { mutableStateOf<Preview?>(null) }
    var confirmPrevious by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) { Pair(runCatching { repository.previous() }.getOrNull(), runCatching { AutomaticBackups.list(context) }.getOrDefault(emptyList())) }.let { previous = it.first; files = it.second }
    }
    fun recover(books: List<Book>?, snapshot: Preview?) {
        busy = true
        scope.launch {
            val staged = mutableListOf<File>()
            try {
                val restored = withContext(Dispatchers.IO) {
                    val result = books ?: run {
                        val preview = requireNotNull(snapshot)
                        val folder = File(context.filesDir, "covers").apply { mkdirs() }
                        preview.covers.forEach { (index, bytes) ->
                            val file = File(folder, "${UUID.randomUUID()}.jpg")
                            staged.add(file); file.writeBytes(bytes)
                            preview.books.getJSONObject(index).put("cover", file.absolutePath)
                        }
                        BookCodec.decode(preview.books.toString())
                    }
                    repository.save(result)
                    result
                }
                staged.clear()
                onRecovered(restored)
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { staged.forEach { it.delete() }; message = e.message ?: "Recovery failed." }
            finally { busy = false }
        }
    }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionTitle("Library recovery")
        Text("Your library could not be opened. Choose a recovery point. Nothing is replaced until you confirm.")
        previous?.let { OutlinedButton(enabled = !busy, onClick = { confirmPrevious = true }) { Text("Previous saved library · ${it.size} records") } }
        files.forEach { file ->
            OutlinedButton(enabled = !busy, onClick = {
                busy = true
                scope.launch {
                    try { candidate = withContext(Dispatchers.IO) { AutomaticBackups.read(context, file.name) } }
                    catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (e: Exception) { message = "This snapshot could not be opened." }
                    finally { busy = false }
                }
            }) { Text(file.name.take(17) + " · " + java.text.DateFormat.getDateTimeInstance().format(java.util.Date(file.lastModified()))) }
        }
        if (previous == null && files.isEmpty()) Text("No local recovery points found. Do not clear app data.")
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.error)
    }
    if (confirmPrevious) AlertDialog(onDismissRequest = { confirmPrevious = false }, title = { Text("Recover previous library?") }, text = { Text("Changes after this saved version may be lost.") }, confirmButton = { TextButton(onClick = { confirmPrevious = false; recover(previous, null) }) { Text("Recover") } }, dismissButton = { TextButton(onClick = { confirmPrevious = false }) { Text("Cancel") } })
    candidate?.let { preview ->
        AlertDialog(onDismissRequest = { candidate = null }, title = { Text("Recover snapshot?") }, text = { Text("Restore ${preview.books.length()} records. Changes after this snapshot may be lost.") }, confirmButton = { TextButton(onClick = { candidate = null; recover(null, preview) }) { Text("Recover") } }, dismissButton = { TextButton(onClick = { candidate = null }) { Text("Cancel") } })
    }
}
