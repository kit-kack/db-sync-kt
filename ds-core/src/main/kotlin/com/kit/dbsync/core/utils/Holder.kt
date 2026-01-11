// Created by kitkack on 2025/7/7.
package com.kit.dbsync.core.utils

import com.kit.dbsync.core.config.Env
import java.util.*


/**
 * 仅作为类型限制
 */
interface LookupKey<P>

/**
 * 上述的类限制版本
 */
open class Lookup<BASE,N>(val key: String = UUID.randomUUID().toString())

/**
 * 搭配[Lookup]使用的属性管理类
 */
data class AttrHolder<BASE>(val attrs: MutableMap<String, Any?> = mutableMapOf<String, Any?>()){


    @Suppress("UNCHECKED_CAST")
    operator fun <N> get(key: Lookup<BASE,N>): N?{
        return attrs[key.key] as N?
    }

    @Suppress("UNCHECKED_CAST")
    fun <N> computeIfAbsent(key: Lookup<BASE,N>, defaultValue: () -> N): N{
        return attrs.computeIfAbsent(key.key){ defaultValue() } as N
    }


    operator fun <N> set(key: Lookup<BASE,N>, value: N){
        attrs[key.key] = value
    }
}


/**
 * 场景调用区分工具类
 */
@Suppress("unchecked_cast")
class SceneHolder<P,T> {
    val isCommon: Boolean
    val dev: T?
    val test: T?
    val common: T?

    constructor(isCommon: Boolean, array: Array<P?>, producer: (f: P) -> T) {
        this.isCommon = isCommon
        this.dev = if (isCommon) null else producer(array[0] as P)
        this.test = if (isCommon) null else producer(array[1] as P)
        this.common = if (isCommon) producer(array[1] as P) else null
    }

    constructor(isCommon: Boolean,sceneHolder: SceneHolder<*,P>, producer: (f: P) -> T) {
        this.isCommon = isCommon
        this.dev = if (isCommon) null else producer(sceneHolder.dev as P)
        this.test = if (isCommon) null else producer(sceneHolder.test as P)
        this.common = if (isCommon) producer(sceneHolder.common as P) else null
    }



    fun <N> executeAll(sceneHolder: SceneHolder<*,N>,block: T.(t: N) -> Unit) {
        if(isCommon){
            block(this.common!!,sceneHolder.common!!)
        }else{
            block(this.test!!,sceneHolder.test!!)
            block(this.dev!!,sceneHolder.dev!!)
        }
    }

    inline  fun <R> executeWith(env: Env, block: T.() -> R): R {
        return if(isCommon){
            this.common!!.block()
        }else{
            when(env){
                Env.DEV -> this.dev!!.block()
                Env.TEST -> this.test!!.block()
            }
        }
    }
}