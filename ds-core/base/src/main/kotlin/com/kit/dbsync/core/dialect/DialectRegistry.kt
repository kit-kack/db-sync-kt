package com.kit.dbsync.core.dialect

import java.util.*

object DialectRegistry {
    private val registry = mutableMapOf<String, () -> Dialect>()

    init {
        // 使用 SPI 服务加载机制自动加载所有 DialectRegistrar 实现
        loadFromSpi()
    }

    /**
     * 从 SPI 服务加载所有方言注册器
     */
    private fun loadFromSpi() {
        val loader = ServiceLoader.load(DialectRegistrar::class.java)
        loader.forEach { registrar ->
            registrar.register(this)
        }
    }

    fun register(name: String, factory: () -> Dialect) {
        registry[name.uppercase()] = factory
    }

    fun load(dialect: String): Dialect {
        val factory = registry[dialect.uppercase()]
            ?: throw RuntimeException("dialect[$dialect]不支持")
        return factory()
    }
}
