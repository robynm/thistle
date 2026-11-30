// The Timers tab: timers with no list first, then each list as a collapsible section,
// and the Quick start button at the bottom. Tapping a card opens it in the editor; its
// play button starts it. Long-press a timer or a list to drag it.
package net.robynm.thistle.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import net.robynm.thistle.ThistleApp
import net.robynm.thistle.data.Timers
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.robynm.thistle.model.AppData
import net.robynm.thistle.model.Kind
import net.robynm.thistle.model.NamedList
import net.robynm.thistle.model.Quick
import net.robynm.thistle.model.Timer
import net.robynm.thistle.model.fmtShort
import net.robynm.thistle.model.kindBreakdown
import net.robynm.thistle.model.plural
import net.robynm.thistle.model.totalSeconds

@Composable
fun TimersScreen(
    data: AppData,
    menu: List<MenuItem>,
    // Finished runs per timer id, shown as a badge on each card.
    completed: Map<String, Int>,
    onRun: (Timer) -> Unit,
    onNew: () -> Unit,
    onEdit: (Timer) -> Unit,
    onNewList: () -> Unit,
    onEditList: (NamedList) -> Unit,
    onQuickChange: (Quick) -> Unit,
    onQuickStart: () -> Unit,
) {
    val c = Thistle.colors
    val open by ThistleApp.settings.openLists.collectAsStateWithLifecycle()
    var quickOpen by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding()) {
        ScreenHeader(
            title = "Timers",
            subtitle = plural(data.timers.size, "timer"),
            menu = menu,
            action = { PrimaryButton("New", Icons.Outlined.Add, onClick = onNew) },
        )
        GroupedList(
            itemList = data.timers,
            lists = data.lists,
            open = open,
            id = { it.id },
            listId = { it.listId },
            onToggleList = { ThistleApp.settings.setListOpen(it, it !in open) },
            onEditList = onEditList,
            onNewList = onNewList,
            onArrange = Timers::arrange,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            empty = {
                Text(
                    "No timers yet. Tap New to make one, or bring yours over from the Thistle web app " +
                        "with ⋯ → Import backup…. Quick start below runs a one-off timer.",
                    color = c.muted,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(vertical = 24.dp, horizontal = 4.dp),
                )
            },
        ) { timer, handle -> TimerCard(timer, completed[timer.id] ?: 0, onRun, onEdit, handle) }
        QuickStartButton(data.quick, onStart = onQuickStart, onEdit = { quickOpen = true })
    }

    if (quickOpen) {
        QuickSheet(
            quick = data.quick,
            onChange = onQuickChange,
            onStart = {
                quickOpen = false
                onQuickStart()
            },
            onClose = { quickOpen = false },
        )
    }
}

@Composable
private fun TimerCard(timer: Timer, completed: Int, onRun: (Timer) -> Unit, onEdit: (Timer) -> Unit, modifier: Modifier = Modifier) {
    val c = Thistle.colors
    val total = totalSeconds(timer)
    val breakdown = kindBreakdown(timer)
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.surface).clickable { onEdit(timer) }.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                timer.name.ifEmpty { "Untitled timer" },
                color = c.ink,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(fmtShort(total), color = c.muted, fontSize = 12.sp)
                if (completed > 0) {
                    Spacer(Modifier.width(8.dp))
                    Row(
                        Modifier.clip(CircleShape).background(kindColor(Kind.REST).copy(alpha = 0.2f)).padding(horizontal = 6.dp, vertical = 1.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Check, contentDescription = "Completed ${plural(completed, "time")}", tint = c.kindInk(Kind.REST), modifier = Modifier.size(11.dp))
                        Spacer(Modifier.width(2.dp))
                        Text("$completed", color = c.kindInk(Kind.REST), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            if (total > 0) {
                Row(Modifier.padding(top = 10.dp).fillMaxWidth().height(6.dp).clip(CircleShape)) {
                    for (kind in Kind.editable) {
                        val sec = breakdown[kind] ?: continue
                        Box(Modifier.weight(sec.toFloat()).fillMaxSize().background(kindColor(kind)))
                    }
                }
            }
        }
        Spacer(Modifier.width(14.dp))
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(c.brand).clickable(enabled = total > 0) { onRun(timer) },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = "Start ${timer.name}", tint = c.onBrand)
        }
    }
}

// A split button: the main part starts Quick start with its saved settings, the small
// part opens them for editing.
@Composable
private fun QuickStartButton(quick: Quick, onStart: () -> Unit, onEdit: () -> Unit) {
    val c = Thistle.colors
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            Modifier.weight(1f).height(56.dp)
                .clip(RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp, topEnd = 8.dp, bottomEnd = 8.dp))
                .background(c.brand).clickable(onClick = onStart).padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = c.onBrand)
            Spacer(Modifier.width(8.dp))
            Text("Quick start", color = c.onBrand, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            Spacer(Modifier.weight(1f))
            Text("${fmtShort(quick.work)} / ${fmtShort(quick.rest)} × ${quick.rounds}", color = c.onBrand, fontSize = 13.sp)
        }
        Box(
            Modifier.size(width = 56.dp, height = 56.dp)
                .clip(RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp, topEnd = 28.dp, bottomEnd = 28.dp))
                .background(c.brand).clickable(onClick = onEdit),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Edit, contentDescription = "Quick start settings", tint = c.onBrand)
        }
    }
}
