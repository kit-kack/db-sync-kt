// Created by kitkack on 2025/11/28.
package com.kit.dbsync.core.gen.result.support

import com.kit.dbsync.core.model.Row

/**
 * 原始sql
 */
data class OriginSql(val originSql: String)

/**
 * 提供原始sql的接口
 */
fun interface OriginSqlSupplier {
    fun supply(row: Row): String
}

/**
 * 提供列值的接口
 */
fun interface ValueSupplier {
    fun supply(row: Row): Any?
}