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
import androidx.lifecycle.lifecycleScope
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

class MainActivity : ComponentActivity() {
    private var syncUiEntered = false
    private var catalogueRequest by mutableStateOf<String?>(null)
    private fun receiveCatalogueRequest(request: android.content.Intent?) {
        catalogueRequest = if (request?.action == CatalogueWire.ACTION_OPEN)
            request.getStringExtra(CatalogueWire.EXTRA_ID)?.takeIf(CatalogueWire::validId) else null
    }
    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        receiveCatalogueRequest(intent)
    }
    override fun onDestroy() {
        super.onDestroy()
        if (syncUiEntered) { synchronized(LiveRestoreJournal) { BookSyncUi.active-- }; syncUiEntered = false }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        receiveCatalogueRequest(intent)
        synchronized(LiveRestoreJournal) { BookSyncUi.active++; syncUiEntered = true }
        initializeBookNetwork(applicationContext)
        val prefs = getSharedPreferences("bookgoblin", MODE_PRIVATE)
        val repository = BookRepository(applicationContext, prefs)
        val initial = try { LiveRestoreJournal.recover(applicationContext, prefs, repository::save); repository.load() } catch (_: Exception) { null }
        if (initial != null) lifecycleScope.launch(Dispatchers.IO) { queueSync(applicationContext) }
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Orange, onPrimary = Background, primaryContainer = Color(0xFF493622), onPrimaryContainer = Color(0xFFF4D5AB), secondary = Orange, onSecondary = Background, secondaryContainer = Color(0xFF493622), onSecondaryContainer = Color(0xFFF4D5AB), tertiary = Orange, onTertiary = Background, tertiaryContainer = Color(0xFF493622), onTertiaryContainer = Color(0xFFF4D5AB), background = Background, onBackground = Ink, surface = Panel, onSurface = Ink, surfaceVariant = Color(0xFF383027), onSurfaceVariant = Muted, outline = Color(0xFF88817A), outlineVariant = ShelfLine, surfaceContainer = Panel, surfaceContainerHigh = Color(0xFF30271E)), shapes = Shapes(extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(10.dp), medium = RoundedCornerShape(14.dp), large = RoundedCornerShape(16.dp), extraLarge = RoundedCornerShape(20.dp))) {
                if (initial == null) {
                    Box(Modifier.fillMaxSize().background(Background).padding(24.dp), contentAlignment = Alignment.Center) {
                        Text("Your library could not be opened. Existing data has been preserved.")
                    }
                } else {
                    App(initial, prefs, if (engineSnapshotsAvailable()) repository::exportDatabaseSnapshot else null,
                        catalogueRequest = catalogueRequest, onCatalogueHandled = { catalogueRequest = null }) { books -> repository.save(books) }
                }
            }
        }
    }
}


internal object BookSyncUi { var active = 0 }
