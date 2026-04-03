package com.kit.dbsync.core.dialect


class PostgresqlDialectRegistrar : DialectRegistrar {
    override fun register(registry: DialectRegistry) {
        registry.register(DialectConstants.POSTGRESQL) { PostgresqlDialect() }
    }
}
