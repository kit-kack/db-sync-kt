// Created by kitkack on 2026/1/10.
package com.kit.dbsync.core.dialect.mysql.sql

import com.kit.dbsync.core.dialect.DialectConstants
import com.kit.dbsync.core.model.IndexType
import com.kit.dbsync.core.model.TableColumnType
import com.kit.dbsync.core.model.TableIndex
import com.kit.dbsync.core.result.NewAndOldTableIndexPair
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.builder.SqlBuilder

/**
 * mysql修改索引SQL
 */
class MysqlIndexModifySqlBuilder(sqlGenerator: SqlGenerator, private val pair: NewAndOldTableIndexPair) :
    SqlBuilder(sqlGenerator) {

    override fun build(): String {
        val (newIndex, oldIndex) = pair
        // 校验索引支持范围
        newIndex.checkSupport(
            listOf(
                TableIndex.COMMON_HAS_EXPRESSION,
                TableIndex.COMMON_REMARKS,
                TableIndex.MYSQL_IS_PREFIX
            ), DialectConstants.MYSQL
        )

        val bracketContent = newIndex.joinColumnOrElList(sqlGenerator)
        val sb = StringBuilder()
        // 主键索引
        if (newIndex.isType(IndexType.PRIMARY)) {

            // mysql sql_require_primary_key启用的情况下必须结合调用（保持在一个事务中）
            sb.append(style("alter table"))
                .append(' ')
                .append(sqlGenerator.transformedTableName)
                .append(' ')
                .append(style("drop primary key, add primary key"))
                .append(" (")
                .append(bracketContent)
                .append(')')
            // 索引备注
            newIndex.attrs[TableIndex.COMMON_REMARKS]?.let {
                sb.append(style(" comment "))
                    .append(sqlGenerator.translateEscapeCharsWhenStorage(it, TableColumnType.TEXT_TYPE))
            }
            sb.append(';')
            return sb.toString()
        }

        // 普通索引
        sb.append(MysqlIndexDropSqlBuilder(sqlGenerator, oldIndex).output()).appendLine()
        sb.append(style("create"))
        if (newIndex.type.isKeyword) {
            sb.append(' ').append(style(newIndex.type.keyword.lowercase()))
        }
        sb.append(' ')
            .append(style("index"))
            .append(' ')
            .append(sqlGenerator.transformIfIsKeyword(newIndex.indexName))
            .append(' ')
            .append(style("on"))
            .append(' ')
            .append(sqlGenerator.transformedTableName)
            .append(" (")
            .append(bracketContent)
            .append(')')
        if (newIndex.isType(IndexType.HASH)) {
            sb.append(' ').append(style("using hash"))
        }
        // 索引备注
        newIndex.attrs[TableIndex.COMMON_REMARKS]?.let {
            sb.append(style(" comment "))
                .append(sqlGenerator.translateEscapeCharsWhenStorage(it, TableColumnType.TEXT_TYPE))
        }
        sb.append(';')
        return sb.toString()
    }
}