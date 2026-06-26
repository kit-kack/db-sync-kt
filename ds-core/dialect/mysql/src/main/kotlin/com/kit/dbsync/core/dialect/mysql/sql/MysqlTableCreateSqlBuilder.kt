// Created by kitkack on 2026/3/21.
package com.kit.dbsync.core.dialect.mysql.sql

import com.kit.dbsync.core.dialect.mysql.utils.MySqlUtils
import com.kit.dbsync.core.model.GeneratedColumnType
import com.kit.dbsync.core.model.IndexType
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.model.TableColumnType
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.builder.SqlBuilder
import com.kit.dbsync.core.utils.AlignRow
import com.kit.dbsync.core.utils.toAlignedStrList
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


        val parts = table.columnList.mapIndexed { i, column ->
            AlignRow.of()
                .column("   ")
                .column(sqlGenerator.transformIfIsKeyword(column.columnName))  // column name
                .column(style(column.columnType.getSafeLowerHumanReadableType()))  // style
                .column(column.isAutoIncrement) { style("auto_increment") }  // auto increment
                .column(column.expr != null) {  // expression
                    val builder = StringBuilder()
                    builder.append(' ').append(style("as")).append(" (")
                        .append(column.expr!!.buildStr(this.sqlGenerator))
                        .append(')')
                    if (column.generatedColumnType == GeneratedColumnType.STORED) {
                        builder.append(' ').append(style("stored"))
                    }
                    builder.toString()
                }
                .column(column.nonNull) { style("not null") }  // not null
                .column(column.defaultEl != null) {  // default
                    style("default") + ' ' + MySqlUtils.addBracketIfNeed(column.defaultEl!!, sqlGenerator.style)
                }
                .column(StringUtils.hasLength(column.remarks)) {
                    style("comment") + ' ' + sqlGenerator.translateEscapeCharsWhenStorage(
                        column.remarks!!, TableColumnType.TEXT_TYPE
                    )
                }
        }.toAlignedStrList()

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
