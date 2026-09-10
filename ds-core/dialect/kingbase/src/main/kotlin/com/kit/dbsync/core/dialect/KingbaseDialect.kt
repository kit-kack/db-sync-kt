package com.kit.dbsync.core.dialect

import com.alibaba.druid.DbType
import com.kit.dbsync.core.dialect.postgresql.PostgresqlDialect

class KingbaseDialect : PostgresqlDialect(){
    /**
     * Druid数据库类型
     */
    override val dbType = DbType.kingbase
}