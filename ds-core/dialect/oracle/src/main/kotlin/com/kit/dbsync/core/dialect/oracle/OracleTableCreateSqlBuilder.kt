// Created by kitkack on 2026/3/21.
package com.kit.dbsync.core.dialect.oracle

import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.builder.SqlBuilder

/**
 * Oracle表创建SQL生成器
 */
class OracleTableCreateSqlBuilder(sqlGenerator: SqlGenerator, private val table: Table) : SqlBuilder(sqlGenerator) {

    override fun build(): String {
        val sb = StringBuilder()

        // CREATE TABLE (...)
        sb.append(style("create table"))
            .append(' ')
            .append(sqlGenerator.transformedTableName)
            .append(" (\n")

        val transformedNames = table.columnList.map { sqlGenerator.transformIfIsKeyword(it.columnName) }
        val maxNameLen = transformedNames.maxOfOrNull { it.length } ?: 0

        val parts = table.columnList.mapIndexed { i, column ->
            val builder = StringBuilder()
            val paddedName = transformedNames[i].padEnd(maxNameLen)
            builder.append("    ")
                // column name
                .append(paddedName).append(' ')
                // type
                .append(style(column.columnType.getSafeHumanReadableType().lowercase()))
            // expression
            column.expr?.let {
                builder.append(' ')
                    .append(style("as"))
                    .append(" (")
                    .append(it.buildStr(this.sqlGenerator))
                    .append(')')
            }
            // default
            column.defaultEl?.let {
                builder.append(' ').append(style("default")).append(" (").append(it).append(')')
            }
            // not null
            if (column.nonNull) {
                builder.append(' ').append(style("not null"))
            }
            builder.toString()
        }

        sb.append(parts.joinToString(",\n"))
            .append("\n);")


        // COMMENT ON TABLE
        val tableCommentVal = table.tableComment
        if (!tableCommentVal.isNullOrBlank()) {
            sb.append('\n')
                .append(OracleTableCommentModifySqlBuilder(sqlGenerator, tableCommentVal).build())
        }

        // COMMENT ON COLUMN
        table.columnList.filter { !it.remarks.isNullOrBlank() }.forEach { column ->
            sb.append('\n')
                .append(OracleColumnCommentModifySqlBuilder(sqlGenerator, column).build())
        }


        // All indexes (including PRIMARY KEY) via OracleIndexCreateSqlBuilder
        table.indexList.forEach { index ->
            sb.append('\n')
                .append(OracleIndexCreateSqlBuilder(sqlGenerator, index).build())
        }

        return sb.toString()
    }
}
