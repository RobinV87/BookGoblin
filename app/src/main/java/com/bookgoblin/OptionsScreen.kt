package com.bookgoblin

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun OptionsScreen(backupWarning: String, available: PublicBuild?, onOpen: (String) -> Unit) {
    val context = LocalContext.current
    val version = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "Unknown" }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        LibraryHeading("Settings", "Manage your library, backups and app.")
        Text("YOUR DATA", color = Muted, fontSize = 11.sp, letterSpacing = 1.5.sp)
        Surface(color = Panel, shape = RoundedCornerShape(14.dp)) {
            Column {
                OptionRow(Icons.Default.Backup, "Backup & restore", if (backupWarning.isBlank()) "Local snapshots and portable backups" else "Automatic backup needs attention") { onOpen("OptionsBackup") }
                if (syncAvailable() && context is android.app.Activity) {
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                    OptionRow(Icons.Default.Sync, "GoblinSync", "Local, NAS, Drive and optional self-hosted vaults") { openSync(context) }
                }
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                OptionRow(Icons.Default.MenuBook, "Artwork manager", "Scan and repair missing covers") { onOpen("OptionsArtwork") }
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                OptionRow(Icons.Default.MenuBook, "Library maintenance", "Find missing ISBNs and authors") { onOpen("OptionsMetadata") }
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                OptionRow(Icons.Default.LibraryAdd, "Import library", "Goodreads and StoryGraph CSV") { onOpen("OptionsImport") }
            }
        }
        Text("GOBLIN ECOSYSTEM", color = Muted, fontSize = 11.sp, letterSpacing = 1.5.sp)
        val sharing = remember { context.getSharedPreferences("catalogue_bridge", 0) }
        var shareCatalogue by remember { mutableStateOf(sharing.getBoolean("enabled", false)) }
        Surface(color = Panel, shape = RoundedCornerShape(14.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Share catalogue with GoblinReader", modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    Switch(checked = shareCatalogue, onCheckedChange = { value ->
                        if (sharing.edit().putBoolean("enabled", value).commit()) shareCatalogue = value
                    })
                }
                Text("Allow the signed GoblinReader app to discover your saved books and wishlist. Only catalogue metadata is shared, never notes, reading history, credentials or book files. Local device only.", color = Muted, fontSize = 12.sp)
            }
        }
        Text("APPLICATION", color = Muted, fontSize = 11.sp, letterSpacing = 1.5.sp)
        Surface(color = Panel, shape = RoundedCornerShape(14.dp)) {
            Column {
                OptionRow(Icons.Default.SystemUpdate, "App updates", if (available == null) "Installed version $version" else "Update available · ${available.name.ifBlank { "Build ${available.version}" }}", highlighted = available != null) { onOpen("OptionsUpdates") }
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                OptionRow(Icons.Default.Info, "About BookGoblin", "Version and local data information") { onOpen("OptionsAbout") }
            }
        }
        Text("Your library. Your data.", color = Muted, fontSize = 12.sp, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 12.dp))
    }
}

@Composable
private fun OptionRow(icon: ImageVector, title: String, subtitle: String, highlighted: Boolean = false, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Icon(icon, null, tint = Orange, modifier = Modifier.size(24.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = if (highlighted) Orange else Muted, fontSize = 12.sp)
        }
        Icon(Icons.Default.ChevronRight, null, tint = Muted)
    }
}

@Composable
internal fun OptionsPage(onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back to options") }
            Text("OPTIONS", color = Muted, fontSize = 11.sp, letterSpacing = 2.sp)
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
internal fun OptionsAbout() {
    val context = LocalContext.current
    val version = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "Unknown" }
    SectionTitle("About BookGoblin")
    Text("Version $version", color = Orange)
    Text("An offline-first personal reading library.")
    HorizontalDivider()
    Text("Your data", fontWeight = FontWeight.SemiBold)
    Text("Library records and local snapshots are stored on this device. Online metadata lookup and update checks use network services. Export a separate backup before uninstalling or clearing app data.", color = Muted)
}
