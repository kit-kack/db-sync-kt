package com.kit.dbsync.core.gen.result.builder

import com.kit.dbsync.core.gen.result.SqlGenerator

/**
 * truncate语句生成器
 */
class TruncateSqlBuilder(sqlGenerator: SqlGenerator): SqlBuilder(sqlGenerator) {
    override fun build(): String {
        return "${style("truncate table")} ${sqlGenerator.transformedTableName};"
    }
}
