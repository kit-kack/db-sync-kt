package com.kit.dbsync.core.dialect

import com.kit.dbsync.core.dialect._common.DialectRegistry

class OracleDialectRegistrar : DialectRegistrar {
    override fun register(registry: DialectRegistry) {
        registry.register("ORACLE") { OracleDialect() }
    }
}
