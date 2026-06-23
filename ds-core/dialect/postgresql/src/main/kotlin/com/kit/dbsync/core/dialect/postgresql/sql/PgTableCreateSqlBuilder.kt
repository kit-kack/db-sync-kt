// Created by kitkack on 2026/3/21.
package com.kit.dbsync.core.dialect.postgresql.sql

import com.kit.dbsync.core.dialect.postgresql.sql.utils.PgUtils
import com.kit.dbsync.core.model.GeneratedColumnType
import com.kit.dbsync.core.model.IndexType
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.builder.SqlBuilder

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
            val builder = StringBuilder()
            val paddedName = transformedNames[i].padEnd(maxNameLen)
            builder.append("    ")
                // column name
                .append(paddedName).append(' ')
                // type
                .append(style(column.columnType.getSafeLowerHumanReadableType()))
            // not null
            if (PgUtils.isNeedNotNullMarkedType(column)) {
                builder.append(' ').append(style("not null"))
            }
            // default
            column.defaultEl?.let {
                builder.append(' ').append(style("default")).append(" ")
                    .append(PgUtils.addBracketIfNeed(it, sqlGenerator.style))
            }
            // PostgreSQL 生成列支持
            if (column.generatedColumnType != GeneratedColumnType.NONE) {
                column.expr?.let { expr ->
                    builder.append(' ')
                        .append(style("generated always as"))
                        .append(" (")
                        .append(expr.buildStr(this.sqlGenerator))
                        .append(") ")
                    if (column.generatedColumnType == GeneratedColumnType.STORED) {
                        builder.append(' ').append(style("stored"))
                    }
                }
            }
            builder.toString()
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
