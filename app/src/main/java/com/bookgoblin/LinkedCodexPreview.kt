package com.bookgoblin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import org.json.JSONObject

/** Ephemeral UI data, never a portable backup or a source of print progress. */
internal data class LinkedCodexItem(val heading: String, val category: String, val detail: String)
internal data class LinkedCodexPreview(
    val entries: List<LinkedCodexItem>,
    val notes: List<LinkedCodexItem>,
    val links: List<LinkedCodexItem>,
) {
    companion object {
        const val ACTION = "com.goblinengine.bridge.PREVIEW_CODEX"
        const val FILE_ID = "com.goblinengine.bridge.FILE_ID"
        const val VERSION = "com.goblinengine.bridge.VERSION"
        const val NONCE = "com.goblinengine.bridge.NONCE"
        const val PAYLOAD = "com.goblinengine.bridge.CODEX_PREVIEW"
        private const val MAX_BYTES = 192 * 1024
        fun decode(raw: String): LinkedCodexPreview {
            require(raw.toByteArray(Charsets.UTF_8).size <= MAX_BYTES)
            val root = JSONObject(raw)
            val version = root.get("version")
            require(version is Number && version.toDouble() == 1.0)
            fun field(obj: JSONObject, key: String, max: Int): String =
                (obj.get(key) as? String ?: error("Invalid preview field")).also { require(it.length <= max) }
            fun rows(key: String, parse: (JSONObject) -> LinkedCodexItem): List<LinkedCodexItem> {
                val array = root.getJSONArray(key)
                require(array.length() <= 1500)
                return List(array.length()) { parse(array.getJSONObject(it)) }
            }
            val entries = rows("entries") { LinkedCodexItem(field(it, "name", 500), field(it, "category", 100), "") }
            val notes = rows("notes") { LinkedCodexItem(field(it, "owner", 500), field(it, "kind", 50),
                listOf(field(it, "label", 100), field(it, "text", 12000)).filter(String::isNotBlank).joinToString("\n")) }
            val links = rows("links") { LinkedCodexItem(field(it, "source", 500) + " → " + field(it, "target", 500),
                field(it, "label", 100), field(it, "text", 12000)) }
            require(entries.size + notes.size + links.size <= 1500)
            return LinkedCodexPreview(entries, notes, links)
        }
    }
}

@Composable
internal fun LinkedCodexPreviewDialog(preview: LinkedCodexPreview, onClose: () -> Unit, onEditInReader: () -> Unit) {
    var tab by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    val rows = when (tab) { 0 -> preview.entries; 1 -> preview.notes; else -> preview.links }
    val filtered = rows.filter { listOf(it.heading, it.category, it.detail).any { value -> value.contains(query.trim(), ignoreCase = true) } }
    Dialog(onDismissRequest = onClose) {
        Surface(shape = MaterialTheme.shapes.large) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Linked Living Codex", style = MaterialTheme.typography.titleLarge)
                Text("Read-only preview from GoblinReader's approved spoiler-safe reading scope. Refresh to see changes. Manual print journal remains separate.",
                    style = MaterialTheme.typography.bodySmall)
                TabRow(selectedTabIndex = tab) {
                    listOf("Entries", "Notes", "Links").forEachIndexed { index, label ->
                        Tab(selected = index == tab, onClick = { tab = index }, text = { Text(label) })
                    }
                }
                OutlinedTextField(value = query, onValueChange = { query = it }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(), label = { Text("Search visible wiki") })
                Text("${filtered.size} visible results", style = MaterialTheme.typography.labelMedium)
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filtered) { item ->
                        Column(Modifier.fillMaxWidth()) {
                            Text(item.heading, style = MaterialTheme.typography.titleSmall)
                            if (item.category.isNotBlank()) Text(item.category, style = MaterialTheme.typography.labelSmall)
                            if (item.detail.isNotBlank()) Text(item.detail, style = MaterialTheme.typography.bodyMedium)
                        }
                        HorizontalDivider()
                    }
                }
                Button(onClick = onEditInReader, modifier = Modifier.fillMaxWidth()) { Text("Open canonical wiki to edit") }
                OutlinedButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text("Close preview") }
            }
        }
    }
}
