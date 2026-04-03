package com.kit.dbsync.core.dialect


class OracleDialectRegistrar : DialectRegistrar {
    override fun register(registry: DialectRegistry) {
        registry.register(DialectConstants.ORACLE) { OracleDialect() }
    }
}
