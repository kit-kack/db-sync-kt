package com.kit.dbsync.core.dialect


class KingbaseDialectRegistrar : DialectRegistrar {
    override fun register(registry: DialectRegistry) {
        registry.register(DialectConstants.KINGBASE) { KingbaseDialect() }
    }
}
