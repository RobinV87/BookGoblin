package com.bookgoblin

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun BookDetailScreen(
    book: Book, favoriteAuthor: Boolean, metadataBusy: Boolean, metadataStatus: String,
    onBack: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit,
    onAuthor: () -> Unit, onFavoriteAuthor: () -> Unit, onSeries: () -> Unit,
    onRefresh: () -> Unit, onJournal: () -> Unit, onCodexSave: (String, String) -> Unit, onProgress: (Int, String) -> Unit
) {
    var tab by remember(book.id) { mutableIntStateOf(0) }
    var expanded by remember(book.id) { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var progressDialog by remember(book.id) { mutableStateOf(false) }
    var codexOpen by remember(book.id) { mutableStateOf(false) }
    val readerFraction = if (book.type != "Audiobook" && !book.wanted) ReaderProgressSync(book) else null
    val unit = if (book.type == "Audiobook") "minutes" else "pages"
    val fraction = if (book.total > 0) (book.progress.toFloat() / book.total).coerceIn(0f,1f) else 0f
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            Text("Book details", color = Ink, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, "Edit book") }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "More options") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Refresh metadata") }, enabled = !metadataBusy, onClick = { menu = false; onRefresh() })
                    DropdownMenuItem(text = { Text("Delete book", color = MaterialTheme.colorScheme.error) }, onClick = { menu = false; onDelete() })
                }
            }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Top) {
                    Cover(book, Modifier.width(116.dp).aspectRatio(.68f))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        if (book.series.isNotBlank()) Text(book.series + if (book.seriesNumber > 0) " · #"+book.seriesNumber else "", color = Orange, fontSize = 12.sp, modifier = Modifier.clickable(onClick = onSeries))
                        Text(book.title, style = MaterialTheme.typography.headlineSmall.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Serif), color = Ink)
                        Text(book.author.ifBlank { "Unknown author" }, color = Orange, modifier = Modifier.clickable(enabled = book.author.isNotBlank(), onClick = onAuthor))
                        Text(listOfNotNull(book.type, book.year.takeIf { it > 0 }?.toString(), book.total.takeIf { it > 0 }?.let { "$it $unit" }).joinToString(" · "), color = Muted, fontSize = 12.sp)
                        Text(if (book.rating > 0) "★".repeat(book.rating.coerceIn(0,5)) + "☆".repeat(5-book.rating.coerceIn(0,5)) else "Not rated", color = if (book.rating > 0) Orange else Muted, fontSize = 13.sp)
                        Surface(color = Panel, shape = RoundedCornerShape(6.dp)) { Text(book.status, color = Orange, modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp), fontSize = 12.sp) }
                        if (book.favorite) Text("♥ Favorite", color = Orange, fontSize = 12.sp)
                    }
                }
            }
            item {
                Surface(color = Panel, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth(), border = androidx.compose.foundation.BorderStroke(1.dp, ShelfLine)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(if (book.type == "Audiobook") "Listening progress" else "Reading progress", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            Text(if (book.total > 0) "${(fraction * 100).toInt()}%" else "—", color = Orange, style = MaterialTheme.typography.titleLarge)
                        }
                        if (book.total > 0) LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth().height(6.dp), color = Orange)
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("${book.progress} / ${book.total.takeIf { it > 0 } ?: "?"} $unit", color = Muted, fontSize = 12.sp)
                            if (book.total > 0) Text("${(book.total-book.progress).coerceAtLeast(0)} remaining", color = Muted, fontSize = 12.sp)
                        }
                        if (readerFraction != null) {
                            val estimate = estimatedReaderPages(readerFraction, book.total)
                            Text("GoblinReader: ${(readerFraction * 100).toInt()}%" + (estimate?.let { " · approx. page $it" } ?: ""), color = Muted, fontSize = 12.sp)
                            Text("Check your edition and log the actual page below. Reader estimates do not change your manual Codex boundary.", color = Muted, fontSize = 12.sp)
                        }
                        Button(onClick = { progressDialog = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp)) {
                            Text(when(book.status) { "Want to read" -> "Start reading"; "On hold" -> "Resume reading"; else -> "Log progress" })
                        }
                    }
                }
            }
            if (book.type != "Audiobook" && !book.wanted) item { ReaderLinkPanel(book.id, book.title, book.author, book.isbn, book.total) }
            item {
                Surface(color = Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(), border = androidx.compose.foundation.BorderStroke(1.dp, ShelfLine)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Your reading companions", style = MaterialTheme.typography.titleMedium)
                        OutlinedButton(onClick = onJournal, modifier = Modifier.fillMaxWidth()) { Text("Scriptorium · ${book.journal.size} notes") }
                        OutlinedButton(onClick = { codexOpen = true }, modifier = Modifier.fillMaxWidth()) { Text("Open Living Codex") }
                    }
                }
            }
            item {
                TabRow(selectedTabIndex = tab, containerColor = Background, contentColor = Orange) {
                    listOf("Overview", "Journal", "History").forEachIndexed { index, label -> Tab(selected = tab == index, onClick = { tab = index }, text = { Text(label) }) }
                }
            }
            when (tab) {
                0 -> {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            LibrarySection("About this book")
                            Text(book.description.ifBlank { "No description saved." }, color = Muted, maxLines = if (expanded) Int.MAX_VALUE else 4, overflow = TextOverflow.Ellipsis)
                            if (book.description.isNotBlank()) TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Show less" else "Read full synopsis") }
                            if (book.description.isBlank()) TextButton(onClick = onRefresh, enabled = !metadataBusy) { Text("Look up description") }
                            if (metadataBusy || metadataStatus.isNotBlank()) Text(metadataStatus, color = Muted, fontSize = 12.sp)
                        }
                    }
                    item {
                        HorizontalDivider()
                        Spacer(Modifier.height(12.dp))
                        LibrarySection("Edition details")
                        DetailFact("Format", book.type)
                        DetailFact("Published", book.year.takeIf { it > 0 }?.toString() ?: "Unknown")
                        DetailFact("Length", book.total.takeIf { it > 0 }?.let { "$it $unit" } ?: "Unknown")
                        DetailFact("Ownership", book.ownedFormats.sorted().joinToString(", ").ifBlank { "Not specified" })
                        if (book.isbn.isNotBlank()) DetailFact("ISBN", book.isbn)
                        if (book.language.isNotBlank()) DetailFact("Language", bookLanguageName(book.language))
                        if (book.publisher.isNotBlank()) DetailFact("Publisher", book.publisher)
                        if (book.translator.isNotBlank()) DetailFact("Translator", book.translator)
                        if (book.originalTitle.isNotBlank()) DetailFact("Original title", book.originalTitle)
                        if (book.genre.isNotBlank()) DetailFact("Genre", book.genre)
                        if (book.lists.isNotBlank()) DetailFact("Lists", book.lists)
                    }
                    if (book.author.isNotBlank()) item {
                        HorizontalDivider()
                        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f).clickable(onClick = onAuthor)) {
                                Text(book.author, fontWeight = FontWeight.SemiBold)
                                Text("Explore more by this author", color = Muted, fontSize = 12.sp)
                            }
                            IconButton(onClick = onFavoriteAuthor) { Icon(if (favoriteAuthor) Icons.Default.Star else Icons.Default.StarBorder, if (favoriteAuthor) "Remove favorite author" else "Favorite author", tint = Orange) }
                        }
                    }
                }
                1 -> {
                    item {
                        SectionTitle("Notes")
                        Text(book.notes.ifBlank { "No notes yet." }, color = Muted)
                        Spacer(Modifier.height(8.dp))
                        SectionTitle("Scriptorium")
                        Text("${book.journal.size} journal entries", color = Muted)
                        OutlinedButton(onClick = onJournal, modifier = Modifier.fillMaxWidth()) { Text("Open notebook") }
                    }
                }
                2 -> {
                    item { SectionTitle("Reading history"); if (book.history.isEmpty()) Text("No recorded progress yet.", color = Muted) }
                    items(book.history.asReversed()) { entry ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                            Text(entry.date, color = Muted, modifier = Modifier.weight(1f))
                            Text("+${entry.amount} ${entry.unit}", color = Orange)
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }
    if (codexOpen) BookWorldDialog(book, onClose = { codexOpen = false }, onSave = onCodexSave)
    if (progressDialog) QuickProgressDialog(book, onDismiss = { progressDialog = false }, onSave = { value, status -> onProgress(value, status); progressDialog = false })
}

@Composable
private fun DetailFact(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, color = Muted, modifier = Modifier.weight(0.4f), fontSize = 13.sp)
        Text(value, modifier = Modifier.weight(0.6f), fontSize = 13.sp)
    }
}

@Composable
private fun QuickProgressDialog(book: Book, onDismiss: () -> Unit, onSave: (Int, String) -> Unit) {
    var input by remember(book.id) { mutableStateOf(book.progress.toString()) }
    var status by remember(book.id) { mutableStateOf(if (book.status in listOf("Want to read", "On hold")) "Reading" else book.status) }
    val value = input.toIntOrNull()
    val valid = value != null && value >= 0 && (book.total == 0 || value <= book.total) && (status != "Finished" || book.total == 0 || value == book.total)
    val unit = if (book.type == "Audiobook") "minutes" else "pages"
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Update reading progress") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = input, onValueChange = { input = it }, label = { Text("Total $unit completed") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), isError = !valid, modifier = Modifier.fillMaxWidth())
            if (!valid) Text(if (status == "Finished" && book.total > 0) "Finished requires ${book.total} $unit." else if (book.total > 0) "Enter 0–${book.total}." else "Enter a non-negative whole number.", color = MaterialTheme.colorScheme.error)
            statuses.forEach { option ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { status = option; if (option == "Finished" && book.total > 0) input = book.total.toString() }) {
                    RadioButton(selected = status == option, onClick = { status = option; if (option == "Finished" && book.total > 0) input = book.total.toString() })
                    Text(option)
                }
            }
        }
    }, confirmButton = { TextButton(enabled = valid, onClick = { value?.let { onSave(it, if (book.total > 0 && it == book.total) "Finished" else status) } }) { Text("Save progress") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}
