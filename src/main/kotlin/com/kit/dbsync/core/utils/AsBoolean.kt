// Created by kitkack on 2025/7/13.
package com.kit.dbsync.core.utils

/**
 * 转换为布尔值
 */
fun Any?.asBoolean(): Boolean?{
    return when(this){
        is Boolean -> this
        "true","on","yes","1" -> true
        "false","off","no","0" -> false
        else -> null
    }
}

