package com.kit.dbsync.core.dialect.sqlserver.sql

import com.kit.dbsync.core.model.TableForeignKey
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.builder.SqlBuilder

/**
 * SQL Server 删除外键 SQL。
 */
class SqlServerForeignKeyDropSqlBuilder(sqlGenerator: SqlGenerator, val foreignKey: TableForeignKey) :
    SqlBuilder(sqlGenerator) {
    override fun build(): String {
        return "${style("alter table")} ${sqlGenerator.transformedTableName} ${style("drop constraint")} ${
            sqlGenerator.transformIfIsKeyword(foreignKey.fkName)
        };"
    }
}
