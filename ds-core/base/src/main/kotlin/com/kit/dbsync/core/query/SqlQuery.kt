package com.kit.dbsync.core.query

import com.kit.dbsync.core.model.LowercaseColumnMapRowMapper
import io.github.oshai.kotlinlogging.KotlinLogging
import org.intellij.lang.annotations.Language
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import java.sql.Connection
import kotlin.properties.Delegates

private val log = KotlinLogging.logger {}

class SqlQuery(val namedParameterJdbcTemplate: NamedParameterJdbcTemplate) {
    /**
     * 数据库主版本号
     */
    var dbMajorVersion by Delegates.notNull<Int>()

    /**
     * 执行查询,并返回转小写的结果集
     */
    @Suppress("SqlSourceToSinkFlow")
    fun query(@Language("sql") sql: String): List<Map<String, Any?>> {
        return namedParameterJdbcTemplate.query(sql, LowercaseColumnMapRowMapper.INSTANCE)
    }

    /**
     * 执行查询,并返回转小写的结果集
     */
    @Suppress("SqlSourceToSinkFlow")
    fun query(@Language("sql") sql: String, paramMap: Map<String, Any>): List<Map<String, Any?>> {
        return namedParameterJdbcTemplate.query(sql, paramMap, LowercaseColumnMapRowMapper.INSTANCE)
    }

    /**
     * 使用connection
     */
    fun <R> useConnection(callback: (Connection) -> R?): R? {
        return namedParameterJdbcTemplate.jdbcOperations.execute(callback)
    }
}