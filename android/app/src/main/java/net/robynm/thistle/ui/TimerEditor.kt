// Create or edit a timer: its name, list, and blocks of steps. Works on a draft;
// nothing is saved until Save, and closing with unsaved changes asks first. Save and
// the total stay pinned below the scrolling part, so long timers don't hide them.
package net.robynm.thistle.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.robynm.thistle.model.Block
import net.robynm.thistle.model.Kind
import net.robynm.thistle.model.MAX_REPS
import net.robynm.thistle.model.NamedList
import net.robynm.thistle.model.Step
import net.robynm.thistle.model.Timer
import net.robynm.thistle.model.fmtShort
import net.robynm.thistle.model.newBlock
import net.robynm.thistle.model.newStep
import net.robynm.thistle.model.totalSeconds
import sh.calvin.reorderable.ReorderableColumn

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimerEditorSheet(
    timer: Timer,
    lists: List<NamedList>,
    isNew: Boolean,
    onSave: (Timer) -> Unit,
    onDelete: () -> Unit,
    onDuplicate: (Timer) -> Unit,
    onClose: () -> Unit,
) {
    val c = Thistle.colors
    val haptics = LocalHapticFeedback.current
    var draft by remember { mutableStateOf(timer) }
    var tried by remember { mutableStateOf(false) }
    var askDiscard by remember { mutableStateOf(false) }
    var askDelete by remember { mutableStateOf(false) }

    val total = totalSeconds(draft)
    val dirty = draft != timer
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

    fun setBlocks(blocks: List<Block>) {
        draft = draft.copy(blocks = blocks)
    }

    fun save() {
        tried = true
        if (total > 0) onSave(draft)
    }

    ModalBottomSheet(
        onDismissRequest = { if (dirty) askDiscard = true else onClose() },
        sheetState = sheet,
        containerColor = c.bg,
    ) {
        Column(Modifier.navigationBarsPadding().imePadding()) {
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
                Text(if (isNew) "New timer" else "Edit timer", color = c.ink, fontSize = 24.sp, fontWeight = FontWeight.Bold)

                PlainField(
                    value = draft.name,
                    onChange = { draft = draft.copy(name = it.take(60)) },
                    placeholder = "Name, e.g. Morning HIIT",
                    fontSize = 17.sp,
                    bold = true,
                    modifier = Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface)
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                )

                ListPicker(draft.listId, lists) { draft = draft.copy(listId = it) }

                Text(
                    "Each block runs its steps in order, then repeats.",
                    color = c.muted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 14.dp, bottom = 8.dp, start = 4.dp),
                )

                ReorderableColumn(
                    list = draft.blocks,
                    onSettle = { from, to -> setBlocks(draft.blocks.toMutableList().apply { add(to, removeAt(from)) }) },
                    onMove = { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) },
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) { bi, block, isDragging ->
                    key(block.id) {
                        ReorderableItem {
                            BlockEditor(
                                block = block,
                                index = bi,
                                canRemove = draft.blocks.size > 1,
                                onChange = { b -> setBlocks(draft.blocks.map { if (it.id == b.id) b else it }) },
                                onRemove = { setBlocks(draft.blocks.filter { it.id != block.id }) },
                                modifier = if (isDragging) Modifier.shadow(8.dp, RoundedCornerShape(20.dp)) else Modifier,
                                handle = Modifier.longPressDraggableHandle(onDragStarted = { haptics.performHapticFeedback(HapticFeedbackType.LongPress) }),
                            )
                        }
                    }
                }

                AddButton("Add block", filled = true, modifier = Modifier.padding(top = 8.dp)) { setBlocks(draft.blocks + newBlock()) }

                if (tried && total == 0) {
                    Text(
                        "Give at least one step some time before saving.",
                        color = c.kindInk(Kind.WORK),
                        fontSize = 14.sp,
                        modifier = Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .background(kindColor(Kind.WORK).copy(alpha = 0.15f)).padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
                Spacer(Modifier.size(16.dp))
            }

            HorizontalDivider(color = c.line)
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Total", color = c.muted, fontSize = 12.sp)
                    Text(fmtShort(total), color = c.ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
                if (!isNew) {
                    IconButton(onClick = { onDuplicate(draft) }) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Duplicate timer", tint = c.ink)
                    }
                    IconButton(onClick = { askDelete = true }) {
                        Icon(Icons.Outlined.Delete, contentDescription = "Delete timer", tint = c.ink)
                    }
                    Spacer(Modifier.width(4.dp))
                }
                PrimaryButton("Save", null, onClick = ::save)
            }
        }
    }

    if (askDiscard) {
        AlertDialog(
            onDismissRequest = { askDiscard = false },
            text = { Text("Discard your changes to this timer?") },
            confirmButton = {
                TextButton(onClick = {
                    askDiscard = false
                    onClose()
                }) { Text("Discard") }
            },
            dismissButton = { TextButton(onClick = { askDiscard = false }) { Text("Keep editing") } },
        )
    }
    if (askDelete) {
        val name = timer.name.ifEmpty { "Untitled timer" }
        AlertDialog(
            onDismissRequest = { askDelete = false },
            text = { Text("Delete \"$name\"? This can't be undone. Its past runs stay in History.") },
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

// `handle` covers the name and Repeat rows: a long press there drags the block. Steps
// have their own handles.
@Composable
private fun BlockEditor(
    block: Block,
    index: Int,
    canRemove: Boolean,
    onChange: (Block) -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier,
    handle: Modifier,
) {
    val c = Thistle.colors
    val haptics = LocalHapticFeedback.current
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.surface).padding(10.dp)) {
        Column(handle) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PlainField(
                    value = block.name,
                    onChange = { onChange(block.copy(name = it.take(40))) },
                    placeholder = "Block ${index + 1}",
                    fontSize = 16.sp,
                    bold = true,
                    modifier = Modifier.weight(1f).padding(start = 6.dp),
                )
                RemoveButton("Remove block", canRemove, onRemove)
            }
            Row(Modifier.fillMaxWidth().padding(start = 6.dp, top = 2.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Repeat, contentDescription = null, tint = c.muted, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Repeat", color = c.muted, fontSize = 14.sp, modifier = Modifier.weight(1f))
                Stepper(
                    "${block.reps}×", block.reps > 1, block.reps < MAX_REPS,
                    { onChange(block.copy(reps = block.reps - 1)) },
                    { onChange(block.copy(reps = block.reps + 1)) },
                )
            }
        }
        ReorderableColumn(
            list = block.steps,
            onSettle = { from, to -> onChange(block.copy(steps = block.steps.toMutableList().apply { add(to, removeAt(from)) })) },
            onMove = { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) },
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) { _, step, isDragging ->
            key(step.id) {
                ReorderableItem {
                    StepRow(
                        step = step,
                        canRemove = block.steps.size > 1,
                        onChange = { s -> onChange(block.copy(steps = block.steps.map { if (it.id == s.id) s else it })) },
                        onRemove = { onChange(block.copy(steps = block.steps.filter { it.id != step.id })) },
                        modifier = (if (isDragging) Modifier.shadow(8.dp, RoundedCornerShape(16.dp)) else Modifier)
                            .longPressDraggableHandle(onDragStarted = { haptics.performHapticFeedback(HapticFeedbackType.LongPress) }),
                    )
                }
            }
        }
        // A new step alternates with the last one: rest after work, otherwise work.
        AddButton("Add step", filled = false, modifier = Modifier.padding(top = 4.dp)) {
            val next = if (block.steps.lastOrNull()?.kind == Kind.WORK) Kind.REST else Kind.WORK
            onChange(block.copy(steps = block.steps + newStep(next)))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StepRow(step: Step, canRemove: Boolean, onChange: (Step) -> Unit, onRemove: () -> Unit, modifier: Modifier) {
    val c = Thistle.colors
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.bg).padding(10.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (kind in Kind.editable) {
                val active = step.kind == kind
                Text(
                    kind.label,
                    color = if (active) c.onBrand else c.muted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.clip(CircleShape).background(if (active) kindColor(kind) else c.bg)
                        .clickable { onChange(step.copy(kind = kind)) }.padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
        }
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            PlainField(
                value = step.name,
                onChange = { onChange(step.copy(name = it.take(40))) },
                placeholder = if (step.kind == Kind.WORK) "Name, e.g. Burpees" else "Name (optional)",
                fontSize = 14.sp,
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(c.surface).padding(horizontal = 12.dp, vertical = 10.dp),
            )
            Spacer(Modifier.width(6.dp))
            DurationButton(step.seconds, "Step length") { onChange(step.copy(seconds = it)) }
            RemoveButton("Remove step", canRemove, onRemove)
        }
    }
}

@Composable
private fun PlainField(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
    bold: Boolean = false,
) {
    val c = Thistle.colors
    val weight = if (bold) FontWeight.SemiBold else FontWeight.Normal
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        textStyle = TextStyle(color = c.ink, fontSize = fontSize, fontWeight = weight),
        cursorBrush = SolidColor(c.ink),
        modifier = modifier,
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) Text(placeholder, color = c.faint, fontSize = fontSize, fontWeight = weight, maxLines = 1)
                inner()
            }
        },
    )
}

@Composable
private fun RemoveButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    val c = Thistle.colors
    IconButton(onClick = onClick, enabled = enabled) {
        Icon(Icons.Outlined.Delete, contentDescription = label, tint = if (enabled) c.muted else c.faint, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun AddButton(label: String, filled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = Thistle.colors
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (filled) c.surface else c.surface.copy(alpha = 0f))
            .clickable(onClick = onClick).padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Add, contentDescription = null, tint = if (filled) c.ink else c.muted, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = if (filled) c.ink else c.muted, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}
