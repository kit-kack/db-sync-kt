package com.kit.dbsync.core.query


import com.kit.dbsync.core.model.LowercaseColumnMapRowMapper
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import java.sql.Connection


class SqlQuery(val namedParameterJdbcTemplate: NamedParameterJdbcTemplate) {

    /**
     * 执行查询,并返回转小写的结果集
     */
    @Suppress("SqlSourceToSinkFlow")
    fun query(sql: String): List<Map<String, Any?>> {
        return namedParameterJdbcTemplate.query(sql, LowercaseColumnMapRowMapper.INSTANCE)
    }

    /**
     * 执行查询,并返回转小写的结果集
     */
    @Suppress("SqlSourceToSinkFlow")
    fun query(sql: String, paramMap: Map<String, Any?>): List<Map<String, Any?>> {
        return namedParameterJdbcTemplate.query(sql, paramMap, LowercaseColumnMapRowMapper.INSTANCE)
    }

    /**
     * 使用connection
     */
    fun <R> useConnection(callback: (Connection) -> R?): R? {
        return namedParameterJdbcTemplate.jdbcOperations.execute(callback)
    }
}