// Created by kitkack on 2026/3/21.
package com.kit.dbsync.core.dialect.mysql

import com.kit.dbsync.core.gen.result.SqlGenerator
import com.kit.dbsync.core.gen.result.builder.SqlBuilder
import com.kit.dbsync.core.model.IndexType
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.model.TableColumnType
import org.springframework.core.style.StylerUtils.style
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
            val nonNullBlock = if (column.nonNull) " " + style("not null") else ""
            val defaultBlock = column.defaultEl?.let { " " + style("default") + " " + it } ?: ""
            // MySQL column comment is inline
            val commentBlock = if (StringUtils.hasLength(column.remarks)) {
                " " + style("comment") + " " + sqlGenerator.translateEscapeCharsWhenStorage(
                    column.remarks!!, TableColumnType.TEXT_TYPE
                )
            } else ""
            val paddedName = transformedNames[i].padEnd(maxNameLen)
            "    $paddedName ${
                style(column.columnType.getSafeHumanReadableType().lowercase())
            }$nonNullBlock$defaultBlock$commentBlock"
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
