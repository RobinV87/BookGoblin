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
import com.goblinengine.codex.CodexBridge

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
    @Suppress("DEPRECATION")
    fun installedVersion(context: Context): String? = runCatching {
        context.packageManager.getPackageInfo(PACKAGE, 0).versionName
    }.getOrNull()

    fun supports(context: Context, action: String): Boolean =
        trusted(context) && Intent(action).setPackage(PACKAGE).resolveActivity(context.packageManager) != null

    fun progress(context: Context, id: String): Double? {
        if (!validId(id) || !trusted(context)) return null
        return runCatching {
            val result = context.contentResolver.call(android.net.Uri.parse("content://online.goblin.reader.progress"), "progress.v1", id, null)
            if (result?.getString("fileId") != id || !result.containsKey("fraction")) null
            else result.getDouble("fraction").takeIf { it.isFinite() && it in 0.0..1.0 }
        }.getOrNull()
    }
    fun openCodex(context: Context, id: String) {
        require(validId(id))
        check(trusted(context)) { "Official GoblinReader is not installed or its signature differs." }
        context.startActivity(Intent(CodexBridge.ACTION_OPEN).setPackage(PACKAGE)
            .putExtra("com.goblinengine.bridge.VERSION", 1)
            .putExtra("com.goblinengine.bridge.FILE_ID", id))
    }
    fun open(context: Context, id: String, editionPages: Int = 0) {
        require(validId(id))
        check(trusted(context)) { "Official GoblinReader is not installed or its signature differs." }
        context.startActivity(Intent("com.goblinengine.bridge.OPEN_BOOK").setPackage(PACKAGE)
            .putExtra("com.goblinengine.bridge.VERSION", 1)
            .putExtra("com.goblinengine.bridge.FILE_ID", id)
            .apply { if (editionPages in 1..100000) putExtra("com.goblinengine.bridge.EDITION_PAGES", editionPages) })
    }
}

@Composable
internal fun ReaderLinkPanel(bookId: String, title: String, author: String, isbn: String, editionPages: Int = 0) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("reader_links", Context.MODE_PRIVATE) }
    var linked by remember(bookId) { mutableStateOf(prefs.getString(bookId, null)) }
    var status by remember(bookId) { mutableStateOf("") }
    var busy by remember(bookId) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var preview by remember(bookId, linked) { mutableStateOf<LinkedCodexPreview?>(null) }
    var previewRequest by remember(bookId, linked) { mutableStateOf<Pair<String, String>?>(null) }
    var readerVersion by remember { mutableStateOf(ReaderBridge.installedVersion(context)) }
    var readerTrusted by remember { mutableStateOf(ReaderBridge.trusted(context)) }
    var previewSupported by remember { mutableStateOf(ReaderBridge.supports(context, LinkedCodexPreview.ACTION)) }
    var codexSupported by remember { mutableStateOf(ReaderBridge.supports(context, CodexBridge.ACTION_OPEN)) }
    val bridgeBusy = busy || previewRequest != null
    val previewLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val request = previewRequest
        previewRequest = null
        preview = null
        if (result.resultCode == android.app.Activity.RESULT_OK && request != null) {
            status = runCatching {
                val data = requireNotNull(result.data)
                check(validPreviewResponse(ReaderBridge.trusted(context), prefs.getString(bookId, null),
                    request.first, request.second, data.getIntExtra(LinkedCodexPreview.VERSION, -1),
                    data.getStringExtra(LinkedCodexPreview.FILE_ID), data.getStringExtra(LinkedCodexPreview.NONCE)))
                preview = LinkedCodexPreview.decode(requireNotNull(data.getStringExtra(LinkedCodexPreview.PAYLOAD)))
                ""
            }.getOrElse { "Linked Codex preview was invalid or outdated." }
        } else status = "No preview returned. Open the linked Codex in GoblinReader at your current page, then retry."
    }
    DisposableEffect(context, bookId, linked) {
        val owner = context as? androidx.lifecycle.LifecycleOwner
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP) preview = null
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                readerVersion = ReaderBridge.installedVersion(context)
                readerTrusted = ReaderBridge.trusted(context)
                previewSupported = ReaderBridge.supports(context, LinkedCodexPreview.ACTION)
                codexSupported = ReaderBridge.supports(context, CodexBridge.ACTION_OPEN)
                if (!readerTrusted || !previewSupported) preview = null
            }
        }
        owner?.lifecycle?.addObserver(observer)
        onDispose { owner?.lifecycle?.removeObserver(observer) }
    }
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
        Text(when {
            readerVersion == null -> "Optional companion app · not installed"
            !readerTrusted -> "Reader signature not trusted. Sharing disabled."
            !previewSupported -> "Reader ${readerVersion} · shared preview requires a compatible update"
            else -> "Reader ${readerVersion} · signed companion detected"
        }, style = MaterialTheme.typography.bodySmall)
        Text("Your local library, Scriptorium and manual Codex work without Reader.", style = MaterialTheme.typography.bodySmall)
        if (linked != null) {
            Button(onClick = {
                status = runCatching { ReaderBridge.open(context, linked.orEmpty(), editionPages); "" }
                    .getOrElse { it.message ?: "Unable to open GoblinReader" }
            }, enabled = !bridgeBusy && readerTrusted, modifier = Modifier.fillMaxWidth()) { Text("Open in GoblinReader") }
            OutlinedButton(onClick = {
                status = runCatching { ReaderBridge.openCodex(context, linked.orEmpty()); "" }
                    .getOrElse { "Linked Codex requires a compatible GoblinReader update. You can still open the book normally." }
            }, enabled = !bridgeBusy && codexSupported, modifier = Modifier.fillMaxWidth()) { Text("Open linked Living Codex") }
            OutlinedButton(onClick = {
                status = runCatching {
                    val id = linked.orEmpty()
                    check(ReaderBridge.validId(id) && ReaderBridge.trusted(context))
                    val nonce = java.util.UUID.randomUUID().toString()
                    preview = null
                    previewRequest = id to nonce
                    previewLauncher.launch(Intent(LinkedCodexPreview.ACTION).setPackage(ReaderBridge.PACKAGE)
                        .putExtra(LinkedCodexPreview.VERSION, CodexBridge.VERSION)
                        .putExtra(LinkedCodexPreview.FILE_ID, id)
                        .putExtra(LinkedCodexPreview.NONCE, nonce))
                    ""
                }.getOrElse {
                    previewRequest = null
                    "Preview requires a compatible GoblinReader release."
                }
            }, enabled = !bridgeBusy && previewSupported, modifier = Modifier.fillMaxWidth()) { Text("Open shared Codex preview") }
            TextButton(onClick = { if (prefs.edit().remove(bookId).commit()) { linked = null; preview = null; status = "Reader link removed. Local records retained." } else status = "Could not remove link." }, enabled = !bridgeBusy) { Text("Remove reader link") }
        }
        OutlinedButton(onClick = {
            status = runCatching {
                check(ReaderBridge.trusted(context)) { "Official GoblinReader is not installed or its signature differs." }
                matcher.launch(Intent("com.goblinengine.bridge.MATCH_BOOK").setPackage(ReaderBridge.PACKAGE)
                    .putExtra("com.goblinengine.bridge.VERSION", 1)
                    .putExtra("title", title.take(512)).putExtra("author", author.take(512)).putExtra("isbn", isbn.take(128)))
                ""
            }.getOrElse { "Cannot find matches. Update GoblinReader to alpha.11 or later. " + (it.message ?: "") }
        }, enabled = !bridgeBusy && readerTrusted, modifier = Modifier.fillMaxWidth()) { Text("Find in GoblinReader") }
        OutlinedButton(onClick = { picker.launch(arrayOf("application/epub+zip", "application/octet-stream")) },
            enabled = !bridgeBusy, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "Linking…" else if (linked == null) "Link EPUB" else "Change linked EPUB") }
        ReaderSessionPanel(bookId, linked)
        if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodySmall)
    }
    preview?.let { wiki ->
        LinkedCodexPreviewDialog(wiki, onClose = { preview = null }, onEditInReader = {
            preview = null
            status = runCatching { ReaderBridge.openCodex(context, linked.orEmpty()); "" }
                .getOrElse { "Unable to open the linked wiki." }
        })
    }
}

internal fun validPreviewResponse(trusted: Boolean, currentLink: String?, requestedId: String,
    requestedNonce: String, version: Int, returnedId: String?, returnedNonce: String?): Boolean =
    trusted && ReaderBridge.validId(requestedId) && CodexBridge.validNonce(requestedNonce) &&
        currentLink == requestedId && returnedId == requestedId && returnedNonce == requestedNonce &&
        version == CodexBridge.VERSION

internal fun estimatedReaderPages(fraction: Double, total: Int): Int? {
    if (!fraction.isFinite() || fraction !in 0.0..1.0 || total <= 0) return null
    return (fraction * total).toInt().coerceIn(0, total)
}

@Composable
internal fun ReaderProgressSync(book: Book): Double? {
    val context = LocalContext.current
    var fraction by remember(book.id) { mutableStateOf<Double?>(null) }
    val scope = rememberCoroutineScope()
    val prefs = remember(context) { context.getSharedPreferences("reader_links", Context.MODE_PRIVATE) }
    DisposableEffect(context, book.id) {
        var job: kotlinx.coroutines.Job? = null
        fun refresh() {
            job?.cancel()
            val id = prefs.getString(book.id, null)
            fraction = null
            if (id == null) return
            job = scope.launch {
                val value = withContext(Dispatchers.IO) { ReaderBridge.progress(context, id) }
                if (prefs.getString(book.id, null) != id) return@launch
                fraction = value
                // Reader fraction is informational. Only explicitly logged pages advance the local Codex boundary.
            }
        }
        val owner = context as? androidx.lifecycle.LifecycleOwner
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) refresh()
        }
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == book.id) refresh()
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        owner?.lifecycle?.addObserver(observer)
        refresh()
        onDispose {
            job?.cancel()
            owner?.lifecycle?.removeObserver(observer)
            prefs.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }
    return fraction
}

@Composable
private fun ReaderSessionPanel(bookId: String, id: String?) {
    val context = LocalContext.current
    var rows by remember(bookId, id) { mutableStateOf<List<ReaderSession>>(emptyList()) }
    val scope = rememberCoroutineScope()
    DisposableEffect(context, id) {
        var job: kotlinx.coroutines.Job? = null
        fun refresh() {
            job?.cancel()
            job = scope.launch {
                rows = withContext(Dispatchers.IO) {
                    val archive = ReadingHistory(context)
                    if (id == null || !ReaderBridge.validId(id) || !ReaderBridge.trusted(context)) return@withContext archive.forBook(bookId)
                    val incoming = runCatching {
                        val result = context.contentResolver.call(android.net.Uri.parse("content://online.goblin.reader.progress"), "sessions.v1", id, null)
                        if (result?.getString("fileId") != id) return@runCatching emptyList()
                        val raw = result.getString("sessions").orEmpty()
                        if (raw.length > 200000) return@runCatching emptyList()
                        val array = org.json.JSONArray(raw)
                        (0 until minOf(array.length(), 500)).mapNotNull { i ->
                            val row = array.optJSONObject(i) ?: return@mapNotNull null
                            val key = row.optString("id")
                            val seconds = row.optLong("seconds", -1)
                            val started = row.optLong("started", -1)
                            val delta = row.optDouble("delta")
                            if (key.length != 36 || seconds !in 1L..86400L || started <= 0 || !delta.isFinite() || delta !in 0.0..1.0) null
                            else ReaderSession(key, started, seconds, delta)
                        }.distinctBy { it.id }.sortedByDescending { it.started }
                    }.getOrDefault(emptyList())
                    // A suspended request must not attach old-edition sessions after relinking.
                    if (context.getSharedPreferences("reader_links", Context.MODE_PRIVATE).getString(bookId, null) == id && ReaderBridge.trusted(context)) archive.merge(bookId, incoming)
                    archive.forBook(bookId)
                }
            }
        }
        val owner = context as? androidx.lifecycle.LifecycleOwner
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) refresh()
        }
        owner?.lifecycle?.addObserver(observer)
        refresh()
        onDispose { job?.cancel(); owner?.lifecycle?.removeObserver(observer) }
    }
    ReadingHistoryDashboard(rows, bookId, id)
    if (rows.isNotEmpty()) {
        val seconds = rows.sumOf { it.seconds }
        val delta = rows.sumOf { it.delta }
        val today = java.time.LocalDate.now()
        fun day(row: ReaderSession) = java.time.Instant.ofEpochMilli(row.started).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
        val days = rows.map { day(it) }.toSet()
        var streak = 0
        var date = if (today in days) today else today.minusDays(1)
        while (date in days) { streak++; date = date.minusDays(1) }
        val todaySeconds = rows.filter { day(it) == today }.sumOf { it.seconds }
        Text("Reading sessions", style = MaterialTheme.typography.titleSmall)
        Text("${seconds / 60} min active · ${rows.size} sessions · ${streak} day book streak")
        Text("Today for this book: ${todaySeconds / 60} min")
        if (delta > 0) Text("Estimated pace: ${(delta * 100 * 3600 / seconds).toInt()}% of book/hour")
        rows.take(5).forEach { Text("${day(it)} · ${it.seconds / 60}m ${it.seconds % 60}s", style = MaterialTheme.typography.bodySmall) }
    }
}
internal data class ReaderSession(val id: String, val started: Long, val seconds: Long, val delta: Double)
