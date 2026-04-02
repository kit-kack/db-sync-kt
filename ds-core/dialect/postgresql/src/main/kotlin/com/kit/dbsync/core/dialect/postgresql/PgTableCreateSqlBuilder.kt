// Created by kitkack on 2026/3/21.
package com.kit.dbsync.core.dialect.postgresql

import com.kit.dbsync.core.gen.result.SqlGenerator
import com.kit.dbsync.core.gen.result.builder.SqlBuilder
import com.kit.dbsync.core.model.IndexType
import com.kit.dbsync.core.model.Table
import org.springframework.core.style.StylerUtils.style

/**
 * PG表创建SQL生成器
 */
class PgTableCreateSqlBuilder(sqlGenerator: SqlGenerator, private val table: Table) : SqlBuilder(sqlGenerator) {

    override fun build(): String {
        val sb = StringBuilder()

        // CREATE TABLE (...)
        sb.append(style("create table if not exists"))
            .append(' ')
            .append(sqlGenerator.transformedTableName)
            .append(" (\n")

        val transformedNames = table.columnList.map { sqlGenerator.transformIfIsKeyword(it.columnName) }
        val maxNameLen = transformedNames.maxOfOrNull { it.length } ?: 0

        val parts = table.columnList.mapIndexed { i, column ->
            val nonNullBlock = if (column.nonNull) " " + style("not null") else ""
            val defaultBlock = column.defaultEl?.let { " " + style("default") + " " + it } ?: ""
            val paddedName = transformedNames[i].padEnd(maxNameLen)
            "    $paddedName ${
                style(
                    column.columnType.getSafeHumanReadableType().lowercase()
                )
            }$nonNullBlock$defaultBlock"
        }.toMutableList()

        if (table.primaryKeys.isNotEmpty()) {
            val pkCols = table.primaryKeys.joinToString(", ") { sqlGenerator.transformIfIsKeyword(it) }
            parts.add("    ${style("primary key")} ($pkCols)")
        }

        sb.append(parts.joinToString(",\n"))
            .append("\n);")

        // COMMENT ON TABLE

        val tableCommentVal = table.tableComment
        if (!tableCommentVal.isNullOrBlank()) {
            sb.append('\n')
                .append(PgTableCommentModifySqlBuilder(sqlGenerator, tableCommentVal).build())
        }

        // COMMENT ON COLUMN
        table.columnList.filter { !it.remarks.isNullOrBlank() }.forEach { column ->
            sb.append('\n')
                .append(PgColumnCommentModifySqlBuilder(sqlGenerator, column).build())
        }

        // Non-primary indexes
        table.indexList.filter { !it.isType(IndexType.PRIMARY) }.forEach { index ->
            sb.append('\n')
                .append(PgIndexCreateSqlBuilder(sqlGenerator, index).build())
        }

        return sb.toString()
    }
}
