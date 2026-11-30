// Groups History by calendar week for the History tab, and formats when a run happened.
// Pure: the caller passes today, the time zone and the first day of the week (the
// phone's locale decides that, Sunday or Monday).
package net.robynm.thistle.model

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

data class HistoryWeek(val start: LocalDate, val label: String, val entries: List<HistoryEntry>) {
    val totalSec get() = entries.sumOf { it.elapsedSec }
}

private fun startedDate(e: HistoryEntry, zone: ZoneId): LocalDate? =
    runCatching { Instant.parse(e.startedAt).atZone(zone).toLocalDate() }.getOrNull()

// Newest week first, newest run first within a week. Entries with an unreadable time
// go in a last group labelled "Earlier".
fun groupByWeek(
    history: List<HistoryEntry>,
    today: LocalDate,
    zone: ZoneId,
    firstDay: DayOfWeek,
    locale: Locale = Locale.getDefault(),
): List<HistoryWeek> {
    val thisWeek = today.with(TemporalAdjusters.previousOrSame(firstDay))
    val sorted = history.sortedByDescending { it.startedAt }
    val byStart = linkedMapOf<LocalDate?, MutableList<HistoryEntry>>()
    for (e in sorted) {
        val start = startedDate(e, zone)?.with(TemporalAdjusters.previousOrSame(firstDay))
        byStart.getOrPut(start) { mutableListOf() } += e
    }
    val dated = byStart.filterKeys { it != null }.map { (start, entries) ->
        HistoryWeek(start!!, weekLabel(start, thisWeek, locale), entries)
    }.sortedByDescending { it.start }
    val undated = byStart[null]?.let { listOf(HistoryWeek(LocalDate.MIN, "Earlier", it)) } ?: emptyList()
    return dated + undated
}

// "This week", "Last week", "Nov 17 – 23", "Dec 29 – Jan 4", with the year when it
// isn't this year's.
fun weekLabel(start: LocalDate, thisWeek: LocalDate, locale: Locale = Locale.getDefault()): String {
    if (start == thisWeek) return "This week"
    if (start == thisWeek.minusWeeks(1)) return "Last week"
    val end = start.plusDays(6)
    val month = DateTimeFormatter.ofPattern("MMM d", locale)
    val day = DateTimeFormatter.ofPattern("d", locale)
    val sameYear = start.year == thisWeek.year && end.year == thisWeek.year
    val range = "${month.format(start)} – ${(if (start.month == end.month) day else month).format(end)}"
    return if (sameYear) range else "$range, ${end.year}"
}

// "Today, 7:30 AM", "Yesterday, 6:05 PM", "Mon, Nov 17, 7:30 AM", with the year when it
// isn't this year's. Like the PWA's fmtWhen.
fun fmtWhen(iso: String, today: LocalDate, zone: ZoneId, locale: Locale = Locale.getDefault()): String {
    val at = runCatching { Instant.parse(iso).atZone(zone) }.getOrNull() ?: return ""
    val time = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale).format(at)
    val days = ChronoUnit.DAYS.between(at.toLocalDate(), today)
    if (days == 0L) return "Today, $time"
    if (days == 1L) return "Yesterday, $time"
    val pattern = if (at.year == today.year) "EEE, MMM d" else "EEE, MMM d, yyyy"
    return "${DateTimeFormatter.ofPattern(pattern, locale).format(at)}, $time"
}

// Finished runs per timer id, for the badge on each timer card. Runs stopped early don't count.
fun completedCounts(history: List<HistoryEntry>): Map<String, Int> =
    history.filter { it.completed && it.timerId != null }.groupingBy { it.timerId!! }.eachCount()
