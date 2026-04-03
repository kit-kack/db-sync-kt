// Created by kitkack on 2026/3/21.
package com.kit.dbsync.core.dialect.mysql

import com.kit.dbsync.core.model.GeneratedColumnType
import com.kit.dbsync.core.model.IndexType
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.model.TableColumnType
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.builder.SqlBuilder
import org.springframework.util.StringUtils

/**
 * MySQL表创建SQL生成器
 */
class MysqlTableCreateSqlBuilder(sqlGenerator: SqlGenerator, private val table: Table) : SqlBuilder(sqlGenerator) {

    override fun build(): String {
        val sb = StringBuilder()

        // CREATE TABLE (...)
        sb.append(style("create table if not exists"))
            .append(' ')
            .append(sqlGenerator.transformedTableName)
            .append(" (\n")

        val transformedNames = table.columnList.map { sqlGenerator.transformIfIsKeyword(it.columnName) }
        val maxNameLen = transformedNames.maxOfOrNull { it.length } ?: 0

        val parts = table.columnList.mapIndexed { i, column ->
            val builder = StringBuilder()
            val paddedName = transformedNames[i].padEnd(maxNameLen)
            builder.append("    ")
                // column name
                .append(paddedName).append(' ')
                // type
                .append(style(column.columnType.getSafeHumanReadableType().lowercase()))
            // auto increment
            if (column.isAutoIncrement) {
                builder.append(' ').append(style("auto_increment"))
            }
            // expression
            if (column.expr != null) {
                builder.append(' ').append(style("as")).append(" (").append(column.expr!!.buildStr(this.sqlGenerator))
                    .append(')')
                if (column.generatedColumnType == GeneratedColumnType.STORED) {
                    builder.append(' ').append(style("stored"))
                }
            }
            // not null
            if (column.nonNull) {
                builder.append(' ').append(style("not null"))
            }
            // default value
            column.defaultEl?.let {
                builder.append(' ').append(style("default")).append(" (").append(it).append(')')
            }
            // comment
            if (StringUtils.hasLength(column.remarks)) {
                builder.append(' ').append(style("comment")).append(' ').append(
                    sqlGenerator.translateEscapeCharsWhenStorage(
                        column.remarks!!, TableColumnType.TEXT_TYPE
                    )
                )
            }
            builder.toString()
        }.toMutableList()

        if (table.primaryKeys.isNotEmpty()) {
            val pkCols = table.primaryKeys.joinToString(", ") { sqlGenerator.transformIfIsKeyword(it) }
            parts.add("    ${style("primary key")} ($pkCols)")
        }


        sb.append(parts.joinToString(",\n"))

        // MySQL table comment inline
        val tableCommentBlock = if (StringUtils.hasLength(table.tableComment)) {
            " " + style("comment") + " " + sqlGenerator.translateEscapeCharsWhenStorage(
                table.tableComment!!, TableColumnType.TEXT_TYPE
            )
        } else ""

        sb.append("\n)$tableCommentBlock;")


        // Non-primary indexes
        table.indexList.filter { !it.isType(IndexType.PRIMARY) }.forEach { index ->
            sb.append('\n')
                .append(MysqlIndexCreateSqlBuilder(sqlGenerator, index).build())
        }

        return sb.toString()
    }
}
