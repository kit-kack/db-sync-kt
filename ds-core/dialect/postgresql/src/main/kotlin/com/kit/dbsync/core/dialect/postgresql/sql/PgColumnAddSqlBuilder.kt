// Created by kitkack on 2026/1/10.
package com.kit.dbsync.core.dialect.postgresql.sql


import com.kit.dbsync.core.dialect.postgresql.utils.PgUtils
import com.kit.dbsync.core.model.GeneratedColumnType
import com.kit.dbsync.core.model.TableColumn
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.builder.SqlBuilder

/**
 * PG添加字段SQL
 */
class PgColumnAddSqlBuilder(sqlGenerator: SqlGenerator, val column: TableColumn) : SqlBuilder(sqlGenerator) {
    override fun build(): String {
        val sb = StringBuilder()

        // ALTER TABLE ... ADD COLUMN
        sb.append(style("alter table"))
            .append(' ')
            .append(sqlGenerator.transformedTableName)
            .append(' ')
            .append(style("add column"))
            .append(' ')
            .append(sqlGenerator.transformIfIsKeyword(column.columnName))
            .append(' ')
            .append(style(column.columnType.getSafeLowerHumanReadableType()))

        // not null
        if (PgUtils.isNeedNotNullMarkedType(column)) {
            sb.append(' ').append(style("not null"))
        }

        // default
        column.defaultEl?.let {
            sb.append(' ').append(style("default")).append(" ").append(PgUtils.addBracketIfNeed(it, column.columnType,sqlGenerator))
        }

        // PostgreSQL 生成列支持
        if (column.generatedColumnType != GeneratedColumnType.NONE) {
            column.expr?.let { expr ->
                sb.append(' ')
                    .append(style("generated always as"))
                    .append(" (")
                    .append(expr.buildStr(this.sqlGenerator))
                    .append(") ")
                if (column.generatedColumnType == GeneratedColumnType.STORED) {
                    sb.append(' ').append(style("stored"))
                }
            }
        }

        sb.append(';')

        // comment
        column.remarks?.let {
            sb.append('\n')
                .append(PgColumnCommentModifySqlBuilder(sqlGenerator, column).output())
        }

        return sb.toString()
    }
}