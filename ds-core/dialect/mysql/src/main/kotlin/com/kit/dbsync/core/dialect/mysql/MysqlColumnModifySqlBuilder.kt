// Created by kitkack on 2026/1/10.
package com.kit.dbsync.core.dialect.mysql

import com.kit.dbsync.core.gen.result.SqlGenerator
import com.kit.dbsync.core.gen.result.builder.SqlBuilder
import com.kit.dbsync.core.model.TableColumn
import com.kit.dbsync.core.model.TableColumnType
import org.springframework.core.style.StylerUtils.style
import org.springframework.util.StringUtils

/**
 * mysql修改字段SQL
 */
class MysqlColumnModifySqlBuilder(sqlGenerator: SqlGenerator, val column: TableColumn) : SqlBuilder(sqlGenerator) {
    override fun build(): String {
        // mysql comment默认为空（不为null）
        val commentBlock = if (StringUtils.hasLength(column.remarks)) {
            " comment " + sqlGenerator.translateEscapeCharsWhenStorage(column.remarks!!, TableColumnType.TEXT_TYPE)
        } else ""
        val nonNullBlock = if (column.nonNull) {
            " " + style("not null")
        } else {
            ""
        }
        val defaultBlock = column.defaultEl?.let {
            " " + style("default") + " " + column.defaultEl
        } ?: ""

        return style("alter table") +
                " " + sqlGenerator.transformedTableName +
                " " + style("modify") +
                " " + sqlGenerator.transformIfIsKeyword(column.columnName) +
                " " + column.columnType.getSafeHumanReadableType().lowercase() +
                nonNullBlock +
                defaultBlock +
                commentBlock +
                ";"
    }
}