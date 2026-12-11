package com.kit.dbsync.core.gen.structure

import com.kit.dbsync.core.model.IndexType
import com.kit.dbsync.core.model.TableIndex
import com.kit.dbsync.core.model.type.QuoteStr
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class IndexStructureMatcherTest {

    private fun index(name: String, type: IndexType = IndexType.NORMAL, vararg cols: String) =
        TableIndex("t", name, type, cols.map { QuoteStr(it.chars().toArray()) })

    @Test
    fun `same structure with different names is paired`() {
        val pairs = matchIndexesByStructure(
            listOf(index("t_a_b_idx", cols = arrayOf("a", "b"))),
            listOf(index("t_a_b_idx_2", cols = arrayOf("a", "b"))),
            ignoreCase = false
        )
        assertEquals(1, pairs.size)
        assertEquals("t_a_b_idx_2", pairs[0].second.indexName)
    }

    @Test
    fun `unique flag must match`() {
        val pairs = matchIndexesByStructure(
            listOf(index("d1", IndexType.UNIQUE, "a")),
            listOf(index("t1", IndexType.NORMAL, "a")),
            ignoreCase = false
        )
        assertTrue(pairs.isEmpty())
    }

    @Test
    fun `column case is ignored only when requested`() {
        val dev = listOf(index("d1", cols = arrayOf("A")))
        val test = listOf(index("t1", cols = arrayOf("a")))
        assertTrue(matchIndexesByStructure(dev, test, ignoreCase = false).isEmpty())
        assertEquals(1, matchIndexesByStructure(dev, test, ignoreCase = true).size)
    }

    @Test
    fun `primary indexes never participate`() {
        val pairs = matchIndexesByStructure(
            listOf(index("PRIMARY", IndexType.PRIMARY, "id")),
            listOf(index("PRIMARY", IndexType.PRIMARY, "id")),
            ignoreCase = false
        )
        assertTrue(pairs.isEmpty())
    }

    @Test
    fun `many to many is paired one to one in encounter order`() {
        val dev = listOf(index("d1", cols = arrayOf("a")), index("d2", cols = arrayOf("a")))
        val test = listOf(index("t1", cols = arrayOf("a")))
        val pairs = matchIndexesByStructure(dev, test, ignoreCase = false)
        assertEquals(1, pairs.size)
        assertEquals("d1", pairs[0].first.indexName)
        assertEquals("t1", pairs[0].second.indexName)
    }
}
