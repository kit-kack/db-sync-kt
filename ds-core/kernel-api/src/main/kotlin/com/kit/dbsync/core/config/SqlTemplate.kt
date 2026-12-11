// Created by kitkack on 2025/7/5.

package com.kit.dbsync.core.config


import com.kit.dbsync.core.model.DbFunction
import com.kit.dbsync.core.model.DbSequence
import com.kit.dbsync.core.model.DbView
import com.kit.dbsync.core.model.LowercaseColumnMapRowMapper
import com.kit.dbsync.core.model.DbProcedure
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.model.TableTrigger
import com.kit.dbsync.core.model.TableRow
import com.kit.dbsync.core.utils.SqlContext
import com.kit.dbsync.ext.DbSyncDsl
import org.intellij.lang.annotations.Language
import org.springframework.util.Assert

@Suppress("UNUSED")
@DbSyncDsl
open class SqlTemplate(val configFlyweight: ConfigFlyweight) {


    val datasourceHolder = configFlyweight.datasourceHolder

    /**
     * 查询sql
     */
    fun querySql(env: Env, @Language("sql") sql: String, params: Map<String, Any?>): List<Map<String, Any?>> {
        val transformedSql = resolveSchema(env, sql)
        return datasourceHolder
            .executeWith(env) {
                this.namedParameterJdbcTemplate.query(transformedSql, params, LowercaseColumnMapRowMapper.INSTANCE)
            }
    }

    /**
     * 查询sql
     */
    internal fun querySql(env: Env, context: SqlContext): List<Map<String, Any?>> {
        val transformedSql = resolveSchema(env, context.sql.toString())
        return datasourceHolder
            .executeWith(env) {
                this.namedParameterJdbcTemplate.query(
                    transformedSql,
                    context.paramsMap,
                    LowercaseColumnMapRowMapper.INSTANCE
                )
            }
    }


    /**
     * 查询sql
     */
    fun querySql(env: Env, @Language("sql") sql: String): List<Map<String, Any?>> {
        val transformedSql = resolveSchema(env, sql)
        return datasourceHolder
            .executeWith(env) {
                this.namedParameterJdbcTemplate.query(transformedSql, LowercaseColumnMapRowMapper.INSTANCE)
            }
    }

    /**
     * 查询sql
     */
    fun querySqlWithTable(env: Env, tableName: String, @Language("sql") sql: String): List<TableRow> {
        val list = this.querySql(env, sql)
        val table = this.viewTable(Env.DEV, tableName)!!
        return list.map {
            TableRow(table).apply {
                putAll(it)
            }
        }
    }

    /**
     * 查询sql
     */
    fun querySqlWithTable(
        env: Env,
        tableName: String,
        @Language("sql") sql: String,
        params: Map<String, Any?>
    ): List<TableRow> {
        val list = this.querySql(env, sql, params)
        val table = this.viewTable(Env.DEV, tableName)!!
        return list.map {
            TableRow(table).apply {
                putAll(it)
            }
        }
    }

    /**
     * 查询sql
     */
    internal fun querySqlWithTable(
        env: Env,
        tableName: String,
        context: SqlContext
    ): List<TableRow> {
        val list = this.querySql(env, context)
        val table = this.viewTable(Env.DEV, tableName)!!
        return list.map {
            TableRow(table).apply {
                putAll(it)
            }
        }
    }


    /**
     * 查询表数据
     */
    fun queryTableData(env: Env, tableName: String): List<TableRow> {
        return this.querySqlWithTable(env, tableName, this.getQueryTableDataSQL(env, tableName))
    }


    /**
     * 获取查询表数据SQL
     */
    fun getQueryTableDataSQL(env: Env,tableName: String): String{
        return resolveSchema(env,"select * from [[$tableName]]")
    }


    /**
     * 查看表结构
     */
    fun viewTable(env: Env, tableName: String): Table? {
        // 获取数据源
        return this.datasourceHolder.executeWith(env) {
            resolveTable(tableName)
        }
    }

    /**
     * 查看表结构
     */
    fun viewDevTable(tableName: String): Table {
        return requireNotNull(viewTable(Env.DEV, tableName)) {
            "开发库不存在${tableName}表，无法进行后续操作!"
        }
    }

    /**
     * 查看指定环境下的全部存储过程
     */
    fun viewProcedures(env: Env): List<DbProcedure> {
        return this.datasourceHolder.executeWith(env) {
            resolveProcedures()
        }
    }

    /**
     * 查看指定环境下的全部函数
     */
    fun viewFunctions(env: Env): List<DbFunction> {
        return this.datasourceHolder.executeWith(env) {
            resolveFunctions()
        }
    }

    /**
     * 查看指定环境下的全部视图
     */
    fun viewViews(env: Env): List<DbView> {
        return this.datasourceHolder.executeWith(env) {
            resolveViews()
        }
    }

    /**
     * 查看指定环境下的全部独立序列（不含 serial / identity 列隐含创建的序列）
     */
    fun viewSequences(env: Env): List<DbSequence> {
        return this.datasourceHolder.executeWith(env) {
            resolveSequences()
        }
    }

    /**
     * 查看指定环境下的触发器；[tableName] 为空时返回全部触发器
     */
    fun viewTriggers(env: Env, tableName: String? = null): List<TableTrigger> {
        return this.datasourceHolder.executeWith(env) {
            resolveTriggers(if (tableName.isNullOrBlank()) emptyList() else listOf(tableName))
        }
    }

    /**
     * ```
     * 支持将[[xxx]]替换为schema.xxx
     * ```
     */
    fun resolveSchema(env: Env, sql: String): String {
        Assert.hasText(sql, "sql can not be empty")
        val schema = this.datasourceHolder.executeWith(env) {
            this.schema
        }
        val result = sql.replace(
            TABLE_FILL_SCHEMA_REGEX,
            if (schema.isNullOrBlank()) "$1" else "$schema.$1"
        )
        return result
    }
}

private val TABLE_FILL_SCHEMA_REGEX = Regex("\\[\\[(.*?)]]")

