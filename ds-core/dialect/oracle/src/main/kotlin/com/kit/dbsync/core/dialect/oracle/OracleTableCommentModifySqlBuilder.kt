// Created by kitkack on 2026/1/10.
package com.kit.dbsync.core.dialect.oracle

import com.kit.dbsync.core.gen.result.SqlGenerator
import com.kit.dbsync.core.gen.result.builder.SqlBuilder
import com.kit.dbsync.core.model.TableColumnType
import org.springframework.core.style.StylerUtils.style

/**
 * oracle表注释修改SQL
 */
class OracleTableCommentModifySqlBuilder(sqlGenerator: SqlGenerator, val tableComment: String) :
    SqlBuilder(sqlGenerator) {
    override fun build(): String {
        val comment = sqlGenerator.translateEscapeCharsWhenStorage(tableComment, TableColumnType.TEXT_TYPE)
        return "${style("comment on table")} ${sqlGenerator.transformedTableName} ${style("is")} $comment;"
    }
}