package com.kit.dbsync.core.gen.structure

import com.kit.dbsync.core.action.SqlChannel
import com.kit.dbsync.core.config.property.StructureDiffItem
import com.kit.dbsync.core.diff.DefaultDiffRecorderImpl
import com.kit.dbsync.core.diff.DiffRunConfig
import com.kit.dbsync.core.diff.DiffSceneInfo
import com.kit.dbsync.core.model.DefaultValueNormalizer
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.model.TableColumn
import com.kit.dbsync.core.model.TableColumnType
import com.kit.dbsync.core.result.SqlType
import com.kit.dbsync.core.utils.LookupKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ColumnDefaultCompareTest {

    private class RecordingChannel : SqlChannel {
        val collected = mutableListOf<SqlType<*>>()

        override fun <P> collect(sqlType: SqlType<LookupKey<P>>, params: P) {
            collected.add(sqlType)
        }

        override fun collect(sqlType: SqlType<Unit>) {
            collected.add(sqlType)
        }
    }

    private fun column(
        name: String,
        defaultEl: String?,
        compareDefaultEl: String? = defaultEl,
        remark: String? = null,
    ): TableColumn {
        val columnType = TableColumnType("varchar", 20, 0, 20)
        columnType.lowerHumanReadableType = "varchar(20)"
        return TableColumn(
            tableName = "comm_archive_file",
            columnName = name,
            columnType = columnType,
            nonNull = false,
            defaultEl = defaultEl,
            remarks = remark,
            expr = null,
            isAutoIncrement = false,
            compareDefaultEl = compareDefaultEl,
        )
    }

    private fun table(column: TableColumn) = Table(
        schemaName = null,
        tableName = "comm_archive_file",
        tableComment = null,
        columnList = listOf(column),
        primaryKeys = emptyList(),
        indexList = emptyList(),
    )

    @Test
    fun `quoted oracle default equals unquoted mysql literal`() {
        assertEquals(
            DefaultValueNormalizer.sqlExpressionDefaultKey("'A'"),
            DefaultValueNormalizer.mysqlDefaultKey("A", isExpressionDefault = false),
        )
        assertEquals(
            DefaultValueNormalizer.sqlExpressionDefaultKey("'defaults'"),
            DefaultValueNormalizer.mysqlDefaultKey("defaults", isExpressionDefault = false),
        )
    }

    @Test
    fun `string literal and expression default do not collide`() {
        assertNotEquals(
            DefaultValueNormalizer.sqlExpressionDefaultKey("'CURRENT_TIMESTAMP'"),
            DefaultValueNormalizer.sqlExpressionDefaultKey("CURRENT_TIMESTAMP"),
        )
        assertEquals(
            DefaultValueNormalizer.sqlExpressionDefaultKey("'CURRENT_TIMESTAMP'"),
            DefaultValueNormalizer.mysqlDefaultKey("CURRENT_TIMESTAMP", isExpressionDefault = false),
        )
        assertEquals(
            DefaultValueNormalizer.sqlExpressionDefaultKey("CURRENT_TIMESTAMP"),
            DefaultValueNormalizer.mysqlDefaultKey("CURRENT_TIMESTAMP", isExpressionDefault = true),
        )
        assertEquals(
            "expression:nextval('seq'::regclass)",
            DefaultValueNormalizer.sqlExpressionDefaultKey("nextval('seq'::regclass)"),
        )
    }

    @Test
    fun `quoted literal escape and number literal normalize`() {
        assertEquals(
            DefaultValueNormalizer.sqlExpressionDefaultKey("'it''s'"),
            DefaultValueNormalizer.mysqlDefaultKey("it's", isExpressionDefault = false),
        )
        assertEquals(
            DefaultValueNormalizer.sqlExpressionDefaultKey("0"),
            DefaultValueNormalizer.mysqlDefaultKey("0", isExpressionDefault = false),
        )
        assertNull(DefaultValueNormalizer.sqlExpressionDefaultKey("NULL"))
        assertNull(DefaultValueNormalizer.sqlExpressionDefaultKey(null))
    }

    @Test
    fun `manually constructed column falls back to raw default`() {
        assertTrue(column("eftflag", "'A'").isDiff(column("eftflag", "A")))
    }

    @Test
    fun `same default in different dialect text does not trigger column modify`() {
        val devColumn = column("eftflag", "'A'", DefaultValueNormalizer.sqlExpressionDefaultKey("'A'"))
        val testColumn = column("eftflag", "A", DefaultValueNormalizer.mysqlDefaultKey("A", false))
        assertFalse(devColumn.isDiff(testColumn))

        val channel = RecordingChannel()
        internalDiffTableStructure(
            channel, table(devColumn), table(testColumn), true,
            setOf(StructureDiffItem.BASIC), null, null,
        )
        assertTrue(channel.collected.isEmpty())
    }

    @Test
    fun `different defaults still trigger column modify`() {
        val devColumn = column("eftflag", "'A'", DefaultValueNormalizer.sqlExpressionDefaultKey("'A'"))
        val testColumn = column("eftflag", "B", DefaultValueNormalizer.mysqlDefaultKey("B", false))
        assertTrue(devColumn.isDiff(testColumn))

        val channel = RecordingChannel()
        internalDiffTableStructure(
            channel, table(devColumn), table(testColumn), true,
            setOf(StructureDiffItem.BASIC), null, null,
        )
        assertEquals(listOf<SqlType<*>>(SqlType.MODIFY_COLUMN), channel.collected)
    }

    @Test
    fun `normalized equal default is not listed in changed fields`() {
        val devColumn = column(
            "eftflag", "'A'", DefaultValueNormalizer.sqlExpressionDefaultKey("'A'"), remark = "新注释"
        )
        val testColumn = column(
            "eftflag", "A", DefaultValueNormalizer.mysqlDefaultKey("A", false), remark = "旧注释"
        )
        val recorder = DefaultDiffRecorderImpl()
        val channel = RecordingChannel()
        internalDiffTableStructure(
            channel, table(devColumn), table(testColumn), true,
            setOf(StructureDiffItem.BASIC), null, recorder,
        )

        val report = recorder.buildReport(DiffSceneInfo("s", "场景"), DiffRunConfig(), "now")
        val changed = report.tables.single().structure!!.columns.single()
        assertEquals("modified", changed.change)
        assertEquals(listOf("comment"), changed.changedFields)
        assertEquals("'A'", changed.dev?.defaultValue)
        assertEquals("A", changed.test?.defaultValue)
    }
}
