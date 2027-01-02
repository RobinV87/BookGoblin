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

@Composable internal fun ReadingAnalytics(books: List<Book>, prefs: android.content.SharedPreferences, wishlist: List<Book>, onExplore: (String, List<Book>) -> Unit, onOpen: (Book) -> Unit, listState: androidx.compose.foundation.lazy.LazyListState, onHoard: () -> Unit = {}) {
    val today = LocalDate.now()
    val entries = remember(books, today) { AnalyticsEngine.entries(books, today) }
    val days = entries.map { it.second }.toSet()
    var period by remember { mutableStateOf("30 days") }
    var unit by remember { mutableStateOf("pages") }
    var pageGoal by remember { mutableIntStateOf(prefs.getInt("analyticsPageGoal", 20).coerceIn(1, 10000)) }
    var minuteGoal by remember { mutableIntStateOf(prefs.getInt("analyticsMinuteGoal", 30).coerceIn(1, 10000)) }
    var editGoals by remember { mutableStateOf(false) }
    var pg by remember { mutableStateOf("") }
    var mg by remember { mutableStateOf("") }
    val start = when (period) { "7 days" -> today.minusDays(6); "This year" -> today.withDayOfYear(1); "All time" -> entries.minOfOrNull { it.second } ?: today; else -> today.minusDays(29) }
    val selected = entries.filter { !it.second.isBefore(start) }
    val pages = selected.filter { it.third.unit == "pages" }.sumOf { it.third.amount.toLong() }
    val minutes = selected.filter { it.third.unit == "minutes" }.sumOf { it.third.amount.toLong() }
    val active = selected.map { it.second }.distinct().size
    val finished = books.count { it.status == "Finished" }
    val ratings = books.filter { it.rating in 1..5 }
    val streaks = AnalyticsEngine.streaks(days, today)
    val longest = streaks.longest
    val streak = streaks.current
    val todayPages = entries.filter { it.second == today && it.third.unit == "pages" }.sumOf { it.third.amount.toLong() }
    val todayMinutes = entries.filter { it.second == today && it.third.unit == "minutes" }.sumOf { it.third.amount.toLong() }
    val chartDays = if (period == "7 days") 7 else 30
    val daily = (0 until chartDays).map { offset -> today.minusDays((chartDays - 1 - offset).toLong()) }.map { day -> entries.filter { it.second == day && it.third.unit == unit }.sumOf { it.third.amount.toLong() } }
    val maxBar = daily.maxOrNull()?.coerceAtLeast(1L) ?: 1L
    val genres = books.flatMap { tags(it.genre).distinctBy { g -> g.lowercase() } }.groupingBy { it.lowercase() }.eachCount().entries.sortedByDescending { it.value }.take(8)
    val authors = books.flatMap { tags(it.author).distinctBy { a -> a.lowercase() } }.groupingBy { it.lowercase() }.eachCount().entries.sortedByDescending { it.value }.take(5)
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), state = listState, verticalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(vertical = 20.dp)) {
        item { LibraryHeading("Reading insights", "Recorded activity, daily goals and collection trends. Tap a collection statistic to explore.") }
         item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { AnalyticsTile("Library", books.size.toString(), Modifier.weight(1f).clickable { onExplore("Library", books) }); AnalyticsTile("Finished", finished.toString(), Modifier.weight(1f).clickable { onExplore("Finished", books.filter { it.status == "Finished" }) }); AnalyticsTile("Reading", books.count { it.status == "Reading" }.toString(), Modifier.weight(1f).clickable { onExplore("Reading", books.filter { it.status == "Reading" }) }) } }
        item { AnalyticsPanel("Collection completion") { Text(if (books.isEmpty()) "0%" else "${finished * 100 / books.size}%", color = Orange, fontSize = 28.sp, fontWeight = FontWeight.Bold); LinearProgressIndicator(progress = { if (books.isEmpty()) 0f else finished.toFloat()/books.size }, modifier = Modifier.fillMaxWidth().height(6.dp), color = Orange, trackColor = Color(0xFF383838)); statuses.forEach { label -> AnalyticsBar(label, books.count { it.status == label }, books.size) { onExplore(label, books.filter { it.status == label }) } } } }
        item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { AnalyticsTile("Pages logged", books.filter { it.type != "Audiobook" }.sumOf { it.progress.toLong() }.toString(), Modifier.weight(1f)); AnalyticsTile("Audio logged", "${books.filter { it.type == "Audiobook" }.sumOf { it.progress.toLong() } / 60}h", Modifier.weight(1f)) } }
        item { LibraryChoice("Activity period", period, listOf("7 days", "30 days", "This year", "All time"), { period = it }) }
        item { ComicCompanionPanel(periodLabel = period, bookPages = pages, listeningMinutes = minutes) }
        item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { AnalyticsTile("Recorded pages", pages.toString(), Modifier.weight(1f)); AnalyticsTile("Listening", "${minutes / 60}h ${minutes % 60}m", Modifier.weight(1f)) } }
        item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { AnalyticsTile("Active days", active.toString(), Modifier.weight(1f)); AnalyticsTile("Pages / active day", if (active == 0) "0" else (pages / active).toString(), Modifier.weight(1f)) } }
        item { AnalyticsPanel("Reading activity · last $chartDays days") {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("pages", "minutes").forEach { label -> FilterChip(unit == label, { unit = label }, label = { Text(label.replaceFirstChar { it.uppercase() }) }) } }
            Text("Peak: $maxBar $unit".takeIf { daily.any { it > 0 } } ?: "No activity recorded", color = Muted)
            Row(Modifier.fillMaxWidth().height(100.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) { daily.forEach { value -> Box(Modifier.weight(1f).fillMaxHeight(if (value == 0L) 0.02f else (value.toFloat()/maxBar).coerceIn(0.03f, 1f)).background(if (value == 0L) Muted.copy(alpha = 0.2f) else Orange, RoundedCornerShape(2.dp))) } }
            Row { Text(today.minusDays((chartDays - 1).toLong()).toString(), color = Muted, fontSize = 11.sp); Spacer(Modifier.weight(1f)); Text("Today", color = Muted, fontSize = 11.sp) }
        } }
        item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { AnalyticsTile("Current streak", "$streak ${if (streak == 1) "day" else "days"}", Modifier.weight(1f)); AnalyticsTile("Best streak", "$longest ${if (longest == 1) "day" else "days"}", Modifier.weight(1f)) } }
        item { AnalyticsPanel("Activity calendar · 12 weeks") {
            val first = today.minusDays(83)
            repeat(7) { row -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) { repeat(12) { col -> val day = first.plusDays((col * 7 + row).toLong()); Box(Modifier.weight(1f).aspectRatio(1f).clickable { onExplore(day.toString(), entries.filter { it.second == day }.map { it.first }.distinctBy { it.id }) }.background(if (day in days) Orange else Muted.copy(alpha = 0.12f), RoundedCornerShape(3.dp))) } } }
            Text("Orange = recorded reading or listening · ${days.size} active days overall", color = Muted, fontSize = 12.sp)
        } }
        item { AnalyticsPanel("Daily goals") {
            Text("Pages · $todayPages / $pageGoal"); LinearProgressIndicator(progress = { (todayPages.toFloat()/pageGoal).coerceIn(0f,1f) }, modifier = Modifier.fillMaxWidth().height(6.dp), color = Orange, trackColor = Color(0xFF383838))
            Text("Listening · $todayMinutes / $minuteGoal min"); LinearProgressIndicator(progress = { (todayMinutes.toFloat()/minuteGoal).coerceIn(0f,1f) }, modifier = Modifier.fillMaxWidth().height(6.dp), color = Orange, trackColor = Color(0xFF383838))
            TextButton(onClick = { pg = pageGoal.toString(); mg = minuteGoal.toString(); editGoals = true }) { Text("Edit goals") }
        } }
        item { AnalyticsPanel("Hoard Value") { Text("Optional collection appraisal", color = Muted); TextButton(onClick = onHoard) { Text("Appraise your hoard") } } }
        item { AnalyticsPanel("Wishlist") { Text("${wishlist.size} wanted books", color = Orange); Text(java.text.NumberFormat.getCurrencyInstance(java.util.Locale.GERMANY).format(wishlist.filter { it.priceCents >= 0 }.sumOf { it.priceCents } / 100.0) + " estimated · ${wishlist.count { it.priceCents < 0 }} unpriced", color = Muted) } }
        item { AnalyticsPanel("Owned formats") { ownershipFormats.forEach { label -> AnalyticsBar(label,books.count { label in it.ownedFormats },books.size) { onExplore(label, books.filter { label in it.ownedFormats }) } } } }
        item { AnalyticsPanel("Library by language") { books.groupingBy { it.language }.eachCount().entries.sortedByDescending { it.value }.forEach { AnalyticsBar(bookLanguageName(it.key), it.value, books.size) { onExplore(bookLanguageName(it.key), books.filter { b -> b.language == it.key }) } }; if (books.isEmpty()) Text("No books recorded.", color = Muted) } }
        item { AnalyticsPanel("Library breakdown") { categories.forEach { label -> AnalyticsBar(label, books.count { it.type == label }, books.size) { onExplore(label, books.filter { it.type == label }) } } } }
        item { AnalyticsPanel("Favorite genres by collection size") { if (genres.isEmpty()) Text("No genres recorded.", color = Muted); genres.forEach { AnalyticsBar(it.key.replaceFirstChar { c -> c.uppercase() }, it.value, books.size) { onExplore(it.key, books.filter { b -> tags(b.genre).any { g -> g.equals(it.key, true) } }) } }; Text("Books can belong to multiple genres.", color = Muted, fontSize = 12.sp) } }
        item { AnalyticsPanel("Most collected authors") { if (authors.isEmpty()) Text("No authors recorded.", color = Muted); authors.forEach { AnalyticsBar(books.asSequence().flatMap { b -> tags(b.author).asSequence() }.firstOrNull { name -> name.equals(it.key, ignoreCase = true) } ?: it.key, it.value, books.size) { onExplore(it.key, books.filter { b -> tags(b.author).any { a -> a.equals(it.key, true) } }) } } } }
        item { AnalyticsPanel("Ratings") { Text(if (ratings.isEmpty()) "No ratings yet" else java.lang.String.format(java.util.Locale.getDefault(), "%.1f / 5 · %d rated", ratings.map { it.rating }.average(), ratings.size), color = Orange); (5 downTo 1).forEach { n -> AnalyticsBar("$n ${if (n == 1) "star" else "stars"}", ratings.count { it.rating == n }, ratings.size) { onExplore("$n stars", books.filter { it.rating == n }) } } } }
        item { AnalyticsPanel("Publication decades") { val decades = books.filter { it.year > 0 }.groupingBy { it.year / 10 * 10 }.eachCount().toSortedMap(); if (decades.isEmpty()) Text("No publication years recorded.", color = Muted); decades.forEach { (year, count) -> AnalyticsBar("${year}s", count, books.size) { onExplore("${year}s", books.filter { it.year > 0 && it.year / 10 * 10 == year }) } }; AnalyticsBar("Unknown publication years", books.count { it.year <= 0 }, books.size) { onExplore("Unknown publication years", books.filter { it.year <= 0 }) } } }
        item { AnalyticsPanel("Recent reading") { val recent = entries.sortedByDescending { it.second }.take(15); if (recent.isEmpty()) Text("No reading history yet.", color = Muted); recent.forEach { (book, day, entry) -> Column(Modifier.fillMaxWidth().clickable { onOpen(book) }.padding(vertical = 6.dp)) { Text("${book.title} · +${entry.amount} ${entry.unit}"); Text(day.toString(), color = Muted, fontSize = 12.sp) } } } }
        item { Text("Collection totals reflect current saved progress. Activity, streaks and goals use recorded history only; earlier reading is not backfilled. Deleting a book removes its history.", color = Muted, fontSize = 12.sp) }
    }
    if (editGoals) AlertDialog(onDismissRequest = { editGoals = false }, title = { Text("Daily reading goals") }, text = { Column { OutlinedTextField(pg, { pg = it }, label = { Text("Pages per day") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)); OutlinedTextField(mg, { mg = it }, label = { Text("Minutes per day") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)) } }, confirmButton = { TextButton(enabled = (pg.toIntOrNull() ?: 0) in 1..10000 && (mg.toIntOrNull() ?: 0) in 1..10000, onClick = { pageGoal = pg.toInt(); minuteGoal = mg.toInt(); prefs.edit().putInt("analyticsPageGoal", pageGoal).putInt("analyticsMinuteGoal", minuteGoal).apply(); editGoals = false }) { Text("Save") } }, dismissButton = { TextButton(onClick = { editGoals = false }) { Text("Cancel") } })
}
@Composable internal fun AnalyticsTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, color = Panel, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, ShelfLine)) { Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) { Text(value, color = Orange, fontSize = 22.sp, fontWeight = FontWeight.Bold); Text(label, color = Muted, fontSize = 12.sp) } }
}
@Composable internal fun AnalyticsPanel(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(color = Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(), border = BorderStroke(1.dp, ShelfLine)) { Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) { Text(title, fontWeight = FontWeight.Bold, fontSize = 17.sp); content() } }
}
@Composable internal fun AnalyticsBar(label: String, count: Int, total: Int, onClick: (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable { onClick() } else Modifier).padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically) { Text(label, Modifier.weight(1f)); Text(count.toString(), color = Orange); if (onClick != null) Icon(Icons.Default.ChevronRight, "Explore $label", tint = Orange) }
    LinearProgressIndicator(progress = { if (total == 0) 0f else (count.toFloat()/total).coerceIn(0f,1f) }, modifier = Modifier.fillMaxWidth().height(6.dp), color = Orange, trackColor = Color(0xFF383838))
}
}
