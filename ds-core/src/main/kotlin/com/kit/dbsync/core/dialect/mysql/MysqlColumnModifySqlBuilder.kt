// Created by kitkack on 2026/1/10.
package com.kit.dbsync.core.dialect.mysql

import com.kit.dbsync.core.gen.result.SqlGenerator
import com.kit.dbsync.core.gen.result.builder.SqlBuilder
import com.kit.dbsync.core.model.TableColumn
import com.kit.dbsync.core.model.TableColumnType

/**
 * mysql修改字段SQL
 */
class MysqlColumnModifySqlBuilder(sqlGenerator: SqlGenerator, val column: TableColumn): SqlBuilder(sqlGenerator){
    override fun build(): String {
        val prefix = "${style("alter table")} ${sqlGenerator.transformedTableName}"
        val commentBlock = column.remarks?.let {
            " comment " + sqlGenerator.translateEscapeCharsWhenStorage(column.remarks,TableColumnType.TEXT_TYPE)
        } ?: ""
        return "$prefix ${style("modify")} ${sqlGenerator.transformIfIsKeyword(column.columnName)} ${column.columnType.getSafeHumanReadableType()}${commentBlock};"
    }
}