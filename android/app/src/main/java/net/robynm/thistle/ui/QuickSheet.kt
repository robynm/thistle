// Settings for the one-off work/rest/rounds timer. The fields remember their last values.
package net.robynm.thistle.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.robynm.thistle.model.Kind
import net.robynm.thistle.model.MAX_REPS
import net.robynm.thistle.model.MAX_STEP_SECONDS
import net.robynm.thistle.model.Quick
import net.robynm.thistle.model.fmtClock
import net.robynm.thistle.model.fmtShort
import net.robynm.thistle.model.quickTimer
import net.robynm.thistle.model.totalSeconds

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickSheet(quick: Quick, onChange: (Quick) -> Unit, onStart: () -> Unit, onClose: () -> Unit) {
    val c = Thistle.colors
    ModalBottomSheet(onDismissRequest = onClose, containerColor = c.bg) {
        Column(Modifier.padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 16.dp)) {
            Text("Quick start", color = c.ink, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text("Work, rest, repeat. No saving needed.", color = c.muted, fontSize = 14.sp)
            Column(
                Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.surface).padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                FieldRow("Work", kindColor(Kind.WORK)) {
                    Stepper(fmtClock(quick.work), quick.work > 5, quick.work < MAX_STEP_SECONDS,
                        { onChange(quick.copy(work = (quick.work - 5).coerceAtLeast(5))) },
                        { onChange(quick.copy(work = (quick.work + 5).coerceAtMost(MAX_STEP_SECONDS))) })
                }
                HorizontalDivider(color = c.line)
                FieldRow("Rest", kindColor(Kind.REST)) {
                    Stepper(fmtClock(quick.rest), quick.rest > 0, quick.rest < MAX_STEP_SECONDS,
                        { onChange(quick.copy(rest = (quick.rest - 5).coerceAtLeast(0))) },
                        { onChange(quick.copy(rest = (quick.rest + 5).coerceAtMost(MAX_STEP_SECONDS))) })
                }
                HorizontalDivider(color = c.line)
                FieldRow("Rounds", null) {
                    Stepper("${quick.rounds}", quick.rounds > 1, quick.rounds < MAX_REPS,
                        { onChange(quick.copy(rounds = quick.rounds - 1)) },
                        { onChange(quick.copy(rounds = quick.rounds + 1)) })
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Total", color = c.muted, fontSize = 12.sp)
                    Text(fmtShort(totalSeconds(quickTimer(quick))), color = c.ink, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                }
                Row(
                    Modifier.height(52.dp).clip(CircleShape).background(c.brand).clickable(onClick = onStart).padding(horizontal = 28.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = c.onBrand, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Start", color = c.onBrand, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                }
            }
            Text(
                "The last rest is skipped, so the timer ends on your final round of work.",
                color = c.muted,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 20.dp),
            )
        }
    }
}

@Composable
private fun FieldRow(label: String, dot: Color?, content: @Composable () -> Unit) {
    val c = Thistle.colors
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (dot != null) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(dot))
            Spacer(Modifier.width(10.dp))
        }
        Text(label, color = c.ink, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        content()
    }
}

// Durations step by 5 seconds. Typed entry comes with the timer editor.
@Composable
private fun Stepper(value: String, canDown: Boolean, canUp: Boolean, onDown: () -> Unit, onUp: () -> Unit) {
    val c = Thistle.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        RoundIcon(Icons.Outlined.Remove, "Less", canDown, onDown)
        Text(value, color = c.ink, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.widthIn(min = 52.dp))
        RoundIcon(Icons.Outlined.Add, "More", canUp, onUp)
    }
}

@Composable
private fun RoundIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    val c = Thistle.colors
    Box(
        Modifier.size(36.dp).clip(CircleShape).background(c.bg).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = label, tint = if (enabled) c.ink else c.faint, modifier = Modifier.size(18.dp))
    }
}
