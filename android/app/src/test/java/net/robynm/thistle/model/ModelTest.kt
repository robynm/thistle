package net.robynm.thistle.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class ModelTest {
    private fun timer(vararg steps: Pair<Kind, Int>, reps: Int = 1) =
        Timer("t", "T", null, listOf(Block("b", "", reps, steps.mapIndexed { i, (k, s) -> Step("s$i", k, "", s) })))

    private fun allIds(t: Timer) = listOf(t.id) + t.blocks.map { it.id } + t.blocks.flatMap { b -> b.steps.map { it.id } }

    @Test
    fun copyTimerGivesNewIdsThroughout() {
        val original = timer(Kind.WORK to 40, Kind.REST to 20)
        val copy = copyTimer(original)
        assertEquals("T (copy)", copy.name)
        assertEquals(totalSeconds(original), totalSeconds(copy))
        assertEquals(emptySet<String>(), allIds(copy).toSet() intersect allIds(original).toSet())
    }

    @Test
    fun newTimerIsEightRoundsOfWorkAndRest() {
        val t = newTimer()
        assertEquals(8, t.blocks.single().reps)
        assertEquals(listOf(Kind.WORK to 40, Kind.REST to 20), t.blocks.single().steps.map { it.kind to it.seconds })
    }

    @Test
    fun flattenAddsGetReadyAndDropsTrailingRestAndZeroSteps() {
        val segs = flatten(timer(Kind.WORK to 40, Kind.WARMUP to 0, Kind.REST to 20, reps = 3))
        assertEquals(listOf(Kind.READY, Kind.WORK, Kind.REST, Kind.WORK, Kind.REST, Kind.WORK), segs.map { it.kind })
        assertEquals("Work", segs[1].name)
        assertEquals(3, segs.last().rep)
    }

    @Test
    fun flattenOfEmptyTimerHasNoGetReady() {
        assertEquals(emptyList<Segment>(), flatten(timer(Kind.REST to 20)))
    }

    @Test
    fun quickTotalsSkipLastRest() {
        assertEquals(8 * 40 + 7 * 20, totalSeconds(quickTimer(Quick(40, 20, 8))))
    }

    @Test
    fun formatting() {
        assertEquals("1:15", fmtClock(75))
        assertEquals("1:02:05", fmtClock(3725))
        assertEquals("1m 30s", fmtShort(90))
        assertEquals("1h 5m", fmtShort(3900))
        assertEquals(90, parseClock("1:30"))
        assertEquals(45, parseClock("45"))
        assertNull(parseClock("1:2:3:4"))
    }

    @Test
    fun parseBackupCleansRecords() {
        val text = """
            {"format":"thistle-backup-v1","data":{
              "timers":[
                {"id":"t1","name":"A","listId":"l1","blocks":[{"id":"b","reps":"200","steps":[
                  {"id":"s","kind":"work","seconds":40.4},{"kind":"bogus","seconds":5}]}]},
                {"name":"no id"}
              ],
              "lists":[{"id":"l1","name":"Legs"}],
              "history":[{"id":"h","startedAt":"2026-01-01T00:00:00.000Z","progress":3,"completed":true}],
              "quick":{"work":30}
            }}
        """.trimIndent()
        val p = parseBackup(text)
        assertEquals(1, p.timers.size)
        assertEquals(99, p.timers[0].blocks[0].reps)
        assertEquals(1, p.timers[0].blocks[0].steps.size)
        assertEquals(40, p.timers[0].blocks[0].steps[0].seconds)
        assertEquals(1.0, p.history[0].progress, 0.0)
        assertEquals(Quick(30, 20, 8), p.quick)
        assertNull(p.counters)
        assertEquals(1, p.skipped)
    }

    @Test
    fun parseBackupRejectsOtherFiles() {
        assertThrows(BackupException::class.java) { parseBackup("not json") }
        assertThrows(BackupException::class.java) { parseBackup("""{"format":"other","data":{}}""") }
    }

    @Test
    fun backupRoundTrips() {
        val data = AppData(
            timers = listOf(timer(Kind.WORK to 30)),
            counters = listOf(Counter("c1", "Reps", "green", 4)),
        )
        val p = parseBackup(buildBackup(data))
        assertEquals(data.timers, p.timers)
        assertEquals(data.counters, p.counters)
    }

    @Test
    fun mergeKeepsExistingAndReplaceLeavesCountersWithoutThem() {
        val current = AppData(timers = listOf(timer(Kind.WORK to 30)), counters = listOf(Counter("c1")))
        val incoming = ParsedBackup(
            timers = listOf(timer(Kind.WORK to 99), timer(Kind.WORK to 10).copy(id = "t2")),
            lists = emptyList(), history = emptyList(), quick = null, counters = null, counterLists = null, skipped = 0,
        )
        val (merged, added) = applyImport(current, incoming, ImportMode.MERGE)
        assertEquals(1, added.timers)
        assertEquals(30, merged.timers.first { it.id == "t" }.blocks[0].steps[0].seconds)

        val (replaced, _) = applyImport(current, incoming, ImportMode.REPLACE)
        assertEquals(listOf("t", "t2"), replaced.timers.map { it.id })
        assertEquals(current.counters, replaced.counters)
    }
}
