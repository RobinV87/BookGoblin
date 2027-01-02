package com.bookgoblin

import android.content.Context
import android.os.Bundle
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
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
        data class Ready(val value: ComicPeriodReport) : Result
        data class Legacy(val value: ComicCompanionSummary) : Result
        data class Message(val text: String) : Result
    }

    fun read(context: Context, period: ComicCompanionPeriod): Result {
        if (!ReaderBridge.trusted(context)) return Result.Message("Official signed GoblinReader is required.")
        return try {
            val uri = Uri.parse("content://online.goblin.reader.progress")
            val result = context.contentResolver.call(uri, "comic-period.v1", period.wire, null)
            if (result?.getString("state") == null) {
                // Older signed Reader releases support the all-time summary only.
                val old = context.contentResolver.call(uri, "comic-summary.v1", null, null)
                return when (old?.getString("state")) {
                    "disabled" -> Result.Message("Enable Share comic statistics in GoblinReader Settings > Widget & privacy.")
                    "ok" -> {
                        val value = decode(old.getInt("version", -1), old.getLong("sessions", -1),
                            old.getLong("pages", -1), old.getLong("issues", -1), old.getLong("finished", -1))
                        if (value != null && ReaderBridge.trusted(context)) Result.Legacy(value)
                        else Result.Message("Invalid or untrusted comic summary.")
                    }
                    else -> Result.Message("Update GoblinReader to a compatible release.")
                }
            }
            when (result.getString("state")) {
                "disabled" -> Result.Message("Enable Share comic statistics in GoblinReader Settings > Widget & privacy.")
                "ok" -> {
                    val value = decode(result.getInt("version", -1), result.getLong("sessions", -1),
                        result.getLong("pages", -1), result.getLong("issues", -1), result.getLong("finished", -1))
                    val report = ComicPeriodRules.decode(result.getInt("version", -1), period,
                        result.getString("period"), result.getString("today"), result.getString("zone"), value,
                        result.getLong("activeDays", -1), result.getLong("uniqueEditionPages", -1),
                        result.getStringArray("labels")?.toList(), result.getLongArray("bucketPages")?.toList(),
                        result.getLongArray("bucketIssues")?.toList(), result.getBoolean("limitedYears", false))
                    if (report == null || !ReaderBridge.trusted(context)) Result.Message("Invalid or untrusted comic summary.")
                    else Result.Ready(report)
                }
                "unavailable" -> Result.Message("Comic history is currently unavailable.")
                else -> Result.Message("Update GoblinReader to a compatible release.")
            }
        } catch (_: Exception) { Result.Message("Cannot read comic statistics. Check the companion installation.") }
    }
}

@Composable
internal fun ComicCompanionPanel(periodLabel: String = "All time", bookPages: Long? = null,
                                  listeningMinutes: Long? = null) {
    val context = LocalContext.current
    val period = ComicCompanionPeriod.forLabel(periodLabel)
    var value by remember(period) { mutableStateOf<ComicCompanion.Result?>(null) }
    var requested by remember(period) { mutableIntStateOf(0) }
    var loading by remember(period) { mutableStateOf(false) }
    var showBuckets by remember(period) { mutableStateOf(false) }
    val owner = context as? androidx.lifecycle.LifecycleOwner
    DisposableEffect(owner, period) {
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
    LaunchedEffect(requested, period) {
        if (requested > 0) {
            loading = true
            val result = withContext(Dispatchers.IO) { ComicCompanion.read(context, period) }
            value = result
            loading = false
        }
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Reading overview · ${period.label}", style = MaterialTheme.typography.titleMedium)
            Text("Book logs and comic observations are separate measures, never added together.", style = MaterialTheme.typography.bodySmall)
            if (bookPages != null) Text("Books · $bookPages logged pages")
            if (listeningMinutes != null) Text("Audio · ${listeningMinutes / 60}h ${listeningMinutes % 60}m logged")
            when (val result = value) {
                is ComicCompanion.Result.Ready -> {
                    val report = result.value
                    val summary = report.summary
                    HorizontalDivider()
                    Text("Comics · ${summary.finished} issues completed", style = MaterialTheme.typography.headlineSmall)
                    Text("${summary.pages} pages viewed · ${summary.sessions} sessions")
                    Text("${summary.issues} issues opened · ${report.activeDays} active days", style = MaterialTheme.typography.bodySmall)
                    Text("${report.uniqueEditionPages} distinct edition pages", style = MaterialTheme.typography.bodySmall)
                    if (report.buckets.isNotEmpty()) {
                        val peak = report.buckets.maxOf { it.pages }.coerceAtLeast(1L)
                        Row(Modifier.fillMaxWidth().height(72.dp), horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.Bottom) {
                            report.buckets.forEach { bucket ->
                                Surface(Modifier.weight(1f).fillMaxHeight(if (bucket.pages == 0L) .02f else
                                    (bucket.pages.toFloat() / peak).coerceIn(.03f, 1f)),
                                    color = if (bucket.pages == 0L) MaterialTheme.colorScheme.outlineVariant else MaterialTheme.colorScheme.primary,
                                    shape = MaterialTheme.shapes.extraSmall) {}
                            }
                        }
                        Row(Modifier.fillMaxWidth()) {
                            Text(report.buckets.first().label, style = MaterialTheme.typography.labelSmall)
                            Spacer(Modifier.weight(1f))
                            Text(report.buckets.last().label, style = MaterialTheme.typography.labelSmall)
                        }
                        TextButton(onClick = { showBuckets = !showBuckets }) {
                            Text(if (showBuckets) "Hide comic activity" else "Show comic activity")
                        }
                        if (showBuckets) report.buckets.asReversed().forEach { bucket ->
                            Text("${bucket.label} · ${bucket.pages} pages · ${bucket.issues} issues", style = MaterialTheme.typography.bodySmall)
                        }
                        if (report.limitedYears) Text("Chart shows the latest 12 active years.", style = MaterialTheme.typography.bodySmall)
                    }
                    Text("First completions only; rereads count as page activity. Link duplicate copies in Reader.", style = MaterialTheme.typography.bodySmall)
                }
                is ComicCompanion.Result.Legacy -> {
                    Text("Older Reader · all-time comic counts (not selected period)")
                    Text("${result.value.finished} completed issues · ${result.value.pages} viewed pages")
                    Text("Update GoblinReader for matching period statistics.", style = MaterialTheme.typography.bodySmall)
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
