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
import com.goblinengine.codex.CodexBridge

/** Ephemeral UI data, never a portable backup or a source of print progress. */
internal data class LinkedCodexItem(val heading: String, val category: String, val detail: String)
internal data class LinkedCodexPreview(
    val entries: List<LinkedCodexItem>,
    val notes: List<LinkedCodexItem>,
    val links: List<LinkedCodexItem>,
    val suggestions: List<LinkedCodexItem> = emptyList(),
    val scope: String = "",
    val truncated: Boolean = false,
) {
    companion object {
        const val ACTION = CodexBridge.ACTION_PREVIEW
        const val FILE_ID = CodexBridge.FILE_ID
        const val VERSION = CodexBridge.EXTRA_VERSION
        const val NONCE = CodexBridge.NONCE
        const val PAYLOAD = CodexBridge.PAYLOAD
        private const val MAX_BYTES = CodexBridge.MAX_BYTES
        fun decode(raw: String): LinkedCodexPreview {
            require(raw.toByteArray(Charsets.UTF_8).size <= MAX_BYTES)
            val root = JSONObject(raw)
            val version = root.get("version")
            require(version is Number && version.toDouble() == CodexBridge.VERSION.toDouble())
            fun field(obj: JSONObject, key: String, max: Int): String =
                (obj.get(key) as? String ?: error("Invalid preview field")).also { require(it.length <= max) }
            fun rows(key: String, parse: (JSONObject) -> LinkedCodexItem): List<LinkedCodexItem> {
                val array = root.getJSONArray(key)
                require(array.length() <= CodexBridge.MAX_ROWS)
                return List(array.length()) { parse(array.getJSONObject(it)) }
            }
            val entries = rows("entries") { LinkedCodexItem(field(it, "name", 500), field(it, "category", 100), "") }
            val notes = rows("notes") { LinkedCodexItem(field(it, "owner", 500), field(it, "kind", 50),
                listOf(field(it, "label", 100), field(it, "text", 12000)).filter(String::isNotBlank).joinToString("\n")) }
            val links = rows("links") { LinkedCodexItem(field(it, "source", 500) + " → " + field(it, "target", 500),
                field(it, "label", 100), field(it, "text", 12000)) }
            val suggestions = if (root.has("suggestions")) rows("suggestions") {
                LinkedCodexItem(field(it, "name", 500), field(it, "category", 100), field(it, "detail", 1000))
            } else emptyList()
            val scope = if (root.has("scope")) field(root, "scope", 500) else ""
            val truncated = if (root.has("truncated")) root.get("truncated") as? Boolean
                ?: error("Invalid truncation field") else false
            require(entries.size + notes.size + links.size + suggestions.size <= CodexBridge.MAX_ROWS)
            return LinkedCodexPreview(entries, notes, links, suggestions, scope, truncated)
        }
    }
}

@Composable
internal fun LinkedCodexPreviewDialog(preview: LinkedCodexPreview, onClose: () -> Unit, onEditInReader: () -> Unit) {
    var tab by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    val rows = when (tab) { 0 -> preview.entries; 1 -> preview.notes; 2 -> preview.links; else -> preview.suggestions }
    val filtered = rows.filter { listOf(it.heading, it.category, it.detail).any { value -> value.contains(query.trim(), ignoreCase = true) } }
    Dialog(onDismissRequest = onClose) {
        Surface(shape = MaterialTheme.shapes.large) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Linked Living Codex", style = MaterialTheme.typography.titleLarge)
                Text("Read-only · GoblinReader's approved spoiler-safe cache", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                if (preview.scope.isNotBlank()) Text("Shield on · " + preview.scope, style = MaterialTheme.typography.bodySmall)
                Text("Suggestions are generated from already revealed text, not saved journal entries. Your manual print journal stays separate.", style = MaterialTheme.typography.bodySmall)
                if (preview.truncated) Text("This preview is limited in size. Open GoblinReader to see the rest.", style = MaterialTheme.typography.bodySmall)
                ScrollableTabRow(selectedTabIndex = tab, edgePadding = 0.dp) {
                    listOf("Entries", "Notes", "Links", "Discover").forEachIndexed { index, label ->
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
