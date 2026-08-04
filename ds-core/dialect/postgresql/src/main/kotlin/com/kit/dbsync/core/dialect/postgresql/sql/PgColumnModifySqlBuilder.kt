// Created by kitkack on 2026/1/10.
package com.kit.dbsync.core.dialect.postgresql.sql

import com.kit.dbsync.core.dialect.common.ColumnDropSqlBuilder
import com.kit.dbsync.core.dialect.postgresql.utils.PgUtils
import com.kit.dbsync.core.model.TableColumn
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.builder.SqlBuilder

/**
 * PG修改字段SQL
 */
class PgColumnModifySqlBuilder(sqlGenerator: SqlGenerator, val column: TableColumn) : SqlBuilder(sqlGenerator) {
    override fun build(): String {
        val sb = StringBuilder()
        if (column.expr != null) {
            // PG不支持直接修改字段为生成列，需要删除重建
            sb.append(ColumnDropSqlBuilder(sqlGenerator, column).build())
                .appendLine()
                .append(PgColumnAddSqlBuilder(sqlGenerator, column).build())
            return sb.toString()
        }


        // ALTER TABLE ... ALTER COLUMN ... TYPE
        sb.append(style("alter table"))
            .append(' ')
            .append(sqlGenerator.transformedTableName)
            .append(' ')
            .append(style("alter column"))
            .append(' ')
            .append(sqlGenerator.transformIfIsKeyword(column.columnName))
            .append(' ')
            .append(style("type"))
            .append(' ')
            .append(style(column.columnType.getSafeLowerHumanReadableType()))

        // not null
        if (column.nonNull) {
            sb.append(' ').append(style("not null"))
        }

        // default
        column.defaultEl?.let {
            sb.append(' ').append(style("default")).append(" ").append(PgUtils.addBracketIfNeed(it, column.columnType,sqlGenerator))
        }

        sb.append(';')

        // comment
        column.remarks?.let {
            sb.append('\n')
                .append(PgColumnCommentModifySqlBuilder(sqlGenerator, column).build())
        }

        return sb.toString()
    }
}