// Reading and writing the backup file, which is the same format the PWA uses:
//   { format: "thistle-backup-v1", exportedAt, counts,
//     data: { timers, lists, history, quick, counters, counterLists } }
//
// Reading is forgiving: each record is coerced into a valid one or dropped and counted
// in `skipped`, the same way the PWA's clean* functions do. The app's own data file
// is read with the same code, so a hand-edited or older file still loads.
package net.robynm.thistle.model

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.put
import java.time.Instant
import java.time.LocalDate

const val BACKUP_FORMAT = "thistle-backup-v1"

val ThistleJson = Json {
    prettyPrint = true
    encodeDefaults = true
}

class BackupException(message: String) : Exception(message)

data class ParsedBackup(
    val timers: List<Timer>,
    val lists: List<NamedList>,
    val history: List<HistoryEntry>,
    val quick: Quick?,
    // null when the backup predates counters, so import can leave them alone.
    val counters: List<Counter>?,
    val counterLists: List<NamedList>?,
    val skipped: Int,
)

// --- Export -----------------------------------------------------
fun buildBackup(data: AppData): String {
    val obj = buildJsonObject {
        put("format", BACKUP_FORMAT)
        put("exportedAt", Instant.now().toString())
        put("counts", buildJsonObject {
            put("timers", data.timers.size)
            put("lists", data.lists.size)
            put("history", data.history.size)
            put("counters", data.counters.size)
            put("counterLists", data.counterLists.size)
        })
        put("data", ThistleJson.encodeToJsonElement(data))
    }
    return ThistleJson.encodeToString(JsonObject.serializer(), obj)
}

fun backupFileName(date: LocalDate = LocalDate.now()) = "thistle-backup-$date.json"

// --- Import -----------------------------------------------------
// Throws BackupException with a message that's safe to show.
fun parseBackup(text: String): ParsedBackup {
    val root = try {
        ThistleJson.parseToJsonElement(text)
    } catch (e: Exception) {
        throw BackupException("That file isn't valid JSON.")
    }
    val obj = root as? JsonObject
    val data = obj?.get("data") as? JsonObject
    if (obj?.str("format") != BACKUP_FORMAT || data == null) {
        throw BackupException("That file isn't a Thistle backup.")
    }
    return readData(data)
}

// Reads the app's own data file. Missing collections come back empty.
fun parseAppData(text: String): AppData {
    val data = ThistleJson.parseToJsonElement(text) as? JsonObject ?: throw IllegalArgumentException("Not a JSON object")
    val p = readData(data)
    return AppData(
        timers = groupTimers(p.timers, p.lists),
        lists = p.lists,
        history = p.history,
        quick = p.quick ?: Quick(),
        counters = groupCounters(p.counters ?: emptyList(), p.counterLists ?: emptyList()),
        counterLists = p.counterLists ?: emptyList(),
    )
}

private fun readData(data: JsonObject): ParsedBackup {
    val rawTimers = data.arr("timers")
    val rawLists = data.arr("lists")
    val rawHistory = data.arr("history")
    val timers = rawTimers.mapNotNull(::cleanTimer)
    val lists = rawLists.mapNotNull(::cleanList)
    val history = rawHistory.mapNotNull(::cleanHistoryEntry)
    val hasCounters = data["counters"] is JsonArray
    val rawCounters = data.arr("counters")
    val rawCounterLists = data.arr("counterLists")
    val counters = if (hasCounters) rawCounters.mapNotNull(::cleanCounter) else null
    val counterLists = if (hasCounters) rawCounterLists.mapNotNull(::cleanList) else null
    val quick = (data["quick"] as? JsonObject)?.let { q ->
        val d = Quick()
        Quick(
            work = clampInt(q.num("work"), 1, MAX_STEP_SECONDS, d.work),
            rest = clampInt(q.num("rest"), 0, MAX_STEP_SECONDS, d.rest),
            rounds = clampInt(q.num("rounds"), 1, MAX_REPS, d.rounds),
        )
    }
    val skipped = (rawTimers.size - timers.size) + (rawHistory.size - history.size) + (rawLists.size - lists.size) +
        if (counters != null) (rawCounters.size - counters.size) + (rawCounterLists.size - counterLists!!.size) else 0
    return ParsedBackup(timers, lists, history, quick, counters, counterLists, skipped)
}

// --- Cleaning ---------------------------------------------------
private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content

private fun JsonObject.num(key: String): Double? {
    val p = this[key] as? JsonPrimitive ?: return null
    return if (p.isString) p.content.trim().toDoubleOrNull() else p.doubleOrNull ?: p.booleanOrNull?.let { if (it) 1.0 else 0.0 }
}

private fun JsonObject.arr(key: String): List<JsonElement> = (this[key] as? JsonArray) ?: emptyList()

private fun clampInt(v: Double?, lo: Int, hi: Int, fallback: Int): Int =
    if (v == null || !v.isFinite()) fallback else Math.round(v).coerceIn(lo.toLong(), hi.toLong()).toInt()

fun cleanTimer(e: JsonElement): Timer? {
    val t = e as? JsonObject ?: return null
    val id = t.str("id") ?: return null
    val rawBlocks = t["blocks"] as? JsonArray ?: return null
    val blocks = rawBlocks.mapNotNull { be ->
        val b = be as? JsonObject ?: return@mapNotNull null
        val rawSteps = b["steps"] as? JsonArray ?: return@mapNotNull null
        Block(
            id = b.str("id") ?: uid("b"),
            name = b.str("name") ?: "",
            reps = clampInt(b.num("reps"), 1, MAX_REPS, 1),
            steps = rawSteps.mapNotNull { se ->
                val s = se as? JsonObject ?: return@mapNotNull null
                val kind = Kind.fromId(s.str("kind")) ?: return@mapNotNull null
                Step(
                    id = s.str("id") ?: uid("s"),
                    kind = kind,
                    name = s.str("name") ?: "",
                    seconds = clampInt(s.num("seconds"), 0, MAX_STEP_SECONDS, 0),
                )
            },
        )
    }
    return Timer(id, t.str("name") ?: "", t.str("listId"), blocks, t.str("createdAt"), t.str("updatedAt"))
}

fun cleanList(e: JsonElement): NamedList? {
    val l = e as? JsonObject ?: return null
    val id = l.str("id") ?: return null
    return NamedList(id, l.str("name") ?: "", l.str("createdAt"))
}

fun cleanHistoryEntry(e: JsonElement): HistoryEntry? {
    val h = e as? JsonObject ?: return null
    val id = h.str("id") ?: return null
    val startedAt = h.str("startedAt") ?: return null
    return HistoryEntry(
        id = id,
        timerId = h.str("timerId"),
        timerName = h.str("timerName") ?: "",
        source = if (h.str("source") == "quick") "quick" else "timer",
        startedAt = startedAt,
        finishedAt = h.str("finishedAt") ?: startedAt,
        elapsedSec = clampInt(h.num("elapsedSec"), 0, 10_000_000, 0),
        plannedSec = clampInt(h.num("plannedSec"), 0, 10_000_000, 0),
        progress = (h.num("progress")?.takeIf { it.isFinite() } ?: 0.0).coerceIn(0.0, 1.0),
        completed = (h["completed"] as? JsonPrimitive)?.booleanOrNull ?: false,
    )
}

fun cleanCounter(e: JsonElement): Counter? {
    val c = e as? JsonObject ?: return null
    val id = c.str("id") ?: return null
    return Counter(
        id = id,
        name = c.str("name") ?: "",
        color = CounterColor.of(c.str("color") ?: "").id,
        count = clampInt(c.num("count"), 0, MAX_COUNT, 0),
        listId = c.str("listId"),
        createdAt = c.str("createdAt"),
        updatedAt = c.str("updatedAt"),
        resetAt = c.num("resetAt")?.let { clampInt(it, 1, MAX_COUNT, 1) },
        sets = clampInt(c.num("sets"), 0, MAX_COUNT, 0),
        setLimit = c.num("setLimit")?.let { clampInt(it, 1, MAX_COUNT, 1) },
    ).normalized()
}

// --- Applying an import -----------------------------------------
data class ImportCounts(val timers: Int, val lists: Int, val history: Int, val counters: Int)

enum class ImportMode { MERGE, REPLACE }

// "merge" adds records whose id isn't already here and keeps the rest. "replace" makes
// the backup's records the whole collection, except that a backup without counters
// leaves this device's counters alone.
fun applyImport(current: AppData, p: ParsedBackup, mode: ImportMode): Pair<AppData, ImportCounts> {
    val newestFirst = compareByDescending<HistoryEntry> { it.startedAt }
    if (mode == ImportMode.REPLACE) {
        val counterLists = p.counterLists ?: current.counterLists
        val counters = p.counters ?: current.counters
        val next = current.copy(
            lists = p.lists,
            timers = groupTimers(p.timers, p.lists),
            history = p.history.sortedWith(newestFirst),
            quick = p.quick ?: current.quick,
            counterLists = counterLists,
            counters = groupCounters(counters, counterLists),
        )
        return next to ImportCounts(p.timers.size, p.lists.size, p.history.size, p.counters?.size ?: 0)
    }
    fun <T> merge(existing: List<T>, incoming: List<T>, id: (T) -> String): Pair<List<T>, Int> {
        val have = existing.map(id).toSet()
        val added = incoming.filter { id(it) !in have }
        return (existing + added) to added.size
    }
    val (lists, addedLists) = merge(current.lists, p.lists) { it.id }
    val (timers, addedTimers) = merge(current.timers, p.timers) { it.id }
    val (history, addedHistory) = merge(current.history, p.history) { it.id }
    val (counterLists, _) = merge(current.counterLists, p.counterLists ?: emptyList()) { it.id }
    val (counters, addedCounters) = merge(current.counters, p.counters ?: emptyList()) { it.id }
    val next = current.copy(
        lists = lists,
        timers = groupTimers(timers, lists),
        history = history.sortedWith(newestFirst),
        counterLists = counterLists,
        counters = groupCounters(counters, counterLists),
    )
    return next to ImportCounts(addedTimers, addedLists, addedHistory, addedCounters)
}
