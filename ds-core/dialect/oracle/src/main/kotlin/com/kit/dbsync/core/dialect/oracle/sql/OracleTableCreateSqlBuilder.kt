// Created by kitkack on 2026/3/21.
package com.kit.dbsync.core.dialect.oracle.sql

import com.kit.dbsync.core.dialect.oracle.utils.OracleUtils
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.builder.SqlBuilder
import com.kit.dbsync.core.utils.AlignRow
import com.kit.dbsync.core.utils.toAlignedStrList

/**
 * Oracle表创建SQL生成器
 */
class OracleTableCreateSqlBuilder(sqlGenerator: SqlGenerator, private val table: Table) : SqlBuilder(sqlGenerator) {

    override fun build(): String {
        val sb = StringBuilder()

        sb.append(style("create table"))
            .append(' ')
            .append(sqlGenerator.transformedTableName)
            .append(" (\n")

        val parts = table.columnList.mapIndexed { _, column ->
            AlignRow.of()
                .column("   ")
                .column(sqlGenerator.transformIfIsKeyword(column.columnName))
                .column(style(column.columnType.getSafeLowerHumanReadableType()))
                .column(column.expr != null) {
                    style("as") + " (" + column.expr!!.buildStr(this.sqlGenerator) + ')'
                }
                .column(column.defaultEl != null) {
                    style("default") + ' ' + OracleUtils.addBracketIfNeed(column.defaultEl!!, sqlGenerator.style)
                }
                .column(column.nonNull) { style("not null") }
        }.toAlignedStrList()

        sb.append(parts.joinToString(",\n"))
            .append("\n);")

        val tableCommentVal = table.tableComment
        if (!tableCommentVal.isNullOrBlank()) {
            sb.append('\n')
                .append(OracleTableCommentModifySqlBuilder(sqlGenerator, tableCommentVal).build())
        }

        table.columnList.filter { !it.remarks.isNullOrBlank() }.forEach { column ->
            sb.append('\n')
                .append(OracleColumnCommentModifySqlBuilder(sqlGenerator, column).build())
        }

        table.indexList.forEach { index ->
            sb.append('\n')
                .append(OracleIndexCreateSqlBuilder(sqlGenerator, index).build())
        }

        return sb.toString()
    }
}
