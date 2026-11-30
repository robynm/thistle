// Changes to counters and counter lists, shared by the Counters tab and the lock-screen
// notification buttons.
//
// Counters are kept grouped by list (see groupCounters). A new counter, or one moved to
// another list, goes to the front of its list.
package net.robynm.thistle.data

import net.robynm.thistle.ThistleApp
import net.robynm.thistle.model.Counter
import net.robynm.thistle.model.DragRow
import net.robynm.thistle.model.MAX_COUNT
import net.robynm.thistle.model.NamedList
import net.robynm.thistle.model.groupCounters
import net.robynm.thistle.model.isoNow

object Counters {
    private val store get() = ThistleApp.store
    private val settings get() = ThistleApp.settings

    fun clampCount(n: Int) = n.coerceIn(0, MAX_COUNT)

    // Returns the new count, or null if the counter no longer exists.
    fun step(id: String, delta: Int): Int? {
        var result: Int? = null
        store.update { d ->
            d.copy(counters = d.counters.map { c ->
                if (c.id == id) c.stepped(delta).also { result = it.count } else c
            })
        }
        return result
    }

    fun save(draft: Counter, pinned: Boolean) {
        val now = isoNow()
        val saved = draft.normalized().copy(createdAt = draft.createdAt ?: now, updatedAt = now)
        var before: Counter? = null
        store.update { d ->
            before = d.counters.firstOrNull { it.id == saved.id }
            val b = before
            val moved = b != null && b.listId != saved.listId
            val list = if (b != null && !moved) d.counters.map { if (it.id == saved.id) saved else it }
            else listOf(saved) + d.counters.filter { it.id != saved.id }
            d.copy(counters = groupCounters(list, d.counterLists))
        }
        settings.setLockCounter(saved.id, pinned)
        val b = before
        Log.info("counter.saved", "id" to saved.id, "created" to (b == null))
        if (b != null && b.listId != saved.listId) Log.info("counter.moved", "id" to saved.id, "from" to b.listId, "to" to saved.listId)
        if (b != null && (b.count > 0 || b.sets > 0) && saved.count == 0 && saved.sets == 0) {
            Log.info("counter.reset", "id" to saved.id, "from" to b.count, "sets" to b.sets)
        }
    }

    fun delete(counter: Counter) {
        store.update { d -> d.copy(counters = d.counters.filter { it.id != counter.id }) }
        settings.setLockCounter(counter.id, false)
        Log.info("counter.deleted", "id" to counter.id, "count" to counter.count)
    }

    fun saveList(list: NamedList) {
        var exists = false
        store.update { d ->
            exists = d.counterLists.any { it.id == list.id }
            d.copy(counterLists = if (exists) d.counterLists.map { if (it.id == list.id) list else it } else d.counterLists + list)
        }
        Log.info("counterList.saved", "id" to list.id, "created" to !exists)
    }

    // Applies a drag on the Counters tab (see arrange).
    fun arrange(rows: List<DragRow>) {
        var moves = emptyList<Triple<String, String?, String?>>()
        store.update { d ->
            val r = net.robynm.thistle.model.arrange(rows, d.counters.map { it.id to it.listId }, d.counterLists.map { it.id })
            val byId = d.counters.associateBy { it.id }
            val listById = d.counterLists.associateBy { it.id }
            val lists = r.listOrder.mapNotNull { listById[it] }
            moves = r.items.mapNotNull { (id, l) -> byId[id]?.takeIf { it.listId != l }?.let { Triple(id, it.listId, l) } }
            val counters = r.items.mapNotNull { (id, l) -> byId[id]?.copy(listId = l) }
            d.copy(counterLists = lists, counters = groupCounters(counters, lists))
        }
        for ((id, from, to) in moves) Log.info("counter.moved", "id" to id, "from" to from, "to" to to)
    }

    // The list's counters move to the top level rather than being deleted.
    fun deleteList(list: NamedList) {
        var moved = 0
        store.update { d ->
            val rest = d.counterLists.filter { it.id != list.id }
            moved = d.counters.count { it.listId == list.id }
            d.copy(
                counterLists = rest,
                counters = groupCounters(d.counters.map { if (it.listId == list.id) it.copy(listId = null) else it }, rest),
            )
        }
        settings.setCounterListOpen(list.id, false)
        Log.info("counterList.deleted", "id" to list.id, "countersMoved" to moved)
    }
}
