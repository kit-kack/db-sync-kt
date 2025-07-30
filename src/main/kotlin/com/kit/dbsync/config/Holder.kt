// Created by kitkack on 2025/7/7.
package com.kit.dbsync.config



class LookupKey<P>(internal val key: String,internal val producer: ConfigFlyweight.()-> P){
    override fun equals(other: Any?): Boolean {
        return other is LookupKey<*> && this === other
    }

    override fun hashCode() = key.hashCode()
}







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

    inline  fun <R> executeWith(env: Env,block: T.() -> R): R {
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