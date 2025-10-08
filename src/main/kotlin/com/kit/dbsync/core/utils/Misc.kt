package com.kit.dbsync.core.utils

import org.springframework.util.StringUtils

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

/**
 * 如果列表不为空，则执行函数
 */
inline  fun <T> Collection<T>?.ifNotEmpty(func: (list: Collection<T>) -> Unit){
    if(!this.isNullOrEmpty()){
        func(this)
    }
}

/**
 * 检查字符串是否不为空
 */
inline fun requireNotBlank(str: String?,lazyMessage: () -> String): String {
    if(!StringUtils.hasText(str)){
        throw IllegalStateException(lazyMessage())
    }
    return str!!;
}

/**
 * 检查字符串是否不为空
 */
@Suppress("NOTHING_TO_INLINE")
inline fun requireNotBlank(str: String?): String {
    if(!StringUtils.hasText(str)){
        throw IllegalStateException("${str}不能为空")
    }
    return str!!;
}
