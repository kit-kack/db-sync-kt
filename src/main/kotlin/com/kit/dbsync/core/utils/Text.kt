package com.kit.dbsync.core.utils

import org.springframework.util.StringUtils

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

