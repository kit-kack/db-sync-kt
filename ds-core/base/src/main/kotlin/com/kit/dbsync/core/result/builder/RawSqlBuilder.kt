// Created by kitkack on 2026/9/13.
package com.kit.dbsync.core.result.builder

import com.kit.dbsync.core.result.SqlGenerator

/**
 * 原始sql
 */
class RawSqlBuilder(private val sql: String,sqlGenerator: SqlGenerator): SqlBuilder(sqlGenerator) {
    /**
     * 生成当前SQL语句。
     * 公开以供跨模块的方言实现覆盖。
     */
    override fun build() = sql
}