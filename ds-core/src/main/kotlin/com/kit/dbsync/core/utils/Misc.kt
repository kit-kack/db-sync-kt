package com.kit.dbsync.core.utils

import org.springframework.util.StringUtils
import org.yaml.snakeyaml.Yaml

/**
 * 转换为布尔值
 */
fun Any?.asTrue(): Boolean{
    return when(this){
        is Boolean -> this
        "true","on","yes","1" -> true
        else -> false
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
    return str!!
}

/**
 * 检查字符串是否不为空
 */
@Suppress("NOTHING_TO_INLINE")
inline fun requireNotBlank(str: String?): String {
    if(!StringUtils.hasText(str)){
        throw IllegalStateException("${str}不能为空")
    }
    return str!!
}


/**
 * 解析YAML内容
 */
fun parseSyncYml(configuration: String): Map<String, Any> = Yaml().load(configuration)
