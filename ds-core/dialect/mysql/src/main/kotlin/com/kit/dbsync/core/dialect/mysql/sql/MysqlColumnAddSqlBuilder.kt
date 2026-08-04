// Created by kitkack on 2026/1/10.
package com.kit.dbsync.core.dialect.mysql.sql

import com.kit.dbsync.core.dialect.mysql.utils.MySqlUtils
import com.kit.dbsync.core.model.GeneratedColumnType
import com.kit.dbsync.core.model.TableColumn
import com.kit.dbsync.core.model.TableColumnType
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.builder.SqlBuilder
import org.springframework.util.StringUtils

/**
 * mysql添加字段SQL
 */
class MysqlColumnAddSqlBuilder(sqlGenerator: SqlGenerator, val column: TableColumn) : SqlBuilder(sqlGenerator) {
    override fun build(): String {
        val sb = StringBuilder()

        // ALTER TABLE ... ADD
        sb.append(style("alter table"))
            .append(' ')
            .append(sqlGenerator.transformedTableName)
            .append(' ')
            .append(style("add"))
            .append(' ')
            // column name
            .append(sqlGenerator.transformIfIsKeyword(column.columnName))
            .append(' ')
            // type
            .append(style(column.columnType.getSafeLowerHumanReadableType()))
        // 生成列表达式
        column.expr?.let { expr ->
            sb.append(' ').append(style("as")).append(" (").append(expr.buildStr(this.sqlGenerator)).append(')')
            if (column.generatedColumnType == GeneratedColumnType.STORED) {
                sb.append(' ').append(style("stored"))
            }

        }
        // not null
        if (column.nonNull) {
            sb.append(' ').append(style("not null"))
        }

        // default block
        column.defaultEl?.let {
            sb.append(' ').append(style("default")).append(' ')
                .append(MySqlUtils.addBracketIfNeed(it,column.columnType,sqlGenerator))
        }
        // comment block
        if (StringUtils.hasLength(column.remarks)) {
            sb.append(' ').append(style("comment")).append(' ')
                .append(sqlGenerator.translateEscapeCharsWhenStorage(column.remarks!!, TableColumnType.TEXT_TYPE))
        }

        sb.append(';')
        return sb.toString()
    }
}