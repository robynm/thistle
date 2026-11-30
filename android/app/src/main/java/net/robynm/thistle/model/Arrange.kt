// Turns the order of rows on the Timers or Counters tab, after a drag, back into data:
// the order of the lists, and each item's list and position.
//
// The tab is one flat column: items with no list, then each list's header followed by
// its items if the list is open. An item belongs to the nearest header above it. A
// closed list shows no items, so an item dropped right under a closed header joins the
// end of that list, after the items that were hidden.
package net.robynm.thistle.model

sealed interface DragRow {
    val key: String
}

data class ItemRow(val id: String) : DragRow {
    override val key get() = "i:$id"
}

data class HeaderRow(val listId: String) : DragRow {
    override val key get() = "l:$listId"
}

data class Arranged(val listOrder: List<String>, val items: List<Pair<String, String?>>)

// `items` is every item id in its current order with its current list, including the
// hidden ones. `lists` is the current list order.
fun arrange(rows: List<DragRow>, items: List<Pair<String, String?>>, lists: List<String>): Arranged {
    val listOrder = rows.filterIsInstance<HeaderRow>().map { it.listId }.filter { it in lists }
        .let { shown -> shown + lists.filter { it !in shown } }
    val known = listOrder.toSet()

    val shown = linkedMapOf<String?, MutableList<String>>()
    var current: String? = null
    for (row in rows) {
        when (row) {
            is HeaderRow -> current = row.listId
            is ItemRow -> shown.getOrPut(current) { mutableListOf() } += row.id
        }
    }
    val shownIds = rows.filterIsInstance<ItemRow>().map { it.id }.toSet()
    val allIds = items.map { it.first }.toSet()

    val out = mutableListOf<Pair<String, String?>>()
    for (group in listOf<String?>(null) + listOrder) {
        val hidden = items.filter { (id, l) -> id !in shownIds && (if (group == null) l == null || l !in known else l == group) }.map { it.first }
        val visible = shown[group].orEmpty().filter { it in allIds }
        out += (hidden + visible).map { it to group }
    }
    return Arranged(listOrder, out)
}
