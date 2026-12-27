package com.kit.dbsync.core.dialect.sqlserver.sql

import com.kit.dbsync.core.model.IndexType
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.model.TableIndex
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.builder.IndexSqlBuilder
import com.kit.dbsync.core.result.builder.SqlBuilder

/**
 * SQL Server 表创建 SQL 生成器。
 * 主键与外键内联在 CREATE TABLE 中，普通索引、注释在表创建后单独生成。
 */
class SqlServerTableCreateSqlBuilder(sqlGenerator: SqlGenerator, private val table: Table) : SqlBuilder(sqlGenerator) {

    override fun build(): String {
        val sb = StringBuilder()
        sb.append(style("create table"))
            .append(' ')
            .append(sqlGenerator.transformedTableName)
            .append(" (\n")

        val parts = table.columnList.map { column ->
            "    " + sqlServerColumnDefinition(sqlGenerator, column)
        }.toMutableList()

        if (table.primaryKeys.isNotEmpty()) {
            parts.add(buildPrimaryKeyPart())
        }

        table.foreignKeyList.forEach { foreignKey ->
            val fkSb = StringBuilder()
            fkSb.append("    ")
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
                .append(sqlGenerator.getTransformedTableName(foreignKey.referencedTableName))
                .append(" (")
                .append(foreignKey.referencedColumnNameList.joinToString(", ") { sqlGenerator.transformIfIsKeyword(it) })
                .append(')')
            foreignKey.deleteRule?.takeIf { it.isNotBlank() }?.let {
                fkSb.append(' ').append(style("on delete")).append(' ').append(style(it.lowercase()))
            }
            foreignKey.updateRule?.takeIf { it.isNotBlank() }?.let {
                fkSb.append(' ').append(style("on update")).append(' ').append(style(it.lowercase()))
            }
            parts.add(fkSb.toString())
        }

        sb.append(parts.joinToString(",\n"))
            .append("\n);")

        // 表注释（MS_Description 扩展属性）
        val tableCommentVal = table.tableComment
        if (!tableCommentVal.isNullOrBlank()) {
            sb.append('\n')
                .append(SqlServerTableCommentModifySqlBuilder(sqlGenerator, tableCommentVal).output())
        }

        // 列注释
        table.columnList.filter { !it.remarks.isNullOrBlank() }.forEach { column ->
            sb.append('\n')
                .append(SqlServerColumnCommentModifySqlBuilder(sqlGenerator, column).output())
        }

        // 非主键索引 / 唯一约束
        table.indexList.filter { !it.isType(IndexType.PRIMARY) }.forEach { index ->
            sb.append('\n')
                .append(SqlServerIndexCreateSqlBuilder(sqlGenerator, index).output())
        }

        // 主键索引以内联方式创建，来源索引中目标方言不支持的属性以注释保留
        table.indexList.filter { it.isType(IndexType.PRIMARY) }.forEach { index ->
            IndexSqlBuilder.sourceIndexUnsupportedComment(sqlGenerator, index)?.let {
                sb.append('\n').append(it)
            }
        }

        return sb.toString()
    }

    private fun buildPrimaryKeyPart(): String {
        val pkIndex = table.indexList.firstOrNull { it.isType(IndexType.PRIMARY) }
        val pkColumns = if (pkIndex != null) {
            pkIndex.joinColumnOrElList(sqlGenerator)
        } else {
            table.primaryKeys.joinToString(", ") { sqlGenerator.transformIfIsKeyword(it) }
        }
        val sb = StringBuilder("    ")
        if (pkIndex != null && pkIndex.indexName.isNotBlank()) {
            sb.append(style("constraint"))
                .append(' ')
                .append(sqlGenerator.transformIfIsKeyword(pkIndex.indexName))
                .append(' ')
        }
        sb.append(style("primary key"))
        pkIndex?.attrs?.get(TableIndex.SQLSERVER_IS_CLUSTERED)?.let { clustered ->
            sb.append(' ').append(style(if (clustered) "clustered" else "nonclustered"))
        }
        sb.append(" (").append(pkColumns).append(')')
        return sb.toString()
    }
}
