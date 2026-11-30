// Full-screen workout view. The current step's color shows in the label, the countdown
// ring and the pause button. The screen stays on while the run is going.
//
// Leaving early: × or the system Back gesture asks first; holding the background for
// HOLD_TO_EXIT_MS leaves without asking. Either way the run is saved as Partial if it
// was long enough. The hold only counts on the background: the controls sit above the
// layer that detects it, so pressing a button never starts a hold.
package net.robynm.thistle.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.VolumeOff
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.robynm.thistle.model.HOLD_TO_EXIT_MS
import net.robynm.thistle.model.Kind
import net.robynm.thistle.model.fmtClock
import net.robynm.thistle.model.fmtShort
import net.robynm.thistle.run.RunController
import net.robynm.thistle.run.RunState

private val Tabular = TextStyle(fontFeatureSettings = "tnum")

@Composable
fun RunScreen(run: RunState, soundOn: Boolean, onToggleSound: () -> Unit) {
    val c = Thistle.colors
    var confirmStop by remember { mutableStateOf(false) }
    var holding by remember { mutableStateOf(false) }

    val view = LocalView.current
    DisposableEffect(run.done) {
        view.keepScreenOn = !run.done
        onDispose { view.keepScreenOn = false }
    }

    val requestClose: () -> Unit = {
        if (run.done) {
            RunController.dismiss()
        } else {
            confirmStop = true
        }
    }
    BackHandler(onBack = requestClose)

    Box(Modifier.fillMaxSize().background(c.bg)) {
        if (!run.done) {
            Box(
                Modifier.matchParentSize().pointerInput(Unit) {
                    val slop = 12.dp.toPx()
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        holding = true
                        // null means the timeout won: the press lasted the full hold.
                        val cancelled = withTimeoutOrNull(HOLD_TO_EXIT_MS) {
                            while (true) {
                                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed || (change.position - down.position).getDistance() > slop) break
                            }
                            true
                        }
                        holding = false
                        if (cancelled == null) RunController.stop("hold")
                    }
                },
            )
        }

        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = requestClose) {
                    Icon(Icons.Outlined.Close, contentDescription = if (run.done) "Close" else "Stop", tint = c.ink)
                }
                Text(
                    run.timer.name.ifEmpty { "Untitled timer" },
                    color = c.muted,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onToggleSound) {
                    Icon(
                        if (soundOn) Icons.Outlined.VolumeUp else Icons.Outlined.VolumeOff,
                        contentDescription = if (soundOn) "Mute" else "Unmute",
                        tint = c.ink,
                    )
                }
            }
            if (run.done) Done(run) else Running(run)
        }

        if (holding) HoldPill(Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 12.dp))
    }

    if (confirmStop) {
        AlertDialog(
            onDismissRequest = { confirmStop = false },
            text = { Text("Stop this workout? What you've done so far is saved to History.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmStop = false
                    RunController.stop("stop")
                }) { Text("Stop") }
            },
            dismissButton = { TextButton(onClick = { confirmStop = false }) { Text("Keep going") } },
        )
    }
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.Running(run: RunState) {
    val c = Thistle.colors
    val seg = run.segment
    val next = run.next
    val stepLeft = run.remainingMs.toFloat() / (seg.seconds * 1000f)
    val progress = if (run.totalMs > 0) run.posMs.toFloat() / run.totalMs else 0f

    Column(
        Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                if (run.paused) "PAUSED" else seg.kind.label.uppercase(),
                color = c.kindInk(seg.kind),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 2.sp,
            )
            Text(
                seg.name,
                color = c.ink,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        Ring(seg.kind, stepLeft, Modifier.widthIn(max = 340.dp).fillMaxWidth(0.8f)) {
            Text(
                fmtClock((run.remainingMs + 999) / 1000),
                color = c.ink,
                fontSize = 80.sp,
                fontWeight = FontWeight.Bold,
                style = Tabular,
                modifier = Modifier.alpha(if (run.paused) 0.4f else 1f),
            )
            if (seg.kind != Kind.READY && seg.reps > 1) {
                val block = if (seg.blockName.isNotEmpty()) " · ${seg.blockName}" else ""
                Text("Round ${seg.rep} of ${seg.reps}$block", color = c.muted, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
            }
        }
        Text(
            if (next != null) "Next: ${next.name} ${fmtClock(next.seconds)}" else "Last one!",
            color = c.muted,
            fontSize = 14.sp,
        )
    }

    Column(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 24.dp)) {
        Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(c.surface)) {
            Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).fillMaxHeight().clip(CircleShape).background(c.ink.copy(alpha = 0.7f)))
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            Text(fmtClock(run.posMs / 1000), color = c.muted, fontSize = 12.sp, style = Tabular)
            Spacer(Modifier.weight(1f))
            Text("−${fmtClock((run.totalMs - run.posMs) / 1000)}", color = c.muted, fontSize = 12.sp, style = Tabular)
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(32.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircleButton(Icons.Outlined.SkipPrevious, "Back", 56) { RunController.back() }
            Box(
                Modifier.size(80.dp).clip(CircleShape).background(kindColor(seg.kind)).clickable { RunController.togglePause() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (run.paused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                    contentDescription = if (run.paused) "Resume" else "Pause",
                    tint = c.onKind,
                    modifier = Modifier.size(32.dp),
                )
            }
            CircleButton(Icons.Outlined.SkipNext, "Skip", 56) { RunController.skip() }
        }
        Text(
            "Hold anywhere to exit",
            color = c.faint,
            fontSize = 12.sp,
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 16.dp),
        )
    }
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.Done(run: RunState) {
    val c = Thistle.colors
    Column(
        Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(80.dp).clip(CircleShape).background(kindColor(Kind.REST)), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Check, contentDescription = null, tint = c.onKind, modifier = Modifier.size(40.dp))
        }
        Text("Nice work!", color = c.ink, fontSize = 30.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 24.dp))
        Text(
            "${fmtShort(run.elapsedSec)} of ${run.timer.name.ifEmpty { "your timer" }}, all done.",
            color = c.muted,
            fontSize = 15.sp,
            modifier = Modifier.padding(top = 6.dp),
        )
        Box(
            Modifier.padding(top = 32.dp).height(52.dp).clip(CircleShape).background(c.brand)
                .clickable { RunController.dismiss() }.padding(horizontal = 40.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text("Done", color = c.onBrand, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        }
    }
}

// The ring empties as the step runs down.
@Composable
private fun Ring(kind: Kind, fraction: Float, modifier: Modifier, content: @Composable () -> Unit) {
    val c = Thistle.colors
    Box(modifier.aspectRatio(1f), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = size.minDimension * 0.035f
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawCircle(c.surface, radius = (size.minDimension - stroke) / 2, style = Stroke(stroke))
            drawArc(
                color = kindColor(kind),
                startAngle = -90f,
                sweepAngle = 360f * fraction.coerceIn(0f, 1f),
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) { content() }
    }
}

@Composable
private fun CircleButton(icon: ImageVector, label: String, sizeDp: Int, onClick: () -> Unit) {
    val c = Thistle.colors
    Box(
        Modifier.size(sizeDp.dp).clip(CircleShape).background(c.surface).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = label, tint = c.ink)
    }
}

// A pale green pill that fills with a mid green while the background is held.
@Composable
private fun HoldPill(modifier: Modifier) {
    val c = Thistle.colors
    val fill = remember { Animatable(0f) }
    LaunchedEffect(Unit) { fill.animateTo(1f, tween(HOLD_TO_EXIT_MS.toInt(), easing = LinearEasing)) }
    Box(modifier.clip(CircleShape).background(c.brandSoft)) {
        Box(Modifier.matchParentSize()) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(fill.value).background(c.brand.copy(alpha = 0.45f)))
        }
        Text("Keep holding to exit", color = c.onKind, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
    }
}
