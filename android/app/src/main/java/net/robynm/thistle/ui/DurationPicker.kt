// A step length shown as m:ss; tapping it opens minute and second wheels.
// The wheels are the platform NumberPicker, themed light or dark to match the app.
package net.robynm.thistle.ui

import android.view.ContextThemeWrapper
import android.view.ViewGroup
import android.widget.NumberPicker
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import net.robynm.thistle.model.MAX_STEP_SECONDS
import net.robynm.thistle.model.fmtClock

private val SECOND_LABELS = Array(60) { it.toString().padStart(2, '0') }

@Composable
fun DurationButton(seconds: Int, title: String, onChange: (Int) -> Unit) {
    val c = Thistle.colors
    var open by remember { mutableStateOf(false) }
    Text(
        fmtClock(seconds),
        color = c.ink,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center,
        modifier = Modifier.width(64.dp).clip(RoundedCornerShape(10.dp)).background(c.surface)
            .clickable { open = true }.padding(vertical = 10.dp),
    )
    if (open) {
        DurationDialog(seconds, title, onSet = {
            open = false
            onChange(it)
        }, onClose = { open = false })
    }
}

@Composable
private fun DurationDialog(seconds: Int, title: String, onSet: (Int) -> Unit, onClose: () -> Unit) {
    val c = Thistle.colors
    val maxMinutes = MAX_STEP_SECONDS / 60
    var minutes by remember { mutableIntStateOf((seconds / 60).coerceAtMost(maxMinutes)) }
    var secs by remember { mutableIntStateOf(seconds % 60) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title) },
        text = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Wheel(minutes, maxMinutes, null, c.dark, c.ink.toArgb()) { minutes = it }
                Text("min", color = c.muted, modifier = Modifier.padding(start = 6.dp, end = 20.dp))
                Wheel(secs, 59, SECOND_LABELS, c.dark, c.ink.toArgb()) { secs = it }
                Text("sec", color = c.muted, modifier = Modifier.padding(start = 6.dp))
            }
        },
        confirmButton = { TextButton(onClick = { onSet((minutes * 60 + secs).coerceAtMost(MAX_STEP_SECONDS)) }) { Text("Set") } },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } },
    )
}

@Composable
private fun Wheel(value: Int, max: Int, labels: Array<String>?, dark: Boolean, ink: Int, onChange: (Int) -> Unit) {
    AndroidView(
        factory = { ctx ->
            val theme = if (dark) android.R.style.Theme_Material else android.R.style.Theme_Material_Light
            NumberPicker(ContextThemeWrapper(ctx, theme)).apply {
                minValue = 0
                maxValue = max
                if (labels != null) displayedValues = labels
                this.value = value
                textColor = ink
                // Stops a tap on the middle number from opening the keyboard.
                descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                setOnValueChangedListener { _, _, v -> onChange(v) }
            }
        },
    )
}
