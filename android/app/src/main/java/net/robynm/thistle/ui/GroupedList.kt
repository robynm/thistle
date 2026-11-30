// The column on the Timers and Counters tabs: items with no list, then each list's
// header and, if it's open, its items, then the New list button. Long-pressing an item
// or a header drags it. Where an item lands decides its list (see model/Arrange.kt).
//
// While dragging, the rows live in local state; on release they're handed to
// `onArrange`, and the column keeps showing them until the saved data comes back.
// Dragging a header closes every list until you let go, so only headers move past it.
package net.robynm.thistle.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import net.robynm.thistle.model.DragRow
import net.robynm.thistle.model.HeaderRow
import net.robynm.thistle.model.ItemRow
import net.robynm.thistle.model.NamedList
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@Composable
fun <T> GroupedList(
    itemList: List<T>,
    lists: List<NamedList>,
    open: Set<String>,
    id: (T) -> String,
    listId: (T) -> String?,
    onToggleList: (String) -> Unit,
    onEditList: (NamedList) -> Unit,
    onNewList: () -> Unit,
    onArrange: (List<DragRow>) -> Unit,
    modifier: Modifier = Modifier,
    empty: (@Composable () -> Unit)? = null,
    // `handle` goes on the item's card so a long press on it starts a drag.
    itemContent: @Composable (item: T, handle: Modifier) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val byId = itemList.associateBy(id)
    val listById = lists.associateBy { it.id }
    val listIds = listById.keys

    val built = buildList {
        itemList.filter { listId(it) == null || listId(it) !in listIds }.forEach { add(ItemRow(id(it))) }
        for (list in lists) {
            add(HeaderRow(list.id))
            if (list.id in open) itemList.filter { listId(it) == list.id }.forEach { add(ItemRow(id(it))) }
        }
    }

    var rows by remember { mutableStateOf(built) }
    var dragging by remember { mutableStateOf(false) }
    var collapsed by remember { mutableStateOf(false) }
    // True from a drop until the saved data comes back, so the old order doesn't flash.
    var awaiting by remember { mutableStateOf(false) }
    LaunchedEffect(built) { awaiting = false }
    val shown = if (dragging || awaiting) rows else built

    val listState = rememberLazyListState()
    val reorder = rememberReorderableLazyListState(listState) { from, to ->
        val fromIdx = rows.indexOfFirst { it.key == from.key }
        val toIdx = rows.indexOfFirst { it.key == to.key }
        if (fromIdx < 0 || toIdx < 0) return@rememberReorderableLazyListState
        // A header only trades places with other headers.
        if (rows[fromIdx] is HeaderRow && rows[toIdx] is ItemRow) return@rememberReorderableLazyListState
        rows = rows.toMutableList().apply { add(toIdx, removeAt(fromIdx)) }
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    fun start(row: DragRow) {
        val firstHeader = built.indexOfFirst { it is HeaderRow }
        collapsed = row is HeaderRow
        rows = if (collapsed && firstHeader >= 0) {
            built.filterIndexed { i, r -> r is HeaderRow || i < firstHeader }
        } else {
            built
        }
        dragging = true
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    fun stop() {
        val keys = rows.map { it.key }.toSet()
        val moved = rows != built.filter { it.key in keys }
        if (moved) onArrange(rows)
        awaiting = moved
        dragging = false
        collapsed = false
    }

    LazyColumn(
        modifier = modifier,
        state = listState,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (itemList.isEmpty() && empty != null) item(key = "empty") { empty() }
        items(shown, key = { it.key }) { row ->
            ReorderableItem(reorder, key = row.key) { isDragging ->
                val handle = Modifier.longPressDraggableHandle(onDragStarted = { start(row) }, onDragStopped = { stop() })
                val lift = if (isDragging) Modifier.shadow(8.dp, RoundedCornerShape(20.dp)) else Modifier
                when (row) {
                    is ItemRow -> byId[row.id]?.let { itemContent(it, lift.then(handle)) }
                    is HeaderRow -> listById[row.listId]?.let { list ->
                        ListHeader(
                            list = list,
                            count = itemList.count { listId(it) == list.id },
                            open = list.id in open && !collapsed,
                            onToggle = { onToggleList(list.id) },
                            onEdit = { onEditList(list) },
                            modifier = lift.then(handle),
                        )
                    }
                }
            }
        }
        item(key = "new-list") { NewListButton(onNewList) }
    }
}
