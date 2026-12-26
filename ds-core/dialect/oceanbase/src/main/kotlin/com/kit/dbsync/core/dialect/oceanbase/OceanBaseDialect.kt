package com.kit.dbsync.core.dialect.oceanbase

import com.alibaba.druid.DbType
import com.kit.dbsync.core.dialect.mysql.MySqlDialect
import com.kit.dbsync.core.dialect.mysql.cmd.MysqlQueryIndexCmd
import com.kit.dbsync.core.model.TableIndex
import com.kit.dbsync.core.query.SqlQuery
import com.kit.dbsync.core.query.TableNameSpace

/**
 * OceanBase MySQL 兼容模式方言。
 * OceanBase MySQL 模式的 SQL 语法、标识符引用与元数据查询与 MySQL 兼容，
 * 这里复用 MySQL 方言的实现，仅替换 Druid 数据库类型。
 */
class OceanBaseDialect : MySqlDialect() {
    override val dbType = DbType.oceanbase

    /**
     * OceanBase MySQL 兼容模式的 information_schema.STATISTICS 从 V4.2.1 才开始提供 EXPRESSION 列，
     * 且该列固定为 NULL，因此这里不查询 EXPRESSION，以兼容更早版本的 OceanBase。
     */
    override fun queryIndex(sqlQuery: SqlQuery, tableNameSpace: TableNameSpace): List<TableIndex> {
        return MysqlQueryIndexCmd(
            sqlQuery, tableNameSpace, this, selectExpression = false
        ).execute()
    }
}
