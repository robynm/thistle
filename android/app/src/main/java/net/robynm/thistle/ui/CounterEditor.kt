// Create or edit a counter, and create, rename or delete a counter list.
//
// The counter editor works on a draft; nothing is saved until Save. Closing it with
// unsaved changes asks first. "Show on lock screen" is part of the draft too, though it
// is stored per device rather than on the counter.
package net.robynm.thistle.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import net.robynm.thistle.data.Counters
import net.robynm.thistle.model.Counter
import net.robynm.thistle.model.CounterColor
import net.robynm.thistle.model.NamedList
import net.robynm.thistle.model.plural

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CounterEditorSheet(
    counter: Counter,
    lists: List<NamedList>,
    isNew: Boolean,
    pinned: Boolean,
    // The name of another counter already on the lock screen, which this one would replace.
    otherPinned: String?,
    onSave: (Counter, Boolean) -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit,
) {
    val c = Thistle.colors
    val context = LocalContext.current
    var draft by remember { mutableStateOf(counter) }
    var pin by remember { mutableStateOf(pinned) }
    var countText by remember { mutableStateOf(counter.count.toString()) }
    var pinError by remember { mutableStateOf("") }
    var askDiscard by remember { mutableStateOf(false) }
    var askReset by remember { mutableStateOf(false) }
    var askDelete by remember { mutableStateOf(false) }

    val count = Counters.clampCount(countText.toIntOrNull() ?: 0)
    val dirty = draft.copy(count = count) != counter || pin != pinned
    val dirtyNow by rememberUpdatedState(dirty)
    val sheet = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { value ->
            if (value == SheetValue.Hidden && dirtyNow) {
                askDiscard = true
                false
            } else {
                true
            }
        },
    )

    val notifyPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) pin = true else pinError = BLOCKED
    }
    fun togglePin() {
        pinError = ""
        if (pin) {
            pin = false
        } else if (Build.VERSION.SDK_INT >= 33 && !NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            notifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            pinError = BLOCKED
        } else {
            pin = true
        }
    }

    fun save() = onSave(draft.copy(name = draft.name.trim(), count = count), pin)

    ModalBottomSheet(
        onDismissRequest = { if (dirty) askDiscard = true else onClose() },
        sheetState = sheet,
        containerColor = c.bg,
    ) {
        Column(
            Modifier.padding(horizontal = 20.dp).navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(bottom = 16.dp),
        ) {
            Text(if (isNew) "New counter" else "Edit counter", color = c.ink, fontSize = 24.sp, fontWeight = FontWeight.Bold)

            OutlinedTextField(
                value = draft.name,
                onValueChange = { draft = draft.copy(name = it) },
                placeholder = { Text("Name, e.g. Push-ups") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            )

            Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (color in CounterColor.entries) {
                    val selected = draft.color == color.id
                    Box(
                        Modifier.size(40.dp).clip(CircleShape)
                            .border(2.dp, if (selected) c.ink else c.bg, CircleShape)
                            .padding(4.dp).clip(CircleShape).background(kindColor(color.kind))
                            .clickable { draft = draft.copy(color = color.id) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) Icon(Icons.Outlined.Check, contentDescription = color.label, tint = c.onBrand, modifier = Modifier.size(18.dp))
                    }
                }
            }

            Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = countText,
                    onValueChange = { t -> countText = t.filter { it.isDigit() }.take(6) },
                    label = { Text("Count") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(10.dp))
                TextButton(onClick = { askReset = true }, enabled = count > 0) { Text("Reset to 0") }
            }

            ListPicker(draft.listId, lists) { draft = draft.copy(listId = it) }

            Row(
                Modifier.fillMaxWidth().padding(top = 14.dp).clip(RoundedCornerShape(14.dp)).background(c.surface)
                    .clickable { togglePin() }.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Show on lock screen", color = c.ink, fontWeight = FontWeight.Medium)
                    Text(
                        if (pin && !pinned && otherPinned != null) "Replaces \"$otherPinned\" on the lock screen"
                        else "A notification with − and +. One counter at a time.",
                        color = c.muted,
                        fontSize = 12.sp,
                    )
                }
                Switch(
                    checked = pin,
                    onCheckedChange = { togglePin() },
                    colors = SwitchDefaults.colors(checkedTrackColor = c.brand, checkedThumbColor = c.onBrand),
                )
            }
            if (pinError.isNotEmpty()) Text(pinError, color = c.kindInk(net.robynm.thistle.model.Kind.WORK), fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))

            HorizontalDivider(color = c.line, modifier = Modifier.padding(top = 20.dp))
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!isNew) {
                    IconButton(onClick = { askDelete = true }) {
                        Icon(Icons.Outlined.Delete, contentDescription = "Delete counter", tint = c.ink)
                    }
                }
                Spacer(Modifier.weight(1f))
                PrimaryButton("Save", null, onClick = ::save)
            }
        }
    }

    if (askDiscard) {
        AlertDialog(
            onDismissRequest = { askDiscard = false },
            text = { Text("Discard your changes to this counter?") },
            confirmButton = {
                TextButton(onClick = {
                    askDiscard = false
                    onClose()
                }) { Text("Discard") }
            },
            dismissButton = { TextButton(onClick = { askDiscard = false }) { Text("Keep editing") } },
        )
    }
    if (askReset) {
        AlertDialog(
            onDismissRequest = { askReset = false },
            text = { Text("Reset this counter to 0?") },
            confirmButton = {
                TextButton(onClick = {
                    askReset = false
                    countText = "0"
                }) { Text("Reset") }
            },
            dismissButton = { TextButton(onClick = { askReset = false }) { Text("Cancel") } },
        )
    }
    if (askDelete) {
        val name = counter.name.ifEmpty { "Untitled counter" }
        AlertDialog(
            onDismissRequest = { askDelete = false },
            text = { Text("Delete \"$name\"? Its count of ${counter.count} will be lost. This can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    askDelete = false
                    onDelete()
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { askDelete = false }) { Text("Cancel") } },
        )
    }
}

private const val BLOCKED = "Notifications are off for Thistle. Turn them on in Settings → Apps → Thistle → Notifications, then try again."

@Composable
private fun ListPicker(listId: String?, lists: List<NamedList>, onPick: (String?) -> Unit) {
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

// New list (list == null) or rename / delete an existing one.
@Composable
fun CounterListDialog(list: NamedList?, counterCount: Int, onSave: (String) -> Unit, onDelete: () -> Unit, onClose: () -> Unit) {
    var name by remember { mutableStateOf(list?.name ?: "") }
    var askDelete by remember { mutableStateOf(false) }

    if (askDelete && list != null) {
        val label = list.name.ifEmpty { "Untitled list" }
        AlertDialog(
            onDismissRequest = { askDelete = false },
            text = {
                Text(
                    if (counterCount > 0) "Delete the list \"$label\"? Its ${plural(counterCount, "counter")} will move to the top of your Counters."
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
                Text("Group counters into lists to keep them tidy.", fontSize = 14.sp)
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
