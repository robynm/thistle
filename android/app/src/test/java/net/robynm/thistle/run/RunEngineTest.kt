package net.robynm.thistle.run

import net.robynm.thistle.model.Block
import net.robynm.thistle.model.Kind
import net.robynm.thistle.model.Step
import net.robynm.thistle.model.Timer
import net.robynm.thistle.model.flatten
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RunEngineTest {
    // Get ready 5s, work 10s, rest 5s, work 10s.
    private fun engine() = RunEngine(
        flatten(Timer("t", "", null, listOf(Block("b", "", 2, listOf(Step("w", Kind.WORK, "", 10), Step("r", Kind.REST, "", 5)))))),
        now = 0,
    )

    @Test
    fun countsDownAndMovesToNextStep() {
        val e = engine()
        assertNull(e.advance(1000))
        assertEquals(Cue.COUNT, e.advance(2001)) // 3 left
        assertEquals(Cue.COUNT, e.advance(3001))
        assertEquals(Cue.COUNT, e.advance(4001))
        assertEquals(Cue.GO, e.advance(5001))
        assertEquals(Kind.WORK, e.segment.kind)
    }

    @Test
    fun lateTickLandsOnRightStepWithOneCue() {
        val e = engine()
        assertEquals(Cue.GO, e.advance(21_000))
        assertEquals(3, e.index)
        assertEquals(9_000, e.remainingMs)
    }

    @Test
    fun pauseStopsTime() {
        val e = engine()
        e.togglePause(1000)
        e.advance(60_000)
        assertEquals(1000, e.posMs)
        e.togglePause(60_000)
        e.advance(61_000)
        assertEquals(2000, e.posMs)
    }

    @Test
    fun backRestartsThenGoesToPrevious() {
        val e = engine()
        e.advance(9000) // 4s into work
        assertEquals(Cue.GO, e.back(9000))
        assertEquals(1, e.index)
        assertEquals(5000, e.posMs)
        e.back(9000) // 0s into work: previous step
        assertEquals(0, e.index)
    }

    @Test
    fun skipPastEndFinishes() {
        val e = engine()
        repeat(3) { e.skip(0) }
        assertEquals(Cue.FINISH, e.skip(0))
        assertTrue(e.done)
        assertTrue(e.result().completed)
    }

    @Test
    fun resultCountsOnlyActiveTimeAfterGetReady() {
        val e = engine()
        e.advance(15_000)
        val r = e.result()
        assertFalse(r.completed)
        assertEquals(10, r.elapsedSec)
        assertEquals(10.0 / 25.0, r.progress, 1e-9)
    }
}
