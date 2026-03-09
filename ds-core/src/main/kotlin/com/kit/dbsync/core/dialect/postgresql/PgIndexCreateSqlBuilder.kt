// Created by kitkack on 2026/1/10.
package com.kit.dbsync.core.dialect.postgresql

import com.kit.dbsync.core.gen.result.SqlGenerator
import com.kit.dbsync.core.gen.result.builder.SqlBuilder
import com.kit.dbsync.core.model.IndexType
import com.kit.dbsync.core.model.TableIndex

/**
 * PG创建索引SQL
 */
class PgIndexCreateSqlBuilder(sqlGenerator: SqlGenerator, val index: TableIndex) : SqlBuilder(sqlGenerator) {
    override fun build(): String {
        // 校验索引支持范围
        index.checkSupport(
            listOf(
                TableIndex.COMMON_HAS_EXPRESSION, TableIndex.COMMON_FILTER_CONDITION,
                TableIndex.PG_WITH_PARAMS, TableIndex.PG_HAS_OPS
            ), "postgresql"
        )
        val bracketContent = index.joinColumnOrElList(sqlGenerator)
        if (index.isType(IndexType.PRIMARY)) {
            val prefix = "${style("alter table")} ${sqlGenerator.transformedTableName}"
            return "$prefix ${style("add primary key")} ($bracketContent);"
        }

        val usingBlock = if (!index.isType(IndexType.UNIQUE) && !index.isType(IndexType.NORMAL)) {
            " " + style("use ${index.type.keyword.lowercase()}")
        } else ""

        val withBlock = if (index.attrs[TableIndex.PG_WITH_PARAMS] != null) {
            " " + "${style("with")} (${index.attrs[TableIndex.PG_WITH_PARAMS]})"
        } else ""

        val whereBlock = if (index.attrs[TableIndex.COMMON_FILTER_CONDITION] != null) {
            " " + "${style("where")} ${index.attrs[TableIndex.COMMON_FILTER_CONDITION]}"
        } else ""

        return style("create") +
                // {keyword}
                (if (index.isType(IndexType.UNIQUE)) " " + style(index.type.keyword.lowercase()) else "") +
                // index {indexName}
                " " + style("index") + " " + sqlGenerator.transformIfIsKeyword(index.indexName) +
                // on {tableName}
                " " + style("on") + " " + sqlGenerator.transformedTableName +
                // (using {type})
                usingBlock +
                // (column or el ...)
                " (" + bracketContent + ")" +
                // with (..)
                withBlock +
                // where (..)
                whereBlock +
                ";"
    }
}