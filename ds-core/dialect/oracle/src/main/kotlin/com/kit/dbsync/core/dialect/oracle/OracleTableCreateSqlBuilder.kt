// Created by kitkack on 2026/3/21.
package com.kit.dbsync.core.dialect.oracle

import com.kit.dbsync.core.gen.result.SqlGenerator
import com.kit.dbsync.core.gen.result.builder.SqlBuilder
import com.kit.dbsync.core.model.Table
import org.springframework.core.style.StylerUtils.style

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
            // Oracle: DEFAULT before NOT NULL
            val defaultBlock = column.defaultEl?.let { " " + style("default") + " " + it } ?: ""
            val nonNullBlock = if (column.nonNull) " " + style("not null") else ""
            val paddedName = transformedNames[i].padEnd(maxNameLen)
            "    $paddedName ${
                style(
                    column.columnType.getSafeHumanReadableType().lowercase()
                )
            }$defaultBlock$nonNullBlock"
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
