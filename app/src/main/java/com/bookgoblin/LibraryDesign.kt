package com.bookgoblin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate

internal val Brass = Color(0xFFE9BD80)
internal val ShelfLine = Color(0xFF493C30)
internal val Ink = Color(0xFFF4E9D9)
internal val Moss = Color(0xFFB7CAA0)

@Composable
internal fun LibraryHeading(title: String, subtitle: String? = null, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.headlineMedium.copy(fontFamily = FontFamily.Serif),
            color = Ink)
        subtitle?.let { Text(it, color = Muted, style = MaterialTheme.typography.bodyMedium) }
    }
}

@Composable
internal fun LibrarySection(title: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Serif), color = Ink)
        if (action != null) TextButton(onClick = onAction) { Text(action) }
    }
}

internal data class LibraryDay(val pages: Long, val minutes: Long, val finished: Int, val reading: Int)

internal fun libraryDay(books: List<Book>, day: LocalDate): LibraryDay {
    val owned = books.filterNot { it.wanted }
    val entries = owned.flatMap { it.history }.filter { it.date == day.toString() && it.amount > 0 }
    return LibraryDay(
        entries.filter { it.unit == "pages" }.sumOf { it.amount.toLong() },
        entries.filter { it.unit == "minutes" }.sumOf { it.amount.toLong() },
        owned.count { it.status == "Finished" }, owned.count { it.status == "Reading" }
    )
}

internal fun currentShelf(books: List<Book>): List<Book> =
    books.asReversed().filter { !it.wanted && it.status == "Reading" }
        .sortedByDescending { b -> b.history.maxOfOrNull { it.date } ?: "" }

internal fun bookProgressLabel(book: Book): String {
    val unit = if (book.type == "Audiobook") "min" else "pages"
    return if (book.total > 0) "${book.progress} / ${book.total} $unit" else "${book.progress} $unit logged"
}

@Composable
internal fun LibraryHome(
    books: List<Book>, wishlistCount: Int, favoriteAuthorsCount: Int,
    pageGoal: Int, minuteGoal: Int,
    onOpen: (Book) -> Unit, onLibrary: () -> Unit, onReading: () -> Unit,
    onAdd: () -> Unit, onScan: () -> Unit, onCollection: () -> Unit,
    onJournal: () -> Unit, onWishlist: () -> Unit, onAuthors: () -> Unit, onStats: () -> Unit,
    artworkNotice: @Composable () -> Unit
) {
    val today = LocalDate.now()
    val daily = remember(books, today) { libraryDay(books, today) }
    val reading = remember(books) { currentShelf(books) }
    val recent = remember(books) { books.asReversed().take(12) }
    val next = reading.firstOrNull()
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
        Modifier.widthIn(max = 840.dp).fillMaxSize(), contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 22.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("BOOKGOBLIN  /  THE LIBRARY", color = Brass, style = MaterialTheme.typography.labelSmall, letterSpacing = 1.6.sp)
                    LibraryHeading("Your reading life", "${books.size} in your library · ${daily.reading} currently reading")
                }
                FilledTonalIconButton(onClick = onScan) { Icon(Icons.Default.Search, "Scan ISBN barcode") }
            }
        }
        item {
            LibrarySection("Continue reading", if (reading.size > 1) "All reading" else null, onReading)
            Spacer(Modifier.height(6.dp))
            if (next != null) ReadingFeature(next) { onOpen(next) }
            else Surface(shape = RoundedCornerShape(20.dp), color = Panel, border = BorderStroke(1.dp, ShelfLine)) {
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("A new chapter awaits", style = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Serif))
                    Text("Mark a book as Reading to pick up where you left off.", color = Muted)
                    Button(onClick = if (books.isEmpty()) onAdd else onLibrary) { Text(if (books.isEmpty()) "Add your first book" else "Find your next read") }
                }
            }
        }
        if (reading.size > 1) item {
            LibrarySection("Also reading")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                items(reading.drop(1), key = { it.id }) { book ->
                    Column(Modifier.width(116.dp)) { BookCard(book) { onOpen(book) } }
                }
            }
        }
        item {
            LibrarySection("Today", "Insights", onStats)
            Surface(color = Panel, shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, ShelfLine)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    GoalLine("Pages read", daily.pages, pageGoal, Brass)
                    GoalLine("Minutes listened", daily.minutes, minuteGoal, Moss)
                    Text("Recorded activity only · ${daily.finished} books finished overall", color = Muted, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (recent.isNotEmpty()) item {
            LibrarySection("Recently added", "Library", onLibrary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                items(recent, key = { it.id }) { book ->
                    Column(Modifier.width(116.dp)) { BookCard(book) { onOpen(book) } }
                }
            }
        }
        item {
            LibrarySection("Your collection")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LibraryAction("Library", "${books.size} titles", Icons.Default.MenuBook, Modifier.weight(1f), onLibrary)
                LibraryAction("Collection", "Owned editions", Icons.Default.LibraryBooks, Modifier.weight(1f), onCollection)
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LibraryAction("Scriptorium", "${books.sumOf { it.journal.size }} notes", Icons.Default.Edit, Modifier.weight(1f), onJournal)
                LibraryAction("Wishlist", "$wishlistCount wanted", Icons.Default.FavoriteBorder, Modifier.weight(1f), onWishlist)
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LibraryAction("Authors", "$favoriteAuthorsCount favorites", Icons.Default.Person, Modifier.weight(1f), onAuthors)
                LibraryAction("Add a book", "Grow your shelves", Icons.Default.LibraryAdd, Modifier.weight(1f), onAdd)
            }
        }
        item { artworkNotice() }
    }
    }
}

@Composable
private fun ReadingFeature(book: Book, open: () -> Unit) {
    Surface(Modifier.fillMaxWidth(), color = Panel, shape = RoundedCornerShape(22.dp), border = BorderStroke(1.dp, ShelfLine)) {
        Column(Modifier.background(Brush.verticalGradient(listOf(Color(0xFF34271D), Panel))).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Cover(book, Modifier.width(104.dp).aspectRatio(.68f))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (book.type == "Audiobook") "NOW LISTENING" else "ON YOUR READING DESK", color = Brass, style = MaterialTheme.typography.labelSmall)
                    Text(book.title, style = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Serif), maxLines = 4, overflow = TextOverflow.Ellipsis)
                    Text(book.author.ifBlank { "Unknown author" }, color = Muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (book.total > 0) {
                        val fraction = (book.progress.toFloat() / book.total).coerceIn(0f, 1f)
                        LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth().height(5.dp), color = Brass, trackColor = ShelfLine)
                        Text("${(fraction * 100).toInt()}% complete", color = Brass, style = MaterialTheme.typography.labelMedium)
                    }
                    Text(bookProgressLabel(book), color = Muted, style = MaterialTheme.typography.bodySmall)
                }
            }
            Button(onClick = open, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                Text("Open book & log progress")
                Spacer(Modifier.width(8.dp))
                Icon(Icons.Default.ChevronRight, null, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun GoalLine(title: String, current: Long, goal: Int, color: Color) {
    val target = goal.coerceAtLeast(1)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(title, style = MaterialTheme.typography.bodyMedium)
        Text("$current / $target", color = color, style = MaterialTheme.typography.labelLarge)
    }
    LinearProgressIndicator(progress = { (current.toFloat() / target).coerceIn(0f, 1f) },
        modifier = Modifier.fillMaxWidth().height(5.dp), color = color, trackColor = ShelfLine)
}

@Composable
private fun LibraryAction(title: String, subtitle: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Surface(modifier.clickable(onClick = onClick), shape = RoundedCornerShape(14.dp), color = Panel,
        border = BorderStroke(1.dp, ShelfLine)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, null, tint = Brass, modifier = Modifier.size(22.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun ShelfStatusChips(selected: String, select: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (listOf("Any") + statuses).forEach { status ->
            FilterChip(selected = selected == status, onClick = { select(status) },
                label = { Text(if (status == "Any") "All books" else status) })
        }
    }
}

@Composable
internal fun ShelfListRow(book: Book, open: () -> Unit) {
    Surface(Modifier.fillMaxWidth().clickable(onClick = open), shape = RoundedCornerShape(14.dp), color = Panel,
        border = BorderStroke(1.dp, ShelfLine)) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Cover(book, Modifier.width(62.dp).aspectRatio(.68f))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(book.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(book.author.ifBlank { "Unknown author" }, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                Text(book.status + " · " + bookProgressLabel(book), color = Brass, style = MaterialTheme.typography.bodySmall)
                if (book.total > 0 && book.status == "Reading") LinearProgressIndicator(
                    progress = { (book.progress.toFloat() / book.total).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(4.dp), color = Brass, trackColor = ShelfLine)
            }
            Icon(Icons.Default.ChevronRight, null, tint = Muted)
        }
    }
}
