// Created by kitkack on 2026/1/10.
package com.kit.dbsync.core.dialect._common

import com.kit.dbsync.core.gen.result.SqlGenerator
import com.kit.dbsync.core.gen.result.builder.SqlBuilder
import com.kit.dbsync.core.model.TableColumn

/**
 * 通用删除字段SQL
 */
class ColumnDropSqlBuilder(sqlGenerator: SqlGenerator, val column: TableColumn) : SqlBuilder(sqlGenerator) {
    override fun build(): String {
        val prefix = "${style("alter table")} ${sqlGenerator.transformedTableName}"
        return "$prefix ${style("drop column")} ${sqlGenerator.transformIfIsKeyword(column.columnName)};"
    }
}