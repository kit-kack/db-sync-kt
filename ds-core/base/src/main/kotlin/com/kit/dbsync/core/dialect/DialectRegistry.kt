package com.kit.dbsync.core.dialect._common

import com.kit.dbsync.core.dialect.Dialect

object DialectRegistry {
    private val registry = mutableMapOf<String, () -> Dialect>()
    fun register(name: String, factory: () -> Dialect) {
        registry[name.uppercase()] = factory
    }

    fun load(dialect: String): Dialect {
        val factory = registry[dialect.uppercase()]
            ?: throw RuntimeException("dialect[$dialect]不支持")
        return factory()
    }
}