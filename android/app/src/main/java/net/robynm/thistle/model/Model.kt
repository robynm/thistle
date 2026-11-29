// The data model, kept field-for-field compatible with the PWA's backup file so the
// same JSON moves between the two apps.
//
// A timer is a list of blocks; each block is a list of steps repeated `reps` times.
// Lists are folders: a timer or counter has a `listId`, or null for the top level.
package net.robynm.thistle.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlin.random.Random

const val GET_READY_SECONDS = 5
// Runs shorter than this (not counting get-ready or pauses) aren't saved to History.
const val MIN_HISTORY_SECONDS = 10
// Pressing Back this far into a step restarts it; earlier, it goes to the previous step.
const val BACK_RESTART_MS = 3000L
const val HOLD_TO_EXIT_MS = 1000L
const val MAX_STEP_SECONDS = 99 * 60 + 59
const val MAX_REPS = 99
const val MAX_COUNT = 999_999

// The serial name is the id the PWA stores. READY is added by flatten() and can't be
// chosen in the editor.
@Serializable
enum class Kind(val label: String) {
    @SerialName("ready") READY("Get ready"),
    @SerialName("work") WORK("Work"),
    @SerialName("rest") REST("Rest"),
    @SerialName("warmup") WARMUP("Warm-up"),
    @SerialName("cooldown") COOLDOWN("Cool-down");

    companion object {
        val editable = listOf(WORK, REST, WARMUP, COOLDOWN)
        fun fromId(id: String?): Kind? = editable.firstOrNull { it.serialId == id }
    }
}

val Kind.serialId: String
    get() = when (this) {
        Kind.READY -> "ready"
        Kind.WORK -> "work"
        Kind.REST -> "rest"
        Kind.WARMUP -> "warmup"
        Kind.COOLDOWN -> "cooldown"
    }

@Serializable
data class Step(val id: String, val kind: Kind, val name: String = "", val seconds: Int)

@Serializable
data class Block(val id: String, val name: String = "", val reps: Int = 1, val steps: List<Step>)

@Serializable
data class Timer(
    val id: String,
    val name: String = "",
    val listId: String? = null,
    val blocks: List<Block>,
    val createdAt: String? = null,
    val updatedAt: String? = null,
)

@Serializable
data class NamedList(val id: String, val name: String = "", val createdAt: String? = null)

@Serializable
data class HistoryEntry(
    val id: String,
    val timerId: String?,
    val timerName: String,
    // "timer" or "quick"
    val source: String,
    val startedAt: String,
    val finishedAt: String,
    val elapsedSec: Int,
    val plannedSec: Int,
    val progress: Double,
    val completed: Boolean,
)

// Counter colors reuse the step-kind palette. The stored id is the color's own name.
enum class CounterColor(val id: String, val label: String, val kind: Kind) {
    CORAL("coral", "Coral", Kind.WORK),
    GREEN("green", "Green", Kind.REST),
    VIOLET("violet", "Violet", Kind.WARMUP),
    BLUE("blue", "Blue", Kind.COOLDOWN),
    YELLOW("yellow", "Yellow", Kind.READY);

    companion object {
        fun of(id: String) = entries.firstOrNull { it.id == id } ?: CORAL
    }
}

@Serializable
data class Counter(
    val id: String,
    val name: String = "",
    val color: String = CounterColor.CORAL.id,
    val count: Int = 0,
    val listId: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null,
)

@Serializable
data class Quick(val work: Int = 40, val rest: Int = 20, val rounds: Int = 8)

// Everything the app stores, in the same shape as a backup file's `data`.
@Serializable
data class AppData(
    val timers: List<Timer> = emptyList(),
    val lists: List<NamedList> = emptyList(),
    val history: List<HistoryEntry> = emptyList(),
    val quick: Quick = Quick(),
    val counters: List<Counter> = emptyList(),
    val counterLists: List<NamedList> = emptyList(),
)

// --- Ids and times ----------------------------------------------
// Always with milliseconds, like JavaScript's toISOString(), so stored times sort as text.
private val isoFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'").withZone(ZoneOffset.UTC)

fun isoNow(): String = isoFormat.format(Instant.now())

fun uid(prefix: String): String {
    val chars = "0123456789abcdefghijklmnopqrstuvwxyz"
    val rand = (1..5).map { chars[Random.nextInt(chars.length)] }.joinToString("")
    return "${prefix}_${System.currentTimeMillis().toString(36)}$rand"
}

// A one-block timer built from the Quick start fields. Not saved to the timers list.
fun quickTimer(q: Quick): Timer {
    val steps = buildList {
        add(Step("q_work", Kind.WORK, "", q.work))
        if (q.rest > 0) add(Step("q_rest", Kind.REST, "", q.rest))
    }
    return Timer(id = "quick", name = "Quick start", blocks = listOf(Block("q_block", "", q.rounds, steps)))
}

// --- Sequence ---------------------------------------------------
data class Segment(
    val kind: Kind,
    val name: String,
    val seconds: Int,
    val blockIndex: Int,
    val blockName: String,
    val rep: Int,
    val reps: Int,
)

// Expands a timer into the flat list of segments a run steps through, with a get-ready
// countdown first. Zero-length steps are dropped, and so are rest steps at the very
// end, since resting after the last rep does nothing.
fun flatten(timer: Timer, getReady: Int = GET_READY_SECONDS): List<Segment> {
    val out = mutableListOf<Segment>()
    timer.blocks.forEachIndexed { bi, block ->
        for (rep in 1..block.reps) {
            for (step in block.steps) {
                if (step.seconds <= 0) continue
                out += Segment(step.kind, step.name.ifEmpty { step.kind.label }, step.seconds, bi, block.name, rep, block.reps)
            }
        }
    }
    while (out.isNotEmpty() && out.last().kind == Kind.REST) out.removeAt(out.lastIndex)
    if (out.isNotEmpty() && getReady > 0) {
        out.add(0, Segment(Kind.READY, Kind.READY.label, getReady, -1, "", 1, 1))
    }
    return out
}

// Total running time in seconds, not counting get-ready.
fun totalSeconds(timer: Timer): Int = flatten(timer, getReady = 0).sumOf { it.seconds }

// Seconds per kind, for the proportional color bar on cards.
fun kindBreakdown(timer: Timer): Map<Kind, Int> =
    flatten(timer, getReady = 0).groupBy { it.kind }.mapValues { (_, segs) -> segs.sumOf { it.seconds } }

// --- Lists ------------------------------------------------------
// Keeps items grouped: no list first, then each list's items in list order. Clears
// listIds that point at a list that no longer exists. Stable within each group.
fun <T> groupByList(items: List<T>, lists: List<NamedList>, listId: (T) -> String?, withListId: (T, String?) -> T): List<T> {
    val rank = lists.withIndex().associate { (i, l) -> l.id to i + 1 }
    return items
        .map { item -> listId(item)?.takeIf { it !in rank }?.let { withListId(item, null) } ?: item }
        .sortedBy { item -> listId(item)?.let { rank[it] } ?: 0 }
}

fun groupTimers(timers: List<Timer>, lists: List<NamedList>) =
    groupByList(timers, lists, { it.listId }, { t, id -> t.copy(listId = id) })

fun groupCounters(counters: List<Counter>, lists: List<NamedList>) =
    groupByList(counters, lists, { it.listId }, { c, id -> c.copy(listId = id) })
