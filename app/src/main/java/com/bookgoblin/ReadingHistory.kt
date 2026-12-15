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
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

internal class ReadingHistory(context: Context) {
    private val prefs = context.getSharedPreferences("reading_history_v1", Context.MODE_PRIVATE)
    fun merge(bookId: String, rows: List<ReaderSession>) = synchronized(ReadingHistory::class.java) {
        val edit = prefs.edit()
        for (row in rows) {
            if (prefs.contains(row.id)) continue
            edit.putString(row.id, JSONObject().put("book", bookId).put("started", row.started)
                .put("seconds", row.seconds).put("delta", row.delta).toString())
        }
        edit.apply()
    }
    private fun entries(): List<Pair<String, ReaderSession>> = prefs.all.mapNotNull { (id, value) ->
        runCatching {
            val obj = JSONObject(value as String)
            obj.getString("book") to ReaderSession(id, obj.getLong("started"), obj.getLong("seconds"), obj.getDouble("delta"))
        }.getOrNull()
    }
    fun forBook(bookId: String) = entries().filter { it.first == bookId }.map { it.second }.sortedByDescending { it.started }
    fun all() = entries().map { it.second }
}

@Composable
internal fun ReadingHistoryDashboard(rows: List<ReaderSession>, bookId: String, id: String?) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("reading_goals", Context.MODE_PRIVATE) }
    var goal by remember { mutableIntStateOf(prefs.getInt("minutes", 20).coerceIn(5, 180)) }
    var all by remember { mutableStateOf<List<ReaderSession>>(emptyList()) }
    var expanded by remember { mutableStateOf(false) }
    var fraction by remember(id) { mutableStateOf<Double?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(rows, bookId, id) {
        all = withContext(Dispatchers.IO) { ReadingHistory(context).all() }
        fraction = withContext(Dispatchers.IO) { id?.let { ReaderBridge.progress(context, it) } }
    }
    val today = LocalDate.now()
    val days = all.groupBy { Instant.ofEpochMilli(it.started).atZone(ZoneId.systemDefault()).toLocalDate() }
        .mapValues { (_, sessions) -> sessions.sumOf { it.seconds } }
    val seconds = days[today] ?: 0L
    TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Hide reading dashboard" else "Reading dashboard") }
    if (expanded) {
        Text("Collection reading activity", style = MaterialTheme.typography.titleMedium)
        Text("${all.sumOf { it.seconds } / 60} minutes · ${all.size} sessions")
        Text("Today: ${seconds / 60} / $goal minutes")
        LinearProgressIndicator(progress = { (seconds / (goal * 60f)).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { goal = (goal - 5).coerceAtLeast(5); prefs.edit().putInt("minutes", goal).apply() }) { Text("-5 min") }
            OutlinedButton(onClick = { goal = (goal + 5).coerceAtMost(180); prefs.edit().putInt("minutes", goal).apply() }) { Text("+5 min") }
        }
        Text("Last 28 days", style = MaterialTheme.typography.titleSmall)
        for (week in 0..3) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (day in 0..6) {
                    val date = today.minusDays((27 - week * 7 - day).toLong())
                    val minutes = (days[date] ?: 0L) / 60
                    Surface(color = if (minutes >= goal) MaterialTheme.colorScheme.primaryContainer else if (minutes > 0) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.weight(1f)) {
                        Column(Modifier.padding(3.dp)) { Text(date.dayOfMonth.toString(), style = MaterialTheme.typography.labelSmall); Text("${minutes}m", style = MaterialTheme.typography.labelSmall) }
                    }
                }
            }
        }
        val delta = rows.sumOf { it.delta }
        val elapsed = rows.sumOf { it.seconds }
        val progress = fraction
        if (progress != null && delta > 0.001 && elapsed > 0) {
            val remaining = ((1 - progress) * elapsed / delta / 60).toLong().coerceAtLeast(0)
            Text("Estimated remaining: ${remaining / 60}h ${remaining % 60}m")
        }
    }
}
