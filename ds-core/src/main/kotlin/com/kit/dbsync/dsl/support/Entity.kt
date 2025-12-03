// Created by kitkack on 2025/11/20.
package com.kit.dbsync.dsl.support

/**
 * DSL表
 */
data class DslTable(
    /**
     * 表名
     */
    val tableName: String,
    /**
     * 列
     */
    val columns: MutableMap<String, DslColumnValue>,
    /**
     * 子表
     */
    val children: List<DslTable>? = null
)

/**
 * DSL列值
 */
data class DslColumnValue(
    /**
     * 字面量值
     */
    val value: Any?,
    /**
     * 表达式，计算得值
     */
    val expr: String?,
)