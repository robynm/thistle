// The Counters tab: counters with no list first, then each counter list as a
// collapsible section. Tap a counter's name to edit it; − and + count.
package net.robynm.thistle.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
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
    onEditList: (NamedList) -> Unit,
) {
    val c = Thistle.colors
    // Lists start collapsed. Which ones are open isn't remembered between launches yet.
    val open = remember { mutableStateMapOf<String, Boolean>() }

    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding()) {
        ScreenHeader(
            title = "Counters",
            subtitle = plural(data.counters.size, "counter"),
            menu = menu,
            action = { PrimaryButton("New", Icons.Outlined.Add, onClick = onNew) },
        )
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (data.counters.isEmpty()) {
                item {
                    Text(
                        "No counters yet. Tap New to make one.",
                        color = c.muted,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(vertical = 24.dp, horizontal = 4.dp),
                    )
                }
            }
            items(data.counters.filter { it.listId == null }, key = { it.id }) {
                CounterCard(it, it.id in pinned, onStep, onEdit)
            }
            for (list in data.counterLists) {
                val inList = data.counters.filter { it.listId == list.id }
                val isOpen = open[list.id] == true
                item(key = "list:${list.id}") {
                    CounterListHeader(list, inList.size, isOpen, onToggle = { open[list.id] = !isOpen }, onEdit = { onEditList(list) })
                }
                if (isOpen) items(inList, key = { it.id }) { CounterCard(it, it.id in pinned, onStep, onEdit) }
            }
        }
    }
}

@Composable
private fun CounterListHeader(list: NamedList, count: Int, open: Boolean, onToggle: () -> Unit, onEdit: () -> Unit) {
    val c = Thistle.colors
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable(onClick = onToggle).padding(horizontal = 4.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = null, tint = c.muted)
            Spacer(Modifier.width(8.dp))
            Text(list.name.ifEmpty { "Untitled list" }, color = c.ink, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, modifier = Modifier.weight(1f))
            Text("$count", color = c.muted, fontSize = 12.sp)
        }
        IconButton(onClick = onEdit) {
            Icon(Icons.Outlined.Edit, contentDescription = "Edit list ${list.name}", tint = c.muted, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun CounterCard(counter: Counter, pinned: Boolean, onStep: (Counter, Int) -> Unit, onEdit: (Counter) -> Unit) {
    val c = Thistle.colors
    val color = kindColor(CounterColor.of(counter.color).kind)
    val name = counter.name.ifEmpty { "Untitled counter" }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.surface).padding(start = 8.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable { onEdit(counter) }.padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(12.dp).clip(CircleShape).background(color))
            Spacer(Modifier.width(10.dp))
            Text(name, color = c.ink, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            if (pinned) {
                Spacer(Modifier.width(6.dp))
                Icon(Icons.Outlined.NotificationsActive, contentDescription = "Shown on the lock screen", tint = c.muted, modifier = Modifier.size(14.dp))
            }
        }
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(c.bg).clickable(enabled = counter.count > 0) { onStep(counter, -1) },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Remove, contentDescription = "Count down $name", tint = if (counter.count > 0) c.ink else c.faint)
        }
        Text(
            "${counter.count}",
            color = c.ink,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            style = TextStyle(fontFeatureSettings = "tnum"),
            modifier = Modifier.widthIn(min = 52.dp).padding(horizontal = 6.dp),
        )
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(color).clickable { onStep(counter, 1) },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Add, contentDescription = "Count up $name", tint = c.onBrand)
        }
    }
}
