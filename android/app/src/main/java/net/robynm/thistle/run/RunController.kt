// The one active run. The run screen and the notification both read `state` and call
// the same controls, so they can't disagree.
//
// Ticks are timed to land just after each whole second of the countdown, which is when
// a beep or step change can happen. While the run screen is on show they also come
// every 50 ms so the ring moves smoothly. RunService holds a wake lock while the run
// isn't paused, so these ticks keep coming with the screen off.
package net.robynm.thistle.run

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import net.robynm.thistle.ThistleApp
import net.robynm.thistle.data.Log
import net.robynm.thistle.model.HistoryEntry
import net.robynm.thistle.model.MIN_HISTORY_SECONDS
import net.robynm.thistle.model.Segment
import net.robynm.thistle.model.Timer
import net.robynm.thistle.model.flatten
import net.robynm.thistle.model.isoNow
import net.robynm.thistle.model.totalSeconds
import net.robynm.thistle.model.uid

data class RunState(
    val timer: Timer,
    // "timer" or "quick"
    val source: String,
    val segments: List<Segment>,
    val index: Int,
    val remainingMs: Long,
    val posMs: Long,
    val totalMs: Long,
    val paused: Boolean,
    val done: Boolean,
    // Set once the run is done, for the summary.
    val elapsedSec: Int,
) {
    val segment get() = segments[index]
    val next get() = segments.getOrNull(index + 1)
}

object RunController {
    private lateinit var app: Context
    private val handler = Handler(Looper.getMainLooper())
    private val beeper by lazy { Beeper() }

    private var engine: RunEngine? = null
    private var timer: Timer? = null
    private var source = "timer"
    private var startedAt = ""

    private val _state = MutableStateFlow<RunState?>(null)
    val state: StateFlow<RunState?> = _state.asStateFlow()

    // Set by the activity, so ticks can slow down while nothing is drawing the ring.
    var uiVisible = false
        set(value) {
            field = value
            schedule()
        }

    private val tick = Runnable { act { it.advance(now()) } }

    fun init(context: Context) {
        app = context.applicationContext
    }

    private fun now() = SystemClock.elapsedRealtime()

    // Returns false if the timer has nothing to run.
    fun start(t: Timer, src: String): Boolean {
        val segments = flatten(t)
        if (segments.isEmpty()) return false
        engine = RunEngine(segments, now())
        timer = t
        source = src
        startedAt = isoNow()
        Log.info("run.started", "timerId" to (if (src == "quick") null else t.id), "segments" to segments.size)
        publish()
        schedule()
        RunService.start(app)
        return true
    }

    fun togglePause() = act { it.togglePause(now()) }
    fun skip() = act { it.skip(now()) }
    fun back() = act { it.back(now()) }

    // Leaves a run before the end (× or hold to exit). It's saved as Partial if long enough.
    fun stop(exit: String) {
        val e = engine ?: return
        if (!e.done) {
            e.advance(now())
            record(e, exit)
        }
        clear()
    }

    // Closes the summary after a finished run.
    fun dismiss() {
        if (engine?.done == true) clear()
    }

    private fun clear() {
        handler.removeCallbacks(tick)
        engine = null
        timer = null
        _state.value = null
    }

    // For the volume setting, so you can hear a level before a run.
    fun testBeep(volume: Float) = beeper.play(Cue.GO, volume)

    private fun act(change: (RunEngine) -> Cue?) {
        val e = engine ?: return
        if (e.done) return
        val cue = change(e)
        if (cue != null && ThistleApp.settings.soundOn.value) beeper.play(cue, ThistleApp.settings.beepVolume.value)
        if (e.done) record(e, "done")
        publish()
        schedule()
    }

    private fun schedule() {
        handler.removeCallbacks(tick)
        val e = engine ?: return
        if (e.done || e.paused) return
        val toNextSecond = (e.remainingMs - 1).mod(1000L) + 1 + 2
        handler.postDelayed(tick, if (uiVisible) minOf(toNextSecond, 50L) else toNextSecond)
    }

    private fun publish() {
        val e = engine ?: return
        val t = timer ?: return
        _state.value = RunState(
            timer = t,
            source = source,
            segments = e.segments,
            index = e.index,
            remainingMs = e.remainingMs,
            posMs = e.posMs,
            totalMs = e.totalMs,
            paused = e.paused,
            done = e.done,
            elapsedSec = e.result().elapsedSec,
        )
    }

    private fun record(e: RunEngine, exit: String) {
        val t = timer ?: return
        val result = e.result()
        if (!result.completed && result.elapsedSec < MIN_HISTORY_SECONDS) return
        val entry = HistoryEntry(
            id = uid("h"),
            timerId = if (source == "quick") null else t.id,
            timerName = t.name,
            source = source,
            startedAt = startedAt,
            finishedAt = isoNow(),
            elapsedSec = result.elapsedSec,
            plannedSec = totalSeconds(t),
            progress = result.progress,
            completed = result.completed,
        )
        ThistleApp.store.update { it.copy(history = listOf(entry) + it.history) }
        Log.info("run.finished", "timerId" to entry.timerId, "completed" to entry.completed, "elapsedSec" to entry.elapsedSec, "exit" to exit)
    }
}
