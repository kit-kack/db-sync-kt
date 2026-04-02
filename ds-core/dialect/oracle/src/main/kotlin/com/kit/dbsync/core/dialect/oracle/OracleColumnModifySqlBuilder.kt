// Created by kitkack on 2026/1/10.
package com.kit.dbsync.core.dialect.oracle

import com.kit.dbsync.core.gen.result.SqlGenerator
import com.kit.dbsync.core.gen.result.builder.SqlBuilder
import com.kit.dbsync.core.model.TableColumn
import org.springframework.core.style.StylerUtils.style

/**
 * oracle添加字段SQL
 */
class OracleColumnModifySqlBuilder(sqlGenerator: SqlGenerator, val column: TableColumn) : SqlBuilder(sqlGenerator) {
    override fun build(): String {
        val prefix = "${style("alter table")} ${sqlGenerator.transformedTableName}"
        val nonNullBlock = if (column.nonNull) {
            " " + style("not null")
        } else {
            ""
        }
        val defaultBlock = column.defaultEl?.let {
            " " + style("default") + " " + column.defaultEl
        } ?: ""
        val alterSql =
            "$prefix ${style("modify")} ${sqlGenerator.transformIfIsKeyword(column.columnName)} ${column.columnType.getSafeHumanReadableType()}$defaultBlock$nonNullBlock;"
        val commentBlock = column.remarks?.let {
            "\n" + OracleColumnCommentModifySqlBuilder(sqlGenerator, column).build()
        } ?: ""
        return alterSql + commentBlock
    }
}