// Created by kitkack on 2025/7/5.
package com.kit.dbsync.config

enum class Magics{
    DIFF,
    FULL,
    ALL
}

private fun fromMagic(maybeMagic: String?): Magics? {
    if(maybeMagic.isNullOrBlank()){
        return null
    }
    if(maybeMagic.startsWith('<') && maybeMagic.endsWith('>')){
        return try{
            Magics.valueOf(maybeMagic.substring( 1, maybeMagic.length - 1).uppercase())
        } catch (_: Exception){
            null
        }
    }
    return null
}


internal fun ConfigFlyweight.convertToMagicMap(property: String): Map<String, Any?>{
    val items = config[property] as List<*>?
    val map = mutableMapOf<String,Any?>()
    if(items == null){
        return map
    }
    items.forEach {
        if(it is String){
            map.put(it,null)
        } else if( it is Map<*, *>){
            val entry = it.entries.first()
            val tableName = entry.key as String
            val config = entry.value
            val magics = fromMagic(config?.toString())
            map.put(tableName,magics ?: config)
        }
    }
    return map
}