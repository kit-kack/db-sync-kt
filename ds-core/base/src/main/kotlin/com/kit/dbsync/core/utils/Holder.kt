// Created by kitkack on 2025/7/7.
package com.kit.dbsync.core.utils

import com.kit.dbsync.core.config.Env
import java.util.*
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executor


/**
 * 仅作为类型限制
 */
interface LookupKey<P>

/**
 * 上述的类限制版本
 */
open class Lookup<BASE, N>(val key: String = UUID.randomUUID().toString())

/**
 * 搭配[Lookup]使用的属性管理类
 */
data class AttrHolder<BASE>(val attrs: MutableMap<String, Any?> = mutableMapOf<String, Any?>()) {


    @Suppress("UNCHECKED_CAST")
    operator fun <N> get(key: Lookup<BASE, N>): N? {
        return attrs[key.key] as N?
    }

    @Suppress("UNCHECKED_CAST")
    fun <N> computeIfAbsent(key: Lookup<BASE, N>, defaultValue: () -> N): N {
        return attrs.computeIfAbsent(key.key) { defaultValue() } as N
    }


    operator fun <N> set(key: Lookup<BASE, N>, value: N) {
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