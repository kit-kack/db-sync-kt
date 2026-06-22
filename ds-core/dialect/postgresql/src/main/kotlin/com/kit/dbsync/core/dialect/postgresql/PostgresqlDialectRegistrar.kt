package com.kit.dbsync.core.dialect.postgresql

import com.kit.dbsync.core.dialect.DialectConstants
import com.kit.dbsync.core.dialect.DialectRegistrar
import com.kit.dbsync.core.dialect.DialectRegistry

class PostgresqlDialectRegistrar : DialectRegistrar {
    override fun register(registry: DialectRegistry) {
        registry.register(DialectConstants.POSTGRESQL) { PostgresqlDialect() }
    }
}