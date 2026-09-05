// Created by kitkack on 2026/1/10.
package com.kit.dbsync.core.dialect.oracle.sql

import com.kit.dbsync.core.dialect.oracle.utils.OracleUtils
import com.kit.dbsync.core.model.TableColumn
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.builder.SqlBuilder

/**
 * oracle修改字段SQL
 */
class OracleColumnModifySqlBuilder(sqlGenerator: SqlGenerator, val column: TableColumn) : SqlBuilder(sqlGenerator) {
    override fun build(): String {
        val sb = StringBuilder()

        sb.append(style("alter table"))
            .append(' ')
            .append(sqlGenerator.transformedTableName)
            .append(' ')
            .append(style("modify"))
            .append(' ')
            .append(sqlGenerator.transformIfIsKeyword(column.columnName))
            .append(' ')
            .append(style(column.columnType.getSafeLowerHumanReadableType()))

        column.expr?.let {
            sb.append(' ')
                .append(style("as"))
                .append(" (")
                .append(it.buildStr(this.sqlGenerator))
                .append(')')
        }

        column.defaultEl?.let {
            sb.append(' ').append(style("default")).append(' ')
                .append(OracleUtils.addBracketIfNeed(it, column.columnType, sqlGenerator))
        }

        if (column.nonNull) {
            sb.append(' ').append(style("not null"))
        }

        sb.append(';')


        if(column.isAutoIncrement){
            sb.append(" -- auto_increment(you need implement identity or sequence )")
        }

        column.remarks?.let {
            sb.append('\n')
                .append(OracleColumnCommentModifySqlBuilder(sqlGenerator, column).output())
        }

        return sb.toString()
    }
}
