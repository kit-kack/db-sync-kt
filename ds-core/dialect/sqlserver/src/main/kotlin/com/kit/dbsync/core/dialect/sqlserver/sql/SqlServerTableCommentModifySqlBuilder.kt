package com.kit.dbsync.core.dialect.sqlserver.sql

import com.kit.dbsync.core.dialect.sqlserver.utils.SqlServerUtils
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.builder.SqlBuilder

/**
 * SQL Server 表注释（MS_Description 扩展属性）修改 SQL。
 */
class SqlServerTableCommentModifySqlBuilder(sqlGenerator: SqlGenerator, val tableComment: String) :
    SqlBuilder(sqlGenerator) {
    override fun build(): String {
        return SqlServerUtils.modifyExtendedPropertySql(sqlGenerator, tableComment)
    }
}
