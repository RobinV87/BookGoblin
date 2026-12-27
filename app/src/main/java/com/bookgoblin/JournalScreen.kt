package com.bookgoblin

import android.os.Bundle
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import java.io.File
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.time.LocalDate
import java.time.YearMonth

@Composable internal fun JournalScreen(books: List<Book>, bookId: String?, onBack: () -> Unit, onUpdate: (String,List<JournalNote>) -> Unit) {
    var query by remember { mutableStateOf("") }
    var owner by remember { mutableStateOf<String?>(bookId) }
    var active by remember { mutableStateOf<String?>(null) }
    var choose by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf(false) }
    var reveal by remember { mutableStateOf(false) }
    var remove by remember { mutableStateOf(false) }
    var template by remember { mutableStateOf("Blank") }
    val context = LocalContext.current
    val currentBook = books.find { it.id == owner }
    val note = currentBook?.journal?.find { it.id == active }
    fun change(n: JournalNote) { currentBook?.let { b -> onUpdate(b.id,b.journal.map { if(it.id==n.id) n.copy(updated=System.currentTimeMillis()) else it }) } }
    fun create(b: Book, body: String = "", title: String = "") {
        val n=JournalNote(title=title,body=body,reference=if(b.progress>0) (if(b.type=="Audiobook") "Minute " else "Page ")+b.progress else "")
        onUpdate(b.id,b.journal+n); owner=b.id; active=n.id; preview=false; reveal=false; choose=false
    }
    fun close() { if(active!=null) { active=null; preview=false } else onBack() }
    BackHandler { close() }
    if(note!=null) {
        JournalWritingEditor(note, currentBook?.title.orEmpty(), preview, { preview=it }, reveal, { reveal=true },
            onClose={close()}, onChange={ if (it.spoiler != note.spoiler) reveal=false; change(it) }, onDelete={remove=true})
        if(remove) AlertDialog(onDismissRequest={remove=false},title={Text("Delete note?")},confirmButton={TextButton(onClick={currentBook?.let{onUpdate(it.id,it.journal.filterNot{n->n.id==note.id})};active=null;remove=false}){Text("Delete")}},dismissButton={TextButton(onClick={remove=false}){Text("Cancel")}})
    } else {
        LazyColumn(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                    LibraryHeading("Scriptorium", books.find { it.id == bookId }?.title ?: "Your reading notebooks", Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("Search notes, books and tags") }, leadingIcon = { Icon(Icons.Default.Search, null) },
                    trailingIcon = { if (query.isNotBlank()) IconButton(onClick = { query = "" }) { Icon(Icons.Default.Close, "Clear search") } })
                Spacer(Modifier.height(8.dp))
                Button(onClick = { choose = true }, enabled = books.any { bookId == null || it.id == bookId }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Add, null); Spacer(Modifier.width(6.dp)); Text("New journal entry")
                }
            }
            val scoped=books.filter{bookId==null || it.id==bookId}
            val notes=scoped.flatMap{b->b.journal.map{b to it}}.filter{(b,n)->listOf(b.title,n.title,n.tags,n.reference,if(n.spoiler) "" else n.body).any{it.contains(query,true)}}.sortedWith(compareByDescending<Pair<Book,JournalNote>>{it.second.pinned}.thenByDescending{it.second.updated})
            if (notes.isEmpty()) item {
                Surface(color = Panel, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, ShelfLine)) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(if (query.isBlank()) "A blank page" else "No matching entries", style = MaterialTheme.typography.titleLarge)
                        Text(if (query.isBlank()) "Save a thought, quotation or reflection from your reading." else "Try another search or clear the query.", color = Muted)
                    }
                }
            }
            items(notes,key={it.first.id+it.second.id}){(b,n)->Surface(color=Panel,shape=RoundedCornerShape(16.dp),border=BorderStroke(1.dp,ShelfLine),modifier=Modifier.fillMaxWidth().clickable{owner=b.id;active=n.id;preview=false;reveal=false}){Column(Modifier.padding(12.dp)){Text((if(n.pinned)"★ " else "")+n.title.ifBlank{"Untitled"},fontWeight=FontWeight.Bold);Text(b.title+" · "+n.reference,color=Muted);Text(if(n.spoiler)"Spoiler hidden" else n.body.take(140),maxLines=3,overflow=TextOverflow.Ellipsis);Text(n.tags,color=Orange)}}}
            items(scoped.filter{it.notes.isNotBlank() && it.journal.none{n->n.title=="Legacy notes"}}){b->TextButton(onClick={create(b,b.notes,"Legacy notes")}){Text("Copy existing notes: "+b.title)}}
        }
        if(choose) AlertDialog(onDismissRequest={choose=false},title={Text("New journal note")},text={Column(Modifier.heightIn(max=400.dp).verticalScroll(rememberScrollState())){
            LibraryChoice("Template",template,listOf("Blank","Review","Character","Lore","Study","Quote"),{template=it})
            books.filter{bookId==null||it.id==bookId}.forEach{b->TextButton(onClick={create(b,when(template){"Review"->"## Summary\n\n## Strengths\n\n## Final thoughts\n";"Character"->"## Background\n\n## Motivations\n\n## Development\n";"Lore"->"## Context\n\n## Connections\n";"Study"->"## Key concepts\n\n## Examples\n\n- [ ] Review\n";"Quote"->"> \n\n## Reflection\n";else->""},if(template=="Blank")"" else template)}){Text(b.title)}}
        }},confirmButton={TextButton(onClick={choose=false}){Text("Cancel")}})
    }
}
@Composable internal fun MarkdownPreview(body: String) {
    val context=LocalContext.current
    val html=remember(body) {
        val parser=org.commonmark.parser.Parser.builder().extensions(listOf(org.commonmark.ext.gfm.tables.TablesExtension.create())).build()
        org.commonmark.renderer.html.HtmlRenderer.builder().escapeHtml(true).sanitizeUrls(true).extensions(listOf(org.commonmark.ext.gfm.tables.TablesExtension.create())).build().render(parser.parse(body))
    }
    val styled=remember(html) { android.text.Html.fromHtml(html,android.text.Html.FROM_HTML_MODE_COMPACT) }
    androidx.compose.ui.viewinterop.AndroidView(factory={android.widget.TextView(it).apply{setTextColor(android.graphics.Color.WHITE);textSize=16f;setTextIsSelectable(true)}},update={it.text=styled},modifier=Modifier.fillMaxWidth())
}



@Composable
private fun JournalWritingEditor(note: JournalNote, bookTitle: String, preview: Boolean,
    onPreview: (Boolean) -> Unit, reveal: Boolean, onReveal: () -> Unit,
    onClose: () -> Unit, onChange: (JournalNote) -> Unit, onDelete: () -> Unit) {
    val context = LocalContext.current
    var metadata by remember(note.id) { mutableStateOf(false) }
    var menu by remember(note.id) { mutableStateOf(false) }
    var message by remember(note.id) { mutableStateOf("") }
    var editor by remember(note.id) { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(note.body)) }
    LaunchedEffect(note.body) {
        if (editor.text != note.body) editor = editor.copy(text = note.body,
            selection = androidx.compose.ui.text.TextRange(editor.selection.end.coerceIn(0, note.body.length)))
    }
    fun update(value: androidx.compose.ui.text.input.TextFieldValue) {
        editor = value
        if (value.text != note.body) onChange(note.copy(body = value.text))
    }
    fun format(prefix: String, suffix: String = "", placeholder: String = "") {
        val start = editor.selection.min
        val end = editor.selection.max
        val selected = editor.text.substring(start, end)
        val middle = selected.ifEmpty { placeholder }
        val insertion = prefix + middle + suffix
        val text = editor.text.replaceRange(start, end, insertion)
        val cursor = start + prefix.length
        update(androidx.compose.ui.text.input.TextFieldValue(text,
            androidx.compose.ui.text.TextRange(cursor, cursor + middle.length)))
    }
    val markdown = "# " + note.title + "\n\n" + note.reference + "\n\n" + note.body
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri ->
        if (uri != null) message = runCatching {
            context.contentResolver.openOutputStream(uri)?.use { it.write(markdown.toByteArray(Charsets.UTF_8)) }
                ?: error("Cannot open destination")
            "Markdown exported"
        }.getOrElse { "Export failed: " + (it.message ?: "Unknown error") }
    }
    Column(Modifier.fillMaxSize().imePadding().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back to notes", tint = Orange) }
            Column(Modifier.weight(1f)) {
                Text("SCRIPTORIUM", color = Orange, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Text(bookTitle, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text("Saved locally", color = Muted, fontSize = 11.sp)
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Note actions") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(if (note.pinned) "Unpin note" else "Pin note") }, onClick = { menu = false; onChange(note.copy(pinned = !note.pinned)) })
                    DropdownMenuItem(text = { Text(if (note.spoiler) "Remove spoiler flag" else "Mark as spoiler") }, onClick = { menu = false; onChange(note.copy(spoiler = !note.spoiler)) })
                    DropdownMenuItem(text = { Text("Share Markdown") }, onClick = {
                        menu = false
                        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                            type = "text/markdown"; putExtra(android.content.Intent.EXTRA_TEXT, markdown)
                        }
                        context.startActivity(android.content.Intent.createChooser(intent, "Share Markdown"))
                    })
                    DropdownMenuItem(text = { Text("Save .md file") }, onClick = {
                        menu = false; export.launch(note.title.ifBlank { "note" }.replace(Regex("[^\\p{L}\\p{N}_ -]"), "_") + ".md")
                    })
                    DropdownMenuItem(text = { Text("Delete note", color = MaterialTheme.colorScheme.error) }, onClick = { menu = false; onDelete() })
                }
            }
        }
        TextField(note.title, { onChange(note.copy(title = it)) }, Modifier.fillMaxWidth(),
            placeholder = { Text("Untitled note") }, singleLine = true,
            textStyle = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent, cursorColor = Orange))
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { metadata = !metadata }) { Text(if (metadata) "Hide details" else "Details  ▾", color = Orange) }
            Text(listOf(note.reference, note.tags).filter { it.isNotBlank() }.joinToString(" · "), Modifier.weight(1f), color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (metadata) {
            OutlinedTextField(note.reference, { onChange(note.copy(reference = it)) }, Modifier.fillMaxWidth(), label = { Text("Page / chapter / timestamp") }, singleLine = true)
            OutlinedTextField(note.tags, { onChange(note.copy(tags = it)) }, Modifier.fillMaxWidth(), label = { Text("Tags, comma separated") }, singleLine = true)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(false to "Write", true to "Preview").forEach { (mode, label) ->
                FilterChip(selected = preview == mode, onClick = { onPreview(mode) }, label = { Text(label) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Orange.copy(alpha = 0.18f), selectedLabelColor = Orange))
            }
        }
        if (!preview) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { format("# ", "", "Heading") }) { Text("H1") }
                TextButton(onClick = { format("## ", "", "Heading") }) { Text("H2") }
                IconButton(onClick = { format("**", "**", "bold") }) { Icon(Icons.Default.FormatBold, "Bold", tint = Orange) }
                IconButton(onClick = { format("*", "*", "italic") }) { Icon(Icons.Default.FormatItalic, "Italic", tint = Orange) }
                IconButton(onClick = { format("> ", "", "Quote") }) { Icon(Icons.Default.FormatQuote, "Quote", tint = Orange) }
                IconButton(onClick = { format("- ", "", "Item") }) { Icon(Icons.Default.FormatListBulleted, "List", tint = Orange) }
                TextButton(onClick = { format("- [ ] ", "", "Task") }) { Text("Task") }
                IconButton(onClick = { format("[", "](https://)", "Link") }) { Icon(Icons.Default.Link, "Link", tint = Orange) }
                TextButton(onClick = { format(Char(96).toString(), Char(96).toString(), "code") }) { Text("Code") }
                TextButton(onClick = { format("\n| Column | Value |\n| --- | --- |\n| ", " | Value |\n", "Item") }) { Text("Table") }
            }
            HorizontalDivider(color = Muted.copy(alpha = 0.25f))
            TextField(editor, { update(it) }, Modifier.fillMaxWidth().weight(1f),
                placeholder = { Text("Start writing…", color = Muted) },
                textStyle = MaterialTheme.typography.bodyLarge.copy(lineHeight = 26.sp),
                colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent, cursorColor = Orange))
        } else {
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 12.dp)) {
                if (note.spoiler && !reveal) TextButton(onClick = onReveal) { Text("Reveal spoiler") }
                else MarkdownPreview(note.body)
            }
        }
        HorizontalDivider(color = Muted.copy(alpha = 0.25f))
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(note.body.trim().split(Regex("\\s+")).count { it.isNotBlank() }.toString() + " words", color = Muted, fontSize = 12.sp)
            Spacer(Modifier.weight(1f))
            Text(if (message.isNotBlank()) message else listOfNotNull("Pinned".takeIf { note.pinned }, "Spoiler".takeIf { note.spoiler }, "Markdown").joinToString(" · "), color = Muted, fontSize = 12.sp)
        }
    }
}
