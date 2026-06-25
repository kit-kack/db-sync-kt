package com.kit.dbsync.core.dialect.oracle

import com.kit.dbsync.core.dialect.DialectConstants
import com.kit.dbsync.core.dialect.DialectRegistrar
import com.kit.dbsync.core.dialect.DialectRegistry

class OracleDialectRegistrar : DialectRegistrar {
    override fun register(registry: DialectRegistry) {
        registry.register(DialectConstants.ORACLE) { OracleDialect() }
    }
}
