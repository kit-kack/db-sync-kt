// Created by kitkack on 2025/11/30.
package com.kit.dbsync.core.utils

import java.util.function.Consumer


/**
 * 类似于Rust的Option枚举和Result枚举结合
 */
sealed class Option<out V> {
    /**
     * 如果当前Option为None，则返回provider()的Option
     */
    inline fun computedIfNone(provider: () -> Option<@UnsafeVariance V>): Option<V> {
        return when (this) {
            is Some, Empty -> this
            else -> provider()
        }
    }

    /**
     * 当前为有效值时执行操作
     */
    fun ifValid(consumer: Consumer<@UnsafeVariance V>) {
        if (this is Some) {
            consumer.accept(this.get())
        }
    }

    /**
     * 当前为有效值时执行操作
     */
    inline fun ifValid(consumer: (@UnsafeVariance V) -> Unit) {
        if (this is Some) {
            consumer(this.get())
        }
    }

    /**
     * 获取有效值，如果获取不到则返回默认值
     */
    fun orElse(default: @UnsafeVariance V?): V? {
        return when (this) {
            is Some -> this.get()
            else -> default
        }
    }


}

/**
 * 有效值
 */
open class Some<V>(private val value: V) : Option<V>() {
    /**
     * 确保为Some情况下获取值
     */
    fun get(): V {
        return this.value
    }
}

/**
 * 中性值：空值
 */
object Empty : Option<Nothing>()

/**
 * 无效空值
 */
object None : Option<Nothing>()