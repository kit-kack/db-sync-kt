package com.kit.dbsync.core.diff

import com.kit.dbsync.core.config.property.MetaProperty
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DiffMetaConfigTest {

    private fun meta(vararg pairs: Pair<String, Any?>): Map<*, *> = mapOf(*pairs)

    @Test
    fun `visual diff support defaults to true and can be disabled`() {
        assertTrue(MetaProperty.resolveVisualDiffSupport(emptyMap<String, Any?>()))
        assertTrue(MetaProperty.resolveVisualDiffSupport(meta("visual-diff-support" to true)))
        assertTrue(MetaProperty.resolveVisualDiffSupport(meta("visual-diff-support" to "true")))
        assertFalse(MetaProperty.resolveVisualDiffSupport(meta("visual-diff-support" to false)))
        assertFalse(MetaProperty.resolveVisualDiffSupport(meta("visual-diff-support" to "false")))
    }

    @Test
    fun `data count limit defaults to 10 and accepts numeric forms`() {
        assertEquals(10, MetaProperty.resolveVisualDiffDataCountLimit(emptyMap<String, Any?>()))
        assertEquals(10, MetaProperty.resolveVisualDiffDataCountLimit(meta("visual-diff-data-count-limit" to 10)))
        assertEquals(3, MetaProperty.resolveVisualDiffDataCountLimit(meta("visual-diff-data-count-limit" to 3)))
        assertEquals(5, MetaProperty.resolveVisualDiffDataCountLimit(meta("visual-diff-data-count-limit" to "5")))
        assertEquals(0, MetaProperty.resolveVisualDiffDataCountLimit(meta("visual-diff-data-count-limit" to 0)))
        assertEquals(10, MetaProperty.resolveVisualDiffDataCountLimit(meta("visual-diff-data-count-limit" to -1)))
        assertEquals(10, MetaProperty.resolveVisualDiffDataCountLimit(meta("visual-diff-data-count-limit" to "abc")))
    }

    @Test
    fun `recorder default detail limit matches meta default`() {
        assertEquals(MetaProperty.DEFAULT_VISUAL_DIFF_DATA_COUNT_LIMIT, DefaultDiffRecorderImpl().maxDetailRows)
    }
}
