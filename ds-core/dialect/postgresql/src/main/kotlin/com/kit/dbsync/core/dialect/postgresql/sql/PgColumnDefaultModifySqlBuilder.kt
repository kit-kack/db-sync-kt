package com.kit.dbsync.core.dialect.postgresql.sql

import com.kit.dbsync.core.dialect.postgresql.utils.PgUtils
import com.kit.dbsync.core.model.TableColumn
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.builder.SqlBuilder

/**
 * PG修改字段default语句
 */
class PgColumnDefaultModifySqlBuilder(sqlGenerator: SqlGenerator, val column: TableColumn) : SqlBuilder(sqlGenerator) {
    /**
     * 生成当前SQL语句。
     * 公开以供跨模块的方言实现覆盖。
     */
    override fun build(): String {

        val defaultEl = column.defaultEl
        checkNotNull(defaultEl) {
            "错误使用PgColumnDefaultModifySqlBuilder"
        }
        // ALTER TABLE ... ALTER COLUMN ... SET DEFAULT ...
        val sb = StringBuilder()
        sb.append(style("alter table"))
            .append(' ')
            .append(sqlGenerator.transformedTableName)
            .append(' ')
            .append(style("alter column"))
            .append(' ')
            .append(sqlGenerator.transformIfIsKeyword(column.columnName))
            .append(' ')
            .append(style("set default"))
            .append(' ')
            .append(PgUtils.addBracketIfNeed(defaultEl, column.columnType, sqlGenerator))

        return sb.toString()
    }
}