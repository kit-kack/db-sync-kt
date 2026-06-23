// Created by kitkack on 2026/3/21.
package com.kit.dbsync.core.dialect.postgresql.sql

import com.kit.dbsync.core.model.TableColumn
import com.kit.dbsync.core.model.TableColumnType
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.builder.SqlBuilder

/**
 * 内部：PG列注释修改SQL生成器
 */
internal class PgColumnCommentModifySqlBuilder(sqlGenerator: SqlGenerator, val column: TableColumn) :
    SqlBuilder(sqlGenerator) {
    override fun build(): String {
        val remark = column.remarks
        checkNotNull(remark) {
            "错误使用PgColumnCommentModifySqlBuilder"
        }
        val comment = sqlGenerator.translateEscapeCharsWhenStorage(remark, TableColumnType.TEXT_TYPE)
        return "${style("comment on column")} ${sqlGenerator.transformedTableName}.${
            sqlGenerator.transformIfIsKeyword(column.columnName)
        } ${style("is")} $comment;"
    }
}