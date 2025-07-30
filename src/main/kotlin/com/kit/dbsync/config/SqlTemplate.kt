// Created by kitkack on 2025/7/5.

package com.kit.dbsync.config



import com.kit.dbsync.model.Row
import org.intellij.lang.annotations.Language
import org.springframework.util.Assert

@Suppress("ALL","UNUSED")
open class SqlTemplate(val configFlyweight: ConfigFlyweight){

    /**
     * 执行sql,其中表名需要以[[...]]包裹
     */
    fun executeSql(env: Env, @Language("sql") sql: String) {
        configFlyweight.jdbcTemplate
            .executeWith(env) {
                this.execute(resolveSchema(env,sql))
            }
    }

    /**
     * 查询sql,其中表名需要以[[...]]包裹
     */
    @Suppress("unchecked_cast")
    fun querySql(env: Env, @Language("sql")  sql: String): List<Row> {
        return configFlyweight.jdbcTemplate
            .executeWith(env){
                this.queryForList(resolveSchema(env,sql))
            }
    }

    /**
     * 查询表数据
     */
    fun queryTableData(env: Env, tableName: String): List<Row>  {
        return querySql(env, "select * from [[$tableName]]")
    }


}


internal fun SqlTemplate.resolveSchema(env: Env, sql: String): String {
    Assert.hasText(sql,"sql can not be empty")
    val holder = if(env == Env.DEV) configFlyweight.devDatasourceHolder else configFlyweight.testDatasourceHolder
    val schema = holder.schema
    val result = sql.replace(
        """
                \[\[(.*?)]]
            """.trimIndent().toRegex(),
        if(schema == null) "$1" else "$schema.$1"
    )
    return result
}