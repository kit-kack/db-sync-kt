package com.kit.dbsync.core.dialect


class MySqlDialectRegistrar : DialectRegistrar {
    override fun register(registry: DialectRegistry) {
        registry.register(DialectConstants.MYSQL) { MySqlDialect() }
    }
}
