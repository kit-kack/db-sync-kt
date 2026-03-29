// Created by kitkack on 2026/1/10.
package com.kit.dbsync.core.dialect.mysql

import com.kit.dbsync.core.dialect.DialectConstants
import com.kit.dbsync.core.gen.result.SqlGenerator
import com.kit.dbsync.core.gen.result.builder.SqlBuilder
import com.kit.dbsync.core.model.IndexType
import com.kit.dbsync.core.model.TableColumnType
import com.kit.dbsync.core.model.TableIndex

/**
 * mysql创建索引SQL
 */
class MysqlIndexCreateSqlBuilder(sqlGenerator: SqlGenerator, val index: TableIndex) : SqlBuilder(sqlGenerator) {
    override fun build(): String {
        // 校验索引支持范围
        index.checkSupport(
            listOf(
                TableIndex.COMMON_HAS_EXPRESSION,
                TableIndex.COMMON_REMARKS,
                TableIndex.MYSQL_IS_PREFIX
            ), DialectConstants.MYSQL
        )
        val prefix = "${style("alter table")} ${sqlGenerator.transformedTableName}"
        // 索引备注
        val indexComment = index.attrs[TableIndex.COMMON_REMARKS]?.let {
            style(" comment ") + sqlGenerator.translateEscapeCharsWhenStorage(it, TableColumnType.TEXT_TYPE)
        } ?: ""
        val bracketContent = index.joinColumnOrElList(sqlGenerator)
        if (index.isType(IndexType.PRIMARY)) {
            return "$prefix ${style("add primary key")} ($bracketContent)$indexComment;"
        }
        val keyword = if (index.type.isKeyword) " " + style(index.type.keyword.lowercase()) else ""
        val suffix = if (index.isType(IndexType.HASH)) " " + style("using hash") else ""
        return "${style("create")}${keyword} ${style("index")} ${sqlGenerator.transformIfIsKeyword(index.indexName)} ${
            style(
                "on"
            )
        } ${sqlGenerator.transformedTableName} ($bracketContent)${suffix}$indexComment;"
    }
}