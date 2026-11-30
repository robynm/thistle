// Steps through a flattened timer. It has no clock of its own: every call passes the
// current time, and position moves on by the time since the last call. So a late
// call (the CPU slept, the tick ran late) lands on the right step with a single cue.
package net.robynm.thistle.run

import net.robynm.thistle.model.BACK_RESTART_MS
import net.robynm.thistle.model.Kind
import net.robynm.thistle.model.Segment
import kotlin.math.max
import kotlin.math.roundToInt

enum class Cue {
    // 3-2-1 before a step ends.
    COUNT,
    // A new step starts.
    GO,
    // The whole timer is done.
    FINISH,
}

data class RunResult(val completed: Boolean, val elapsedSec: Int, val progress: Double)

class RunEngine(val segments: List<Segment>, now: Long) {
    init {
        require(segments.isNotEmpty()) { "A run needs at least one segment" }
    }

    // offsets[i] is when segment i starts (ms); offsets[n] is the end.
    private val offsets = LongArray(segments.size + 1).also { o ->
        segments.forEachIndexed { i, s -> o[i + 1] = o[i] + s.seconds * 1000L }
    }
    val totalMs = offsets.last()
    val readyMs = if (segments[0].kind == Kind.READY) segments[0].seconds * 1000L else 0L

    var posMs = 0L
        private set
    var index = 0
        private set
    var paused = false
        private set
    var done = false
        private set
    private var last = now
    // Run time after get-ready, not counting pauses.
    private var activeMs = 0L
    private var lastWhole: Long? = null

    val remainingMs get() = max(0L, offsets[index + 1] - posMs)
    val segment get() = segments[index]

    private fun indexAt(pos: Long): Int {
        var i = 0
        while (i < segments.size - 1 && offsets[i + 1] <= pos) i++
        return i
    }

    // Moves the position up to `now` and returns the cue to play, if any.
    fun advance(now: Long): Cue? {
        if (done) return null
        if (!paused) {
            val prev = posMs
            posMs = minOf(totalMs, posMs + max(0L, now - last))
            activeMs += max(0L, posMs - max(prev, readyMs))
        }
        last = now

        val i = indexAt(posMs)
        val whole = (offsets[i + 1] - posMs + 999) / 1000
        val cue = when {
            posMs >= totalMs -> {
                done = true
                Cue.FINISH
            }
            i != index -> {
                index = i
                Cue.GO
            }
            !paused && lastWhole != null && whole < lastWhole!! && whole in 1..3 -> Cue.COUNT
            else -> null
        }
        lastWhole = whole
        return cue
    }

    fun togglePause(now: Long): Cue? {
        val cue = advance(now)
        paused = !paused
        last = now
        return cue
    }

    fun skip(now: Long): Cue? = jumpTo(now) { index + 1 }

    // Restarts the step if more than BACK_RESTART_MS into it, otherwise goes to the previous one.
    fun back(now: Long): Cue? = jumpTo(now) {
        if (posMs - offsets[index] > BACK_RESTART_MS || index == 0) index else index - 1
    }

    // Moves to the start of segment `pick()`; segments.size means the end.
    private fun jumpTo(now: Long, pick: () -> Int): Cue? {
        val passed = advance(now)
        if (done) return passed
        val target = pick()
        posMs = offsets[target]
        last = now
        lastWhole = null
        if (posMs >= totalMs) return advance(now)
        index = target
        return Cue.GO
    }

    // Only the part of the run after get-ready counts towards progress.
    fun result(): RunResult {
        val span = totalMs - readyMs
        val progress = if (span > 0) ((posMs - readyMs).toDouble() / span).coerceIn(0.0, 1.0) else 1.0
        return RunResult(done, (activeMs / 1000.0).roundToInt(), progress)
    }
}
