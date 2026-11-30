package net.robynm.thistle.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ArrangeTest {
    // a and b at the top; list A holds c and d; list B holds e.
    private val items = listOf("a" to null, "b" to null, "c" to "A", "d" to "A", "e" to "B")
    private val lists = listOf("A", "B")

    @Test
    fun reorderWithinTopLevel() {
        val rows = listOf(ItemRow("b"), ItemRow("a"), HeaderRow("A"), ItemRow("c"), ItemRow("d"), HeaderRow("B"), ItemRow("e"))
        val r = arrange(rows, items, lists)
        assertEquals(listOf("b" to null, "a" to null, "c" to "A", "d" to "A", "e" to "B"), r.items)
    }

    @Test
    fun dropUnderOpenHeaderJoinsThatList() {
        val rows = listOf(ItemRow("b"), HeaderRow("A"), ItemRow("c"), ItemRow("a"), ItemRow("d"), HeaderRow("B"), ItemRow("e"))
        val r = arrange(rows, items, lists)
        assertEquals(listOf("b" to null, "c" to "A", "a" to "A", "d" to "A", "e" to "B"), r.items)
    }

    @Test
    fun dropUnderClosedHeaderGoesToTheEnd() {
        // A is closed, so c and d aren't shown. a is dropped right under A's header.
        val rows = listOf(ItemRow("b"), HeaderRow("A"), ItemRow("a"), HeaderRow("B"), ItemRow("e"))
        val r = arrange(rows, items, lists)
        assertEquals(listOf("b" to null, "c" to "A", "d" to "A", "a" to "A", "e" to "B"), r.items)
    }

    @Test
    fun movingOutOfAListToTheTop() {
        val rows = listOf(ItemRow("e"), ItemRow("a"), ItemRow("b"), HeaderRow("A"), HeaderRow("B"))
        val r = arrange(rows, items, lists)
        assertEquals(listOf("e" to null, "a" to null, "b" to null, "c" to "A", "d" to "A"), r.items)
    }

    @Test
    fun reorderingListsKeepsTheirItems() {
        val rows = listOf(ItemRow("a"), ItemRow("b"), HeaderRow("B"), HeaderRow("A"))
        val r = arrange(rows, items, lists)
        assertEquals(listOf("B", "A"), r.listOrder)
        assertEquals(listOf("a" to null, "b" to null, "e" to "B", "c" to "A", "d" to "A"), r.items)
    }

    @Test
    fun nothingIsLost() {
        val r = arrange(emptyList(), items, lists)
        assertEquals(items.map { it.first }.toSet(), r.items.map { it.first }.toSet())
        assertEquals(lists, r.listOrder)
    }
}
