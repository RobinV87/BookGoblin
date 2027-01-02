package com.bookgoblin

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class ComicPeriodRulesTest {
    private val zone = ZoneId.of("UTC")
    private val today = LocalDate.now(zone)
    private val labels = (0..6).map { today.minusDays((6-it).toLong()).toString() }
    private val summary = ComicCompanionSummary(2, 6, 1, 1)
    private fun decode(returned: String = "WEEK", dates: List<String> = labels,
                       pages: List<Long> = listOf(0,0,0,0,0,3,3),
                       issues: List<Long> = listOf(0,0,0,0,0,0,1),
                       days: Long = 2, unique: Long = 3, limited: Boolean = false) =
        ComicPeriodRules.decode(1, ComicCompanionPeriod.WEEK, returned, today.toString(), zone.id,
            summary, days, unique, dates, pages, issues, limited)
    @Test fun validatesPeriodAndExactAggregateCounts() {
        assertNotNull(decode())
        assertNull(decode(returned = "ALL"))
        assertNull(decode(dates = labels.reversed()))
        assertNull(decode(pages = listOf(0,0,0,0,0,3,4)))
        assertNull(decode(issues = listOf(0,0,0,0,0,1,1)))
        assertNull(decode(days = 3))
        assertNull(decode(unique = 7))
        assertNull(decode(limited = true))
    }
}
