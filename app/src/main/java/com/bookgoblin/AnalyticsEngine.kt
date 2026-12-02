package com.bookgoblin

import java.time.LocalDate

internal object AnalyticsEngine {
    fun entries(books: List<Book>, today: LocalDate): List<Triple<Book, LocalDate, ReadingEntry>> {
    val entries = books.flatMap { b -> b.history.mapNotNull { e -> runCatching { LocalDate.parse(e.date) }.getOrNull()?.takeIf { !it.isAfter(today) && e.amount > 0 }?.let { Triple(b, it, e) } } }
        return entries
    }

    data class Streaks(val current: Int, val longest: Int)

    fun streaks(days: Set<LocalDate>, today: LocalDate): Streaks {
        val ordered = days.sorted()
        var longest = 0
        var run = 0
        var previous: LocalDate? = null
        ordered.forEach { day -> run = if (previous?.plusDays(1) == day) run + 1 else 1; longest = maxOf(longest, run); previous = day }
        var cursor = if (today in days) today else today.minusDays(1)
        var streak = 0
        while (cursor in days) { streak++; cursor = cursor.minusDays(1) }
        return Streaks(streak, longest)
    }

    data class Snapshot(
        val days: Set<LocalDate>, val pages: Long, val minutes: Long, val active: Int,
        val finished: Int, val ratings: List<Book>, val streaks: Streaks,
        val todayPages: Long, val todayMinutes: Long, val chartDays: Int, val daily: List<Long>,
        val genres: List<Map.Entry<String, Int>>, val authors: List<Map.Entry<String, Int>>,
        val statusCounts: Map<String, Int>, val typeCounts: Map<String, Int>,
        val formatCounts: Map<String, Int>, val ratingCounts: Map<Int, Int>,
        val decades: Map<Int, Int>, val unknownYears: Int, val loggedPages: Long,
        val loggedMinutes: Long, val wishlistCents: Long, val unpriced: Int,
        val recent: List<Triple<Book, LocalDate, ReadingEntry>>
    )

    fun snapshot(books: List<Book>, wishlist: List<Book>, today: LocalDate, period: String, unit: String): Snapshot {
        val entries = entries(books, today)
        val days = entries.map { it.second }.toSet()
        val start = when (period) {
            "7 days" -> today.minusDays(6)
            "This year" -> today.withDayOfYear(1)
            "All time" -> entries.minOfOrNull { it.second } ?: today
            else -> today.minusDays(29)
        }
        val selected = entries.filter { !it.second.isBefore(start) }
        fun total(rows: List<Triple<Book, LocalDate, ReadingEntry>>, unit: String) =
            rows.filter { it.third.unit == unit }.sumOf { it.third.amount.toLong() }
        val chartDays = if (period == "7 days") 7 else 30
        val byDay = entries.filter { it.third.unit == unit }.groupingBy { it.second }
            .fold(0L) { sum, entry -> sum + entry.third.amount }
        val daily = List(chartDays) { byDay[today.minusDays((chartDays - 1 - it).toLong())] ?: 0L }
        fun ranked(field: (Book) -> String, limit: Int) = books.flatMap { book ->
            field(book).split(",").map { it.trim() }.filter { it.isNotBlank() }
                .map { it.lowercase() }.distinct()
        }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(limit)
        val ratings = books.filter { it.rating in 1..5 }
        val statuses = books.groupingBy { it.status }.eachCount()
        val todayEntries = entries.filter { it.second == today }
        return Snapshot(days, total(selected, "pages"), total(selected, "minutes"),
            selected.map { it.second }.distinct().size, statuses["Finished"] ?: 0, ratings,
            streaks(days, today), total(todayEntries, "pages"), total(todayEntries, "minutes"),
            chartDays, daily, ranked({ it.genre }, 8), ranked({ it.author }, 5), statuses,
            books.groupingBy { it.type }.eachCount(),
            books.flatMap { it.ownedFormats }.groupingBy { it }.eachCount(),
            ratings.groupingBy { it.rating }.eachCount(),
            books.filter { it.year > 0 }.groupingBy { it.year / 10 * 10 }.eachCount().toSortedMap(),
            books.count { it.year == 0 }, books.filter { it.type != "Audiobook" }.sumOf { it.progress.toLong() },
            books.filter { it.type == "Audiobook" }.sumOf { it.progress.toLong() },
            wishlist.filter { it.priceCents >= 0 }.sumOf { it.priceCents }, wishlist.count { it.priceCents < 0 },
            entries.sortedByDescending { it.second }.take(15))
    }
}
