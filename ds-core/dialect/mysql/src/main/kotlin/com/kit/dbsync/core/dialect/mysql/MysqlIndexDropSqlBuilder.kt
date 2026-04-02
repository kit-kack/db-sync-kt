// Created by kitkack on 2026/1/10.
package com.kit.dbsync.core.dialect.mysql

import com.kit.dbsync.core.gen.result.SqlGenerator
import com.kit.dbsync.core.gen.result.builder.SqlBuilder
import com.kit.dbsync.core.model.IndexType
import com.kit.dbsync.core.model.TableIndex
import org.springframework.core.style.StylerUtils.style

/**
 * mysql删除索引SQL
 */
class MysqlIndexDropSqlBuilder(sqlGenerator: SqlGenerator, val index: TableIndex) : SqlBuilder(sqlGenerator) {
    override fun build(): String {
        val prefix = "${style("alter table")} ${sqlGenerator.transformedTableName}"

        if (index.isType(IndexType.PRIMARY)) {
            return "$prefix ${style("drop primary key")};"
        }
        return "${style("drop index")} ${sqlGenerator.transformIfIsKeyword(index.indexName)} ${style("on")} ${sqlGenerator.transformedTableName};"
    }
}