package com.kit.dbsync.core.result.builder

import com.kit.dbsync.core.model.TableIndex
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.SqlType
import com.kit.dbsync.core.utils.Some

/**
 * 索引 SQL 生成器基类。
 * 当来源索引包含目标方言不支持的属性时，在生成的 SQL 前附加注释，保留来源方言下该索引的完整 SQL。
 */
abstract class IndexSqlBuilder(
    sqlGenerator: SqlGenerator,
    val index: TableIndex,
) : SqlBuilder(sqlGenerator) {

    final override fun build(): String {
        val sql = buildSql()
        val comment = sourceIndexUnsupportedComment(sqlGenerator, index) ?: return sql
        return "$comment\n$sql"
    }

    /**
     * 生成当前方言的索引 SQL（不含来源属性注释）
     */
    protected abstract fun buildSql(): String

    companion object {
        /**
         * 目标方言不支持来源索引的某些属性时，生成注释保留来源方言下该索引的完整 SQL。
         * 同方言、无不支持属性或无法生成来源 SQL 时返回 null。
         */
        fun sourceIndexUnsupportedComment(sqlGenerator: SqlGenerator, index: TableIndex): String? {
            val sourceGenerator = sqlGenerator.sourceSqlGenerator ?: return null
            // 同一种方言不做迁移说明
            if (sqlGenerator.dialectInstance.dbType == sourceGenerator.dialectInstance.dbType) {
                return null
            }
            if (!index.hasUnsupportedAttrs(sqlGenerator.dialectInstance.supportedIndexAttrs)) {
                return null
            }
            val option = sourceGenerator.unsafeGenSql(SqlType.ADD_INDEX, index)
            val sourceSql = if (option is Some) option.get().sql else return null
            // SQL 注释需保持单行
            val singleLineSql = sourceSql.trim().replace(Regex("""\s+"""), " ")
            return "-- 索引部分属性在目标dialect不支持，原始为: $singleLineSql"
        }
    }
}
