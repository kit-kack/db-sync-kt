package com.kit.dbsync.core.config.property

import kotlin.reflect.KClass

class CoreProperty<T : Any> private constructor(key: String, clazz: KClass<T>) :
    AbstractProperty<T>(key, clazz) {
    companion object {
        /**
         * 数据源配置
         */
        val DATA_SOURCE = CoreProperty("dataSource", ConfigMap::class)

        /**
         * 生成配置
         */
        val GENERATE = CoreProperty("generate", ConfigMap::class)


        /**
         * 元配置
         */
        val META = CoreProperty("meta", ConfigMap::class)

        /**
         * 类型映射覆盖配置（顶层节点）
         */
        val TYPE_MAPPING = CoreProperty("type-mapping", ConfigMap::class)
    }
}
