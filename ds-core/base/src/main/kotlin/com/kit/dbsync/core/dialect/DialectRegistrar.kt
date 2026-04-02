package com.kit.dbsync.core.dialect

import com.kit.dbsync.core.dialect._common.DialectRegistry

interface DialectRegistrar {
    fun register(registry: DialectRegistry)
}

