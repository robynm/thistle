package net.robynm.thistle.model

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CounterTest {
    private val inSets = Counter("c", resetAt = 3, setLimit = 2)

    private fun Counter.tap(times: Int, delta: Int = 1) = (1..times).fold(this) { c, _ -> c.stepped(delta) }

    @Test
    fun oneLevelCounterJustCounts() {
        val c = Counter("c").tap(5)
        assertEquals(5, c.count)
        assertEquals(0, c.tap(9, -1).count)
    }

    @Test
    fun rollsOverAtOnceAndStopsAtTheLimit() {
        assertEquals(Counter("c", count = 2, resetAt = 3, setLimit = 2), inSets.tap(2))
        val oneSet = inSets.tap(3)
        assertEquals(0, oneSet.count)
        assertEquals(1, oneSet.sets)
        val done = inSets.tap(6)
        assertTrue(done.done)
        assertEquals(0, done.count)
        assertEquals(done, done.stepped(1))
    }

    @Test
    fun minusGoesBackIntoThePreviousSet() {
        val back = inSets.tap(6).stepped(-1)
        assertFalse(back.done)
        assertEquals(1, back.sets)
        assertEquals(2, back.count)
        assertEquals(inSets, inSets.stepped(-1))
    }

    @Test
    fun noLimitKeepsCountingSets() {
        val c = Counter("c", resetAt = 2).tap(21)
        assertEquals(10, c.sets)
        assertEquals(1, c.count)
    }

    @Test
    fun normalizingFoldsRepsIntoSetsAndCapsAtTheLimit() {
        assertEquals(Counter("c", count = 1, resetAt = 3, sets = 2), Counter("c", count = 7, resetAt = 3).normalized())
        assertEquals(Counter("c", count = 0, resetAt = 3, sets = 2, setLimit = 2), Counter("c", count = 9, resetAt = 3, setLimit = 2).normalized())
        assertEquals(Counter("c", count = 4), Counter("c", count = 4, sets = 3, setLimit = 5).normalized())
    }

    @Test
    fun backupKeepsTheSetFields() {
        val json = Json.parseToJsonElement("""{"id":"c","count":2,"resetAt":3,"sets":1,"setLimit":4}""") as JsonObject
        assertEquals(Counter("c", count = 2, resetAt = 3, sets = 1, setLimit = 4), cleanCounter(json))
        val old = Json.parseToJsonElement("""{"id":"c","count":2}""") as JsonObject
        assertEquals(Counter("c", count = 2), cleanCounter(old))
    }

    @Test
    fun detailText() {
        assertEquals("1 of 2 sets · resets at 3", inSets.tap(3).detail)
        assertEquals("2 of 2 sets", inSets.tap(6).detail)
        assertEquals("1 set · resets at 2", Counter("c", resetAt = 2).tap(2).detail)
    }
}
