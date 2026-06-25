// Created by kitkack on 2026/1/10.
package com.kit.dbsync.core.dialect.oracle.sql

import com.kit.dbsync.core.dialect.DialectConstants
import com.kit.dbsync.core.model.IndexType
import com.kit.dbsync.core.model.TableIndex
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.builder.SqlBuilder

/**
 * oracle创建索引SQL
 */
class OracleIndexCreateSqlBuilder(sqlGenerator: SqlGenerator, val index: TableIndex) : SqlBuilder(sqlGenerator) {
    override fun build(): String {
        index.checkSupport(
            listOf(TableIndex.COMMON_HAS_EXPRESSION, TableIndex.ORACLE_SUFFIX_PARAMS),
            DialectConstants.ORACLE
        )

        val indexName = sqlGenerator.transformIfIsKeyword(index.indexName)
        val bracketContent = index.joinColumnOrElList(sqlGenerator)
        val sb = StringBuilder()

        if (index.isType(IndexType.PRIMARY)) {
            sb.append(style("alter table"))
                .append(' ')
                .append(sqlGenerator.transformedTableName)
                .append(' ')
                .append(style("add constraint"))
                .append(' ')
                .append(indexName)
                .append(' ')
                .append(style("primary key"))
                .append('(')
                .append(bracketContent)
                .append(");")
            return sb.toString()
        }

        sb.append(style("create"))
        if (index.type.isKeyword) {
            sb.append(' ').append(style(index.type.keyword.lowercase()))
        }
        sb.append(' ')
            .append(style("index"))
            .append(' ')
            .append(indexName)
            .append(' ')
            .append(style("on"))
            .append(' ')
            .append(sqlGenerator.transformedTableName)
            .append(" (")
            .append(bracketContent)
            .append(')')

        index.attrs[TableIndex.ORACLE_SUFFIX_PARAMS]?.let {
            sb.append(' ').append(style(it.buildStr(sqlGenerator).lowercase()))
        }

        sb.append(';')
        return sb.toString()
    }
}
