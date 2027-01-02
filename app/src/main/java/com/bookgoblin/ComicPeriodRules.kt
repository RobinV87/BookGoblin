package com.bookgoblin

import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

internal enum class ComicCompanionPeriod(val wire: String, val label: String) {
    WEEK("WEEK", "7 days"), MONTH("MONTH", "30 days"), YEAR("YEAR", "This year"), ALL("ALL", "All time");
    companion object {
        fun forLabel(label: String) = entries.firstOrNull { it.label == label } ?: MONTH
    }
}
internal data class ComicCompanionBucket(val label: String, val pages: Long, val issues: Long)
internal data class ComicPeriodReport(
    val period: ComicCompanionPeriod, val today: LocalDate, val zone: ZoneId,
    val summary: ComicCompanionSummary, val activeDays: Long, val uniqueEditionPages: Long,
    val buckets: List<ComicCompanionBucket>, val limitedYears: Boolean
)
internal object ComicPeriodRules {
    fun decode(version: Int, requested: ComicCompanionPeriod, returned: String?,
               todayRaw: String?, zoneRaw: String?, summary: ComicCompanionSummary?,
               activeDays: Long, coverage: Long, labels: List<String>?, pages: List<Long>?,
               issues: List<Long>?, limitedYears: Boolean): ComicPeriodReport? = runCatching {
        require(version == 1 && returned == requested.wire && summary != null)
        require(todayRaw != null && todayRaw.length <= 16 && zoneRaw != null && zoneRaw.length <= 100)
        val today = LocalDate.parse(todayRaw)
        val zone = ZoneId.of(zoneRaw)
        require(today == LocalDate.now(zone))
        require(activeDays in 0L..summary.sessions && coverage in 0L..summary.pages)
        require((summary.sessions == 0L) == (activeDays == 0L) && (summary.pages == 0L) == (coverage == 0L))
        require(labels != null && pages != null && issues != null)
        require(labels.size <= 30 && labels.size == pages.size && labels.size == issues.size)
        require(pages.all { it in 0L..summary.pages } && issues.all { it in 0L..summary.finished })
        require(labels.all { it.length in 1..16 })
        val expected = when (requested) {
            ComicCompanionPeriod.WEEK, ComicCompanionPeriod.MONTH -> {
                val n = if (requested == ComicCompanionPeriod.WEEK) 7 else 30
                require(activeDays <= n.toLong())
                (0 until n).map { today.minusDays((n - 1 - it).toLong()).toString() }
            }
            ComicCompanionPeriod.YEAR -> {
                require(activeDays <= today.dayOfYear.toLong())
                (1..today.monthValue).map { YearMonth.of(today.year, it).toString() }
            }
            ComicCompanionPeriod.ALL -> {
                require(labels.size <= 12)
                val years = labels.map { it.toInt().also { n -> require(n in 1..today.year) } }
                require(years == years.distinct().sorted())
                require(labels == years.map { it.toString() })
                if (limitedYears) require(labels.size == 12)
                labels
            }
        }
        require(labels == expected)
        require(!limitedYears || requested == ComicCompanionPeriod.ALL)
        if (limitedYears) require(pages.sum() <= summary.pages && issues.sum() <= summary.finished)
        else require(pages.sum() == summary.pages && issues.sum() == summary.finished)
        ComicPeriodReport(requested, today, zone, summary, activeDays, coverage,
            labels.indices.map { ComicCompanionBucket(labels[it], pages[it], issues[it]) }, limitedYears)
    }.getOrNull()
}
