// Created by kitkack on 2026/9/8.
package com.kit.dbsync.core.action

import com.kit.dbsync.core.result.SqlType
import com.kit.dbsync.core.utils.LookupKey

fun interface SqlChannelCallback {

    fun doCollect(
        chain: SqlChannelCallbackChain,
        sqlType: SqlType<*>,
        params: Any?)
}


interface SqlChannelCallbackChain : SqlChannel {
    fun doCollect(
        sqlType: SqlType<*>,
        params: Any?)


    /**
     * 有参数的收集数据
     */
    override fun <P> collect(
        sqlType: SqlType<LookupKey<P>>,
        params: P
    ) {
        doCollect(sqlType, params)
    }

    /**
     * 无参数的sql生成
     */
    override fun collect(sqlType: SqlType<Unit>) {
        doCollect(sqlType, null)
    }
}