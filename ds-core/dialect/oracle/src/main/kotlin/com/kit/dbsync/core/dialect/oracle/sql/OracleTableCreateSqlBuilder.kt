// Created by kitkack on 2026/3/21.
package com.kit.dbsync.core.dialect.oracle.sql

import com.kit.dbsync.core.dialect.oracle.utils.OracleUtils
import com.kit.dbsync.core.model.IndexType
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.model.TableIndex
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.builder.IndexSqlBuilder
import com.kit.dbsync.core.result.builder.SqlBuilder
import com.kit.dbsync.core.utils.AlignRow
import com.kit.dbsync.core.utils.toAlignedStrList

/**
 * Oracle表创建SQL生成器
 */
class OracleTableCreateSqlBuilder(sqlGenerator: SqlGenerator, private val table: Table) : SqlBuilder(sqlGenerator) {

    override fun build(): String {
        val sb = StringBuilder()

        sb.append(style("create table"))
            .append(' ')
            .append(sqlGenerator.transformedTableName)
            .append(" (\n")

        val parts = table.columnList.map { column ->
            AlignRow.of()
                .column("   ")
                .column(sqlGenerator.transformIfIsKeyword(column.columnName))
                .column(style(column.columnType.getSafeLowerHumanReadableType()))
                .column(column.expr != null) {
                    style("as") + " (" + column.expr!!.buildStr(this.sqlGenerator) + ')'
                }
                .column(column.defaultEl != null) {
                    style("default") + ' ' + OracleUtils.addBracketIfNeed(
                        column.defaultEl!!,
                        column.columnType,
                        sqlGenerator
                    )
                }
                .column(column.nonNull) { style("not null") }
        }.toAlignedStrList()
        if (table.primaryKeys.isNotEmpty()) {
            val pkCols = table.primaryKeys.joinToString(", ") { sqlGenerator.transformIfIsKeyword(it) }
            // 取主键索引名称作为约束名称
            val prefix = table.indexList
                .firstOrNull { it.isType(IndexType.PRIMARY) }
                ?.let {
                    // 如果是自动生成的主键索引，则不添加约束名称
                    if (it.attrs[TableIndex.COMMON_IS_GENERATED] == true) {
                        ""
                    } else {
                        "${style("add constraint")} ${it.indexName} "
                    }
                } ?: ""

            parts.add("    ${prefix}${style("primary key")} ($pkCols)")
        }

        // foreign keys
        table.foreignKeyList.forEach { foreignKey ->
            // ref: OracleForeignKeyAddSqlBuilder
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
            parts.add(sb.toString())
        }

        sb.append(parts.joinToString(",\n"))
            .append("\n);")

        val tableCommentVal = table.tableComment
        if (!tableCommentVal.isNullOrBlank()) {
            sb.append('\n')
                .append(OracleTableCommentModifySqlBuilder(sqlGenerator, tableCommentVal).output())
        }

        table.columnList.forEach {
            if(it.isAutoIncrement){
               sb.append('\n').append(" -- column [${it.columnName}] is auto_increment (you need implement identity or sequence )")
            }
        }

        table.columnList.filter { !it.remarks.isNullOrBlank() }.forEach { column ->
            sb.append('\n')
                .append(OracleColumnCommentModifySqlBuilder(sqlGenerator, column).output())
        }

        // Non-primary indexes
        table.indexList.filter { !it.isType(IndexType.PRIMARY) }.forEach { index ->
            sb.append('\n')
                .append(OracleIndexCreateSqlBuilder(sqlGenerator, index).output())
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
