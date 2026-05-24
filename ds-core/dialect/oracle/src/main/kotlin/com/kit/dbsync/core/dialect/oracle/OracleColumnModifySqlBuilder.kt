// Created by kitkack on 2026/1/10.
package com.kit.dbsync.core.dialect.oracle

import com.kit.dbsync.core.model.TableColumn
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.builder.SqlBuilder

/**
 * oracle添加字段SQL
 */
class OracleColumnModifySqlBuilder(sqlGenerator: SqlGenerator, val column: TableColumn) : SqlBuilder(sqlGenerator) {
    override fun build(): String {
        val sb = StringBuilder()

        // ALTER TABLE ... MODIFY
        sb.append(style("alter table"))
            .append(' ')
            .append(sqlGenerator.transformedTableName)
            .append(' ')
            .append(style("modify"))
            .append(' ')
            .append(sqlGenerator.transformIfIsKeyword(column.columnName))
            .append(' ')
            .append(style(column.columnType.getSafeLowerHumanReadableType()))
        // Oracle: 只有虚拟列
        column.expr?.let {
            sb.append(' ')
                .append(style("as"))
                .append(" (")
                .append(it.buildStr(this.sqlGenerator))
                .append(')')
        }
        // default
        column.defaultEl?.let {
            sb.append(' ').append(style("default")).append(" (").append(it).append(')')
        }

        // not null
        if (column.nonNull) {
            sb.append(' ').append(style("not null"))
        }

        sb.append(';')

        // comment
        column.remarks?.let {
            sb.append('\n')
                .append(OracleColumnCommentModifySqlBuilder(sqlGenerator, column).build())
        }

        return sb.toString()
    }
}