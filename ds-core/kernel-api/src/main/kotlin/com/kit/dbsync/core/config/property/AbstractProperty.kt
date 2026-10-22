package com.kit.dbsync.core.config.property

import com.kit.dbsync.core.utils.asTrue
import kotlin.reflect.KClass
import kotlin.reflect.full.cast
import kotlin.reflect.full.isSubclassOf


typealias ConfigMap = Map<*, *>
typealias MutableConfigMap = MutableMap<String, Any?>
internal typealias ConfigStrList = List<String>

@Suppress("NOTHING_TO_INLINE")
inline fun configMapOf(): ConfigMap {
    return mapOf<String, Any?>()
}

@Suppress("NOTHING_TO_INLINE")
inline fun mutableConfigMapOf(): MutableConfigMap {
    return mutableMapOf<String, Any?>()
}

abstract class AbstractProperty<T : Any>(val key: String, val clazz: KClass<T>) {

    fun readValue(config: Map<*, *>): T? {
        val value = config[key] ?: return null
        if (value::class.isSubclassOf(clazz)) {
            return clazz.cast(value)
        }
        error("[${key}] value type is not match ${clazz.qualifiedName}")
    }

    fun readRequiredValue(config: Map<*, *>): T {
        return checkNotNull(readValue(config)) {
            "[${key}] is required"
        }
    }

    fun readBoolValue(config: Map<*, *>, defaultValue: Boolean = false): Boolean {
        val value = config[key] ?: return defaultValue
        return value.asTrue()
    }

    @Suppress("UNCHECKED_CAST")
    fun readMutableMap(config: Map<*, *>): MutableConfigMap? {
        return readValue(config) as? MutableConfigMap
    }

    fun readRequiredMutableMap(config: Map<*, *>): MutableConfigMap {
        return checkNotNull(readMutableMap(config)) {
            "[${key}] is required"
        }
    }


}