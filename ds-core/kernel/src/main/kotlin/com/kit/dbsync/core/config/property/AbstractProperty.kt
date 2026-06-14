package com.kit.dbsync.core.config.property

import com.kit.dbsync.core.utils.asTrue
import kotlin.reflect.KClass
import kotlin.reflect.full.cast
import kotlin.reflect.full.isSubclassOf


typealias ConfigMap = Map<*, *>
internal typealias ConfigStrList = List<String>

@Suppress("NOTHING_TO_INLINE")
internal inline fun configMapOf(): ConfigMap {
    return mapOf<String, Any?>()
}

abstract class AbstractProperty<T : Any>(val key: String, val clazz: KClass<T>) {

    fun readValue(config: Map<*, *>): T? {
        val value = config[key] ?: return null
        if (value::class.isSubclassOf(clazz)) {
            return clazz.cast(value)
        }
        error("[${key}] value type is not match ${clazz.qualifiedName}")
    }

    fun readBoolValue(config: Map<*, *>): Boolean {
        val value = config[key] ?: return false
        return value.asTrue()
    }
}