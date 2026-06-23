// Created by kitkack on 2026/1/10.
package com.kit.dbsync.core.dialect.postgresql.sql

import com.kit.dbsync.core.dialect.DialectConstants
import com.kit.dbsync.core.model.IndexType
import com.kit.dbsync.core.model.TableIndex
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.builder.SqlBuilder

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
            ), DialectConstants.POSTGRESQL
        )

        val bracketContent = index.joinColumnOrElList(sqlGenerator)
        val sb = StringBuilder()
        // 主键索引
        if (index.isType(IndexType.PRIMARY)) {

            sb.append(style("alter table"))
                .append(' ')
                .append(sqlGenerator.transformedTableName)
                .append(' ')
                .append(style("add primary key"))
                .append(" (")
                .append(bracketContent)
                .append(");")
            return sb.toString()
        }

        // 普通索引
        sb.append(style("create"))
        if (index.isType(IndexType.UNIQUE)) {
            sb.append(' ').append(style(index.type.keyword.lowercase()))
        }
        sb.append(' ')
            .append(style("index if not exists"))
            .append(' ')
            .append(sqlGenerator.transformIfIsKeyword(index.indexName))
            .append(' ')
            .append(style("on"))
            .append(' ')
            .append(sqlGenerator.transformedTableName)

        // using {type}
        if (!index.isType(IndexType.UNIQUE) && !index.isType(IndexType.NORMAL)) {
            sb.append(' ').append(style("using ${index.type.keyword.lowercase()}"))
        }

        // (column or el ...)
        sb.append(" (")
            .append(bracketContent)
            .append(')')

        // with (..)
        index.attrs[TableIndex.PG_WITH_PARAMS]?.let {
            sb.append(' ').append(style("with")).append(" (").append(it.buildStr(sqlGenerator)).append(')')
        }

        // where (..)
        index.attrs[TableIndex.COMMON_FILTER_CONDITION]?.let {
            sb.append(' ').append(style("where")).append(' ').append(it.buildStr(sqlGenerator))
        }

        sb.append(';')
        return sb.toString()
    }
}