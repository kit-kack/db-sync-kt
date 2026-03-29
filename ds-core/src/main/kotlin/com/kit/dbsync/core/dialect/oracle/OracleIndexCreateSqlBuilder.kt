// Created by kitkack on 2026/1/10.
package com.kit.dbsync.core.dialect.oracle

import com.kit.dbsync.core.dialect.DialectConstants
import com.kit.dbsync.core.gen.result.SqlGenerator
import com.kit.dbsync.core.gen.result.builder.SqlBuilder
import com.kit.dbsync.core.model.IndexType
import com.kit.dbsync.core.model.TableIndex

/**
 * oracle创建索引SQL
 */
class OracleIndexCreateSqlBuilder(sqlGenerator: SqlGenerator, val index: TableIndex) : SqlBuilder(sqlGenerator) {
    override fun build(): String {
        // 校验索引支持范围
        index.checkSupport(
            listOf(TableIndex.COMMON_HAS_EXPRESSION, TableIndex.ORACLE_SUFFIX_PARAMS),
            DialectConstants.ORACLE
        )
        val prefix = "${style("alter table")} ${sqlGenerator.transformedTableName}"
        val indexName = sqlGenerator.transformIfIsKeyword(index.indexName)
        val bracketContent = index.joinColumnOrElList(sqlGenerator)
        if (index.isType(IndexType.PRIMARY)) {
            return "$prefix ${style("add constraint")} $indexName ${style("primary key")}($bracketContent);"
        }
        val keyword = if (index.type.isKeyword) " " + style(index.type.keyword.lowercase()) else ""
        val suffix = index.attrs[TableIndex.ORACLE_SUFFIX_PARAMS]?.let {
            " ${style(it.buildStr(sqlGenerator).lowercase())}"
        } ?: ""
        // oracle 21c才支持索引if not exists语法，为了兼容不添加判断
        return "${style("create")}${keyword} ${style("index")} $indexName ${style("on")} ${sqlGenerator.transformedTableName} ($bracketContent)${suffix};"
    }
}