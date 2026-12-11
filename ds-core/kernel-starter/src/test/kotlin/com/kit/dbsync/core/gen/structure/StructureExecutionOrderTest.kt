package com.kit.dbsync.core.gen.structure

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StructureExecutionOrderTest {

    private val order = StructureExecutionOrder(mapOf("user" to 0, "order" to 1))

    @Test
    fun `object namespaces map to their phases`() {
        assertEquals(StructureExecutionOrder.PHASE_SEQUENCE, order.phaseOf("@sequence"))
        assertEquals(StructureExecutionOrder.PHASE_TABLE, order.phaseOf("user"))
        assertEquals(StructureExecutionOrder.PHASE_PUBLIC, order.phaseOf("@db-sync-public@"))
        assertEquals(StructureExecutionOrder.PHASE_VIEW, order.phaseOf("@view"))
        assertEquals(StructureExecutionOrder.PHASE_FUNCTION, order.phaseOf("@function"))
        assertEquals(StructureExecutionOrder.PHASE_PROCEDURE, order.phaseOf("@procedure"))
        assertEquals(StructureExecutionOrder.PHASE_TRIGGER, order.phaseOf("@trigger"))
    }

    @Test
    fun `comparator orders phases then topo index then name`() {
        val sorted = listOf(
            "@trigger",
            "order",
            "@sequence",
            "zzz",
            "user",
            "@view",
            "@function",
            "@procedure",
            "@db-sync-public@"
        )
            .sortedWith(order.comparator())
        assertEquals(
            listOf(
                "@sequence",
                "user",
                "order",
                "zzz",
                "@db-sync-public@",
                "@view",
                "@function",
                "@procedure",
                "@trigger"
            ),
            sorted
        )
    }

    @Test
    fun `tables outside topo order sort after known tables by name`() {
        val sorted = listOf("b_unknown", "user", "a_unknown").sortedWith(order.comparator())
        assertEquals(listOf("user", "a_unknown", "b_unknown"), sorted)
    }

    @Test
    fun `fallback comparator is lexicographic`() {
        val sorted = listOf("B", "a", "@x").sortedWith(StructureExecutionOrder.FALLBACK_COMPARATOR)
        assertEquals(listOf("@x", "B", "a"), sorted)
        assertTrue(StructureExecutionOrder.NAMESPACE_TITLE.containsKey("@view"))
    }
}
