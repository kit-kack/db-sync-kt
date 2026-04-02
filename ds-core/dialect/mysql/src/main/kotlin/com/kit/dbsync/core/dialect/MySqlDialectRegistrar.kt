package com.kit.dbsync.core.dialect

import com.kit.dbsync.core.dialect._common.DialectRegistry

class MySqlDialectRegistrar : DialectRegistrar {
    override fun register(registry: DialectRegistry) {
        registry.register("MYSQL") { MySqlDialect() }
    }
}
