// Created by kitkack on 2025/11/28.
package com.kit.dbsync.core.result.support

import com.kit.dbsync.core.model.Row
import com.kit.dbsync.core.utils.Operation
import com.kit.dbsync.core.utils.SqlOperation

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
 * 提供原始sql的接口
 */
fun interface SqlLambdaWithRow {
    fun supply(operation: SqlOperation,row: Row): Operation
}

/**
 * 提供列值的接口
 */
fun interface ValueSupplier {
    fun supply(row: Row): Any?
}