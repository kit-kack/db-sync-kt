package com.kit.dbsync.core.config.property

import kotlin.reflect.KClass

class DataSourceProperty<T : Any> private constructor(key: String, clazz: KClass<T>) :
    AbstractProperty<T>(key, clazz) {
    companion object {
        /**
         * base数据源
         */
        val BASE = DataSourceProperty("base", ConfigMap::class)

        /**
         * dev数据源
         */
        val DEV = DataSourceProperty("dev", ConfigMap::class)

        /**
         * test数据源
         */
        val TEST = DataSourceProperty("test", ConfigMap::class)
    }
}