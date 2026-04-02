// Created by kitkack on 2026/1/10.
package com.kit.dbsync.core.dialect.postgresql

import com.kit.dbsync.core.gen.result.SqlGenerator
import com.kit.dbsync.core.gen.result.builder.SqlBuilder
import com.kit.dbsync.core.model.IndexType
import com.kit.dbsync.core.model.TableIndex
import org.springframework.core.style.StylerUtils.style

/**
 * PG删除索引SQL
 */
class PgIndexDropSqlBuilder(sqlGenerator: SqlGenerator, val index: TableIndex) : SqlBuilder(sqlGenerator) {
    override fun build(): String {
        if (index.isType(IndexType.PRIMARY) || index.isType(IndexType.UNIQUE)) {
            val prefix = "${style("alter table")} ${sqlGenerator.transformedTableName}"
            return "$prefix ${style("drop constraint")} ${sqlGenerator.transformIfIsKeyword(index.indexName)};"
        }
        return "${style("drop index if exists")} ${sqlGenerator.transformIfIsKeyword(index.indexName)};"
    }
}