// Created by kitkack on 2026/9/8.
package com.kit.dbsync.core.action

import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.SqlType
import com.kit.dbsync.core.utils.LookupKey

interface SqlChannel {
    /**
     * 有参数的收集数据
     */
    fun <P> collect(sqlType: SqlType<LookupKey<P>>, params: P)

    /**
     * 无参数的sql生成
     */
    fun collect(sqlType: SqlType<Unit>)
}


typealias CustomGenMap = Map<SqlType<*>, (sqlGenerator: SqlGenerator,Any?) -> String>
typealias CustomGenMutableMap = MutableMap<SqlType<*>, (sqlGenerator: SqlGenerator,Any?) -> String>