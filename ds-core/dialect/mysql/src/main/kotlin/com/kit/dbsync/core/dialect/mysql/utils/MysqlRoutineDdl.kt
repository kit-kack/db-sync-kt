package com.kit.dbsync.core.dialect.mysql.utils

import com.kit.dbsync.core.model.DbFunction
import com.kit.dbsync.core.model.DbView
import com.kit.dbsync.core.model.DbProcedure
import com.kit.dbsync.core.model.TableTrigger
import com.kit.dbsync.core.model.stripDefinerClause
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.builder.CreateOrReplaceSqlBuilder
import com.kit.dbsync.core.result.builder.DropObjectSqlBuilder
import com.kit.dbsync.core.result.builder.SqlBuilder

/**
 * MySQL 例程 / 视图 / 触发器 DDL（MySQL 无序列）
 * - 函数 / 过程：MySQL 没有 CREATE OR REPLACE，修改 = DROP ... IF EXISTS + CREATE（prefixBuilder）
 * - 视图：MySQL 没有 CREATE OR REPLACE VIEW，新增 = CREATE VIEW（SHOW CREATE 文本改写头），修改 = DROP VIEW IF EXISTS + CREATE VIEW
 * - 触发器：修改 = DROP TRIGGER IF EXISTS + CREATE
 * - 全部去除 DEFINER 子句（目标库通常没有 dev 侧的定义者）
 */
internal object MysqlRoutineDdl {

    private val VIEW_HEADER_REGEX = Regex(
        """(?i)^CREATE\s+(?:ALGORITHM\s*=\s*\w+\s+)?(?:DEFINER\s*=\s*\S+\s+)?(?:SQL\s+SECURITY\s+(?:DEFINER|INVOKER)\s+)?VIEW\b"""
    )

    fun createFunction(fn: DbFunction, g: SqlGenerator): SqlBuilder = CreateOrReplaceSqlBuilder(stripDefinerClause(fn.source), g)
    fun dropFunction(fn: DbFunction, g: SqlGenerator): SqlBuilder = DropObjectSqlBuilder("FUNCTION", fn.name, g, ifExists = true)
    fun modifyFunction(new: DbFunction, old: DbFunction, g: SqlGenerator): SqlBuilder =
        createFunction(new, g).apply { prefixBuilder = dropFunction(old, g) }

    fun createProcedure(p: DbProcedure, g: SqlGenerator): SqlBuilder = CreateOrReplaceSqlBuilder(stripDefinerClause(p.source), g)
    fun dropProcedure(p: DbProcedure, g: SqlGenerator): SqlBuilder = DropObjectSqlBuilder("PROCEDURE", p.name, g, ifExists = true)
    fun modifyProcedure(new: DbProcedure, old: DbProcedure, g: SqlGenerator): SqlBuilder =
        createProcedure(new, g).apply { prefixBuilder = dropProcedure(old, g) }

    fun createTrigger(t: TableTrigger, g: SqlGenerator): SqlBuilder = CreateOrReplaceSqlBuilder(stripDefinerClause(t.source), g)
    fun dropTrigger(t: TableTrigger, g: SqlGenerator): SqlBuilder = DropObjectSqlBuilder("TRIGGER", t.triggerName, g, ifExists = true)
    fun modifyTrigger(new: TableTrigger, old: TableTrigger, g: SqlGenerator): SqlBuilder =
        createTrigger(new, g).apply { prefixBuilder = dropTrigger(old, g) }

    fun createView(v: DbView, g: SqlGenerator): SqlBuilder =
        CreateOrReplaceSqlBuilder(VIEW_HEADER_REGEX.replaceFirst(stripDefinerClause(v.source).trim(), "CREATE VIEW"), g)
    fun dropView(v: DbView, g: SqlGenerator): SqlBuilder = DropObjectSqlBuilder("VIEW", v.name, g, ifExists = true)
    fun modifyView(new: DbView, old: DbView, g: SqlGenerator): SqlBuilder =
        createView(new, g).apply { prefixBuilder = dropView(old, g) }
}
