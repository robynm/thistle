// The History tab: runs grouped by week, newest first. Swiping a run either way deletes
// it, with Undo in a snackbar. Clear history at the bottom asks first.
package net.robynm.thistle.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import net.robynm.thistle.data.History
import net.robynm.thistle.model.HistoryEntry
import net.robynm.thistle.model.Kind
import net.robynm.thistle.model.fmtShort
import net.robynm.thistle.model.fmtWhen
import net.robynm.thistle.model.groupByWeek
import net.robynm.thistle.model.plural
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.WeekFields
import java.util.Locale

@Composable
fun HistoryScreen(history: List<HistoryEntry>, menu: List<MenuItem>) {
    val c = Thistle.colors
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var askClear by remember { mutableStateOf(false) }

    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val weeks = groupByWeek(history, today, zone, WeekFields.of(Locale.getDefault()).firstDayOfWeek)
    val totalSec = history.sumOf { it.elapsedSec }

    fun delete(entry: HistoryEntry) {
        History.delete(entry)
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar("Run deleted", actionLabel = "Undo", duration = SnackbarDuration.Short)
            if (result == SnackbarResult.ActionPerformed) History.restore(entry)
        }
    }

    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding()) {
        ScreenHeader(
            title = "History",
            subtitle = if (history.isEmpty()) "No workouts yet" else "${plural(history.size, "workout")}, ${fmtShort(totalSec)} in total",
            menu = menu,
        )
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (history.isEmpty()) {
                Text(
                    "Nothing here yet. Finish a workout and it'll show up.",
                    color = c.muted,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp),
                )
            } else {
                LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                    for (week in weeks) {
                        item(key = "week:${week.start}") { WeekHeader(week.label, week.entries.size, week.totalSec) }
                        items(week.entries, key = { it.id }) { entry ->
                            SwipeToDelete(onDelete = { delete(entry) }) { HistoryRow(entry, fmtWhen(entry.startedAt, today, zone)) }
                        }
                    }
                    item(key = "clear") {
                        Column(Modifier.padding(top = 24.dp, bottom = 16.dp)) {
                            Text("Swipe a run left or right to delete it.", color = c.muted, fontSize = 12.sp)
                            TextButton(onClick = { askClear = true }, modifier = Modifier.padding(top = 4.dp)) { Text("Clear history") }
                        }
                    }
                }
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
        }
    }

    if (askClear) {
        AlertDialog(
            onDismissRequest = { askClear = false },
            text = {
                Text(
                    "Clear all ${plural(history.size, "workout")} from History? This can't be undone. " +
                        "Export a backup first (⋯ → Export backup…) if you want to keep them.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    askClear = false
                    History.clear()
                }) { Text("Clear") }
            },
            dismissButton = { TextButton(onClick = { askClear = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun WeekHeader(label: String, count: Int, totalSec: Int) {
    val c = Thistle.colors
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 16.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = c.ink, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Text("${plural(count, "workout")} · ${fmtShort(totalSec)}", color = c.muted, fontSize = 12.sp)
    }
    HorizontalDivider(color = c.line)
}

@Composable
private fun SwipeToDelete(onDelete: () -> Unit, content: @Composable () -> Unit) {
    val c = Thistle.colors
    // The swipe can report a dismissal more than once; delete only on the first.
    var deleted by remember { mutableStateOf(false) }
    val state = rememberSwipeToDismissBoxState(confirmValueChange = { value ->
        if (value != SwipeToDismissBoxValue.Settled && !deleted) {
            deleted = true
            onDelete()
        }
        true
    })
    SwipeToDismissBox(
        state = state,
        backgroundContent = {
            val start = state.dismissDirection == SwipeToDismissBoxValue.StartToEnd
            Box(
                Modifier.fillMaxSize().background(kindColor(Kind.WORK)).padding(horizontal = 20.dp),
                contentAlignment = if (start) Alignment.CenterStart else Alignment.CenterEnd,
            ) {
                Icon(Icons.Outlined.Delete, contentDescription = null, tint = c.onBrand)
            }
        },
    ) {
        Box(Modifier.background(c.bg)) { content() }
    }
}

@Composable
private fun HistoryRow(entry: HistoryEntry, whenText: String) {
    val c = Thistle.colors
    val done = entry.completed
    Column {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(32.dp).clip(CircleShape).background(if (done) kindColor(Kind.REST).copy(alpha = 0.2f) else c.surface),
                contentAlignment = Alignment.Center,
            ) {
                if (done) Icon(Icons.Outlined.Check, contentDescription = "Done", tint = c.kindInk(Kind.REST), modifier = Modifier.size(16.dp))
                else Icon(Icons.Filled.Pause, contentDescription = "Partial", tint = c.muted, modifier = Modifier.size(14.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    entry.timerName.ifEmpty { "Untitled timer" },
                    color = c.ink,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(whenText, color = c.muted, fontSize = 12.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(fmtShort(entry.elapsedSec), color = c.ink, fontWeight = FontWeight.SemiBold)
                Text(
                    if (done) "Done" else "Partial · ${Math.round(entry.progress * 100)}%",
                    color = if (done) c.kindInk(Kind.REST) else c.muted,
                    fontSize = 12.sp,
                )
            }
        }
        HorizontalDivider(color = c.line)
    }
}
