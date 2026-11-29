// Display formatting and parsing for durations.
package net.robynm.thistle.model

// plural(1, "timer") -> "1 timer", plural(2, "entry", "entries") -> "2 entries"
fun plural(n: Int, one: String, many: String = "${one}s") = "$n ${if (n == 1) one else many}"

// 75 -> "1:15", 3725 -> "1:02:05"
fun fmtClock(totalSec: Long): String {
    val s = maxOf(0, totalSec)
    val h = s / 3600
    val m = (s % 3600) / 60
    val ss = (s % 60).toString().padStart(2, '0')
    return if (h > 0) "$h:${m.toString().padStart(2, '0')}:$ss" else "$m:$ss"
}

fun fmtClock(totalSec: Int) = fmtClock(totalSec.toLong())

// 45 -> "45s", 90 -> "1m 30s", 1260 -> "21m", 3900 -> "1h 5m"
fun fmtShort(totalSec: Int): String {
    val s = maxOf(0, totalSec)
    if (s < 60) return "${s}s"
    val h = s / 3600
    val m = (s % 3600) / 60
    val rem = s % 60
    if (h > 0) return if (m > 0) "${h}h ${m}m" else "${h}h"
    return if (rem > 0) "${m}m ${rem}s" else "${m}m"
}

// Accepts "m:ss", "h:mm:ss" or a plain number of seconds. Returns null if unreadable.
fun parseClock(text: String): Int? {
    val t = text.trim()
    if (t.isEmpty()) return null
    if (t.all { it.isDigit() }) return t.toIntOrNull()
    if (!Regex("""^\d+(:\d{1,2}){1,2}$""").matches(t)) return null
    return t.split(":").fold(0) { acc, part -> acc * 60 + part.toInt() }
}
