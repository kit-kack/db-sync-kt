// Created by kitkack on 2026/9/8.
package com.kit.dbsync.core.action

import com.kit.dbsync.core.result.SqlType

fun interface SqlChannelCallback {
    fun doCollect(sqlChannel: SqlChannel,sqlType: SqlType<*>, params: Any?): Boolean
}