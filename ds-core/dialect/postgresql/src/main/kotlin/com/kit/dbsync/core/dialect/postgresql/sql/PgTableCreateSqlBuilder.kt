// Created by kitkack on 2026/3/21.
package com.kit.dbsync.core.dialect.postgresql.sql

import com.kit.dbsync.core.dialect.postgresql.utils.PgUtils
import com.kit.dbsync.core.model.GeneratedColumnType
import com.kit.dbsync.core.model.IndexType
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.builder.IndexSqlBuilder
import com.kit.dbsync.core.result.builder.SqlBuilder
import com.kit.dbsync.core.utils.AlignRow
import com.kit.dbsync.core.utils.toAlignedStrList

/**
 * PG表创建SQL生成器
 */
class PgTableCreateSqlBuilder(sqlGenerator: SqlGenerator, private val table: Table) : SqlBuilder(sqlGenerator) {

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
                .column(style(column.columnType.getSafeLowerHumanReadableType()))  // type
                .column(PgUtils.isNeedNotNullMarkedType(column)) { style("not null") }  // not null
                .column(column.defaultEl != null) {  // default
                    style("default") + ' ' + PgUtils.addBracketIfNeed(column.defaultEl!!,column.columnType, sqlGenerator)
                }
                .column(column.generatedColumnType != GeneratedColumnType.NONE && column.expr != null) {  // PostgreSQL 生成列支持
                    val builder = StringBuilder()
                    builder.append(style("generated always as"))
                        .append(" (")
                        .append(column.expr!!.buildStr(this.sqlGenerator))
                        .append(") ")
                    if (column.generatedColumnType == GeneratedColumnType.STORED) {
                        builder.append(' ').append(style("stored"))
                    }
                    builder.toString()
                }
        }.toAlignedStrList()

        if (table.primaryKeys.isNotEmpty()) {
            val pkCols = table.primaryKeys.joinToString(", ") { sqlGenerator.transformIfIsKeyword(it) }
            parts.add("    ${style("primary key")} ($pkCols)")
        }


        // foreign keys
        table.foreignKeyList.forEach { foreignKey ->
            // ref: PgForeignKeyAddSqlBuilder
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
            .append("\n);")

        // COMMENT ON TABLE

        val tableCommentVal = table.tableComment
        if (!tableCommentVal.isNullOrBlank()) {
            sb.append('\n')
                .append(PgTableCommentModifySqlBuilder(sqlGenerator, tableCommentVal).output())
        }

        // COMMENT ON COLUMN
        table.columnList.filter { !it.remarks.isNullOrBlank() }.forEach { column ->
            sb.append('\n')
                .append(PgColumnCommentModifySqlBuilder(sqlGenerator, column).output())
        }

        // Non-primary indexes
        table.indexList.filter { !it.isType(IndexType.PRIMARY) }.forEach { index ->
            sb.append('\n')
                .append(PgIndexCreateSqlBuilder(sqlGenerator, index).output())
        }

        // 主键索引以内联方式创建，来源索引中目标方言不支持的属性以注释保留
        table.indexList.filter { it.isType(IndexType.PRIMARY) }.forEach { index ->
            IndexSqlBuilder.sourceIndexUnsupportedComment(sqlGenerator, index)?.let {
                sb.append('\n').append(it)
            }
        }

        return sb.toString()
    }
}
