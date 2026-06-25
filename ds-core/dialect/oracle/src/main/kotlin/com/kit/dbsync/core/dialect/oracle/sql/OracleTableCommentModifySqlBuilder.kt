// Created by kitkack on 2026/1/10.
package com.kit.dbsync.core.dialect.oracle.sql

import com.kit.dbsync.core.model.TableColumnType
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.builder.SqlBuilder

/**
 * oracle表注释修改SQL
 */
class OracleTableCommentModifySqlBuilder(sqlGenerator: SqlGenerator, val tableComment: String) :
    SqlBuilder(sqlGenerator) {
    override fun build(): String {
        val comment = sqlGenerator.translateEscapeCharsWhenStorage(tableComment, TableColumnType.TEXT_TYPE)
        return "${style("comment on table")} ${sqlGenerator.transformedTableName} ${style("is")} $comment;"
    }
}
