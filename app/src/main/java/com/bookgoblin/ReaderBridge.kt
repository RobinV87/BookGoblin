package com.bookgoblin

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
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
import kotlinx.coroutines.CancellationException
import java.security.MessageDigest
import java.io.InputStream

internal object ReaderBridge {
    const val PACKAGE = "online.goblin.reader"
    const val PIN = "0951c7d972e14ef852849cb58e48fb578837b4b885bcc1fa709c14e93025323a"
    fun validId(id: String) = id.matches(Regex("[a-f0-9]{64}"))
    private fun hex(bytes: ByteArray) = bytes.joinToString("") { "%02x".format(it.toInt() and 255) }
    fun fileId(input: InputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(65536)
        var total = 0L
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            total += n
            require(total <= 512L * 1024 * 1024) { "EPUB exceeds 512 MB" }
            digest.update(buffer, 0, n)
        }
        require(total > 0) { "Empty file" }
        return hex(digest.digest())
    }
    @Suppress("DEPRECATION")
    fun trusted(context: Context): Boolean = runCatching {
        val pm = context.packageManager
        val signatures = if (Build.VERSION.SDK_INT >= 28) {
            pm.getPackageInfo(PACKAGE, PackageManager.GET_SIGNING_CERTIFICATES).signingInfo?.apkContentsSigners
        } else pm.getPackageInfo(PACKAGE, PackageManager.GET_SIGNATURES).signatures
        signatures != null && signatures.size == 1 &&
            hex(MessageDigest.getInstance("SHA-256").digest(signatures[0].toByteArray())) == PIN
    }.getOrDefault(false)
    fun open(context: Context, id: String) {
        require(validId(id))
        check(trusted(context)) { "Official GoblinReader is not installed or its signature differs." }
        context.startActivity(Intent("com.goblinengine.bridge.OPEN_BOOK").setPackage(PACKAGE)
            .putExtra("com.goblinengine.bridge.VERSION", 1)
            .putExtra("com.goblinengine.bridge.FILE_ID", id))
    }
}

@Composable
internal fun ReaderLinkPanel(bookId: String, title: String, author: String, isbn: String) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("reader_links", Context.MODE_PRIVATE) }
    var linked by remember(bookId) { mutableStateOf(prefs.getString(bookId, null)) }
    var status by remember(bookId) { mutableStateOf("") }
    var busy by remember(bookId) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val matcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val id = result.data?.getStringExtra("com.goblinengine.bridge.FILE_ID").orEmpty()
        if (result.resultCode == android.app.Activity.RESULT_OK && ReaderBridge.validId(id) && ReaderBridge.trusted(context)) {
            if (prefs.edit().putString(bookId, id).commit()) {
                linked = id
                status = "Matched with GoblinReader."
            } else status = "Could not save link."
        } else status = "No match selected. Existing link unchanged."
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            busy = true
            scope.launch {
                try {
                    val id = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use(ReaderBridge::fileId) ?: error("Cannot read file")
                    }
                    check(prefs.edit().putString(bookId, id).commit()) { "Could not save link" }
                    linked = id
                    status = "Linked. Import the identical EPUB into GoblinReader first."
                } catch (e: CancellationException) { throw e }
                catch (e: Exception) { status = e.message ?: "Link failed" }
                finally { busy = false }
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("GoblinReader", style = MaterialTheme.typography.titleSmall)
        if (linked != null) {
            Button(onClick = {
                status = runCatching { ReaderBridge.open(context, linked.orEmpty()); "" }
                    .getOrElse { it.message ?: "Unable to open GoblinReader" }
            }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Open in GoblinReader") }
            TextButton(onClick = { prefs.edit().remove(bookId).apply(); linked = null; status = "" }, enabled = !busy) { Text("Remove reader link") }
        }
        OutlinedButton(onClick = {
            status = runCatching {
                check(ReaderBridge.trusted(context)) { "Official GoblinReader is not installed or its signature differs." }
                matcher.launch(Intent("com.goblinengine.bridge.MATCH_BOOK").setPackage(ReaderBridge.PACKAGE)
                    .putExtra("com.goblinengine.bridge.VERSION", 1)
                    .putExtra("title", title.take(512)).putExtra("author", author.take(512)).putExtra("isbn", isbn.take(128)))
                ""
            }.getOrElse { "Cannot find matches. Update GoblinReader to alpha.11 or later. " + (it.message ?: "") }
        }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Find in GoblinReader") }
        OutlinedButton(onClick = { picker.launch(arrayOf("application/epub+zip", "application/octet-stream")) },
            enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "Linking…" else if (linked == null) "Link EPUB" else "Change linked EPUB") }
        if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodySmall)
    }
}
