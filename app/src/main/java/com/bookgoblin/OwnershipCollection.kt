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

@Composable internal fun OwnershipCollection(books: List<Book>, onBack: () -> Unit, onOpen: (Book) -> Unit) {
    var format by remember { mutableStateOf("All") }
    var query by remember { mutableStateOf("") }
    val physical=setOf("Paperback","Hardcover","Physical (other)")
    val digital=setOf("EPUB","PDF","Kindle","Audiobook","Other digital")
    fun matches(b:Book,f:String)=when(f) {
        "All" -> true
        "Physical" -> b.ownedFormats.any { it in physical }
        "Digital" -> b.ownedFormats.any { it in digital }
        "Multiple formats" -> b.ownedFormats.size>1
        "Unspecified" -> b.ownedFormats.isEmpty()
        else -> f in b.ownedFormats
    }
    val visible=books.filter { matches(it,format) && (it.title.contains(query,true)||it.author.contains(query,true)) }.sortedBy{it.title.lowercase()}
    LazyColumn(Modifier.fillMaxSize().padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(10.dp),contentPadding=PaddingValues(bottom=24.dp)){
        item { Row(verticalAlignment=Alignment.CenterVertically){IconButton(onClick=onBack){Icon(Icons.AutoMirrored.Filled.ArrowBack,"Back")};SectionTitle("My Collection")} }
        item { Text("One library, every format you own.",color=Muted) }
        item { Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){AnalyticsTile("Physical",books.count{matches(it,"Physical")}.toString(),Modifier.weight(1f));AnalyticsTile("Digital",books.count{matches(it,"Digital")}.toString(),Modifier.weight(1f))} }
        item { Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){AnalyticsTile("Multiple formats",books.count{matches(it,"Multiple formats")}.toString(),Modifier.weight(1f));AnalyticsTile("Unspecified",books.count{matches(it,"Unspecified")}.toString(),Modifier.weight(1f))} }
        item { LibraryChoice("Owned format",format,listOf("All","Physical","Digital","Multiple formats","Unspecified")+ownershipFormats,{format=it}) }
        item { OutlinedTextField(query,{query=it},Modifier.fillMaxWidth(),label={Text("Search collection")},singleLine=true) }
        item { Text("${visible.size} books",color=Orange) }
        if(visible.isEmpty()) item { Text("No matching books. Edit a book to specify the formats you own.",color=Muted) }
        items(visible,key={it.id}){b->Column { BookRow(b){onOpen(b)};Text(b.ownedFormats.sorted().joinToString(" · ").ifBlank{"Ownership not specified"},color=Muted,fontSize=12.sp,modifier=Modifier.padding(start=8.dp)) }}
    }
}

