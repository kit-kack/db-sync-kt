package com.kit.dbsync.core.dialect.sqlserver.sql

import com.kit.dbsync.core.model.TableColumn
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.builder.SqlBuilder

/**
 * SQL Server 添加字段 SQL。
 */
class SqlServerColumnAddSqlBuilder(sqlGenerator: SqlGenerator, val column: TableColumn) : SqlBuilder(sqlGenerator) {
    override fun build(): String {
        val sb = StringBuilder()
        sb.append(style("alter table"))
            .append(' ')
            .append(sqlGenerator.transformedTableName)
            .append(' ')
            .append(style("add"))
            .append(' ')
            .append(sqlServerColumnDefinition(sqlGenerator, column))
            .append(';')

        column.remarks?.takeIf { it.isNotBlank() }?.let {
            sb.append('\n').append(SqlServerColumnCommentModifySqlBuilder(sqlGenerator, column).output())
        }
        return sb.toString()
    }
}
