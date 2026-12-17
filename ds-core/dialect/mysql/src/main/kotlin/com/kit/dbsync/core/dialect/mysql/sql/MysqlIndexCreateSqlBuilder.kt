// Created by kitkack on 2026/1/10.
package com.kit.dbsync.core.dialect.mysql.sql

import com.kit.dbsync.core.dialect.DialectConstants
import com.kit.dbsync.core.model.IndexType
import com.kit.dbsync.core.model.TableColumnType
import com.kit.dbsync.core.model.TableIndex
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.builder.IndexSqlBuilder

/**
 * mysql创建索引SQL
 */
class MysqlIndexCreateSqlBuilder(sqlGenerator: SqlGenerator, index: TableIndex) :
    IndexSqlBuilder(sqlGenerator, index) {
    override fun buildSql(): String {
        // 校验索引类型；来源方言的私有属性（Oracle 索引参数、PG WITH 参数等）在 MySQL 下忽略
        index.checkTypeSupport(DialectConstants.MYSQL)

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
                .append(')')
            // 索引备注
            index.attrs[TableIndex.COMMON_REMARKS]?.let {
                sb.append(style(" comment "))
                    .append(sqlGenerator.translateEscapeCharsWhenStorage(it, TableColumnType.TEXT_TYPE))
            }
            sb.append(';')
            return sb.toString()
        }

        // 普通索引
        sb.append(style("create"))
        if (index.type.isKeyword) {
            sb.append(' ').append(style(index.type.keyword.lowercase()))
        }
        sb.append(' ')
            .append(style("index"))
            .append(' ')
            .append(sqlGenerator.transformIfIsKeyword(index.indexName))
            .append(' ')
            .append(style("on"))
            .append(' ')
            .append(sqlGenerator.transformedTableName)
            .append(" (")
            .append(bracketContent)
            .append(')')
        if (index.isType(IndexType.HASH)) {
            sb.append(' ').append(style("using hash"))
        }
        // 索引备注
        index.attrs[TableIndex.COMMON_REMARKS]?.let {
            sb.append(style(" comment "))
                .append(sqlGenerator.translateEscapeCharsWhenStorage(it, TableColumnType.TEXT_TYPE))
        }
        sb.append(';')
        return sb.toString()
    }
}
