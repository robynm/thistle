// Saving, deleting and duplicating timers, and timer lists.
//
// Timers are kept grouped by list (see groupTimers). A new timer, or one moved to
// another list, goes to the front of its list. A copy goes right after its original.
package net.robynm.thistle.data

import net.robynm.thistle.ThistleApp
import net.robynm.thistle.model.DragRow
import net.robynm.thistle.model.NamedList
import net.robynm.thistle.model.Timer
import net.robynm.thistle.model.copyTimer
import net.robynm.thistle.model.groupTimers
import net.robynm.thistle.model.isoNow

object Timers {
    private val store get() = ThistleApp.store

    fun save(draft: Timer) {
        val now = isoNow()
        val saved = draft.copy(name = draft.name.trim(), createdAt = draft.createdAt ?: now, updatedAt = now)
        var before: Timer? = null
        store.update { d ->
            before = d.timers.firstOrNull { it.id == saved.id }
            val b = before
            val moved = b != null && b.listId != saved.listId
            val list = if (b != null && !moved) d.timers.map { if (it.id == saved.id) saved else it }
            else listOf(saved) + d.timers.filter { it.id != saved.id }
            d.copy(timers = groupTimers(list, d.lists))
        }
        val b = before
        logSaved(saved, created = b == null)
        if (b != null && b.listId != saved.listId) Log.info("timer.moved", "id" to saved.id, "from" to b.listId, "to" to saved.listId)
    }

    fun delete(timer: Timer) {
        store.update { d -> d.copy(timers = d.timers.filter { it.id != timer.id }) }
        Log.info("timer.deleted", "id" to timer.id)
    }

    // Copies `source` as given, which may include unsaved edits from the editor; the
    // original keeps its saved version.
    fun duplicate(source: Timer) {
        val now = isoNow()
        val copy = copyTimer(source).copy(createdAt = now, updatedAt = now)
        store.update { d ->
            val i = d.timers.indexOfFirst { it.id == source.id }
            val list = if (i < 0) listOf(copy) + d.timers
            else d.timers.subList(0, i + 1) + copy + d.timers.subList(i + 1, d.timers.size)
            d.copy(timers = groupTimers(list, d.lists))
        }
        logSaved(copy, created = true)
    }

    fun saveList(list: NamedList) {
        var exists = false
        store.update { d ->
            exists = d.lists.any { it.id == list.id }
            d.copy(lists = if (exists) d.lists.map { if (it.id == list.id) list else it } else d.lists + list)
        }
        Log.info("list.saved", "id" to list.id, "created" to !exists)
    }

    // The list's timers move to the top level rather than being deleted.
    fun deleteList(list: NamedList) {
        var moved = 0
        store.update { d ->
            val rest = d.lists.filter { it.id != list.id }
            moved = d.timers.count { it.listId == list.id }
            d.copy(
                lists = rest,
                timers = groupTimers(d.timers.map { if (it.listId == list.id) it.copy(listId = null) else it }, rest),
            )
        }
        ThistleApp.settings.setListOpen(list.id, false)
        Log.info("list.deleted", "id" to list.id, "timersMoved" to moved)
    }

    // Applies a drag on the Timers tab (see arrange).
    fun arrange(rows: List<DragRow>) {
        var moves = emptyList<Triple<String, String?, String?>>()
        store.update { d ->
            val r = net.robynm.thistle.model.arrange(rows, d.timers.map { it.id to it.listId }, d.lists.map { it.id })
            val byId = d.timers.associateBy { it.id }
            val listById = d.lists.associateBy { it.id }
            val lists = r.listOrder.mapNotNull { listById[it] }
            moves = r.items.mapNotNull { (id, l) -> byId[id]?.takeIf { it.listId != l }?.let { Triple(id, it.listId, l) } }
            val timers = r.items.mapNotNull { (id, l) -> byId[id]?.copy(listId = l) }
            d.copy(lists = lists, timers = groupTimers(timers, lists))
        }
        for ((id, from, to) in moves) Log.info("timer.moved", "id" to id, "from" to from, "to" to to)
    }

    private fun logSaved(t: Timer, created: Boolean) =
        Log.info("timer.saved", "id" to t.id, "blocks" to t.blocks.size, "steps" to t.blocks.sumOf { it.steps.size }, "created" to created)
}
