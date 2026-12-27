package com.kit.dbsync.core.dialect.sqlserver.sql

import com.kit.dbsync.core.dialect.sqlserver.utils.SqlServerUtils
import com.kit.dbsync.core.model.TableColumn
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.builder.SqlBuilder

/**
 * SQL Server 列注释（MS_Description 扩展属性）修改 SQL。
 */
internal class SqlServerColumnCommentModifySqlBuilder(sqlGenerator: SqlGenerator, val column: TableColumn) :
    SqlBuilder(sqlGenerator) {
    override fun build(): String {
        val remark = column.remarks
        checkNotNull(remark) {
            "错误使用SqlServerColumnCommentModifySqlBuilder"
        }
        return SqlServerUtils.modifyExtendedPropertySql(sqlGenerator, remark, column)
    }
}
