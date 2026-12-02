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

@Composable internal fun WishlistScreen(entries: List<Book>, message: String, onAdd: () -> Unit, onChange: (Book) -> Unit, onRemove: (Book) -> Unit, onAcquire: (Book) -> Unit, onAuthor: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    var sort by remember { mutableStateOf("Priority") }
    var filter by remember { mutableStateOf("Any") }
    var editing by remember { mutableStateOf<Book?>(null) }
    var removing by remember { mutableStateOf<Book?>(null) }
    val priorities = listOf("Must-have", "High", "Normal", "Low")
    val context = LocalContext.current
    fun money(cents: Long) = java.text.NumberFormat.getCurrencyInstance(java.util.Locale.GERMANY).format(cents / 100.0)
    val filtered = entries.filter { (filter == "Any" || it.priority == filter) && listOf(it.title,it.author,it.genre,it.series).any { v -> v.contains(query,true) } }
    val visible = when(sort) { "Title" -> filtered.sortedBy { it.title.lowercase() }; "Author" -> filtered.sortedBy { it.author.lowercase() }; "Price" -> filtered.sortedBy { if(it.priceCents < 0) Long.MAX_VALUE else it.priceCents }; else -> filtered.sortedBy { priorities.indexOf(it.priority).let { n -> if(n < 0) 2 else n } } }
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionTitle("Wishlist")
                Surface(color = Panel, shape = RoundedCornerShape(16.dp)) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column { Text("Wanted", color = Muted); Text(entries.size.toString(), style = MaterialTheme.typography.headlineSmall) }
                        Column { Text("Estimated total", color = Muted); Text(money(entries.filter { it.priceCents >= 0 }.sumOf { it.priceCents }), color = Orange, style = MaterialTheme.typography.headlineSmall) }
                    }
                }
                if (entries.any { it.priceCents < 0 }) Text("${entries.count { it.priceCents < 0 }} without a price", color = Muted)
                if (message.isNotBlank()) Text(message, color = Muted)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onAdd, modifier = Modifier.weight(1f)) { Icon(Icons.Default.Add, null); Spacer(Modifier.width(6.dp)); Text("Add wish") }
                    OutlinedButton(onClick = {
                        val share = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(android.content.Intent.EXTRA_TEXT, entries.joinToString("\n") { it.title + " · " + it.author + if (it.priceCents >= 0) " · " + money(it.priceCents) else "" })
                        }
                        context.startActivity(android.content.Intent.createChooser(share, "Share wishlist"))
                    }) { Text("Share") }
                }
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), placeholder = { Text("Search wishlist") }, leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) { LibraryChoice("Priority", filter, listOf("Any") + priorities, { filter = it }) }
                    Box(Modifier.weight(1f)) { LibraryChoice("Sort", sort, listOf("Priority", "Title", "Author", "Price"), { sort = it }) }
                }
            }
        }
        if (visible.isEmpty()) item { Text(if (entries.isEmpty()) "Your next adventure starts here. Add a book to your wishlist." else "No matching wishes.", color = Muted) }
        items(visible, key = { it.id }) { entry ->
            Surface(color = Panel, shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Top) {
                        Box(Modifier.width(76.dp).height(112.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF303030)), contentAlignment = Alignment.Center) {
                            if (entry.cover.isBlank()) Icon(Icons.Default.Book, contentDescription = "No cover", tint = Muted)
                            else AsyncImage(model = if (entry.cover.startsWith("https://")) entry.cover else File(entry.cover), contentDescription = "Cover of ${entry.title}", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(entry.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            if (entry.author.isNotBlank()) Text(entry.author + " ›", modifier = Modifier.clickable { onAuthor(entry.author) }.padding(vertical = 6.dp), color = Orange)
                            if (entry.series.isNotBlank()) Text(entry.series, color = Muted, style = MaterialTheme.typography.bodySmall)
                            Text(listOf(entry.priority, entry.preferredFormat).filter { it.isNotBlank() }.joinToString(" · "), color = Muted, style = MaterialTheme.typography.bodySmall)
                            Text(if (entry.priceCents >= 0) money(entry.priceCents) else "Price unknown", color = Orange, fontWeight = FontWeight.Bold)
                        }
                    }
                    HorizontalDivider(color = Color(0xFF383838))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Button(onClick = { onAcquire(entry) }, modifier = Modifier.weight(1f)) { Text("Acquired") }
                        IconButton(onClick = { editing = entry }) { Icon(Icons.Default.Edit, "Edit wish", tint = Orange) }
                        IconButton(onClick = { removing = entry }) { Icon(Icons.Default.Delete, "Remove wish", tint = Muted) }
                    }
                    if (entry.purchaseLink.startsWith("https://")) TextButton(onClick = { runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(entry.purchaseLink))) } }) { Text("Purchase link") }
                }
            }
        }
    }
    editing?.let { entry ->
        var priority by remember(entry.id) { mutableStateOf(entry.priority) }
        var price by remember(entry.id) { mutableStateOf(if(entry.priceCents < 0) "" else java.math.BigDecimal.valueOf(entry.priceCents,2).toPlainString()) }
        var link by remember(entry.id) { mutableStateOf(entry.purchaseLink) }
        var format by remember(entry.id) { mutableStateOf(entry.preferredFormat) }
        val cents = runCatching { price.replace(',','.').toBigDecimal().movePointRight(2).longValueExact() }.getOrNull()
        AlertDialog(onDismissRequest={editing=null},title={Text(entry.title)},text={Column(Modifier.verticalScroll(rememberScrollState())) {
            LibraryChoice("Priority",priority,priorities,{priority=it})
            LibraryChoice("Format",format,listOf("","Paperback","Hardcover","Ebook","Audiobook"),{format=it})
            OutlinedTextField(price,{price=it},label={Text("Estimated price (€)")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal))
            OutlinedTextField(link,{link=it},label={Text("HTTPS purchase link")})
        }},confirmButton={TextButton(enabled=(price.isBlank() || (cents != null && cents in 0L..100000000L)) && (link.isBlank() || link.startsWith("https://")),onClick={onChange(entry.copy(priority=priority,priceCents=cents ?: -1,purchaseLink=link.trim(),preferredFormat=format));editing=null}){Text("Save")}},dismissButton={TextButton(onClick={editing=null}){Text("Cancel")}})
    }
    removing?.let { entry -> AlertDialog(onDismissRequest={removing=null},title={Text("Remove wish?")},text={Text(entry.title)},confirmButton={TextButton(onClick={onRemove(entry);removing=null}){Text("Remove")}},dismissButton={TextButton(onClick={removing=null}){Text("Cancel")}}) }
}

