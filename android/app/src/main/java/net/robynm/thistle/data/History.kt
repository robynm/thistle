// Deleting runs from History. A deleted run can be put back (the History tab's Undo),
// and it returns to its place, since History is kept newest first.
package net.robynm.thistle.data

import net.robynm.thistle.ThistleApp
import net.robynm.thistle.model.HistoryEntry

object History {
    private val store get() = ThistleApp.store

    fun delete(entry: HistoryEntry) {
        store.update { d -> d.copy(history = d.history.filter { it.id != entry.id }) }
        Log.info("history.deleted", "id" to entry.id, "timerId" to entry.timerId)
    }

    fun restore(entry: HistoryEntry) {
        var added = false
        store.update { d ->
            if (d.history.any { it.id == entry.id }) return@update d
            added = true
            d.copy(history = (d.history + entry).sortedByDescending { it.startedAt })
        }
        if (added) Log.info("history.restored", "id" to entry.id)
    }

    fun clear() {
        var count = 0
        store.update { d ->
            count = d.history.size
            d.copy(history = emptyList())
        }
        Log.info("history.cleared", "count" to count)
    }
}
