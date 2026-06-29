package com.kit.dbsync.core.dialect.mysql.sql

import com.kit.dbsync.core.model.TableForeignKey
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.builder.SqlBuilder

/**
 * mysql删除外键SQL
 */
class MysqlForeignKeyDropSqlBuilder(sqlGenerator: SqlGenerator, val foreignKey: TableForeignKey) : SqlBuilder(sqlGenerator) {
    override fun build(): String {
        return "${style("alter table")} ${sqlGenerator.transformedTableName} ${style("drop foreign key")} ${sqlGenerator.transformIfIsKeyword(foreignKey.fkName)};"
    }
}
