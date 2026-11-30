// The Counters tab: counters with no list first, then each counter list as a
// collapsible section. Tap a counter's name to edit it; − and + count. Long-press a
// counter or a list to drag it.
package net.robynm.thistle.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import net.robynm.thistle.ThistleApp
import net.robynm.thistle.data.Counters
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.robynm.thistle.model.AppData
import net.robynm.thistle.model.Counter
import net.robynm.thistle.model.CounterColor
import net.robynm.thistle.model.NamedList
import net.robynm.thistle.model.plural

@Composable
fun CountersScreen(
    data: AppData,
    pinned: Set<String>,
    menu: List<MenuItem>,
    onNew: () -> Unit,
    onStep: (Counter, Int) -> Unit,
    onEdit: (Counter) -> Unit,
    onNewList: () -> Unit,
    onEditList: (NamedList) -> Unit,
) {
    val c = Thistle.colors
    val open by ThistleApp.settings.openCounterLists.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding()) {
        ScreenHeader(
            title = "Counters",
            subtitle = plural(data.counters.size, "counter"),
            menu = menu,
            action = { PrimaryButton("New", Icons.Outlined.Add, onClick = onNew) },
        )
        GroupedList(
            itemList = data.counters,
            lists = data.counterLists,
            open = open,
            id = { it.id },
            listId = { it.listId },
            onToggleList = { ThistleApp.settings.setCounterListOpen(it, it !in open) },
            onEditList = onEditList,
            onNewList = onNewList,
            onArrange = Counters::arrange,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            empty = {
                Text(
                    "No counters yet. Tap New to make one.",
                    color = c.muted,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(vertical = 24.dp, horizontal = 4.dp),
                )
            },
        ) { counter, handle -> CounterCard(counter, counter.id in pinned, onStep, onEdit, handle) }
    }
}

@Composable
private fun CounterCard(counter: Counter, pinned: Boolean, onStep: (Counter, Int) -> Unit, onEdit: (Counter) -> Unit, modifier: Modifier = Modifier) {
    val c = Thistle.colors
    val color = kindColor(CounterColor.of(counter.color).kind)
    val name = counter.name.ifEmpty { "Untitled counter" }
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.surface).padding(start = 8.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable { onEdit(counter) }.padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(12.dp).clip(CircleShape).background(color))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f, fill = false)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(name, color = c.ink, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (pinned) {
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.Outlined.NotificationsActive, contentDescription = "Shown on the lock screen", tint = c.muted, modifier = Modifier.size(14.dp))
                    }
                }
                counter.detail?.let { Text(it, color = c.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        }
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(c.bg).clickable(enabled = counter.canStepDown) { onStep(counter, -1) },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Remove, contentDescription = "Count down $name", tint = if (counter.canStepDown) c.ink else c.faint)
        }
        Text(
            if (counter.done) "Done" else "${counter.count}",
            color = c.ink,
            fontSize = if (counter.done) 16.sp else 24.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            style = TextStyle(fontFeatureSettings = "tnum"),
            modifier = Modifier.widthIn(min = 52.dp).padding(horizontal = 6.dp),
        )
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(if (counter.done) c.bg else color).clickable(enabled = !counter.done) { onStep(counter, 1) },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Add, contentDescription = "Count up $name", tint = if (counter.done) c.faint else c.onBrand)
        }
    }
}
