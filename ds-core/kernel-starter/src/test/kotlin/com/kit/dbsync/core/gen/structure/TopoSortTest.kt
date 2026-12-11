package com.kit.dbsync.core.gen.structure

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TopoSortTest {

    @Test
    fun `empty vertices`() {
        val r = topoSort(emptySet(), emptySet())
        assertTrue(r.order.isEmpty())
        assertTrue(r.cyclic.isEmpty())
    }

    @Test
    fun `no edges yields name order`() {
        val r = topoSort(setOf("b", "a", "c"), emptySet())
        assertEquals(listOf("a", "b", "c"), r.order)
    }

    @Test
    fun `parent is emitted before child`() {
        val r = topoSort(setOf("order_item", "order", "user"), setOf("user" to "order", "order" to "order_item"))
        assertEquals(listOf("user", "order", "order_item"), r.order)
    }

    @Test
    fun `diamond keeps topological order and stable tie break`() {
        val r = topoSort(
            setOf("d", "b", "c", "a"),
            setOf("a" to "b", "a" to "c", "b" to "d", "c" to "d")
        )
        assertEquals(listOf("a", "b", "c", "d"), r.order)
    }

    @Test
    fun `cycle nodes are appended sorted and reported`() {
        val r = topoSort(setOf("x", "y", "z"), setOf("x" to "y", "y" to "x", "z" to "x"))
        assertEquals(listOf("z", "x", "y"), r.order)
        assertEquals(listOf("x", "y"), r.cyclic)
    }

    @Test
    fun `edges pointing outside vertices are ignored`() {
        val r = topoSort(setOf("child"), setOf("other" to "child"))
        assertEquals(listOf("child"), r.order)
    }
}
