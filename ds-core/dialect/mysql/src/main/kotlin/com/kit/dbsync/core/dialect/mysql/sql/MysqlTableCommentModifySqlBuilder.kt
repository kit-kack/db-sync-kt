// Created by kitkack on 2026/1/10.
package com.kit.dbsync.core.dialect.mysql.sql

import com.kit.dbsync.core.model.TableColumnType
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.builder.SqlBuilder

/**
 * mysql表注释修改SQL
 */
class MysqlTableCommentModifySqlBuilder(sqlGenerator: SqlGenerator, val tableComment: String) :
    SqlBuilder(sqlGenerator) {
    override fun build(): String {
        val prefix = "${style("alter table")} ${sqlGenerator.transformedTableName}"
        val comment = sqlGenerator.translateEscapeCharsWhenStorage(tableComment, TableColumnType.TEXT_TYPE)
        return "$prefix ${style("comment")} $comment;"
    }
}