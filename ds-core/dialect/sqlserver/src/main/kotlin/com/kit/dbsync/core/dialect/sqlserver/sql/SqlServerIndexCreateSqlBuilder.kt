package com.kit.dbsync.core.dialect.sqlserver.sql

import com.kit.dbsync.core.dialect.DialectConstants
import com.kit.dbsync.core.model.IndexType
import com.kit.dbsync.core.model.TableIndex
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.builder.IndexSqlBuilder

/**
 * SQL Server 创建索引 / 主键 / 唯一约束 SQL。
 */
class SqlServerIndexCreateSqlBuilder(sqlGenerator: SqlGenerator, index: TableIndex) :
    IndexSqlBuilder(sqlGenerator, index) {
    override fun buildSql(): String {
        // 校验索引类型；来源方言的私有属性在 SQL Server 下忽略
        index.checkTypeSupport(DialectConstants.SQLSERVER)

        val indexName = sqlGenerator.transformIfIsKeyword(index.indexName)
        val columns = index.joinColumnOrElList(sqlGenerator)
        val clustered = index.attrs[TableIndex.SQLSERVER_IS_CLUSTERED]
        val sb = StringBuilder()

        if (index.isType(IndexType.PRIMARY)) {
            sb.append(style("alter table"))
                .append(' ')
                .append(sqlGenerator.transformedTableName)
                .append(' ')
                .append(style("add constraint"))
                .append(' ')
                .append(indexName)
                .append(' ')
                .append(style("primary key"))
            appendClustered(sb, clustered)
            sb.append(" (").append(columns).append(");")
            return sb.toString()
        }

        if (index.attrs[TableIndex.SQLSERVER_IS_UNIQUE_CONSTRAINT] == true) {
            sb.append(style("alter table"))
                .append(' ')
                .append(sqlGenerator.transformedTableName)
                .append(' ')
                .append(style("add constraint"))
                .append(' ')
                .append(indexName)
                .append(' ')
                .append(style("unique"))
            appendClustered(sb, clustered)
            sb.append(" (").append(columns).append(");")
            return sb.toString()
        }

        sb.append(style("create"))
        if (index.isType(IndexType.UNIQUE)) {
            sb.append(' ').append(style("unique"))
        }
        sb.append(' ')
            .append(style("index"))
            .append(' ')
            .append(indexName)
            .append(' ')
            .append(style("on"))
            .append(' ')
            .append(sqlGenerator.transformedTableName)
        appendClustered(sb, clustered)
        sb.append(" (").append(columns).append(')')

        index.attrs[TableIndex.SQLSERVER_INCLUDED_COLUMNS]?.let {
            val included = it.buildStr(sqlGenerator)
            if (included.isNotBlank()) {
                sb.append(' ').append(style("include")).append(" (").append(included).append(')')
            }
        }
        index.attrs[TableIndex.COMMON_FILTER_CONDITION]?.let {
            sb.append(' ').append(style("where")).append(' ').append(it.buildStr(sqlGenerator))
        }
        sb.append(';')
        return sb.toString()
    }

    private fun appendClustered(sb: StringBuilder, clustered: Boolean?) {
        if (clustered == null) {
            return
        }
        sb.append(' ').append(style(if (clustered) "clustered" else "nonclustered"))
    }
}
