package com.kit.dbsync.core.dialect.oceanbase

import com.kit.dbsync.core.dialect.DialectConstants
import com.kit.dbsync.core.dialect.DialectRegistrar
import com.kit.dbsync.core.dialect.DialectRegistry

class OceanBaseDialectRegistrar : DialectRegistrar {
    override fun register(registry: DialectRegistry) {
        registry.register(DialectConstants.OCEANBASE) { OceanBaseDialect() }
        registry.register(DialectConstants.OCEANBASE_ORACLE) { OceanBaseOracleDialect() }
    }
}
