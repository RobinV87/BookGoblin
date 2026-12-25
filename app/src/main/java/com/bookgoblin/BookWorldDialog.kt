package com.bookgoblin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.goblinengine.journal.JournalRules as J

private val codexEntityCategories = listOf("Character", "Location", "Faction", "Organisation", "Object", "Species", "Concept", "Other")
private data class WorldEdit(val kind: String, val owner: String? = null, val old: WorldRecord? = null)

@Composable
internal fun BookWorldDialog(book: Book, onClose: () -> Unit, onSave: (String, String) -> Unit) {
    var reveal by remember(book.id, BookWorld.edition(book), book.progress) { mutableStateOf(false) }
    var confirmReveal by remember { mutableStateOf(false) }
    var selected by remember(book.id) { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var tab by remember { mutableStateOf("Overview") }
    var category by remember { mutableStateOf<String?>(null) }
    var edit by remember(book.id, BookWorld.edition(book), book.progress) { mutableStateOf<WorldEdit?>(null) }
    var remove by remember(book.id, BookWorld.edition(book), book.progress) { mutableStateOf<WorldRecord?>(null) }
    var error by remember { mutableStateOf("") }
    val parsed = remember(book.id, book.codex) { runCatching { BookWorld.decode(book.id, book.codex) } }
    val rows = parsed.getOrNull().orEmpty()
    val visible = BookWorld.visible(book, rows, reveal)
    val entries = visible.filter { it.kind == J.ENTITY }.sortedBy { it.entityName.lowercase() }
    val byId = entries.associateBy { it.id }
    val notes = visible.filter { it.kind in J.kinds }.sortedByDescending { it.modified }
    val links = visible.filter { it.kind == J.RELATIONSHIP }.sortedByDescending { it.modified }
    val profile = selected?.let { byId[it] }
    val unit = if (book.type == "Audiobook") "minute" else "page"
    fun matches(vararg values: String) = query.isBlank() || values.any { it.contains(query.trim(), true) }
    fun save(raw: String) {
        onSave(book.codex, raw)
        error = ""
    }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().padding(16.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Living Codex", style = MaterialTheme.typography.headlineSmall)
                    TextButton(onClick = onClose) { Text("Close") }
                }
                Text(book.title, style = MaterialTheme.typography.titleMedium)
                Text(if (reveal) "Whole book · spoilers visible" else "Spoiler shield · $unit ${book.progress}",
                    color = if (reveal) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                Text("Manual journal for this edition. Separate from any linked EPUB journal.")
                if (parsed.isFailure) {
                    Text("This journal could not be validated. No records will be replaced.", color = MaterialTheme.colorScheme.error)
                } else {
                    Row {
                        TextButton(onClick = { if (reveal) { reveal = false; selected = null; edit = null; remove = null } else confirmReveal = true }) {
                            Text(if (reveal) "Enable shield" else "Reveal whole book…")
                        }
                        TextButton(onClick = { edit = WorldEdit(J.ENTITY) }) { Text("+ Create entry") }
                    }
                    if (profile == null) {
                        run {
                            Row(Modifier.horizontalScroll(rememberScrollState())) {
                                listOf("Overview", "Entries", "Relationships", "Journal").forEach { value ->
                                    FilterChip(selected = tab == value, onClick = { tab = value; category = null }, label = { Text(value) },
                                        modifier = Modifier.padding(end = 4.dp))
                                }
                            }
                        }
                        OutlinedTextField(query, { query = it }, label = { Text("Search visible content") }, singleLine = true,
                            modifier = Modifier.fillMaxWidth())
                    }
                    if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
                    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (profile != null) {
                            TextButton(onClick = { selected = null }) { Text("Back to wiki") }
                            Text(profile.entityName, style = MaterialTheme.typography.headlineMedium)
                            Text(profile.label)
                            TextButton(onClick = { edit = WorldEdit(J.ENTITY, old = profile) }) { Text("Edit name/category") }
                            Text("Personal records", style = MaterialTheme.typography.titleMedium)
                            Row {
                                TextButton(onClick = { edit = WorldEdit(J.NOTE, profile.id) }) { Text("+ Add record") }
                                TextButton(enabled = entries.size > 1, onClick = { edit = WorldEdit(J.RELATIONSHIP, profile.id) }) { Text("+ Link entry") }
                            }
                        }
                        if (profile == null && tab == "Overview" && query.isBlank()) {
                            Text("${entries.size} entries · ${links.size} relationships · ${notes.size} records")
                            Text("Explore your world", style = MaterialTheme.typography.titleMedium)
                            entries.groupBy { it.label.lowercase() }.values.forEach { group ->
                                OutlinedButton(onClick = { category = group.first().label; tab = "Entries" }, modifier = Modifier.fillMaxWidth()) {
                                    Text("${group.first().label} · ${group.size}")
                                }
                            }
                            if (entries.isEmpty()) Text("Create a character, location or other entry to begin.")
                            Text("Recently edited", style = MaterialTheme.typography.titleMedium)
                        }
                        if (profile == null && tab == "Entries" && category != null) {
                            TextButton(onClick = { category = null }) { Text("All categories") }
                        }
                        if (profile == null && tab in listOf("Overview", "Entries")) {
                            val found = entries.filter { (category == null || it.label.equals(category, true)) && matches(it.entityName, it.label) }
                            val shown = if (tab == "Overview") found.sortedByDescending { it.modified }.take(6) else found
                            shown.forEach { row ->
                                OutlinedButton(onClick = { selected = row.id }, modifier = Modifier.fillMaxWidth()) {
                                    Text(row.entityName + " · " + row.label)
                                }
                            }
                        }
                        if (profile != null || tab == "Journal" || tab == "Overview" && query.isNotBlank()) {
                            notes.filter { (profile == null || it.entityId == profile.id) &&
                                (profile != null || matches(byId[it.entityId]?.entityName.orEmpty(), it.text, it.label, J.kinds[it.kind].orEmpty())) }.forEach { row ->
                                ElevatedCard(Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(12.dp)) {
                                        Text((if (profile == null) byId[row.entityId]?.entityName.orEmpty() + " · " else "") +
                                            J.kinds[row.kind].orEmpty() + if (row.label.isNotBlank()) " · " + row.label else "")
                                        Text(row.text)
                                        Text(if (row.wholeBookOnly) "Whole book" else "$unit ${row.boundary?.position ?: 0}")
                                        Row {
                                            TextButton(onClick = { edit = WorldEdit(row.kind, row.entityId, row) }) { Text("Edit") }
                                            TextButton(onClick = { remove = row }) { Text("Delete") }
                                            if (profile == null) TextButton(onClick = { selected = row.entityId }) { Text("Open entry") }
                                        }
                                    }
                                }
                            }
                        }
                        if (profile != null || tab == "Relationships" || tab == "Overview" && query.isNotBlank()) {
                            Text("Relationships", style = MaterialTheme.typography.titleMedium)
                            links.filter { (profile == null || profile.id in listOf(it.entityId, it.targetId)) &&
                                (profile != null || matches(byId[it.entityId]?.entityName.orEmpty(), byId[it.targetId]?.entityName.orEmpty(), it.label, it.text)) }.forEach { row ->
                                ElevatedCard(Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(12.dp)) {
                                        Text("${byId[row.entityId]?.entityName} ${row.label} ${byId[row.targetId]?.entityName}")
                                        if (row.text.isNotBlank()) Text(row.text)
                                        TextButton(onClick = { selected = if (profile?.id == row.targetId) row.entityId else row.targetId }) { Text("Open connected entry") }
                                        Row {
                                            TextButton(onClick = { edit = WorldEdit(J.RELATIONSHIP, row.entityId, row) }) { Text("Edit") }
                                            TextButton(onClick = { remove = row }) { Text("Delete") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (confirmReveal) AlertDialog(onDismissRequest = { confirmReveal = false }, title = { Text("Reveal future information?") },
        text = { Text("This may reveal later notes or records from a different edition. New or edited records in this mode stay hidden by the shield.") },
        confirmButton = { TextButton(onClick = { reveal = true; confirmReveal = false }) { Text("Reveal") } },
        dismissButton = { TextButton(onClick = { confirmReveal = false }) { Text("Cancel") } })
    edit?.takeIf { request -> (request.old == null || request.old in visible) && (request.owner == null || byId.containsKey(request.owner)) }?.let { request ->
        // Reset the editor on a scope change. Hidden endpoints cannot be saved.
        key(request, book.progress, BookWorld.edition(book), reveal) {
            WorldRecordEditor(request, entries, onClose = { edit = null }) { kind, value, label, target ->
                try {
                    save(BookWorld.put(book, rows, reveal, request.old, request.owner, kind, value, label, target))
                    edit = null
                } catch (_: Exception) { error = "Could not save this record. Check its fields and current reading scope."; throw IllegalArgumentException("Invalid or outdated record") }
            }
        }
    }
    remove?.takeIf { it in visible }?.let { row ->
        AlertDialog(onDismissRequest = { remove = null }, title = { Text("Delete record?") },
            text = { Text("This removes only the selected record, not its connected entries.") },
            confirmButton = { TextButton(onClick = {
                runCatching { save(BookWorld.remove(book, rows, reveal, row)) }.onFailure { error = "Could not delete record." }
                remove = null
            }) { Text("Delete") } }, dismissButton = { TextButton(onClick = { remove = null }) { Text("Cancel") } })
    }
}

@Composable
private fun WorldRecordEditor(request: WorldEdit, entries: List<WorldRecord>, onClose: () -> Unit,
                              onSave: (String, String, String, String) -> Unit) {
    var kind by remember { mutableStateOf(request.kind) }
    var text by remember { mutableStateOf(request.old?.text.orEmpty()) }
    var label by remember { mutableStateOf(request.old?.label.orEmpty()) }
    var target by remember { mutableStateOf(request.old?.targetId.orEmpty()) }
    var error by remember { mutableStateOf(false) }
    AlertDialog(onDismissRequest = onClose, title = { Text(if (request.old == null) "New Codex record" else "Edit Codex record") },
        text = {
            Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (request.kind in J.kinds && request.old == null) J.kinds.forEach { (k, name) ->
                    FilterChip(selected = kind == k, onClick = { kind = k; label = "" }, label = { Text(name) })
                }
                if (kind == J.ENTITY) codexEntityCategories.forEach { name ->
                    FilterChip(selected = label == name, onClick = { label = name }, label = { Text(name) })
                }
                if (kind in listOf(J.ENTITY, J.ATTRIBUTE, J.RELATIONSHIP)) OutlinedTextField(label, { label = it.take(J.MAX_LABEL) },
                    label = { Text(when(kind) { J.ENTITY -> "Category (custom allowed)"; J.ATTRIBUTE -> "Attribute name"; else -> "Relationship type" }) },
                    modifier = Modifier.fillMaxWidth())
                if (kind == J.RELATIONSHIP) {
                    Text("Connect to")
                    entries.filter { it.id != request.owner && (request.old == null || request.old.targetId == it.id) }.forEach { row ->
                        FilterChip(selected = target == row.id, onClick = { target = row.id }, label = { Text(row.entityName) })
                    }
                }
                OutlinedTextField(text, { text = it.take(if (kind == J.ENTITY) J.MAX_ENTITY_NAME else J.MAX_TEXT) },
                    label = { Text(when(kind) { J.ENTITY -> "Name"; J.RELATIONSHIP -> "Explanation (optional)"; else -> "Your text" }) },
                    modifier = Modifier.fillMaxWidth())
                if (error) Text("Check required fields and reading scope.", color = MaterialTheme.colorScheme.error)
            }
        }, confirmButton = { TextButton(onClick = {
            try { onSave(kind, text, label, target) } catch (_: Exception) { error = true }
        }) { Text("Save") } }, dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } })
}
