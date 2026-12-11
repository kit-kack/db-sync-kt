package com.kit.dbsync.core.dialect.postgresql.utils

import com.kit.dbsync.core.model.DbFunction
import com.kit.dbsync.core.model.DbSequence
import com.kit.dbsync.core.model.DbView
import com.kit.dbsync.core.model.DbProcedure
import com.kit.dbsync.core.model.TableTrigger
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.builder.CreateOrReplaceSqlBuilder
import com.kit.dbsync.core.result.builder.DropObjectSqlBuilder
import com.kit.dbsync.core.result.builder.SqlBuilder

/**
 * PostgreSQL / Kingbase 例程 / 视图 / 触发器 / 序列 DDL
 * - 函数 / 过程：pg_get_functiondef 已是 CREATE OR REPLACE；返回类型变化时 OR REPLACE 不被允许，改为 DROP + CREATE
 * - 视图：修改 = CREATE OR REPLACE VIEW（pg_get_viewdef 拼出的文本以 CREATE VIEW 开头）
 * - 触发器：无 OR REPLACE，修改 = DROP TRIGGER name ON table + CREATE TRIGGER
 * - 序列：新增 = 重建的 CREATE SEQUENCE，修改 = 同一文本改写为 ALTER SEQUENCE（各子句均为合法 ALTER 选项），删除 = DROP SEQUENCE
 */
internal object PgRoutineDdl {

    private val VIEW_HEADER_REGEX = Regex("""(?i)^CREATE\s+VIEW\b""")
    private val SEQUENCE_HEADER_REGEX = Regex("""(?i)^CREATE\s+SEQUENCE\s+""")
    private val RETURNS_REGEX = Regex("""(?is)\bRETURNS\s+(.+?)\s+(?:LANGUAGE|AS\b|RETURN\b|BEGIN\b|WINDOW\b|TABLE\b)""")

    fun createFunction(fn: DbFunction, g: SqlGenerator): SqlBuilder = CreateOrReplaceSqlBuilder(fn.source, g)
    fun dropFunction(fn: DbFunction, g: SqlGenerator): SqlBuilder = DropObjectSqlBuilder("FUNCTION", fn.name, g)
    fun modifyFunction(new: DbFunction, old: DbFunction, g: SqlGenerator): SqlBuilder {
        val create = createFunction(new, g)
        return if (returnsTypeChanged(new.source, old.source)) create.apply { prefixBuilder = dropFunction(old, g) } else create
    }

    fun createProcedure(p: DbProcedure, g: SqlGenerator): SqlBuilder = CreateOrReplaceSqlBuilder(p.source, g)
    fun dropProcedure(p: DbProcedure, g: SqlGenerator): SqlBuilder = DropObjectSqlBuilder("PROCEDURE", p.name, g)
    fun modifyProcedure(new: DbProcedure, old: DbProcedure, g: SqlGenerator): SqlBuilder {
        val create = createProcedure(new, g)
        return if (returnsTypeChanged(new.source, old.source)) create.apply { prefixBuilder = dropProcedure(old, g) } else create
    }

    /** 两端都解析出 RETURNS 类型且不同，视为返回类型变化；解析不到时按未变化处理 */
    internal fun returnsTypeChanged(a: String, b: String): Boolean {
        val ta = RETURNS_REGEX.find(a)?.groupValues?.get(1)?.trim()
        val tb = RETURNS_REGEX.find(b)?.groupValues?.get(1)?.trim()
        return ta != null && tb != null && ta != tb
    }

    fun createView(v: DbView, g: SqlGenerator): SqlBuilder = CreateOrReplaceSqlBuilder(v.source, g)
    fun dropView(v: DbView, g: SqlGenerator): SqlBuilder = DropObjectSqlBuilder("VIEW", v.name, g)
    fun modifyView(new: DbView, old: DbView, g: SqlGenerator): SqlBuilder =
        CreateOrReplaceSqlBuilder(VIEW_HEADER_REGEX.replaceFirst(new.source.trim(), "CREATE OR REPLACE VIEW"), g)

    fun createTrigger(t: TableTrigger, g: SqlGenerator): SqlBuilder = CreateOrReplaceSqlBuilder(t.source, g)
    fun dropTrigger(t: TableTrigger, g: SqlGenerator): SqlBuilder =
        DropObjectSqlBuilder("TRIGGER", t.triggerName, g, onTable = t.tableName)
    fun modifyTrigger(new: TableTrigger, old: TableTrigger, g: SqlGenerator): SqlBuilder =
        createTrigger(new, g).apply { prefixBuilder = dropTrigger(old, g) }

    fun createSequence(s: DbSequence, g: SqlGenerator): SqlBuilder = CreateOrReplaceSqlBuilder(s.source, g)
    fun modifySequence(new: DbSequence, old: DbSequence, g: SqlGenerator): SqlBuilder =
        CreateOrReplaceSqlBuilder(SEQUENCE_HEADER_REGEX.replaceFirst(new.source.trim(), "ALTER SEQUENCE "), g)
    fun dropSequence(s: DbSequence, g: SqlGenerator): SqlBuilder = DropObjectSqlBuilder("SEQUENCE", s.name, g)
}
