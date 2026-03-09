package com.kit.dbsync.core.dialect._common

import com.kit.dbsync.core.gen.result.SqlGenerator
import com.kit.dbsync.core.gen.result.builder.SqlBuilder

/**
 * truncate语句生成器
 */
class TruncateSqlBuilder(sqlGenerator: SqlGenerator) : SqlBuilder(sqlGenerator) {
    override fun build(): String {
        return "${style("truncate table")} ${sqlGenerator.transformedTableName};"
    }
}