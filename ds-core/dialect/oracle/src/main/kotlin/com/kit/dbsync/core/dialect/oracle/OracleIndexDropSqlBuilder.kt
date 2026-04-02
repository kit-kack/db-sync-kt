// Created by kitkack on 2026/1/10.
package com.kit.dbsync.core.dialect.oracle

import com.kit.dbsync.core.gen.result.SqlGenerator
import com.kit.dbsync.core.gen.result.builder.SqlBuilder
import com.kit.dbsync.core.model.IndexType
import com.kit.dbsync.core.model.TableIndex
import org.springframework.core.style.StylerUtils.style

/**
 * oracle删除索引SQL
 */
class OracleIndexDropSqlBuilder(sqlGenerator: SqlGenerator, val index: TableIndex) : SqlBuilder(sqlGenerator) {
    override fun build(): String {
        if (index.isType(IndexType.PRIMARY)) {
            val prefix = "${style("alter table")} ${sqlGenerator.transformedTableName}"
            return "$prefix ${style("drop primary key")};"
        }
        return "${style("drop index")} ${sqlGenerator.transformIfIsKeyword(index.indexName)};"

    }
}