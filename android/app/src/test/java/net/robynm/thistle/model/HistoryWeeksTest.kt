package net.robynm.thistle.model

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

class HistoryWeeksTest {
    private val zone = ZoneOffset.UTC
    // A Wednesday.
    private val today = LocalDate.of(2026, 11, 25)

    private fun run(id: String, startedAt: String, completed: Boolean = true, timerId: String? = "t") =
        HistoryEntry(id, timerId, "T", "timer", startedAt, startedAt, 60, 60, 1.0, completed)

    @Test
    fun groupsByWeekNewestFirstWithLabels() {
        val weeks = groupByWeek(
            listOf(
                run("a", "2026-11-16T08:00:00.000Z"),
                run("b", "2026-11-24T08:00:00.000Z"),
                run("c", "2026-11-23T08:00:00.000Z"),
                run("d", "2026-11-02T08:00:00.000Z"),
            ),
            today, zone, DayOfWeek.MONDAY, Locale.US,
        )
        assertEquals(listOf("This week", "Last week", "Nov 2 – 8"), weeks.map { it.label })
        assertEquals(listOf("b", "c"), weeks[0].entries.map { it.id })
        assertEquals(120, weeks[0].totalSec)
    }

    @Test
    fun sundayStartMovesTheWeekBoundary() {
        // Sunday Nov 22 starts this week when weeks begin on Sunday.
        val weeks = groupByWeek(listOf(run("a", "2026-11-22T08:00:00.000Z")), today, zone, DayOfWeek.SUNDAY, Locale.US)
        assertEquals("This week", weeks.single().label)
    }

    @Test
    fun labelsSpanMonthsAndYears() {
        val thisWeek = LocalDate.of(2026, 11, 23)
        assertEquals("Sep 28 – Oct 4", weekLabel(LocalDate.of(2026, 9, 28), thisWeek, Locale.US))
        assertEquals("Dec 29 – Jan 4, 2026", weekLabel(LocalDate.of(2025, 12, 29), thisWeek, Locale.US))
    }

    @Test
    fun unreadableTimesGoLast() {
        val weeks = groupByWeek(listOf(run("a", "nonsense"), run("b", "2026-11-24T08:00:00.000Z")), today, zone, DayOfWeek.MONDAY, Locale.US)
        assertEquals(listOf("This week", "Earlier"), weeks.map { it.label })
    }

    @Test
    fun completedCountsSkipPartialAndQuickRuns() {
        val counts = completedCounts(listOf(run("a", "x"), run("b", "x"), run("c", "x", completed = false), run("d", "x", timerId = null)))
        assertEquals(mapOf("t" to 2), counts)
    }
}
