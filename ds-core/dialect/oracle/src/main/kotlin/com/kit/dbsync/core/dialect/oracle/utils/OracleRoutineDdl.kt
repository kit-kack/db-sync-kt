package com.kit.dbsync.core.dialect.oracle.utils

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
 * Oracle 例程 / 视图 / 触发器 / 序列 DDL（源码来自 USER_SOURCE 按行拼接）
 * - 函数 / 过程 / 视图 / 触发器：源码若以 CREATE 开头则补成 CREATE OR REPLACE，新增与修改同一文本
 * - 序列：新增 = 重建的 CREATE SEQUENCE，修改 = 同一文本改写为 ALTER SEQUENCE（各子句均为合法 ALTER 选项），删除 = DROP SEQUENCE
 */
internal object OracleRoutineDdl {

    private val CREATE_HEADER_REGEX = Regex("""(?i)^CREATE\s+(?!OR\s+REPLACE\b)""")
    private val SEQUENCE_HEADER_REGEX = Regex("""(?i)^CREATE\s+SEQUENCE\s+""")

    /** 补齐 OR REPLACE，保证目标端已存在同名对象时语句仍可执行 */
    internal fun ensureReplace(source: String): String {
        return CREATE_HEADER_REGEX.replaceFirst(source.trim(), "CREATE OR REPLACE ")
    }

    fun createFunction(fn: DbFunction, g: SqlGenerator): SqlBuilder = CreateOrReplaceSqlBuilder(ensureReplace(fn.source), g)
    fun dropFunction(fn: DbFunction, g: SqlGenerator): SqlBuilder = DropObjectSqlBuilder("FUNCTION", fn.name, g)
    fun modifyFunction(new: DbFunction, old: DbFunction, g: SqlGenerator): SqlBuilder = createFunction(new, g)

    fun createProcedure(p: DbProcedure, g: SqlGenerator): SqlBuilder = CreateOrReplaceSqlBuilder(ensureReplace(p.source), g)
    fun dropProcedure(p: DbProcedure, g: SqlGenerator): SqlBuilder = DropObjectSqlBuilder("PROCEDURE", p.name, g)
    fun modifyProcedure(new: DbProcedure, old: DbProcedure, g: SqlGenerator): SqlBuilder = createProcedure(new, g)

    fun createView(v: DbView, g: SqlGenerator): SqlBuilder = CreateOrReplaceSqlBuilder(ensureReplace(v.source), g)
    fun dropView(v: DbView, g: SqlGenerator): SqlBuilder = DropObjectSqlBuilder("VIEW", v.name, g)
    fun modifyView(new: DbView, old: DbView, g: SqlGenerator): SqlBuilder = createView(new, g)

    fun createTrigger(t: TableTrigger, g: SqlGenerator): SqlBuilder = CreateOrReplaceSqlBuilder(ensureReplace(t.source), g)
    fun dropTrigger(t: TableTrigger, g: SqlGenerator): SqlBuilder = DropObjectSqlBuilder("TRIGGER", t.triggerName, g)
    fun modifyTrigger(new: TableTrigger, old: TableTrigger, g: SqlGenerator): SqlBuilder = createTrigger(new, g)

    fun createSequence(s: DbSequence, g: SqlGenerator): SqlBuilder = CreateOrReplaceSqlBuilder(s.source, g)
    fun modifySequence(new: DbSequence, old: DbSequence, g: SqlGenerator): SqlBuilder =
        CreateOrReplaceSqlBuilder(SEQUENCE_HEADER_REGEX.replaceFirst(new.source.trim(), "ALTER SEQUENCE "), g)
    fun dropSequence(s: DbSequence, g: SqlGenerator): SqlBuilder = DropObjectSqlBuilder("SEQUENCE", s.name, g)
}
