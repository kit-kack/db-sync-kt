// Created by kitkack on 2025/7/7.
package com.kit.dbsync.core.utils

import com.kit.dbsync.core.config.Env
import java.util.*
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executor


/**
 * 仅作为类型限制
 */
interface LookupKey<P>

/**
 * 上述的类限制版本
 */
open class Lookup<BASE, N: Any>(val key: String = UUID.randomUUID().toString())

/**
 * 搭配[Lookup]使用的属性管理类
 */
class AttrHolder<BASE> {
    val attrs = ConcurrentHashMap<String, Any>()

    /**
     * 值语义比较：不同实例只要属性内容相同即视为相等。
     * [TableIndex] / [TableForeignKey] 的 equals 依赖该语义，否则同一索引在两边环境读取后恒不相等。
     */
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is AttrHolder<*>) return false
        return this.attrs == other.attrs
    }

    override fun hashCode(): Int {
        return this.attrs.hashCode()
    }

    @Suppress("UNCHECKED_CAST")
    operator fun <N: Any> get(key: Lookup<BASE, N>): N? {
        return attrs[key.key] as? N
    }

    @Suppress("UNCHECKED_CAST")
    fun <N: Any> computeIfAbsent(key: Lookup<BASE, N>, defaultValue: () -> N): N {
        return attrs.computeIfAbsent(key.key) { defaultValue() } as N
    }


    operator fun <N : Any> set(key: Lookup<BASE, N>, value: N) {
        attrs[key.key] = value
    }
}


/**
 * env调用区分工具类
 */
class EnvHolder<T>(val dev: T, val test: T) {

    companion object {
        fun <P, T> of(pair: Pair<P, P>, producer: (f: P) -> T): EnvHolder<T> {
            return EnvHolder(producer(pair.first), producer(pair.second))
        }

        fun <P, T> of(envHolder: EnvHolder<P>, producer: (f: P) -> T): EnvHolder<T> {
            return EnvHolder(producer(envHolder.dev), producer(envHolder.test))
        }
    }


    fun <N> executeAll(envHolder: EnvHolder<N>, block: T.(t: N) -> Unit) {
        block(this.test, envHolder.test)
        block(this.dev, envHolder.dev)
    }

    fun executeAllConcurrently(executor: Executor,block: T.(env: Env) -> Unit) {
        CompletableFuture.allOf(
            CompletableFuture.runAsync({ block(this.test, Env.TEST) },executor),
            CompletableFuture.runAsync({ block(this.dev, Env.DEV) },executor)
        ).join()
    }

    inline fun <R> executeWith(env: Env, block: T.() -> R): R {
        return when (env) {
            Env.DEV -> this.dev.block()
            Env.TEST -> this.test.block()
        }
    }

    operator fun get(env: Env): T {
        return when (env) {
            Env.DEV -> this.dev
            Env.TEST -> this.test
        }
    }
}