package com.kit.dbsync.core.diff

import com.kit.dbsync.core.action.SqlChannel
import com.kit.dbsync.core.config.property.StructureDiffItem
import com.kit.dbsync.core.gen.structure.internalDiffTableStructure
import com.kit.dbsync.core.model.IndexType
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.model.TableColumn
import com.kit.dbsync.core.model.TableColumnType
import com.kit.dbsync.core.model.TableForeignKey
import com.kit.dbsync.core.model.TableIndex
import com.kit.dbsync.core.model.TableRow
import com.kit.dbsync.core.model.type.QuoteStr
import com.kit.dbsync.core.result.SqlType
import com.kit.dbsync.core.utils.LookupKey
import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DiffRecorderTest {

    private fun column(
        name: String,
        type: String = "varchar(20)",
        nonNull: Boolean = false,
        default: String? = null,
        remark: String? = null,
        tableName: String = "t_user",
    ): TableColumn {
        val columnType = TableColumnType("varchar", 20, 0, 20)
        columnType.lowerHumanReadableType = type
        return TableColumn(tableName, name, columnType, nonNull, default, remark, null, false)
    }

    private fun table(
        columns: List<TableColumn>,
        primaryKeys: List<String> = listOf("id"),
        indexes: List<TableIndex> = emptyList(),
        foreignKeys: List<TableForeignKey> = emptyList(),
        tableName: String = "t_user",
    ): Table {
        return Table("public", tableName, "用户表", columns, primaryKeys, indexes, foreignKeys)
    }

    private fun row(table: Table, vararg pairs: Pair<String, Any?>): TableRow {
        val row = TableRow(table)
        pairs.forEach { (k, v) -> row[k] = v }
        return row
    }

    private fun quote(text: String): QuoteStr = QuoteStr(text.chars().toArray())

    private class RecordingChannel : SqlChannel {
        val collected = mutableListOf<SqlType<*>>()

        override fun <P> collect(sqlType: SqlType<LookupKey<P>>, params: P) {
            collected.add(sqlType)
        }

        override fun collect(sqlType: SqlType<Unit>) {
            collected.add(sqlType)
        }
    }

    @Test
    fun `value formatter keeps null and truncates long values`() {
        val nullResult = DiffValueFormatter.format(null, 10)
        assertNull(nullResult.text)
        assertFalse(nullResult.truncated)

        val longResult = DiffValueFormatter.format("0123456789abcdef", 10)
        assertEquals("0123456789…", longResult.text)
        assertTrue(longResult.truncated)

        val decimalResult = DiffValueFormatter.format(BigDecimal("1.2300"), 10)
        assertEquals("1.2300", decimalResult.text)
        assertFalse(decimalResult.truncated)

        val binaryResult = DiffValueFormatter.format(ByteArray(100) { 1 }, 4096)
        assertTrue(binaryResult.truncated)
        assertTrue(binaryResult.text!!.startsWith("[binary 100 bytes]"))
    }

    @Test
    fun `data collector records insert delete modify with caps`() {
        val recorder = DefaultDiffRecorderImpl(maxDetailRows = 2, maxValueLength = 100)
        val table = table(listOf(column("id", "int", nonNull = true), column("name"), column("remark")))
        val collector = recorder.createDataCollector("t_user")

        collector.recordInserted(row(table, "id" to 1, "name" to "a", "remark" to "r1"), listOf("id"), listOf("id", "name", "remark"))
        collector.recordInserted(row(table, "id" to 2, "name" to null, "remark" to "r2"), listOf("id"), listOf("id", "name", "remark"))
        collector.recordInserted(row(table, "id" to 3, "name" to "c", "remark" to "r3"), listOf("id"), listOf("id", "name", "remark"))

        collector.recordDeleted(row(table, "id" to 9, "name" to "z"), listOf("id"), listOf("id", "name", "remark"))
        collector.recordModified(
            row(table, "id" to 5, "name" to "new", "remark" to "same"),
            row(table, "id" to 5, "name" to "old", "remark" to "same"),
            listOf("name"),
            listOf("id"),
        )
        collector.finish(devRows = 10, testRows = 8, ignoredColumns = listOf("update_time"))

        val diff = recorder.buildReport(
            DiffSceneInfo("scene-1", "场景"),
            DiffRunConfig(),
            "2026-12-19T00:00:00+08:00",
        ).tables.single().data!!

        assertEquals("diff", diff.mode)
        assertEquals(10, diff.devRows)
        assertEquals(8, diff.testRows)
        assertEquals(listOf("update_time"), diff.ignoredColumns)
        assertEquals(3, diff.inserted.total)
        assertEquals(2, diff.inserted.rows.size)
        assertTrue(diff.inserted.truncated)
        assertEquals(1, diff.deleted.total)
        assertEquals("9", diff.deleted.rows.single().primaryKeys["id"])
        assertEquals(1, diff.modified.total)
        val modified = diff.modified.rows.single()
        assertEquals("new", modified.changes.single().dev)
        assertEquals("old", modified.changes.single().test)
        assertEquals("5", modified.primaryKeys["id"])
    }

    @Test
    fun `data collector keeps null values distinct from strings`() {
        val recorder = DefaultDiffRecorderImpl()
        val table = table(listOf(column("id", "int", nonNull = true), column("name")))
        val collector = recorder.createDataCollector("t_user")
        collector.recordInserted(row(table, "id" to 1, "name" to null), listOf("id"), listOf("id", "name"))
        collector.finish(devRows = 1, testRows = 0, ignoredColumns = emptyList())

        val inserted = recorder.buildReport(
            DiffSceneInfo("scene-1", "场景"), DiffRunConfig(), "now"
        ).tables.single().data!!.inserted
        assertNull(inserted.rows.single().values["name"])
        assertTrue(inserted.rows.single().values.containsKey("name"))
    }

    @Test
    fun `structure diff records both sides for changed items`() {
        val recorder = DefaultDiffRecorderImpl()
        val channel = RecordingChannel()
        val dev = table(
            columns = listOf(
                column("id", "int(11)", nonNull = true),
                column("name", "varchar(20)", nonNull = false, remark = "新注释"),
                column("age", "int(11)"),
            ),
            indexes = listOf(TableIndex("t_user", "idx_name", IndexType.NORMAL, listOf(quote("name")))),
            foreignKeys = listOf(
                TableForeignKey("t_user", "fk_role", listOf("role_id"), "t_role", listOf("id"), "CASCADE", "NO ACTION")
            ),
        )
        val test = table(
            columns = listOf(
                column("id", "int(11)", nonNull = true),
                column("name", "varchar(10)", nonNull = true, remark = "旧注释"),
                column("legacy", "varchar(5)"),
            ),
            indexes = listOf(TableIndex("t_user", "idx_old", IndexType.NORMAL, listOf(quote("legacy")))),
            foreignKeys = listOf(
                TableForeignKey("t_user", "fk_role", listOf("role_id"), "t_role", listOf("id"), "RESTRICT", "NO ACTION")
            ),
        )

        internalDiffTableStructure(
            channel, dev, test, true,
            setOf(StructureDiffItem.BASIC, StructureDiffItem.INDEX, StructureDiffItem.FOREIGN_INDEX),
            null,
            recorder,
        )

        val report = recorder.buildReport(DiffSceneInfo("s", "场景"), DiffRunConfig(), "now")
        val structure = report.tables.single().structure!!
        assertTrue(structure.existsInDev)
        assertTrue(structure.existsInTest)

        val addedColumn = structure.columns.single { it.name == "age" }
        assertEquals("added", addedColumn.change)
        assertEquals("int(11)", addedColumn.dev?.type)
        val removedColumn = structure.columns.single { it.name == "legacy" }
        assertEquals("removed", removedColumn.change)
        assertEquals("varchar(5)", removedColumn.test?.type)
        val modifiedColumn = structure.columns.single { it.name == "name" }
        assertEquals("modified", modifiedColumn.change)
        assertEquals(listOf("type", "nullable", "comment"), modifiedColumn.changedFields)
        assertEquals("varchar(20)", modifiedColumn.dev?.type)
        assertEquals("varchar(10)", modifiedColumn.test?.type)

        val addedIndex = structure.indexes.single { it.name == "idx_name" }
        assertEquals("added", addedIndex.change)
        val removedIndex = structure.indexes.single { it.name == "idx_old" }
        assertEquals("removed", removedIndex.change)

        val modifiedFk = structure.foreignKeys.single { it.name == "fk_role" }
        assertEquals("modified", modifiedFk.change)
        assertTrue(modifiedFk.changedFields.contains("deleteRule"))

        assertEquals(2, report.summary.structure.added)
        assertEquals(2, report.summary.structure.modified)
        assertEquals(2, report.summary.structure.removed)
        assertEquals(1, report.summary.tables.withDiff)
        assertFalse(report.summary.truncated)
    }

    @Test
    fun `missing table records all dev structure as added when basic enabled`() {
        val recorder = DefaultDiffRecorderImpl()
        val channel = RecordingChannel()
        val dev = table(columns = listOf(column("id", "int(11)", nonNull = true), column("name")))

        internalDiffTableStructure(
            channel, dev, null, true,
            setOf(StructureDiffItem.BASIC),
            null,
            recorder,
        )

        val structure = recorder.buildReport(DiffSceneInfo("s", "场景"), DiffRunConfig(), "now")
            .tables.single().structure!!
        assertTrue(structure.existsInDev)
        assertFalse(structure.existsInTest)
        assertEquals(2, structure.columns.size)
        assertTrue(structure.columns.all { it.change == "added" })
        assertEquals(1, channel.collected.size)
    }

    @Test
    fun `summary aggregates full overwrite and objects and custom handlers`() {
        val recorder = DefaultDiffRecorderImpl()
        recorder.recordStructure(
            "t_a",
            TableStructureDiff(columns = listOf(ColumnChange(name = "c", change = "added")))
        )
        recorder.recordData(
            "t_b",
            TableDataDiff(mode = "fullOverwrite", compared = false, reason = "fullMode", devRows = 5)
        )
        recorder.recordObject(ObjectDiff(kind = "view", name = "v_a", change = "modified", dev = "d", test = "t", reasons = listOf("definition changed")))
        recorder.recordObject(ObjectDiff(kind = "view", name = "v_b", change = "skipped", test = "t", policy = "structure-diff-drop=false"))
        recorder.recordCustomHandled("t_c", "data:DIFF", "myInterceptor")

        val report = recorder.buildReport(DiffSceneInfo("s", "场景"), DiffRunConfig(), "now")

        assertEquals(3, report.summary.tables.compared)
        assertEquals(2, report.summary.tables.withDiff)
        assertEquals(1, report.summary.structure.added)
        assertEquals(0, report.summary.data.inserted)
        assertEquals(1, report.summary.objects.modified)
        assertEquals(1, report.summary.objects.skipped)
        assertEquals(1, report.summary.customHandledCount)
        assertTrue(report.customHandled.single().interceptor == "myInterceptor")
        // 排序后表名按字母序
        assertEquals(listOf("t_a", "t_b", "t_c"), report.tables.map { it.name })
    }
}
