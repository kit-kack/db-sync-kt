package com.kit.dbsync.core.dialect

import com.kit.dbsync.core.dialect._common.DialectRegistry

class PostgreSqlDialectRegistrar : DialectRegistrar {
    override fun register(registry: DialectRegistry) {
        registry.register("POSTGRESQL") { PostgreSqlDialect() }
    }
}
