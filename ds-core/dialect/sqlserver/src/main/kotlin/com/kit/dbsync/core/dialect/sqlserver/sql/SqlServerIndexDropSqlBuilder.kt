package com.kit.dbsync.core.dialect.sqlserver.sql

import com.kit.dbsync.core.model.IndexType
import com.kit.dbsync.core.model.TableIndex
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.builder.SqlBuilder

/**
 * SQL Server 删除索引 SQL。
 * 主键与唯一约束必须通过 ALTER TABLE DROP CONSTRAINT 删除，普通索引使用 DROP INDEX ... ON table。
 */
class SqlServerIndexDropSqlBuilder(sqlGenerator: SqlGenerator, val index: TableIndex) : SqlBuilder(sqlGenerator) {
    override fun build(): String {
        val isConstraint = index.isType(IndexType.PRIMARY) ||
                index.attrs[TableIndex.SQLSERVER_IS_UNIQUE_CONSTRAINT] == true
        if (isConstraint) {
            return "${style("alter table")} ${sqlGenerator.transformedTableName} ${style("drop constraint")} ${
                sqlGenerator.transformIfIsKeyword(index.indexName)
            };"
        }
        return "${style("drop index")} ${sqlGenerator.transformIfIsKeyword(index.indexName)} ${style("on")} ${
            sqlGenerator.transformedTableName
        };"
    }
}
