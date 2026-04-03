package com.kit.dbsync.core.query

import com.kit.dbsync.core.model.LowercaseColumnMapRowMapper
import org.intellij.lang.annotations.Language
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate

class SqlQuery(private val namedParameterJdbcTemplate: NamedParameterJdbcTemplate) {

    /**
     * 执行查询,并返回转小写的结果集
     */
    @Suppress("SqlSourceToSinkFlow")
    fun query(@Language("sql") sql: String): List<Map<String, Any?>> {
        return namedParameterJdbcTemplate.query(sql, LowercaseColumnMapRowMapper.INSTANCE)
    }
}