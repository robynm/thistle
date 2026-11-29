// The Timers tab: timers with no list first, then each list as a collapsible section,
// and the Quick start button at the bottom. Editing timers comes in a later stage; for
// now timers arrive by importing a PWA backup from the ⋯ menu.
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
    soundOn: Boolean,
    onToggleSound: () -> Unit,
    onImport: () -> Unit,
    onRun: (Timer) -> Unit,
    onQuickChange: (Quick) -> Unit,
    onQuickStart: () -> Unit,
) {
    val c = Thistle.colors
    // Lists start collapsed. Which ones are open isn't remembered between launches yet.
    val open = remember { mutableStateMapOf<String, Boolean>() }
    var quickOpen by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding().navigationBarsPadding()) {
        Header(
            title = "Timers",
            subtitle = plural(data.timers.size, "timer"),
            soundOn = soundOn,
            onToggleSound = onToggleSound,
            onImport = onImport,
        )
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (data.timers.isEmpty()) {
                item {
                    Text(
                        "No timers yet. Export a backup from the Thistle web app, then import it here from the ⋯ menu. " +
                            "Or start a one-off timer with Quick start below.",
                        color = c.muted,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(vertical = 24.dp, horizontal = 4.dp),
                    )
                }
            }
            items(data.timers.filter { it.listId == null }, key = { it.id }) { TimerCard(it, onRun) }
            for (list in data.lists) {
                val inList = data.timers.filter { it.listId == list.id }
                val isOpen = open[list.id] == true
                item(key = "list:${list.id}") {
                    ListHeader(list, inList.size, isOpen) { open[list.id] = !isOpen }
                }
                if (isOpen) items(inList, key = { it.id }) { TimerCard(it, onRun) }
            }
        }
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
private fun Header(title: String, subtitle: String, soundOn: Boolean, onToggleSound: () -> Unit, onImport: () -> Unit) {
    val c = Thistle.colors
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = c.ink, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = c.muted, fontSize = 12.sp)
        }
        Box {
            IconButton(onClick = { menu = true }) {
                Icon(Icons.Outlined.MoreHoriz, contentDescription = "Menu", tint = c.ink)
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text(if (soundOn) "Turn sound off" else "Turn sound on") },
                    onClick = {
                        menu = false
                        onToggleSound()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Import backup…") },
                    onClick = {
                        menu = false
                        onImport()
                    },
                )
            }
        }
    }
}

@Composable
private fun ListHeader(list: NamedList, count: Int, open: Boolean, onToggle: () -> Unit) {
    val c = Thistle.colors
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onToggle).padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = null, tint = c.muted)
        Spacer(Modifier.width(8.dp))
        Text(list.name.ifEmpty { "Untitled list" }, color = c.ink, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, modifier = Modifier.weight(1f))
        Text("$count", color = c.muted, fontSize = 12.sp)
    }
}

@Composable
private fun TimerCard(timer: Timer, onRun: (Timer) -> Unit) {
    val c = Thistle.colors
    val total = totalSeconds(timer)
    val breakdown = kindBreakdown(timer)
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.surface).padding(16.dp),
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
            Text(fmtShort(total), color = c.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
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
