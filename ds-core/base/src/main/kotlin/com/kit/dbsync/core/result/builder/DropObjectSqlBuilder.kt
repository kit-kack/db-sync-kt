package com.kit.dbsync.core.result.builder

import com.kit.dbsync.core.result.SqlGenerator

/**
 * 删除 schema 对象：DROP <objectKind> [IF EXISTS] <name> [ON table];
 * @param objectKind FUNCTION / PROCEDURE / VIEW / TRIGGER / SEQUENCE
 * @param name 对象名；PostgreSQL 函数 / 过程为 "name(args)" 形式，原样输出
 * @param ifExists 是否带 IF EXISTS（MySQL 方言使用）
 * @param onTable PostgreSQL 触发器需要 DROP TRIGGER name ON table
 */
class DropObjectSqlBuilder(
    private val objectKind: String,
    private val name: String,
    sqlGenerator: SqlGenerator,
    private val ifExists: Boolean = false,
    private val onTable: String? = null
) : SqlBuilder(sqlGenerator) {
    override fun build(): String {
        val keyword = style("drop ${objectKind.lowercase()}${if (ifExists) " if exists" else ""}")
        val onTableSql = onTable?.let { " ${style("on")} ${sqlGenerator.transformIfIsKeyword(it)}" } ?: ""
        return "$keyword ${sqlGenerator.transformIfIsKeyword(name)}$onTableSql;"
    }
}
