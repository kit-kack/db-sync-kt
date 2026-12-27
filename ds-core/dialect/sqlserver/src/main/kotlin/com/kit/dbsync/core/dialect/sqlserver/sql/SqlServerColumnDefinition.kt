package com.kit.dbsync.core.dialect.sqlserver.sql

import com.kit.dbsync.core.dialect.sqlserver.utils.SqlServerUtils
import com.kit.dbsync.core.model.GeneratedColumnType
import com.kit.dbsync.core.model.TableColumn
import com.kit.dbsync.core.result.SqlGenerator

/**
 * 构造 SQL Server 列定义：列名 + 数据类型/计算列表达式 + IDENTITY / NULL / DEFAULT。
 */
internal fun sqlServerColumnDefinition(sqlGenerator: SqlGenerator, column: TableColumn): String {
    val style = sqlGenerator.style
    val sb = StringBuilder()
    sb.append(sqlGenerator.transformIfIsKeyword(column.columnName))

    val isComputed = column.expr != null
    if (isComputed) {
        sb.append(' ')
            .append(style("as"))
            .append(" (")
            .append(column.expr!!.buildStr(sqlGenerator))
            .append(')')
        if (column.generatedColumnType == GeneratedColumnType.STORED) {
            sb.append(' ').append(style("persisted"))
            if (column.nonNull) {
                sb.append(' ').append(style("not null"))
            }
        }
        return sb.toString()
    }

    sb.append(' ').append(style(column.columnType.getSafeLowerHumanReadableType()))
    if (column.isAutoIncrement) {
        sb.append(' ').append(style("identity(1, 1)"))
    }
    sb.append(' ').append(style(if (column.nonNull) "not null" else "null"))
    column.defaultEl?.let {
        sb.append(' ')
            .append(style("default"))
            .append(' ')
            .append(SqlServerUtils.addBracketIfNeed(it, column.columnType, sqlGenerator))
    }
    return sb.toString()
}
