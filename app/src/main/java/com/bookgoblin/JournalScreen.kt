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
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically) { TextButton(onClick={close()}) { Text("← Notes") }; Spacer(Modifier.weight(1f)); Text("Saved locally",color=Muted,fontSize=12.sp) }
            Text(currentBook?.title.orEmpty(),color=Orange)
            Row { FilterChip(!preview,{preview=false},label={Text("Markdown")}); Spacer(Modifier.width(8.dp)); FilterChip(preview,{preview=true},label={Text("Preview")}) }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                if(!preview) {
                    OutlinedTextField(note.title,{change(note.copy(title=it))},Modifier.fillMaxWidth(),label={Text("Title")})
                    OutlinedTextField(note.reference,{change(note.copy(reference=it))},Modifier.fillMaxWidth(),label={Text("Page / chapter / timestamp")})
                    OutlinedTextField(note.tags,{change(note.copy(tags=it))},Modifier.fillMaxWidth(),label={Text("Tags, comma separated")})
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        listOf("H1" to "\n# Heading\n","H2" to "\n## Heading\n","Bold" to "**bold**","Italic" to "*italic*","Quote" to "\n> Quote\n","List" to "\n- Item\n","Task" to "\n- [ ] Task\n","Code" to ("\n"+Char(96)+"code"+Char(96)+"\n"),"Table" to "\n| Column | Value |\n| --- | --- |\n| Item | Value |\n").forEach { (label,insert) -> TextButton(onClick={change(note.copy(body=note.body+insert))}){Text(label)} }
                    }
                    OutlinedTextField(note.body,{change(note.copy(body=it))},Modifier.fillMaxWidth(),label={Text("Markdown note")},minLines=12)
                } else {
                    if(note.spoiler && !reveal) TextButton(onClick={reveal=true}){Text("Reveal spoiler")}
                    else MarkdownPreview(note.body)
                }
                Row(verticalAlignment=Alignment.CenterVertically) { Checkbox(note.pinned,{change(note.copy(pinned=it))}); Text("Pinned"); Checkbox(note.spoiler,{change(note.copy(spoiler=it));reveal=false}); Text("Spoiler") }
                Text(note.body.trim().split(Regex("\\s+")).count { it.isNotBlank() }.toString()+" words",color=Muted)
            }
            Row { TextButton(onClick={
                val share=android.content.Intent(android.content.Intent.ACTION_SEND).apply { type="text/markdown";putExtra(android.content.Intent.EXTRA_TEXT,"# "+note.title+"\n\n"+note.reference+"\n\n"+note.body) };context.startActivity(android.content.Intent.createChooser(share,"Export Markdown"))
            }){Text("Share Markdown")}; TextButton(onClick={remove=true}){Text("Delete")} }
            val export=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri -> if(uri!=null) runCatching { context.contentResolver.openOutputStream(uri)?.use { it.write(("# "+note.title+"\n\n"+note.reference+"\n\n"+note.body).toByteArray(Charsets.UTF_8)) } } }
            TextButton(onClick={export.launch(note.title.ifBlank{"note"}.replace(Regex("[^\\p{L}\\p{N}_ -]"),"_")+".md")}){Text("Save .md file")}
        }
        if(remove) AlertDialog(onDismissRequest={remove=false},title={Text("Delete note?")},confirmButton={TextButton(onClick={currentBook?.let{onUpdate(it.id,it.journal.filterNot{n->n.id==note.id})};active=null;remove=false}){Text("Delete")}},dismissButton={TextButton(onClick={remove=false}){Text("Cancel")}})
    } else {
        LazyColumn(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            item { TextButton(onClick=onBack){Text("← Back")};SectionTitle("Scriptorium");Text(books.find{it.id==bookId}?.title ?: "All book notebooks",color=Muted)
                OutlinedTextField(query,{query=it},Modifier.fillMaxWidth(),label={Text("Search notes, books and tags")})
                TextButton(onClick={choose=true}){Text("+ New note")}
            }
            val scoped=books.filter{bookId==null || it.id==bookId}
            val notes=scoped.flatMap{b->b.journal.map{b to it}}.filter{(b,n)->listOf(b.title,n.title,n.tags,n.reference,if(n.spoiler) "" else n.body).any{it.contains(query,true)}}.sortedWith(compareByDescending<Pair<Book,JournalNote>>{it.second.pinned}.thenByDescending{it.second.updated})
            items(notes,key={it.first.id+it.second.id}){(b,n)->Surface(color=Panel,shape=RoundedCornerShape(12.dp),modifier=Modifier.fillMaxWidth().clickable{owner=b.id;active=n.id;preview=false;reveal=false}){Column(Modifier.padding(12.dp)){Text((if(n.pinned)"★ " else "")+n.title.ifBlank{"Untitled"},fontWeight=FontWeight.Bold);Text(b.title+" · "+n.reference,color=Muted);Text(if(n.spoiler)"Spoiler hidden" else n.body.take(140),maxLines=3,overflow=TextOverflow.Ellipsis);Text(n.tags,color=Orange)}}}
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

