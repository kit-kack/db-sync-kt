// Created by kitkack on 2026/3/21.
package com.kit.dbsync.core.dialect.mysql.sql

import com.kit.dbsync.core.dialect.mysql.utils.MySqlUtils
import com.kit.dbsync.core.model.*
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.builder.IndexSqlBuilder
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


        val parts = table.columnList.map { column ->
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
                    style("default") + ' ' + MySqlUtils.addBracketIfNeed(column.defaultEl!!,column.columnType, sqlGenerator)
                }
                .column(StringUtils.hasLength(column.remarks)) {
                    style("comment") + ' ' + sqlGenerator.translateEscapeCharsWhenStorage(
                        column.remarks!!, TableColumnType.TEXT_TYPE
                    )
                }
        }.toAlignedStrList()


        // indexes
        table.indexList.forEach { index ->
            // ref: MySqlIndexCreateSqlBuilder
            val sb = StringBuilder()
            sb.append("    ")
            val bracketContent = index.joinColumnOrElList(sqlGenerator)
            if (index.isType(IndexType.PRIMARY)) {
                sb.append(style("primary key"))
                    .append(" (")
                    .append(bracketContent)
                    .append(')')
            } else {
                if (index.type.isKeyword) {
                    sb.append(style(index.type.keyword.lowercase())).append(' ')
                }
                sb.append(style("index"))
                    .append(' ')
                    .append(sqlGenerator.transformIfIsKeyword(index.indexName))
                    .append(" (")
                    .append(bracketContent)
                    .append(')')
            }
            if (index.isType(IndexType.HASH)) {
                sb.append(' ').append(style("using hash"))
            }
            // 索引备注
            index.attrs[TableIndex.COMMON_REMARKS]?.let {
                sb.append(style(" comment "))
                    .append(sqlGenerator.translateEscapeCharsWhenStorage(it, TableColumnType.TEXT_TYPE))
            }
            parts.add(sb.toString())
        }

        // foreign keys
        table.foreignKeyList.forEach { foreignKey ->
            // ref: MysqlForeignKeyAddSqlBuilder
            val sb = StringBuilder()
            sb.append("    ")
                .append(style("constraint"))
                .append(' ')
                .append(sqlGenerator.transformIfIsKeyword(foreignKey.fkName))
                .append(' ')
                .append(style("foreign key"))
                .append(" (")
                .append(foreignKey.columnNameList.joinToString(", ") { sqlGenerator.transformIfIsKeyword(it) })
                .append(") ")
                .append(style("references"))
                .append(' ')
                .append(sqlGenerator.transformIfIsKeyword(foreignKey.referencedTableName))
                .append(" (")
                .append(foreignKey.referencedColumnNameList.joinToString(", ") { sqlGenerator.transformIfIsKeyword(it) })
                .append(')')
            foreignKey.deleteRule?.let {
                sb.append(' ').append(style("on delete")).append(' ').append(style(it.lowercase()))
            }
            foreignKey.updateRule?.let {
                sb.append(' ').append(style("on update")).append(' ').append(style(it.lowercase()))
            }
            parts.add(sb.toString())
        }

        sb.append(parts.joinToString(",\n"))

        // MySQL table comment inline
        val tableCommentBlock = if (StringUtils.hasLength(table.tableComment)) {
            " " + style("comment") + " " + sqlGenerator.translateEscapeCharsWhenStorage(
                table.tableComment!!, TableColumnType.TEXT_TYPE
            )
        } else ""

        sb.append("\n)$tableCommentBlock;")

        // 跨方言时，来源索引中目标方言不支持的属性以注释保留
        table.indexList.forEach { index ->
            IndexSqlBuilder.sourceIndexUnsupportedComment(sqlGenerator, index)?.let {
                sb.append('\n').append(it)
            }
        }

        return sb.toString()
    }
}
