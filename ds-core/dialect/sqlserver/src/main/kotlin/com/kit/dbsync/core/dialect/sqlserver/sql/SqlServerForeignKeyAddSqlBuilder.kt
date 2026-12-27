package com.kit.dbsync.core.dialect.sqlserver.sql

import com.kit.dbsync.core.model.TableForeignKey
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.builder.SqlBuilder

/**
 * SQL Server 添加外键 SQL。
 */
class SqlServerForeignKeyAddSqlBuilder(sqlGenerator: SqlGenerator, val foreignKey: TableForeignKey) :
    SqlBuilder(sqlGenerator) {
    override fun build(): String {
        val sb = StringBuilder()
        sb.append(style("alter table"))
            .append(' ')
            .append(sqlGenerator.transformedTableName)
            .append(' ')
            .append(style("add constraint"))
            .append(' ')
            .append(sqlGenerator.transformIfIsKeyword(foreignKey.fkName))
            .append(' ')
            .append(style("foreign key"))
            .append(" (")
            .append(foreignKey.columnNameList.joinToString(", ") { sqlGenerator.transformIfIsKeyword(it) })
            .append(") ")
            .append(style("references"))
            .append(' ')
            .append(sqlGenerator.getTransformedTableName(foreignKey.referencedTableName))
            .append(" (")
            .append(foreignKey.referencedColumnNameList.joinToString(", ") { sqlGenerator.transformIfIsKeyword(it) })
            .append(')')

        foreignKey.deleteRule?.takeIf { it.isNotBlank() }?.let {
            sb.append(' ').append(style("on delete")).append(' ').append(style(it.lowercase()))
        }
        foreignKey.updateRule?.takeIf { it.isNotBlank() }?.let {
            sb.append(' ').append(style("on update")).append(' ').append(style(it.lowercase()))
        }
        sb.append(';')
        return sb.toString()
    }
}
