package com.kit.dbsync.core.dialect.oceanbase

import com.alibaba.druid.DbType
import com.kit.dbsync.core.dialect.oracle.OracleDialect

/**
 * OceanBase Oracle 兼容模式方言。
 * OceanBase Oracle 模式的 SQL 语法、标识符引用与数据字典视图与 Oracle 兼容，
 * 这里复用 Oracle 方言的实现，仅替换 Druid 数据库类型。
 */
class OceanBaseOracleDialect : OracleDialect() {
    override val dbType = DbType.oceanbase_oracle
}
