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

@Composable internal fun Hero() {
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val heroHeight = (configuration.screenHeightDp * 0.32f).coerceIn(200f, 260f).dp
    Box(Modifier.fillMaxWidth().height(heroHeight)) {
        Image(
            painterResource(R.drawable.goblin_library),
            contentDescription = "A goblin reading in a cozy library",
            contentScale = ContentScale.Crop,
            alignment = Alignment.TopCenter,
            modifier = Modifier.fillMaxSize()
        )
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
            0f to Color.Transparent, 0.48f to Color.Transparent,
            0.78f to Color(0x990D0906), 1f to Background
        )))
        Column(Modifier.align(Alignment.BottomCenter).padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("Book", color = Color(0xFFFFD8A7), fontSize = 34.sp, fontWeight = FontWeight.Black, letterSpacing = (-1.5).sp)
                Text("Goblin", color = Orange, fontSize = 34.sp, fontWeight = FontWeight.Black, letterSpacing = (-1.5).sp)
            }
            Text("READ  •  LISTEN  •  TRACK  •  COLLECT", color = Color(0xFFFFD5AC),
                fontSize = 10.sp, letterSpacing = 0.8.sp, textAlign = TextAlign.Center)
        }
    }
}

@Composable internal fun HomeTile(title: String, sub: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier = Modifier, featured: Boolean = false, click: () -> Unit) {
    Surface(modifier = modifier.heightIn(min = 100.dp).clickable(onClick = click),
        shape = RoundedCornerShape(16.dp),
        color = if (featured) Color(0xFF39200F) else Panel,
        border = BorderStroke(1.dp, if (featured) Orange else Color(0xFF403B37))) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(icon, null, tint = Orange, modifier = Modifier.size(28.dp))
            Spacer(Modifier.height(5.dp))
            Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp, textAlign = TextAlign.Center)
            Text(sub, color = Muted, fontSize = 11.sp, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
@Composable internal fun SectionTitle(s: String) { Text(s, fontSize = 21.sp, fontWeight = FontWeight.Bold) }
@Composable internal fun Empty(s: String) { Text(s, color = Muted, modifier = Modifier.padding(vertical = 24.dp)) }
@Composable internal fun Stat(label: String, value: String) { Surface(shape = RoundedCornerShape(14.dp), color = Panel, modifier = Modifier.fillMaxWidth(), border = BorderStroke(1.dp, Color(0xFF39332E))) { Row(Modifier.padding(20.dp), horizontalArrangement = Arrangement.SpaceBetween) { Text(label); Text(value, color = Orange, fontWeight = FontWeight.Bold) } } }
@Composable internal fun Cover(b: Book, modifier: Modifier = Modifier) {
    val context = LocalContext.current.applicationContext
    val coverData = key(b.cover) {
        val resolved by produceState<File?>(initialValue = null, b.cover, context, ArtworkRevision.value) {
            value = withContext(Dispatchers.IO) {
                when {
                    b.cover.startsWith("https://covers.openlibrary.org/") ->
                        CoverStorage.cached(context, b.cover)
                    b.cover.isNotBlank() && !b.cover.contains("://") -> File(b.cover).takeIf { it.isFile }
                    else -> null
                }
            }
        }
        resolved
    }
    Box(modifier.background(Brush.linearGradient(listOf(Color(0xFF63381B), Color(0xFF23170F), Color(0xFF16110D))), RoundedCornerShape(8.dp)).border(1.dp, Color(0xFF68442C), RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
        Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) { Icon(if (b.type == "Audiobook") Icons.Default.Headphones else Icons.Default.MenuBook, contentDescription = null, tint = Orange, modifier = Modifier.size(28.dp)); Spacer(Modifier.height(8.dp)); Text(b.title, color = Color(0xFFFFD4A2), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, fontSize = 12.sp, lineHeight = 14.sp, maxLines = 3, overflow = TextOverflow.Ellipsis) }
        if (coverData != null) AsyncImage(model = coverData, contentDescription = "Cover of ${b.title}", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)))
    }
}
@Composable internal fun BookCard(b: Book, click: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClick = click), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Cover(b, Modifier.fillMaxWidth().aspectRatio(.68f))
        Spacer(Modifier.height(2.dp))
        Text(b.title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(b.author.ifBlank { "Unknown author" }, color = Muted, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (!b.wanted) {
            Text(b.status, color = if (b.status == "Finished") Moss else Brass, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (b.status == "Reading" && b.total > 0) LinearProgressIndicator(
                progress = { (b.progress.toFloat() / b.total).coerceIn(0f,1f) },
                modifier = Modifier.fillMaxWidth().height(4.dp), color = Brass, trackColor = ShelfLine)
        }
    }
}
@Composable internal fun BookRow(b: Book, click: () -> Unit) { Surface(Modifier.fillMaxWidth().clickable(onClick = click), shape = RoundedCornerShape(14.dp), color = Panel, border = BorderStroke(1.dp, Color(0xFF40372F))) { Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) { Cover(b, Modifier.width(68.dp).height(96.dp)); Spacer(Modifier.width(14.dp)); Column(Modifier.weight(1f)) { Text(b.title, fontWeight = FontWeight.Bold); Text(b.author.ifBlank { "Unknown author" }, color = Muted); Spacer(Modifier.height(10.dp)); LinearProgressIndicator(progress = { if (b.total > 0) (b.progress.toFloat() / b.total).coerceIn(0f, 1f) else 0f }, modifier = Modifier.fillMaxWidth().height(6.dp), color = Orange); Text(if (b.total > 0) "${b.progress} / ${b.total}" else "${b.progress} logged", color = Muted, fontSize = 12.sp) }; Icon(Icons.Default.ChevronRight, null, tint = Orange) } } }


internal fun tags(value: String) = value.split(",").map { it.trim() }.filter { it.isNotBlank() }
@Composable internal fun LibraryChoice(label: String, value: String, options: List<String>, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
            Text("$label: $value", modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Icon(Icons.Default.ArrowDropDown, null)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, modifier = Modifier.heightIn(max = 320.dp)) {
            options.distinct().forEach { option -> DropdownMenuItem(text = { Text(option) }, onClick = { onSelect(option); expanded = false }) }
        }
    }
}

