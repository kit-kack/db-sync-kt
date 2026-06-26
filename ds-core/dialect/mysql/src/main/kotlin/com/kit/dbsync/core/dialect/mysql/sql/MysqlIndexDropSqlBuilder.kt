// Created by kitkack on 2026/1/10.
package com.kit.dbsync.core.dialect.mysql.sql

import com.kit.dbsync.core.model.IndexType
import com.kit.dbsync.core.model.TableIndex
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.builder.SqlBuilder

/**
 * mysql删除索引SQL
 */
class MysqlIndexDropSqlBuilder(sqlGenerator: SqlGenerator, val index: TableIndex) : SqlBuilder(sqlGenerator) {
    override fun build(): String {
        val prefix = "${style("alter table")} ${sqlGenerator.transformedTableName}"

        if (index.isType(IndexType.PRIMARY)) {
            return "$prefix ${style("drop primary key")};"
        }
        return "${style("drop index")} ${sqlGenerator.transformIfIsKeyword(index.indexName)} ${style("on")} ${sqlGenerator.transformedTableName};"
    }
}