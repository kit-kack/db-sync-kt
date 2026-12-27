package com.kit.dbsync.core.dialect.sqlserver.utils

import com.kit.dbsync.core.model.DbFunction
import com.kit.dbsync.core.model.DbProcedure
import com.kit.dbsync.core.model.DbSequence
import com.kit.dbsync.core.model.DbView
import com.kit.dbsync.core.model.TableTrigger
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.builder.CreateOrReplaceSqlBuilder
import com.kit.dbsync.core.result.builder.DropObjectSqlBuilder
import com.kit.dbsync.core.result.builder.SqlBuilder

/**
 * SQL Server 例程 / 视图 / 触发器 / 序列 DDL。
 * - 过程、函数、视图、触发器：定义文本来自 sys.sql_modules.definition；
 *   新增使用 CREATE，修改使用 CREATE OR ALTER（SQL Server 2016 SP1+ 支持）
 * - 模块定义必须是批处理中的唯一语句，生成的 SQL 前后用 GO 分隔
 * - 序列：CREATE SEQUENCE 新建，ALTER SEQUENCE ... RESTART WITH 修改，DROP SEQUENCE 删除
 */
internal object SqlServerRoutineDdl {

    private val MODULE_HEADER_REGEX = Regex(
        """(?is)^(\s*)(?:CREATE(?:\s+OR\s+ALTER)?|ALTER)(\s+)(PROC(?:EDURE)?|FUNCTION|VIEW|TRIGGER)\b"""
    )

    private val SEQUENCE_PARTS_REGEX = Regex(
        """(?is)^CREATE\s+SEQUENCE\s+(.+?)\s+AS\s+(\S+)\s+START\s+WITH\s+(\S+)\s+INCREMENT\s+BY\s+(\S+)\s+MINVALUE\s+(\S+)\s+MAXVALUE\s+(\S+)\s+(NO\s+CYCLE|CYCLE)\s+(NO\s+CACHE|CACHE(?:\s+\S+)?)\s*;?$"""
    )

    fun createFunction(fn: DbFunction, g: SqlGenerator): SqlBuilder =
        SqlServerModuleSqlBuilder(rewriteModuleHeader(fn.source, "CREATE"), g)

    fun dropFunction(fn: DbFunction, g: SqlGenerator): SqlBuilder =
        DropObjectSqlBuilder("FUNCTION", fn.name, g)

    fun modifyFunction(new: DbFunction, old: DbFunction, g: SqlGenerator): SqlBuilder =
        SqlServerModuleSqlBuilder(rewriteModuleHeader(new.source, "CREATE OR ALTER"), g)

    fun createProcedure(p: DbProcedure, g: SqlGenerator): SqlBuilder =
        SqlServerModuleSqlBuilder(rewriteModuleHeader(p.source, "CREATE"), g)

    fun dropProcedure(p: DbProcedure, g: SqlGenerator): SqlBuilder =
        DropObjectSqlBuilder("PROCEDURE", p.name, g)

    fun modifyProcedure(new: DbProcedure, old: DbProcedure, g: SqlGenerator): SqlBuilder =
        SqlServerModuleSqlBuilder(rewriteModuleHeader(new.source, "CREATE OR ALTER"), g)

    fun createView(v: DbView, g: SqlGenerator): SqlBuilder =
        SqlServerModuleSqlBuilder(rewriteModuleHeader(v.source, "CREATE"), g)

    fun dropView(v: DbView, g: SqlGenerator): SqlBuilder =
        DropObjectSqlBuilder("VIEW", v.name, g)

    fun modifyView(new: DbView, old: DbView, g: SqlGenerator): SqlBuilder =
        SqlServerModuleSqlBuilder(rewriteModuleHeader(new.source, "CREATE OR ALTER"), g)

    fun createTrigger(t: TableTrigger, g: SqlGenerator): SqlBuilder =
        SqlServerModuleSqlBuilder(rewriteModuleHeader(t.source, "CREATE"), g)

    fun dropTrigger(t: TableTrigger, g: SqlGenerator): SqlBuilder =
        DropObjectSqlBuilder("TRIGGER", t.triggerName, g)

    fun modifyTrigger(new: TableTrigger, old: TableTrigger, g: SqlGenerator): SqlBuilder =
        SqlServerModuleSqlBuilder(rewriteModuleHeader(new.source, "CREATE OR ALTER"), g)

    fun createSequence(s: DbSequence, g: SqlGenerator): SqlBuilder =
        CreateOrReplaceSqlBuilder(s.source, g)

    fun modifySequence(new: DbSequence, old: DbSequence, g: SqlGenerator): SqlBuilder {
        val alterSql = toAlterSequence(new.source)
        return if (alterSql != null) {
            CreateOrReplaceSqlBuilder(alterSql, g)
        } else {
            // 非本方言生成的序列定义无法安全改写为 ALTER，退回删除重建
            createSequence(new, g).apply { prefixBuilder = dropSequence(old, g) }
        }
    }

    fun dropSequence(s: DbSequence, g: SqlGenerator): SqlBuilder =
        DropObjectSqlBuilder("SEQUENCE", s.name, g)

    /**
     * 把模块定义头部统一改写为指定前缀（CREATE / CREATE OR ALTER）。
     */
    internal fun rewriteModuleHeader(source: String, prefix: String): String {
        val trimmed = source.trim()
        val match = MODULE_HEADER_REGEX.find(trimmed) ?: return trimmed
        val leading = match.groupValues[1]
        val kind = match.groupValues[3]
        val rest = trimmed.substring(match.range.last + 1)
        return "$leading$prefix $kind$rest"
    }

    private fun toAlterSequence(source: String): String? {
        val m = SEQUENCE_PARTS_REGEX.find(source.trim()) ?: return null
        val name = m.groupValues[1]
        val start = m.groupValues[3]
        val increment = m.groupValues[4]
        val min = m.groupValues[5]
        val max = m.groupValues[6]
        val cycle = m.groupValues[7]
        val cache = m.groupValues[8]
        return "ALTER SEQUENCE $name RESTART WITH $start INCREMENT BY $increment MINVALUE $min MAXVALUE $max $cycle $cache"
    }
}

/**
 * SQL Server 模块 DDL 生成器：定义文本前后加 GO，保证 CREATE/ALTER 模块是独立批处理。
 */
internal class SqlServerModuleSqlBuilder(source: String, sqlGenerator: SqlGenerator) : SqlBuilder(sqlGenerator) {
    private val body = source.trim().trimEnd(';').trimEnd()

    override fun build(): String {
        if (body.isEmpty()) {
            return ""
        }
        return "GO\n$body;\nGO"
    }
}
