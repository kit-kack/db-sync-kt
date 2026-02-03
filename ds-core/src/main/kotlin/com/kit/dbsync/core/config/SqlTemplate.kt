// Created by kitkack on 2025/7/5.

package com.kit.dbsync.core.config



import com.kit.dbsync.core.model.LowercaseColumnMapRowMapper
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.model.TableRow
import com.kit.dbsync.dsl.DbSyncDsl
import net.sf.jsqlparser.parser.CCJSqlParserUtil
import net.sf.jsqlparser.statement.select.Select
import org.intellij.lang.annotations.Language
import org.springframework.util.Assert

@Suppress("UNUSED")
@DbSyncDsl
open class SqlTemplate(val configFlyweight: ConfigFlyweight){

//    /**
//     * 执行sql,其中表名需要以[[...]]包裹
//     */
//    fun executeSql(env: Env, @Language("sql") sql: String) {
//        configFlyweight.jdbcTemplate
//            .executeWith(env) {
//                this.execute(resolveSchema(env,sql))
//            }
//    }

    /**
     * 查询sql,其中表名需要以[[...]]包裹
     */
    fun querySql(env: Env, @Language("sql")  sql: String): List<Map<String,Any?>> {
        val selectSql = checkSelectSql(resolveSchema(env,sql))
        return configFlyweight.jdbcTemplate
            .executeWith(env){
                this.query(selectSql, LowercaseColumnMapRowMapper.INSTANCE)
            }
    }

    /**
     * 查询sql,其中表名需要以[[...]]包裹
     */
    fun querySqlWithTable(env: Env,table: String, @Language("sql")  sql: String): List<TableRow>  {
        val list = this.querySql(env, sql)
        val table = this.viewTable(Env.DEV, table)!!
        return list.map {
            TableRow(table).apply {
                putAll(it)
            }
        }
    }


    /**
     * 查询表数据
     */
    fun queryTableData(env: Env, tableName: String): List<TableRow>  {
        return this.querySqlWithTable(env, tableName, "select * from [[$tableName]]")
    }


    /**
     * 查看表结构
     */
    fun viewTable(env: Env, tableName: String): Table?{
        // 获取数据源
        val holder = if(env == Env.DEV) this.configFlyweight.devDatasourceHolder else this.configFlyweight.testDatasourceHolder
        return holder.resolveTable(tableName)
    }

    /**
     * 查看表结构
     */
    fun viewDevTable(tableName: String): Table{
        return requireNotNull(viewTable(Env.DEV, tableName)){
            "开发库不存在${tableName}表，无法进行后续操作!"
        }
    }
}

private val TABLE_FILL_SCHEMA_REGEX = Regex("\\[\\[(.*?)]]")

internal fun SqlTemplate.resolveSchema(env: Env, sql: String): String {
    Assert.hasText(sql,"sql can not be empty")
    val holder = if(env == Env.DEV) configFlyweight.devDatasourceHolder else configFlyweight.testDatasourceHolder
    val schema = holder.schema
    val result = sql.replace(
        TABLE_FILL_SCHEMA_REGEX,
        if(schema.isNullOrBlank()) "$1" else "$schema.$1"
    )
    return result
}

/**
 * 校验sql是否为select语句
 */
private fun checkSelectSql(sql: String): String{
    try{
        val st = CCJSqlParserUtil.parse(sql)
        if(st is Select){
            return "select * from (${sql.trim().trimEnd(';')}) as t"
        }
    }catch (_: Exception){ }
    error("非法查询SQL: $sql")
}