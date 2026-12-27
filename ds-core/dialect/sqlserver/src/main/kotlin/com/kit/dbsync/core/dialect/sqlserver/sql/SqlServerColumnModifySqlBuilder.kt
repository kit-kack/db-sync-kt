package com.kit.dbsync.core.dialect.sqlserver.sql

import com.kit.dbsync.core.dialect.common.ColumnDropSqlBuilder
import com.kit.dbsync.core.dialect.sqlserver.utils.SqlServerUtils
import com.kit.dbsync.core.model.TableColumn
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.builder.SqlBuilder

/**
 * SQL Server 修改字段 SQL。
 *
 * SQL Server 的 ALTER COLUMN 不能修改计算列表达式，计算列统一按删除重建处理；
 * 默认值以独立约束保存，修改前先删除已有默认约束，再按需要添加新的默认约束。
 */
class SqlServerColumnModifySqlBuilder(sqlGenerator: SqlGenerator, val column: TableColumn) : SqlBuilder(sqlGenerator) {
    override fun build(): String {
        if (column.expr != null) {
            return ColumnDropSqlBuilder(sqlGenerator, column).output() +
                    "\n" +
                    SqlServerColumnAddSqlBuilder(sqlGenerator, column).output()
        }

        val sb = StringBuilder()
        sb.append(SqlServerUtils.dropDefaultConstraintSql(sqlGenerator, column))
            .append('\n')
            .append(style("alter table"))
            .append(' ')
            .append(sqlGenerator.transformedTableName)
            .append(' ')
            .append(style("alter column"))
            .append(' ')
            .append(sqlGenerator.transformIfIsKeyword(column.columnName))
            .append(' ')
            .append(style(column.columnType.getSafeLowerHumanReadableType()))
            .append(' ')
            .append(style(if (column.nonNull) "not null" else "null"))
            .append(';')

        column.defaultEl?.let {
            sb.append('\n')
                .append(style("alter table"))
                .append(' ')
                .append(sqlGenerator.transformedTableName)
                .append(' ')
                .append(style("add default"))
                .append(' ')
                .append(SqlServerUtils.addBracketIfNeed(it, column.columnType, sqlGenerator))
                .append(' ')
                .append(style("for"))
                .append(' ')
                .append(sqlGenerator.transformIfIsKeyword(column.columnName))
                .append(';')
        }

        column.remarks?.takeIf { it.isNotBlank() }?.let {
            sb.append('\n').append(SqlServerColumnCommentModifySqlBuilder(sqlGenerator, column).output())
        }
        return sb.toString()
    }
}
