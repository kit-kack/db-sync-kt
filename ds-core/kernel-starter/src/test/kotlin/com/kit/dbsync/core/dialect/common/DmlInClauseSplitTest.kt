package com.kit.dbsync.core.dialect.common

import com.kit.dbsync.core.dialect.oracle.OracleDialect
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.model.TableColumn
import com.kit.dbsync.core.model.TableColumnType
import com.kit.dbsync.core.model.TableRow
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.SqlOutputStyle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DmlInClauseSplitTest {

    private fun column(tableName: String, name: String, type: String, precision: Int): TableColumn {
        val columnType = TableColumnType(type, precision, 0, precision)
        columnType.lowerHumanReadableType = if (type == "int") "int(11)" else "$type($precision)"
        return TableColumn(tableName, name, columnType, true, null, null, null, false)
    }

    private fun table(): Table {
        val tableName = "t_user"
        return Table(
            schemaName = null,
            tableName = tableName,
            tableComment = null,
            columnList = listOf(
                column(tableName, "id", "int", 11),
                column(tableName, "name", "varchar", 20),
            ),
            primaryKeys = listOf("id"),
            indexList = emptyList(),
        )
    }

    private fun generator(table: Table) = SqlGenerator(
        table = table,
        dialectInstance = OracleDialect(),
        style = { it },
        transformIfIsKeyword = { it },
        isIncludeSchema = false,
        sqlOutputStyle = SqlOutputStyle.LOWERCASE,
    )

    private fun row(table: Table, id: Int, name: String = "n"): TableRow =
        TableRow(table).apply {
            this["id"] = id
            this["name"] = name
        }

    private fun inValueCounts(sql: String): List<Int> =
        sql.lines().filter { it.isNotBlank() }.map { line ->
            val start = line.indexOf(" in (") + " in (".length
            val end = line.lastIndexOf(" );")
            line.substring(start, end).split(",").size
        }

    @Test
    fun `delete group with more than 1000 values is split into multiple statements`() {
        val table = table()
        val rows = (1..1001).map { row(table, it) }
        val sql = DeleteSqlBuilder(generator(table), listOf("id"), rows).output()

        assertEquals(listOf(1000, 1), inValueCounts(sql))
        assertEquals(2, sql.lines().count { it.startsWith("delete from") })
        assertTrue(sql.startsWith("delete from t_user where id in ("))
        assertTrue(sql.contains("( 1001 )"))
    }

    @Test
    fun `delete group with exactly 1000 values stays in one statement`() {
        val table = table()
        val rows = (1..1000).map { row(table, it) }
        val sql = DeleteSqlBuilder(generator(table), listOf("id"), rows).output()

        assertEquals(listOf(1000), inValueCounts(sql))
        assertEquals(1, sql.lines().count { it.startsWith("delete from") })
    }

    @Test
    fun `update group with more than 1000 values is split into multiple statements`() {
        val table = table()
        val rows = (1..1001).map { row(table, it, "same") }
        val sql = UpdateSqlBuilder(
            generator(table),
            rows,
            isOnlyUpdateDiffColumn = true,
            manualMode = false,
            lowerLogicPrimaryKeys = listOf("id"),
        ).output()

        assertEquals(listOf(1000, 1), inValueCounts(sql))
        assertEquals(2, sql.lines().count { it.startsWith("update t_user set") })
        assertTrue(sql.contains("( 1001 )"))
    }
}
