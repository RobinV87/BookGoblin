package com.bookgoblin

import android.content.Context
import android.os.Bundle
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class ComicCompanionSummary(val sessions: Long, val pages: Long, val issues: Long, val finished: Long)
internal object ComicCompanion {
    fun decode(version: Int, sessions: Long, pages: Long, issues: Long, finished: Long): ComicCompanionSummary? {
        if (version != 1 || sessions !in 0L..50000L || pages !in sessions..2_000_000L ||
            issues !in 0L..sessions || finished !in 0L..issues ||
            (sessions > 0 && issues == 0L) || (sessions == 0L && pages != 0L)) return null
        return ComicCompanionSummary(sessions, pages, issues, finished)
    }

    sealed interface Result {
        data class Ready(val value: ComicCompanionSummary) : Result
        data class Message(val text: String) : Result
    }

    fun read(context: Context): Result {
        if (!ReaderBridge.trusted(context)) return Result.Message("Official signed GoblinReader is required.")
        return try {
            val result = context.contentResolver.call(Uri.parse("content://online.goblin.reader.progress"), "comic-summary.v1", null, null)
            when (result?.getString("state")) {
                "disabled" -> Result.Message("Enable Share comic statistics in GoblinReader Settings > Widget & privacy.")
                "ok" -> {
                    val value = decode(result.getInt("version", -1), result.getLong("sessions", -1),
                        result.getLong("pages", -1), result.getLong("issues", -1), result.getLong("finished", -1))
                    if (value == null || !ReaderBridge.trusted(context)) Result.Message("Invalid or untrusted comic summary.")
                    else Result.Ready(value)
                }
                "unavailable" -> Result.Message("Comic history is currently unavailable.")
                else -> Result.Message("Update GoblinReader to a compatible release.")
            }
        } catch (_: Exception) { Result.Message("Cannot read comic statistics. Check the companion installation.") }
    }
}

@Composable
internal fun ComicCompanionPanel() {
    val context = LocalContext.current
    var value by remember { mutableStateOf<ComicCompanion.Result?>(null) }
    var requested by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(false) }
    val owner = context as? androidx.lifecycle.LifecycleOwner
    DisposableEffect(owner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP) {
                value = null
                requested = 0
                loading = false
            }
        }
        owner?.lifecycle?.addObserver(observer)
        onDispose { owner?.lifecycle?.removeObserver(observer) }
    }
    LaunchedEffect(requested) {
        if (requested > 0) {
            loading = true
            val result = withContext(Dispatchers.IO) { ComicCompanion.read(context) }
            value = result
            loading = false
        }
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Comic reading · all time", style = MaterialTheme.typography.titleMedium)
            Text("Optional live counts from GoblinReader. Separate from your book statistics.", style = MaterialTheme.typography.bodySmall)
            when (val result = value) {
                is ComicCompanion.Result.Ready -> {
                    val summary = result.value
                    Text("${summary.finished} issues completed", style = MaterialTheme.typography.headlineSmall)
                    Text("${summary.pages} pages recorded · ${summary.sessions} sessions")
                    Text("${summary.issues} distinct source issues opened", style = MaterialTheme.typography.bodySmall)
                    Text("Rereads count as new page activity. Unlinked local and Kavita copies may count separately.", style = MaterialTheme.typography.bodySmall)
                }
                is ComicCompanion.Result.Message -> Text(result.text, style = MaterialTheme.typography.bodySmall)
                null -> Unit
            }
            OutlinedButton(onClick = { value = null; requested++ }, enabled = !loading) {
                Text(if (loading) "Reading summary…" else "Load comic statistics")
            }
        }
    }
}
