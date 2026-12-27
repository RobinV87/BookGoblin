package com.bookgoblin

import android.content.Context
import android.net.Uri
import android.util.Base64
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
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.util.UUID

private const val MAX_BACKUP = 50 * 1024 * 1024
private const val MAX_COVER = 5 * 1024 * 1024
internal data class Preview(val books: JSONArray, val covers: Map<Int, ByteArray>, val settings: JSONObject? = null)

internal fun readBounded(input: java.io.InputStream, max: Int): ByteArray {
    val out = ByteArrayOutputStream()
    val buf = ByteArray(8192)
    while (true) { val n = input.read(buf); if (n < 0) break; if (out.size() + n > max) throw IOException("File is too large."); out.write(buf, 0, n) }
    return out.toByteArray()
}
internal fun makeBackup(context: Context, raw: String): ByteArray {
    val books = JSONArray(raw)
    val folder = File(context.filesDir, "covers").canonicalFile
    for (i in 0 until books.length()) {
        val b = books.getJSONObject(i)
        val path = b.optString("cover")
        val local = if (path.startsWith("https://covers.openlibrary.org/")) CoverStorage.cached(context, path) else if (path.isNotBlank()) File(path) else null
        if (local != null) {
            val file = local.canonicalFile
            require(file.parentFile == folder && file.isFile) { "A selected cover is missing. Restore or replace it before exporting." }
            val bytes = file.inputStream().use { readBounded(it, MAX_COVER) }
            b.put("coverData", Base64.encodeToString(bytes, Base64.NO_WRAP)); b.put("cover", "")
        }
    }
    val prefs = context.getSharedPreferences("bookgoblin", Context.MODE_PRIVATE)
    val settings = JSONObject()
        .put("favoriteAuthors", JSONArray(prefs.getStringSet("favoriteAuthors", emptySet()).orEmpty().sorted()))
        .put("analyticsPageGoal", prefs.getInt("analyticsPageGoal", 20))
        .put("analyticsMinuteGoal", prefs.getInt("analyticsMinuteGoal", 30))
    val data = JSONObject().put("format", "BookGoblin backup").put("version", 2).put("books", books).put("settings", settings).toString().toByteArray(Charsets.UTF_8)
    require(data.size <= MAX_BACKUP) { "Backup exceeds the 50 MB limit." }
    return data
}
private fun parseBackup(context: Context, uri: Uri): Preview {
    return parseBackupBytes(readPortableBackup(context, uri))
}
internal fun parseBackupBytes(bytes: ByteArray): Preview {
    require(bytes.size <= MAX_BACKUP) { "File is too large." }
    val root = JSONObject(bytes.toString(Charsets.UTF_8))
    require(root.getString("format") == "BookGoblin backup" && root.getInt("version") in 1..2) { "Unsupported backup format." }
    val books = root.getJSONArray("books")
    require(books.length() <= 10000) { "Too many books." }
    val ids = mutableSetOf<String>(); val covers = mutableMapOf<Int, ByteArray>()
    for (i in 0 until books.length()) {
        val b = books.getJSONObject(i)
        val id = b.getString("id"); require(id.isNotBlank() && ids.add(id) && b.getString("title").isNotBlank()) { "Invalid or duplicate book." }
        val type = b.getString("type"); val status = b.getString("status")
        require(type in listOf("Book", "Manga", "Comic", "Audiobook") && status in listOf("Want to read", "Reading", "Finished", "On hold")) { "Invalid book type or status." }
        val progress = b.getInt("progress"); val total = b.getInt("total")
        require(progress >= 0 && total >= 0 && (total == 0 || progress <= total)) { "Invalid progress." }
        require(b.optInt("rating") in 0..5 && b.optInt("seriesNumber") >= 0) { "Invalid book details." }
        val cover = b.optString("cover")
        require(cover.isEmpty() || cover.startsWith("https://covers.openlibrary.org/")) { "Invalid cover address." }
        if (b.has("coverData")) {
            val encoded = b.getString("coverData"); require(encoded.length <= MAX_COVER * 2) { "Cover too large." }
            val image = Base64.decode(encoded, Base64.DEFAULT); require(image.isNotEmpty() && image.size <= MAX_COVER) { "Invalid cover." }
            val options = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            android.graphics.BitmapFactory.decodeByteArray(image, 0, image.size, options)
            require(options.outWidth in 1..10000 && options.outHeight in 1..10000) { "Invalid cover image." }
            covers[i] = image; b.remove("coverData")
        }
        val history = b.optJSONArray("history") ?: JSONArray()
        require(history.length() <= 100000) { "Too many reading entries." }
        for (j in 0 until history.length()) { val e = history.getJSONObject(j); LocalDate.parse(e.getString("date")); require(e.getInt("amount") > 0 && e.getString("unit") in listOf("pages", "minutes")) { "Invalid reading history." } }
    }
    val settings = if (root.getInt("version") == 2) root.getJSONObject("settings") else null
    if (settings != null) {
        val authors = settings.getJSONArray("favoriteAuthors")
        require(authors.length() <= 10000)
        for (i in 0 until authors.length()) require(authors.get(i) is String)
        require(settings.getInt("analyticsPageGoal") in 1..10000)
        require(settings.getInt("analyticsMinuteGoal") in 1..10000)
    }
    BookCodec.decode(books.toString())
    return Preview(books, covers, settings)
}

@Composable
internal fun BackupPanel(booksJson: () -> String, snapshot: ((File) -> Unit)?, onRestore: (String, JSONObject?) -> Unit) {
    val context = LocalContext.current; val scope = rememberCoroutineScope()
    var snapshots by remember { mutableStateOf<List<File>>(emptyList()) }; var message by remember { mutableStateOf("") }; var preview by remember { mutableStateOf<Preview?>(null) }; var busy by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { try { snapshots = withContext(Dispatchers.IO) { AutomaticBackups.list(context) } } catch (e: Exception) { message = e.message ?: "Cannot list backups." } }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) { val raw = booksJson(); busy = true; scope.launch {
            try { withContext(Dispatchers.IO) { writePortableBackup(context, uri, makeBackup(context, raw)) }; message = "Backup saved. Keep it somewhere private." }
            catch (e: Exception) { message = e.message ?: "Could not save backup." }; busy = false
        } }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) { busy = true; scope.launch { try { preview = withContext(Dispatchers.IO) { parseBackup(context, uri) }; message = "" } catch (_: Exception) { message = "Could not read this backup. Your current library has not changed." }; busy = false } }
    }
    Text("Backup & restore", style = MaterialTheme.typography.headlineSmall)
    Text("Export your library, saved covers, journals, Living Codex, reading history, wishlist, favourite authors and reading goals. Restore replaces this device’s library. Keep exported files private; they are not encrypted.")
    Text("Reader EPUB files, device-local Reader links and imported Reader session cache are not included. Recover your library here, restore Reader separately, and link the exact edition again.", style = MaterialTheme.typography.bodySmall)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(enabled = !busy, onClick = { export.launch(portableBackupName()) }) { Text("Back up") }
        OutlinedButton(enabled = !busy, onClick = { importer.launch(arrayOf("*/*")) }) { Text("Restore") }
    }
    if (snapshot != null) {
        OutlinedButton(enabled = !busy, onClick = {
            busy = true
            scope.launch {
                try {
                    val file = withContext(Dispatchers.IO) {
                        val folder = File(context.noBackupFilesDir, "database-snapshots")
                        check(folder.isDirectory || folder.mkdirs())
                        File(folder, "database-${UUID.randomUUID()}.zip").also { snapshot(it) }
                    }
                    message = "Database-only snapshot saved locally: ${file.name}. Use portable backups for full restoration."
                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (e: Exception) { message = e.message ?: "Database snapshot failed." }
                finally { busy = false }
            }
        }) { Text("Create database-only snapshot") }
    }
    Text("Automatic local backups", style = MaterialTheme.typography.titleMedium)
    Text("Seven daily and seven safety/manual snapshots. Uninstalling or clearing app data removes them; export a separate backup for device loss.")
    OutlinedButton(enabled = !busy, onClick = {
        val raw = booksJson(); busy = true
        scope.launch {
            try {
                snapshots = withContext(Dispatchers.IO) { AutomaticBackups.create(context, raw, "manual"); AutomaticBackups.list(context) }
                message = "Local snapshot saved."
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { message = e.message ?: "Snapshot failed." }
            finally { busy = false }
        }
    }) { Text("Create local snapshot") }
    snapshots.forEach { file ->
        TextButton(enabled = !busy, onClick = {
            busy = true
            scope.launch {
                try { preview = withContext(Dispatchers.IO) { AutomaticBackups.read(context, file.name) } }
                catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (e: Exception) { message = "Snapshot could not be opened." }
                finally { busy = false }
            }
        }) { Text(file.name.substringBeforeLast(".json").split("-").take(4).joinToString(" ") + " · " + java.text.DateFormat.getDateTimeInstance().format(java.util.Date(file.lastModified()))) }
    }
    if (busy) Text("Working…")
    if (message.isNotBlank()) Text(message)
    Spacer(Modifier.height(20.dp))
    preview?.let { candidate ->
        AlertDialog(onDismissRequest = { preview = null }, title = { Text("Restore backup?") }, text = { Text("This file contains ${candidate.books.length()} books and ${candidate.covers.size} saved covers. Restoring replaces the library on this device. A safety snapshot will be created before replacement. Older backups do not contain reading goals or favourite authors.") }, dismissButton = { TextButton(onClick = { preview = null }) { Text("Cancel") } }, confirmButton = { TextButton(onClick = {
            preview = null; busy = true; scope.launch {
                val staged = mutableListOf<File>()
                try {
                    val before = booksJson()
                    val restored = withContext(Dispatchers.IO) {
                        AutomaticBackups.create(context, before, "safety")
                        val folder = File(context.filesDir, "covers").apply { mkdirs() }
                        candidate.covers.forEach { (index, data) -> val file = File(folder, "${UUID.randomUUID()}.jpg"); staged.add(file); file.writeBytes(data); candidate.books.getJSONObject(index).put("cover", file.absolutePath) }
                        candidate.books.toString()
                    }
                    check(booksJson() == before) { "Library changed during restore. Try again." }
                    onRestore(restored, candidate.settings); message = "Backup restored."
                    staged.clear()
                    snapshots = withContext(Dispatchers.IO) { AutomaticBackups.list(context) }
                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (e: Exception) { message = e.message ?: "Restore failed. Restart the app to recover if necessary." }
                busy = false
            }
        }) { Text("Replace library") } })
    }
}
