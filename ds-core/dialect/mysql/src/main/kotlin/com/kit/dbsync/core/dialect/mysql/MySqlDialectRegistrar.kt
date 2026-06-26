package com.kit.dbsync.core.dialect.mysql

import com.kit.dbsync.core.dialect.DialectConstants
import com.kit.dbsync.core.dialect.DialectRegistrar
import com.kit.dbsync.core.dialect.DialectRegistry


class MySqlDialectRegistrar : DialectRegistrar {
    override fun register(registry: DialectRegistry) {
        registry.register(DialectConstants.MYSQL) { MySqlDialect() }
    }
}
