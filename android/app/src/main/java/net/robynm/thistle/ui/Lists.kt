// Pieces shared by timer lists and counter lists: the collapsible header and the
// New list button on each tab, the list picker in the editors, and the dialog for making, renaming and deleting a list.
package net.robynm.thistle.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.robynm.thistle.model.NamedList
import net.robynm.thistle.model.plural

@Composable
fun ListHeader(list: NamedList, count: Int, open: Boolean, onToggle: () -> Unit, onEdit: () -> Unit, modifier: Modifier = Modifier) {
    val c = Thistle.colors
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.bg), verticalAlignment = Alignment.CenterVertically) {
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

// Sits below the last item and list on a tab.
@Composable
fun NewListButton(onClick: () -> Unit) {
    val c = Thistle.colors
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.CreateNewFolder, contentDescription = null, tint = c.muted, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("New list", color = c.muted, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun ListPicker(listId: String?, lists: List<NamedList>, onPick: (String?) -> Unit) {
    if (lists.isEmpty()) return
    val c = Thistle.colors
    var open by remember { mutableStateOf(false) }
    val current = lists.firstOrNull { it.id == listId }
    Box(Modifier.padding(top = 14.dp)) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface).clickable { open = true }
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("List", color = c.ink, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            Text(current?.name?.ifEmpty { "Untitled list" } ?: "No list", color = c.muted)
            Icon(Icons.Outlined.ExpandMore, contentDescription = null, tint = c.muted)
        }
        // Anchored to the row's right edge, under the current choice, so the menu opens
        // on the right instead of at the row's start.
        Box(Modifier.align(Alignment.BottomEnd)) {
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                DropdownMenuItem(text = { Text("No list") }, onClick = {
                    open = false
                    onPick(null)
                })
                for (l in lists) {
                    DropdownMenuItem(text = { Text(l.name.ifEmpty { "Untitled list" }) }, onClick = {
                        open = false
                        onPick(l.id)
                    })
                }
            }
        }
    }
}

// New list (list == null) or rename / delete an existing one. `noun` is what the list
// holds: "timer" or "counter".
@Composable
fun ListDialog(list: NamedList?, noun: String, itemCount: Int, onSave: (String) -> Unit, onDelete: () -> Unit, onClose: () -> Unit) {
    var name by remember { mutableStateOf(list?.name ?: "") }
    var askDelete by remember { mutableStateOf(false) }

    if (askDelete && list != null) {
        val label = list.name.ifEmpty { "Untitled list" }
        AlertDialog(
            onDismissRequest = { askDelete = false },
            text = {
                Text(
                    if (itemCount > 0) "Delete the list \"$label\"? Its ${plural(itemCount, noun)} will move to the top of your ${noun.replaceFirstChar { it.uppercase() }}s."
                    else "Delete the list \"$label\"?",
                )
            },
            confirmButton = { TextButton(onClick = onDelete) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { askDelete = false }) { Text("Cancel") } },
        )
        return
    }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (list == null) "New list" else "Edit list") },
        text = {
            Column {
                Text("Group ${noun}s into lists to keep them tidy.", fontSize = 14.sp)
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = { Text("List name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSave(name.trim()) }) { Text("Save") } },
        dismissButton = {
            Row {
                if (list != null) TextButton(onClick = { askDelete = true }) { Text("Delete") }
                TextButton(onClick = onClose) { Text("Cancel") }
            }
        },
    )
}
