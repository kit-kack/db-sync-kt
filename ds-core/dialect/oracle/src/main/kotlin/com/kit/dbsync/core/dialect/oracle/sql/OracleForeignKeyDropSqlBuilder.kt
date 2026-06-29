package com.kit.dbsync.core.dialect.oracle.sql

import com.kit.dbsync.core.model.TableForeignKey
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.builder.SqlBuilder

/**
 * oracle删除外键SQL
 */
class OracleForeignKeyDropSqlBuilder(sqlGenerator: SqlGenerator, val foreignKey: TableForeignKey) : SqlBuilder(sqlGenerator) {
    override fun build(): String {
        return "${style("alter table")} ${sqlGenerator.transformedTableName} ${style("drop constraint")} ${sqlGenerator.transformIfIsKeyword(foreignKey.fkName)};"
    }
}
