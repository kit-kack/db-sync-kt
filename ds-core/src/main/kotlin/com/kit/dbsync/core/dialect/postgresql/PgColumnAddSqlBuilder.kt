// Created by kitkack on 2026/1/10.
package com.kit.dbsync.core.dialect.postgresql

import com.kit.dbsync.core.gen.result.SqlGenerator
import com.kit.dbsync.core.gen.result.builder.SqlBuilder
import com.kit.dbsync.core.model.TableColumn
import com.kit.dbsync.core.model.TableColumnType

/**
 * PG添加字段SQL
 */
class PgColumnAddSqlBuilder(sqlGenerator: SqlGenerator, val column: TableColumn) : SqlBuilder(sqlGenerator) {
    override fun build(): String {
        val prefix = "${style("alter table")} ${sqlGenerator.transformedTableName}"
        val nonNullBlock = if (column.nonNull) {
            " " + style("not null")
        } else {
            ""
        }
        val defaultBlock = column.defaultEl?.let {
            " " + style("default") + " " + column.defaultEl
        } ?: ""
        val alterSql = "$prefix ${style("add column")} ${sqlGenerator.transformIfIsKeyword(column.columnName)} ${
            style(
                column.columnType.getSafeHumanReadableType().lowercase()
            )
        }$nonNullBlock$defaultBlock;"
        val commentBlock = column.remarks?.let {
            val comment = sqlGenerator.translateEscapeCharsWhenStorage(column.remarks!!, TableColumnType.TEXT_TYPE)
            "\n${style("comment on column")} ${sqlGenerator.transformedTableName}.${
                sqlGenerator.transformIfIsKeyword(
                    column.columnName
                )
            } ${style("is")} $comment;"
        } ?: ""
        return alterSql + commentBlock
    }
}