// Created by kitkack on 2026/3/21.
package com.kit.dbsync.core.dialect.oracle

import com.kit.dbsync.core.gen.result.SqlGenerator
import com.kit.dbsync.core.gen.result.builder.SqlBuilder
import com.kit.dbsync.core.model.TableColumn
import com.kit.dbsync.core.model.TableColumnType
import org.springframework.core.style.StylerUtils.style

/**
 * 内部：Oracle列注释修改SQL生成器
 */
internal class OracleColumnCommentModifySqlBuilder(sqlGenerator: SqlGenerator, val column: TableColumn) :
    SqlBuilder(sqlGenerator) {
    override fun build(): String {
        val remark = column.remarks
        checkNotNull(remark) {
            "错误使用OracleColumnCommentModifySqlBuilder"
        }
        val comment = sqlGenerator.translateEscapeCharsWhenStorage(remark, TableColumnType.TEXT_TYPE)
        return "${style("comment on column")} ${sqlGenerator.transformedTableName}.${
            sqlGenerator.transformIfIsKeyword(column.columnName)
        } ${style("is")} $comment;"
    }
}