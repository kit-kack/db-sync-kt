// Created by kitkack on 2026/1/10.
package com.kit.dbsync.core.dialect.oracle


import com.kit.dbsync.core.model.TableColumn
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.builder.SqlBuilder

/**
 * oracle添加字段SQL
 */
class OracleColumnAddSqlBuilder(sqlGenerator: SqlGenerator, val column: TableColumn) : SqlBuilder(sqlGenerator) {
    override fun build(): String {
        val sb = StringBuilder()

        // ALTER TABLE ... ADD
        sb.append(style("alter table"))
            .append(' ')
            .append(sqlGenerator.transformedTableName)
            .append(' ')
            .append(style("add"))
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

        column.defaultEl?.let {
            sb.append(' ').append(style("default")).append(" (").append(it).append(')')
        }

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