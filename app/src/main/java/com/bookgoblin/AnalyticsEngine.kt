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
}
