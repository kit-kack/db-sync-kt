package com.kit.dbsync.core.dialect.sqlserver

import com.kit.dbsync.core.dialect.DialectConstants
import com.kit.dbsync.core.dialect.DialectRegistrar
import com.kit.dbsync.core.dialect.DialectRegistry

class SqlServerDialectRegistrar : DialectRegistrar {
    override fun register(registry: DialectRegistry) {
        registry.register(DialectConstants.SQLSERVER) { SqlServerDialect() }
    }
}
