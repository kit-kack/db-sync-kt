package com.kit.dbsync.core.dialect

import com.kit.dbsync.core.dialect._common.DialectRegistry

class KingbaseDialectRegistrar : DialectRegistrar {
    override fun register(registry: DialectRegistry) {
        registry.register("KINGBASE") { KingbaseDialect() }
    }
}
